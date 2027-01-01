package at.casperzielinski.macrotracker.ui.streak

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.casperzielinski.macrotracker.AppContainer
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Streak
import at.casperzielinski.macrotracker.domain.StreakResetStore
import at.casperzielinski.macrotracker.domain.streakOf
import at.casperzielinski.macrotracker.sync.OnlineStreak
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class StreakViewModel(
    logRepository: LogRepository,
    private val resetStore: StreakResetStore,
    private val online: OnlineStreak,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now(clock))

    /** Null, solange noch geladen wird, damit nicht kurz eine 0 aufblitzt. */
    val state: StateFlow<Streak?> =
        combine(logRepository.observeLoggedDays(), online.days, resetStore.resetAt, today) { days, otherDays, resetAt, _ ->
            streakOf(days + otherDays, resetAt, clock)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isSignedIn: StateFlow<Boolean> = online.isSignedIn.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Beim Öffnen: nach Mitternacht neu rechnen und nachsehen, was andere Geräte geloggt haben. */
    fun refresh() {
        today.value = LocalDate.now(clock)
        online.refresh()
    }

    fun reset() = resetStore.reset(clock.instant())

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { StreakViewModel(container.logs, container.streakReset, container.onlineStreak) }
        }
    }
}
