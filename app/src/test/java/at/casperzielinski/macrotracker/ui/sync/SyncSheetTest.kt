package at.casperzielinski.macrotracker.ui.sync

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.sync.PendingChange
import at.casperzielinski.macrotracker.sync.SharedFood
import at.casperzielinski.macrotracker.sync.SharedLog
import at.casperzielinski.macrotracker.sync.SharedPortion
import at.casperzielinski.macrotracker.sync.User
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 31)
    private val calls = mutableListOf<String>()
    private val callbacks = SyncCallbacks(
        onSendCode = { calls += "send $it" },
        onSignIn = { calls += "code $it" },
        onToggle = { calls += "toggle $it" },
        onAdd = { calls += "add" },
        onHide = { calls += "hide" },
        onUpload = { calls += "upload" },
        onSelectDay = { calls += "day $it" },
    )

    @Test
    fun asksForTheEmailFirst() {
        show { SyncSheetContent(SyncUiState(day = today), callbacks) }
        composeRule.onNodeWithText("Send code").assertIsNotEnabled()
        composeRule.onNode(hasSetTextAction()).performTextInput("casper@example.com")
        click("Send code")
        assertEquals(listOf("send casper@example.com"), calls)
    }

    @Test
    fun thenForTheCodeAndExplainsErrors() {
        show { SyncSheetContent(SyncUiState(day = today, codeSentTo = "a@b.c", error = SyncError.WrongCode), callbacks) }
        composeRule.onNodeWithText("This code is wrong or has expired.").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("123456")
        click("Sign in")
        assertEquals(listOf("code 123456"), calls)
    }

    @Test
    fun showsWhatIsNewAndWhatIsOnlyHere() {
        val state = SyncUiState(
            day = today,
            user = User("u", "casper@example.com"),
            incoming = listOf(item("1", "Skyr bowl", LogSource.WEB), item("2", "Salad", LogSource.WEB)),
            otherDays = mapOf(today.plusDays(1) to 2),
            pending = listOf(PendingChange(item("3", "Oats bowl", LogSource.PHONE), PendingChange.Kind.Changed)),
            skipped = setOf("2"),
        )
        show { SyncSheetContent(state, callbacks) }

        composeRule.onNodeWithText("Changed · 50g", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("Logged on this phone", useUnmergedTree = true).assertExists()
        listOf("Skyr bowl", "Add to my log", "Hide unselected", "Upload", "Fri, Jan 1 (2)").forEach(::click)
        assertEquals(listOf("toggle 1", "add", "hide", "upload", "day 2027-01-01"), calls)
    }

    @Test
    fun explainsChangesFromTheWebApp() {
        val state = SyncUiState(
            day = today,
            user = User("u", "casper@example.com"),
            incoming = listOf(item("1", "Oats bowl", LogSource.PHONE), item("2", "Salad", LogSource.PHONE)),
            changed = setOf("1", "2"),
            conflicts = setOf("2"),
            skipped = setOf("2"),
        )
        show { SyncSheetContent(state, callbacks) }

        composeRule.onNodeWithText("Changed online · 50g", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Changed online and here · 50g", useUnmergedTree = true).assertExists()
        listOf("Update my log", "Dismiss unselected").forEach(::click)
        assertEquals(listOf("add", "hide"), calls)
    }

    private fun show(content: @Composable () -> Unit) = composeRule.setContent { MacroTrackerTheme { content() } }

    private fun click(text: String) {
        composeRule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun item(id: String, name: String, source: LogSource) = SharedLog(
        id, "2026-12-31", 0, source, null, name,
        listOf(SharedPortion(50.0, SharedFood("f", "Oats", 100.0, 372.0, 13.5, 58.7, 7.0))),
    )
}
