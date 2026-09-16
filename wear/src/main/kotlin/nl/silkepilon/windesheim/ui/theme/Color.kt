package nl.silkepilon.windesheim.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme

/** Fallback when dynamicColorScheme() is null (pre-Wear OS 6). Seed hue 265, mirrors prototype oklch values. */
val WindesheimColorScheme = ColorScheme(
    primary = Color(0xFFB9C3FF), primaryDim = Color(0xFF8E9BFF), onPrimary = Color(0xFF1B2470),
    primaryContainer = Color(0xFF3B4796), onPrimaryContainer = Color(0xFFE2E6FF),
    secondary = Color(0xFFC4C6DC), secondaryDim = Color(0xFFA0A3BA), onSecondary = Color(0xFF2E3042),
    secondaryContainer = Color(0xFF444659), onSecondaryContainer = Color(0xFFE0E1F7),
    tertiary = Color(0xFFF0B3FF), tertiaryDim = Color(0xFFD48DE8), onTertiary = Color(0xFF4A1D5C),
    tertiaryContainer = Color(0xFF63357A), onTertiaryContainer = Color(0xFFFAD8FF),
    error = Color(0xFFFFB4AB), errorDim = Color(0xFFE5877E), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = Color.Black, onBackground = Color(0xFFF2F0FF),
    surfaceContainerLow = Color(0xFF15151C), surfaceContainer = Color(0xFF1E1E27), surfaceContainerHigh = Color(0xFF2B2B36),
    onSurface = Color(0xFFF2F0FF), onSurfaceVariant = Color(0xFFC5C4D6),
    outline = Color(0xFF8F8FA0), outlineVariant = Color(0xFF454654),
)
