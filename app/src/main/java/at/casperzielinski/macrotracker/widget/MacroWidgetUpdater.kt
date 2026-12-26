package at.casperzielinski.macrotracker.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.domain.DayLog
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

object MacroWidgetUpdater {

    private const val MIDNIGHT_REQUEST_CODE = 1001

    /** Updates all active home screen widgets with today's macros. */
    suspend fun updateAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        if (manager.getGlanceIds(MacroWidget::class.java).isNotEmpty()) {
            MacroWidget().updateAll(context)
        }
    }

    /** Today's log. Switches to the new day at midnight. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(
        context: Context,
        clock: Clock = Clock.systemDefaultZone(),
    ): Flow<DayLog> = flow {
        while (true) {
            emit(LocalDate.now(clock))
            delay((nextMidnightMillis(clock) - clock.millis()).coerceAtLeast(1_000L))
        }
    }
        .distinctUntilChanged()
        .flatMapLatest { today -> context.appContainer.logs.observeDay(today) }

    /**
     * Observes today's totals while the app is open and refreshes the widget whenever
     * logs, foods, or backups change today's macros, or when the calendar day rolls over.
     */
    suspend fun observeTodayAndUpdate(
        context: Context,
        clock: Clock = Clock.systemDefaultZone(),
    ) {
        observeToday(context, clock)
            .map { it.date to it.totalMacros }
            .distinctUntilChanged()
            .collect {
                runCatching { updateAll(context) }
            }
    }

    /**
     * Schedules an inexact RTC alarm for the next local midnight (requires no Android permissions)
     * so the widget resets cleanly at midnight even when the app is closed.
     */
    fun scheduleMidnightRefresh(
        context: Context,
        clock: Clock = Clock.systemDefaultZone(),
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.set(
            AlarmManager.RTC,
            nextMidnightMillis(clock),
            midnightPendingIntent(context),
        )
    }

    fun cancelMidnightRefresh(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(midnightPendingIntent(context))
    }

    /** Epoch millis of the next local midnight (00:00:00 of tomorrow). */
    fun nextMidnightMillis(clock: Clock = Clock.systemDefaultZone()): Long {
        val zone = clock.zone
        val tomorrowStart = LocalDate.now(clock).plusDays(1).atStartOfDay(zone)
        return tomorrowStart.toInstant().toEpochMilli()
    }

    private fun midnightPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MacroWidgetReceiver::class.java).apply {
            action = MacroWidgetReceiver.ACTION_MIDNIGHT_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
