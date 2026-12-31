package at.casperzielinski.macrotracker.ui.mealdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.ui.addfood.AddFoodEntry
import at.casperzielinski.macrotracker.ui.addfood.AddFoodUiState
import at.casperzielinski.macrotracker.ui.addfood.AddFoodViewModel
import at.casperzielinski.macrotracker.ui.components.AmountStepper
import at.casperzielinski.macrotracker.ui.components.MacroBadgesRow
import at.casperzielinski.macrotracker.ui.components.displaySubtitle
import at.casperzielinski.macrotracker.ui.components.displayTitle
import at.casperzielinski.macrotracker.ui.components.roundedKcal
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodForm
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodViewModel
import at.casperzielinski.macrotracker.ui.createfood.formatEditableNumber
import at.casperzielinski.macrotracker.ui.createfood.parseDecimal
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate

enum class PickFoodTab {
    Home,
    MyMeals,
    Create,
}

@Composable
fun PickFoodRouteScreen(
    isSwap: Boolean,
    onBack: () -> Unit,
    onPick: (Item) -> Unit,
    onOpenMeal: (Meal) -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel = viewModel<AddFoodViewModel>(
        factory = AddFoodViewModel.factory(context.appContainer, LocalDate.now()),
    )
    val createFoodViewModel = viewModel<CreateFoodViewModel>(
        factory = CreateFoodViewModel.factory(context.appContainer, foodId = null),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val createFoodState by createFoodViewModel.state.collectAsStateWithLifecycle()
    val currentOnPick by rememberUpdatedState(onPick)

    LaunchedEffect(createFoodViewModel) {
        // Neu Angelegtes kommt gleich mit der Referenzmenge ins Meal. Die Menge lässt sich dort ändern.
        createFoodViewModel.created.collect { currentOnPick(it) }
    }

    PickFoodScreen(
        state = state,
        isSwap = isSwap,
        onBack = onBack,
        onQueryChange = viewModel::setQuery,
        onPick = onPick,
        onOpenMeal = onOpenMeal,
        onStartCreate = createFoodViewModel::setName,
        createForm = { formModifier, contentPadding ->
            CreateFoodForm(
                state = createFoodState,
                onNameChange = createFoodViewModel::setName,
                onReferenceGramsChange = createFoodViewModel::setReferenceGrams,
                onKcalChange = createFoodViewModel::setKcal,
                onProteinChange = createFoodViewModel::setProtein,
                onCarbsChange = createFoodViewModel::setCarbs,
                onFatChange = createFoodViewModel::setFat,
                onSave = createFoodViewModel::save,
                contentPadding = contentPadding,
                modifier = formModifier,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickFoodScreen(
    state: AddFoodUiState,
    isSwap: Boolean,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onPick: (Item) -> Unit,
    onOpenMeal: (Meal) -> Unit = {},
    /** Die Suche fand nichts: Das Formular beginnt mit dem gesuchten Namen. */
    onStartCreate: (name: String) -> Unit = {},
    createForm: @Composable (Modifier, PaddingValues) -> Unit = { _, _ -> },
) {
    var selectedTab by rememberSaveable { mutableStateOf(PickFoodTab.Home) }
    var adjustingItem by remember { mutableStateOf<Portion?>(null) }

    val entries = when (selectedTab) {
        PickFoodTab.Home -> state.entries
        PickFoodTab.MyMeals -> state.myMeals
        PickFoodTab.Create -> emptyList()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (isSwap) R.string.title_swap_food else R.string.title_add_food_to_meal,
                        ),
                    )
                },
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
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(WindowInsets(top = innerPadding.calculateTopPadding())),
        ) {
            if (selectedTab != PickFoodTab.Create) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.placeholder_search_foods),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_clear_search),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            val tabs = PickFoodTab.entries
            PrimaryTabRow(
                selectedTabIndex = tabs.indexOf(selectedTab),
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabs.indexOf(selectedTab), matchContentSize = true),
                        width = 48.dp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                divider = {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                },
            ) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    Tab(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                text = stringResource(
                                    when (tab) {
                                        PickFoodTab.Home -> R.string.tab_home
                                        PickFoodTab.MyMeals -> R.string.tab_my_meals
                                        PickFoodTab.Create -> R.string.tab_create
                                    },
                                ),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        },
                    )
                }
            }

            if (selectedTab == PickFoodTab.Create) {
                createForm(
                    Modifier
                        .fillMaxSize()
                        .imePadding(),
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    ),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (entries.isEmpty() && !state.isLoading) {
                        item(key = "empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.add_food_no_matches),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = {
                                            if (state.query.isNotBlank()) onStartCreate(state.query.trim())
                                            selectedTab = PickFoodTab.Create
                                        },
                                    ) {
                                        Text(stringResource(R.string.action_create_food))
                                    }
                                }
                            }
                        }
                    } else {
                        items(items = entries, key = { it.key }) { entry ->
                            PickFoodEntryCard(
                                entry = entry,
                                isSwap = isSwap,
                                onCardClick = {
                                    when (val item = entry.item) {
                                        is Portion -> adjustingItem = item
                                        is Meal -> onOpenMeal(item)
                                    }
                                },
                                onActionClick = { onPick(entry.item) },
                            )
                        }
                    }
                }
            }
        }
    }

    adjustingItem?.let { item ->
        PickAmountDialog(
            item = item,
            isSwap = isSwap,
            onDismiss = { adjustingItem = null },
            onConfirm = { adjusted ->
                adjustingItem = null
                onPick(adjusted)
            },
        )
    }
}

@Composable
private fun PickFoodEntryCard(
    entry: AddFoodEntry,
    isSwap: Boolean,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit,
) {
    val macroColors = MacroTrackerTheme.macroColors
    val item = entry.item
    val title = item.displayTitle()
    val subtitle = item.displaySubtitle()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onCardClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                entry.lastLoggedOn?.let { date ->
                    Text(
                        text = date.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cal_short_format, item.macros.roundedKcal()),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MacroBadgesRow(macros = item.macros)
                }
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(macroColors.addToMealBlue)
                    .clickable(onClick = onActionClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        if (isSwap) R.drawable.ic_swap_horiz else R.drawable.ic_add,
                    ),
                    contentDescription = stringResource(
                        if (isSwap) R.string.action_pick_swap else R.string.action_pick_add,
                        title,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun PickAmountDialog(
    item: Portion,
    isSwap: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Item) -> Unit,
) {
    var text by remember(item) {
        mutableStateOf(formatEditableNumber(item.grams))
    }
    val parsed = parseDecimal(text)?.takeIf { it > 0.0 }
    val adjusted = parsed?.let { item.copy(grams = it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = item.displayTitle(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AmountStepper(
                    text = text,
                    onTextChange = { text = it },
                    isServings = false,
                ) { fieldModifier ->
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = {
                            Text(
                                stringResource(R.string.label_amount_grams),
                            )
                        },
                        suffix = {
                            Text(
                                stringResource(R.string.unit_grams),
                            )
                        },
                        isError = parsed == null,
                        supportingText = if (parsed == null) {
                            { Text(stringResource(R.string.error_positive_number)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { adjusted?.let(onConfirm) }),
                        modifier = fieldModifier,
                    )
                }
                val preview = adjusted?.macros ?: item.macros
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.cal_short_format, preview.roundedKcal()),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    MacroBadgesRow(macros = preview)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = adjusted != null,
                onClick = { adjusted?.let(onConfirm) },
            ) {
                Text(stringResource(if (isSwap) R.string.action_swap else R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
