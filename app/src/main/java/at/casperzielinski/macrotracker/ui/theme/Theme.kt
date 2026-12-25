package at.casperzielinski.macrotracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

private val MacroTrackerDarkColorScheme = darkColorScheme(
    primary = ActionBlue,
    onPrimary = TextPrimary,
    primaryContainer = ActionBlueContainer,
    onPrimaryContainer = TextPrimary,
    secondary = ActionGreen,
    onSecondary = TextPrimary,
    secondaryContainer = ActionGreenContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = AccentCoral,
    onTertiary = TextPrimary,
    background = BackgroundBlack,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BackgroundBlack,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceInput,
    outline = OutlineSubtle,
    outlineVariant = OutlineSubtle,
    error = ErrorRed,
    onError = TextPrimary,
    errorContainer = ErrorRedContainer,
    onErrorContainer = TextPrimary,
)

object MacroTrackerTheme {
    val macroColors: MacroColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMacroColors.current
}

@Composable
fun MacroTrackerTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMacroColors provides MacroColors()) {
        MaterialTheme(
            colorScheme = MacroTrackerDarkColorScheme,
            typography = MacroTrackerTypography,
            content = content,
        )
    }
}
