package at.casperzielinski.macrotracker.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.RoomFoodRepository
import at.casperzielinski.macrotracker.data.RoomLogRepository
import at.casperzielinski.macrotracker.data.RoomMealRepository
import at.casperzielinski.macrotracker.data.TickingClock
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.domain.DayLog
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.LogSource
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomBackupRepositoryTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val source = Device()
    private val target = Device()

    @After
    fun close() {
        source.database.close()
        target.database.close()
    }

    @Test
    fun roundtripRestoresEverything() = runTest {
        source.fill()

        target.backup.import(source.backup.export())

        assertEquals(source.content(), target.content())
        assertEquals(1, target.foods.observeFoods().first().size)
        assertEquals(2, target.foods.observeFoods(includeHidden = true).first().size)
    }

    @Test
    fun importReplacesExistingData() = runTest {
        source.fill()
        target.fill()
        target.logs.log(today, Portion(food = target.foods.observeFoods().first().first(), grams = 1.0))
        assertNotEquals(source.content(), target.content())

        target.backup.import(source.backup.export())

        assertEquals(source.content(), target.content())
    }

    @Test
    fun appKeepsWorkingAfterImport() = runTest {
        source.fill()
        target.backup.import(source.backup.export())

        val food = target.foods.observeFoods().first().single()
        target.logs.log(today, Portion(food = food, grams = 5.0))

        assertEquals(3, target.logs.observeDay(today).first().entries.size)
    }

    /** `web-export.json` stammt aus dem Export der Web App (`web/src/backup.ts`). */
    @Test
    fun exportOfTheWebAppCanBeImported() = runTest {
        target.backup.import(checkNotNull(javaClass.getResource("/web-export.json")).readText())

        val day = target.logs.observeDay(LocalDate.of(2026, 12, 31)).first()
        assertEquals(5, day.entries.size)
        assertEquals(listOf("Breakfast"), day.sections.map { it.name })
        assertEquals(1786, day.totalMacros.kcal.roundToInt())
        assertEquals(6, target.meals.observeTemplates().first().size)
        // Ab Version 3 bleibt bekannt, was in der Web App geloggt wurde.
        assertEquals(setOf(LogSource.WEB), day.entries.map { it.source }.toSet())
        assertEquals(day.entries.map { it.uuid }, day.entries.map { UUID.fromString(it.uuid).toString() })
    }

    /** Backups der Version 2 kennen weder UUID noch Herkunft. */
    @Test
    fun olderBackupsGetNewUuids() = runTest {
        source.fill()
        val old = source.backup.export()
            .replace("\"version\": 3", "\"version\": 2")
            .replace(Regex(",\\s*\"uuid\": \"[^\"]*\""), "")

        target.backup.import(old)

        val before = source.logs.observeDay(today).first().entries
        val after = target.logs.observeDay(today).first().entries
        assertEquals(before.size, after.size)
        assertEquals(after.size, after.map { it.uuid }.toSet().size)
        assertTrue((before.map { it.uuid } intersect after.map { it.uuid }.toSet()).isEmpty())
    }

    @Test
    fun emptyBackupCanBeImported() = runTest {
        target.fill()

        target.backup.import(source.backup.export())

        assertTrue(target.foods.observeFoods(includeHidden = true).first().isEmpty())
    }

    @Test
    fun backupsOfVersion1CanStillBeImported() = runTest {
        target.backup.import(
            """{"version":1,"foods":[{"id":1,"name":"Oats","referenceGrams":100.0,"kcal":370.0,"proteinG":13.5,"carbsG":58.7,"fatG":7.0,"isHidden":false}],
            "logs":[{"id":1,"epochDay":${today.toEpochDay()},"loggedAtMillis":1}],"meals":[],
            "portions":[{"id":1,"foodId":1,"grams":50.0,"position":0,"mealId":null,"logId":1}]}""",
        )

        val day = target.logs.observeDay(today).first()
        assertEquals(185.0, day.totalMacros.kcal, 1e-9)
        assertTrue(day.sections.isEmpty())
    }

    @Test
    fun invalidFilesAreRejectedAndKeepTheData() = runTest {
        target.fill()
        val before = target.content()
        source.fill()
        val valid = source.backup.export()

        val invalid = mapOf(
            "no json" to "hello",
            "other json" to "{}",
            "newer version" to valid.replaceFirst("\"version\": 3", "\"version\": 99"),
            "truncated" to valid.dropLast(20),
            "unknown food" to valid.replace(Regex("\"foodId\": \\d+"), "\"foodId\": 999"),
            "log without item" to """{"version":1,"foods":[],"logs":[{"id":1,"epochDay":1,"loggedAtMillis":1}],"meals":[],"portions":[]}""",
            "meal without foods" to """{"version":1,"foods":[],"logs":[],"meals":[{"id":1,"name":"A","logId":null}],"portions":[]}""",
            "unknown section" to valid.replace(Regex("\"sectionId\": \\d+"), "\"sectionId\": 999"),
            "zero reference" to valid.replace(Regex("\"referenceGrams\": [\\d.]+"), "\"referenceGrams\": 0.0"),
        )

        invalid.forEach { (name, json) ->
            val error = runCatching { target.backup.import(json) }.exceptionOrNull()
            assertTrue("$name: $error", error is InvalidBackupException)
            assertEquals(name, before, target.content())
        }
    }

    private inner class Device {
        val database = Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MacroDatabase::class.java)
            .build()
        val foods = RoomFoodRepository(database)
        val meals = RoomMealRepository(database)
        val logs = RoomLogRepository(database, TickingClock())
        val backup = RoomBackupRepository(database)

        suspend fun fill() {
            val oats = save(Food(name = "Öats \"fein\"", referenceGrams = 100.0, macrosPerReference = Macros(370.1, 13.5, 58.7, 7.0)))
            val egg = save(Food(name = "Egg", referenceGrams = 60.0, macrosPerReference = Macros(90.0, 7.5, 0.6, 6.6)))
            val id = meals.saveTemplate(
                Meal(name = "Breakfast", portions = listOf(Portion(food = egg, grams = 120.0), Portion(food = oats, grams = 33.3)), isTemplate = true),
            )
            logs.log(today, meals.getTemplate(id)!!)
            logs.log(today, Portion(food = egg, grams = 60.0), logs.addSection(today, "Morning"))
            logs.log(today.plusDays(3), Meal(name = null, portions = listOf(Portion(food = oats, grams = 1.0)), isTemplate = false))
            foods.deleteFood(egg.id)
        }

        suspend fun content(): List<Any> = listOf(
            foods.observeFoods(includeHidden = true).first(),
            foods.observeFoods().first(),
            meals.observeTemplates().first(),
            logs.observeRecents().first(),
            listOf<DayLog>(logs.observeDay(today).first(), logs.observeDay(today.plusDays(3)).first()),
        )

        private suspend fun save(food: Food) = food.copy(id = foods.saveFood(food))
    }
}
