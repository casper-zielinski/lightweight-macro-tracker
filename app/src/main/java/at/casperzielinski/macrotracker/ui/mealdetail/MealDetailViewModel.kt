package at.casperzielinski.macrotracker.ui.mealdetail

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
import at.casperzielinski.macrotracker.domain.LogRepository
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealDraft
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.sum
import at.casperzielinski.macrotracker.domain.toDraft
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Was bearbeitet wird: ein Eintrag eines Tages (von Home), eine Vorlage (aus My Meals) oder ein neuer Eintrag. */
@Serializable
sealed interface MealDetailTarget {
    val id: Long

    @Serializable
    data class Log(override val id: Long) : MealDetailTarget

    @Serializable
    data class Template(override val id: Long) : MealDetailTarget

    /**
     * Ein Meal aus Recents, Suche oder Picker, das erst noch geloggt oder hinzugefügt wird. Bearbeitet
     * wird nur die Kopie in [draft]. Die [id] unterscheidet mehrfach geöffnete gleiche Meals.
     */
    @Serializable
    data class Entry(override val id: Long, val draft: MealDraft, val purpose: EntryPurpose) : MealDetailTarget
}

/** Was mit einem [MealDetailTarget.Entry] passieren kann. */
@Serializable
sealed interface EntryPurpose {
    /** Aus Add Food: für den Tag (und die Section) loggen oder zu "Your Meal" hinzufügen. */
    @Serializable
    data class Log(val epochDay: Long, val sectionId: Long? = null) : EntryPurpose

    @Serializable
    data object Add : EntryPurpose

    @Serializable
    data object Swap : EntryPurpose
}

/** Das fertige Meal eines [MealDetailTarget.Entry]. [logNow] unterscheidet "Log Now" und "Add to Meal". */
data class PickedEntry(val item: Item, val logNow: Boolean)

data class MealDetailUiState(
    val isTemplate: Boolean,
    val name: String = "",
    /** Die Ids gelten nur im Entwurf und werden an [MealDetailViewModel.setGrams] usw. übergeben. */
    val portions: List<Portion> = emptyList(),
    val hasChanges: Boolean = false,
    val isLoading: Boolean = false,
    /** Vielfaches des Meals, so wie es geöffnet wurde. */
    val servings: Double = 1.0,
    /** Gesetzt bei einem [MealDetailTarget.Entry]: Dann wird nicht gespeichert, sondern übernommen. */
    val entryPurpose: EntryPurpose? = null,
) {
    val macros: Macros get() = portions.map { it.macros }.sum()

    /** Ein Meal braucht mindestens ein Food, eine Vorlage auch einen Namen. */
    val canSave: Boolean get() = portions.isNotEmpty() && (!isTemplate || name.isNotBlank())
}

class MealDetailViewModel(
    private val target: MealDetailTarget,
    private val foodRepository: FoodRepository,
    private val mealRepository: MealRepository,
    private val logRepository: LogRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    @Serializable
    private data class Edit(val original: MealDraft, val draft: MealDraft, val servings: Double = 1.0)

    private val edit = savedState.getStateFlow<String?>(EDIT, null)
    private val closedEvents = Channel<Unit>(Channel.BUFFERED)
    private val pickedEvents = Channel<PickedEntry>(Channel.BUFFERED)
    private val isTemplate = target is MealDetailTarget.Template
    private val entryPurpose = (target as? MealDetailTarget.Entry)?.purpose

    /** Der Screen soll schließen: gespeichert, oder das Ziel gibt es nicht mehr. */
    val closed: Flow<Unit> = closedEvents.receiveAsFlow()

    /** Ein [MealDetailTarget.Entry] wurde bestätigt. Loggen oder hinzufügen übernimmt der aufrufende Screen. */
    val picked: Flow<PickedEntry> = pickedEvents.receiveAsFlow()

    val state: StateFlow<MealDetailUiState> = combine(observeAllFoods(), edit) { foods, edit ->
        val (original, draft, servings) = edit?.decode() ?: return@combine loading()
        MealDetailUiState(
            isTemplate = isTemplate,
            name = draft.name,
            portions = draft.resolve(foods),
            hasChanges = !draft.hasSameContentAs(original),
            servings = servings,
            entryPurpose = entryPurpose,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), loading())

    init {
        if (edit.value == null) viewModelScope.launch { load() }
    }

    fun rename(name: String) = updateDraft { it.copy(name = name) }

    fun setGrams(portionId: Long, grams: Double) = updateDraft { it.setGrams(portionId, grams) }

    fun setServings(portionId: Long, servings: Double) {
        val food = state.value.portions.find { it.id == portionId }?.food ?: return
        setGrams(portionId, servings * food.referenceGrams)
    }

    /** Skaliert alle Portionen gemeinsam. */
    fun setMealServings(servings: Double) {
        val current = edit.value?.decode() ?: return
        if (!(servings > 0 && servings.isFinite())) return
        val draft = current.draft.scale(servings / current.servings)
        savedState[EDIT] = Json.encodeToString(current.copy(draft = draft, servings = servings))
    }

    fun swap(portionId: Long, item: Item) = updateDraft { it.swap(portionId, item) }

    fun add(item: Item) = updateDraft { it.add(item) }

    fun remove(portionId: Long) = updateDraft { it.remove(portionId) }

    /** Speichert und meldet danach [closed]. Tut nichts, solange [MealDetailUiState.canSave] false ist. */
    fun save() {
        val draft = edit.value?.decode()?.draft ?: return
        viewModelScope.launch {
            val item = draft.toItem(observeAllFoods().first()) ?: return@launch
            when (target) {
                is MealDetailTarget.Log -> logRepository.updateLog(target.id, item)
                is MealDetailTarget.Template -> {
                    if (item !is Meal || item.name == null) return@launch
                    mealRepository.saveTemplate(item.copy(id = target.id, isTemplate = true))
                }
                is MealDetailTarget.Entry -> return@launch
            }
            savedState[EDIT] = Json.encodeToString(Edit(original = draft, draft = draft))
            closedEvents.send(Unit)
        }
    }

    /** Meldet das bearbeitete Meal eines [MealDetailTarget.Entry] über [picked]. */
    fun pick(logNow: Boolean) {
        if (target !is MealDetailTarget.Entry) return
        val draft = edit.value?.decode()?.draft ?: return
        viewModelScope.launch {
            val item = draft.toItem(observeAllFoods().first()) ?: return@launch
            pickedEvents.send(PickedEntry(item, logNow))
        }
    }

    /** Löscht die Vorlage und meldet [closed]. Geloggte Kopien bleiben. Bei einem Log ohne Wirkung. */
    fun deleteTemplate() {
        if (target !is MealDetailTarget.Template) return
        viewModelScope.launch {
            mealRepository.deleteTemplate(target.id)
            closedEvents.send(Unit)
        }
    }

    private suspend fun load() {
        val draft = when (target) {
            is MealDetailTarget.Log -> logRepository.getLog(target.id)?.item?.toDraft()
            is MealDetailTarget.Template -> mealRepository.getTemplate(target.id)?.toDraft()
            is MealDetailTarget.Entry -> target.draft
        }
        if (draft == null) {
            closedEvents.send(Unit)
            return
        }
        savedState[EDIT] = Json.encodeToString(Edit(original = draft, draft = draft))
    }

    private fun updateDraft(change: (MealDraft) -> MealDraft) {
        val current = edit.value?.decode() ?: return
        savedState[EDIT] = Json.encodeToString(current.copy(draft = change(current.draft)))
    }

    private fun observeAllFoods(): Flow<Map<Long, Food>> =
        foodRepository.observeFoods(includeHidden = true).map { foods -> foods.associateBy { it.id } }

    private fun loading() = MealDetailUiState(isTemplate = isTemplate, isLoading = true, entryPurpose = entryPurpose)

    private fun String.decode(): Edit = Json.decodeFromString(this)

    companion object {
        private const val EDIT = "edit"

        fun factory(container: AppContainer, target: MealDetailTarget) = viewModelFactory {
            initializer {
                MealDetailViewModel(target, container.foods, container.meals, container.logs, createSavedStateHandle())
            }
        }
    }
}
