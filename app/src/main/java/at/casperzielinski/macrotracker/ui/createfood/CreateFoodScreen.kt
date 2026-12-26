package at.casperzielinski.macrotracker.ui.createfood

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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.appContainer
import at.casperzielinski.macrotracker.data.fake.SampleData
import at.casperzielinski.macrotracker.ui.components.DeleteAction
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditFoodScreen(
    foodId: Long?,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit = { onBack() },
) {
    val context = LocalContext.current
    val viewModel = viewModel<CreateFoodViewModel>(
        factory = CreateFoodViewModel.factory(context.appContainer, foodId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.saved.collect { onSaved(it) }
    }
    LaunchedEffect(viewModel) {
        viewModel.missing.collect { onBack() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.isEditMode) R.string.title_edit_food else R.string.title_create_food,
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
                actions = {
                    if (state.isEditMode && !state.isLoading) {
                        DeleteAction(
                            title = stringResource(R.string.dialog_delete_food_title),
                            text = stringResource(R.string.dialog_delete_food_text),
                            onDelete = viewModel::delete,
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
        CreateFoodForm(
            state = state,
            onNameChange = viewModel::setName,
            onReferenceGramsChange = viewModel::setReferenceGrams,
            onKcalChange = viewModel::setKcal,
            onProteinChange = viewModel::setProtein,
            onCarbsChange = viewModel::setCarbs,
            onFatChange = viewModel::setFat,
            onSave = viewModel::save,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

@Composable
fun CreateFoodForm(
    state: CreateFoodUiState,
    onNameChange: (String) -> Unit,
    onReferenceGramsChange: (String) -> Unit,
    onKcalChange: (String) -> Unit,
    onProteinChange: (String) -> Unit,
    onCarbsChange: (String) -> Unit,
    onFatChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    /** Zeigt beim Anlegen zusätzlich "Create Meal". Beide Buttons loggen dann gleich. */
    onSaveAsMeal: (() -> Unit)? = null,
) {
    if (state.isLoading) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val macroColors = MacroTrackerTheme.macroColors

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.label_food_name)) },
                    placeholder = { Text(stringResource(R.string.placeholder_food_name)) },
                    isError = state.nameError,
                    supportingText = if (state.nameError) {
                        { Text(stringResource(R.string.error_food_name_required)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    colors = foodTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DecimalTextField(
                        value = state.referenceGrams,
                        onValueChange = onReferenceGramsChange,
                        label = stringResource(R.string.label_reference_grams),
                        suffix = stringResource(R.string.unit_grams),
                        isError = state.referenceGramsError,
                        errorText = stringResource(R.string.error_positive_number),
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                    DecimalTextField(
                        value = state.kcal,
                        onValueChange = onKcalChange,
                        label = stringResource(R.string.label_calories),
                        suffix = stringResource(R.string.unit_kcal),
                        isError = state.kcalError,
                        errorText = stringResource(R.string.error_non_negative_number),
                        imeAction = ImeAction.Next,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.section_macros_per_reference),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                DecimalTextField(
                    value = state.proteinG,
                    onValueChange = onProteinChange,
                    label = stringResource(R.string.macro_protein),
                    suffix = stringResource(R.string.unit_grams),
                    accentColor = macroColors.protein,
                    isError = state.proteinError,
                    errorText = stringResource(R.string.error_non_negative_number),
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )
                DecimalTextField(
                    value = state.carbsG,
                    onValueChange = onCarbsChange,
                    label = stringResource(R.string.macro_carbs),
                    suffix = stringResource(R.string.unit_grams),
                    accentColor = macroColors.carbs,
                    isError = state.carbsError,
                    errorText = stringResource(R.string.error_non_negative_number),
                    imeAction = ImeAction.Next,
                    modifier = Modifier.fillMaxWidth(),
                )
                DecimalTextField(
                    value = state.fatG,
                    onValueChange = onFatChange,
                    label = stringResource(R.string.macro_fat),
                    suffix = stringResource(R.string.unit_grams),
                    accentColor = macroColors.fat,
                    isError = state.fatError,
                    errorText = stringResource(R.string.error_non_negative_number),
                    imeAction = ImeAction.Done,
                    onDone = onSave,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = onSave,
            enabled = !state.isSaving,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text(
                text = stringResource(
                    if (state.isEditMode) R.string.action_save_changes else R.string.action_create_food,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (onSaveAsMeal != null && !state.isEditMode) {
            OutlinedButton(
                onClick = onSaveAsMeal,
                enabled = !state.isSaving,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_create_meal),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                text = stringResource(R.string.hint_create_logs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DecimalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suffix: String,
    isError: Boolean,
    errorText: String,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = label,
                color = if (isError) MaterialTheme.colorScheme.error else accentColor ?: Color.Unspecified,
            )
        },
        suffix = { Text(suffix, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        isError = isError,
        supportingText = if (isError) {
            { Text(errorText) }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone?.invoke() },
        ),
        colors = foodTextFieldColors(focusedBorderColor = accentColor ?: MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    )
}

@Composable
private fun foodTextFieldColors(
    focusedBorderColor: Color = MaterialTheme.colorScheme.primary,
) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorderColor,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
)

@Preview(showBackground = true)
@Composable
private fun CreateFoodFormPreview() {
    MacroTrackerTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CreateFoodForm(
                state = CreateFoodUiState(),
                onNameChange = {},
                onReferenceGramsChange = {},
                onKcalChange = {},
                onProteinChange = {},
                onCarbsChange = {},
                onFatChange = {},
                onSave = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditFoodFormPreview() {
    val oats = SampleData.oats
    MacroTrackerTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CreateFoodForm(
                state = CreateFoodUiState(
                    isEditMode = true,
                    name = oats.name,
                    referenceGrams = formatEditableNumber(oats.referenceGrams),
                    kcal = formatEditableNumber(oats.macrosPerReference.kcal),
                    proteinG = formatEditableNumber(oats.macrosPerReference.proteinG),
                    carbsG = formatEditableNumber(oats.macrosPerReference.carbsG),
                    fatG = formatEditableNumber(oats.macrosPerReference.fatG),
                ),
                onNameChange = {},
                onReferenceGramsChange = {},
                onKcalChange = {},
                onProteinChange = {},
                onCarbsChange = {},
                onFatChange = {},
                onSave = {},
            )
        }
    }
}
