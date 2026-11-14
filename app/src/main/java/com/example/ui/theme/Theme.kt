package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AccentThemeOption
import com.example.model.HudGlassStyle
import com.example.model.ListRowDensity
import com.example.model.NocturneGlobalSettings
import com.example.model.ThumbnailCornerStyle

@Immutable
data class OnyxThemeState(
    val accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    val accentColor: Color = Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor),
    val glassStyle: HudGlassStyle = HudGlassStyle.DEEP_OBSIDIAN,
    val glassSurfaceColor: Color = Color(0xEB16161A),
    val glassElevatedColor: Color = Color(0xF51C1C22),
    val borderGlowIntensity: Float = 0.35f,
    val glassBorderWidth: Dp = 0.95.dp,
    val glassBorderColor: Color = Color(0xFF28282E),
    val thumbnailCornerStyle: ThumbnailCornerStyle = ThumbnailCornerStyle.BALANCED_10DP,
    val thumbnailCornerRadius: Dp = 10.dp,
    val listRowDensity: ListRowDensity = ListRowDensity.COMFORTABLE,
    val rowVerticalPadding: Dp = 11.dp,
    val rowThumbnailHeight: Dp = 56.dp,
    val topAtmosphericHeaderGlow: Boolean = true,
    val showFloatingResumeMiniBar: Boolean = true
)

fun computeOnyxThemeState(settings: NocturneGlobalSettings): OnyxThemeState {
    val accent = Color(settings.accentTheme.hexColor)
    val glow = settings.glassBorderGlowIntensity.coerceIn(0f, 1f)

    val surfaceColor = when (settings.hudGlassStyle) {
        HudGlassStyle.DEEP_OBSIDIAN -> Color(0xEB16161A) // #16161A at 92% alpha
        HudGlassStyle.LIGHT_BLUR -> lerp(Color(0xD11E1E26), accent.copy(alpha = 0.82f), 0.08f) // #1E1E26 at 82% alpha + subtle tint
        HudGlassStyle.ULTRA_TRANSPARENT -> Color(0xFF0C0C0E) // #0C0C0E 100% opaque matte
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> Color(0xF5121215) // #121215 high-contrast surface
    }

    val elevatedColor = when (settings.hudGlassStyle) {
        HudGlassStyle.DEEP_OBSIDIAN -> Color(0xF21C1C22)
        HudGlassStyle.LIGHT_BLUR -> lerp(Color(0xD9252530), accent.copy(alpha = 0.85f), 0.10f)
        HudGlassStyle.ULTRA_TRANSPARENT -> Color(0xFF121215)
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> Color(0xFA17171C)
    }

    val dynamicWidthDp = (0.5f + glow * 1.3f).dp // 0.5dp .. 1.8dp
    val dynamicAlpha = (glow * 0.85f).coerceIn(0f, 0.85f) // 0.0f .. 0.85f

    val borderWidth = when (settings.hudGlassStyle) {
        HudGlassStyle.ULTRA_TRANSPARENT -> if (glow <= 0.02f) 0.dp else (glow * 0.8f).dp
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> maxOf(1.4.dp, dynamicWidthDp)
        HudGlassStyle.LIGHT_BLUR -> maxOf(0.9.dp, dynamicWidthDp)
        HudGlassStyle.DEEP_OBSIDIAN -> dynamicWidthDp
    }

    val baseBorder = when (settings.hudGlassStyle) {
        HudGlassStyle.DEEP_OBSIDIAN -> Color(0xFF28282E)
        HudGlassStyle.LIGHT_BLUR -> Color(0xFF444452)
        HudGlassStyle.ULTRA_TRANSPARENT -> Color.Transparent
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> accent.copy(alpha = 0.72f)
    }

    val borderColor = when (settings.hudGlassStyle) {
        HudGlassStyle.ULTRA_TRANSPARENT -> {
            if (glow <= 0.02f) Color.Transparent
            else accent.copy(alpha = (glow * 0.35f).coerceIn(0f, 0.35f))
        }
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> {
            val hcAlpha = maxOf(0.55f, dynamicAlpha)
            lerp(Color(0xFF383842), accent, 0.78f).copy(alpha = hcAlpha)
        }
        HudGlassStyle.LIGHT_BLUR -> {
            if (glow <= 0.01f) Color(0xFF282832).copy(alpha = 0.25f)
            else lerp(baseBorder, accent, 0.65f).copy(alpha = maxOf(0.28f, dynamicAlpha))
        }
        HudGlassStyle.DEEP_OBSIDIAN -> {
            if (glow <= 0.01f) Color.Transparent
            else lerp(baseBorder, accent, 0.55f).copy(alpha = dynamicAlpha)
        }
    }

    return OnyxThemeState(
        accentOption = settings.accentTheme,
        accentColor = accent,
        glassStyle = settings.hudGlassStyle,
        glassSurfaceColor = surfaceColor,
        glassElevatedColor = elevatedColor,
        borderGlowIntensity = glow,
        glassBorderWidth = borderWidth,
        glassBorderColor = borderColor,
        thumbnailCornerStyle = settings.thumbnailCornerStyle,
        thumbnailCornerRadius = settings.thumbnailCornerStyle.cornerDp.dp,
        listRowDensity = settings.listRowDensity,
        rowVerticalPadding = settings.listRowDensity.verticalPaddingDp.dp,
        rowThumbnailHeight = settings.listRowDensity.thumbHeightDp.dp,
        topAtmosphericHeaderGlow = settings.topAtmosphericHeaderGlow,
        showFloatingResumeMiniBar = settings.showFloatingResumeMiniBar
    )
}

val LocalNocturneAccent = staticCompositionLocalOf { Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor) }
val LocalOnyxThemeState = compositionLocalOf { OnyxThemeState() }

@Composable
fun MyApplicationTheme(
    accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    globalSettings: NocturneGlobalSettings = NocturneGlobalSettings(accentTheme = accentOption),
    content: @Composable () -> Unit
) {
    val onyxThemeState = computeOnyxThemeState(globalSettings)
    val activeAccent = onyxThemeState.accentColor
    val colorScheme = darkColorScheme(
        primary = activeAccent,
        onPrimary = OledBlack,
        primaryContainer = OnyxActivePill,
        onPrimaryContainer = TextPrimary,
        secondary = OnyxActivePill,
        onSecondary = TextPrimary,
        secondaryContainer = onyxThemeState.glassSurfaceColor,
        onSecondaryContainer = TextPrimary,
        tertiary = TextSecondary,
        onTertiary = OledBlack,
        background = OledBlack,
        onBackground = TextPrimary,
        surface = OledBlack,
        onSurface = TextPrimary,
        surfaceVariant = onyxThemeState.glassSurfaceColor,
        onSurfaceVariant = TextSecondary,
        outline = onyxThemeState.glassBorderColor,
        outlineVariant = NocturneBorderHighlight,
        error = NocturneCoral
    )

    CompositionLocalProvider(
        LocalNocturneAccent provides activeAccent,
        LocalOnyxThemeState provides onyxThemeState
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
