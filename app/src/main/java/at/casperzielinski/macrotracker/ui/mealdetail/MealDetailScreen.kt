package at.casperzielinski.macrotracker.ui.mealdetail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.MIN_SERVINGS_STEP
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.nextServings
import at.casperzielinski.macrotracker.domain.previousServings
import at.casperzielinski.macrotracker.ui.components.AmountStepper
import at.casperzielinski.macrotracker.ui.components.DeleteAction
import at.casperzielinski.macrotracker.ui.components.MacroBadgesRow
import at.casperzielinski.macrotracker.ui.components.formatDisplayGrams
import at.casperzielinski.macrotracker.ui.components.roundedKcal
import at.casperzielinski.macrotracker.ui.createfood.formatEditableNumber
import at.casperzielinski.macrotracker.ui.createfood.parseDecimal
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.math.BigDecimal
import java.math.RoundingMode

data class PendingMealPick(
    val target: MealDetailTarget,
    val swapPortionId: Long?,
    val item: Item,
)

@Composable
fun MealDetailRouteScreen(
    target: MealDetailTarget,
    pendingPick: PendingMealPick?,
    onConsumePick: () -> Unit,
    onBack: () -> Unit,
    onEditFood: (Long) -> Unit,
    onSwapPortion: (Long) -> Unit,
    onAddFoodItem: () -> Unit,
    onPicked: (PickedEntry) -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel = viewModel<MealDetailViewModel>(
        factory = MealDetailViewModel.factory(context.appContainer, target),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.closed.collect { onBack() }
    }
    LaunchedEffect(viewModel) {
        viewModel.picked.collect { onPicked(it) }
    }

    LaunchedEffect(pendingPick) {
        if (pendingPick != null && pendingPick.target == target) {
            if (pendingPick.swapPortionId != null) {
                viewModel.swap(pendingPick.swapPortionId, pendingPick.item)
            } else {
                viewModel.add(pendingPick.item)
            }
            onConsumePick()
        }
    }

    MealDetailScreen(
        state = state,
        onBack = onBack,
        onRename = viewModel::rename,
        onSetGrams = viewModel::setGrams,
        onSetServings = viewModel::setServings,
        onSetMealServings = viewModel::setMealServings,
        onEditFood = onEditFood,
        onSwapPortion = onSwapPortion,
        onRemovePortion = viewModel::remove,
        onAddFoodItem = onAddFoodItem,
        onSave = viewModel::save,
        onDelete = viewModel::deleteTemplate,
        onPick = viewModel::pick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealDetailScreen(
    state: MealDetailUiState,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
    onSetGrams: (Long, Double) -> Unit,
    onSetServings: (Long, Double) -> Unit,
    onEditFood: (Long) -> Unit,
    onSwapPortion: (Long) -> Unit,
    onRemovePortion: (Long) -> Unit,
    onAddFoodItem: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit = {},
    onSetMealServings: (Double) -> Unit = {},
    onPick: (logNow: Boolean) -> Unit = {},
) {
    var editingPortion by remember { mutableStateOf<Portion?>(null) }
    var editingServings by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    fun handleBackAttempt() {
        if (state.hasChanges) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = state.hasChanges) {
        showUnsavedDialog = true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.isTemplate) R.string.title_edit_template else R.string.title_meal_detail,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = ::handleBackAttempt) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (state.isTemplate && !state.isLoading) {
                        DeleteAction(
                            title = stringResource(R.string.dialog_delete_template_title),
                            text = stringResource(R.string.dialog_delete_template_text),
                            onDelete = onDelete,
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
            if (!state.isLoading) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding(),
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        if (state.entryPurpose == null) {
                            Button(
                                onClick = onSave,
                                enabled = state.canSave,
                                shape = RoundedCornerShape(26.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .height(52.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_save_meal),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        } else {
                            EntryActions(
                                purpose = state.entryPurpose,
                                enabled = state.canSave,
                                onPick = onPick,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(WindowInsets(top = innerPadding.calculateTopPadding()))
                .imePadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "meal_summary") {
                MealSummaryHeaderCard(
                    state = state,
                    onRename = onRename,
                )
            }

            if (state.portions.isNotEmpty()) {
                item(key = "meal_servings") {
                    MealServingsStepper(
                        servings = state.servings,
                        onChange = onSetMealServings,
                        onEdit = { editingServings = true },
                    )
                }
            }

            if (state.portions.isEmpty()) {
                item(key = "empty_portions") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.meal_detail_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            } else {
                items(items = state.portions, key = { it.id }) { portion ->
                    MealPortionCard(
                        portion = portion,
                        onAdjustAmount = { editingPortion = portion },
                        onEditFood = { onEditFood(portion.food.id) },
                        onSwap = { onSwapPortion(portion.id) },
                        onRemove = { onRemovePortion(portion.id) },
                    )
                }
            }

            item(key = "add_missing_food") {
                OutlinedButton(
                    onClick = onAddFoodItem,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .height(52.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_add_missing_food),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    editingPortion?.let { portion ->
        EditPortionAmountDialog(
            portion = portion,
            onDismiss = { editingPortion = null },
            onConfirmGrams = { grams ->
                editingPortion = null
                onSetGrams(portion.id, grams)
            },
            onConfirmServings = { servings ->
                editingPortion = null
                onSetServings(portion.id, servings)
            },
        )
    }

    if (editingServings) {
        MealServingsDialog(
            servings = state.servings,
            onDismiss = { editingServings = false },
            onConfirm = {
                editingServings = false
                onSetMealServings(it)
            },
        )
    }

    if (showUnsavedDialog) {
        UnsavedChangesDialog(
            canSave = state.canSave,
            onSave = if (state.entryPurpose == null) {
                {
                    showUnsavedDialog = false
                    onSave()
                }
            } else {
                null
            },
            onDiscard = {
                showUnsavedDialog = false
                onBack()
            },
            onCancel = { showUnsavedDialog = false },
        )
    }
}

/** Statt Save: ein neuer Eintrag wird geloggt oder in ein Meal übernommen. */
@Composable
private fun EntryActions(
    purpose: EntryPurpose,
    enabled: Boolean,
    onPick: (logNow: Boolean) -> Unit,
) {
    val macroColors = MacroTrackerTheme.macroColors
    val pickLabel = stringResource(
        when (purpose) {
            is EntryPurpose.Log -> R.string.action_add_to_meal_short
            EntryPurpose.Add -> R.string.action_add
            EntryPurpose.Swap -> R.string.action_swap
        },
    )
    val logLabel = stringResource(R.string.action_log_now)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EntryButton(pickLabel, macroColors.addToMealBlue, enabled, Modifier.weight(1f)) { onPick(false) }
        if (purpose is EntryPurpose.Log) {
            EntryButton(logLabel, macroColors.quickLogGreen, enabled, Modifier.weight(1f)) { onPick(true) }
        }
    }
}

@Composable
private fun EntryButton(
    label: String,
    color: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = modifier.height(52.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun MealSummaryHeaderCard(
    state: MealDetailUiState,
    onRename: (String) -> Unit,
) {
    val nameMissingForTemplate = state.isTemplate && state.name.isBlank()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = onRename,
                label = {
                    Text(
                        stringResource(
                            if (state.isTemplate) R.string.label_template_name else R.string.label_meal_name_optional,
                        ),
                    )
                },
                placeholder = { Text(stringResource(R.string.placeholder_meal_name)) },
                isError = nameMissingForTemplate,
                supportingText = if (nameMissingForTemplate) {
                    { Text(stringResource(R.string.error_template_name_required)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.calories_value_format, state.macros.roundedKcal()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MacroBadgesRow(macros = state.macros)
            }
        }
    }
}

@Composable
private fun MealServingsStepper(
    servings: Double,
    onChange: (Double) -> Unit,
    onEdit: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.label_meal_servings),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            FilledTonalIconButton(
                onClick = { onChange(previousServings(servings)) },
                enabled = servings > MIN_SERVINGS_STEP,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = stringResource(R.string.action_decrease_servings),
                )
            }
            TextButton(onClick = onEdit, modifier = Modifier.widthIn(min = 72.dp)) {
                Text(formatMealServings(servings), style = MaterialTheme.typography.titleMedium)
            }
            FilledTonalIconButton(onClick = { onChange(nextServings(servings)) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.action_increase_servings),
                )
            }
        }
    }
}

@Composable
private fun MealServingsDialog(
    servings: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    // Ganz markiert, damit Tippen den alten Wert ersetzt.
    var value by remember {
        val text = formatMealServings(servings)
        mutableStateOf(TextFieldValue(text, TextRange(0, text.length)))
    }
    val parsed = parseDecimal(value.text)?.takeIf { it > 0.0 }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_meal_servings)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                isError = parsed == null,
                supportingText = if (parsed == null) {
                    { Text(stringResource(R.string.error_positive_number)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { parsed?.let(onConfirm) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(enabled = parsed != null, onClick = { parsed?.let(onConfirm) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

private fun formatMealServings(servings: Double): String =
    BigDecimal.valueOf(servings).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@Composable
private fun MealPortionCard(
    portion: Portion,
    onAdjustAmount: () -> Unit,
    onEditFood: () -> Unit,
    onSwap: () -> Unit,
    onRemove: () -> Unit,
) {
    val servingsText = formatServings(portion.servings)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onAdjustAmount),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = portion.food.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditFood,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = stringResource(R.string.action_edit_food_item, portion.food.name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onSwap,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_swap_horiz),
                            contentDescription = stringResource(R.string.action_swap_food_item, portion.food.name),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_remove_portion, portion.food.name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Text(
                text = stringResource(
                    R.string.portion_amount_summary,
                    formatDisplayGrams(portion.grams),
                    servingsText,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.calories_value_format, portion.macros.roundedKcal()),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MacroBadgesRow(macros = portion.macros)
            }
        }
    }
}

private enum class AmountUnit {
    Grams,
    Servings,
}

@Composable
private fun EditPortionAmountDialog(
    portion: Portion,
    onDismiss: () -> Unit,
    onConfirmGrams: (Double) -> Unit,
    onConfirmServings: (Double) -> Unit,
) {
    var unit by remember(portion.id) { mutableStateOf(AmountUnit.Grams) }
    var text by remember(portion.id) { mutableStateOf(formatEditableNumber(portion.grams)) }

    val parsed = parseDecimal(text)?.takeIf { it > 0.0 }
    val previewGrams = when {
        parsed == null -> null
        unit == AmountUnit.Grams -> parsed
        else -> parsed * portion.food.referenceGrams
    }
    val previewMacros = previewGrams?.let { portion.copy(grams = it).macros } ?: portion.macros

    fun submit() {
        val value = parsed ?: return
        when (unit) {
            AmountUnit.Grams -> onConfirmGrams(value)
            AmountUnit.Servings -> onConfirmServings(value)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = portion.food.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = unit == AmountUnit.Grams,
                        onClick = {
                            if (unit != AmountUnit.Grams) {
                                val currentGrams = parsed?.let { it * portion.food.referenceGrams } ?: portion.grams
                                unit = AmountUnit.Grams
                                text = formatEditableNumber(currentGrams)
                            }
                        },
                        label = { Text(stringResource(R.string.unit_grams_label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                    FilterChip(
                        selected = unit == AmountUnit.Servings,
                        onClick = {
                            if (unit != AmountUnit.Servings) {
                                val currentServings = parsed?.let { it / portion.food.referenceGrams } ?: portion.servings
                                unit = AmountUnit.Servings
                                text = formatServings(currentServings)
                            }
                        },
                        label = { Text(stringResource(R.string.unit_servings_label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }

                if (unit == AmountUnit.Servings) {
                    Text(
                        text = stringResource(
                            R.string.serving_reference_hint,
                            formatDisplayGrams(portion.food.referenceGrams),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AmountStepper(
                    text = text,
                    onTextChange = { text = it },
                    isServings = unit == AmountUnit.Servings,
                ) { fieldModifier ->
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = {
                            Text(
                                stringResource(
                                    if (unit == AmountUnit.Grams) R.string.label_amount_grams else R.string.label_servings_multiplier,
                                ),
                            )
                        },
                        suffix = {
                            Text(
                                stringResource(
                                    if (unit == AmountUnit.Grams) R.string.unit_grams else R.string.unit_multiplier,
                                ),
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
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = fieldModifier,
                    )
                }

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
            TextButton(
                enabled = parsed != null,
                onClick = ::submit,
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
private fun UnsavedChangesDialog(
    canSave: Boolean,
    onSave: (() -> Unit)?,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.dialog_unsaved_title)) },
        text = {
            Text(stringResource(if (onSave != null) R.string.dialog_unsaved_message else R.string.dialog_discard_changes_message))
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(android.R.string.cancel))
                }
                TextButton(onClick = onDiscard) {
                    Text(
                        text = stringResource(R.string.action_discard),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (onSave != null) {
                    TextButton(
                        enabled = canSave,
                        onClick = onSave,
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        },
    )
}

private fun formatServings(servings: Double): String {
    val rounded = BigDecimal.valueOf(servings).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
    return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
}

@Preview(showBackground = true)
@Composable
private fun MealDetailScreenPreview() {
    MacroTrackerTheme {
        MealDetailScreen(
            state = MealDetailUiState(
                isTemplate = false,
                name = SampleData.breakfast.name.orEmpty(),
                portions = SampleData.breakfast.portions,
                hasChanges = true,
            ),
            onBack = {},
            onRename = {},
            onSetGrams = { _, _ -> },
            onSetServings = { _, _ -> },
            onEditFood = {},
            onSwapPortion = {},
            onRemovePortion = {},
            onAddFoodItem = {},
            onSave = {},
        )
    }
}
