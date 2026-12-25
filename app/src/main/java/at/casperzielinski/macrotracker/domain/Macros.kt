package at.casperzielinski.macrotracker.domain

data class Macros(val kcal: Double, val proteinG: Double, val carbsG: Double, val fatG: Double) {
    operator fun plus(other: Macros) =
        Macros(kcal + other.kcal, proteinG + other.proteinG, carbsG + other.carbsG, fatG + other.fatG)

    operator fun times(factor: Double) =
        Macros(kcal * factor, proteinG * factor, carbsG * factor, fatG * factor)

    companion object {
        val ZERO = Macros(0.0, 0.0, 0.0, 0.0)
    }
}

fun Iterable<Macros>.sum(): Macros = fold(Macros.ZERO, Macros::plus)
