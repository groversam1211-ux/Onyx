package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.AccentThemeOption

val LocalNocturneAccent = staticCompositionLocalOf { Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor) }

@Composable
fun MyApplicationTheme(
    accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    content: @Composable () -> Unit
) {
    val activeAccent = Color(accentOption.hexColor)
    val colorScheme = darkColorScheme(
        primary = activeAccent,
        onPrimary = OledBlack,
        primaryContainer = OnyxActivePill,
        onPrimaryContainer = TextPrimary,
        secondary = OnyxActivePill,
        onSecondary = TextPrimary,
        secondaryContainer = NocturneCard,
        onSecondaryContainer = TextPrimary,
        tertiary = TextSecondary,
        onTertiary = OledBlack,
        background = OledBlack,
        onBackground = TextPrimary,
        surface = OledBlack,
        onSurface = TextPrimary,
        surfaceVariant = NocturneCard,
        onSurfaceVariant = TextSecondary,
        outline = OnyxBorder,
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
