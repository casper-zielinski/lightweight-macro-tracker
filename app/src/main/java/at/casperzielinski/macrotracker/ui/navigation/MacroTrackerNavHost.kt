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
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.toDraft
import at.casperzielinski.macrotracker.ui.addfood.AddFoodRouteScreen
import at.casperzielinski.macrotracker.ui.createfood.EditFoodScreen
import at.casperzielinski.macrotracker.ui.home.HomeRouteScreen
import at.casperzielinski.macrotracker.ui.mealdetail.EntryPurpose
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailRouteScreen
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import at.casperzielinski.macrotracker.ui.mealdetail.PendingMealPick
import at.casperzielinski.macrotracker.ui.mealdetail.PickFoodRouteScreen
import at.casperzielinski.macrotracker.ui.mealdetail.PickedEntry
import at.casperzielinski.macrotracker.ui.streak.StreakAction
import at.casperzielinski.macrotracker.ui.sync.SyncAction
import java.time.LocalDate

@Composable
fun MacroTrackerNavHost(
    initialBackStack: List<NavKey> = listOf(HomeRoute),
    openAddFoodSignal: Int = 0,
) {
    val backStack = rememberNavBackStack(*initialBackStack.toTypedArray())
    var pendingPick by remember { mutableStateOf<PendingMealPick?>(null) }
    var pendingEntry by remember { mutableStateOf<Pair<AddFoodRoute, PickedEntry>?>(null) }

    LaunchedEffect(openAddFoodSignal) {
        if (openAddFoodSignal > 0) {
            val route = AddFoodRoute(LocalDate.now().toEpochDay())
            // Offene Screens bleiben darunter liegen, sonst gingen ungespeicherte Änderungen verloren.
            backStack.remove(route)
            backStack.add(route)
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

    /** Zeigt die Foods eines Meals, bevor es geloggt oder hinzugefügt wird. */
    fun openMeal(from: NavKey, meal: Meal, purpose: EntryPurpose) {
        // Jedes Öffnen hat eine eigene Id, darum fängt navigateTo den Doppeltipp hier nicht ab.
        if (backStack.lastOrNull() == from) {
            backStack.add(MealDetailRoute(MealDetailTarget.Entry(System.nanoTime(), meal.toDraft(), purpose)))
        }
    }

    fun pick(route: PickFoodRoute, item: Item) {
        // Ein Doppeltipp trifft den Picker noch, während er schon schließt.
        if (backStack.lastOrNull() == route) {
            pendingPick = PendingMealPick(target = route.target, swapPortionId = route.swapPortionId, item = item)
            goBack(route)
        }
    }

    fun finishEntry(route: MealDetailRoute, picked: PickedEntry) {
        val purpose = (route.target as? MealDetailTarget.Entry)?.purpose ?: return
        if (backStack.lastOrNull() != route) return
        goBack(route)
        if (purpose is EntryPurpose.Log) {
            val addFood = AddFoodRoute(purpose.epochDay, purpose.sectionId)
            // Das Widget kann Add Food inzwischen aus dem Stack darunter weggeholt haben.
            if (backStack.lastOrNull() != addFood) {
                backStack.remove(addFood)
                backStack.add(addFood)
            }
            pendingEntry = addFood to picked
        } else {
            (backStack.lastOrNull() as? PickFoodRoute)?.let { pick(it, picked.item) }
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
                    onAddFood = { date, sectionId -> navigateTo(AddFoodRoute(date.toEpochDay(), sectionId)) },
                    onOpenLog = { logId -> navigateTo(MealDetailRoute(MealDetailTarget.Log(logId))) },
                    topBarActions = {
                        StreakAction()
                        SyncAction()
                        BackupMenu()
                    },
                )
            }
            entry<AddFoodRoute> { route ->
                AddFoodRouteScreen(
                    date = LocalDate.ofEpochDay(route.epochDay),
                    sectionId = route.sectionId,
                    onBack = { goBack(route) },
                    onLogged = { goBack(route) },
                    onOpenTemplate = { templateId ->
                        navigateTo(MealDetailRoute(MealDetailTarget.Template(templateId)))
                    },
                    onEditFood = { foodId -> navigateTo(EditFoodRoute(foodId)) },
                    onOpenMeal = { meal -> openMeal(route, meal, EntryPurpose.Log(route.epochDay, route.sectionId)) },
                    pendingEntry = pendingEntry?.takeIf { it.first == route }?.second,
                    onConsumeEntry = { pendingEntry = null },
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
                    onPicked = { picked -> finishEntry(route, picked) },
                )
            }
            entry<PickFoodRoute> { route ->
                PickFoodRouteScreen(
                    isSwap = route.swapPortionId != null,
                    onBack = { goBack(route) },
                    onPick = { item -> pick(route, item) },
                    onOpenMeal = { meal ->
                        openMeal(route, meal, if (route.swapPortionId != null) EntryPurpose.Swap else EntryPurpose.Add)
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
