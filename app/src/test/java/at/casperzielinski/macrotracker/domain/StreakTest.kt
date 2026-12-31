package at.casperzielinski.macrotracker.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreakTest {
    private val zone = ZoneId.of("Europe/Vienna")
    private val today = LocalDate.of(2026, 12, 31)
    private val clock = Clock.fixed(today.atTime(20, 0).atZone(zone).toInstant(), zone)

    @Test
    fun countsDaysInARowUpToToday() {
        assertEquals(Streak(3, isTodayLogged = true), streak(logged(0), logged(1), logged(2), logged(4)))
    }

    @Test
    fun staysAliveUntilTodayIsOver() {
        assertEquals(Streak(2, isTodayLogged = false), streak(logged(1), logged(2)))
    }

    @Test
    fun oneMissedDayResetsToZero() {
        assertEquals(Streak(0, isTodayLogged = false), streak(logged(2), logged(3), logged(4)))
        assertEquals(1, streak(logged(0), logged(2), logged(3)).days)
        assertEquals(Streak(), streak())
    }

    @Test
    fun plannedDaysDoNotCountYet() {
        assertEquals(0, streak(logged(-1), logged(-2)).days)
        assertEquals(1, streak(logged(-1), logged(0)).days)
    }

    @Test
    fun afterAResetOnlyNewLogsCount() {
        val noon = today.atTime(12, 0).atZone(zone).toInstant()
        val before = arrayOf(logged(1), logged(2), logged(0, hour = 9))

        assertEquals(0, streak(*before, resetAt = noon).days)
        assertEquals(1, streak(logged(1), logged(2), logged(0, hour = 18), resetAt = noon).days)
        // Gestern nach dem Reset nachgetragen: Das holt die alte Streak nicht zurück.
        val backfilled = LoggedDay(today.minusDays(1), noon.plusSeconds(60))
        assertEquals(0, streak(backfilled, resetAt = noon).days)
    }

    @Test
    fun stagesFollowTheStreak() {
        assertEquals(DinoStage.Hatchling, DinoStage.of(0))
        assertEquals(DinoStage.Hatchling, DinoStage.of(2))
        assertEquals(DinoStage.Nestling, DinoStage.of(3))
        assertEquals(DinoStage.Sprinter, DinoStage.of(14))
        assertEquals(DinoStage.Eclipse, DinoStage.of(365))
        assertEquals(DinoStage.KingRex, DinoStage.of(366))
        assertEquals(DinoStage.KingRex, DinoStage.of(1_000))
        assertEquals(DinoStage.Hunter, DinoStage.Sprinter.next)
        assertNull(DinoStage.KingRex.next)
        assertEquals(366, streak(*Array(366) { logged(it) }).days)
    }

    private fun logged(daysAgo: Int, hour: Int = 8): LoggedDay {
        val date = today.minusDays(daysAgo.toLong())
        return LoggedDay(date, date.atTime(hour, 0).atZone(zone).toInstant())
    }

    private fun streak(vararg days: LoggedDay, resetAt: Instant? = null) = streakOf(days.toList(), resetAt, clock)
}
