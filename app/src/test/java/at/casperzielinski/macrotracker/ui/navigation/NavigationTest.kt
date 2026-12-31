package at.casperzielinski.macrotracker.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.MacroTrackerApp
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.portions
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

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
    @Config(qualifiers = "w400dp-h1200dp")
    fun doubleTapOnAddInPickerAddsTheFoodOnce() {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        val templateId = runBlocking {
            val oats = SampleData.oats.copy(id = container.foods.saveFood(SampleData.oats.copy(id = 0)))
            container.foods.saveFood(SampleData.egg.copy(id = 0))
            container.meals.saveTemplate(
                Meal(name = "Breakfast", portions = listOf(Portion(food = oats, grams = 80.0)), isTemplate = true),
            )
        }
        val target = MealDetailTarget.Template(templateId)
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(initialBackStack = listOf(HomeRoute, MealDetailRoute(target)))
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Add missing food items").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Add missing food items").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("Add Egg").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.mainClock.autoAdvance = false
        val add = composeRule.onNodeWithContentDescription("Add Egg")
        val click = checkNotNull(add.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        composeRule.runOnUiThread { click() }
        repeat(5) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.runOnUiThread { click() }
        composeRule.mainClock.autoAdvance = true

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("Swap Egg").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Swap Egg").assertCountEquals(1)
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun mealFromRecentsShowsItsFoodsAndIsLoggedAsACopy() {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        val today = LocalDate.of(2026, 12, 28)
        val yesterday = today.minusDays(1)
        logBreakfast(yesterday)
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(initialBackStack = listOf(HomeRoute, AddFoodRoute(today.toEpochDay())))
            }
        }
        waitForText("Breakfast")
        composeRule.onNodeWithText("Breakfast").performClick()

        waitForText("Meal servings")
        composeRule.onNodeWithContentDescription("Swap Oats").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Swap Egg").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Increase meal servings").performClick()
        composeRule.onNodeWithText("Log Now").performClick()

        waitForText("calories consumed")
        val grams = { date: LocalDate ->
            runBlocking { container.logs.observeDay(date).first() }.entries.single().item.portions.map { it.grams }
        }
        assertEquals(listOf(160.0, 120.0), grams(today))
        assertEquals(listOf(80.0, 60.0), grams(yesterday))
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun mealFromRecentsCanBeAddedToYourMeal() {
        val today = LocalDate.of(2026, 12, 28)
        logBreakfast(today.minusDays(1))
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(initialBackStack = listOf(HomeRoute, AddFoodRoute(today.toEpochDay())))
            }
        }
        waitForText("Breakfast")
        composeRule.onNodeWithText("Breakfast").performClick()
        waitForText("Meal servings")
        composeRule.onNodeWithText("Add to Meal").performClick()

        waitForText("Quick Save")
        composeRule.onNodeWithText("Quick Save").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun mealInPickerShowsItsFoodsAndIsAddedToTheOpenMeal() {
        val today = LocalDate.of(2026, 12, 28)
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        logBreakfast(today.minusDays(1))
        val logId = runBlocking {
            val rice = SampleData.rice.copy(id = container.foods.saveFood(SampleData.rice.copy(id = 0)))
            container.logs.log(today, Portion(food = rice, grams = 100.0))
        }
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(initialBackStack = listOf(HomeRoute, MealDetailRoute(MealDetailTarget.Log(logId))))
            }
        }
        waitForText("Add missing food items")
        composeRule.onNodeWithText("Add missing food items").performClick()
        waitForText("Breakfast")
        composeRule.onNodeWithText("Breakfast").performClick()
        waitForText("Meal servings")
        composeRule.onNodeWithContentDescription("Remove Egg").performClick()
        composeRule.onNodeWithText("Add").performClick()

        waitForText("Save meal")
        composeRule.onNodeWithContentDescription("Swap Rice").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Swap Oats").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Swap Egg").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun foodCreatedInPickerIsAddedToTheOpenMeal() {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        logBreakfast(LocalDate.of(2026, 12, 28))
        val logId = runBlocking { container.logs.observeRecents().first() }.single().id
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(initialBackStack = listOf(HomeRoute, MealDetailRoute(MealDetailTarget.Log(logId))))
            }
        }
        waitForText("Add missing food items")
        composeRule.onNodeWithText("Add missing food items").performClick()
        waitForText("Search foods and meals…")
        composeRule.onNode(hasSetTextAction()).performTextInput("Mango")
        waitForText("Create Food")
        composeRule.onNodeWithText("Create Food").performClick()

        // Der gesuchte Name steht schon im Formular.
        waitForText("Mango")
        composeRule.onNodeWithText("Calories").performTextInput("60")
        composeRule.onNodeWithText("Create Food").performClick()

        waitForText("Save meal")
        composeRule.onNodeWithContentDescription("Swap Mango").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Swap Oats").assertIsDisplayed()
        assertTrue(runBlocking { container.foods.observeFoods().first() }.any { it.name == "Mango" })
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun plusOfASectionLogsIntoIt() {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        val today = LocalDate.now()
        val section = runBlocking {
            container.foods.saveFood(SampleData.egg.copy(id = 0))
            container.logs.addSection(today, "Morning")
        }
        composeRule.setContent { MacroTrackerTheme { MacroTrackerNavHost() } }

        waitForText("Morning")
        composeRule.onNodeWithContentDescription("Log to Morning").performClick()
        waitForText("Egg")
        composeRule.onNodeWithContentDescription("Log Egg now").performClick()

        waitForText("calories consumed")
        assertEquals(section, runBlocking { container.logs.observeDay(today).first() }.entries.single().sectionId)
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
    }

    private fun logBreakfast(date: LocalDate) = runBlocking {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        val oats = SampleData.oats.copy(id = container.foods.saveFood(SampleData.oats.copy(id = 0)))
        val egg = SampleData.egg.copy(id = container.foods.saveFood(SampleData.egg.copy(id = 0)))
        val portions = listOf(Portion(food = oats, grams = 80.0), Portion(food = egg, grams = 60.0))
        container.logs.log(date, Meal(name = "Breakfast", portions = portions, isTemplate = false))
    }

    @Test
    fun deletingAFoodAsksFirstAndGoesBack() {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        val foodId = runBlocking { container.foods.saveFood(SampleData.oats.copy(id = 0)) }
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(initialBackStack = listOf(HomeRoute, EditFoodRoute(foodId)))
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("Delete").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Delete").performClick()
        assertTrue(runBlocking { container.foods.getFood(foodId) } != null)
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("calories consumed").fetchSemanticsNodes().isNotEmpty()
        }
        assertNull(runBlocking { container.foods.getFood(foodId) })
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

    @Test
    fun widgetAddFoodSignalKeepsYourMealOfAnotherDay() {
        val container = ApplicationProvider.getApplicationContext<MacroTrackerApp>().container
        runBlocking { container.foods.saveFood(SampleData.egg.copy(id = 0)) }
        var signal by mutableIntStateOf(0)
        val tomorrow = AddFoodRoute(LocalDate.now().plusDays(1).toEpochDay())
        composeRule.setContent {
            MacroTrackerTheme {
                MacroTrackerNavHost(
                    initialBackStack = listOf(HomeRoute, tomorrow),
                    openAddFoodSignal = signal,
                )
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("Add Egg to meal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Add Egg to meal").performClick()
        composeRule.onNodeWithText("Quick Save").assertIsDisplayed()

        composeRule.runOnIdle { signal++ }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Quick Save").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Quick Save").assertIsDisplayed()
    }
}
