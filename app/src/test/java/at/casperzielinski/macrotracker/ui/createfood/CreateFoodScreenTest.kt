package at.casperzielinski.macrotracker.ui.createfood

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreateFoodScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rendersFieldsAndInvokesCallbacks() {
        var name by mutableStateOf("")
        var saved = false

        composeRule.setContent {
            MacroTrackerTheme {
                CreateFoodForm(
                    state = CreateFoodUiState(name = name),
                    onNameChange = { name = it },
                    onReferenceGramsChange = {},
                    onKcalChange = {},
                    onProteinChange = {},
                    onCarbsChange = {},
                    onFatChange = {},
                    onSave = { saved = true },
                )
            }
        }

        composeRule.onNodeWithText("Food name").performTextInput("Oats")
        composeRule.onNodeWithText("Create Food").performScrollTo().performClick()

        assertEquals("Oats", name)
        assertTrue(saved)
    }

    @Test
    fun editModeShowsPrefilledValuesAndSaveChangesButton() {
        composeRule.setContent {
            MacroTrackerTheme {
                CreateFoodForm(
                    state = CreateFoodUiState(
                        isEditMode = true,
                        name = "Chicken Breast",
                        referenceGrams = "100",
                        kcal = "110",
                        proteinG = "23.1",
                        carbsG = "0",
                        fatG = "1.9",
                    ),
                    onNameChange = {},
                    onReferenceGramsChange = {},
                    onKcalChange = {},
                    onProteinChange = {},
                    onCarbsChange = {},
                    onFatChange = {},
                    onSave = {},
                )
            }
        }

        composeRule.onNodeWithText("Chicken Breast").assertIsDisplayed()
        composeRule.onNodeWithText("23.1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save Changes").performScrollTo().assertIsDisplayed()
    }
}
