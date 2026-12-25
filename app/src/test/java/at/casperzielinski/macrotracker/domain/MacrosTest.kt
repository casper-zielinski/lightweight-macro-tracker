package at.casperzielinski.macrotracker.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MacrosTest {
    private val oats = Food(1, "Oats", 100.0, Macros(370.0, 13.5, 58.7, 7.0))
    private val egg = Food(2, "Egg", 60.0, Macros(90.0, 7.5, 0.6, 6.6))

    @Test
    fun portionScalesByGrams() {
        assertMacros(Macros(185.0, 6.75, 29.35, 3.5), Portion(food = oats, grams = 50.0).macros)
    }

    @Test
    fun portionScalesFromReferenceOtherThan100Grams() {
        assertMacros(Macros(180.0, 15.0, 1.2, 13.2), Portion(food = egg, grams = 120.0).macros)
    }

    @Test
    fun portionAtReferenceKeepsValues() {
        assertMacros(egg.macrosPerReference, Portion(food = egg, grams = 60.0).macros)
    }

    @Test
    fun portionWithZeroGramsIsZero() {
        assertMacros(Macros.ZERO, Portion(food = oats, grams = 0.0).macros)
    }

    @Test
    fun mealSumsItsPortions() {
        assertMacros(Macros(275.0, 14.25, 29.95, 10.1), meal(null).macros)
    }

    @Test
    fun emptySumIsZero() {
        assertMacros(Macros.ZERO, emptyList<Macros>().sum())
    }

    @Test
    fun dayLogSumsPortionsAndMeals() {
        val date = LocalDate.of(2026, 12, 25)
        val day = DayLog(
            date,
            listOf(
                LogItem(1, date, Instant.EPOCH, meal("Breakfast")),
                LogItem(2, date, Instant.EPOCH, Portion(food = oats, grams = 100.0)),
            ),
        )

        assertMacros(Macros(645.0, 27.75, 88.65, 17.1), day.totalMacros)
    }

    @Test
    fun sumsAreNotRounded() {
        val food = Food(3, "Third", 3.0, Macros(1.0, 1.0, 1.0, 1.0))
        val portions = List(3) { Portion(food = food, grams = 1.0) }

        assertEquals(1.0, Meal(name = null, portions = portions, isTemplate = false).macros.kcal, 1e-9)
    }

    @Test
    fun portionIsNamedAfterItsFoodAndMealNameIsOptional() {
        assertEquals("Oats", Portion(food = oats, grams = 1.0).name)
        assertNull(meal(null).name)
    }

    @Test
    fun foodNeedsPositiveReference() {
        assertThrows(IllegalArgumentException::class.java) { oats.copy(referenceGrams = 0.0) }
    }

    private fun meal(name: String?) = Meal(
        name = name,
        portions = listOf(Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)),
        isTemplate = false,
    )

    private fun assertMacros(expected: Macros, actual: Macros) {
        assertEquals("kcal", expected.kcal, actual.kcal, 1e-9)
        assertEquals("protein", expected.proteinG, actual.proteinG, 1e-9)
        assertEquals("carbs", expected.carbsG, actual.carbsG, 1e-9)
        assertEquals("fat", expected.fatG, actual.fatG, 1e-9)
    }
}
