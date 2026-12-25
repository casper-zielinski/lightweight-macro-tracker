package at.casperzielinski.macrotracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Base dark surfaces matching the SnapCalorie-inspired dark layout
val BackgroundBlack = Color(0xFF000000)
val SurfaceDark = Color(0xFF0D0F14)
val SurfaceCard = Color(0xFF151820)
val SurfaceElevated = Color(0xFF1E222D)
val SurfaceInput = Color(0xFF181C25)
val OutlineSubtle = Color(0xFF2B3140)

// Text colors
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF9AA2B1)
val TextMuted = Color(0xFF6B7382)

// Action & accent colors
val ActionBlue = Color(0xFF2185F5)
val ActionBlueContainer = Color(0xFF13335A)
val ActionGreen = Color(0xFF2DBD6E)
val ActionGreenContainer = Color(0xFF123B26)
val AccentCoral = Color(0xFFFF7A59)
val ErrorRed = Color(0xFFE55353)
val ErrorRedContainer = Color(0xFF421A1A)

// Macro badge colors (Protein = pink-red, Carbs = cyan-teal, Fat = amber-gold)
val ProteinColor = Color(0xFFE86B7C)
val CarbsColor = Color(0xFF2CC7D6)
val FatColor = Color(0xFFEEB83A)

@Immutable
data class MacroColors(
    val protein: Color = ProteinColor,
    val carbs: Color = CarbsColor,
    val fat: Color = FatColor,
    val quickLogGreen: Color = ActionGreen,
    val addToMealBlue: Color = ActionBlue,
    val accentCoral: Color = AccentCoral,
)

val LocalMacroColors = staticCompositionLocalOf { MacroColors() }
