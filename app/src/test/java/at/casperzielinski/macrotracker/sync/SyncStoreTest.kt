package at.casperzielinski.macrotracker.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.RoomFoodRepository
import at.casperzielinski.macrotracker.data.RoomLogRepository
import at.casperzielinski.macrotracker.data.TickingClock
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.portions
import at.casperzielinski.macrotracker.sync.PendingChange.Kind
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Dieselben Regeln wie in `web/test/sync.test.ts`. */
@RunWith(AndroidJUnit4::class)
class SyncStoreTest {
    private val database = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MacroDatabase::class.java)
        .build()
    private val foods = RoomFoodRepository(database)
    private val logs = RoomLogRepository(database, TickingClock())
    private val store = SyncStore(database)
    private val today = LocalDate.of(2026, 12, 31)
    private val oats = Food(name = "Oats", referenceGrams = 100.0, macrosPerReference = Macros(372.0, 13.5, 58.7, 7.0))

    @After
    fun close() = database.close()

    @Test
    fun itemsAreAppendedAndNothingIsReplaced() = runTest {
        val local = savedOats()
        val breakfast = logs.addSection(today, "Breakfast")
        val own = logs.log(today, Portion(food = local, grams = 80.0), breakfast)
        val web = webItem(name = "Bowl", section = "breakfast", grams = listOf(60.0, 40.0))

        store.addToLog(ME, listOf(web))

        val day = logs.observeDay(today).first()
        assertEquals(listOf("Breakfast"), day.sections.map { it.name })
        assertEquals(own, day.entries.first().id)
        assertEquals(80.0, day.entries.first().item.portions.single().grams, 0.0)
        val added = day.entries.last()
        assertEquals(listOf(breakfast, LogSource.WEB, web.id), listOf(added.sectionId, added.source, added.uuid))
        assertEquals("Bowl", added.item.name)
        assertEquals(listOf(60.0, 40.0), added.item.portions.map { it.grams })
        // Gleicher Name und gleiche Werte: kein zweites Oats.
        assertEquals(listOf(local.id), foods.observeFoods().first().map { it.id })
        assertTrue(pending().single().run { item.id != web.id && kind == Kind.New })
    }

    @Test
    fun foodsWithOtherValuesBecomeANewFood() = runTest {
        savedOats()
        store.addToLog(ME, listOf(webItem(kcal = 1.0)))
        assertEquals(setOf(372.0, 1.0), foods.observeFoods().first().map { it.macrosPerReference.kcal }.toSet())
        assertTrue(pending().isEmpty())
    }

    @Test
    fun singleFoodWithoutNameStaysASingleFood() = runTest {
        store.addToLog(ME, listOf(webItem()))
        assertTrue(logs.observeDay(today).first().entries.single().item is Portion)
    }

    @Test
    fun fetchedItemsAreKnownAlsoAfterDeletingThem() = runTest {
        val web = webItem()
        assertEquals(1, findNew(web).size)
        store.addToLog(ME, listOf(web))
        assertTrue(findNew(web).isEmpty())

        logs.deleteLog(logs.observeDay(today).first().entries.single().id)

        assertTrue(findNew(web).isEmpty())
        // Online löschen kann nur das Gerät, von dem es kommt.
        assertTrue(pending().isEmpty())
    }

    @Test
    fun changesToAFetchedItemStayPendingUntilUploaded() = runTest {
        store.addToLog(ME, listOf(webItem(name = "Bowl")))
        assertTrue(pending().isEmpty())
        val log = logs.observeDay(today).first().entries.single()

        logs.updateLog(log.id, (log.item as Meal).copy(name = "Big bowl"))

        val change = pending().single()
        assertEquals(Kind.Changed, change.kind)
        assertEquals(listOf("Big bowl", LogSource.WEB, log.uuid), change.item.run { listOf(name, source, id) })
        store.markUploaded(ME, listOf(change.item))
        assertTrue(pending().isEmpty())
        // Es bleibt ein fremdes Item und lässt sich von hier nicht online löschen.
        logs.deleteLog(log.id)
        assertTrue(pending().isEmpty())
    }

    @Test
    fun ownItemsCanBeDeletedOnlineAndUndoBringsThemBack() = runTest {
        val id = logs.log(today, Portion(food = savedOats(), grams = 50.0), logs.addSection(today, "Lunch"))
        val new = pending().single()
        assertEquals(listOf(Kind.New, "Lunch", LogSource.PHONE), listOf(new.kind, new.item.section, new.item.source))
        store.markUploaded(ME, listOf(new.item))
        assertTrue(pending().isEmpty())

        val log = logs.getLog(id)!!
        logs.deleteLog(id)
        assertEquals(listOf(Kind.Deleted), pending().map { it.kind })
        logs.restoreLog(log)
        assertTrue(pending().isEmpty())

        logs.deleteLog(id)
        store.markDeleted(ME, listOf(log.uuid))
        assertTrue(pending().isEmpty())
    }

    @Test
    fun onlyTheSelectedDayIsPending() = runTest {
        logs.log(today.plusDays(1), Portion(food = savedOats(), grams = 50.0))
        assertTrue(pending().isEmpty())
        assertEquals(1, store.observePending(ME, today.plusDays(1)).first().size)
    }

    @Test
    fun gettingItemsCanBeUndone() = runTest {
        val local = savedOats()
        val web = webItem(section = "Snacks", kcal = 5.0)
        val added = store.addToLog(ME, listOf(web))

        store.undo(ME, added)

        val day = logs.observeDay(today).first()
        assertTrue(day.entries.isEmpty() && day.sections.isEmpty())
        assertEquals(listOf(local.id), foods.observeFoods(includeHidden = true).first().map { it.id })
        assertEquals(1, findNew(web).size)
    }

    @Test
    fun hiddenItemsAreNotOfferedAgain() = runTest {
        val web = webItem()
        store.hide(ME, listOf(web.id))
        assertTrue(findNew(web).isEmpty())
        assertTrue(pending().isEmpty())
    }

    @Test
    fun eachAccountHasItsOwnState() = runTest {
        logs.log(today, Portion(food = savedOats(), grams = 50.0))
        store.markUploaded(ME, pending().map { it.item })
        assertEquals(1, store.observePending("someone else", today).first().size)
    }

    @Test
    fun unusableItemsAreSkipped() = runTest {
        val added = store.addToLog(ME, listOf(webItem().copy(portions = emptyList()), webItem(grams = listOf(0.0))))
        assertTrue(added.logIds.isEmpty())
        assertNull(logs.observeDay(today).first().entries.firstOrNull())
    }

    @Test
    fun aChangeFromAnotherDeviceReplacesTheItemInPlace() = runTest {
        val (id, item) = uploadedOats()
        logs.log(today, Portion(food = savedOats(), grams = 5.0))
        val changed = item.copy(portions = item.portions.map { it.copy(grams = 90.0) })
        assertEquals(listOf(item.id), findChanged(changed, "v2"))

        val added = store.addToLog(ME, listOf(changed), mapOf(item.id to "v2"))

        assertEquals(listOf(0, 1), listOf(added.logIds.size, added.replaced.size))
        val entries = logs.observeDay(today).first().entries
        assertEquals(listOf(90.0, 5.0), entries.map { it.item.portions.single().grams })
        assertEquals(listOf(id, LogSource.PHONE), entries.first().run { listOf(this.id, source) })
        assertTrue(findChanged(changed, "v2").isEmpty())
        // Es bleibt das eigene Item: Löschen geht weiter auch online.
        logs.deleteLog(id)
        assertEquals(setOf(Kind.New, Kind.Deleted), pending().map { it.kind }.toSet())

        assertTrue("deleted here stays deleted", findChanged(changed.copy(name = "x"), "v3").isEmpty())
    }

    @Test
    fun gettingAChangeCanBeUndone() = runTest {
        val (id, item) = uploadedOats(name = "Bowl", section = "Lunch")
        val changed = item.copy(name = "Web bowl", section = "Dinner")
        val before = logs.observeDay(today).first()

        val added = store.addToLog(ME, listOf(changed), mapOf(item.id to "v2"))
        assertEquals("Web bowl", logs.getLog(id)?.item?.name)
        store.undo(ME, added)

        assertEquals(before, logs.observeDay(today).first())
        assertEquals(listOf(item.id), findChanged(changed, "v2"))
        assertTrue(pending().isEmpty())
    }

    @Test
    fun theSameContentIsNoChangeAndADismissedOneComesBackOnlyAfterTheNext() = runTest {
        val (id, item) = uploadedOats()
        assertTrue(findChanged(item, "v1").isEmpty())
        assertTrue("known now", store.findStale(ME, listOf(OnlineItem(item.id, item.date, "v1"))).isEmpty())

        val changed = item.copy(name = "Web")
        store.hide(ME, listOf(item.id), mapOf(item.id to "v2"))
        assertTrue(findChanged(changed, "v2").isEmpty())
        assertEquals("Oats", logs.getLog(id)?.item?.name)
        assertTrue(pending().isEmpty())
        assertEquals(listOf(item.id), findChanged(changed, "v3"))
    }

    @Test
    fun aChangeWithOtherFoodValuesLeavesTheFoodHereAlone() = runTest {
        val (id, item) = uploadedOats()
        val changed = item.copy(portions = item.portions.map { it.copy(food = it.food.copy(kcal = 999.0)) })
        store.addToLog(ME, listOf(changed), mapOf(item.id to "v2"))
        assertEquals(999.0, logs.getLog(id)!!.item.portions.single().food.macrosPerReference.kcal, 0.0)
        assertEquals(listOf(372.0), foods.observeFoods().first().map { it.macrosPerReference.kcal })
        assertTrue(pending().isEmpty())
    }

    /** Hier geloggt und hochgeladen. */
    private suspend fun uploadedOats(name: String? = null, section: String? = null): Pair<Long, SharedLog> {
        val portion = Portion(food = savedOats(), grams = 50.0)
        val item = if (name == null) portion else Meal(name = name, portions = listOf(portion), isTemplate = false)
        val id = logs.log(today, item, section?.let { logs.addSection(today, it) })
        val shared = pending().single().item
        store.markUploaded(ME, listOf(shared))
        return id to shared
    }

    private suspend fun findChanged(online: SharedLog, version: String): List<String> {
        val stale = store.findStale(ME, listOf(OnlineItem(online.id, online.date, version)))
        return store.findChanged(ME, stale, listOf(online)).map { it.id }
    }

    private suspend fun savedOats() = oats.copy(id = foods.saveFood(oats))
    private suspend fun pending() = store.observePending(ME, today).first()
    private suspend fun findNew(item: SharedLog) = store.findNew(ME, listOf(OnlineItem(item.id, item.date, "v1")))

    private fun webItem(name: String? = null, section: String? = null, grams: List<Double> = listOf(60.0), kcal: Double = 372.0) =
        SharedLog(
            id = UUID.randomUUID().toString(),
            date = today.toString(),
            loggedAtMillis = 1_000,
            source = LogSource.WEB,
            section = section,
            name = name,
            portions = SharedFood(UUID.randomUUID().toString(), "oats", 100.0, kcal, 13.5, 58.7, 7.0)
                .let { food -> grams.map { SharedPortion(it, food) } },
        )

    private companion object {
        const val ME = "me"
    }
}
