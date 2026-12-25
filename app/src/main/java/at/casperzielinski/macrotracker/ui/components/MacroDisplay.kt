package at.casperzielinski.macrotracker.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.ui.theme.MacroTrackerTheme
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/** Rounded display helpers — rounding happens strictly in the UI layer. */
fun Macros.roundedKcal(): Int = kcal.roundToInt()
fun Macros.roundedProtein(): Int = proteinG.roundToInt()
fun Macros.roundedCarbs(): Int = carbsG.roundToInt()
fun Macros.roundedFat(): Int = fatG.roundToInt()

fun formatDisplayGrams(grams: Double): String {
    val rounded = BigDecimal.valueOf(grams).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
    return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0g" else "${rounded.toPlainString()}g"
}

fun Item.displayTitle(): String = when (this) {
    is Portion -> food.name
    is Meal -> name?.takeIf { it.isNotBlank() } ?: portions.joinToString(", ") { it.food.name }
}

fun Item.displaySubtitle(): String? = when (this) {
    is Portion -> formatDisplayGrams(grams)
    is Meal -> if (!name.isNullOrBlank()) portions.joinToString(", ") { it.food.name } else null
}

@Composable
fun MacroBadgesRow(
    macros: Macros,
    modifier: Modifier = Modifier,
) {
    val macroColors = MacroTrackerTheme.macroColors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MacroBadge(
            letter = stringResource(R.string.macro_initial_protein),
            grams = macros.roundedProtein(),
            color = macroColors.protein,
        )
        MacroBadge(
            letter = stringResource(R.string.macro_initial_carbs),
            grams = macros.roundedCarbs(),
            color = macroColors.carbs,
        )
        MacroBadge(
            letter = stringResource(R.string.macro_initial_fat),
            grams = macros.roundedFat(),
            color = macroColors.fat,
        )
    }
}

@Composable
private fun MacroBadge(
    letter: String,
    grams: Int,
    color: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(width = 1.dp, color = color, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = letter,
                color = color,
                fontSize = 9.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = stringResource(R.string.grams_value_format, grams),
            color = color,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}
