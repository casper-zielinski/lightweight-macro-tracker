package at.casperzielinski.macrotracker.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
}
