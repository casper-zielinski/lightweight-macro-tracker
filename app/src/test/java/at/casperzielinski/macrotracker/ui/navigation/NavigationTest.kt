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
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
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

        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add food").performClick()

        composeRule.onAllNodesWithText("Log Food").onFirst().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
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

        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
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

        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
    }

    @Test
    fun doubleTapBackOnDeepStackPopsOnlyCallingScreen() {
        composeRule.mainClock.autoAdvance = false
        val today = LocalDate.of(2026, 12, 25).toEpochDay()
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(
                    initialBackStack = listOf(
                        HomeRoute,
                        AddFoodRoute(today),
                        PickFoodRoute(target = MealDetailTarget.Log(1L), swapPortionId = 1L),
                    ),
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onAllNodesWithText("Swap Food").onFirst().assertIsDisplayed()

        // Double-tap Back on top PickFoodRoute during transition: only PickFoodRoute pops, AddFoodRoute remains
        composeRule.onAllNodesWithContentDescription("Back").onFirst().performClick()
        composeRule.mainClock.advanceTimeBy(50)
        val backDuringTransition = composeRule.onAllNodesWithContentDescription("Back")
        if (backDuringTransition.fetchSemanticsNodes().size > 1) {
            backDuringTransition[1].performClick()
        } else if (backDuringTransition.fetchSemanticsNodes().isNotEmpty()) {
            // Even if the same exiting PickFoodRoute Back button is tapped again, it won't pop AddFoodRoute
            backDuringTransition.onFirst().performClick()
        }
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onAllNodesWithText("Log Food").onFirst().assertIsDisplayed()
    }

    @Test
    fun widgetAddFoodSignalOpensLogFoodOverHome() {
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(openAddFoodSignal = 1)
            }
        }

        composeRule.onAllNodesWithText("Log Food").onFirst().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
    }
}
