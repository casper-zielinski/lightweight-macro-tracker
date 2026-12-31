package at.casperzielinski.macrotracker.domain

import java.time.Instant
import java.time.LocalDate

/** Id eines Objekts, das noch nicht gespeichert ist. */
const val NEW_ID = 0L

data class Food(
    val id: Long = NEW_ID,
    val name: String,
    /** [macrosPerReference] gilt für so viele Gramm. */
    val referenceGrams: Double,
    val macrosPerReference: Macros,
) {
    init {
        require(referenceGrams > 0) { "referenceGrams must be positive" }
    }
}

/** Etwas, das geloggt werden kann: eine einzelne [Portion] oder ein [Meal]. */
sealed interface Item {
    val id: Long
    val name: String?
    val macros: Macros
}

data class Portion(override val id: Long = NEW_ID, val food: Food, val grams: Double) : Item {
    override val name get() = food.name
    /** Menge als Vielfaches der Referenzmenge. */
    val servings get() = grams / food.referenceGrams
    override val macros get() = food.macrosPerReference * servings
}

data class Meal(
    override val id: Long = NEW_ID,
    override val name: String?,
    val portions: List<Portion>,
    val isTemplate: Boolean,
) : Item {
    override val macros get() = portions.map { it.macros }.sum()
}

/** Die Portionen eines Items, egal ob einzelnes Food oder Meal. */
val Item.portions: List<Portion>
    get() = when (this) {
        is Portion -> listOf(this)
        is Meal -> portions
    }

/** Wo ein Eintrag entstanden ist. */
enum class LogSource { PHONE, WEB }

data class LogItem(
    val id: Long,
    val date: LocalDate,
    val loggedAt: Instant,
    val item: Item,
    /** Ohne Section steht der Eintrag über allen Sections. */
    val sectionId: Long? = null,
    /** Reihenfolge innerhalb der Section. */
    val position: Int = 0,
    val source: LogSource = LogSource.PHONE,
    /** Auf allen Geräten gleich, für den Sync. Leer, solange nicht gespeichert. */
    val uuid: String = "",
)

/** Benannter Abschnitt eines einzelnen Tages, z. B. "Breakfast". */
data class Section(val id: Long, val date: LocalDate, val name: String)

/** Nicht gespeichert, wird aus den LogItems und Sections eines Datums gebaut. */
data class DayLog(
    val date: LocalDate,
    val entries: List<LogItem>,
    val sections: List<Section> = emptyList(),
) {
    val totalMacros get() = entries.map { it.item.macros }.sum()
}
