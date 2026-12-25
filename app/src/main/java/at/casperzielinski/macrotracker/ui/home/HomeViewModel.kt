package at.casperzielinski.macrotracker.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.casperzielinski.macrotracker.AppContainer
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Macros
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val today: LocalDate,
    val selectedDate: LocalDate,
    val weekDays: List<LocalDate> = weekDaysFor(selectedDate),
    val entries: List<LogItem> = emptyList(),
    val totalMacros: Macros = Macros.ZERO,
    val isLoading: Boolean = false,
) {
    val isToday: Boolean get() = selectedDate == today
}

fun weekDaysFor(date: LocalDate): List<LocalDate> {
    val startOfWeek = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return List(7) { offset -> startOfWeek.plusDays(offset.toLong()) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val logRepository: LogRepository,
    private val savedState: SavedStateHandle,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val initialToday: LocalDate = LocalDate.now(clock)
    private val selectedEpochDay: StateFlow<Long> = savedState.getStateFlow(
        SELECTED_EPOCH_DAY,
        initialToday.toEpochDay(),
    )

    private val deletedEvents = Channel<LogItem>(Channel.BUFFERED)
    val deleted: Flow<LogItem> = deletedEvents.receiveAsFlow()

    val state: StateFlow<HomeUiState> = selectedEpochDay
        .map { LocalDate.ofEpochDay(it) }
        .flatMapLatest { selectedDate ->
            logRepository.observeDay(selectedDate).map { dayLog ->
                HomeUiState(
                    today = LocalDate.now(clock),
                    selectedDate = selectedDate,
                    weekDays = weekDaysFor(selectedDate),
                    entries = dayLog.entries,
                    totalMacros = dayLog.totalMacros,
                    isLoading = false,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(
                today = initialToday,
                selectedDate = LocalDate.ofEpochDay(selectedEpochDay.value),
                isLoading = true,
            ),
        )

    fun selectDate(date: LocalDate) {
        savedState[SELECTED_EPOCH_DAY] = date.toEpochDay()
    }

    fun shiftWeek(deltaWeeks: Long) {
        val current = LocalDate.ofEpochDay(selectedEpochDay.value)
        selectDate(current.plusWeeks(deltaWeeks))
    }

    fun goToToday() {
        selectDate(LocalDate.now(clock))
    }

    fun deleteEntry(logItem: LogItem) {
        viewModelScope.launch {
            logRepository.deleteLog(logItem.id)
            deletedEvents.send(logItem)
        }
    }

    fun undoDelete(logItem: LogItem) {
        viewModelScope.launch {
            logRepository.restoreLog(logItem)
        }
    }

    companion object {
        private const val SELECTED_EPOCH_DAY = "selected_epoch_day"

        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                HomeViewModel(
                    logRepository = container.logs,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}
