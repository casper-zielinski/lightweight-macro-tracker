package at.casperzielinski.macrotracker.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.casperzielinski.macrotracker.AppContainer
import at.casperzielinski.macrotracker.domain.DayRow
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Section
import at.casperzielinski.macrotracker.domain.toGroups
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val today: LocalDate,
    val selectedDate: LocalDate,
    val weekDays: List<LocalDate> = weekDaysFor(selectedDate),
    val entries: List<LogItem> = emptyList(),
    val sections: List<Section> = emptyList(),
    /** Namen früherer Tage, die es an diesem Tag noch nicht gibt. */
    val sectionSuggestions: List<String> = emptyList(),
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

    private val todayFlow = MutableStateFlow(LocalDate.now(clock))
    private val selectedEpochDay: StateFlow<Long>

    private val deletedEvents = Channel<LogItem>(Channel.BUFFERED)
    val deleted: Flow<LogItem> = deletedEvents.receiveAsFlow()

    val state: StateFlow<HomeUiState>

    init {
        refreshToday()
        selectedEpochDay = savedState.getStateFlow(
            SELECTED_EPOCH_DAY,
            todayFlow.value.toEpochDay(),
        )
        state = combine(todayFlow, selectedEpochDay) { today, epochDay ->
            today to LocalDate.ofEpochDay(epochDay)
        }.flatMapLatest { (today, selectedDate) ->
            combine(logRepository.observeDay(selectedDate), logRepository.observeSectionNames()) { dayLog, names ->
                HomeUiState(
                    today = today,
                    selectedDate = selectedDate,
                    weekDays = weekDaysFor(selectedDate),
                    entries = dayLog.entries,
                    sections = dayLog.sections,
                    sectionSuggestions = names - dayLog.sections.map { it.name }.toSet(),
                    totalMacros = dayLog.totalMacros,
                    isLoading = false,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(
                today = todayFlow.value,
                selectedDate = LocalDate.ofEpochDay(selectedEpochDay.value),
                isLoading = true,
            ),
        )
    }

    /** If the calendar day rolled over since the date was picked, jump to the new today. */
    fun refreshToday() {
        val currentToday = LocalDate.now(clock)
        todayFlow.value = currentToday
        val todayEpoch = currentToday.toEpochDay()
        val selectedOn = savedState.get<Long>(SELECTED_ON_EPOCH_DAY)
        if (selectedOn != todayEpoch) {
            savedState[SELECTED_EPOCH_DAY] = todayEpoch
            savedState[SELECTED_ON_EPOCH_DAY] = todayEpoch
        }
    }

    fun selectDate(date: LocalDate) {
        val currentToday = LocalDate.now(clock)
        todayFlow.value = currentToday
        savedState[SELECTED_EPOCH_DAY] = date.toEpochDay()
        savedState[SELECTED_ON_EPOCH_DAY] = currentToday.toEpochDay()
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

    fun addSection(name: String) {
        val date = LocalDate.ofEpochDay(selectedEpochDay.value)
        if (name.isBlank()) return
        viewModelScope.launch { logRepository.addSection(date, name.trim()) }
    }

    fun renameSection(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { logRepository.renameSection(id, name.trim()) }
    }

    fun deleteSection(id: Long) {
        viewModelScope.launch { logRepository.deleteSection(id) }
    }

    /** Übernimmt die Reihenfolge, die in der Liste gezogen wurde. */
    fun arrange(rows: List<DayRow>) {
        val date = LocalDate.ofEpochDay(selectedEpochDay.value)
        viewModelScope.launch { logRepository.arrangeDay(date, rows.toGroups()) }
    }

    companion object {
        private const val SELECTED_EPOCH_DAY = "selected_epoch_day"
        private const val SELECTED_ON_EPOCH_DAY = "selected_on_epoch_day"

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
