package at.casperzielinski.macrotracker.backup

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import at.casperzielinski.macrotracker.data.room.FoodEntity
import at.casperzielinski.macrotracker.data.room.LogEntity
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.data.room.MealEntity
import at.casperzielinski.macrotracker.data.room.PortionEntity
import at.casperzielinski.macrotracker.data.room.SectionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface BackupRepository {
    /** Alle Foods, Vorlagen, Logs und Sections als JSON. */
    suspend fun export(): String

    /**
     * Ersetzt alle Daten durch das Backup.
     * @throws InvalidBackupException wenn die Datei nicht passt. Die Daten bleiben dann unverändert.
     */
    suspend fun import(json: String)
}

class InvalidBackupException(message: String?, cause: Throwable? = null) : Exception(message, cause)

/** Dateiformat, auch für die Web App (`web/src/backup.ts`). Version 3 bringt UUIDs und die Herkunft. Bei inkompatiblen Änderungen [CURRENT_VERSION] erhöhen und alte Versionen umwandeln. */
@Serializable
private data class Backup(
    val version: Int,
    val foods: List<FoodEntity>,
    val logs: List<LogEntity>,
    val meals: List<MealEntity>,
    val portions: List<PortionEntity>,
    /** Seit Version 2. */
    val sections: List<SectionEntity> = emptyList(),
) {
    /** Was die Datenbank nicht selbst prüft, die App aber voraussetzt. */
    fun validate() {
        require(version in 1..CURRENT_VERSION) { "Unsupported version $version" }
        require(foods.all { it.referenceGrams > 0 }) { "Food without reference amount" }
        require(portions.all { it.grams > 0 }) { "Portion without amount" }
        require(portions.all { (it.mealId == null) != (it.logId == null) }) { "Portion needs one owner" }
        val sectionDays = sections.associate { it.id to it.epochDay }
        require(logs.all { it.sectionId == null || sectionDays[it.sectionId] == it.epochDay }) { "Log in a section of another day" }
        val mealsWithPortions = portions.mapNotNull { it.mealId }.toSet()
        require(meals.all { it.id in mealsWithPortions }) { "Meal without portions" }
        val itemsPerLog = (portions.mapNotNull { it.logId } + meals.mapNotNull { it.logId }).groupingBy { it }.eachCount()
        require(logs.all { itemsPerLog[it.id] == 1 }) { "Log needs exactly one item" }
    }

    companion object {
        const val CURRENT_VERSION = 3
    }
}

class RoomBackupRepository(private val database: MacroDatabase) : BackupRepository {
    private val dao = database.backupDao()
    private val json = Json { prettyPrint = true }

    override suspend fun export(): String {
        val backup = database.withTransaction {
            Backup(Backup.CURRENT_VERSION, dao.foods(), dao.logs(), dao.meals(), dao.portions(), dao.sections())
        }
        return json.encodeToString(backup)
    }

    override suspend fun import(json: String) {
        try {
            val backup = this.json.decodeFromString<Backup>(json)
            backup.validate()
            database.withTransaction {
                dao.clear()
                dao.insertFoods(backup.foods)
                dao.insertSections(backup.sections)
                dao.insertLogs(backup.logs)
                dao.insertMeals(backup.meals)
                dao.insertPortions(backup.portions)
            }
        } catch (e: IllegalArgumentException) { // auch SerializationException
            throw InvalidBackupException(e.message, e)
        } catch (e: SQLiteException) {
            throw InvalidBackupException(e.message, e)
        }
    }
}
