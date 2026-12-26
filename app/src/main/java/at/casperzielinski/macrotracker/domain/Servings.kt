package at.casperzielinski.macrotracker.domain

/** Schritte unter 1. Ab 1 geht es in ganzen Schritten weiter. */
private val SMALL_STEPS = listOf(0.1, 0.25, 0.5, 1.0)

const val MIN_SERVINGS_STEP = 0.1

/** Der Wert nach einem Tipp auf Plus. */
fun nextServings(servings: Double): Double = SMALL_STEPS.firstOrNull { it > servings } ?: (servings + 1)

/** Der Wert nach einem Tipp auf Minus. Unter [MIN_SERVINGS_STEP] geht es nicht. */
fun previousServings(servings: Double): Double = when {
    servings >= 2 -> servings - 1
    servings > 1 -> 1.0
    else -> SMALL_STEPS.lastOrNull { it < servings } ?: servings
}
