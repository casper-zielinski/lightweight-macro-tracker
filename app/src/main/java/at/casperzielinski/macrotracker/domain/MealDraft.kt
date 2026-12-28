package at.casperzielinski.macrotracker.domain

import kotlin.math.round
import kotlinx.serialization.Serializable

/**
 * Ein Meal in Bearbeitung ("Your Meal", Meal-Detail). Merkt sich nur Food-Ids, damit
 * Food-Änderungen sofort sichtbar sind und der Entwurf in den SavedState passt.
 */
@Serializable
data class MealDraft(
    val name: String = "",
    val portions: List<DraftPortion> = emptyList(),
    private val nextId: Long = 1,
) {
    fun add(item: Item): MealDraft = insert(portions.size, item)

    fun remove(portionId: Long): MealDraft = copy(portions = portions.filterNot { it.id == portionId })

    fun setGrams(portionId: Long, grams: Double): MealDraft {
        if (!(grams > 0 && grams.isFinite())) return this
        return copy(portions = portions.map { if (it.id == portionId) it.copy(grams = grams) else it })
    }

    /** Multipliziert alle Mengen. Gerundet, damit 1 → 0,1 → 1 wieder genau die alten Gramm ergibt. */
    fun scale(factor: Double): MealDraft {
        if (!(factor > 0 && factor.isFinite())) return this
        return copy(portions = portions.map { it.copy(grams = round(it.grams * factor * PRECISION) / PRECISION) })
    }

    /** Ersetzt eine Portion. Ein Meal bringt alle seine Portionen mit. */
    fun swap(portionId: Long, item: Item): MealDraft {
        val index = portions.indexOfFirst { it.id == portionId }
        return if (index < 0) this else remove(portionId).insert(index, item)
    }

    /** Die Portionen mit ihren aktuellen Foods. Die Ids sind die des Entwurfs. */
    fun resolve(foods: Map<Long, Food>): List<Portion> =
        portions.mapNotNull { draft -> foods[draft.foodId]?.let { Portion(draft.id, it, draft.grams) } }

    /** Eine einzelne Portion ohne Namen bleibt eine [Portion]. Leere Entwürfe ergeben null. */
    fun toItem(foods: Map<Long, Food>): Item? {
        val resolved = resolve(foods)
        val mealName = name.trim().ifEmpty { null }
        return when {
            resolved.isEmpty() -> null
            resolved.size == 1 && mealName == null -> resolved.single()
            else -> Meal(name = mealName, portions = resolved, isTemplate = false)
        }
    }

    fun hasSameContentAs(other: MealDraft): Boolean =
        name.trim() == other.name.trim() &&
            portions.map { it.foodId to it.grams } == other.portions.map { it.foodId to it.grams }

    private fun insert(index: Int, item: Item): MealDraft {
        val added = item.portions.mapIndexed { i, portion -> DraftPortion(nextId + i, portion.food.id, portion.grams) }
        return copy(
            portions = portions.take(index) + added + portions.drop(index),
            nextId = nextId + added.size,
        )
    }
}

/** Kopie zum Bearbeiten, mit den Mengen und dem Namen des Items. */
fun Item.toDraft(): MealDraft = MealDraft(name = (this as? Meal)?.name.orEmpty()).add(this)

private const val PRECISION = 1_000_000.0

@Serializable
data class DraftPortion(val id: Long, val foodId: Long, val grams: Double)
