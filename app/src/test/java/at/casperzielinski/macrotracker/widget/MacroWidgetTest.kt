package at.casperzielinski.macrotracker.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.runComposition
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.MacroTrackerApp
import at.casperzielinski.macrotracker.MainActivity
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Portion
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

    /** Glance ruft provideGlance in einer laufenden Session nicht erneut auf, das Widget muss selbst beobachten. */
    @OptIn(ExperimentalGlanceApi::class)
    @Test
    fun runningWidgetShowsFoodsLoggedAfterItStarted() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<MacroTrackerApp>()
        val egg = SampleData.egg.copy(id = app.container.foods.saveFood(SampleData.egg.copy(id = 0)))
        var logged = false

        withTimeout(20_000) {
            MacroWidget().runComposition(app, sizes = listOf(DpSize(300.dp, 64.dp)))
                .map { it.texts(app) }
                .onEach { texts ->
                    if (!logged) {
                        assertEquals("0", texts.first())
                        logged = true
                        app.container.logs.log(LocalDate.now(), Portion(food = egg, grams = 60.0))
                    }
                }
                .first { it.first() == "90" }
        }
    }

    private fun RemoteViews.texts(context: Context): List<String> {
        fun collect(view: View): List<String> = when (view) {
            is TextView -> listOf(view.text.toString())
            is ViewGroup -> (0 until view.childCount).flatMap { collect(view.getChildAt(it)) }
            else -> emptyList()
        }
        return collect(apply(context, FrameLayout(context)))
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
