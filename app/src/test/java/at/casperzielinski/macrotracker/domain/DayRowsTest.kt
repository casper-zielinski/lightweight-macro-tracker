package at.casperzielinski.macrotracker.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DayRowsTest {
    private val date = LocalDate.of(2026, 12, 28)
    private val oats = Food(1, "Oats", 100.0, Macros(370.0, 13.5, 58.7, 7.0))
    private val morning = Section(1, date, "Morning")
    private val evening = Section(2, date, "Evening")
    private val rows = dayRows(
        entries = listOf(log(1), log(2, section = 2), log(3, section = 1), log(4, section = 1), log(5, section = 99)),
        sections = listOf(morning, evening),
    )

    @Test
    fun entriesWithoutSectionComeFirst() {
        // Section 99 gibt es nicht (mehr), der Eintrag darf trotzdem nicht verschwinden.
        assertEquals(listOf("log:1", "log:5", "section:1", "log:3", "log:4", "section:2", "log:2"), rows.keys())
    }

    @Test
    fun entryMovesOneRowAndChangesItsSection() {
        val inMorning = rows.move("log:5", down = true)
        assertEquals(listOf("log:1", "section:1", "log:5", "log:3", "log:4", "section:2", "log:2"), inMorning.keys())
        assertEquals(DayGroup(1, listOf(5, 3, 4)), inMorning.toGroups()[1])

        assertEquals(rows, inMorning.move("log:5", down = false))
    }

    @Test
    fun sectionMovesWithItsEntries() {
        val swapped = listOf("log:1", "log:5", "section:2", "log:2", "section:1", "log:3", "log:4")

        assertEquals(swapped, rows.move("section:1", down = true).keys())
        assertEquals(swapped, rows.move("section:2", down = false).keys())
    }

    @Test
    fun nothingMovesPastTheEnds() {
        assertEquals(rows, rows.move("log:1", down = false))
        assertEquals(rows, rows.move("log:2", down = true))
        assertEquals(rows, rows.move("section:1", down = false))
        assertEquals(rows, rows.move("section:2", down = true))
        assertEquals(rows, rows.move("unknown", down = true))
    }

    @Test
    fun groupsKeepEmptySections() {
        val groups = dayRows(listOf(log(1, section = 2)), listOf(morning, evening)).toGroups()

        assertEquals(listOf(DayGroup(null, emptyList()), DayGroup(1, emptyList()), DayGroup(2, listOf(1))), groups)
    }

    private fun log(id: Long, section: Long? = null) =
        LogItem(id, date, Instant.EPOCH, Portion(food = oats, grams = 50.0), sectionId = section)

    private fun List<DayRow>.keys() = map { it.key }
}
