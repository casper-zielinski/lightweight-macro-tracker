package at.casperzielinski.macrotracker.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.backup.BackupMenu
import at.casperzielinski.macrotracker.ui.addfood.AddFoodRouteScreen
import at.casperzielinski.macrotracker.ui.createfood.EditFoodScreen
import at.casperzielinski.macrotracker.ui.home.HomeRouteScreen
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import java.time.LocalDate

@Composable
fun MacroTrackerNavHost(
    startDestination: NavKey = HomeRoute,
) {
    val backStack = rememberNavBackStack(startDestination)

    fun goBack() {
        if (backStack.size > 1) {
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
        onBack = ::goBack,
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
                    onBack = ::goBack,
                    onLogged = ::goBack,
                    onOpenTemplate = { templateId ->
                        navigateTo(MealDetailRoute(MealDetailTarget.Template(templateId)))
                    },
                )
            }
            entry<MealDetailRoute> { route ->
                PlaceholderSubScreen(
                    title = stringResource(R.string.title_meal_detail),
                    subtitle = route.target.toString(),
                    onBack = ::goBack,
                )
            }
            entry<EditFoodRoute> { route ->
                EditFoodScreen(
                    foodId = route.foodId,
                    onBack = ::goBack,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceholderSubScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
