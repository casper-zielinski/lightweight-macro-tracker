package at.casperzielinski.macrotracker.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.sum
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun displaysDayTotalsWeekStripAndEntries() {
        val today = LocalDate.of(2026, 12, 25)
        val logs = SampleData.logs(today)
        var clickedLogId: Long? = null
        var selectedDate: LocalDate? = null
        var nextWeekClicked = false

        composeRule.setContent {
            MacroTrackerTheme {
                HomeScreen(
                    state = HomeUiState(
                        today = today,
                        selectedDate = today,
                        entries = logs,
                        totalMacros = logs.map { it.item.macros }.sum(),
                    ),
                    onSelectDate = { selectedDate = it },
                    onPreviousWeek = {},
                    onNextWeek = { nextWeekClicked = true },
                    onGoToToday = {},
                    onAddFood = {},
                    onEntryClick = { clickedLogId = it.id },
                    onDeleteEntry = {},
                )
            }
        }

        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Breakfast"))
        composeRule.onNodeWithText("Breakfast").assertIsDisplayed()
        composeRule.onNodeWithText("Breakfast").performClick()
        assertEquals(logs.first().id, clickedLogId)

        composeRule.onNodeWithText("Sat").performClick()
        assertEquals(LocalDate.of(2026, 12, 26), selectedDate)

        composeRule.onNodeWithContentDescription("Next week").performClick()
        assertTrue(nextWeekClicked)
    }

    @Test
    fun showsEmptyStateAndTodayButtonOnFutureDate() {
        val today = LocalDate.of(2026, 12, 25)
        var wentToToday = false

        composeRule.setContent {
            MacroTrackerTheme {
                HomeScreen(
                    state = HomeUiState(
                        today = today,
                        selectedDate = today.plusDays(2),
                    ),
                    onSelectDate = {},
                    onPreviousWeek = {},
                    onNextWeek = {},
                    onGoToToday = { wentToToday = true },
                    onAddFood = {},
                    onEntryClick = {},
                    onDeleteEntry = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("No meals logged yet"))
        composeRule.onNodeWithText("No meals logged yet").assertIsDisplayed()
        composeRule.onNodeWithText("Today").performClick()
        assertTrue(wentToToday)
    }

    @Test
    fun swipeLeftTriggersDeleteCallback() {
        val today = LocalDate.of(2026, 12, 25)
        val logs = SampleData.logs(today)
        var deletedId: Long? = null

        composeRule.setContent {
            MacroTrackerTheme {
                HomeScreen(
                    state = HomeUiState(
                        today = today,
                        selectedDate = today,
                        entries = logs,
                        totalMacros = logs.map { it.item.macros }.sum(),
                    ),
                    onSelectDate = {},
                    onPreviousWeek = {},
                    onNextWeek = {},
                    onGoToToday = {},
                    onAddFood = {},
                    onEntryClick = {},
                    onDeleteEntry = { deletedId = it.id },
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Breakfast"))
        composeRule.onNodeWithText("Breakfast").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(logs.first().id, deletedId)
    }
}
