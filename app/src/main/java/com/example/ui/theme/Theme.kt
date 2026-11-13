package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.AccentThemeOption

val LocalNocturneAccent = staticCompositionLocalOf { Color(AccentThemeOption.ELECTRIC_INDIGO.hexColor) }

@Composable
fun MyApplicationTheme(
    accentOption: AccentThemeOption = AccentThemeOption.ELECTRIC_INDIGO,
    content: @Composable () -> Unit
) {
    val activeAccent = Color(accentOption.hexColor)
    val colorScheme = darkColorScheme(
        primary = activeAccent,
        onPrimary = if (accentOption == AccentThemeOption.MINIMAL_WHITE || accentOption == AccentThemeOption.CINEMA_GOLD) {
            OledBlack
        } else {
            TextPrimary
        },
        primaryContainer = NocturneCardElevated,
        onPrimaryContainer = TextPrimary,
        secondary = NocturneCyan,
        onSecondary = OledBlack,
        secondaryContainer = NocturneCard,
        onSecondaryContainer = TextPrimary,
        tertiary = NocturneAmber,
        onTertiary = OledBlack,
        background = OledBlack,
        onBackground = TextPrimary,
        surface = OledBlack,
        onSurface = TextPrimary,
        surfaceVariant = NocturneCard,
        onSurfaceVariant = TextSecondary,
        outline = NocturneBorder,
        outlineVariant = NocturneBorderHighlight,
        error = NocturneCoral
    )

    CompositionLocalProvider(LocalNocturneAccent provides activeAccent) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
