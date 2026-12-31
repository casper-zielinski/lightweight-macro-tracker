package at.casperzielinski.macrotracker.sync

import at.casperzielinski.macrotracker.data.room.FoodEntity
import at.casperzielinski.macrotracker.data.room.LogWithItem
import at.casperzielinski.macrotracker.domain.LogSource
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.sum
import java.time.LocalDate
import kotlinx.serialization.Serializable

/**
 * Ein Eintrag, wie er online liegt: vollständige Kopie mit den Werten der Foods und dem Namen der Section.
 * Gleicher Aufbau wie in `web/src/sync.ts`.
 */
@Serializable
data class SharedLog(
    val id: String,
    /** ISO, z. B. 2026-12-31. */
    val date: String,
    val loggedAtMillis: Long,
    val source: LogSource,
    val section: String?,
    val name: String?,
    val portions: List<SharedPortion>,
) {
    val day: LocalDate get() = LocalDate.parse(date)
    val title: String get() = name ?: portions.joinToString(", ") { it.food.name }
    val macros: Macros get() = portions.map { it.macros }.sum()

    /** Nur damit kann die App etwas anfangen. */
    val isUsable: Boolean get() = portions.isNotEmpty() && portions.all { it.grams > 0 && it.food.referenceGrams > 0 }
}

@Serializable
data class SharedPortion(val grams: Double, val food: SharedFood) {
    val macros: Macros
        get() = Macros(food.kcal, food.proteinG, food.carbsG, food.fatG) * (grams / food.referenceGrams)
}

@Serializable
data class SharedFood(
    val id: String,
    val name: String,
    val referenceGrams: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

/** Die Längen entsprechen den Grenzen in der Datenbank (`supabase/migrations`). */
internal fun LogWithItem.toShared(sectionName: String?) = SharedLog(
    id = log.uuid,
    date = LocalDate.ofEpochDay(log.epochDay).toString(),
    loggedAtMillis = log.loggedAtMillis,
    source = log.source,
    section = sectionName?.take(200)?.ifEmpty { null },
    name = meal?.meal?.name?.take(500)?.ifEmpty { null },
    portions = (meal?.portions?.sortedBy { it.portion.position } ?: listOfNotNull(portion))
        .map { SharedPortion(it.portion.grams, it.food.toShared()) },
)

private fun FoodEntity.toShared() = SharedFood(uuid, name, referenceGrams, kcal, proteinG, carbsG, fatG)

internal fun SharedFood.toEntity() =
    FoodEntity(id = 0, name, referenceGrams, kcal, proteinG, carbsG, fatG, isHidden = false, uuid = id)

/** Gleicher Name und gleiche Werte: dasselbe Food, auch wenn jedes Gerät es selbst angelegt hat. */
internal fun FoodEntity.isSameAs(other: SharedFood): Boolean =
    toShared().copy(id = other.id, name = other.name) == other && name.trim().equals(other.name.trim(), ignoreCase = true)
