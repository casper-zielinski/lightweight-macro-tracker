package at.casperzielinski.macrotracker.ui.addfood

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodUiState
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodViewModel
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddFoodScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val oatsEntry = AddFoodEntry("food:1", Portion(1, SampleData.oats, 80.0), today)

    @Test
    fun bluePlusAddsToMealAndGreenPlusQuickLogs() {
        var addedItem: Item? = null
        var loggedItem: Item? = null

        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(date = today, entries = listOf(oatsEntry)),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.Home,
                    onSelectTab = {},
                    onBack = {},
                    onQueryChange = {},
                    onAddToMeal = { addedItem = it },
                    onQuickLog = { loggedItem = it },
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {},
                    onQuickSave = {},
                    onOpenTemplate = {},
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Add Oats to meal").performClick()
        assertEquals(oatsEntry.item, addedItem)

        composeRule.onNodeWithContentDescription("Log Oats now").performClick()
        assertEquals(oatsEntry.item, loggedItem)
    }

    @Test
    fun tappingEntryOpensAmountDialogWithCommaDecimalSupport() {
        var loggedItem: Item? = null

        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(date = today, entries = listOf(oatsEntry)),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.Home,
                    onSelectTab = {},
                    onBack = {},
                    onQueryChange = {},
                    onAddToMeal = {},
                    onQuickLog = { loggedItem = it },
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {},
                    onQuickSave = {},
                    onOpenTemplate = {},
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }

        composeRule.onNodeWithText("Oats").performClick()
        composeRule.onNodeWithText("80").performTextClearance()
        composeRule.onNodeWithText("Amount").performTextInput("125,5")
        composeRule.onNodeWithText("Log Now").performClick()

        val portion = loggedItem as Portion
        assertEquals(125.5, portion.grams, 1e-9)
    }

    @Test
    fun yourMealBarSupportsNamingAndQuickSave() {
        var savedName: String? = null
        var quickSaved = false
        var mealName by mutableStateOf("")

        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(
                        date = today,
                        entries = listOf(oatsEntry),
                        yourMeal = YourMeal(
                            name = mealName,
                            portions = listOf(Portion(1, SampleData.oats, 80.0)),
                        ),
                    ),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.Home,
                    onSelectTab = {},
                    onBack = {},
                    onQueryChange = {},
                    onAddToMeal = {},
                    onQuickLog = {},
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {
                        mealName = it
                        savedName = it
                    },
                    onQuickSave = { quickSaved = true },
                    onOpenTemplate = {},
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }

        composeRule.onNodeWithText("Your Meal").assertIsDisplayed()
        composeRule.onNodeWithText("Your Meal").performClick()
        composeRule.onNodeWithText("Meal name").performTextInput("Morning Oats")
        composeRule.onNodeWithText("OK").performClick()

        assertEquals("Morning Oats", savedName)
        composeRule.onNodeWithText("Morning Oats").assertIsDisplayed()

        composeRule.onNodeWithText("Quick Save").performClick()
        assertTrue(quickSaved)
    }

    @Test
    fun myMealsTabShowsTemplatesWithPlusButtonsAndOpensTemplateDetail() {
        val breakfast = SampleData.breakfast
        val templateEntry = AddFoodEntry("template:${breakfast.id}", breakfast)
        var addedItem: Item? = null
        var loggedItem: Item? = null
        var openedTemplateId: Long? = null

        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(
                        date = today,
                        myMeals = listOf(templateEntry),
                    ),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.MyMeals,
                    onSelectTab = {},
                    onBack = {},
                    onQueryChange = {},
                    onAddToMeal = { addedItem = it },
                    onQuickLog = { loggedItem = it },
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {},
                    onQuickSave = {},
                    onOpenTemplate = { openedTemplateId = it },
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }

        composeRule.onNodeWithText("Breakfast").assertIsDisplayed()
        composeRule.onNodeWithText("Oats, Egg").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Add Breakfast to meal").performClick()
        assertEquals(breakfast, addedItem)

        composeRule.onNodeWithContentDescription("Log Breakfast now").performClick()
        assertEquals(breakfast, loggedItem)

        composeRule.onNodeWithText("Breakfast").performClick()
        assertEquals(breakfast.id, openedTemplateId)
    }

    @Test
    fun myMealsTabShowsEmptyStateWhenNoTemplatesExist() {
        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(date = today, myMeals = emptyList()),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.MyMeals,
                    onSelectTab = {},
                    onBack = {},
                    onQueryChange = {},
                    onAddToMeal = {},
                    onQuickLog = {},
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {},
                    onQuickSave = {},
                    onOpenTemplate = {},
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }

        composeRule.onNodeWithText("No saved meals yet").assertIsDisplayed()
    }

    @Test
    fun greenPlusKeepsScreenOpenWhenYourMealHasItemsAndClosesOnQuickSave() {
        val repository = FakeRepository()
        runBlocking { repository.saveFood(SampleData.oats) }
        val addFoodViewModel = AddFoodViewModel(
            date = today,
            foodRepository = repository,
            mealRepository = repository,
            logRepository = repository,
            savedState = SavedStateHandle(),
        )
        val createFoodViewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        val snackbarHostState = SnackbarHostState()
        val shownMessages = mutableListOf<String>()
        var closed = false

        composeRule.setContent {
            MacroTrackerTheme {
                LaunchedEffect(snackbarHostState.currentSnackbarData) {
                    snackbarHostState.currentSnackbarData?.visuals?.message?.let { shownMessages += it }
                }
                AddFoodRouteContent(
                    addFoodViewModel = addFoodViewModel,
                    createFoodViewModel = createFoodViewModel,
                    onBack = {},
                    onLogged = { closed = true },
                    onOpenTemplate = {},
                    snackbarHostState = snackbarHostState,
                )
            }
        }

        // Put Oats in Your Meal, then quick-log Oats with green +
        composeRule.onNodeWithContentDescription("Add Oats to meal").performClick()
        composeRule.onNodeWithText("Your Meal").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Log Oats now").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        assertEquals(1, runBlocking { repository.observeDay(today).first().entries.size })
        assertFalse(closed)
        composeRule.onNodeWithText("Your Meal").assertIsDisplayed()
        assertEquals(listOf("Logged"), shownMessages)

        // Quick Save empties Your Meal and closes the screen
        composeRule.onNodeWithText("Quick Save").performClick()
        composeRule.waitForIdle()

        assertTrue(closed)
        assertEquals(2, runBlocking { repository.observeDay(today).first().entries.size })
    }

    @Test
    fun greenPlusClosesScreenWhenYourMealIsEmpty() {
        val repository = FakeRepository()
        runBlocking { repository.saveFood(SampleData.oats) }
        val addFoodViewModel = AddFoodViewModel(
            date = today,
            foodRepository = repository,
            mealRepository = repository,
            logRepository = repository,
            savedState = SavedStateHandle(),
        )
        val createFoodViewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        var closed = false

        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodRouteContent(
                    addFoodViewModel = addFoodViewModel,
                    createFoodViewModel = createFoodViewModel,
                    onBack = {},
                    onLogged = { closed = true },
                    onOpenTemplate = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Log Oats now").performClick()
        composeRule.waitForIdle()

        assertTrue(closed)
    }

    @Test
    fun createdMealIsLoggedAndClosesScreen() {
        val repository = FakeRepository()
        val addFoodViewModel = AddFoodViewModel(
            date = today,
            foodRepository = repository,
            mealRepository = repository,
            logRepository = repository,
            savedState = SavedStateHandle(),
        )
        val createFoodViewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        var closed = false

        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodRouteContent(
                    addFoodViewModel = addFoodViewModel,
                    createFoodViewModel = createFoodViewModel,
                    onBack = {},
                    onLogged = { closed = true },
                    onOpenTemplate = {},
                )
            }
        }

        composeRule.runOnUiThread {
            createFoodViewModel.setName("Lasagne")
            createFoodViewModel.setKcal("500")
        }
        composeRule.onNodeWithText("Create").performClick()
        composeRule.onNodeWithText("Create Meal").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(closed)
        assertEquals(1, runBlocking { repository.observeDay(today).first().entries.size })
        assertEquals(1, runBlocking { repository.observeTemplates().first().size })
    }

    @Test
    fun backArrowAsksBeforeDiscardingYourMeal() {
        var backs = 0
        setScreenWithBack(YourMeal(portions = listOf(SampleData.breakfast.portions.first()))) { backs++ }

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Discard your meal?").assertIsDisplayed()
        assertEquals(0, backs)

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Discard your meal?").assertDoesNotExist()
        assertEquals(0, backs)

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun systemBackAsksBeforeDiscardingYourMeal() {
        var backs = 0
        val dispatcher = setScreenWithBack(YourMeal(portions = listOf(SampleData.breakfast.portions.first()))) { backs++ }

        composeRule.runOnUiThread { dispatcher().onBackPressed() }

        composeRule.onNodeWithText("Discard your meal?").assertIsDisplayed()
        assertEquals(0, backs)
    }

    @Test
    fun backClosesImmediatelyWhenYourMealIsEmpty() {
        var backs = 0
        val dispatcher = setScreenWithBack(YourMeal()) { backs++ }

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
        composeRule.onNodeWithText("Discard your meal?").assertDoesNotExist()
        assertFalse(composeRule.runOnUiThread { dispatcher().hasEnabledCallbacks() })
    }

    private fun setScreenWithBack(yourMeal: YourMeal, onBack: () -> Unit): () -> OnBackPressedDispatcher {
        lateinit var dispatcher: OnBackPressedDispatcher
        composeRule.setContent {
            dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(date = today, yourMeal = yourMeal),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.Home,
                    onSelectTab = {},
                    onBack = onBack,
                    onQueryChange = {},
                    onAddToMeal = {},
                    onQuickLog = {},
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {},
                    onQuickSave = {},
                    onOpenTemplate = {},
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }
        return { dispatcher }
    }

    @Test
    fun amountDialogOpensEditFood() {
        var editedFoodId: Long? = null
        composeRule.setContent {
            MacroTrackerTheme {
                AddFoodScreen(
                    state = AddFoodUiState(
                        date = today,
                        entries = listOf(AddFoodEntry("food:1", Portion(1, SampleData.oats, 80.0))),
                    ),
                    createFoodState = CreateFoodUiState(),
                    selectedTab = AddFoodTab.Home,
                    onSelectTab = {},
                    onBack = {},
                    onQueryChange = {},
                    onAddToMeal = {},
                    onQuickLog = {},
                    onRemoveFromMeal = {},
                    onSetYourMealGrams = { _, _ -> },
                    onSetMealName = {},
                    onQuickSave = {},
                    onOpenTemplate = {},
                    onEditFood = { editedFoodId = it },
                    onCreateNameChange = {},
                    onCreateReferenceGramsChange = {},
                    onCreateKcalChange = {},
                    onCreateProteinChange = {},
                    onCreateCarbsChange = {},
                    onCreateFatChange = {},
                    onCreateFoodSave = {},
                )
            }
        }

        composeRule.onNodeWithText("Oats").performClick()
        composeRule.onNodeWithContentDescription("Edit Oats").performClick()

        assertEquals(SampleData.oats.id, editedFoodId)
    }
}
