package at.casperzielinski.macrotracker.data

import androidx.room.withTransaction
import at.casperzielinski.macrotracker.data.room.LogEntity
import at.casperzielinski.macrotracker.data.room.LogWithItem
import at.casperzielinski.macrotracker.data.room.MacroDatabase
import at.casperzielinski.macrotracker.data.room.MealDao
import at.casperzielinski.macrotracker.data.room.MealEntity
import at.casperzielinski.macrotracker.domain.DayLog
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.FoodRepository
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.NEW_ID
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.contentKey
import at.casperzielinski.macrotracker.domain.sortedByName
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomFoodRepository(private val database: MacroDatabase) : FoodRepository {
    private val dao = database.foodDao()

    override fun observeFoods(includeHidden: Boolean): Flow<List<Food>> =
        dao.observe(includeHidden).map { foods -> foods.map { it.toFood() }.sortedByName { it.name } }

    override fun observeLastUsedGrams(): Flow<Map<Long, Double>> =
        dao.observeLastUsedGrams().map { rows -> rows.associate { it.foodId to it.grams } }.distinctUntilChanged()

    override suspend fun getFood(id: Long): Food? = dao.get(id)?.toFood()

    override suspend fun saveFood(food: Food): Long = database.withTransaction {
        val existing = dao.get(food.id)
        if (existing == null) {
            dao.insert(food.toEntity(isHidden = false))
        } else {
            dao.update(food.toEntity(existing.isHidden))
            food.id
        }
    }

    override suspend fun deleteFood(id: Long) = database.withTransaction {
        if (dao.isUsed(id)) dao.hide(id) else dao.delete(id)
    }
}

class RoomMealRepository(private val database: MacroDatabase) : MealRepository {
    private val dao = database.mealDao()

    override fun observeTemplates(): Flow<List<Meal>> =
        dao.observeTemplates().map { meals -> meals.map { it.toMeal() }.sortedByName { it.name } }

    override suspend fun getTemplate(id: Long): Meal? = dao.getTemplate(id)?.toMeal()

    override suspend fun saveTemplate(meal: Meal): Long = database.withTransaction {
        if (dao.renameTemplate(meal.id, meal.name) == 0) {
            dao.insertCopy(meal, logId = null)
        } else {
            dao.deletePortions(meal.id)
            dao.insertPortionsOf(meal, meal.id)
            meal.id
        }
    }

    override suspend fun deleteTemplate(id: Long) = dao.deleteTemplate(id)
}

class RoomLogRepository(
    private val database: MacroDatabase,
    private val clock: Clock = Clock.systemUTC(),
) : LogRepository {
    private val dao = database.logDao()
    private val mealDao = database.mealDao()

    override fun observeDay(date: LocalDate): Flow<DayLog> =
        dao.observeDay(date.toEpochDay()).map { logs -> DayLog(date, logs.map { it.toLogItem() }) }

    override fun observeRecents(limit: Int): Flow<List<LogItem>> =
        dao.observeLatest(RECENTS_WINDOW).map { logs ->
            logs.filterNot { it.isHiddenFood }.map { it.toLogItem() }.distinctBy { it.item.contentKey }.take(limit)
        }

    override suspend fun getLog(id: Long): LogItem? = dao.get(id)?.toLogItem()

    override suspend fun log(date: LocalDate, item: Item): Long =
        insert(LogEntity(NEW_ID, date.toEpochDay(), clock.millis()), item)

    override suspend fun updateLog(id: Long, item: Item) = database.withTransaction {
        if (dao.exists(id)) {
            dao.deleteMeal(id)
            dao.deletePortion(id)
            insertContent(id, item)
        }
    }

    override suspend fun deleteLog(id: Long) = dao.delete(id)

    override suspend fun restoreLog(logItem: LogItem) {
        insert(LogEntity(logItem.id, logItem.date.toEpochDay(), logItem.loggedAt.toEpochMilli()), logItem.item)
    }

    private suspend fun insert(log: LogEntity, item: Item): Long = database.withTransaction {
        dao.insert(log).also { insertContent(it, item) }
    }

    private suspend fun insertContent(logId: Long, item: Item) {
        when (item) {
            is Portion -> mealDao.insertPortions(listOf(item.toNewEntity(logId = logId)))
            is Meal -> mealDao.insertCopy(item, logId)
        }
    }

    private val LogWithItem.isHiddenFood get() = portion?.food?.isHidden == true

    private companion object {
        /** So viele der letzten Logs werden für Recents durchsucht. Begrenzt die Ladezeit. */
        const val RECENTS_WINDOW = 300
    }
}

private suspend fun MealDao.insertCopy(meal: Meal, logId: Long?): Long =
    insert(MealEntity(NEW_ID, meal.name, logId)).also { insertPortionsOf(meal, it) }

private suspend fun MealDao.insertPortionsOf(meal: Meal, mealId: Long) {
    require(meal.portions.isNotEmpty()) { "A meal needs at least one portion" }
    insertPortions(meal.portions.mapIndexed { index, portion -> portion.toNewEntity(index, mealId = mealId) })
}
