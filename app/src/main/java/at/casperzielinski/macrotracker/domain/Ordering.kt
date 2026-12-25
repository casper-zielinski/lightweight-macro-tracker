package at.casperzielinski.macrotracker.domain

import java.text.Collator

/** Gleiche Foods und gleicher Name gelten als dasselbe Item, auch bei anderen Mengen. */
val Item.contentKey: String
    get() = when (this) {
        is Portion -> "food:${food.id}"
        is Meal -> "meal:${portions.map { it.food.id }.sorted()}:${name.orEmpty()}"
    }

/** Alphabetisch, Umlaute und Groß-/Kleinschreibung wie im Wörterbuch. */
fun <T> List<T>.sortedByName(name: (T) -> String?): List<T> {
    val collator = Collator.getInstance()
    return sortedWith { a, b -> collator.compare(name(a).orEmpty(), name(b).orEmpty()) }
}
