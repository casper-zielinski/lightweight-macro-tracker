package at.casperzielinski.macrotracker.ui.home

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.collectLatest
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.DayRow
import at.casperzielinski.macrotracker.domain.LogItem
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Section
import at.casperzielinski.macrotracker.domain.blockOf
import at.casperzielinski.macrotracker.domain.dayRows
import at.casperzielinski.macrotracker.domain.sum
import at.casperzielinski.macrotracker.ui.components.MacroBadgesRow
import at.casperzielinski.macrotracker.ui.components.displaySubtitle
import at.casperzielinski.macrotracker.ui.components.displayTitle
import at.casperzielinski.macrotracker.ui.components.roundedCarbs
import at.casperzielinski.macrotracker.ui.components.roundedFat
import at.casperzielinski.macrotracker.ui.components.roundedKcal
import at.casperzielinski.macrotracker.ui.components.roundedProtein
import at.casperzielinski.macrotracker.ui.sync.NewOnlineBanner
import at.casperzielinski.macrotracker.ui.sync.SourceIcon
import at.casperzielinski.macrotracker.ui.sync.SyncCallbacks
import at.casperzielinski.macrotracker.ui.sync.SyncSheet
import at.casperzielinski.macrotracker.ui.sync.syncViewModel
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MonthDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val ShortWeekdayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val HeaderMonthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

@Composable
fun HomeRouteScreen(
    onAddFood: (date: LocalDate, sectionId: Long?) -> Unit,
    onOpenLog: (Long) -> Unit,
    topBarActions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel = viewModel<HomeViewModel>(factory = HomeViewModel.factory(context.appContainer))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sync = syncViewModel()
    val syncState by sync.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.message_entry_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.refreshToday()
        sync.checkQuietly()
    }

    LaunchedEffect(state.selectedDate) { sync.selectDay(state.selectedDate) }

    LaunchedEffect(viewModel) {
        viewModel.deleted.collectLatest { deletedItem ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoDelete(deletedItem)
            }
        }
    }

    HomeScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onSelectDate = viewModel::selectDate,
        onPreviousWeek = { viewModel.shiftWeek(-1) },
        onNextWeek = { viewModel.shiftWeek(1) },
        onGoToToday = viewModel::goToToday,
        onAddFood = { onAddFood(state.selectedDate, null) },
        onEntryClick = { onOpenLog(it.id) },
        onDeleteEntry = viewModel::deleteEntry,
        onAddFoodToSection = { onAddFood(state.selectedDate, it.id) },
        onAddSection = viewModel::addSection,
        onRenameSection = { section, name -> viewModel.renameSection(section.id, name) },
        onDeleteSection = { viewModel.deleteSection(it.id) },
        onArrange = viewModel::arrange,
        newOnlineCount = syncState.newCount,
        changedOnlineCount = syncState.changedCount,
        onOpenSync = sync::open,
        topBarActions = topBarActions,
    )
    if (syncState.isOpen) {
        SyncSheet(
            state = syncState,
            callbacks = SyncCallbacks(
                onSendCode = sync::sendCode,
                onSignIn = sync::signIn,
                onUseOtherEmail = sync::useOtherEmail,
                onSignOut = sync::signOut,
                onCheck = sync::checkAgain,
                onToggle = sync::toggle,
                onAdd = sync::addSelected,
                onUndo = sync::undoAdd,
                onHide = sync::hideUnselected,
                onUpload = sync::upload,
                onSelectDay = viewModel::selectDate,
            ),
            onDismiss = sync::close,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onGoToToday: () -> Unit,
    onAddFood: () -> Unit,
    onEntryClick: (LogItem) -> Unit,
    onDeleteEntry: (LogItem) -> Unit,
    onAddFoodToSection: (Section) -> Unit = {},
    onAddSection: (String) -> Unit = {},
    onRenameSection: (Section, String) -> Unit = { _, _ -> },
    onDeleteSection: (Section) -> Unit = {},
    onArrange: (List<DayRow>) -> Unit = {},
    newOnlineCount: Int = 0,
    changedOnlineCount: Int = 0,
    onOpenSync: () -> Unit = {},
    topBarActions: @Composable () -> Unit = {},
) {
    val macroColors = MacroTrackerTheme.macroColors
    var addingSection by remember { mutableStateOf(false) }
    var renamingSection by remember { mutableStateOf<Section?>(null) }
    val listState = rememberLazyListState()
    val reorder = remember(listState, state.selectedDate, state.entries, state.sections) {
        DayReorderState(listState, dayRows(state.entries, state.sections))
    }
    val haptics = LocalHapticFeedback.current
    val currentOnArrange by rememberUpdatedState(onArrange)

    with(LocalDensity.current) {
        val edge = 72.dp.toPx()
        val scrollStep = 8.dp.toPx()
        LaunchedEffect(reorder, reorder.isDragging) {
            while (reorder.isDragging) {
                withFrameNanos {}
                reorder.onFrame(edge, scrollStep)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.selectedDate.format(HeaderMonthYearFormatter),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (!state.isToday) {
                        TextButton(onClick = onGoToToday) {
                            Text(
                                text = stringResource(R.string.action_today),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    topBarActions()
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddFood,
                shape = CircleShape,
                containerColor = macroColors.accentCoral,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.size(60.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.action_add_food),
                    modifier = Modifier.size(28.dp),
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
            WeekStrip(
                weekDays = state.weekDays,
                selectedDate = state.selectedDate,
                today = state.today,
                onSelectDate = onSelectDate,
                onPreviousWeek = onPreviousWeek,
                onNextWeek = onNextWeek,
            )

            LazyColumn(
                state = listState,
                userScrollEnabled = !reorder.isDragging,
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(innerPadding)
                    .dragToReorder(
                        state = reorder,
                        onStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        onDrop = { currentOnArrange(it) },
                    ),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "summary") {
                    DaySummaryCard(macros = state.totalMacros)
                }

                if (newOnlineCount > 0) {
                    item(key = "new_online") {
                        NewOnlineBanner(newOnlineCount, changedOnlineCount, onOpenSync, Modifier.animateItem())
                    }
                }

                item(key = "meals_header") {
                    Text(
                        text = if (state.isToday) {
                            stringResource(R.string.home_todays_meals)
                        } else {
                            stringResource(
                                R.string.home_date_meals_format,
                                state.selectedDate.format(MonthDayFormatter),
                            )
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                    )
                }

                if (reorder.rows.isEmpty() && !state.isLoading) {
                    item(key = "empty") {
                        EmptyDayCard()
                    }
                } else {
                    items(
                        items = reorder.rows,
                        key = { it.key },
                        contentType = { it::class },
                    ) { row ->
                        val rowModifier = if (reorder.isDragged(row)) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer {
                                    translationY = reorder.dragOffset()
                                    alpha = 0.9f
                                }
                        } else {
                            Modifier.animateItem()
                        }
                        when (row) {
                            is DayRow.Entry -> SwipeableLogEntryCard(
                                entry = row.log,
                                // Loslassen ohne Bewegung nach langem Druck soll nichts öffnen.
                                onClick = { if (!reorder.isDragging) onEntryClick(row.log) },
                                onDelete = { onDeleteEntry(row.log) },
                                swipeEnabled = !reorder.isDragging,
                                modifier = rowModifier,
                            )

                            is DayRow.Header -> SectionHeader(
                                section = row.section,
                                macros = reorder.rows.macrosOf(row),
                                onAddFood = { if (!reorder.isDragging) onAddFoodToSection(row.section) },
                                onRename = { renamingSection = row.section },
                                onDelete = { onDeleteSection(row.section) },
                                modifier = rowModifier,
                            )
                        }
                    }
                }

                if (!state.isLoading) {
                    item(key = "add_section") {
                        AddSectionButton(onClick = { addingSection = true })
                    }
                }
            }
        }
    }

    if (addingSection) {
        SectionNameDialog(
            title = stringResource(R.string.action_add_section),
            initialName = "",
            suggestions = state.sectionSuggestions,
            onDismiss = { addingSection = false },
            onConfirm = {
                addingSection = false
                onAddSection(it)
            },
        )
    }
    renamingSection?.let { section ->
        SectionNameDialog(
            title = stringResource(R.string.title_rename_section),
            initialName = section.name,
            suggestions = emptyList(),
            onDismiss = { renamingSection = null },
            onConfirm = {
                renamingSection = null
                onRenameSection(section, it)
            },
        )
    }
}

/** Summe der Einträge unter [header], auch während des Ziehens aktuell. */
private fun List<DayRow>.macrosOf(header: DayRow.Header): Macros =
    blockOf(header.key)?.let { slice(it) }.orEmpty().filterIsInstance<DayRow.Entry>().map { it.log.item.macros }.sum()

@Composable
private fun WeekStrip(
    weekDays: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onPreviousWeek,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_left),
                contentDescription = stringResource(R.string.action_previous_week),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            weekDays.forEach { day ->
                val isSelected = day == selectedDate
                val isToday = day == today
                WeekDayCell(
                    date = day,
                    isSelected = isSelected,
                    isToday = isToday,
                    onClick = { onSelectDate(day) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        IconButton(
            onClick = onNextWeek,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = stringResource(R.string.action_next_week),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeekDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val textColor = if (isSelected) accentColor else MaterialTheme.colorScheme.onBackground
    val dateLabelColor = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { selected = isSelected }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = date.format(MonthDayFormatter),
            style = MaterialTheme.typography.labelSmall,
            color = dateLabelColor,
            maxLines = 1,
        )
        Text(
            text = date.format(ShortWeekdayFormatter),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    when {
                        isSelected -> accentColor
                        isToday -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        else -> Color.Transparent
                    },
                ),
        )
    }
}

@Composable
private fun DaySummaryCard(macros: Macros) {
    val macroColors = MacroTrackerTheme.macroColors

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = macros.roundedKcal().toString(),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_calories_consumed),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                MacroTotalColumn(
                    label = stringResource(R.string.macro_protein),
                    grams = macros.roundedProtein(),
                    accentColor = macroColors.protein,
                    modifier = Modifier.weight(1f),
                )
                MacroTotalColumn(
                    label = stringResource(R.string.macro_carbs),
                    grams = macros.roundedCarbs(),
                    accentColor = macroColors.carbs,
                    modifier = Modifier.weight(1f),
                )
                MacroTotalColumn(
                    label = stringResource(R.string.macro_fat),
                    grams = macros.roundedFat(),
                    accentColor = macroColors.fat,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MacroTotalColumn(
    label: String,
    grams: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.grams_value_format, grams),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SwipeableLogEntryCard(
    entry: LogItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    swipeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(entry.id) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        gesturesEnabled = swipeEnabled,
        onDismiss = { direction ->
            if (direction == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
            }
        },
        backgroundContent = {
            val backgroundColor by animateColorAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                label = "swipeDeleteBg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(backgroundColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onError,
                )
            }
        },
    ) {
        LogEntryCard(entry = entry, onClick = onClick)
    }
}

@Composable
private fun LogEntryCard(
    entry: LogItem,
    onClick: () -> Unit,
) {
    val title = entry.item.displayTitle()
    val subtitle = entry.item.displaySubtitle()
    val macros = entry.item.macros

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                SourceIcon(entry.source)
            }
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.calories_value_format, macros.roundedKcal()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MacroBadgesRow(macros = macros)
            }
        }
    }
}

@Composable
private fun EmptyDayCard() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.home_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    val today = LocalDate.of(2026, 12, 25)
    val logs = SampleData.logs(today)
    MacroTrackerTheme {
        HomeScreen(
            state = HomeUiState(
                today = today,
                selectedDate = today,
                entries = logs,
                totalMacros = logs.map { it.item.macros }.sum(),
            ),
            onSelectDate = {},
            onPreviousWeek = {},
            onNextWeek = {},
            onGoToToday = {},
            onAddFood = {},
            onEntryClick = {},
            onDeleteEntry = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    val today = LocalDate.of(2026, 12, 25)
    MacroTrackerTheme {
        HomeScreen(
            state = HomeUiState(
                today = today,
                selectedDate = today.plusDays(1),
            ),
            onSelectDate = {},
            onPreviousWeek = {},
            onNextWeek = {},
            onGoToToday = {},
            onAddFood = {},
            onEntryClick = {},
            onDeleteEntry = {},
        )
    }
}
