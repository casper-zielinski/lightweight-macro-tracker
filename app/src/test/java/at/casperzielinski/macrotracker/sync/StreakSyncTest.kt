package at.casperzielinski.macrotracker.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.StreakResetStore
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Dieselben Fälle wie in `web/test/streakSync.test.ts`. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class StreakSyncTest {
    private val server = FakeSupabaseServer()
    private val clock = Clock.fixed(Instant.parse("2026-12-31T10:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 31)

    @Test
    fun twoDevicesShareTheirDays() = runTest {
        val phone = device("phone").apply { signIn() }
        val tablet = device("tablet").apply { signIn() }
        phone.log(today)
        tablet.log(today.minusDays(1))
        settle(phone, tablet)

        assertEquals(listOf(today.minusDays(1)), phone.otherDays())
        assertEquals(listOf(today), tablet.otherDays())
        assertEquals(2, server.streaks.size)
        assertTrue("only the days go online", server.streaks.values.none { "Oats" in it.toString() })
    }

    @Test
    fun aDeletedDayNoLongerCounts() = runTest {
        val phone = device("phone").apply { signIn() }
        val tablet = device("tablet").apply { signIn() }
        val id = phone.log(today)
        settle(phone, tablet)
        assertEquals(listOf(today), tablet.otherDays())

        phone.logs.deleteLog(id)
        settle(phone, tablet)
        assertEquals(emptyList<LocalDate>(), tablet.otherDays())
    }

    @Test
    fun theLatestResetAppliesEverywhere() = runTest {
        val phone = device("phone").apply { signIn() }
        val tablet = device("tablet").apply { signIn() }
        tablet.resetStore.reset(clock.instant().minusSeconds(60))
        phone.resetStore.reset(clock.instant())
        settle(phone, tablet)
        assertEquals(clock.instant(), tablet.resetAt.value)
        assertEquals(clock.instant(), phone.resetAt.value)
    }

    @Test
    fun unchangedDaysAreNotSentAgain() = runTest {
        val phone = device("phone").apply { signIn() }
        phone.log(today)
        settle(phone)
        settle(phone)
        assertEquals(1, server.requests.count { it.method == "POST" && "/streaks" in it.url && "2026-12-31" in it.body.orEmpty() })
    }

    @Test
    fun withoutAnAccountNothingIsSent() = runTest {
        val phone = device("phone")
        phone.log(today)
        settle(phone)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun offlineKeepsTheDaysAndSigningOutForgetsThem() = runTest {
        val phone = device("phone").apply { signIn() }
        val tablet = device("tablet").apply { signIn() }
        tablet.log(today)
        settle(tablet, phone)

        server.isOffline = true
        settle(phone)
        assertEquals(listOf(today), phone.otherDays())
        assertEquals("also after a restart", listOf(today), device("phone").otherDays())

        phone.log(today.minusDays(1))
        settle(phone)
        server.isOffline = false
        settle(phone, tablet)
        assertEquals(listOf(today.minusDays(1)), tablet.otherDays())

        phone.supabase.signOut()
        advanceTimeBy(1_000)
        assertEquals(emptyList<LocalDate>(), phone.otherDays())
    }

    /** Alle öffnen die App zweimal, damit auch der Erste sieht, was der Letzte hochgeladen hat. */
    private fun TestScope.settle(vararg devices: Device) = repeat(2) {
        devices.forEach {
            it.sync.refresh()
            advanceTimeBy(1_000)
        }
    }

    private fun TestScope.device(name: String) = Device(
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences(name, Context.MODE_PRIVATE),
        this,
    )

    private inner class Device(prefs: SharedPreferences, scope: TestScope) {
        val supabase = Supabase(prefs, server, clock)
        val logs = FakeRepository(clock)
        val resetAt = MutableStateFlow<Instant?>(null)
        val resetStore = object : StreakResetStore {
            override val resetAt = this@Device.resetAt
            override fun reset(at: Instant) {
                resetAt.value = at
            }
        }
        val sync = StreakSync(prefs, logs, resetStore, supabase, supabase, scope.backgroundScope)

        suspend fun signIn() = supabase.signIn("casper@example.com", FakeSupabaseServer.CODE)

        suspend fun log(date: LocalDate): Long {
            val oats = Food(name = "Oats", referenceGrams = 100.0, macrosPerReference = Macros(370.0, 13.5, 58.7, 7.0))
            return logs.log(date, Portion(food = oats.copy(id = logs.saveFood(oats)), grams = 50.0))
        }

        suspend fun otherDays() = sync.days.first().map { it.date }
    }
}
