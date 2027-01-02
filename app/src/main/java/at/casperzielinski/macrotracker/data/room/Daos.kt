package at.casperzielinski.macrotracker.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods WHERE :includeHidden OR NOT isHidden")
    fun observe(includeHidden: Boolean): Flow<List<FoodEntity>>

    // SQLite nimmt grams aus der Zeile mit dem größten loggedAtMillis.
    @Query(
        """
        SELECT portions.foodId, portions.grams, MAX(logs.loggedAtMillis) AS loggedAtMillis
        FROM portions
        LEFT JOIN meals ON meals.id = portions.mealId
        JOIN logs ON logs.id = COALESCE(portions.logId, meals.logId)
        GROUP BY portions.foodId
        """,
    )
    fun observeLastUsedGrams(): Flow<List<LastUsedGrams>>

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun get(id: Long): FoodEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM portions WHERE foodId = :id)")
    suspend fun isUsed(id: Long): Boolean

    @Insert
    suspend fun insert(food: FoodEntity): Long

    @Update
    suspend fun update(food: FoodEntity)

    @Query("UPDATE foods SET isHidden = 1 WHERE id = :id")
    suspend fun hide(id: Long)

    @Query("DELETE FROM foods WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MealDao {
    @Transaction
    @Query("SELECT * FROM meals WHERE logId IS NULL")
    fun observeTemplates(): Flow<List<MealWithPortions>>

    @Transaction
    @Query("SELECT * FROM meals WHERE id = :id AND logId IS NULL")
    suspend fun getTemplate(id: Long): MealWithPortions?

    @Insert
    suspend fun insert(meal: MealEntity): Long

    @Insert
    suspend fun insertPortions(portions: List<PortionEntity>)

    @Query("UPDATE meals SET name = :name WHERE id = :id AND logId IS NULL")
    suspend fun renameTemplate(id: Long, name: String?): Int

    @Query("DELETE FROM portions WHERE mealId = :mealId")
    suspend fun deletePortions(mealId: Long)

    @Query("DELETE FROM meals WHERE id = :id AND logId IS NULL")
    suspend fun deleteTemplate(id: Long)
}

@Dao
interface LogDao {
    @Transaction
    @Query("SELECT * FROM logs WHERE epochDay = :epochDay ORDER BY position, loggedAtMillis, id")
    fun observeDay(epochDay: Long): Flow<List<LogWithItem>>

    @Transaction
    @Query("SELECT * FROM logs ORDER BY loggedAtMillis DESC, id DESC LIMIT :limit")
    fun observeLatest(limit: Int): Flow<List<LogWithItem>>

    @Query("SELECT epochDay, MAX(loggedAtMillis) AS lastLoggedAtMillis FROM logs GROUP BY epochDay ORDER BY epochDay")
    fun observeLoggedDays(): Flow<List<LoggedDayRow>>

    @Transaction
    @Query("SELECT * FROM logs WHERE id = :id")
    suspend fun get(id: Long): LogWithItem?

    @Query("SELECT EXISTS(SELECT 1 FROM logs WHERE id = :id)")
    suspend fun exists(id: Long): Boolean

    // IS statt =, damit es auch für Logs ohne Section passt.
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM logs WHERE epochDay = :epochDay AND sectionId IS :sectionId")
    suspend fun nextPosition(epochDay: Long, sectionId: Long?): Int

    @Query("UPDATE logs SET sectionId = :sectionId, position = :position WHERE id = :id AND epochDay = :epochDay")
    suspend fun place(id: Long, epochDay: Long, sectionId: Long?, position: Int)

    @Query("UPDATE logs SET sectionId = NULL, position = position + :offset WHERE sectionId = :sectionId")
    suspend fun removeFromSection(sectionId: Long, offset: Int)

    @Insert
    suspend fun insert(log: LogEntity): Long

    @Query("DELETE FROM logs WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM meals WHERE logId = :logId")
    suspend fun deleteMeal(logId: Long)

    @Query("DELETE FROM portions WHERE logId = :logId")
    suspend fun deletePortion(logId: Long)
}

@Dao
interface SectionDao {
    @Query("SELECT * FROM sections WHERE epochDay = :epochDay ORDER BY position, id")
    fun observeDay(epochDay: Long): Flow<List<SectionEntity>>

    @Query("SELECT name FROM sections GROUP BY name ORDER BY MAX(id) DESC LIMIT :limit")
    fun observeNames(limit: Int): Flow<List<String>>

    @Query("SELECT * FROM sections WHERE id = :id")
    suspend fun get(id: Long): SectionEntity?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM sections WHERE epochDay = :epochDay")
    suspend fun nextPosition(epochDay: Long): Int

    @Insert
    suspend fun insert(section: SectionEntity): Long

    @Query("UPDATE sections SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE sections SET position = :position WHERE id = :id")
    suspend fun place(id: Long, position: Int)

    @Query("DELETE FROM sections WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_items WHERE userId = :userId")
    fun observe(userId: String): Flow<List<SyncItemEntity>>

    @Query("SELECT uuid FROM sync_items WHERE userId = :userId")
    suspend fun knownUuids(userId: String): List<String>

    @Query("SELECT * FROM sync_items WHERE userId = :userId")
    suspend fun all(userId: String): List<SyncItemEntity>

    @Query("SELECT uuid FROM logs")
    suspend fun logUuids(): List<String>

    @Transaction
    @Query("SELECT * FROM logs WHERE uuid = :uuid")
    suspend fun getLog(uuid: String): LogWithItem?

    @Query("SELECT * FROM sections WHERE epochDay = :epochDay ORDER BY position, id")
    suspend fun sections(epochDay: Long): List<SectionEntity>

    @Query("SELECT * FROM foods")
    suspend fun foods(): List<FoodEntity>

    @Query("SELECT * FROM sync_items WHERE userId = :userId AND uuid = :uuid")
    suspend fun get(userId: String, uuid: String): SyncItemEntity?

    @Upsert
    suspend fun save(items: List<SyncItemEntity>)

    @Query("DELETE FROM sync_items WHERE userId = :userId AND uuid = :uuid")
    suspend fun delete(userId: String, uuid: String)

    @Query("DELETE FROM sections WHERE id = :id AND NOT EXISTS(SELECT 1 FROM logs WHERE sectionId = :id)")
    suspend fun deleteSectionIfEmpty(id: Long)

    @Query("DELETE FROM foods WHERE id = :id AND NOT EXISTS(SELECT 1 FROM portions WHERE foodId = :id)")
    suspend fun deleteFoodIfUnused(id: Long)
}

/** Ganze Tabellen für Export und Import. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM foods ORDER BY id")
    suspend fun foods(): List<FoodEntity>

    @Query("SELECT * FROM sections ORDER BY id")
    suspend fun sections(): List<SectionEntity>

    @Query("SELECT * FROM logs ORDER BY id")
    suspend fun logs(): List<LogEntity>

    @Query("SELECT * FROM meals ORDER BY id")
    suspend fun meals(): List<MealEntity>

    @Query("SELECT * FROM portions ORDER BY id")
    suspend fun portions(): List<PortionEntity>

    @Insert
    suspend fun insertFoods(foods: List<FoodEntity>)

    @Insert
    suspend fun insertSections(sections: List<SectionEntity>)

    @Insert
    suspend fun insertLogs(logs: List<LogEntity>)

    @Insert
    suspend fun insertMeals(meals: List<MealEntity>)

    @Insert
    suspend fun insertPortions(portions: List<PortionEntity>)

    /** Reihenfolge wegen der Foreign Keys: Portionen zuerst, Foods zuletzt. */
    @Transaction
    suspend fun clear() {
        deletePortions()
        deleteMeals()
        deleteLogs()
        deleteSections()
        deleteFoods()
        deleteSyncItems()
    }

    @Query("DELETE FROM portions")
    suspend fun deletePortions()

    @Query("DELETE FROM meals")
    suspend fun deleteMeals()

    @Query("DELETE FROM logs")
    suspend fun deleteLogs()

    @Query("DELETE FROM sections")
    suspend fun deleteSections()

    @Query("DELETE FROM foods")
    suspend fun deleteFoods()

    @Query("DELETE FROM sync_items")
    suspend fun deleteSyncItems()
}
