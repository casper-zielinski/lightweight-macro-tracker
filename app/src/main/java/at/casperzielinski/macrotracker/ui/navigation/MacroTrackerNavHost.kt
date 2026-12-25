package at.casperzielinski.macrotracker.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.ui.createfood.EditFoodScreen
import at.casperzielinski.macrotracker.ui.mealdetail.MealDetailTarget
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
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
                HomePlaceholderScreen(
                    onAddFood = { navigateTo(AddFoodRoute(LocalDate.now().toEpochDay())) },
                    onOpenMealDetail = { navigateTo(MealDetailRoute(MealDetailTarget.Log(1L))) },
                    onCreateFood = { navigateTo(EditFoodRoute(foodId = null)) },
                )
            }
            entry<AddFoodRoute> { route ->
                PlaceholderSubScreen(
                    title = stringResource(R.string.title_add_food),
                    subtitle = LocalDate.ofEpochDay(route.epochDay).toString(),
                    onBack = ::goBack,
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
private fun HomePlaceholderScreen(
    onAddFood: () -> Unit,
    onOpenMealDetail: () -> Unit,
    onCreateFood: () -> Unit,
) {
    val macroColors = MacroTrackerTheme.macroColors
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddFood,
                containerColor = macroColors.accentCoral,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.action_add_food),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.placeholder_home),
                style = MaterialTheme.typography.headlineSmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(R.string.macro_protein),
                    color = macroColors.protein,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.macro_carbs),
                    color = macroColors.carbs,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.macro_fat),
                    color = macroColors.fat,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Button(onClick = onAddFood) {
                Text(stringResource(R.string.title_add_food))
            }
            OutlinedButton(onClick = onOpenMealDetail) {
                Text(stringResource(R.string.title_meal_detail))
            }
            OutlinedButton(onClick = onCreateFood) {
                Text(stringResource(R.string.title_create_food))
            }
        }
    }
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

@Preview(showBackground = true)
@Composable
private fun HomePlaceholderPreview() {
    MacroTrackerTheme {
        HomePlaceholderScreen(onAddFood = {}, onOpenMealDetail = {}, onCreateFood = {})
    }
}
