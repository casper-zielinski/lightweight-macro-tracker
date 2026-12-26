package at.casperzielinski.macrotracker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import at.casperzielinski.macrotracker.backup.BackupMenu
import at.casperzielinski.macrotracker.ui.addfood.AddFoodRouteScreen
import at.casperzielinski.macrotracker.ui.createfood.EditFoodScreen
import at.casperzielinski.macrotracker.ui.home.HomeRouteScreen
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailRouteScreen
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import at.casperzielinski.macrotracker.ui.mealdetail.PendingMealPick
import at.casperzielinski.macrotracker.ui.mealdetail.PickFoodRouteScreen
import java.time.LocalDate

@Composable
fun MacroTrackerNavHost(
    initialBackStack: List<NavKey> = listOf(HomeRoute),
    openAddFoodSignal: Int = 0,
) {
    val backStack = rememberNavBackStack(*initialBackStack.toTypedArray())
    var pendingPick by remember { mutableStateOf<PendingMealPick?>(null) }

    LaunchedEffect(openAddFoodSignal) {
        if (openAddFoodSignal > 0) {
            val route = AddFoodRoute(LocalDate.now().toEpochDay())
            while (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
            if (backStack.lastOrNull() != route) {
                backStack.add(route)
            }
        }
    }

    fun goBack(from: NavKey) {
        if (backStack.size > 1 && backStack.lastOrNull() == from) {
            backStack.removeLastOrNull()
        }
    }

    fun navigateTo(route: NavKey) {
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = {
            val top = backStack.lastOrNull()
            if (top != null) goBack(top)
        },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<HomeRoute> {
                HomeRouteScreen(
                    onAddFood = { date -> navigateTo(AddFoodRoute(date.toEpochDay())) },
                    onOpenLog = { logId -> navigateTo(MealDetailRoute(MealDetailTarget.Log(logId))) },
                    topBarActions = { BackupMenu() },
                )
            }
            entry<AddFoodRoute> { route ->
                AddFoodRouteScreen(
                    date = LocalDate.ofEpochDay(route.epochDay),
                    onBack = { goBack(route) },
                    onLogged = { goBack(route) },
                    onOpenTemplate = { templateId ->
                        navigateTo(MealDetailRoute(MealDetailTarget.Template(templateId)))
                    },
                    onEditFood = { foodId -> navigateTo(EditFoodRoute(foodId)) },
                )
            }
            entry<MealDetailRoute> { route ->
                MealDetailRouteScreen(
                    target = route.target,
                    pendingPick = pendingPick,
                    onConsumePick = { pendingPick = null },
                    onBack = { goBack(route) },
                    onEditFood = { foodId -> navigateTo(EditFoodRoute(foodId)) },
                    onSwapPortion = { portionId ->
                        navigateTo(PickFoodRoute(target = route.target, swapPortionId = portionId))
                    },
                    onAddFoodItem = {
                        navigateTo(PickFoodRoute(target = route.target, swapPortionId = null))
                    },
                )
            }
            entry<PickFoodRoute> { route ->
                PickFoodRouteScreen(
                    isSwap = route.swapPortionId != null,
                    onBack = { goBack(route) },
                    onPick = { item ->
                        // Ein Doppeltipp trifft den Picker noch, während er schon schließt.
                        if (backStack.lastOrNull() == route) {
                            pendingPick = PendingMealPick(
                                target = route.target,
                                swapPortionId = route.swapPortionId,
                                item = item,
                            )
                            goBack(route)
                        }
                    },
                )
            }
            entry<EditFoodRoute> { route ->
                EditFoodScreen(
                    foodId = route.foodId,
                    onBack = { goBack(route) },
                )
            }
        },
    )
}
