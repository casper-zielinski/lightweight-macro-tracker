package at.casperzielinski.macrotracker.ui.navigation

import androidx.navigation3.runtime.NavKey
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute : NavKey

/** Mit [sectionId] landet alles Geloggte in dieser Section. */
@Serializable
data class AddFoodRoute(val epochDay: Long, val sectionId: Long? = null) : NavKey

@Serializable
data class MealDetailRoute(val target: MealDetailTarget) : NavKey

@Serializable
data class PickFoodRoute(
    val target: MealDetailTarget,
    val swapPortionId: Long? = null,
) : NavKey

@Serializable
data class EditFoodRoute(val foodId: Long? = null) : NavKey
