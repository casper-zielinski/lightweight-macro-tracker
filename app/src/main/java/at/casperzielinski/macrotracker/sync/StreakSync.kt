package at.casperzielinski.macrotracker.sync

import android.content.SharedPreferences
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.LoggedDay
import at.casperzielinski.macrotracker.domain.StreakResetStore
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Die Streak eines Geräts, so wie sie online liegt: je Tag der Zeitpunkt des letzten Eintrags. */
data class DeviceStreak(val deviceId: String, val days: Map<String, Long>, val resetAtMillis: Long?)

interface RemoteStreaks {
    /** Eine Zeile je Gerät des Accounts. */
    suspend fun streaks(): List<DeviceStreak>
    suspend fun putStreak(streak: DeviceStreak)
}

/** Was die anderen Geräte des Accounts zur Streak beitragen. */
interface OnlineStreak {
    val isSignedIn: Flow<Boolean>
    val days: Flow<List<LoggedDay>>

    /** Im Hintergrund abgleichen, offline passiert nichts. */
    fun refresh()
}

/**
 * Hält die Streak auf allen Geräten gleich. Anders als Log-Items läuft das von selbst, sobald man angemeldet ist.
 * Hoch gehen nur die Tage und der Reset. Ohne Account gibt es keine Anfrage.
 *
 * Jedes Gerät schreibt nur seine eigene Zeile, gezählt werden alle zusammen. Der späteste Reset gilt überall.
 * Dieselben Regeln stehen in `web/src/streak/sync.ts`.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class StreakSync(
    private val prefs: SharedPreferences,
    private val logs: LogRepository,
    private val resetStore: StreakResetStore,
    private val account: Account,
    private val remote: RemoteStreaks,
    /** Lebt so lange wie die App, damit ein Eintrag kurz vor dem Schließen noch hochgeht. */
    scope: CoroutineScope,
) : OnlineStreak {
    private val deviceId: String by lazy {
        prefs.getString(DEVICE_ID, null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString(DEVICE_ID, it).apply() }
    }
    private val others = MutableStateFlow(if (account.user.value == null) emptyMap() else savedDays())
    private val refreshes = MutableStateFlow(0)

    override val isSignedIn: Flow<Boolean> = account.user.map { it != null }
    override val days: Flow<List<LoggedDay>> = others.map { days ->
        days.map { (date, lastLoggedAt) -> LoggedDay(LocalDate.parse(date), Instant.ofEpochMilli(lastLoggedAt)) }
    }

    init {
        scope.launch {
            account.user.flatMapLatest { user ->
                if (user == null) {
                    flowOf(null)
                } else {
                    combine(logs.observeLoggedDays(), resetStore.resetAt, refreshes) { days, resetAt, _ ->
                        days.associate { it.date.toString() to it.lastLoggedAt.toEpochMilli() } to resetAt?.toEpochMilli()
                    }.debounce(QUIET_MILLIS)
                }
            }.conflate().collect { local ->
                try {
                    if (local == null) save(emptyMap()) else sync(local.first, local.second)
                } catch (_: IOException) {
                    // Offline: beim nächsten Öffnen oder Loggen wieder.
                }
            }
        }
    }

    override fun refresh() {
        refreshes.value++
    }

    private suspend fun sync(days: Map<String, Long>, localResetAt: Long?) {
        val online = remote.streaks()
        val resetAt = (online.map { it.resetAtMillis } + localResetAt).filterNotNull().maxOrNull()
        val own = DeviceStreak(deviceId, days, resetAt)
        if (own !in online) remote.putStreak(own)
        save(
            online.filter { it.deviceId != deviceId }
                .flatMap { it.days.entries }
                .groupBy({ it.key }, { it.value })
                .mapValues { (_, times) -> times.max() },
        )
        if (resetAt != null && resetAt != localResetAt) resetStore.reset(Instant.ofEpochMilli(resetAt))
    }

    /** Gespeichert, damit die Zahl auch offline und direkt beim Öffnen stimmt. */
    private fun save(days: Map<String, Long>) {
        prefs.edit().putString(OTHER_DAYS, Json.encodeToString(days)).apply()
        others.value = days
    }

    private fun savedDays(): Map<String, Long> =
        prefs.getString(OTHER_DAYS, null)?.let { Json.decodeFromString<Map<String, Long>>(it) }.orEmpty()

    private companion object {
        const val DEVICE_ID = "device_id"
        const val OTHER_DAYS = "other_days"
        const val QUIET_MILLIS = 500L
    }
}
