package at.casperzielinski.macrotracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.domain.portions
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Ein Update der App darf keine Logs verlieren. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun logsOfVersion1SurviveTheUpdate() = runTest {
        val day = today.toEpochDay()
        createVersion1(
            "INSERT INTO foods VALUES (1, 'Oats', 100.0, 370.0, 13.5, 58.7, 7.0, 0), (2, 'Egg', 60.0, 90.0, 7.5, 0.6, 6.6, 0)",
            "INSERT INTO logs VALUES (1, $day, 2000), (2, $day, 1000), (3, ${day - 1}, 500)",
            "INSERT INTO meals VALUES (1, 'Breakfast', NULL), (2, 'Breakfast', 1)",
            "INSERT INTO portions VALUES (1, 1, 50.0, 0, 1, NULL), (2, 1, 80.0, 0, 2, NULL), (3, 2, 120.0, 1, 2, NULL), " +
                "(4, 2, 60.0, 0, NULL, 2), (5, 1, 30.0, 0, NULL, 3)",
        )

        val database = MacroDatabase.create(context)
        try {
            val logs = RoomLogRepository(database)
            val entries = logs.observeDay(today).first().entries

            assertEquals(listOf(2L, 1L), entries.map { it.id })
            assertEquals(listOf(60.0), entries[0].item.portions.map { it.grams })
            assertEquals("Breakfast", entries[1].item.name)
            assertEquals(listOf(80.0, 120.0), entries[1].item.portions.map { it.grams })
            assertEquals(1, logs.observeDay(today.minusDays(1)).first().entries.size)
            assertEquals(1, RoomMealRepository(database).observeTemplates().first().size)

            // Seit Version 3 hat jeder Eintrag eine eigene UUID und stammt vom Handy.
            val uuids = entries.map { it.uuid } + database.syncDao().foods().map { it.uuid }
            assertEquals(4, uuids.toSet().size)
            assertTrue(uuids.all { UUID.fromString(it).run { version() == 4 && variant() == 2 && toString() == it } })
            assertTrue(entries.all { it.source == LogSource.PHONE })

            val section = logs.addSection(today, "Morning")
            val added = logs.log(today, entries[0].item, section)
            val after = logs.observeDay(today).first()
            assertEquals(section, after.entries.single { it.id == added }.sectionId)
            assertTrue(after.entries.filter { it.id != added }.all { it.sectionId == null })
        } finally {
            database.close()
        }
    }

    /** Baut die Datenbank aus dem gespeicherten Schema, so wie die alte App sie angelegt hat. */
    private fun createVersion1(vararg inserts: String) {
        val schema = Json.parseToJsonElement(File(SCHEMAS, "1.json").readText()).jsonObject.getValue("database").jsonObject
        context.openOrCreateDatabase("macrotracker.db", Context.MODE_PRIVATE, null).use { db ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity.getValue("tableName").jsonPrimitive.content
                val statements = listOf(entity) + entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
                statements.forEach { db.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            inserts.forEach { db.execSQL(it) }
            db.version = 1
        }
    }

    private companion object {
        const val SCHEMAS = "schemas/at.casperzielinski.macrotracker.data.room.MacroDatabase"
    }
}
