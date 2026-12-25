package at.casperzielinski.macrotracker.ui.navigation

import androidx.navigation3.runtime.NavKey
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute : NavKey

@Serializable
data class AddFoodRoute(val epochDay: Long) : NavKey

@Serializable
data class MealDetailRoute(val target: MealDetailTarget) : NavKey

@Serializable
data class PickFoodRoute(
    val target: MealDetailTarget,
    val swapPortionId: Long? = null,
) : NavKey

@Serializable
data class EditFoodRoute(val foodId: Long? = null) : NavKey
