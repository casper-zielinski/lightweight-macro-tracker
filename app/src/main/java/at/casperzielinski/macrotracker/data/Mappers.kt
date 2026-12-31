package at.casperzielinski.macrotracker.data

import at.casperzielinski.macrotracker.data.room.FoodEntity
import at.casperzielinski.macrotracker.data.room.LogWithItem
import at.casperzielinski.macrotracker.data.room.MealWithPortions
import at.casperzielinski.macrotracker.data.room.PortionEntity
import at.casperzielinski.macrotracker.data.room.PortionWithFood
import at.casperzielinski.macrotracker.data.room.SectionEntity
import at.casperzielinski.macrotracker.data.room.newUuid
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.NEW_ID
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.Section
import java.time.Instant
import java.time.LocalDate

fun FoodEntity.toFood() = Food(id, name, referenceGrams, Macros(kcal, proteinG, carbsG, fatG))

fun Food.toEntity(isHidden: Boolean, uuid: String = newUuid()) = FoodEntity(
    id = id,
    name = name,
    referenceGrams = referenceGrams,
    kcal = macrosPerReference.kcal,
    proteinG = macrosPerReference.proteinG,
    carbsG = macrosPerReference.carbsG,
    fatG = macrosPerReference.fatG,
    isHidden = isHidden,
    uuid = uuid,
)

fun PortionWithFood.toPortion() = Portion(portion.id, food.toFood(), portion.grams)

/** Immer eine neue Zeile, damit Kopien nie eine Portion teilen. */
fun Portion.toNewEntity(position: Int = 0, mealId: Long? = null, logId: Long? = null) =
    PortionEntity(NEW_ID, food.id, grams, position, mealId, logId)

fun MealWithPortions.toMeal() = Meal(
    id = meal.id,
    name = meal.name,
    portions = portions.sortedBy { it.portion.position }.map { it.toPortion() },
    isTemplate = meal.logId == null,
)

fun LogWithItem.toLogItem() = LogItem(
    id = log.id,
    date = LocalDate.ofEpochDay(log.epochDay),
    loggedAt = Instant.ofEpochMilli(log.loggedAtMillis),
    item = meal?.toMeal() ?: checkNotNull(portion) { "Log ${log.id} is empty" }.toPortion(),
    sectionId = log.sectionId,
    position = log.position,
    source = log.source,
    uuid = log.uuid,
)

fun SectionEntity.toSection() = Section(id, LocalDate.ofEpochDay(epochDay), name)
