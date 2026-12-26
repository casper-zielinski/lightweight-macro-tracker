package at.casperzielinski.macrotracker.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import at.casperzielinski.macrotracker.MainActivity
import at.casperzielinski.macrotracker.R
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.ui.theme.AccentCoral
import at.casperzielinski.macrotracker.ui.theme.CarbsColor
import at.casperzielinski.macrotracker.ui.theme.FatColor
import at.casperzielinski.macrotracker.ui.theme.ProteinColor
import at.casperzielinski.macrotracker.ui.theme.SurfaceCard
import at.casperzielinski.macrotracker.ui.theme.TextPrimary
import at.casperzielinski.macrotracker.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

data class MacroWidgetUiState(
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
) {
    companion object {
        fun fromMacros(macros: Macros) = MacroWidgetUiState(
            kcal = macros.kcal.roundToInt(),
            proteinG = macros.proteinG.roundToInt(),
            carbsG = macros.carbsG.roundToInt(),
            fatG = macros.fatG.roundToInt(),
        )
    }
}

class MacroWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Bei laufender Session ruft Glance provideGlance nicht erneut auf, daher innen beobachten.
        val today = MacroWidgetUpdater.observeToday(context)
        val initial = today.first()

        provideContent {
            val log by today.collectAsState(initial)
            MacroWidgetContent(state = MacroWidgetUiState.fromMacros(log.totalMacros))
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        val fallback = RemoteViews(context.packageName, R.layout.widget_error_fallback)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

@Composable
private fun MacroWidgetContent(state: MacroWidgetUiState) {
    val context = LocalContext.current
    val size = LocalSize.current
    val compact = size.width < 220.dp

    val openHomeIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openAddFoodIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_OPEN_ADD_FOOD
        putExtra(MainActivity.EXTRA_OPEN_ADD_FOOD, true)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(SurfaceCard)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity(openHomeIntent))
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = GlanceModifier.defaultWeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = state.kcal.toString(),
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = if (compact) 22.sp else 26.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(GlanceModifier.width(5.dp))
                Text(
                    text = context.getString(R.string.unit_kcal),
                    style = TextStyle(
                        color = ColorProvider(TextSecondary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(GlanceModifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                WidgetMacroItem(
                    label = context.getString(R.string.macro_initial_protein),
                    grams = state.proteinG,
                    color = ProteinColor,
                )
                Spacer(GlanceModifier.width(if (compact) 8.dp else 12.dp))
                WidgetMacroItem(
                    label = context.getString(R.string.macro_initial_carbs),
                    grams = state.carbsG,
                    color = CarbsColor,
                )
                Spacer(GlanceModifier.width(if (compact) 8.dp else 12.dp))
                WidgetMacroItem(
                    label = context.getString(R.string.macro_initial_fat),
                    grams = state.fatG,
                    color = FatColor,
                )
            }
        }

        Spacer(GlanceModifier.width(8.dp))

        Box(
            modifier = GlanceModifier
                .size(44.dp)
                .background(AccentCoral)
                .cornerRadius(22.dp)
                .clickable(actionStartActivity(openAddFoodIntent)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = context.getString(R.string.action_add_food),
                colorFilter = ColorFilter.tint(ColorProvider(Color.White)),
                modifier = GlanceModifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun WidgetMacroItem(
    label: String,
    grams: Int,
    color: Color,
) {
    Text(
        text = "$label ${grams}g",
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        ),
        maxLines = 1,
    )
}
