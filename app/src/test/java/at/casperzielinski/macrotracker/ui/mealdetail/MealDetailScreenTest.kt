package at.casperzielinski.macrotracker.ui.mealdetail

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.ui.addfood.AddFoodEntry
import at.casperzielinski.macrotracker.ui.addfood.AddFoodUiState
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealDetailScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val breakfastState = MealDetailUiState(
        isTemplate = false,
        name = SampleData.breakfast.name.orEmpty(),
        portions = SampleData.breakfast.portions,
        hasChanges = false,
    )

    @Test
    fun displaysFoodsAndInvokesEditSwapAddAndSaveCallbacks() {
        var editedFoodId: Long? = null
        var swappedPortionId: Long? = null
        var addedMissing = false
        var saved = false

        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = breakfastState,
                    onBack = {},
                    onRename = {},
                    onSetGrams = { _, _ -> },
                    onSetServings = { _, _ -> },
                    onEditFood = { editedFoodId = it },
                    onSwapPortion = { swappedPortionId = it },
                    onRemovePortion = {},
                    onAddFoodItem = { addedMissing = true },
                    onSave = { saved = true },
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Oats"))
        composeRule.onNodeWithText("Oats").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Edit Oats").performClick()
        assertEquals(SampleData.oats.id, editedFoodId)

        composeRule.onNodeWithContentDescription("Swap Oats").performClick()
        assertEquals(SampleData.breakfast.portions.first().id, swappedPortionId)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Add missing food items"))
        composeRule.onNodeWithText("Add missing food items").performClick()
        assertTrue(addedMissing)

        composeRule.onNodeWithText("Save meal").performClick()
        assertTrue(saved)
    }

    @Test
    fun mealServingsCanBeSteppedAndTyped() {
        var servings: Double? = null

        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = breakfastState,
                    onBack = {},
                    onRename = {},
                    onSetGrams = { _, _ -> },
                    onSetServings = { _, _ -> },
                    onEditFood = {},
                    onSwapPortion = {},
                    onRemovePortion = {},
                    onAddFoodItem = {},
                    onSave = {},
                    onSetMealServings = { servings = it },
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Meal servings"))
        composeRule.onNodeWithContentDescription("Increase meal servings").performClick()
        assertEquals(2.0, servings!!, 1e-9)
        composeRule.onNodeWithContentDescription("Decrease meal servings").performClick()
        assertEquals(0.5, servings!!, 1e-9)

        composeRule.onNodeWithText("1").performClick()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("1,5")
        composeRule.onNodeWithText("OK").performClick()
        assertEquals(1.5, servings!!, 1e-9)
    }

    @Test
    fun amountDialogStepsGramsBy25AndServingsLikeTheMeal() {
        var grams: Double? = null
        var servings: Double? = null

        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = breakfastState,
                    onBack = {},
                    onRename = {},
                    onSetGrams = { _, g -> grams = g },
                    onSetServings = { _, s -> servings = s },
                    onEditFood = {},
                    onSwapPortion = {},
                    onRemovePortion = {},
                    onAddFoodItem = {},
                    onSave = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Oats"))
        openAmountOf("Oats")
        composeRule.onNodeWithContentDescription("Increase amount").performClick()
        composeRule.onNodeWithText("OK").performClick()
        assertEquals(105.0, grams!!, 1e-9)

        openAmountOf("Oats")
        composeRule.onAllNodesWithText("Servings").onFirst().performClick()
        composeRule.onNodeWithContentDescription("Decrease amount").performClick()
        composeRule.onNodeWithText("OK").performClick()
        assertEquals(0.5, servings!!, 1e-9)
    }

    @Test
    fun amountDialogSupportsGramsAndServings() {
        var updatedGrams: Pair<Long, Double>? = null
        var updatedServings: Pair<Long, Double>? = null

        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = breakfastState,
                    onBack = {},
                    onRename = {},
                    onSetGrams = { id, g -> updatedGrams = id to g },
                    onSetServings = { id, s -> updatedServings = id to s },
                    onEditFood = {},
                    onSwapPortion = {},
                    onRemovePortion = {},
                    onAddFoodItem = {},
                    onSave = {},
                )
            }
        }

        val oatsPortion = SampleData.breakfast.portions.first()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Oats"))
        openAmountOf("Oats")

        // Default is grams; enter comma decimal
        composeRule.onNodeWithText("80").performTextClearance()
        composeRule.onNodeWithText("Amount").performTextInput("120,5")
        composeRule.onNodeWithText("OK").performClick()
        assertEquals(oatsPortion.id to 120.5, updatedGrams)

        // Open again and switch to servings
        openAmountOf("Oats")
        composeRule.onAllNodesWithText("Servings").onFirst().performClick()
        composeRule.onNodeWithText("0.8").performTextClearance()
        composeRule.onNodeWithText("OK").assertIsNotEnabled()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextInput("2,5")
        composeRule.onNodeWithText("OK").assertIsEnabled().performClick()
        assertEquals(oatsPortion.id to 2.5, updatedServings)
    }

    @Test
    fun backWithUnsavedChangesShowsSaveDiscardCancelDialog() {
        var backCalled = false
        var saveCalled = false

        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = breakfastState.copy(hasChanges = true),
                    onBack = { backCalled = true },
                    onRename = {},
                    onSetGrams = { _, _ -> },
                    onSetServings = { _, _ -> },
                    onEditFood = {},
                    onSwapPortion = {},
                    onRemovePortion = {},
                    onAddFoodItem = {},
                    onSave = { saveCalled = true },
                )
            }
        }

        // Cancel stays on screen
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Unsaved changes").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertFalse(backCalled)
        assertFalse(saveCalled)

        // Save calls onSave
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertTrue(saveCalled)
        assertFalse(backCalled)

        // Discard calls onBack
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        assertTrue(backCalled)
    }

    @Test
    fun backWithoutChangesClosesImmediately() {
        var backCalled = false

        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = breakfastState.copy(hasChanges = false),
                    onBack = { backCalled = true },
                    onRename = {},
                    onSetGrams = { _, _ -> },
                    onSetServings = { _, _ -> },
                    onEditFood = {},
                    onSwapPortion = {},
                    onRemovePortion = {},
                    onAddFoodItem = {},
                    onSave = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertTrue(backCalled)
    }

    @Test
    fun pickFoodScreenShowsSingleSwapActionButton() {
        val entry = AddFoodEntry("food:2", SampleData.breakfast.portions.last())
        var pickedName: String? = null

        composeRule.setContent {
            MacroTrackerTheme {
                PickFoodScreen(
                    state = AddFoodUiState(date = LocalDate.of(2026, 12, 25), entries = listOf(entry)),
                    isSwap = true,
                    onBack = {},
                    onQueryChange = {},
                    onPick = { pickedName = it.name },
                )
            }
        }

        composeRule.onNodeWithText("Swap Food").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Swap with Egg").performClick()
        assertEquals("Egg", pickedName)
    }

    @Test
    fun deletingATemplateAsksFirst() {
        var deletes = 0
        setDeletableScreen(breakfastState.copy(isTemplate = true)) { deletes++ }

        composeRule.onNodeWithContentDescription("Delete").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(0, deletes)

        composeRule.onNodeWithContentDescription("Delete").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(1, deletes)
    }

    @Test
    fun aLoggedMealHasNoDeleteButton() {
        setDeletableScreen(breakfastState) {}

        composeRule.onNodeWithContentDescription("Delete").assertDoesNotExist()
    }

    /** Ohne echten Tipp: Auf dem kleinen Test-Display kann die Karte hinter der unteren Leiste liegen. */
    private fun openAmountOf(food: String) {
        composeRule.onNodeWithText(food).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun setDeletableScreen(state: MealDetailUiState, onDelete: () -> Unit) {
        composeRule.setContent {
            MacroTrackerTheme {
                MealDetailScreen(
                    state = state,
                    onBack = {},
                    onRename = {},
                    onSetGrams = { _, _ -> },
                    onSetServings = { _, _ -> },
                    onEditFood = {},
                    onSwapPortion = {},
                    onRemovePortion = {},
                    onAddFoodItem = {},
                    onSave = {},
                    onDelete = onDelete,
                )
            }
        }
    }
}
