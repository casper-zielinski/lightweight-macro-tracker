package at.casperzielinski.macrotracker.data.seed

import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.FoodRepository
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.MealRepository
import at.casperzielinski.macrotracker.domain.NEW_ID
import at.casperzielinski.macrotracker.domain.Portion
import kotlinx.coroutines.flow.first

/** Werte je 100 g: kcal, Protein, Carbs (ohne Ballaststoffe), Fett. Generische Richtwerte, in der App änderbar. */
private fun per100g(name: String, kcal: Double, protein: Double, carbs: Double, fat: Double) =
    Food(name = name, referenceGrams = 100.0, macrosPerReference = Macros(kcal, protein, carbs, fat))

private val oats = per100g("Oats (raw weighed)", 372.0, 13.5, 58.7, 7.0)
private val rice = per100g("White rice (raw weighed)", 360.0, 6.8, 79.0, 0.7)
private val chicken = per100g("Chicken breast (raw weighed)", 120.0, 22.5, 0.0, 2.6)
private val salmon = per100g("Salmon (raw weighed)", 208.0, 20.4, 0.0, 13.4)
private val egg = per100g("Egg (raw weighed)", 143.0, 12.6, 0.7, 9.5)
private val sweetPotato = per100g("Sweet potato (raw weighed)", 86.0, 1.6, 17.1, 0.1)
private val vegetables = per100g("Mixed vegetables (raw weighed)", 50.0, 2.5, 6.5, 0.5)
private val tomato = per100g("Tomato", 18.0, 0.9, 2.7, 0.2)
private val milk16 = per100g("Milk 1.6%", 47.0, 3.4, 4.9, 1.6)
private val milk2 = per100g("Milk 2%", 51.0, 3.4, 4.8, 2.0)
private val skyr = per100g("Skyr, plain", 63.0, 11.0, 4.0, 0.2)
private val whey = per100g("Whey protein powder", 380.0, 76.0, 8.0, 5.0)
private val cacao = per100g("Cacao powder", 355.0, 20.0, 12.0, 21.0)
private val honey = per100g("Honey", 304.0, 0.3, 82.0, 0.0)
private val berries = per100g("Berry mix, frozen", 50.0, 1.0, 8.5, 0.4)

internal val starterFoods = listOf(
    oats, rice, chicken, salmon, egg, sweetPotato, vegetables, tomato,
    milk16, milk2, skyr, whey, cacao, honey, berries,
    per100g("Rump steak (raw weighed)", 135.0, 21.5, 0.0, 5.0),
    per100g("Ribeye steak (raw weighed)", 240.0, 19.0, 0.0, 18.0),
    per100g("Pork fillet (raw weighed)", 120.0, 21.0, 0.0, 3.5),
    per100g("Potatoes (raw weighed)", 77.0, 2.0, 15.7, 0.1),
    per100g("Onion (raw weighed)", 40.0, 1.1, 7.6, 0.1),
    per100g("Spinach (raw weighed)", 23.0, 2.9, 1.4, 0.4),
    per100g("Mushrooms (raw weighed)", 22.0, 3.1, 1.0, 0.3),
    per100g("Red bell pepper", 31.0, 1.0, 4.2, 0.3),
    per100g("Banana, peeled", 89.0, 1.1, 20.2, 0.3),
    per100g("Raspberries, frozen", 52.0, 1.2, 5.4, 0.7),
    per100g("Milk 0.9%", 41.0, 3.4, 4.9, 0.9),
    per100g("Low-fat quark (Magertopfen)", 67.0, 12.0, 4.0, 0.2),
    per100g("Chia seeds", 486.0, 17.0, 8.0, 31.0),
    per100g("Flax seeds", 534.0, 18.0, 2.0, 42.0),
    per100g("Peanut butter", 610.0, 26.0, 12.0, 50.0),
    per100g("Dark chocolate 70%", 570.0, 9.0, 34.0, 42.0),
    per100g("Rice cakes", 387.0, 8.0, 81.0, 2.8),
    per100g("Olive oil", 884.0, 0.0, 0.0, 100.0),
    per100g("Beetroot juice", 42.0, 1.0, 9.0, 0.0),
)

/** My Meals aus den häufigsten Kombinationen der SnapCalorie-Reports. */
internal val starterMeals: List<Pair<String, List<Pair<Food, Double>>>> = listOf(
    "Oats bowl" to listOf(oats to 50.0, milk16 to 250.0, whey to 20.0, cacao to 10.0, honey to 10.0, berries to 100.0),
    "Oats with 2% milk" to listOf(oats to 60.0, milk2 to 250.0, honey to 10.0, berries to 125.0),
    "Skyr berry bowl" to listOf(skyr to 200.0, berries to 100.0, cacao to 15.0),
    "Chicken, rice and veggies" to listOf(chicken to 225.0, rice to 75.0, vegetables to 200.0),
    "Chicken, eggs and rice" to listOf(chicken to 225.0, egg to 165.0, rice to 75.0, vegetables to 200.0),
    "Salmon and sweet potato" to listOf(salmon to 300.0, sweetPotato to 150.0, tomato to 150.0),
)

/**
 * Legt fehlende Foods und Vorlagen an. Vorhandene mit gleichem Namen bleiben unverändert,
 * auch ausgeblendete, damit Gelöschtes nicht zurückkommt.
 */
suspend fun addStarterData(foods: FoodRepository, meals: MealRepository) {
    val byName = foods.observeFoods(includeHidden = true).first().associateBy { it.name.lowercase() }.toMutableMap()
    for (food in starterFoods) {
        val key = food.name.lowercase()
        if (key !in byName) byName[key] = food.copy(id = foods.saveFood(food))
    }
    val templates = meals.observeTemplates().first().mapNotNull { it.name?.lowercase() }.toSet()
    for ((name, parts) in starterMeals) {
        if (name.lowercase() in templates) continue
        val portions = parts.map { (food, grams) ->
            Portion(food = byName.getValue(food.name.lowercase()), grams = grams)
        }
        meals.saveTemplate(Meal(id = NEW_ID, name = name, portions = portions, isTemplate = true))
    }
}
