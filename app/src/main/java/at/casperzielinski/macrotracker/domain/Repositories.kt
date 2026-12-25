package at.casperzielinski.macrotracker.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface FoodRepository {
    /** Alphabetisch. Gelöschte, aber noch verwendete Foods nur mit [includeHidden]. */
    fun observeFoods(includeHidden: Boolean = false): Flow<List<Food>>

    /** Zuletzt geloggte Grammzahl je Food-Id. Nie geloggte Foods fehlen. */
    fun observeLastUsedGrams(): Flow<Map<Long, Double>>

    /** Findet auch ausgeblendete Foods. */
    suspend fun getFood(id: Long): Food?

    /** Legt an ([NEW_ID]) oder überschreibt. Wirkt auch auf vergangene Tage. Gibt die Id zurück. */
    suspend fun saveFood(food: Food): Long

    /** Löscht das Food. Wird es noch verwendet, wird es nur ausgeblendet. */
    suspend fun deleteFood(id: Long)
}

/** My Meals: benannte Vorlagen. */
interface MealRepository {
    fun observeTemplates(): Flow<List<Meal>>

    suspend fun getTemplate(id: Long): Meal?

    /** Legt an ([NEW_ID]) oder überschreibt. Geloggte Kopien bleiben unverändert. Gibt die Id zurück. */
    suspend fun saveTemplate(meal: Meal): Long

    suspend fun deleteTemplate(id: Long)
}

interface LogRepository {
    /** Einträge in der Reihenfolge, in der sie geloggt wurden. */
    fun observeDay(date: LocalDate): Flow<DayLog>

    /** Zuletzt geloggt zuerst, gleiche Items nur einmal, ohne gelöschte Foods. */
    fun observeRecents(limit: Int = 50): Flow<List<LogItem>>

    suspend fun getLog(id: Long): LogItem?

    /** Loggt eine Kopie von [item]. Gibt die Id des LogItems zurück. */
    suspend fun log(date: LocalDate, item: Item): Long

    /** Ersetzt den Inhalt eines Eintrags. Betrifft nur diesen Tag. */
    suspend fun updateLog(id: Long, item: Item)

    suspend fun deleteLog(id: Long)

    /** Undo für [deleteLog]: stellt den Eintrag an seiner alten Position wieder her. */
    suspend fun restoreLog(logItem: LogItem)
}
