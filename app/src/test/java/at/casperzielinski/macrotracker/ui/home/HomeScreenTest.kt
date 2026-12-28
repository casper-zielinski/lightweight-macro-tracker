package at.casperzielinski.macrotracker.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.DayGroup
import at.casperzielinski.macrotracker.domain.DayRow
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.Section
import at.casperzielinski.macrotracker.domain.sum
import at.casperzielinski.macrotracker.domain.toGroups
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun displaysDayTotalsWeekStripAndEntries() {
        val today = LocalDate.of(2026, 12, 25)
        val logs = SampleData.logs(today)
        var clickedLogId: Long? = null
        var selectedDate: LocalDate? = null
        var nextWeekClicked = false

        composeRule.setContent {
            MacroTrackerTheme {
                HomeScreen(
                    state = HomeUiState(
                        today = today,
                        selectedDate = today,
                        entries = logs,
                        totalMacros = logs.map { it.item.macros }.sum(),
                    ),
                    onSelectDate = { selectedDate = it },
                    onPreviousWeek = {},
                    onNextWeek = { nextWeekClicked = true },
                    onGoToToday = {},
                    onAddFood = {},
                    onEntryClick = { clickedLogId = it.id },
                    onDeleteEntry = {},
                )
            }
        }

        composeRule.onNodeWithText("calories consumed").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Breakfast"))
        composeRule.onNodeWithText("Breakfast").assertIsDisplayed()
        composeRule.onNodeWithText("Breakfast").performClick()
        assertEquals(logs.first().id, clickedLogId)

        composeRule.onNodeWithText("Sat").performClick()
        assertEquals(LocalDate.of(2026, 12, 26), selectedDate)

        composeRule.onNodeWithContentDescription("Next week").performClick()
        assertTrue(nextWeekClicked)
    }

    @Test
    fun showsEmptyStateAndTodayButtonOnFutureDate() {
        val today = LocalDate.of(2026, 12, 25)
        var wentToToday = false

        composeRule.setContent {
            MacroTrackerTheme {
                HomeScreen(
                    state = HomeUiState(
                        today = today,
                        selectedDate = today.plusDays(2),
                    ),
                    onSelectDate = {},
                    onPreviousWeek = {},
                    onNextWeek = {},
                    onGoToToday = { wentToToday = true },
                    onAddFood = {},
                    onEntryClick = {},
                    onDeleteEntry = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("No meals logged yet"))
        composeRule.onNodeWithText("No meals logged yet").assertIsDisplayed()
        composeRule.onNodeWithText("Today").performClick()
        assertTrue(wentToToday)
    }

    @Test
    fun addSectionTakesANewNameOrASuggestion() {
        val added = mutableListOf<String>()
        setSections(suggestions = listOf("Breakfast"), onAddSection = { added += it })

        openAddSection()
        composeRule.onNode(hasSetTextAction()).performTextInput("Pre workout")
        composeRule.onNodeWithText("OK").performClick()
        openAddSection()
        composeRule.onNodeWithText("Breakfast").performClick()

        assertEquals(listOf("Pre workout", "Breakfast"), added)
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun longPressDragsAnItemIntoASection() {
        var groups: List<DayGroup>? = null
        var clicks = 0
        setSections(sections = listOf(morning, evening), entries = listOf(egg), onEntryClick = { clicks++ }) { groups = it.toGroups() }

        drag("Egg", distance = 60f)

        assertEquals(listOf(DayGroup(null, emptyList()), DayGroup(1, listOf(17)), DayGroup(2, emptyList())), groups)
        assertEquals(0, clicks)
    }

    @Test
    @Config(qualifiers = "w400dp-h1200dp")
    fun longPressDragsASectionWithItsItems() {
        var groups: List<DayGroup>? = null
        setSections(sections = listOf(morning, evening), entries = listOf(egg.copy(sectionId = 2))) { groups = it.toGroups() }

        drag("Evening", distance = -60f)

        assertEquals(listOf(DayGroup(null, emptyList()), DayGroup(2, listOf(17)), DayGroup(1, emptyList())), groups)
    }

    private val today = LocalDate.of(2026, 12, 25)
    private val morning = Section(1, today, "Morning")
    private val evening = Section(2, today, "Evening")
    private val egg = SampleData.logs(today).last()

    private fun openAddSection() {
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Add section"))
        composeRule.onNodeWithText("Add section").performSemanticsAction(SemanticsActions.OnClick)
    }

    /** Zieht nach einem langen Druck um [distance] Pixel (hier gleich dp) nach unten. */
    private fun drag(from: String, distance: Float) {
        val start = composeRule.onNodeWithText(from).fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput {
            down(start)
            advanceEventTime(1_000)
            repeat(20) { moveBy(Offset(0f, distance / 20), delayMillis = 32) }
            repeat(5) { moveBy(Offset.Zero, delayMillis = 32) }
            up()
        }
        composeRule.waitForIdle()
    }

    private fun setSections(
        sections: List<Section> = emptyList(),
        entries: List<LogItem> = emptyList(),
        suggestions: List<String> = emptyList(),
        onAddSection: (String) -> Unit = {},
        onEntryClick: (LogItem) -> Unit = {},
        onArrange: (List<DayRow>) -> Unit = {},
    ) = composeRule.setContent {
        MacroTrackerTheme {
            HomeScreen(
                state = HomeUiState(
                    today = today,
                    selectedDate = today,
                    entries = entries,
                    sections = sections,
                    sectionSuggestions = suggestions,
                ),
                onSelectDate = {},
                onPreviousWeek = {},
                onNextWeek = {},
                onGoToToday = {},
                onAddFood = {},
                onEntryClick = onEntryClick,
                onDeleteEntry = {},
                onAddSection = onAddSection,
                onArrange = onArrange,
            )
        }
    }

    @Test
    fun swipeLeftTriggersDeleteCallback() {
        val today = LocalDate.of(2026, 12, 25)
        val logs = SampleData.logs(today)
        var deletedId: Long? = null

        composeRule.setContent {
            MacroTrackerTheme {
                HomeScreen(
                    state = HomeUiState(
                        today = today,
                        selectedDate = today,
                        entries = logs,
                        totalMacros = logs.map { it.item.macros }.sum(),
                    ),
                    onSelectDate = {},
                    onPreviousWeek = {},
                    onNextWeek = {},
                    onGoToToday = {},
                    onAddFood = {},
                    onEntryClick = {},
                    onDeleteEntry = { deletedId = it.id },
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Breakfast"))
        composeRule.onNodeWithText("Breakfast").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(logs.first().id, deletedId)
    }
}
