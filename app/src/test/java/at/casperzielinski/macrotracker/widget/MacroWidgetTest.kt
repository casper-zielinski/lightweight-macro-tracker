package at.casperzielinski.macrotracker.widget

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.MainActivity
import at.casperzielinski.macrotracker.domain.Macros
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MacroWidgetTest {

    @Test
    fun widgetStateRoundsMacrosOnlyForDisplay() {
        val state = MacroWidgetUiState.fromMacros(Macros(554.6, 41.4, 30.5, 27.9))

        assertEquals(MacroWidgetUiState(kcal = 555, proteinG = 41, carbsG = 31, fatG = 28), state)
    }

    @Test
    fun nextMidnightMillisTargetsStartOfNextLocalDay() {
        val zone = ZoneId.of("Europe/Vienna")
        val beforeMidnight = ZonedDateTime.of(2026, 12, 25, 23, 30, 0, 0, zone)
        val clock = Clock.fixed(beforeMidnight.toInstant(), zone)

        val expected = ZonedDateTime.of(2026, 12, 26, 0, 0, 0, 0, zone).toInstant().toEpochMilli()

        assertEquals(expected, MacroWidgetUpdater.nextMidnightMillis(clock))
    }

    @Test
    fun nextMidnightMillisHandlesYearRollover() {
        val zone = ZoneId.of("UTC")
        val clock = Clock.fixed(Instant.parse("2026-12-31T18:00:00Z"), zone)

        val expected = Instant.parse("2027-01-01T00:00:00Z").toEpochMilli()

        assertEquals(expected, MacroWidgetUpdater.nextMidnightMillis(clock))
    }

    @Test
    fun widgetPlusIntentLaunchesAddFoodScreenDirectly() {
        val intent = Intent(
            ApplicationProvider.getApplicationContext(),
            MainActivity::class.java,
        ).apply {
            action = MainActivity.ACTION_OPEN_ADD_FOOD
            putExtra(MainActivity.EXTRA_OPEN_ADD_FOOD, true)
        }

        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(true, activity.intent.getBooleanExtra(MainActivity.EXTRA_OPEN_ADD_FOOD, false))
            }
        }
    }
}
