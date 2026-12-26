package at.casperzielinski.macrotracker.ui.createfood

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
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.NEW_ID
import at.casperzielinski.macrotracker.domain.Portion
import java.math.BigDecimal
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CreateFoodUiState(
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val name: String = "",
    val referenceGrams: String = DEFAULT_REFERENCE_GRAMS,
    val kcal: String = "",
    val proteinG: String = "",
    val carbsG: String = "",
    val fatG: String = "",
    val showValidationErrors: Boolean = false,
    val isSaving: Boolean = false,
) {
    val nameError: Boolean get() = showValidationErrors && name.isBlank()
    val referenceGramsError: Boolean
        get() = showValidationErrors && (parseDecimal(referenceGrams)?.let { it <= 0.0 } ?: true)
    val kcalError: Boolean
        get() = showValidationErrors && (parseDecimal(kcal)?.let { it < 0.0 } ?: true)
    val proteinError: Boolean
        get() = showValidationErrors && !isValidOptionalMacro(proteinG)
    val carbsError: Boolean
        get() = showValidationErrors && !isValidOptionalMacro(carbsG)
    val fatError: Boolean
        get() = showValidationErrors && !isValidOptionalMacro(fatG)

    val isValid: Boolean
        get() = name.isNotBlank() &&
            (parseDecimal(referenceGrams)?.let { it > 0.0 } == true) &&
            (parseDecimal(kcal)?.let { it >= 0.0 } == true) &&
            isValidOptionalMacro(proteinG) &&
            isValidOptionalMacro(carbsG) &&
            isValidOptionalMacro(fatG)

    companion object {
        const val DEFAULT_REFERENCE_GRAMS = "100"
    }
}

class CreateFoodViewModel(
    private val foodId: Long?,
    private val foodRepository: FoodRepository,
    private val mealRepository: MealRepository,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    private val _state = MutableStateFlow(
        restoreInput() ?: CreateFoodUiState(isEditMode = foodId != null, isLoading = foodId != null),
    )
    val state: StateFlow<CreateFoodUiState> = _state.asStateFlow()

    private val savedEvents = Channel<Long>(Channel.BUFFERED)
    val saved: Flow<Long> = savedEvents.receiveAsFlow()

    private val createdEvents = Channel<Item>(Channel.BUFFERED)

    /** Neu Angelegtes in der Referenzmenge, damit es gleich geloggt werden kann. Nicht beim Bearbeiten. */
    val created: Flow<Item> = createdEvents.receiveAsFlow()

    private val missingEvents = Channel<Unit>(Channel.BUFFERED)
    val missing: Flow<Unit> = missingEvents.receiveAsFlow()

    init {
        if (foodId != null && _state.value.isLoading) {
            viewModelScope.launch {
                val food = foodRepository.getFood(foodId)
                if (food == null) {
                    _state.update { it.copy(isLoading = false) }
                    missingEvents.send(Unit)
                } else {
                    _state.value = CreateFoodUiState(
                        isEditMode = true,
                        isLoading = false,
                        name = food.name,
                        referenceGrams = formatEditableNumber(food.referenceGrams),
                        kcal = formatEditableNumber(food.macrosPerReference.kcal),
                        proteinG = formatEditableNumber(food.macrosPerReference.proteinG),
                        carbsG = formatEditableNumber(food.macrosPerReference.carbsG),
                        fatG = formatEditableNumber(food.macrosPerReference.fatG),
                    )
                }
            }
        }
    }

    fun setName(value: String) = updateInput { it.copy(name = value) }

    fun setReferenceGrams(value: String) = updateInput { it.copy(referenceGrams = value) }

    fun setKcal(value: String) = updateInput { it.copy(kcal = value) }

    fun setProtein(value: String) = updateInput { it.copy(proteinG = value) }

    fun setCarbs(value: String) = updateInput { it.copy(carbsG = value) }

    fun setFat(value: String) = updateInput { it.copy(fatG = value) }

    /** Eingaben überleben, wenn Android die App im Hintergrund beendet. */
    private fun updateInput(change: (CreateFoodUiState) -> CreateFoodUiState) {
        _state.update(change)
        savedState[INPUT] = Json.encodeToString(_state.value)
    }

    private fun restoreInput(): CreateFoodUiState? =
        savedState.get<String>(INPUT)?.let { Json.decodeFromString<CreateFoodUiState>(it) }

    /** Speichert das Food. */
    fun save() = save(asMeal = false)

    /** Legt das Food an und zusätzlich eine gleichnamige Vorlage in My Meals. */
    fun saveAsMeal() = save(asMeal = true)

    private fun save(asMeal: Boolean) {
        val current = _state.value
        if (current.isSaving || current.isLoading) return
        if (!current.isValid) {
            _state.update { it.copy(showValidationErrors = true) }
            return
        }

        val referenceGrams = parseDecimal(current.referenceGrams) ?: return
        val kcal = parseDecimal(current.kcal) ?: return
        val proteinG = parseOptionalMacro(current.proteinG) ?: return
        val carbsG = parseOptionalMacro(current.carbsG) ?: return
        val fatG = parseOptionalMacro(current.fatG) ?: return

        val food = Food(
            id = foodId ?: NEW_ID,
            name = current.name.trim(),
            referenceGrams = referenceGrams,
            macrosPerReference = Macros(
                kcal = kcal,
                proteinG = proteinG,
                carbsG = carbsG,
                fatG = fatG,
            ),
        )

        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val savedId = foodRepository.saveFood(food)
            savedState.remove<String>(INPUT)
            if (foodId == null) {
                _state.value = CreateFoodUiState()
            } else {
                _state.update { it.copy(isSaving = false, showValidationErrors = false) }
            }
            if (foodId == null) createdEvents.send(createdItem(food.copy(id = savedId), asMeal))
            savedEvents.trySend(savedId)
        }
    }

    private suspend fun createdItem(food: Food, asMeal: Boolean): Item {
        val portion = Portion(food = food, grams = food.referenceGrams)
        if (!asMeal) return portion
        val meal = Meal(name = food.name, portions = listOf(portion), isTemplate = true)
        return meal.copy(id = mealRepository.saveTemplate(meal))
    }

    /** Löscht das bearbeitete Food und meldet [missing]. Schon geloggte Einträge bleiben erhalten. */
    fun delete() {
        if (foodId == null) return
        viewModelScope.launch {
            foodRepository.deleteFood(foodId)
            missingEvents.send(Unit)
        }
    }

    companion object {
        private const val INPUT = "input"

        fun factory(container: AppContainer, foodId: Long? = null) = viewModelFactory {
            initializer { CreateFoodViewModel(foodId, container.foods, container.meals, createSavedStateHandle()) }
        }
    }
}

/** Accepts decimal numbers with either '.' or ',' as decimal separator. */
fun parseDecimal(input: String): Double? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val normalized = trimmed.replace(',', '.')
    if (normalized.count { it == '.' } > 1) return null
    val value = normalized.toDoubleOrNull() ?: return null
    return value.takeIf { it.isFinite() }
}

private fun parseOptionalMacro(input: String): Double? {
    if (input.trim().isEmpty()) return 0.0
    return parseDecimal(input)?.takeIf { it >= 0.0 }
}

private fun isValidOptionalMacro(input: String): Boolean = parseOptionalMacro(input) != null

fun formatEditableNumber(value: Double): String {
    if (value == 0.0) return "0"
    return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}
