package at.casperzielinski.macrotracker.data.fake

import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import java.time.Instant
import java.time.LocalDate

/** Feste Beispieldaten für Previews. [repository] liefert sie als gefülltes Fake-Repository. */
object SampleData {
    val oats = Food(1, "Oats", 100.0, Macros(370.0, 13.5, 58.7, 7.0))
    val chicken = Food(2, "Chicken Breast (raw)", 100.0, Macros(110.0, 23.1, 0.0, 1.9))
    val potatoes = Food(3, "Potatoes", 100.0, Macros(77.0, 2.0, 17.0, 0.1))
    val egg = Food(4, "Egg", 60.0, Macros(90.0, 7.5, 0.6, 6.6))
    val rice = Food(5, "Rice", 100.0, Macros(350.0, 7.0, 78.0, 0.6))
    val foods = listOf(oats, chicken, potatoes, egg, rice)

    val breakfast = Meal(6, "Breakfast", listOf(Portion(7, oats, 80.0), Portion(8, egg, 120.0)), isTemplate = true)
    val chickenRice = Meal(9, "Chicken & Rice", listOf(Portion(10, chicken, 250.0), Portion(11, rice, 100.0)), isTemplate = true)
    val templates = listOf(breakfast, chickenRice)

    fun logs(date: LocalDate = LocalDate.now()): List<LogItem> = listOf(
        LogItem(12, date, Instant.EPOCH, breakfast.copy(isTemplate = false)),
        LogItem(13, date, Instant.EPOCH, Meal(14, null, listOf(Portion(15, chicken, 200.0), Portion(16, potatoes, 300.0)), isTemplate = false)),
        LogItem(17, date, Instant.EPOCH, Portion(18, egg, 60.0)),
    )

    /** Heute und gestern sind befüllt. */
    suspend fun repository(today: LocalDate = LocalDate.now()) = FakeRepository().apply {
        foods.forEach { saveFood(it) }
        templates.forEach { saveTemplate(it) }
        (logs(today.minusDays(1)) + logs(today)).forEach { log(it.date, it.item) }
    }
}
