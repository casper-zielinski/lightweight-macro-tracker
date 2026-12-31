package at.casperzielinski.macrotracker.ui.streak

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.domain.GolemForm
import at.casperzielinski.macrotracker.domain.Streak
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h850dp")
class StreakActionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resetNeedsAConfirmation() {
        var streak by mutableStateOf(Streak(23, isTodayLogged = true))
        var resets = 0
        composeRule.setContent {
            MacroTrackerTheme {
                StreakActionContent(streak = streak, onReset = { resets++; streak = Streak() })
            }
        }

        composeRule.onNodeWithContentDescription("Streak: 23 days").performClick()
        composeRule.onNodeWithText("23 days").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Magma form").assertExists()
        composeRule.onNodeWithText("Storm form in 7 days").assertExists()

        composeRule.onNodeWithText("Reset streak").performScrollTo().performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(0, resets)

        composeRule.onNodeWithText("Reset streak").performScrollTo().performClick()
        composeRule.onNodeWithText("Reset").performClick()
        assertEquals(1, resets)
        composeRule.onNodeWithText("0 days").assertExists()
        composeRule.onNodeWithText("Stone form").assertExists()
        composeRule.onNodeWithText("Reset streak").assertIsNotEnabled()

        composeRule.onNodeWithText("Close").performScrollTo().performClick()
        composeRule.onNodeWithText("Stone form").assertDoesNotExist()
    }

    @Test
    fun remindsWhenNothingIsLoggedToday() {
        composeRule.setContent { MacroTrackerTheme { StreakActionContent(Streak(1, isTodayLogged = false), onReset = {}) } }

        composeRule.onNodeWithContentDescription("Streak: 1 day").performClick()

        composeRule.onNodeWithText("Nothing logged today yet.", substring = true).assertExists()
    }

    @Test
    fun everyFormCanBeDrawn() {
        var form by mutableStateOf(GolemForm.Stone)
        composeRule.setContent {
            Column {
                GolemScene(form)
                GolemHead(form)
            }
        }
        GolemForm.entries.forEach {
            form = it
            composeRule.waitForIdle()
        }
    }

    /** Ein Tippfehler in den Pfaden würde sonst erst an Tag 240 auffallen. */
    @Test
    fun everyPathIsValid() {
        GolemForm.entries.map { it.art }.forEach { art ->
            val build = art.build
            val paths = (art.scene + art.crest + art.onBody + art.behind + art.inFront).map { it.path } +
                (build.legs + build.body + build.arms).map { it.path } +
                listOf(build.shadow, build.cracks, build.armCracks, build.core, build.eyes)
            paths.forEach { assertTrue(it, PathParser().parsePathString(it).toNodes().size > 1) }
        }
    }
}
