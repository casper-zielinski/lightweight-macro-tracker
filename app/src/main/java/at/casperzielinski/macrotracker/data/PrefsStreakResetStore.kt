package at.casperzielinski.macrotracker.data

import android.content.Context
import at.casperzielinski.macrotracker.domain.StreakResetStore
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Nur ein Zeitpunkt, dafür braucht es keine Tabelle. Er ist nicht Teil des Backups. */
class PrefsStreakResetStore(context: Context) : StreakResetStore {
    private val prefs = context.getSharedPreferences("streak", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        if (prefs.contains(RESET_AT)) Instant.ofEpochMilli(prefs.getLong(RESET_AT, 0)) else null,
    )

    override val resetAt: Flow<Instant?> = state

    override fun reset(at: Instant) {
        prefs.edit().putLong(RESET_AT, at.toEpochMilli()).apply()
        // Auf Millisekunden gekürzt, so wie nach einem Neustart.
        state.value = Instant.ofEpochMilli(at.toEpochMilli())
    }

    private companion object {
        const val RESET_AT = "reset_at"
    }
}
