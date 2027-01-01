package at.casperzielinski.macrotracker.ui.streak

import at.casperzielinski.macrotracker.MainDispatcherRule
import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.LoggedDay
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.Streak
import at.casperzielinski.macrotracker.domain.StreakResetStore
import at.casperzielinski.macrotracker.sync.OnlineStreak
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StreakViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 31)
    private val clock = MutableClock(Instant.parse("2026-12-31T10:00:00Z"))
    private val repository = FakeRepository(clock)
    private val resetStore = object : StreakResetStore {
        override val resetAt = MutableStateFlow<Instant?>(null)
        override fun reset(at: Instant) {
            resetAt.value = at
        }
    }

    private val online = object : OnlineStreak {
        override val isSignedIn = MutableStateFlow(true)
        override val days = MutableStateFlow(emptyList<LoggedDay>())
        override fun refresh() = Unit
    }

    @Test
    fun countsDaysFromOtherDevices() = runTest {
        val viewModel = StreakViewModel(repository, resetStore, online, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        online.days.value = listOf(LoggedDay(today, clock.now), LoggedDay(today.minusDays(1), clock.now))
        assertEquals(Streak(2, isTodayLogged = true), viewModel.state.value)
    }

    @Test
    fun followsLogsMidnightAndReset() = runTest {
        val oats = Food(name = "Oats", referenceGrams = 100.0, macrosPerReference = Macros(370.0, 13.5, 58.7, 7.0))
        val item = Portion(food = oats.copy(id = repository.saveFood(oats)), grams = 50.0)
        val viewModel = StreakViewModel(repository, resetStore, online, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        assertEquals(Streak(0, isTodayLogged = false), viewModel.state.value)

        repository.log(today.minusDays(1), item)
        val id = repository.log(today, item)
        assertEquals(Streak(2, isTodayLogged = true), viewModel.state.value)
        repository.deleteLog(id)
        assertEquals(Streak(1, isTodayLogged = false), viewModel.state.value)

        // Gestern geloggt, heute nichts: Um Mitternacht ist die Streak weg.
        clock.now = Instant.parse("2027-01-01T08:00:00Z")
        viewModel.refresh()
        assertEquals(0, viewModel.state.value?.days)

        repository.log(today.plusDays(1), item)
        assertEquals(1, viewModel.state.value?.days)
        clock.now = clock.now.plusSeconds(60)
        viewModel.reset()
        assertEquals(0, viewModel.state.value?.days)
        clock.now = clock.now.plusSeconds(60)
        repository.log(today.plusDays(1), item)
        assertEquals(1, viewModel.state.value?.days)
    }

    private class MutableClock(var now: Instant) : Clock() {
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
    }
}
