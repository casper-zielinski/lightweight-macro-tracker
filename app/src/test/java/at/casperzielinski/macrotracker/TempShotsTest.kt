package at.casperzielinski.macrotracker

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.domain.Section
import at.casperzielinski.macrotracker.domain.sum
import at.casperzielinski.macrotracker.sync.PendingChange
import at.casperzielinski.macrotracker.sync.SharedFood
import at.casperzielinski.macrotracker.sync.SharedLog
import at.casperzielinski.macrotracker.sync.SharedPortion
import at.casperzielinski.macrotracker.sync.User
import at.casperzielinski.macrotracker.ui.home.HomeScreen
import at.casperzielinski.macrotracker.ui.home.HomeUiState
import at.casperzielinski.macrotracker.ui.sync.SyncButton
import at.casperzielinski.macrotracker.ui.sync.SyncCallbacks
import at.casperzielinski.macrotracker.ui.sync.SyncSheetContent
import at.casperzielinski.macrotracker.ui.sync.SyncUiState
import at.casperzielinski.macrotracker.ui.streak.StreakActionContent
import at.casperzielinski.macrotracker.domain.Streak
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.io.File
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w384dp-h854dp-xhdpi")
class TempShotsTest {
    @get:Rule
    val rule = createComposeRule()
    private val today = LocalDate.of(2026, 12, 31)

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { MacroTrackerTheme { content() } }
        rule.waitForIdle()
        val file = File("build/reports/shots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun item(id: String, name: String?, source: LogSource, section: String?, kcal: Double) = SharedLog(
        id, "2026-12-31", 0, source, section, name, listOf(SharedPortion(100.0, SharedFood("f", "Banana, peeled", 100.0, kcal, 28.0, 38.0, 5.0))),
    )

    @Test
    fun home() = shot("home") {
        val logs = SampleData.logs(today).mapIndexed { i, l -> if (i > 0) l.copy(sectionId = 1, source = if (i == 1) LogSource.WEB else LogSource.PHONE) else l }
        HomeScreen(
            state = HomeUiState(today, today.minusDays(1), entries = logs, sections = listOf(Section(1, today, "Lunch")), totalMacros = logs.map { it.item.macros }.sum()),
            onSelectDate = {}, onPreviousWeek = {}, onNextWeek = {}, onGoToToday = {}, onAddFood = {}, onEntryClick = {}, onDeleteEntry = {},
            newOnlineCount = 3,
            topBarActions = {
                StreakActionContent(Streak(23, true), {})
                SyncButton(3) {}
                at.casperzielinski.macrotracker.backup.BackupMenu()
            },
        )
    }

    @Test
    fun email() = shot("email") { Surface { SyncSheetContent(SyncUiState(today), SyncCallbacks()) } }

    @Test
    fun code() = shot("code") { Surface { SyncSheetContent(SyncUiState(today, codeSentTo = "casper@example.com"), SyncCallbacks()) } }

    @Test
    fun sheet() = shot("sheet") {
        Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer) {
            SyncSheetContent(
                SyncUiState(
                    today, User("u", "casper@example.com"),
                    incoming = listOf(item("1", "Skyr berry bowl", LogSource.WEB, "Breakfast", 310.0), item("2", null, LogSource.WEB, null, 89.0)),
                    otherDays = mapOf(today.plusDays(1) to 2, today.plusDays(2) to 1),
                    pending = listOf(PendingChange(item("3", "Oats with 2% milk", LogSource.PHONE, "Breakfast", 520.0), PendingChange.Kind.Changed), PendingChange(item("4", "Chicken, rice and veggies", LogSource.PHONE, null, 720.0), PendingChange.Kind.New)),
                    skipped = setOf("2"), newCount = 5,
                ),
                SyncCallbacks(),
            )
        }
    }
}
