package at.casperzielinski.macrotracker.ui.addfood

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.ui.components.AmountStepper
import at.casperzielinski.macrotracker.ui.components.MacroBadgesRow
import at.casperzielinski.macrotracker.ui.components.displaySubtitle
import at.casperzielinski.macrotracker.ui.components.displayTitle
import at.casperzielinski.macrotracker.ui.components.formatDisplayGrams
import at.casperzielinski.macrotracker.ui.components.roundedKcal
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodForm
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodUiState
import at.casperzielinski.macrotracker.ui.createfood.CreateFoodViewModel
import at.casperzielinski.macrotracker.ui.createfood.formatEditableNumber
import at.casperzielinski.macrotracker.ui.createfood.parseDecimal
import at.casperzielinski.macrotracker.ui.mealdetail.PickedEntry
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.collectLatest

enum class AddFoodTab {
    Home,
    MyMeals,
    Create,
}

@Composable
fun AddFoodRouteScreen(
    date: LocalDate,
    sectionId: Long? = null,
    onBack: () -> Unit,
    onLogged: () -> Unit,
    onOpenTemplate: (Long) -> Unit,
    onEditFood: (Long) -> Unit = {},
    onOpenMeal: (Meal) -> Unit = {},
    pendingEntry: PickedEntry? = null,
    onConsumeEntry: () -> Unit = {},
) {
    val context = LocalContext.current
    val addFoodViewModel = viewModel<AddFoodViewModel>(
        factory = AddFoodViewModel.factory(context.appContainer, date, sectionId),
    )
    val createFoodViewModel = viewModel<CreateFoodViewModel>(
        factory = CreateFoodViewModel.factory(context.appContainer, foodId = null),
    )
    LaunchedEffect(pendingEntry) {
        if (pendingEntry != null) {
            if (pendingEntry.logNow) {
                addFoodViewModel.log(pendingEntry.item)
            } else {
                addFoodViewModel.addToMeal(pendingEntry.item)
            }
            onConsumeEntry()
        }
    }

    AddFoodRouteContent(
        addFoodViewModel = addFoodViewModel,
        createFoodViewModel = createFoodViewModel,
        onBack = onBack,
        onLogged = onLogged,
        onOpenTemplate = onOpenTemplate,
        onEditFood = onEditFood,
        onOpenMeal = onOpenMeal,
    )
}

@Composable
internal fun AddFoodRouteContent(
    addFoodViewModel: AddFoodViewModel,
    createFoodViewModel: CreateFoodViewModel,
    onBack: () -> Unit,
    onLogged: () -> Unit,
    onOpenTemplate: (Long) -> Unit,
    onEditFood: (Long) -> Unit = {},
    onOpenMeal: (Meal) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val state by addFoodViewModel.state.collectAsStateWithLifecycle()
    val createFoodState by createFoodViewModel.state.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(AddFoodTab.Home) }
    val loggedMessage = stringResource(R.string.message_logged)

    LaunchedEffect(addFoodViewModel) {
        addFoodViewModel.logged.collectLatest {
            if (addFoodViewModel.state.value.yourMeal.portions.isEmpty()) {
                onLogged()
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = loggedMessage,
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }
    LaunchedEffect(createFoodViewModel) {
        createFoodViewModel.created.collect { item ->
            selectedTab = AddFoodTab.Home
            // Loggen wie mit dem grünen Plus: schließt den Screen, solange "Your Meal" leer ist.
            addFoodViewModel.log(item)
        }
    }

    AddFoodScreen(
        state = state,
        createFoodState = createFoodState,
        selectedTab = selectedTab,
        snackbarHostState = snackbarHostState,
        onSelectTab = { selectedTab = it },
        onBack = onBack,
        onQueryChange = addFoodViewModel::setQuery,
        onAddToMeal = addFoodViewModel::addToMeal,
        onQuickLog = addFoodViewModel::log,
        onRemoveFromMeal = addFoodViewModel::removeFromMeal,
        onSetYourMealGrams = addFoodViewModel::setGrams,
        onSetMealName = addFoodViewModel::setMealName,
        onQuickSave = addFoodViewModel::quickSave,
        onOpenTemplate = onOpenTemplate,
        onEditFood = onEditFood,
        onOpenMeal = onOpenMeal,
        onCreateNameChange = createFoodViewModel::setName,
        onCreateReferenceGramsChange = createFoodViewModel::setReferenceGrams,
        onCreateKcalChange = createFoodViewModel::setKcal,
        onCreateProteinChange = createFoodViewModel::setProtein,
        onCreateCarbsChange = createFoodViewModel::setCarbs,
        onCreateFatChange = createFoodViewModel::setFat,
        onCreateFoodSave = createFoodViewModel::save,
        onCreateMealSave = createFoodViewModel::saveAsMeal,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    state: AddFoodUiState,
    createFoodState: CreateFoodUiState,
    selectedTab: AddFoodTab,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSelectTab: (AddFoodTab) -> Unit,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onAddToMeal: (Item) -> Unit,
    onQuickLog: (Item) -> Unit,
    onRemoveFromMeal: (Long) -> Unit,
    onSetYourMealGrams: (Long, Double) -> Unit,
    onSetMealName: (String) -> Unit,
    onQuickSave: () -> Unit,
    onOpenTemplate: (Long) -> Unit,
    onEditFood: (Long) -> Unit = {},
    onOpenMeal: (Meal) -> Unit = {},
    onCreateNameChange: (String) -> Unit,
    onCreateReferenceGramsChange: (String) -> Unit,
    onCreateKcalChange: (String) -> Unit,
    onCreateProteinChange: (String) -> Unit,
    onCreateCarbsChange: (String) -> Unit,
    onCreateFatChange: (String) -> Unit,
    onCreateFoodSave: () -> Unit,
    onCreateMealSave: () -> Unit = {},
) {
    var editingEntryItem by remember { mutableStateOf<Portion?>(null) }
    var editingYourMealPortion by remember { mutableStateOf<Portion?>(null) }
    var showMealNameDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val hasYourMeal = state.yourMeal.portions.isNotEmpty()

    BackHandler(enabled = hasYourMeal) { showDiscardDialog = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.title_add_food)) },
                navigationIcon = {
                    IconButton(onClick = { if (hasYourMeal) showDiscardDialog = true else onBack() }) {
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
        bottomBar = {
            if (hasYourMeal) {
                YourMealBar(
                    yourMeal = state.yourMeal,
                    onEditName = { showMealNameDialog = true },
                    onEditPortion = { editingYourMealPortion = it },
                    onRemovePortion = onRemoveFromMeal,
                    onQuickSave = onQuickSave,
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(WindowInsets(top = innerPadding.calculateTopPadding())),
        ) {
            if (selectedTab != AddFoodTab.Create) {
                SearchBarField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            AddFoodTabs(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
            )

            when (selectedTab) {
                AddFoodTab.Home -> AddFoodEntriesList(
                    entries = state.entries,
                    isSearching = state.query.isNotBlank(),
                    isLoading = state.isLoading,
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onEntryClick = { entry ->
                        when (val item = entry.item) {
                            is Portion -> editingEntryItem = item
                            is Meal -> onOpenMeal(item)
                        }
                    },
                    onAddToMeal = { onAddToMeal(it.item) },
                    onQuickLog = { onQuickLog(it.item) },
                    onGoToCreate = { onSelectTab(AddFoodTab.Create) },
                )

                AddFoodTab.MyMeals -> MyMealsList(
                    templates = state.myMeals,
                    isSearching = state.query.isNotBlank(),
                    isLoading = state.isLoading,
                    bottomPadding = innerPadding.calculateBottomPadding(),
                    onTemplateClick = { entry -> onOpenTemplate(entry.item.id) },
                    onAddToMeal = { onAddToMeal(it.item) },
                    onQuickLog = { onQuickLog(it.item) },
                )

                AddFoodTab.Create -> CreateFoodForm(
                    state = createFoodState,
                    onNameChange = onCreateNameChange,
                    onReferenceGramsChange = onCreateReferenceGramsChange,
                    onKcalChange = onCreateKcalChange,
                    onProteinChange = onCreateProteinChange,
                    onCarbsChange = onCreateCarbsChange,
                    onFatChange = onCreateFatChange,
                    onSave = onCreateFoodSave,
                    onSaveAsMeal = onCreateMealSave,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                )
            }
        }
    }

    editingEntryItem?.let { item ->
        AdjustEntryAmountDialog(
            item = item,
            onDismiss = { editingEntryItem = null },
            onEditFood = { foodId ->
                editingEntryItem = null
                onEditFood(foodId)
            },
            onAddToMeal = { adjusted ->
                editingEntryItem = null
                onAddToMeal(adjusted)
            },
            onQuickLog = { adjusted ->
                editingEntryItem = null
                onQuickLog(adjusted)
            },
        )
    }

    editingYourMealPortion?.let { portion ->
        AdjustYourMealPortionDialog(
            portion = portion,
            onDismiss = { editingYourMealPortion = null },
            onConfirm = { newGrams ->
                editingYourMealPortion = null
                onSetYourMealGrams(portion.id, newGrams)
            },
        )
    }

    if (showMealNameDialog) {
        MealNameDialog(
            initialName = state.yourMeal.name,
            onDismiss = { showMealNameDialog = false },
            onConfirm = { newName ->
                showMealNameDialog = false
                onSetMealName(newName)
            },
        )
    }

    if (showDiscardDialog) {
        DiscardYourMealDialog(
            onDismiss = { showDiscardDialog = false },
            onConfirm = {
                showDiscardDialog = false
                onBack()
            },
        )
    }
}

@Composable
private fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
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
        trailingIcon = if (query.isNotEmpty()) {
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
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFoodTabs(
    selectedTab: AddFoodTab,
    onSelectTab: (AddFoodTab) -> Unit,
) {
    val tabs = AddFoodTab.entries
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
                onClick = { onSelectTab(tab) },
                text = {
                    Text(
                        text = stringResource(
                            when (tab) {
                                AddFoodTab.Home -> R.string.tab_home
                                AddFoodTab.MyMeals -> R.string.tab_my_meals
                                AddFoodTab.Create -> R.string.tab_create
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
}

@Composable
private fun AddFoodEntriesList(
    entries: List<AddFoodEntry>,
    isSearching: Boolean,
    isLoading: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onEntryClick: (AddFoodEntry) -> Unit,
    onAddToMeal: (AddFoodEntry) -> Unit,
    onQuickLog: (AddFoodEntry) -> Unit,
    onGoToCreate: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = bottomPadding + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "section_header") {
            Text(
                text = stringResource(
                    if (isSearching) R.string.section_search_results else R.string.section_recents,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        if (entries.isEmpty() && !isLoading) {
            item(key = "empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (isSearching) R.string.add_food_no_matches else R.string.add_food_empty_title,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!isSearching) {
                            Button(onClick = onGoToCreate) {
                                Text(stringResource(R.string.action_create_food))
                            }
                        }
                    }
                }
            }
        } else {
            items(items = entries, key = { it.key }) { entry ->
                AddFoodEntryCard(
                    entry = entry,
                    onClick = { onEntryClick(entry) },
                    onAddToMeal = { onAddToMeal(entry) },
                    onQuickLog = { onQuickLog(entry) },
                )
            }
        }
    }
}

@Composable
fun AddFoodEntryCard(
    entry: AddFoodEntry,
    onClick: () -> Unit,
    onAddToMeal: () -> Unit,
    onQuickLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val macroColors = MacroTrackerTheme.macroColors
    val item = entry.item
    val title = item.displayTitle()
    val subtitle = item.displaySubtitle()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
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
                entry.lastLoggedOn?.let { loggedDate ->
                    Text(
                        text = loggedDate.toString(),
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

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularPlusButton(
                    containerColor = macroColors.addToMealBlue,
                    contentDescription = stringResource(R.string.action_add_to_meal, title),
                    onClick = onAddToMeal,
                )
                CircularPlusButton(
                    containerColor = macroColors.quickLogGreen,
                    contentDescription = stringResource(R.string.action_quick_log, title),
                    onClick = onQuickLog,
                )
            }
        }
    }
}

@Composable
private fun CircularPlusButton(
    containerColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun YourMealBar(
    yourMeal: YourMeal,
    onEditName: () -> Unit,
    onEditPortion: (Portion) -> Unit,
    onRemovePortion: (Long) -> Unit,
    onQuickSave: () -> Unit,
) {
    val macroColors = MacroTrackerTheme.macroColors
    var expanded by rememberSaveable { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            AnimatedVisibility(visible = expanded) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(items = yourMeal.portions, key = { it.id }) { portion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { onEditPortion(portion) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = portion.food.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatDisplayGrams(portion.grams)} · ${
                                        stringResource(R.string.cal_short_format, portion.macros.roundedKcal())
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onRemovePortion(portion.id) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_remove_portion, portion.food.name),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onEditName)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(macroColors.accentCoral),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = yourMeal.portions.size.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                        Text(
                            text = yourMeal.name.ifBlank { stringResource(R.string.your_meal_default_name) },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = stringResource(R.string.action_name_meal),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (expanded) R.drawable.ic_expand_more else R.drawable.ic_expand_less,
                            ),
                            contentDescription = stringResource(
                                if (expanded) R.string.action_collapse_your_meal else R.string.action_expand_your_meal,
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.cal_short_format, yourMeal.macros.roundedKcal()),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        MacroBadgesRow(macros = yourMeal.macros)
                    }

                    Button(
                        onClick = onQuickSave,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = macroColors.addToMealBlue,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_quick_save),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyMealsList(
    templates: List<AddFoodEntry>,
    isSearching: Boolean,
    isLoading: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onTemplateClick: (AddFoodEntry) -> Unit,
    onAddToMeal: (AddFoodEntry) -> Unit,
    onQuickLog: (AddFoodEntry) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = bottomPadding + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "my_meals_header") {
            Text(
                text = stringResource(
                    if (isSearching) R.string.section_search_results else R.string.tab_my_meals,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        if (templates.isEmpty() && !isLoading) {
            item(key = "my_meals_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (isSearching) R.string.my_meals_no_matches else R.string.my_meals_empty_title,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!isSearching) {
                            Text(
                                text = stringResource(R.string.my_meals_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            items(items = templates, key = { it.key }) { entry ->
                AddFoodEntryCard(
                    entry = entry,
                    onClick = { onTemplateClick(entry) },
                    onAddToMeal = { onAddToMeal(entry) },
                    onQuickLog = { onQuickLog(entry) },
                )
            }
        }
    }
}

@Composable
private fun AdjustEntryAmountDialog(
    item: Portion,
    onDismiss: () -> Unit,
    onEditFood: (Long) -> Unit,
    onAddToMeal: (Item) -> Unit,
    onQuickLog: (Item) -> Unit,
) {
    val macroColors = MacroTrackerTheme.macroColors
    var text by remember(item) {
        mutableStateOf(
            formatEditableNumber(item.grams),
        )
    }
    val parsedValue = parseDecimal(text)?.takeIf { it > 0.0 }
    val adjustedItem = parsedValue?.let { item.copy(grams = it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.displayTitle(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onEditFood(item.food.id) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.action_edit_food_item, item.food.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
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
                        isError = parsedValue == null,
                        supportingText = if (parsedValue == null) {
                            { Text(stringResource(R.string.error_positive_number)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = fieldModifier,
                    )
                }
                val previewMacros = adjustedItem?.macros ?: item.macros
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.cal_short_format, previewMacros.roundedKcal()),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    MacroBadgesRow(macros = previewMacros)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    enabled = adjustedItem != null,
                    onClick = { adjustedItem?.let(onAddToMeal) },
                ) {
                    Text(
                        text = stringResource(R.string.action_add_to_meal_short),
                        color = if (adjustedItem != null) macroColors.addToMealBlue else Color.Unspecified,
                    )
                }
                Button(
                    enabled = adjustedItem != null,
                    onClick = { adjustedItem?.let(onQuickLog) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = macroColors.quickLogGreen,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(stringResource(R.string.action_log_now))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun AdjustYourMealPortionDialog(
    portion: Portion,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var text by remember(portion) { mutableStateOf(formatEditableNumber(portion.grams)) }
    val parsedGrams = parseDecimal(text)?.takeIf { it > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(portion.food.name) },
        text = {
            AmountStepper(
                text = text,
                onTextChange = { text = it },
                isServings = false,
            ) { fieldModifier ->
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.label_amount_grams)) },
                    suffix = { Text(stringResource(R.string.unit_grams)) },
                    isError = parsedGrams == null,
                    supportingText = if (parsedGrams == null) {
                        { Text(stringResource(R.string.error_positive_number)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { parsedGrams?.let(onConfirm) },
                    ),
                    modifier = fieldModifier,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsedGrams != null,
                onClick = { parsedGrams?.let(onConfirm) },
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun MealNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_meal_name_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.dialog_meal_name_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_meal_name)) },
                    placeholder = { Text(stringResource(R.string.placeholder_meal_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(name) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun DiscardYourMealDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_discard_meal_title)) },
        text = { Text(stringResource(R.string.dialog_discard_meal_text)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_discard))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun AddFoodScreenPreview() {
    val today = LocalDate.of(2026, 12, 25)
    val entries = listOf(
        AddFoodEntry("meal:1", SampleData.breakfast, today),
        AddFoodEntry("food:1", Portion(1, SampleData.oats, 80.0), today.minusDays(1)),
        AddFoodEntry("food:2", Portion(2, SampleData.chicken, 200.0)),
    )
    MacroTrackerTheme {
        AddFoodScreen(
            state = AddFoodUiState(
                date = today,
                entries = entries,
                yourMeal = YourMeal(
                    name = "",
                    portions = listOf(
                        Portion(1, SampleData.oats, 80.0),
                        Portion(2, SampleData.egg, 120.0),
                    ),
                ),
            ),
            createFoodState = CreateFoodUiState(),
            selectedTab = AddFoodTab.Home,
            onSelectTab = {},
            onBack = {},
            onQueryChange = {},
            onAddToMeal = {},
            onQuickLog = {},
            onRemoveFromMeal = {},
            onSetYourMealGrams = { _, _ -> },
            onSetMealName = {},
            onQuickSave = {},
            onOpenTemplate = {},
            onCreateNameChange = {},
            onCreateReferenceGramsChange = {},
            onCreateKcalChange = {},
            onCreateProteinChange = {},
            onCreateCarbsChange = {},
            onCreateFatChange = {},
            onCreateFoodSave = {},
        )
    }
}
