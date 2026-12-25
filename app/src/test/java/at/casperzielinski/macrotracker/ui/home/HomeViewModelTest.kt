package at.casperzielinski.macrotracker.ui.home

import androidx.lifecycle.SavedStateHandle
import at.casperzielinski.macrotracker.MainDispatcherRule
import at.casperzielinski.macrotracker.data.TickingClock
import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Portion
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val fixedClock = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC)
    private val repository = FakeRepository(TickingClock())

    @Test
    fun observesSelectedDayAndSwitchesIntoFutureAndPast() = runTest {
        val oats = saveFood("Oats", 370.0)
        val egg = saveFood("Egg", 90.0)
        val tomorrow = today.plusDays(1)
        repository.log(today, Portion(food = oats, grams = 100.0))
        repository.log(tomorrow, Portion(food = egg, grams = 100.0))

        val viewModel = viewModel()
        val state = viewModel.observe(this)

        assertEquals(today, state().selectedDate)
        assertTrue(state().isToday)
        assertEquals(370.0, state().totalMacros.kcal, 1e-9)
        assertEquals(7, state().weekDays.size)
        assertTrue(today in state().weekDays)

        viewModel.selectDate(tomorrow)
        assertEquals(tomorrow, state().selectedDate)
        assertFalse(state().isToday)
        assertEquals(90.0, state().totalMacros.kcal, 1e-9)

        viewModel.shiftWeek(1)
        assertEquals(tomorrow.plusWeeks(1), state().selectedDate)
        assertTrue(state().entries.isEmpty())

        viewModel.goToToday()
        assertEquals(today, state().selectedDate)
        assertTrue(state().isToday)
    }

    @Test
    fun deleteAndUndoRestoresEntry() = runTest {
        val oats = saveFood("Oats", 370.0)
        repository.log(today, Portion(food = oats, grams = 50.0))
        val viewModel = viewModel()
        val state = viewModel.observe(this)
        val deletedEvents = mutableListOf<LogItem>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.deleted.collect { deletedEvents += it } }

        val entry = state().entries.single()
        viewModel.deleteEntry(entry)

        assertTrue(state().entries.isEmpty())
        assertEquals(listOf(entry), deletedEvents)

        viewModel.undoDelete(deletedEvents.single())
        assertEquals(1, state().entries.size)
        assertEquals(entry.id, state().entries.single().id)
        assertEquals(185.0, repository.observeDay(today).first().totalMacros.kcal, 1e-9)
    }

    @Test
    fun selectedDateSurvivesProcessDeath() = runTest {
        val savedState = SavedStateHandle()
        val futureDate = today.plusDays(4)
        viewModel(savedState).selectDate(futureDate)

        val restored = viewModel(savedState).observe(this)
        assertEquals(futureDate, restored().selectedDate)
    }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        HomeViewModel(repository, savedState, fixedClock)

    private fun HomeViewModel.observe(scope: TestScope): () -> HomeUiState {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { state.collect {} }
        return { state.value }
    }

    private suspend fun saveFood(name: String, kcal: Double): Food {
        val food = Food(name = name, referenceGrams = 100.0, macrosPerReference = Macros(kcal, 10.0, 20.0, 5.0))
        return food.copy(id = repository.saveFood(food))
    }
}
