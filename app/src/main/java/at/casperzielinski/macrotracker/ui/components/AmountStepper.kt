package at.casperzielinski.macrotracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.domain.nextGrams
import at.casperzielinski.macrotracker.domain.nextServings
import at.casperzielinski.macrotracker.domain.previousGrams
import at.casperzielinski.macrotracker.domain.previousServings
import at.casperzielinski.macrotracker.ui.createfood.formatEditableNumber
import at.casperzielinski.macrotracker.ui.createfood.parseDecimal
import kotlin.math.round

/**
 * Minus und Plus um ein Mengenfeld. Gramm in 25er-Schritten, Portionen wie beim Meal.
 * [field] bekommt den Modifier für die verbleibende Breite.
 */
@Composable
fun AmountStepper(
    text: String,
    onTextChange: (String) -> Unit,
    isServings: Boolean,
    modifier: Modifier = Modifier,
    field: @Composable (Modifier) -> Unit,
) {
    val value = parseDecimal(text)?.takeIf { it > 0.0 }
    val lower = value?.let { if (isServings) previousServings(it) else previousGrams(it) }
    val higher = value?.let { if (isServings) nextServings(it) else nextGrams(it) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalIconButton(
            onClick = { lower?.let { onTextChange(formatStep(it)) } },
            enabled = value != null && lower != value,
        ) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.action_decrease_amount))
        }
        field(Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = { higher?.let { onTextChange(formatStep(it)) } },
            enabled = value != null,
        ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.action_increase_amount))
        }
    }
}

/** Ohne Rundungsreste wie 5.300000000000001. */
private fun formatStep(value: Double): String = formatEditableNumber(round(value * 1000) / 1000)
