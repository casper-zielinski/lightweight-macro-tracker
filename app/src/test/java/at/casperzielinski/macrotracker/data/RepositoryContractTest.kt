package at.casperzielinski.macrotracker.data

import at.casperzielinski.macrotracker.domain.DayGroup
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.FoodRepository
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.Section
import at.casperzielinski.macrotracker.domain.dayRows
import at.casperzielinski.macrotracker.domain.portions
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gilt für das Room- und das Fake-Repository, damit sich beide gleich verhalten. */
abstract class RepositoryContractTest {
    protected abstract val foods: FoodRepository
    protected abstract val meals: MealRepository
    protected abstract val logs: LogRepository

    private val today = LocalDate.of(2026, 12, 25)
    private val yesterday = today.minusDays(1)

    // Foods

    @Test
    fun savedFoodCanBeRead() = runTest {
        val id = foods.saveFood(oats)

        assertEquals(oats.copy(id = id), foods.getFood(id))
        assertEquals(listOf(oats.copy(id = id)), foods.observeFoods().first())
    }

    @Test
    fun foodsAreSortedByNameIgnoringCase() = runTest {
        listOf("rice", "Äpfel", "Oats", "banana").forEach { foods.saveFood(oats.copy(name = it)) }

        assertEquals(listOf("Äpfel", "banana", "Oats", "rice"), foods.observeFoods().first().map { it.name })
    }

    @Test
    fun editingFoodChangesPastDays() = runTest {
        val food = save(oats)
        logs.log(yesterday, Portion(food = food, grams = 100.0))

        foods.saveFood(food.copy(macrosPerReference = Macros(400.0, 10.0, 60.0, 8.0)))

        assertEquals(400.0, logs.observeDay(yesterday).first().totalMacros.kcal, 1e-9)
    }

    @Test
    fun unusedFoodIsDeleted() = runTest {
        val food = save(oats)

        foods.deleteFood(food.id)

        assertNull(foods.getFood(food.id))
        assertTrue(foods.observeFoods(includeHidden = true).first().isEmpty())
    }

    @Test
    fun loggedFoodIsOnlyHidden() = runTest {
        val food = save(oats)
        logs.log(today, Portion(food = food, grams = 50.0))

        foods.deleteFood(food.id)

        assertTrue(foods.observeFoods().first().isEmpty())
        assertEquals(listOf(food), foods.observeFoods(includeHidden = true).first())
        assertEquals(185.0, logs.observeDay(today).first().totalMacros.kcal, 1e-9)
    }

    @Test
    fun foodUsedInTemplateIsOnlyHidden() = runTest {
        val food = save(oats)
        meals.saveTemplate(meal("Breakfast", Portion(food = food, grams = 50.0)))

        foods.deleteFood(food.id)

        assertTrue(foods.observeFoods().first().isEmpty())
        assertEquals(1, meals.observeTemplates().first().single().portions.size)
    }

    @Test
    fun editingHiddenFoodKeepsItHidden() = runTest {
        val food = save(oats)
        logs.log(today, Portion(food = food, grams = 50.0))
        foods.deleteFood(food.id)

        foods.saveFood(food.copy(name = "Oat flakes"))

        assertTrue(foods.observeFoods().first().isEmpty())
        assertEquals("Oat flakes", foods.getFood(food.id)?.name)
    }

    @Test
    fun lastUsedGramsComeFromTheLatestLog() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        logs.log(today, Portion(food = oats, grams = 50.0))
        logs.log(yesterday, meal(null, Portion(food = oats, grams = 80.0)))
        meals.saveTemplate(meal("Breakfast", Portion(food = egg, grams = 120.0)))

        assertEquals(mapOf(oats.id to 80.0), foods.observeLastUsedGrams().first())
    }

    // Vorlagen

    @Test
    fun templateCanBeSavedAndOverwritten() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        val id = meals.saveTemplate(meal("Breakfast", Portion(food = oats, grams = 50.0)))

        val sameId = meals.saveTemplate(
            Meal(id, "Big breakfast", listOf(Portion(food = egg, grams = 120.0), Portion(food = oats, grams = 80.0)), true),
        )

        assertEquals(id, sameId)
        val saved = meals.observeTemplates().first().single()
        assertEquals("Big breakfast", saved.name)
        assertTrue(saved.isTemplate)
        assertEquals(listOf("Egg" to 120.0, "Oats" to 80.0), saved.content())
        assertEquals(saved, meals.getTemplate(id))
    }

    @Test
    fun templatesAreSortedByName() = runTest {
        val food = save(oats)
        listOf("lunch", "Breakfast").forEach { meals.saveTemplate(meal(it, Portion(food = food, grams = 1.0))) }

        assertEquals(listOf("Breakfast", "lunch"), meals.observeTemplates().first().map { it.name })
    }

    @Test
    fun deletingTemplateKeepsLoggedCopies() = runTest {
        val template = saveTemplate("Breakfast", Portion(food = save(oats), grams = 50.0))
        logs.log(today, template)

        meals.deleteTemplate(template.id)

        assertTrue(meals.observeTemplates().first().isEmpty())
        assertEquals("Breakfast", logs.observeDay(today).first().entries.single().item.name)
    }

    @Test
    fun loggedMealIsNoTemplate() = runTest {
        val template = saveTemplate("Breakfast", Portion(food = save(oats), grams = 50.0))
        logs.log(today, template)

        val copy = logs.observeDay(today).first().entries.single().item as Meal

        assertFalse(copy.isTemplate)
        assertNotEquals(template.id, copy.id)
        assertNull(meals.getTemplate(copy.id))
        assertEquals(1, meals.observeTemplates().first().size)
    }

    // Logs

    @Test
    fun singlePortionStaysAPortion() = runTest {
        logs.log(today, Portion(food = save(oats), grams = 50.0))

        val item = logs.observeDay(today).first().entries.single().item

        assertTrue(item is Portion)
        assertEquals(listOf("Oats" to 50.0), item.content())
    }

    @Test
    fun dayOnlyContainsItsOwnEntriesInLogOrder() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        logs.log(today, Portion(food = oats, grams = 1.0))
        logs.log(yesterday, Portion(food = oats, grams = 2.0))
        logs.log(today, Portion(food = egg, grams = 3.0))

        val day = logs.observeDay(today).first()

        assertEquals(today, day.date)
        assertEquals(listOf("Oats", "Egg"), day.entries.map { it.item.name })
        assertTrue(day.entries.all { it.date == today })
    }

    @Test
    fun editingALogChangesNeitherTemplateNorOtherDays() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        val template = saveTemplate("Breakfast", Portion(food = oats, grams = 50.0))
        logs.log(yesterday, template)
        val id = logs.log(today, template)

        logs.updateLog(id, meal("Changed", Portion(food = egg, grams = 120.0)))

        val changed = logs.getLog(id)!!
        assertEquals("Changed", changed.item.name)
        assertEquals(listOf("Egg" to 120.0), changed.item.content())
        assertEquals(today, changed.date)
        assertEquals(template, meals.getTemplate(template.id))
        assertEquals(listOf("Oats" to 50.0), logs.observeDay(yesterday).first().entries.single().item.content())
    }

    @Test
    fun editingATemplateDoesNotChangeLogs() = runTest {
        val template = saveTemplate("Breakfast", Portion(food = save(oats), grams = 50.0))
        logs.log(today, template)

        meals.saveTemplate(template.copy(portions = template.portions.map { it.copy(grams = 500.0) }))

        assertEquals(listOf("Oats" to 50.0), logs.observeDay(today).first().entries.single().item.content())
    }

    @Test
    fun updateCanTurnAPortionIntoAMealAndKeepsItsPosition() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        val id = logs.log(today, Portion(food = oats, grams = 50.0))
        logs.log(today, Portion(food = egg, grams = 60.0))

        logs.updateLog(id, meal(null, Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)))

        val first = logs.observeDay(today).first().entries.first()
        assertEquals(id, first.id)
        assertEquals(listOf("Oats" to 50.0, "Egg" to 60.0), first.item.content())
    }

    @Test
    fun updatingAMissingLogDoesNothing() = runTest {
        logs.updateLog(42, Portion(food = save(oats), grams = 50.0))

        assertNull(logs.getLog(42))
    }

    @Test
    fun deletedLogCanBeRestoredAtItsOldPosition() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        val id = logs.log(today, meal("Breakfast", Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)))
        logs.log(today, Portion(food = egg, grams = 60.0))
        val before = logs.observeDay(today).first()
        val deleted = logs.getLog(id)!!

        logs.deleteLog(id)
        assertEquals(1, logs.observeDay(today).first().entries.size)
        logs.restoreLog(deleted)

        val after = logs.observeDay(today).first()
        assertEquals(before.entries.map { it.id to it.loggedAt }, after.entries.map { it.id to it.loggedAt })
        assertEquals(deleted.item.content(), after.entries.first().item.content())
        assertEquals("Breakfast", after.entries.first().item.name)
    }

    @Test
    fun emptyMealsCannotBeSaved() = runTest {
        assertNotNull(runCatching { logs.log(today, meal("Empty")) }.exceptionOrNull())
        assertNotNull(runCatching { meals.saveTemplate(meal("Empty")) }.exceptionOrNull())
        assertTrue(logs.observeDay(today).first().entries.isEmpty())
    }

    @Test
    fun loggedDaysKnowTheirLastLog() = runTest {
        val food = save(oats)
        logs.log(today, Portion(food = food, grams = 1.0))
        logs.log(yesterday, Portion(food = food, grams = 1.0))
        val last = logs.getLog(logs.log(today, Portion(food = food, grams = 1.0)))!!

        val days = logs.observeLoggedDays().first()
        assertEquals(listOf(yesterday, today), days.map { it.date })
        assertEquals(last.loggedAt, days.last().lastLoggedAt)
    }

    // Sections

    @Test
    fun itemsAreLoggedAtTheEndOfTheirSection() = runTest {
        val food = save(oats)
        val section = logs.addSection(today, "Morning")
        logs.addSection(yesterday, "Other day")
        val first = logs.log(today, Portion(food = food, grams = 1.0), section)
        val loose = logs.log(today, Portion(food = food, grams = 2.0))
        val second = logs.log(today, Portion(food = food, grams = 3.0), section)

        val day = logs.observeDay(today).first()
        assertEquals(listOf(Section(section, today, "Morning")), day.sections)
        assertEquals(listOf("log:$loose", "section:$section", "log:$first", "log:$second"), rowsOf(today))
    }

    @Test
    fun missingOrForeignSectionIsIgnored() = runTest {
        val food = save(oats)
        val other = logs.addSection(yesterday, "Other day")

        logs.log(today, Portion(food = food, grams = 1.0), other)
        logs.log(today, Portion(food = food, grams = 1.0), 999)

        assertEquals(listOf(null, null), logs.observeDay(today).first().entries.map { it.sectionId })
    }

    @Test
    fun arrangementIsStoredAndKeptByNewLogs() = runTest {
        val food = save(oats)
        val a = logs.log(today, Portion(food = food, grams = 1.0))
        val b = logs.log(today, Portion(food = food, grams = 2.0))
        val c = logs.log(today, Portion(food = food, grams = 3.0))
        val morning = logs.addSection(today, "Morning")
        val evening = logs.addSection(today, "Evening")

        logs.arrangeDay(
            today,
            listOf(DayGroup(null, listOf(c)), DayGroup(evening, listOf(b, a)), DayGroup(morning, emptyList())),
        )
        val d = logs.log(today, Portion(food = food, grams = 4.0), evening)
        val e = logs.log(today, Portion(food = food, grams = 5.0))

        assertEquals(
            listOf("log:$c", "log:$e", "section:$evening", "log:$b", "log:$a", "log:$d", "section:$morning"),
            rowsOf(today),
        )
    }

    @Test
    fun deletingASectionKeepsItsItems() = runTest {
        val food = save(oats)
        val section = logs.addSection(today, "Morning")
        val inside = logs.log(today, Portion(food = food, grams = 1.0), section)
        val loose = logs.log(today, Portion(food = food, grams = 2.0))
        val deleted = logs.getLog(inside)!!

        logs.deleteSection(section)
        assertEquals(listOf("log:$loose", "log:$inside"), rowsOf(today))

        // Undo für einen Eintrag, dessen Section es nicht mehr gibt.
        logs.deleteLog(inside)
        logs.restoreLog(deleted)
        assertNull(logs.getLog(inside)!!.sectionId)
    }

    @Test
    fun undoPutsAnItemBackIntoItsSection() = runTest {
        val food = save(oats)
        val section = logs.addSection(today, "Morning")
        val first = logs.log(today, Portion(food = food, grams = 1.0), section)
        logs.log(today, Portion(food = food, grams = 2.0), section)
        val before = rowsOf(today)
        val deleted = logs.getLog(first)!!

        logs.deleteLog(first)
        logs.restoreLog(deleted)

        assertEquals(before, rowsOf(today))
    }

    @Test
    fun sectionNamesAreSuggestedNewestFirst() = runTest {
        val id = logs.addSection(yesterday, "Mornin")
        logs.addSection(yesterday, "Evening")
        logs.renameSection(id, "Morning")
        logs.addSection(today, "Morning")

        assertEquals(listOf("Morning", "Evening"), logs.observeSectionNames().first())
        assertEquals(listOf("Morning"), logs.observeSectionNames(limit = 1).first())
    }

    private suspend fun rowsOf(date: LocalDate) =
        logs.observeDay(date).first().let { day -> dayRows(day.entries, day.sections).map { it.key } }

    // Recents

    @Test
    fun recentsAreNewestFirstWithoutDuplicates() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        logs.log(today, Portion(food = oats, grams = 50.0))
        logs.log(today, meal(null, Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)))
        logs.log(yesterday, Portion(food = egg, grams = 60.0))
        logs.log(yesterday, Portion(food = oats, grams = 80.0))
        logs.log(today, meal(null, Portion(food = egg, grams = 120.0), Portion(food = oats, grams = 40.0)))

        val recents = logs.observeRecents().first().map { it.item.content() }

        assertEquals(
            listOf(listOf("Egg" to 120.0, "Oats" to 40.0), listOf("Oats" to 80.0), listOf("Egg" to 60.0)),
            recents,
        )
    }

    @Test
    fun recentsRespectLimitAndSkipHiddenFoods() = runTest {
        val oats = save(oats)
        val egg = save(egg)
        logs.log(today, Portion(food = egg, grams = 60.0))
        logs.log(today, meal("Breakfast", Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)))
        logs.log(today, Portion(food = oats, grams = 50.0))
        foods.deleteFood(oats.id)

        assertEquals(listOf("Breakfast", "Egg"), logs.observeRecents().first().map { it.item.name })
        assertEquals(listOf("Breakfast"), logs.observeRecents(limit = 1).first().map { it.item.name })
    }

    private suspend fun save(food: Food) = food.copy(id = foods.saveFood(food))

    private suspend fun saveTemplate(name: String, vararg portions: Portion) =
        meals.getTemplate(meals.saveTemplate(meal(name, *portions)))!!

    private fun meal(name: String?, vararg portions: Portion) =
        Meal(name = name, portions = portions.toList(), isTemplate = false)

    private fun Item.content() = portions.map { it.name to it.grams }

    protected companion object {
        val oats = Food(name = "Oats", referenceGrams = 100.0, macrosPerReference = Macros(370.0, 13.5, 58.7, 7.0))
        val egg = Food(name = "Egg", referenceGrams = 60.0, macrosPerReference = Macros(90.0, 7.5, 0.6, 6.6))
    }
}

/** Jeder Aufruf ist eine Sekunde später, damit die Log-Reihenfolge eindeutig ist. */
class TickingClock(private var now: Instant = Instant.parse("2026-12-25T10:00:00Z")) : Clock() {
    override fun instant(): Instant = now.also { now = it.plusSeconds(1) }
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
}
