package at.casperzielinski.macrotracker.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Wachstumsstufen des Dinos und ab welcher Streak er sie erreicht. */
enum class DinoStage(val fromDay: Int) {
    Hatchling(0),
    Nestling(3),
    Sprinter(14),
    Hunter(30),
    Brawler(60),
    Alpha(90),
    Thunder(130),
    Titan(180),
    Inferno(240),
    Eclipse(300),
    KingRex(366),
    ;

    val next: DinoStage? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun of(days: Int): DinoStage = entries.last { days >= it.fromDay }
    }
}

/** Ein Tag mit mindestens einem Eintrag. */
data class LoggedDay(val date: LocalDate, val lastLoggedAt: Instant)

data class Streak(val days: Int = 0, val isTodayLogged: Boolean = false) {
    val stage: DinoStage get() = DinoStage.of(days)
}

/** Wann die Streak zuletzt von Hand zurückgesetzt wurde. */
interface StreakResetStore {
    val resetAt: Flow<Instant?>

    fun reset(at: Instant)
}

/**
 * Tage in Folge mit mindestens einem Eintrag. Solange heute noch nichts geloggt ist, zählt die Folge bis gestern.
 * Nachgetragene Tage zählen, vorausgeplante erst, wenn sie da sind. Nach einem Reset zählt nur, was danach
 * für diesen oder spätere Tage geloggt wurde.
 */
fun streakOf(loggedDays: List<LoggedDay>, resetAt: Instant?, clock: Clock): Streak {
    val today = LocalDate.now(clock)
    val countingDays = if (resetAt == null) {
        loggedDays
    } else {
        val resetDay = resetAt.atZone(clock.zone).toLocalDate()
        loggedDays.filter { it.date >= resetDay && it.lastLoggedAt > resetAt }
    }
    val dates = countingDays
        .map { it.date }
        .toSet()
    val isTodayLogged = today in dates
    val lastDay = if (isTodayLogged) today else today.minusDays(1)
    val days = generateSequence(lastDay) { it.minusDays(1) }.takeWhile { it in dates }.count()
    return Streak(days, isTodayLogged)
}
