package at.casperzielinski.macrotracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealDraftTest {
    private val oats = Food(1, "Oats", 100.0, Macros(370.0, 13.5, 58.7, 7.0))
    private val egg = Food(2, "Egg", 60.0, Macros(90.0, 7.5, 0.6, 6.6))
    private val foods = listOf(oats, egg).associateBy { it.id }
    private val meal = Meal(9, "Breakfast", listOf(Portion(5, oats, 80.0), Portion(6, egg, 120.0)), isTemplate = true)

    @Test
    fun addingAMealTakesItsPortions() {
        val draft = MealDraft().add(Portion(food = egg, grams = 60.0)).add(meal)

        assertEquals(listOf("Egg" to 60.0, "Oats" to 80.0, "Egg" to 120.0), draft.content())
        assertEquals("", draft.name)
    }

    @Test
    fun idsStayUniqueAfterRemoving() {
        val draft = MealDraft().add(meal)
        val removedId = draft.portions.last().id

        val changed = draft.remove(removedId).add(Portion(food = egg, grams = 60.0))

        assertFalse(changed.portions.any { it.id == removedId })
        assertEquals(changed.portions.size, changed.portions.distinctBy { it.id }.size)
    }

    @Test
    fun gramsOfOnePortionCanBeChanged() {
        val draft = MealDraft().add(meal)

        assertEquals(listOf("Oats" to 55.5, "Egg" to 120.0), draft.setGrams(draft.portions[0].id, 55.5).content())
    }

    @Test
    fun nonPositiveGramsAreIgnored() {
        val draft = MealDraft().add(meal)

        assertEquals(draft, draft.setGrams(draft.portions[0].id, 0.0))
        assertEquals(draft, draft.setGrams(draft.portions[0].id, Double.NaN))
    }

    @Test
    fun swapReplacesInPlace() {
        val draft = MealDraft().add(meal)

        val swapped = draft.swap(draft.portions[0].id, Portion(food = egg, grams = 60.0))

        assertEquals(listOf("Egg" to 60.0, "Egg" to 120.0), swapped.content())
    }

    @Test
    fun swapWithAMealInsertsAllItsPortions() {
        val draft = MealDraft().add(Portion(food = egg, grams = 60.0)).add(Portion(food = oats, grams = 10.0))

        val swapped = draft.swap(draft.portions[0].id, meal)

        assertEquals(listOf("Oats" to 80.0, "Egg" to 120.0, "Oats" to 10.0), swapped.content())
    }

    @Test
    fun singleUnnamedPortionBecomesAPortion() {
        val item = MealDraft(name = " ").add(Portion(food = egg, grams = 60.0)).toItem(foods)

        assertTrue(item is Portion)
    }

    @Test
    fun namedOrLargerDraftBecomesAMeal() {
        val named = MealDraft(name = " Eggs ").add(Portion(food = egg, grams = 60.0)).toItem(foods) as Meal
        val unnamed = MealDraft().add(meal).toItem(foods) as Meal

        assertEquals("Eggs", named.name)
        assertNull(unnamed.name)
        assertEquals(2, unnamed.portions.size)
    }

    @Test
    fun emptyDraftIsNoItem() {
        assertNull(MealDraft().toItem(foods))
    }

    @Test
    fun sameContentIgnoresIdsAndSurroundingSpaces() {
        val draft = MealDraft(name = "Breakfast").add(meal)
        val readded = MealDraft(name = "Breakfast ").add(Portion(food = egg, grams = 1.0)).let {
            it.remove(it.portions.single().id).add(meal)
        }

        assertTrue(draft.hasSameContentAs(readded))
        assertFalse(draft.hasSameContentAs(draft.setGrams(draft.portions[0].id, 81.0)))
        assertFalse(draft.hasSameContentAs(draft.copy(name = "Lunch")))
    }

    private fun MealDraft.content() = resolve(foods).map { it.name to it.grams }
}
