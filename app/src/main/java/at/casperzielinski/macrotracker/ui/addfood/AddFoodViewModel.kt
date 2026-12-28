package at.casperzielinski.macrotracker.ui.addfood

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.casperzielinski.macrotracker.AppContainer
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.FoodRepository
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealDraft
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.contentKey
import at.casperzielinski.macrotracker.domain.portions
import at.casperzielinski.macrotracker.domain.sum
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

data class AddFoodUiState(
    val date: LocalDate,
    val query: String = "",
    /** Tab Home: ohne Suche Recents und danach nie geloggte Foods, sonst die Treffer. */
    val entries: List<AddFoodEntry> = emptyList(),
    /** Tab My Meals: benannte Vorlagen, von der Suche gefiltert. */
    val myMeals: List<AddFoodEntry> = emptyList(),
    val yourMeal: YourMeal = YourMeal(),
    val isLoading: Boolean = false,
)

/** [item] hat schon die passende Grammzahl und kann direkt geloggt werden. [key] ist pro Liste eindeutig. */
data class AddFoodEntry(val key: String, val item: Item, val lastLoggedOn: LocalDate? = null)

data class YourMeal(val name: String = "", val portions: List<Portion> = emptyList()) {
    val macros: Macros get() = portions.map { it.macros }.sum()
}

class AddFoodViewModel(
    private val date: LocalDate,
    private val foodRepository: FoodRepository,
    private val mealRepository: MealRepository,
    private val logRepository: LogRepository,
    private val savedState: SavedStateHandle,
    /** Hier landet alles Geloggte. Null: ohne Section. */
    private val sectionId: Long? = null,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val draft = savedState.getStateFlow(DRAFT, Json.encodeToString(MealDraft()))
    private val loggedEvents = Channel<Unit>(Channel.BUFFERED)
    private var logJob: Job? = null

    /** Meldet jedes erfolgreiche Loggen (grünes Plus oder Quick Save). */
    val logged: Flow<Unit> = loggedEvents.receiveAsFlow()

    private val catalog = combine(
        foodRepository.observeFoods(includeHidden = true),
        foodRepository.observeFoods(),
        foodRepository.observeLastUsedGrams(),
        mealRepository.observeTemplates(),
        logRepository.observeRecents(),
        ::Catalog,
    )

    val state: StateFlow<AddFoodUiState> = combine(catalog, query, draft) { catalog, query, draft ->
        AddFoodUiState(
            date = date,
            query = query,
            entries = catalog.entries(query.trim()),
            myMeals = catalog.myMeals(query.trim()),
            yourMeal = draft.decode().let { YourMeal(it.name, it.resolve(catalog.allFoods)) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddFoodUiState(date, isLoading = true))

    fun setQuery(query: String) {
        this.query.value = query
    }

    /** Grünes Plus. Für eine andere Menge `portion.copy(grams = ...)` übergeben. */
    fun log(item: Item) {
        if (logJob?.isActive == true) return
        logJob = viewModelScope.launch {
            logRepository.log(date, item, sectionId)
            loggedEvents.send(Unit)
            delay(DOUBLE_TAP_MILLIS)
        }
    }

    /** Blaues Plus. Ein Meal übernimmt seine Portionen. */
    fun addToMeal(item: Item) = updateDraft { it.add(item) }

    fun removeFromMeal(portionId: Long) = updateDraft { it.remove(portionId) }

    fun setGrams(portionId: Long, grams: Double) = updateDraft { it.setGrams(portionId, grams) }

    fun setMealName(name: String) = updateDraft { it.copy(name = name) }

    /** Loggt "Your Meal" und leert es. Mit Namen landet es zusätzlich in My Meals. */
    fun quickSave() {
        val saved = draft.value.decode()
        if (saved.portions.isEmpty()) return
        updateDraft { MealDraft() }
        viewModelScope.launch {
            val foods = foodRepository.observeFoods(includeHidden = true).first().associateBy { it.id }
            val item = saved.toItem(foods) ?: return@launch
            if (item is Meal && item.name != null) mealRepository.saveTemplate(item)
            logRepository.log(date, item, sectionId)
            loggedEvents.send(Unit)
        }
    }

    private fun updateDraft(change: (MealDraft) -> MealDraft) {
        savedState[DRAFT] = Json.encodeToString(change(draft.value.decode()))
    }

    private fun String.decode(): MealDraft = Json.decodeFromString(this)

    companion object {
        private const val DRAFT = "draft"

        /** So lange zählt ein weiterer Tipp auf das grüne Plus als versehentlicher Doppeltipp. */
        private const val DOUBLE_TAP_MILLIS = 1_000L

        fun factory(container: AppContainer, date: LocalDate, sectionId: Long? = null) = viewModelFactory {
            initializer {
                AddFoodViewModel(date, container.foods, container.meals, container.logs, createSavedStateHandle(), sectionId)
            }
        }
    }
}

private class Catalog(
    allFoods: List<Food>,
    private val foods: List<Food>,
    private val lastUsedGrams: Map<Long, Double>,
    private val templates: List<Meal>,
    private val recents: List<LogItem>,
) {
    val allFoods = allFoods.associateBy { it.id }

    fun entries(query: String): List<AddFoodEntry> {
        val recentEntries = recents.map { AddFoodEntry(it.item.contentKey, it.item.withDefaultGrams(), it.date) }
        val templateEntries = if (query.isEmpty()) emptyList() else templates.map { AddFoodEntry(it.contentKey, it) }
        val foodEntries = foods
            .map { Portion(food = it, grams = it.referenceGrams).withDefaultGrams() }
            .map { AddFoodEntry(it.contentKey, it) }
        return (recentEntries + templateEntries + foodEntries)
            .filter { it.item.matches(query) }
            .distinctBy { it.key }
    }

    fun myMeals(query: String): List<AddFoodEntry> =
        templates.filter { it.matches(query) }.map { AddFoodEntry("template:${it.id}", it) }

    /** Einzelne Foods starten mit der zuletzt verwendeten Menge, Meals behalten ihre Mengen. */
    private fun Item.withDefaultGrams(): Item =
        if (this is Portion) copy(grams = lastUsedGrams[food.id] ?: grams) else this

    private fun Item.matches(query: String) =
        name.orEmpty().contains(query, ignoreCase = true) ||
            portions.any { it.name.contains(query, ignoreCase = true) }
}
