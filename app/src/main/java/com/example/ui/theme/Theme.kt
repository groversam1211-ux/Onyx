package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.HudGlassStyle
import com.example.model.ListRowDensity
import com.example.model.NocturneGlobalSettings
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.model.ThumbnailCornerStyle

@Immutable
data class OnyxThemeState(
    val baseThemeMode: AppBaseThemeMode = AppBaseThemeMode.AMOLED,
    val isLightTheme: Boolean = false,
    val backgroundCanvasColor: Color = Color(0xFF000000),
    val accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    val playerControlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    val playerSliderTheme: PlayerSliderTheme = PlayerSliderTheme.DEFAULT,
    val accentColor: Color = Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor),
    val onAccentColor: Color = Color(0xFF000000),
    val glassStyle: HudGlassStyle = HudGlassStyle.DEEP_OBSIDIAN,
    val glassSurfaceColor: Color = Color(0xF0141418),
    val glassElevatedColor: Color = Color(0xF51C1C22),
    val borderGlowIntensity: Float = 0.35f,
    val glassBorderWidth: Dp = 0.95.dp,
    val glassBorderColor: Color = Color(0xFF26262C),
    val activeTabPillColor: Color = Color(0xFF2A2A30),
    val primaryTextColor: Color = Color(0xFFFFFFFF),
    val secondaryTextColor: Color = Color(0xFF8E8E93),
    val mutedTextColor: Color = Color(0xFF636366),
    val hairlineDividerColor: Color = Color(0xFF151518),
    val thumbnailCornerStyle: ThumbnailCornerStyle = ThumbnailCornerStyle.BALANCED_10DP,
    val thumbnailCornerRadius: Dp = 10.dp,
    val listRowDensity: ListRowDensity = ListRowDensity.COMFORTABLE,
    val rowVerticalPadding: Dp = 11.dp,
    val rowThumbnailHeight: Dp = 56.dp,
    val rowVideoThumbWidth: Dp = 96.dp,
    val rowFolderThumbWidth: Dp = 72.dp,
    val topAtmosphericHeaderGlow: Boolean = true,
    val showFloatingResumeMiniBar: Boolean = true
) {
    /**
     * Used inside the fullscreen video player so the cinema HUD always renders with
     * crisp white text/icons over smoked dark glass regardless of whether the library is in Light mode.
     */
    fun asCinemaPlayerTheme(): OnyxThemeState {
        if (!isLightTheme) return this
        val cinemaAccent = Color(accentOption.hexColor)
        return copy(
            isLightTheme = false,
            backgroundCanvasColor = Color(0xFF000000),
            accentColor = cinemaAccent,
            onAccentColor = Color(0xFF000000),
            glassSurfaceColor = Color(0xF0141418),
            glassElevatedColor = Color(0xF51C1C22),
            glassBorderColor = Color(0xFF2E2E36),
            activeTabPillColor = Color(0xFF2A2A30),
            primaryTextColor = Color(0xFFFFFFFF),
            secondaryTextColor = Color(0xFF8E8E93),
            mutedTextColor = Color(0xFF636366),
            hairlineDividerColor = Color(0xFF151518)
        )
    }
}

fun computeOnyxThemeState(settings: NocturneGlobalSettings): OnyxThemeState {
    val baseMode = settings.baseThemeMode
    val isLight = baseMode == AppBaseThemeMode.LIGHT

    val rawAccent = Color(settings.accentTheme.hexColor)
    val accent = if (isLight) {
        when (settings.accentTheme) {
            AccentThemeOption.OBSIDIAN_MONOCHROME -> Color(0xFF111318)
            AccentThemeOption.TITANIUM_SILVER -> Color(0xFF374151)
            AccentThemeOption.CINEMA_GOLD -> Color(0xFF9A6B26)
            else -> rawAccent
        }
    } else {
        rawAccent
    }
    val onAccent = if (isLight && (settings.accentTheme == AccentThemeOption.OBSIDIAN_MONOCHROME || settings.accentTheme == AccentThemeOption.TITANIUM_SILVER)) {
        Color(0xFFFFFFFF)
    } else {
        Color(0xFF000000)
    }

    val backgroundCanvas: Color
    val modeBaseSurface: Color
    val modeBaseElevated: Color
    val modeBaseBorder: Color
    val activePill: Color
    val primaryText: Color
    val secondaryText: Color
    val mutedText: Color
    val hairlineDivider: Color

    when (baseMode) {
        AppBaseThemeMode.AMOLED -> {
            backgroundCanvas = Color(0xFF000000)
            modeBaseSurface = Color(0xF0141418) // #141418 smoked glass
            modeBaseElevated = Color(0xF51C1C22)
            modeBaseBorder = Color(0xFF26262C) // #26262C
            activePill = Color(0xFF2A2A30) // #2A2A30
            primaryText = Color(0xFFFFFFFF) // #FFFFFF
            secondaryText = Color(0xFF8E8E93) // #8E8E93
            mutedText = Color(0xFF636366)
            hairlineDivider = Color(0xFF151518) // #151518
        }
        AppBaseThemeMode.DARK -> {
            backgroundCanvas = Color(0xFF0F1116) // #0F1116 Carbon Slate Cinema
            modeBaseSurface = Color(0xF01C2029) // #1C2029
            modeBaseElevated = Color(0xF5232834)
            modeBaseBorder = Color(0xFF2E3440) // #2E3440
            activePill = Color(0xFF323846) // #323846
            primaryText = Color(0xFFF3F4F6) // #F3F4F6
            secondaryText = Color(0xFF9CA3AF) // #9CA3AF
            mutedText = Color(0xFF6B7280)
            hairlineDivider = Color(0xFF1E222B) // #1E222B
        }
        AppBaseThemeMode.LIGHT -> {
            backgroundCanvas = Color(0xFFF4F5F7) // #F4F5F7 Clean Frosted Daylight
            modeBaseSurface = Color(0xF0FFFFFF) // #FFFFFF at 94% alpha
            modeBaseElevated = Color(0xFFF0F2F6)
            modeBaseBorder = Color(0xFFDFE2E8) // #DFE2E8
            activePill = Color(0xFFE6E8EE) // #E6E8EE
            primaryText = Color(0xFF111318) // #111318
            secondaryText = Color(0xFF5E636E) // #5E636E
            mutedText = Color(0xFF8A909E)
            hairlineDivider = Color(0xFFE5E7EB) // #E5E7EB
        }
    }

    val glow = settings.glassBorderGlowIntensity.coerceIn(0f, 1f)

    val surfaceColor = when (settings.hudGlassStyle) {
        HudGlassStyle.DEEP_OBSIDIAN -> modeBaseSurface
        HudGlassStyle.LIGHT_BLUR -> lerp(modeBaseSurface, accent.copy(alpha = 0.86f), 0.08f)
        HudGlassStyle.ULTRA_TRANSPARENT -> when (baseMode) {
            AppBaseThemeMode.AMOLED -> Color(0xFF0C0C0E)
            AppBaseThemeMode.DARK -> Color(0xFF151820)
            AppBaseThemeMode.LIGHT -> Color(0xFFFFFFFF)
        }
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> modeBaseSurface
    }

    val elevatedColor = when (settings.hudGlassStyle) {
        HudGlassStyle.DEEP_OBSIDIAN -> modeBaseElevated
        HudGlassStyle.LIGHT_BLUR -> lerp(modeBaseElevated, accent.copy(alpha = 0.88f), 0.10f)
        HudGlassStyle.ULTRA_TRANSPARENT -> when (baseMode) {
            AppBaseThemeMode.AMOLED -> Color(0xFF121215)
            AppBaseThemeMode.DARK -> Color(0xFF1C2029)
            AppBaseThemeMode.LIGHT -> Color(0xFFEBEEF3)
        }
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> modeBaseElevated
    }

    val dynamicWidthDp = (0.5f + glow * 1.3f).dp // 0.5dp .. 1.8dp
    val dynamicAlpha = (glow * 0.85f).coerceIn(0f, 0.85f)

    val borderWidth = when (settings.hudGlassStyle) {
        HudGlassStyle.ULTRA_TRANSPARENT -> if (glow <= 0.02f) 0.dp else (glow * 0.8f).dp
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> maxOf(1.4.dp, dynamicWidthDp)
        HudGlassStyle.LIGHT_BLUR -> maxOf(0.9.dp, dynamicWidthDp)
        HudGlassStyle.DEEP_OBSIDIAN -> maxOf(0.8.dp, dynamicWidthDp)
    }

    val borderColor = when (settings.hudGlassStyle) {
        HudGlassStyle.ULTRA_TRANSPARENT -> {
            if (glow <= 0.02f) Color.Transparent
            else lerp(modeBaseBorder, accent, 0.4f).copy(alpha = (glow * 0.55f).coerceIn(0f, 0.55f))
        }
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> {
            val hcAlpha = maxOf(0.65f, dynamicAlpha)
            lerp(modeBaseBorder, accent, 0.72f).copy(alpha = hcAlpha)
        }
        HudGlassStyle.LIGHT_BLUR -> {
            if (glow <= 0.01f) modeBaseBorder.copy(alpha = 0.45f)
            else lerp(modeBaseBorder, accent, (glow * 0.6f).coerceIn(0f, 0.6f))
        }
        HudGlassStyle.DEEP_OBSIDIAN -> {
            if (glow <= 0.01f) modeBaseBorder.copy(alpha = 0.35f)
            else lerp(modeBaseBorder, accent, ((glow - 0.35f).coerceAtLeast(0f) * 0.75f).coerceIn(0f, 0.65f))
        }
    }

    return OnyxThemeState(
        baseThemeMode = baseMode,
        isLightTheme = isLight,
        backgroundCanvasColor = backgroundCanvas,
        accentOption = settings.accentTheme,
        playerControlsTheme = settings.playerControlsTheme,
        playerSliderTheme = settings.playerSliderTheme,
        accentColor = accent,
        onAccentColor = onAccent,
        glassStyle = settings.hudGlassStyle,
        glassSurfaceColor = surfaceColor,
        glassElevatedColor = elevatedColor,
        borderGlowIntensity = glow,
        glassBorderWidth = borderWidth,
        glassBorderColor = borderColor,
        activeTabPillColor = activePill,
        primaryTextColor = primaryText,
        secondaryTextColor = secondaryText,
        mutedTextColor = mutedText,
        hairlineDividerColor = hairlineDivider,
        thumbnailCornerStyle = settings.thumbnailCornerStyle,
        thumbnailCornerRadius = settings.thumbnailCornerStyle.cornerDp.dp,
        listRowDensity = settings.listRowDensity,
        rowVerticalPadding = settings.listRowDensity.verticalPaddingDp.dp,
        rowThumbnailHeight = settings.listRowDensity.thumbHeightDp.dp,
        rowVideoThumbWidth = settings.listRowDensity.videoThumbWidthDp.dp,
        rowFolderThumbWidth = settings.listRowDensity.folderThumbWidthDp.dp,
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
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = onyxThemeState.isLightTheme
            insetsController.isAppearanceLightNavigationBars = onyxThemeState.isLightTheme
        }
    }

    val colorScheme = if (onyxThemeState.isLightTheme) {
        lightColorScheme(
            primary = activeAccent,
            onPrimary = onyxThemeState.onAccentColor,
            primaryContainer = onyxThemeState.activeTabPillColor,
            onPrimaryContainer = onyxThemeState.primaryTextColor,
            secondary = onyxThemeState.activeTabPillColor,
            onSecondary = onyxThemeState.primaryTextColor,
            secondaryContainer = onyxThemeState.glassSurfaceColor,
            onSecondaryContainer = onyxThemeState.primaryTextColor,
            tertiary = onyxThemeState.secondaryTextColor,
            onTertiary = Color.White,
            background = onyxThemeState.backgroundCanvasColor,
            onBackground = onyxThemeState.primaryTextColor,
            surface = onyxThemeState.backgroundCanvasColor,
            onSurface = onyxThemeState.primaryTextColor,
            surfaceVariant = onyxThemeState.glassSurfaceColor,
            onSurfaceVariant = onyxThemeState.secondaryTextColor,
            outline = onyxThemeState.glassBorderColor,
            outlineVariant = onyxThemeState.hairlineDividerColor,
            error = NocturneCoral
        )
    } else {
        darkColorScheme(
            primary = activeAccent,
            onPrimary = onyxThemeState.onAccentColor,
            primaryContainer = onyxThemeState.activeTabPillColor,
            onPrimaryContainer = onyxThemeState.primaryTextColor,
            secondary = onyxThemeState.activeTabPillColor,
            onSecondary = onyxThemeState.primaryTextColor,
            secondaryContainer = onyxThemeState.glassSurfaceColor,
            onSecondaryContainer = onyxThemeState.primaryTextColor,
            tertiary = onyxThemeState.secondaryTextColor,
            onTertiary = OledBlack,
            background = onyxThemeState.backgroundCanvasColor,
            onBackground = onyxThemeState.primaryTextColor,
            surface = onyxThemeState.backgroundCanvasColor,
            onSurface = onyxThemeState.primaryTextColor,
            surfaceVariant = onyxThemeState.glassSurfaceColor,
            onSurfaceVariant = onyxThemeState.secondaryTextColor,
            outline = onyxThemeState.glassBorderColor,
            outlineVariant = onyxThemeState.hairlineDividerColor,
            error = NocturneCoral
        )
    }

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
