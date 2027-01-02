package at.casperzielinski.macrotracker.ui.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.MainDispatcherRule
import at.casperzielinski.macrotracker.data.RoomFoodRepository
import at.casperzielinski.macrotracker.data.RoomLogRepository
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.portions
import at.casperzielinski.macrotracker.sync.FakeSupabaseServer
import at.casperzielinski.macrotracker.sync.SharedFood
import at.casperzielinski.macrotracker.sync.SharedLog
import at.casperzielinski.macrotracker.sync.SharedPortion
import at.casperzielinski.macrotracker.sync.Supabase
import at.casperzielinski.macrotracker.sync.SyncStore
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Der ganze Ablauf am Handy, mit echter Datenbank und nachgebautem Server. */
@RunWith(AndroidJUnit4::class)
class SyncViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, MacroDatabase::class.java).build()
    private val foods = RoomFoodRepository(database)
    private val logs = RoomLogRepository(database)
    private val server = FakeSupabaseServer()
    private val supabase = Supabase(context.getSharedPreferences("sync-test", Context.MODE_PRIVATE), server)
    private val today = LocalDate.of(2026, 12, 31)
    private val viewModel by lazy { SyncViewModel(supabase, supabase, SyncStore(database)) }
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @Before
    fun observe() {
        viewModel.state.launchIn(scope)
        viewModel.selectDay(today)
    }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    @Test
    fun signsInGetsTheDayAndUploadsIt() = runBlocking {
        val oats = foods.saveFood(Food(name = "Oats", referenceGrams = 100.0, macrosPerReference = Macros(372.0, 13.5, 58.7, 7.0)))
        logs.log(today, Portion(food = foods.getFood(oats)!!, grams = 50.0))
        viewModel.open()
        assertTrue(server.requests.isEmpty())

        viewModel.sendCode(" casper@example.com ")
        await { codeSentTo == "casper@example.com" && !isBusy }
        viewModel.signIn("000000")
        await { error == SyncError.WrongCode }
        putOnline(today, "Skyr bowl", "Salad")
        putOnline(today.plusDays(1), "Tomorrow")
        viewModel.signIn("123 456")

        val ready = await { incoming?.size == 2 && pending.isNotEmpty() && !isBusy }
        assertEquals(3, ready.newCount)
        assertEquals(mapOf(today.plusDays(1) to 1), ready.otherDays)
        assertEquals(listOf(LogSource.PHONE), ready.pending.map { it.item.source })
        assertNull(ready.error)

        val salad = ready.incoming!!.single { it.name == "Salad" }
        viewModel.toggle(salad.id)
        await { salad.id in skipped }
        viewModel.addSelected()
        await { addedCount == 1 && incoming?.size == 1 && !isBusy }
        assertEquals(2, logs.observeDay(today).first().entries.size)

        viewModel.undoAdd()
        await { addedCount == 0 && incoming?.size == 2 && !isBusy }
        assertEquals(1, logs.observeDay(today).first().entries.size)

        viewModel.hideUnselected()
        await { incoming?.size == 1 && newCount == 2 && !isBusy }

        server.isOffline = true
        viewModel.upload()
        await { error == SyncError.Offline && !isBusy }
        assertEquals(1, viewModel.state.value.pending.size)
        server.isOffline = false
        viewModel.upload()
        await { pending.isEmpty() && error == null && !isBusy }
        assertEquals(4, server.rows.size)

        viewModel.selectDay(today.plusDays(1))
        await { day == today.plusDays(1) && incoming?.singleOrNull()?.name == "Tomorrow" }

        viewModel.signOut()
        val signedOut = await { user == null }
        assertEquals(0, signedOut.newCount)
        assertEquals(1, logs.observeDay(today).first().entries.size)
    }

    @Test
    fun getsAChangeMadeInTheWebApp() = runBlocking {
        val oats = foods.saveFood(Food(name = "Oats", referenceGrams = 100.0, macrosPerReference = Macros(372.0, 13.5, 58.7, 7.0)))
        val id = logs.log(today, Portion(food = foods.getFood(oats)!!, grams = 50.0))
        viewModel.open()
        viewModel.sendCode("casper@example.com")
        await { codeSentTo != null && !isBusy }
        viewModel.signIn(FakeSupabaseServer.CODE)
        await { pending.size == 1 && incoming?.isEmpty() == true && !isBusy }
        viewModel.upload()
        await { pending.isEmpty() && !isBusy }

        val web = Supabase(context.getSharedPreferences("web", Context.MODE_PRIVATE), server)
        web.signIn("casper@example.com", FakeSupabaseServer.CODE)
        val item = web.get(web.list().map { it.id }).single()
        web.put(listOf(item.copy(portions = item.portions.map { it.copy(grams = 80.0) })))
        supabase.signIn("casper@example.com", FakeSupabaseServer.CODE)
        viewModel.checkAgain()

        val found = await { changedCount == 1 && incoming?.size == 1 && !isBusy }
        assertEquals(setOf(item.id), found.changed)
        assertTrue(found.conflicts.isEmpty())

        // Zugleich hier geändert: Erst entscheiden, nicht versehentlich überschreiben.
        logs.updateLog(id, Portion(food = foods.getFood(oats)!!, grams = 33.0))
        assertTrue(await { conflicts.isNotEmpty() }.pending.isEmpty())

        viewModel.addSelected()
        await { updatedCount == 1 && newCount == 0 && pending.isEmpty() && !isBusy }
        assertEquals(80.0, logs.getLog(id)!!.item.portions.single().grams, 0.0)
        viewModel.undoAdd()
        await { updatedCount == 0 && changedCount == 1 && incoming?.size == 1 && !isBusy }
        assertEquals(33.0, logs.getLog(id)!!.item.portions.single().grams, 0.0)
    }

    private suspend fun await(condition: SyncUiState.() -> Boolean): SyncUiState =
        withTimeout(10_000) { viewModel.state.first { it.condition() } }

    private suspend fun putOnline(date: LocalDate, vararg names: String) {
        val other = Supabase(context.getSharedPreferences("web", Context.MODE_PRIVATE), server)
        other.signIn("casper@example.com", FakeSupabaseServer.CODE)
        val food = SharedFood(UUID.randomUUID().toString(), "Web food", 100.0, 100.0, 1.0, 2.0, 3.0)
        other.put(
            names.map {
                SharedLog(UUID.randomUUID().toString(), date.toString(), 1_000, LogSource.WEB, null, it, listOf(SharedPortion(50.0, food)))
            },
        )
    }
}
