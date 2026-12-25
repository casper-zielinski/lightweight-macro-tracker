package at.casperzielinski.macrotracker.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun navigatesFromHomeToAddFoodAndBack() {
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost()
            }
        }

        composeRule.onNodeWithText("Daily Macros").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add food").performClick()

        composeRule.onAllNodesWithText("Log Food").onFirst().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Daily Macros").assertIsDisplayed()
    }

    @Test
    fun navigatesFromHomeToMealDetailAndBack() {
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost()
            }
        }

        composeRule.onNodeWithText("Meal Details").performClick()

        composeRule.onAllNodesWithText("Meal Details").onFirst().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Daily Macros").assertIsDisplayed()
    }

    @Test
    fun doubleTapBackDuringTransitionDoesNotCrash() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost()
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithContentDescription("Add food").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.mainClock.advanceTimeBy(100)
        val backButtons = composeRule.onAllNodesWithContentDescription("Back")
        if (backButtons.fetchSemanticsNodes().isNotEmpty()) {
            backButtons.onFirst().performClick()
        }
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithText("Daily Macros").assertIsDisplayed()
    }

    @Test
    fun doubleTapAddFoodDoesNotPushDuplicateRoute() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost()
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithContentDescription("Add food").performClick()
        composeRule.mainClock.advanceTimeBy(100)
        val addButtons = composeRule.onAllNodesWithContentDescription("Add food")
        if (addButtons.fetchSemanticsNodes().isNotEmpty()) {
            addButtons.onFirst().performClick()
        }
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithText("Daily Macros").assertIsDisplayed()
    }
}
