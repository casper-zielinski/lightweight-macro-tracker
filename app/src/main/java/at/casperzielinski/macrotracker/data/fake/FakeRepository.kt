package at.casperzielinski.macrotracker.data.fake

import at.casperzielinski.macrotracker.domain.DayGroup
import at.casperzielinski.macrotracker.domain.DayLog
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.FoodRepository
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.LoggedDay
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.Section
import at.casperzielinski.macrotracker.domain.contentKey
import at.casperzielinski.macrotracker.domain.portions
import at.casperzielinski.macrotracker.domain.sortedByName
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Alles im Speicher. Für Previews, UI-Entwicklung und ViewModel-Tests. */
class FakeRepository(private val clock: Clock = Clock.systemUTC()) :
    FoodRepository, MealRepository, LogRepository {

    private data class State(
        val foods: Map<Long, Food> = emptyMap(),
        val hiddenFoodIds: Set<Long> = emptySet(),
        val templates: Map<Long, Meal> = emptyMap(),
        val logs: Map<Long, LogItem> = emptyMap(),
        /** In ihrer Reihenfolge. */
        val sections: List<Section> = emptyList(),
    )

    private val state = MutableStateFlow(State())
    private var lastId = 0L

    override fun observeFoods(includeHidden: Boolean): Flow<List<Food>> = state.map { state ->
        state.foods.values.filter { includeHidden || it.id !in state.hiddenFoodIds }.sortedByName { it.name }
    }

    override fun observeLastUsedGrams(): Flow<Map<Long, Double>> = state.map { state ->
        state.logsInOrder().flatMap { it.item.portions }.associate { it.food.id to it.grams }
    }

    override suspend fun getFood(id: Long): Food? = state.value.foods[id]

    override suspend fun saveFood(food: Food): Long {
        val id = if (food.id in state.value.foods) food.id else nextId()
        state.update { it.copy(foods = it.foods + (id to food.copy(id = id))) }
        return id
    }

    override suspend fun deleteFood(id: Long) = state.update { state ->
        val used = (state.templates.values + state.logs.values.map { it.item })
            .any { item -> item.portions.any { it.food.id == id } }
        if (used) state.copy(hiddenFoodIds = state.hiddenFoodIds + id) else state.copy(foods = state.foods - id)
    }

    override fun observeTemplates(): Flow<List<Meal>> = state.map { state ->
        state.templates.values.map { state.withCurrentFoods(it) }.sortedByName { it.name }
    }

    override suspend fun getTemplate(id: Long): Meal? =
        state.value.run { templates[id]?.let { withCurrentFoods(it) } }

    override suspend fun saveTemplate(meal: Meal): Long {
        val copy = meal.copyWithNewIds(isTemplate = true)
        val id = if (meal.id in state.value.templates) meal.id else copy.id
        state.update { it.copy(templates = it.templates + (id to copy.copy(id = id))) }
        return id
    }

    override suspend fun deleteTemplate(id: Long) = state.update { it.copy(templates = it.templates - id) }

    override fun observeDay(date: LocalDate): Flow<DayLog> = state.map { state ->
        DayLog(
            date = date,
            entries = state.logsInOrder().filter { it.date == date }.sortedBy { it.position },
            sections = state.sections.filter { it.date == date },
        )
    }

    override fun observeRecents(limit: Int): Flow<List<LogItem>> = state.map { state ->
        state.logsInOrder().asReversed()
            .filterNot { (it.item as? Portion)?.food?.id in state.hiddenFoodIds }
            .distinctBy { it.item.contentKey }
            .take(limit)
    }

    override fun observeLoggedDays(): Flow<List<LoggedDay>> = state.map { state ->
        state.logs.values.groupBy { it.date }.toSortedMap().map { (date, logs) -> LoggedDay(date, logs.maxOf { it.loggedAt }) }
    }

    override suspend fun getLog(id: Long): LogItem? = state.value.logsInOrder().find { it.id == id }

    override suspend fun log(date: LocalDate, item: Item, sectionId: Long?): Long {
        val section = state.value.existingSection(sectionId, date)
        val position = state.value.nextPosition(date, section)
        val logItem = LogItem(nextId(), date, clock.instant(), item.copyWithNewIds(), section, position)
        state.update { it.copy(logs = it.logs + (logItem.id to logItem)) }
        return logItem.id
    }

    override suspend fun updateLog(id: Long, item: Item) {
        val copy = item.copyWithNewIds()
        state.update { state ->
            val log = state.logs[id] ?: return@update state
            state.copy(logs = state.logs + (id to log.copy(item = copy)))
        }
    }

    override suspend fun deleteLog(id: Long) = state.update { it.copy(logs = it.logs - id) }

    override suspend fun restoreLog(logItem: LogItem) = state.update { state ->
        val section = state.existingSection(logItem.sectionId, logItem.date)
        state.copy(logs = state.logs + (logItem.id to logItem.copy(sectionId = section)))
    }

    override fun observeSectionNames(limit: Int): Flow<List<String>> = state.map { state ->
        state.sections.sortedByDescending { it.id }.map { it.name }.distinct().take(limit)
    }

    override suspend fun addSection(date: LocalDate, name: String): Long {
        val section = Section(nextId(), date, name)
        state.update { it.copy(sections = it.sections + section) }
        return section.id
    }

    override suspend fun renameSection(id: Long, name: String) = state.update { state ->
        state.copy(sections = state.sections.map { if (it.id == id) it.copy(name = name) else it })
    }

    override suspend fun deleteSection(id: Long) = state.update { state ->
        val section = state.sections.find { it.id == id } ?: return@update state
        val offset = state.nextPosition(section.date, null)
        state.copy(
            sections = state.sections - section,
            logs = state.logs.mapValues { (_, log) ->
                if (log.sectionId == id) log.copy(sectionId = null, position = log.position + offset) else log
            },
        )
    }

    override suspend fun arrangeDay(date: LocalDate, groups: List<DayGroup>) = state.update { state ->
        val valid = groups.filter { it.sectionId == state.existingSection(it.sectionId, date) }
        val placed = valid.flatMap { group ->
            group.logIds.mapIndexedNotNull { position, id ->
                state.logs[id]?.takeIf { it.date == date }?.copy(sectionId = group.sectionId, position = position)
            }
        }
        val order = valid.map { it.sectionId }
        state.copy(logs = state.logs + placed.associateBy { it.id }, sections = state.sections.sortedBy { order.indexOf(it.id) })
    }

    private fun nextId() = ++lastId

    private fun Item.copyWithNewIds(): Item = when (this) {
        is Portion -> copy(id = nextId())
        is Meal -> copyWithNewIds(isTemplate = false)
    }

    private fun Meal.copyWithNewIds(isTemplate: Boolean): Meal {
        require(portions.isNotEmpty()) { "A meal needs at least one portion" }
        return copy(id = nextId(), portions = portions.map { it.copy(id = nextId()) }, isTemplate = isTemplate)
    }

    private fun State.existingSection(id: Long?, date: LocalDate): Long? =
        id?.takeIf { sections.any { section -> section.id == id && section.date == date } }

    private fun State.nextPosition(date: LocalDate, sectionId: Long?): Int =
        logs.values.filter { it.date == date && it.sectionId == sectionId }.maxOfOrNull { it.position + 1 } ?: 0

    private fun State.logsInOrder(): List<LogItem> = logs.values
        .sortedWith(compareBy({ it.loggedAt }, { it.id }))
        .map { log ->
            val item = when (val item = log.item) {
                is Portion -> withCurrentFood(item)
                is Meal -> withCurrentFoods(item)
            }
            log.copy(item = item)
        }

    // Food-Änderungen wirken auch auf Vorlagen und vergangene Tage.
    private fun State.withCurrentFoods(meal: Meal) = meal.copy(portions = meal.portions.map { withCurrentFood(it) })

    private fun State.withCurrentFood(portion: Portion) =
        portion.copy(food = foods[portion.food.id] ?: portion.food)
}
