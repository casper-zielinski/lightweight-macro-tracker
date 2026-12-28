package at.casperzielinski.macrotracker.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Temporär: Material-Dialog ganz ohne App-Code. */
@RunWith(AndroidJUnit4::class)
class DialogProbeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun plainDialogSmallScreen() = check()

    @Test
    @Config(qualifiers = "w411dp-h891dp-420dpi")
    fun plainDialogPhoneScreen() = check()

    private fun check() {
        composeRule.setContent {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                text = { OutlinedTextField(value = "80", onValueChange = {}, modifier = Modifier.fillMaxWidth()) },
            )
        }
        composeRule.onNodeWithText("80").assertExists()
    }
}
