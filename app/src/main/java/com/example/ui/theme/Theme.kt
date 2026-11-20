package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.HudGlassStyle
import com.example.model.ListRowDensity
import com.example.model.NocturneGlobalSettings
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.model.ThumbnailCornerStyle

const val DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB: Int = 0xFF1E2126.toInt()

@Immutable
data class AppThemePalette(
    val canvasGradientTop: Color = Color(0xFF000000),
    val canvasGradientMid: Color = Color(0xFF000000),
    val canvasGradientLower: Color = Color(0xFF000000),
    val canvasGradientBottom: Color = Color(0xFF000000),
    val canvasStops: List<Pair<Float, Color>> = listOf(
        0.00f to Color(0xFF000000),
        0.34f to Color(0xFF000000),
        0.66f to Color(0xFF000000),
        1.00f to Color(0xFF000000)
    ),
    val surfaceCard: Color = Color(0xFF111318),
    val surfaceElevated: Color = Color(0xFF16181F),
    val modalSurface: Color = Color(0xFF16181F),
    val surfaceBorder: Color = Color(0x1EFFFFFF),
    val borderWidthDp: Float = 1.0f,
    val dockBorderColor: Color = Color(0x1EFFFFFF),
    val dockBorderWidthDp: Float = 1.0f,
    val badgeFill: Color = Color(0xFF1D2028),
    val badgeBorder: Color = Color(0x2EFFFFFF),
    val badgeBorderWidthDp: Float = 0.8f,
    val dockActivePill: Color = Color(0xFF262A34),
    val dockActivePillBorder: Color = Color.Transparent,
    val secondaryText: Color = Color(0xFF9AA0AE),
    val isWireframe: Boolean = false
)

fun buildAppThemePalette(
    theme: AppUiTheme,
    dynamicCinemaTopColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB)
): AppThemePalette {
    return when (theme) {
        AppUiTheme.PURE_ONYX -> AppThemePalette(
            canvasGradientTop = Color(0xFF000000),
            canvasGradientMid = Color(0xFF000000),
            canvasGradientLower = Color(0xFF000000),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF000000),
                0.35f to Color(0xFF000000),
                0.70f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0xFF111318),
            surfaceElevated = Color(0xFF16181F),
            modalSurface = Color(0xFF16181F),
            surfaceBorder = Color(0x1EFFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x1EFFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF1D2028),
            badgeBorder = Color(0x2EFFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF262A34),
            dockActivePillBorder = Color.Transparent,
            secondaryText = Color(0xFF9AA0AE),
            isWireframe = false
        )

        AppUiTheme.SMOKED_HORIZON -> AppThemePalette(
            canvasGradientTop = Color(0xFF232526),
            canvasGradientMid = Color(0xFF121314),
            canvasGradientLower = Color(0xFF060607),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF232526),
                0.30f to Color(0xFF121314),
                0.60f to Color(0xFF060607),
                0.82f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0xCC151719),
            surfaceElevated = Color(0xE817191C),
            modalSurface = Color(0xF517191C),
            surfaceBorder = Color(0x26FFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x26FFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xCC22252A),
            badgeBorder = Color(0x2EFFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF2B2E33),
            dockActivePillBorder = Color.Transparent,
            secondaryText = Color(0xFFA0A5AE),
            isWireframe = false
        )

        AppUiTheme.DYNAMIC_CINEMA -> {
            val safeTop = dynamicCinemaTopColor.copy(alpha = 1f)
            val darkenedMid = lerp(safeTop, Color(0xFF050506), 0.52f)
            val cardTint = lerp(Color(0xFF111318), safeTop, 0.14f)
            val dockBase = lerp(Color(0xFF13161C), safeTop, 0.16f)
            val dockPill = lerp(Color(0xFF252A34), safeTop, 0.22f)
            val badgeTint = lerp(Color(0xFF1D2028), safeTop, 0.16f)
            AppThemePalette(
                canvasGradientTop = safeTop,
                canvasGradientMid = darkenedMid,
                canvasGradientLower = Color(0xFF050506),
                canvasGradientBottom = Color(0xFF000000),
                canvasStops = listOf(
                    0.00f to safeTop,
                    0.32f to darkenedMid,
                    0.62f to Color(0xFF050506),
                    0.84f to Color(0xFF000000),
                    1.00f to Color(0xFF000000)
                ),
                surfaceCard = cardTint.copy(alpha = 0.90f),
                surfaceElevated = dockBase.copy(alpha = 0.92f),
                modalSurface = dockBase.copy(alpha = 0.97f),
                surfaceBorder = Color(0x28FFFFFF),
                borderWidthDp = 1.0f,
                dockBorderColor = Color(0x28FFFFFF),
                dockBorderWidthDp = 1.0f,
                badgeFill = badgeTint.copy(alpha = 0.92f),
                badgeBorder = Color(0x30FFFFFF),
                badgeBorderWidthDp = 0.8f,
                dockActivePill = dockPill,
                dockActivePillBorder = Color.Transparent,
                secondaryText = Color(0xFFA2A8B5),
                isWireframe = false
            )
        }

        AppUiTheme.CARBON_SLATE -> AppThemePalette(
            canvasGradientTop = Color(0xFF161920),
            canvasGradientMid = Color(0xFF0F1116),
            canvasGradientLower = Color(0xFF0D0F14),
            canvasGradientBottom = Color(0xFF0C0E13),
            canvasStops = listOf(
                0.00f to Color(0xFF161920),
                0.45f to Color(0xFF0F1116),
                0.78f to Color(0xFF0D0F14),
                1.00f to Color(0xFF0C0E13)
            ),
            surfaceCard = Color(0xFF181C24),
            surfaceElevated = Color(0xFF1D222C),
            modalSurface = Color(0xFF1D222C),
            surfaceBorder = Color(0x26FFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x26FFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF232936),
            badgeBorder = Color(0x30FFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF2C3342),
            dockActivePillBorder = Color.Transparent,
            secondaryText = Color(0xFFA2AAB8),
            isWireframe = false
        )

        AppUiTheme.MIDNIGHT_OBSIDIAN -> AppThemePalette(
            canvasGradientTop = Color(0xFF0B162B),
            canvasGradientMid = Color(0xFF060C18),
            canvasGradientLower = Color(0xFF020408),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF0B162B),
                0.34f to Color(0xFF060C18),
                0.64f to Color(0xFF020408),
                0.85f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0xD90E1420),
            surfaceElevated = Color(0xEB101826),
            modalSurface = Color(0xF7101826),
            surfaceBorder = Color(0x299BB8EB),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x299BB8EB),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xD9162238),
            badgeBorder = Color(0x389BB8EB),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF1D2A42),
            dockActivePillBorder = Color.Transparent,
            secondaryText = Color(0xFF9EB0CC),
            isWireframe = false
        )

        AppUiTheme.TUNGSTEN_NOIR -> AppThemePalette(
            canvasGradientTop = Color(0xFF21170F),
            canvasGradientMid = Color(0xFF110C08),
            canvasGradientLower = Color(0xFF050403),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF21170F),
                0.34f to Color(0xFF110C08),
                0.64f to Color(0xFF050403),
                0.85f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0xD916120F),
            surfaceElevated = Color(0xEB1A1511),
            modalSurface = Color(0xF71A1511),
            surfaceBorder = Color(0x2AE6CEAE),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x2AE6CEAE),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xD9241C15),
            badgeBorder = Color(0x38E6CEAE),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF2D241C),
            dockActivePillBorder = Color.Transparent,
            secondaryText = Color(0xFFB5A99B),
            isWireframe = false
        )

        AppUiTheme.OBSIDIAN_WIREFRAME -> AppThemePalette(
            canvasGradientTop = Color(0xFF000000),
            canvasGradientMid = Color(0xFF000000),
            canvasGradientLower = Color(0xFF000000),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF000000),
                0.35f to Color(0xFF000000),
                0.70f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0x05FFFFFF),
            surfaceElevated = Color(0xEB07080A),
            modalSurface = Color(0xF707080A),
            surfaceBorder = Color(0x4DFFFFFF),
            borderWidthDp = 1.1f,
            dockBorderColor = Color(0x66FFFFFF),
            dockBorderWidthDp = 1.2f,
            badgeFill = Color.Transparent,
            badgeBorder = Color(0xB3FFFFFF),
            badgeBorderWidthDp = 1.1f,
            dockActivePill = Color.Transparent,
            dockActivePillBorder = Color(0xB3FFFFFF),
            secondaryText = Color(0xFFA8ADB8),
            isWireframe = true
        )
    }
}

private val DefaultPureOnyxBrush: Brush = Brush.verticalGradient(
    0.00f to Color(0xFF000000),
    1.00f to Color(0xFF000000)
)

@Immutable
data class OnyxThemeState(
    val appUiTheme: AppUiTheme = AppUiTheme.PURE_ONYX,
    val appThemePalette: AppThemePalette = buildAppThemePalette(AppUiTheme.PURE_ONYX),
    val canvasBackgroundBrush: Brush = DefaultPureOnyxBrush,
    val baseThemeMode: AppBaseThemeMode = AppBaseThemeMode.AMOLED,
    val isLightTheme: Boolean = false,
    val backgroundCanvasColor: Color = Color(0xFF000000),
    val accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    val playerControlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    val playerSliderTheme: PlayerSliderTheme = PlayerSliderTheme.DEFAULT,
    val accentColor: Color = Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor),
    val onAccentColor: Color = Color(0xFF000000),
    val glassStyle: HudGlassStyle = HudGlassStyle.DEEP_OBSIDIAN,
    val glassSurfaceColor: Color = Color(0xFF111318),
    val glassElevatedColor: Color = Color(0xFF16181F),
    val modalSurfaceColor: Color = Color(0xFF16181F),
    val borderGlowIntensity: Float = 0.35f,
    val glassBorderWidth: Dp = 1.0.dp,
    val glassBorderColor: Color = Color(0x1EFFFFFF),
    val dockBorderWidth: Dp = 1.0.dp,
    val dockBorderColor: Color = Color(0x1EFFFFFF),
    val activeTabPillColor: Color = Color(0xFF262A34),
    val activeTabPillBorderColor: Color = Color.Transparent,
    val badgeFillColor: Color = Color(0xFF1D2028),
    val badgeBorderColor: Color = Color(0x2EFFFFFF),
    val badgeBorderWidth: Dp = 0.8.dp,
    val primaryTextColor: Color = Color(0xFFFFFFFF),
    val secondaryTextColor: Color = Color(0xFF9AA0AE),
    val mutedTextColor: Color = Color(0xFF6B7280),
    val hairlineDividerColor: Color = Color(0x18FFFFFF),
    val thumbnailCornerStyle: ThumbnailCornerStyle = ThumbnailCornerStyle.BALANCED_10DP,
    val thumbnailCornerRadius: Dp = 10.dp,
    val listRowDensity: ListRowDensity = ListRowDensity.COMFORTABLE,
    val rowVerticalPadding: Dp = 11.dp,
    val rowThumbnailHeight: Dp = 56.dp,
    val rowVideoThumbWidth: Dp = 96.dp,
    val rowFolderThumbWidth: Dp = 72.dp,
    val topAtmosphericHeaderGlow: Boolean = true,
    val showFloatingResumeMiniBar: Boolean = true,
    val dynamicCinemaAmbientColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB)
) {
    /**
     * Used inside the fullscreen video player so the cinema backdrop is ALWAYS strictly
     * #000000 pure OLED black with crisp white text/icons over dark cinema glass across all 7 App Themes.
     */
    fun asCinemaPlayerTheme(): OnyxThemeState {
        val cinemaAccent = Color(accentOption.hexColor)
        return copy(
            isLightTheme = false,
            backgroundCanvasColor = Color(0xFF000000),
            canvasBackgroundBrush = DefaultPureOnyxBrush,
            accentColor = cinemaAccent,
            onAccentColor = Color(0xFF000000),
            glassSurfaceColor = Color(0xF0141418),
            glassElevatedColor = Color(0xF51C1C22),
            modalSurfaceColor = Color(0xF51C1C22),
            glassBorderColor = Color(0xFF2E2E36),
            glassBorderWidth = 0.95.dp,
            dockBorderColor = Color(0xFF2E2E36),
            dockBorderWidth = 0.95.dp,
            activeTabPillColor = Color(0xFF2A2A30),
            activeTabPillBorderColor = Color.Transparent,
            primaryTextColor = Color(0xFFFFFFFF),
            secondaryTextColor = Color(0xFF8E8E93),
            mutedTextColor = Color(0xFF636366),
            hairlineDividerColor = Color(0xFF151518)
        )
    }
}

fun computeOnyxThemeState(
    settings: NocturneGlobalSettings,
    palette: AppThemePalette = buildAppThemePalette(settings.appUiTheme),
    canvasBrush: Brush = Brush.verticalGradient(*palette.canvasStops.toTypedArray()),
    dynamicCinemaAmbientColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB)
): OnyxThemeState {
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

    val glow = settings.glassBorderGlowIntensity.coerceIn(0f, 1f)

    if (isLight) {
        val lightCanvas = Color(0xFFF4F5F7)
        val lightSurface = Color(0xF0FFFFFF)
        val lightElevated = Color(0xFFF0F2F6)
        val lightBorder = Color(0xFFDFE2E8)
        val lightPill = Color(0xFFE6E8EE)
        val lightBrush = Brush.verticalGradient(0.0f to lightCanvas, 1.0f to lightCanvas)
        val lightPalette = AppThemePalette(
            canvasGradientTop = lightCanvas,
            canvasGradientMid = lightCanvas,
            canvasGradientLower = lightCanvas,
            canvasGradientBottom = lightCanvas,
            canvasStops = listOf(0.0f to lightCanvas, 1.0f to lightCanvas),
            surfaceCard = lightSurface,
            surfaceElevated = lightElevated,
            modalSurface = Color(0xFFFFFFFF),
            surfaceBorder = lightBorder,
            borderWidthDp = 1.0f,
            dockBorderColor = lightBorder,
            dockBorderWidthDp = 1.0f,
            badgeFill = lightPill,
            badgeBorder = lightBorder,
            badgeBorderWidthDp = 0.8f,
            dockActivePill = lightPill,
            dockActivePillBorder = Color.Transparent,
            secondaryText = Color(0xFF5E636E),
            isWireframe = false
        )
        return OnyxThemeState(
            appUiTheme = settings.appUiTheme,
            appThemePalette = lightPalette,
            canvasBackgroundBrush = lightBrush,
            baseThemeMode = baseMode,
            isLightTheme = true,
            backgroundCanvasColor = lightCanvas,
            accentOption = settings.accentTheme,
            playerControlsTheme = settings.playerControlsTheme,
            playerSliderTheme = settings.playerSliderTheme,
            accentColor = accent,
            onAccentColor = onAccent,
            glassStyle = settings.hudGlassStyle,
            glassSurfaceColor = lightSurface,
            glassElevatedColor = lightElevated,
            modalSurfaceColor = Color(0xFFFFFFFF),
            borderGlowIntensity = glow,
            glassBorderWidth = maxOf(0.8.dp, (0.5f + glow * 1.1f).dp),
            glassBorderColor = lerp(lightBorder, accent, (glow * 0.45f).coerceIn(0f, 0.45f)),
            dockBorderWidth = 1.0.dp,
            dockBorderColor = lightBorder,
            activeTabPillColor = lightPill,
            activeTabPillBorderColor = Color.Transparent,
            badgeFillColor = lightPill,
            badgeBorderColor = lightBorder,
            badgeBorderWidth = 0.8.dp,
            primaryTextColor = Color(0xFF111318),
            secondaryTextColor = Color(0xFF5E636E),
            mutedTextColor = Color(0xFF8A909E),
            hairlineDividerColor = Color(0xFFE5E7EB),
            thumbnailCornerStyle = settings.thumbnailCornerStyle,
            thumbnailCornerRadius = settings.thumbnailCornerStyle.cornerDp.dp,
            listRowDensity = settings.listRowDensity,
            rowVerticalPadding = settings.listRowDensity.verticalPaddingDp.dp,
            rowThumbnailHeight = settings.listRowDensity.thumbHeightDp.dp,
            rowVideoThumbWidth = settings.listRowDensity.videoThumbWidthDp.dp,
            rowFolderThumbWidth = settings.listRowDensity.folderThumbWidthDp.dp,
            topAtmosphericHeaderGlow = settings.topAtmosphericHeaderGlow,
            showFloatingResumeMiniBar = settings.showFloatingResumeMiniBar,
            dynamicCinemaAmbientColor = dynamicCinemaAmbientColor
        )
    }

    // Curated 7-Style Dark Whole-UI App Themes (preserving AppBaseThemeMode.DARK #0F1116 compatibility)
    val isLegacyDarkMode = baseMode == AppBaseThemeMode.DARK && settings.appUiTheme == AppUiTheme.PURE_ONYX
    val effectivePalette = if (isLegacyDarkMode) {
        buildAppThemePalette(AppUiTheme.CARBON_SLATE, dynamicCinemaAmbientColor)
    } else {
        palette
    }
    val effectiveCanvasBrush = if (isLegacyDarkMode) {
        Brush.verticalGradient(*effectivePalette.canvasStops.toTypedArray())
    } else {
        canvasBrush
    }

    val surfaceColor = when {
        effectivePalette.isWireframe -> effectivePalette.surfaceCard
        settings.hudGlassStyle == HudGlassStyle.LIGHT_BLUR ->
            lerp(effectivePalette.surfaceCard, accent.copy(alpha = effectivePalette.surfaceCard.alpha), 0.06f)
        settings.hudGlassStyle == HudGlassStyle.ULTRA_TRANSPARENT ->
            effectivePalette.surfaceCard.copy(alpha = (effectivePalette.surfaceCard.alpha * 0.72f).coerceAtLeast(0.45f))
        else -> effectivePalette.surfaceCard
    }

    val elevatedColor = when {
        effectivePalette.isWireframe -> effectivePalette.surfaceElevated
        settings.hudGlassStyle == HudGlassStyle.LIGHT_BLUR ->
            lerp(effectivePalette.surfaceElevated, accent.copy(alpha = effectivePalette.surfaceElevated.alpha), 0.08f)
        settings.hudGlassStyle == HudGlassStyle.ULTRA_TRANSPARENT ->
            effectivePalette.surfaceElevated.copy(alpha = (effectivePalette.surfaceElevated.alpha * 0.82f).coerceAtLeast(0.60f))
        else -> effectivePalette.surfaceElevated
    }

    // Blend additional Glass Border Glow smoothly on top of palette.surfaceBorder without erasing theme identity
    val extraGlowFactor = ((glow - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val baseBorderWidth = effectivePalette.borderWidthDp.dp
    val borderWidth = when (settings.hudGlassStyle) {
        HudGlassStyle.ULTRA_TRANSPARENT -> if (effectivePalette.isWireframe) baseBorderWidth else maxOf(0.5.dp, (effectivePalette.borderWidthDp * (0.4f + glow * 0.6f)).dp)
        HudGlassStyle.HIGH_CONTRAST_BORDERED -> maxOf(1.35.dp, (effectivePalette.borderWidthDp + extraGlowFactor * 0.55f).dp)
        else -> (effectivePalette.borderWidthDp + extraGlowFactor * 0.45f).dp
    }

    val borderColor = when {
        effectivePalette.isWireframe -> {
            if (extraGlowFactor > 0.01f) {
                lerp(effectivePalette.surfaceBorder, accent.copy(alpha = 0.78f), extraGlowFactor * 0.55f)
            } else {
                effectivePalette.surfaceBorder
            }
        }
        settings.hudGlassStyle == HudGlassStyle.HIGH_CONTRAST_BORDERED -> {
            lerp(effectivePalette.surfaceBorder, accent.copy(alpha = 0.75f), maxOf(0.45f, glow * 0.75f))
        }
        settings.hudGlassStyle == HudGlassStyle.LIGHT_BLUR -> {
            lerp(effectivePalette.surfaceBorder, accent.copy(alpha = 0.60f), (glow * 0.5f).coerceIn(0f, 0.5f))
        }
        else -> {
            if (glow < 0.08f) {
                effectivePalette.surfaceBorder.copy(alpha = (effectivePalette.surfaceBorder.alpha * 0.55f).coerceAtLeast(0.08f))
            } else if (extraGlowFactor > 0.01f) {
                val brightenedAlpha = (effectivePalette.surfaceBorder.alpha + extraGlowFactor * 0.42f).coerceAtMost(0.75f)
                lerp(effectivePalette.surfaceBorder, accent, extraGlowFactor * 0.60f).copy(alpha = brightenedAlpha)
            } else {
                effectivePalette.surfaceBorder
            }
        }
    }

    val dockBorderColor = if (extraGlowFactor > 0.01f && !effectivePalette.isWireframe) {
        val brightenedAlpha = (effectivePalette.dockBorderColor.alpha + extraGlowFactor * 0.36f).coerceAtMost(0.75f)
        lerp(effectivePalette.dockBorderColor, accent, extraGlowFactor * 0.50f).copy(alpha = brightenedAlpha)
    } else {
        effectivePalette.dockBorderColor
    }

    val dividerColor = if (effectivePalette.isWireframe) {
        Color(0x28FFFFFF)
    } else {
        effectivePalette.surfaceBorder.copy(alpha = (effectivePalette.surfaceBorder.alpha * 0.58f).coerceIn(0.08f, 0.22f))
    }

    val canvasScalarColor = if (isLegacyDarkMode) {
        Color(0xFF0F1116)
    } else {
        effectivePalette.canvasGradientBottom
    }

    return OnyxThemeState(
        appUiTheme = settings.appUiTheme,
        appThemePalette = effectivePalette,
        canvasBackgroundBrush = effectiveCanvasBrush,
        baseThemeMode = baseMode,
        isLightTheme = false,
        backgroundCanvasColor = canvasScalarColor,
        accentOption = settings.accentTheme,
        playerControlsTheme = settings.playerControlsTheme,
        playerSliderTheme = settings.playerSliderTheme,
        accentColor = accent,
        onAccentColor = onAccent,
        glassStyle = settings.hudGlassStyle,
        glassSurfaceColor = surfaceColor,
        glassElevatedColor = elevatedColor,
        modalSurfaceColor = effectivePalette.modalSurface,
        borderGlowIntensity = glow,
        glassBorderWidth = borderWidth,
        glassBorderColor = borderColor,
        dockBorderWidth = effectivePalette.dockBorderWidthDp.dp,
        dockBorderColor = dockBorderColor,
        activeTabPillColor = effectivePalette.dockActivePill,
        activeTabPillBorderColor = effectivePalette.dockActivePillBorder,
        badgeFillColor = effectivePalette.badgeFill,
        badgeBorderColor = effectivePalette.badgeBorder,
        badgeBorderWidth = effectivePalette.badgeBorderWidthDp.dp,
        primaryTextColor = Color(0xFFFFFFFF),
        secondaryTextColor = effectivePalette.secondaryText,
        mutedTextColor = effectivePalette.secondaryText.copy(alpha = 0.72f),
        hairlineDividerColor = dividerColor,
        thumbnailCornerStyle = settings.thumbnailCornerStyle,
        thumbnailCornerRadius = settings.thumbnailCornerStyle.cornerDp.dp,
        listRowDensity = settings.listRowDensity,
        rowVerticalPadding = settings.listRowDensity.verticalPaddingDp.dp,
        rowThumbnailHeight = settings.listRowDensity.thumbHeightDp.dp,
        rowVideoThumbWidth = settings.listRowDensity.videoThumbWidthDp.dp,
        rowFolderThumbWidth = settings.listRowDensity.folderThumbWidthDp.dp,
        topAtmosphericHeaderGlow = settings.topAtmosphericHeaderGlow,
        showFloatingResumeMiniBar = settings.showFloatingResumeMiniBar,
        dynamicCinemaAmbientColor = dynamicCinemaAmbientColor
    )
}

val LocalNocturneAccent = staticCompositionLocalOf { Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor) }
val LocalOnyxThemeState = compositionLocalOf { OnyxThemeState() }

@Composable
fun MyApplicationTheme(
    accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    globalSettings: NocturneGlobalSettings = NocturneGlobalSettings(accentTheme = accentOption),
    dynamicCinemaColorArgb: Int = DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB,
    content: @Composable () -> Unit
) {
    // Smooth 450ms cross-fade when Dynamic Cinema dominant thumbnail color updates
    val animatedDynamicTopColor by animateColorAsState(
        targetValue = Color(dynamicCinemaColorArgb),
        animationSpec = tween(durationMillis = 450),
        label = "dynamicCinemaTopColor"
    )

    val activePalette = remember(globalSettings.appUiTheme, animatedDynamicTopColor) {
        buildAppThemePalette(
            theme = globalSettings.appUiTheme,
            dynamicCinemaTopColor = animatedDynamicTopColor
        )
    }

    // Zero-Jank 144Hz: Strictly memoized vertical gradient brush at root level
    val memoizedCanvasBrush = remember(
        globalSettings.appUiTheme,
        globalSettings.baseThemeMode,
        animatedDynamicTopColor
    ) {
        if (globalSettings.baseThemeMode == AppBaseThemeMode.LIGHT) {
            Brush.verticalGradient(0.0f to Color(0xFFF4F5F7), 1.0f to Color(0xFFF4F5F7))
        } else {
            Brush.verticalGradient(*activePalette.canvasStops.toTypedArray())
        }
    }

    val onyxThemeState = remember(globalSettings, activePalette, memoizedCanvasBrush, animatedDynamicTopColor) {
        computeOnyxThemeState(
            settings = globalSettings,
            palette = activePalette,
            canvasBrush = memoizedCanvasBrush,
            dynamicCinemaAmbientColor = animatedDynamicTopColor
        )
    }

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
            surface = onyxThemeState.modalSurfaceColor,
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
            surface = onyxThemeState.modalSurfaceColor,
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
