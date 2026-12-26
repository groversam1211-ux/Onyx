package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.core.view.WindowCompat
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import com.example.data.OnyxCustomFontManager
import com.example.locale.resolveActiveScriptProfile
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppFontPreset
import com.example.model.AppUiTheme
import com.example.model.HudGlassStyle
import com.example.model.ListRowDensity
import com.example.model.NocturneGlobalSettings
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.model.ThumbnailCornerStyle
import com.example.ui.components.rememberOnyxReducedMotion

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
    val surfaceCard: Color = Color(0xFF0E1015),
    val surfaceElevated: Color = Color(0xFF13161D),
    val modalSurface: Color = Color(0xFF13161D),
    val surfaceBorder: Color = Color(0x1EFFFFFF),
    val borderWidthDp: Float = 1.0f,
    val dockBorderColor: Color = Color(0x1EFFFFFF),
    val dockBorderWidthDp: Float = 1.0f,
    val badgeFill: Color = Color(0xFF1B1E26),
    val badgeBorder: Color = Color(0x2EFFFFFF),
    val badgeBorderWidthDp: Float = 0.8f,
    val dockActivePill: Color = Color(0xFF222630),
    val dockActivePillBorder: Color = Color.Transparent,
    val primaryText: Color = Color(0xFFFFFFFF),
    val secondaryText: Color = Color(0xFF9AA0AE),
    val themeAmbientTint: Color = Color(0xFF1A1D24),
    val isWireframe: Boolean = false,
    val isLightPalette: Boolean = false,
    val isGlassTheme: Boolean = false,
    val isMaterialExpressive: Boolean = false
)

@Immutable
data class MaterialTonalTokens(
    val m3Surface: Color = Color(0xFF000000),
    val m3SurfaceContainerLowest: Color = Color(0xFF000000),
    val m3SurfaceContainerLow: Color = Color(0xFF111318),
    val m3SurfaceContainer: Color = Color(0xFF181B22),
    val m3SurfaceContainerHigh: Color = Color(0xFF222630),
    val m3SurfaceContainerHighest: Color = Color(0xFF2B303B),
    val m3Primary: Color = Color(0xFFB3C5FF),
    val m3OnPrimary: Color = Color(0xFF102A6B),
    val m3PrimaryContainer: Color = Color(0xFF2A428A),
    val m3OnPrimaryContainer: Color = Color(0xFFDBE2FF),
    val m3SecondaryContainer: Color = Color(0xFF3A4560),
    val m3OnSecondaryContainer: Color = Color(0xFFDCE2F9),
    val m3TertiaryContainer: Color = Color(0xFF5A3D58),
    val m3OnTertiaryContainer: Color = Color(0xFFFFD6F9),
    val m3OnSurface: Color = Color(0xFFE4E6EE),
    val m3OnSurfaceVariant: Color = Color(0xFFC2C6D4),
    val m3OutlineVariant: Color = Color(0xFF444854)
)

/**
 * Resolves Material 3 Expressive tonal roles:
 * - On Android 12+ (API 31+), derives from dynamic wallpaper palette via [dynamicDarkColorScheme] / [dynamicLightColorScheme].
 * - On Android 7–11 (API 24–30) or headless unit tests, uses a curated Material 3 Indigo/Cobalt tonal fallback.
 * - When [mode] is [AppBaseThemeMode.AMOLED], keeps the root canvas strictly pure `#000000` with stepped dark tonal cards.
 * - When a chromatic [accentOption] is explicitly selected, harmoniously tints primary/secondary/surfaceContainer roles.
 */
fun resolveMaterialTonalTokens(
    context: Context?,
    mode: AppBaseThemeMode,
    accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME
): MaterialTonalTokens {
    val isLight = mode == AppBaseThemeMode.LIGHT
    val isAmoled = mode == AppBaseThemeMode.AMOLED
    val hasCustomChromaticAccent = accentOption != AccentThemeOption.OBSIDIAN_MONOCHROME &&
        accentOption != AccentThemeOption.TITANIUM_SILVER
    val dynamicScheme = if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
        }.getOrNull()
    } else {
        null
    }

    if (hasCustomChromaticAccent) {
        val accentHue = extractHueHsl(Color(accentOption.hexColor), fallbackHue = 222f)
        return buildPerceptualM3eTokens(hueDeg = accentHue, mode = mode)
    }

    if (dynamicScheme != null) {
        val dynamicHue = extractHueHsl(dynamicScheme.primary, fallbackHue = 222f)
        val clamped = buildPerceptualM3eTokens(hueDeg = dynamicHue, mode = mode)
        // Preserve Android 12+ wallpaper-derived neutral typography/outline roles while enforcing
        // strict perceptual bounds on surfaces, primary, and containers (zero neon, zero muddy tint).
        val safeOnPrimary = if (isLight) Color.White else clamped.m3OnPrimary
        return clamped.copy(
            m3OnPrimary = safeOnPrimary,
            m3OnSurface = dynamicScheme.onSurface,
            m3OnSurfaceVariant = dynamicScheme.onSurfaceVariant,
            m3OutlineVariant = dynamicScheme.outlineVariant
        )
    }

    // Curated flagship Cobalt/Indigo tonal fallback for API 24–30 and headless tests.
    return buildPerceptualM3eTokens(hueDeg = 222f, mode = mode)
}

/**
 * Pure Kotlin perceptual HSL tonal generator for Material 3 Expressive.
 * Enforces strict lightness & saturation bounds so neither saturated wallpapers nor bright curated
 * accents (e.g., Cyan Ice, Amber Gold, Emerald Mint) can ever leak raw neon or muddy tints.
 */
private fun buildPerceptualM3eTokens(
    hueDeg: Float,
    mode: AppBaseThemeMode
): MaterialTonalTokens {
    val h = normalizeHue(hueDeg)
    val tertiaryHue = normalizeHue(h + 50f)
    val isLight = mode == AppBaseThemeMode.LIGHT
    val isAmoled = mode == AppBaseThemeMode.AMOLED

    return if (isLight) {
        // Warm/bright hues (yellow, lime, cyan) need slightly deeper Light primary tone so pure white
        // foreground ink maintains crisp contrast on FABs, badges, and top screen titles.
        val needsDeeperPrimary = h in 38f..195f
        val primaryLightness = if (needsDeeperPrimary) 0.34f else 0.39f
        val primarySat = if (needsDeeperPrimary) 0.62f else 0.58f
        MaterialTonalTokens(
            // Tone 97 airy canvas — bright & crisp, zero muddy grey-mint
            m3Surface = colorFromHsl(h, 0.11f, 0.966f),
            // Pure white elevated cards, Settings segments, rows & Folio front sleeves
            m3SurfaceContainerLowest = Color(0xFFFFFFFF),
            // Soft Tone 95 secondary wells & backwalls
            m3SurfaceContainerLow = colorFromHsl(h, 0.10f, 0.950f),
            m3SurfaceContainer = colorFromHsl(h, 0.11f, 0.942f),
            // Bright airy Tone 96 floating bottom dock & elevated sheets
            m3SurfaceContainerHigh = colorFromHsl(h, 0.12f, 0.958f),
            m3SurfaceContainerHighest = colorFromHsl(h, 0.13f, 0.918f),
            // Deep refined Tone 38–42 primary + pure white ink
            m3Primary = colorFromHsl(h, primarySat, primaryLightness),
            m3OnPrimary = Color(0xFFFFFFFF),
            // Calm Tone 90 pastel container + deep Tone 16–20 ink (NEVER neon)
            m3PrimaryContainer = colorFromHsl(h, 0.42f, 0.895f),
            m3OnPrimaryContainer = colorFromHsl(h, 0.58f, 0.17f),
            // Calm Tone 91 secondary container for active dock pill & chips
            m3SecondaryContainer = colorFromHsl(h, 0.28f, 0.908f),
            m3OnSecondaryContainer = colorFromHsl(h, 0.40f, 0.19f),
            // +50° hue-shifted Tone 90 tertiary container for LAST badge & Clear History pill
            m3TertiaryContainer = colorFromHsl(tertiaryHue, 0.38f, 0.902f),
            m3OnTertiaryContainer = colorFromHsl(tertiaryHue, 0.50f, 0.18f),
            m3OnSurface = colorFromHsl(h, 0.12f, 0.11f),
            m3OnSurfaceVariant = colorFromHsl(h, 0.12f, 0.34f),
            m3OutlineVariant = colorFromHsl(h, 0.12f, 0.78f)
        )
    } else {
        MaterialTonalTokens(
            // Pure OLED black in AMOLED; rich low-chroma charcoal (L≈0.068) in Dark
            m3Surface = if (isAmoled) Color.Black else colorFromHsl(h, 0.12f, 0.068f),
            m3SurfaceContainerLowest = if (isAmoled) Color.Black else colorFromHsl(h, 0.10f, 0.048f),
            // Clearly stepped card surfaces (Low L≈0.10, Container L≈0.132, High L≈0.168)
            m3SurfaceContainerLow = colorFromHsl(h, 0.14f, 0.100f),
            m3SurfaceContainer = colorFromHsl(h, 0.15f, 0.132f),
            m3SurfaceContainerHigh = colorFromHsl(h, 0.16f, 0.168f),
            m3SurfaceContainerHighest = colorFromHsl(h, 0.16f, 0.212f),
            // Tone 80 refined primary + Tone 14 ink
            m3Primary = colorFromHsl(h, 0.56f, 0.79f),
            m3OnPrimary = colorFromHsl(h, 0.60f, 0.14f),
            // Tone 28–30 deep saturated container + Tone 91 ink
            m3PrimaryContainer = colorFromHsl(h, 0.44f, 0.275f),
            m3OnPrimaryContainer = colorFromHsl(h, 0.42f, 0.91f),
            // Calm Tone 26 secondary container for active dock pill & chips
            m3SecondaryContainer = colorFromHsl(h, 0.28f, 0.260f),
            m3OnSecondaryContainer = colorFromHsl(h, 0.28f, 0.90f),
            // +50° hue-shifted Tone 28 tertiary container
            m3TertiaryContainer = colorFromHsl(tertiaryHue, 0.38f, 0.280f),
            m3OnTertiaryContainer = colorFromHsl(tertiaryHue, 0.38f, 0.91f),
            m3OnSurface = colorFromHsl(h, 0.10f, 0.92f),
            m3OnSurfaceVariant = colorFromHsl(h, 0.12f, 0.76f),
            m3OutlineVariant = colorFromHsl(h, 0.12f, 0.32f)
        )
    }
}

private fun normalizeHue(hueDeg: Float): Float {
    val mod = hueDeg % 360f
    return if (mod < 0f) mod + 360f else mod
}

private fun extractHueHsl(color: Color, fallbackHue: Float = 222f): Float {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    if (delta < 0.01f) return fallbackHue
    val rawHue = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    return normalizeHue(rawHue)
}

private fun colorFromHsl(hueDeg: Float, saturation: Float, lightness: Float): Color {
    val h = normalizeHue(hueDeg)
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

/**
 * Harmonized front-sleeve & backwall pastel pair for Material 3 Expressive Home folders.
 */
@Immutable
data class M3eFolderPastelPair(
    val frontSurface: Color,
    val backSurface: Color,
    val subtitleColor: Color
)

private val M3eFallbackPastelHues = floatArrayOf(
    212f, // soft sky
    268f, // soft lavender
    142f, // pale sage
    34f,  // warm sand
    346f  // soft blush
)

private fun hslSaturationOf(color: Color): Float {
    val maxC = maxOf(color.red, color.green, color.blue)
    val minC = minOf(color.red, color.green, color.blue)
    val delta = maxC - minC
    if (delta < 0.0001f) return 0f
    val l = (maxC + minC) * 0.5f
    val denom = (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(0.0001f)
    return (delta / denom).coerceIn(0f, 1f)
}

/**
 * Computes unmistakable yet refined artwork-adaptive pastel tints for Material 3 Expressive Home folders
 * using strict perceptual HSL clamping (zero neon glare, zero muddy darks).
 * - Light mode: front airy pastel (`L = 0.918f, S = 0.28f`), backwall (`L = 0.872f, S = 0.30f`), subtitle (`L = 0.37f, S = 0.26f`).
 * - Dark & AMOLED: front calm tonal surface (`L = 0.178f, S = 0.28f`), backwall (`L = 0.120f, S = 0.26f`), subtitle (`L = 0.79f, S = 0.26f`).
 * When [seedColor] is null or monochrome (`S < 0.08`) and [fallbackKey] is provided, deterministically
 * cycles through a curated 5-tone M3E pastel palette (sky, lavender, sage, sand, blush).
 */
fun resolveM3eFolderPastelPair(
    seedColor: Color?,
    onyxTheme: OnyxThemeState,
    fallbackKey: String? = null
): M3eFolderPastelPair {
    val isLight = onyxTheme.isLightTheme
    val fallback = M3eFolderPastelPair(
        frontSurface = if (isLight) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainerHigh,
        backSurface = onyxTheme.m3SurfaceContainer,
        subtitleColor = onyxTheme.m3OnSurfaceVariant
    )
    val hasChromaticSeed = seedColor != null && hslSaturationOf(seedColor) >= 0.08f
    val hue = when {
        hasChromaticSeed -> extractHueHsl(seedColor!!, fallbackHue = 212f)
        !fallbackKey.isNullOrBlank() -> {
            val idx = ((fallbackKey.hashCode() and 0x7FFFFFFF) % M3eFallbackPastelHues.size)
            M3eFallbackPastelHues[idx]
        }
        else -> return fallback
    }
    return if (isLight) {
        M3eFolderPastelPair(
            frontSurface = colorFromHsl(hue, 0.28f, 0.918f),
            backSurface = colorFromHsl(hue, 0.30f, 0.872f),
            subtitleColor = colorFromHsl(hue, 0.26f, 0.37f)
        )
    } else {
        M3eFolderPastelPair(
            frontSurface = colorFromHsl(hue, 0.28f, 0.178f),
            backSurface = colorFromHsl(hue, 0.26f, 0.120f),
            subtitleColor = colorFromHsl(hue, 0.26f, 0.79f)
        )
    }
}

/**
 * Computes a perceptually clamped Material 3 Expressive FAB primary/onPrimary pair harmonized
 * to the last-played video's cached thumbnail hue:
 * - Light mode: deep refined Tone 38–42 (`L = 0.37f..0.40f, S = 0.58f`) + pure white Play icon.
 * - Dark & AMOLED: luminous refined Tone 78–82 (`L = 0.80f, S = 0.54f`) + deep Tone 14 Play icon.
 * When [seedColor] is null or monochrome (`S < 0.08`), falls back cleanly to standard `m3Primary`/`m3OnPrimary`.
 */
fun resolveM3eAdaptiveFabColors(
    seedColor: Color?,
    onyxTheme: OnyxThemeState
): Pair<Color, Color> {
    if (seedColor == null || hslSaturationOf(seedColor) < 0.08f) {
        return onyxTheme.m3Primary to onyxTheme.m3OnPrimary
    }
    val hue = extractHueHsl(seedColor, fallbackHue = 222f)
    return if (onyxTheme.isLightTheme) {
        val needsDeeperPrimary = hue in 38f..195f
        val lightness = if (needsDeeperPrimary) 0.37f else 0.40f
        colorFromHsl(hue, 0.58f, lightness) to Color(0xFFFFFFFF)
    } else {
        colorFromHsl(hue, 0.54f, 0.80f) to colorFromHsl(hue, 0.56f, 0.14f)
    }
}

/**
 * Pure Kotlin RGB <-> HSV transform for Dynamic Cinema mode adaptation (AMOLED / Dark / Light)
 * without requiring Android framework Color dependencies in unit tests.
 */
private fun clampColorHsv(
    color: Color,
    minSat: Float,
    maxSat: Float,
    minVal: Float,
    maxVal: Float
): Color {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC

    val hue = when {
        delta < 0.0001f -> 215f // Neutral cinema slate-blue fallback for grayscale thumbnails
        maxC == r -> 60f * (((g - b) / delta) % 6f)
        maxC == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }

    val rawSat = if (maxC < 0.0001f) 0f else delta / maxC
    val s = rawSat.coerceIn(minSat, maxSat)
    val v = maxC.coerceIn(minVal, maxVal)

    val c = v * s
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

fun buildAppThemePalette(
    theme: AppUiTheme,
    dynamicCinemaTopColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB)
): AppThemePalette = resolveAppThemePalette(
    mode = AppBaseThemeMode.AMOLED,
    theme = theme,
    dynamicCinemaTopColor = dynamicCinemaTopColor
)

fun resolveAppThemePalette(
    mode: AppBaseThemeMode,
    theme: AppUiTheme,
    dynamicCinemaTopColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB),
    materialTonalTokens: MaterialTonalTokens? = null
): AppThemePalette {
    if (theme == AppUiTheme.MATERIAL_EXPRESSIVE) {
        val m3 = materialTonalTokens ?: resolveMaterialTonalTokens(context = null, mode = mode)
        val isLight = mode == AppBaseThemeMode.LIGHT
        val isAmoled = mode == AppBaseThemeMode.AMOLED
        val canvas = if (isAmoled) Color.Black else m3.m3Surface
        return AppThemePalette(
            canvasGradientTop = canvas,
            canvasGradientMid = canvas,
            canvasGradientLower = canvas,
            canvasGradientBottom = canvas,
            canvasStops = listOf(
                0.00f to canvas,
                0.50f to canvas,
                1.00f to canvas
            ),
            surfaceCard = when {
                isLight -> m3.m3SurfaceContainerLowest
                isAmoled -> m3.m3SurfaceContainerLow
                else -> m3.m3SurfaceContainer
            },
            surfaceElevated = m3.m3SurfaceContainerHigh,
            modalSurface = when {
                isLight -> m3.m3SurfaceContainerLow
                isAmoled -> m3.m3SurfaceContainerHigh
                else -> m3.m3SurfaceContainer
            },
            surfaceBorder = Color.Transparent,
            borderWidthDp = 0f,
            dockBorderColor = if (isAmoled) m3.m3OutlineVariant.copy(alpha = 0.20f) else Color.Transparent,
            dockBorderWidthDp = if (isAmoled) 1.0f else 0f,
            badgeFill = m3.m3SecondaryContainer,
            badgeBorder = Color.Transparent,
            badgeBorderWidthDp = 0f,
            dockActivePill = m3.m3SecondaryContainer,
            dockActivePillBorder = Color.Transparent,
            primaryText = m3.m3OnSurface,
            secondaryText = m3.m3OnSurfaceVariant,
            themeAmbientTint = m3.m3Primary,
            isWireframe = false,
            isLightPalette = isLight,
            isGlassTheme = false,
            isMaterialExpressive = true
        )
    }
    return when (mode) {
        AppBaseThemeMode.AMOLED -> buildAmoledPalette(theme, dynamicCinemaTopColor)
        AppBaseThemeMode.DARK -> buildDarkPalette(theme, dynamicCinemaTopColor)
        AppBaseThemeMode.LIGHT -> buildLightPalette(theme, dynamicCinemaTopColor)
    }
}

private fun buildAmoledPalette(
    theme: AppUiTheme,
    dynamicCinemaTopColor: Color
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
            surfaceCard = Color(0xFF0E1015),
            surfaceElevated = Color(0xFF13161D),
            modalSurface = Color(0xFF13161D),
            surfaceBorder = Color(0x1EFFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x1EFFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF1B1E26),
            badgeBorder = Color(0x2EFFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF222630),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFF9AA0AE),
            themeAmbientTint = Color(0xFF1A1D24),
            isWireframe = false,
            isLightPalette = false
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
            surfaceCard = Color(0xCC111316),
            surfaceElevated = Color(0xE815171B),
            modalSurface = Color(0xF515171B),
            surfaceBorder = Color(0x26FFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x26FFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xCC202328),
            badgeBorder = Color(0x2EFFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF292C32),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA0A5AE),
            themeAmbientTint = Color(0xFF25282D),
            isWireframe = false,
            isLightPalette = false
        )

        AppUiTheme.DYNAMIC_CINEMA -> {
            val safeTop = dynamicCinemaTopColor.copy(alpha = 1f)
            val darkenedMid = lerp(safeTop, Color(0xFF050506), 0.52f)
            val cardTint = lerp(Color(0xFF0E1015), safeTop, 0.16f)
            val dockBase = lerp(Color(0xFF13161D), safeTop, 0.18f)
            val dockPill = lerp(Color(0xFF222731), safeTop, 0.24f)
            val badgeTint = lerp(Color(0xFF1A1D26), safeTop, 0.18f)
            val ambientTint = clampColorHsv(safeTop, minSat = 0.22f, maxSat = 0.45f, minVal = 0.22f, maxVal = 0.34f)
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
                primaryText = Color(0xFFFFFFFF),
                secondaryText = Color(0xFFA2A8B5),
                themeAmbientTint = ambientTint,
                isWireframe = false,
                isLightPalette = false
            )
        }

        AppUiTheme.CARBON_SLATE -> AppThemePalette(
            canvasGradientTop = Color(0xFF181C24),
            canvasGradientMid = Color(0xFF0E1117),
            canvasGradientLower = Color(0xFF050609),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF181C24),
                0.34f to Color(0xFF0E1117),
                0.66f to Color(0xFF050609),
                0.86f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0xFF10131A),
            surfaceElevated = Color(0xFF151922),
            modalSurface = Color(0xFF151922),
            surfaceBorder = Color(0x26FFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x26FFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF1C212D),
            badgeBorder = Color(0x30FFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF252B39),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA2AAB8),
            themeAmbientTint = Color(0xFF252E3F),
            isWireframe = false,
            isLightPalette = false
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
            surfaceCard = Color(0xD90D131F),
            surfaceElevated = Color(0xEB101826),
            modalSurface = Color(0xF7101826),
            surfaceBorder = Color(0x299BB8EB),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x299BB8EB),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xD9152136),
            badgeBorder = Color(0x389BB8EB),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF1C2940),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFF9EB0CC),
            themeAmbientTint = Color(0xFF1B3C72),
            isWireframe = false,
            isLightPalette = false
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
            surfaceCard = Color(0xD914100D),
            surfaceElevated = Color(0xEB181410),
            modalSurface = Color(0xF7181410),
            surfaceBorder = Color(0x2AE6CEAE),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x2AE6CEAE),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xD9221A14),
            badgeBorder = Color(0x38E6CEAE),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF2C231B),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFB5A99B),
            themeAmbientTint = Color(0xFF4F341E),
            isWireframe = false,
            isLightPalette = false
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
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA8ADB8),
            themeAmbientTint = Color(0xFF1A1D24),
            isWireframe = true,
            isLightPalette = false
        )

        AppUiTheme.PURE_GLASS -> AppThemePalette(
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
            surfaceCard = Color(0x1F0A0E16),
            surfaceElevated = Color(0x1A000000),
            modalSurface = Color(0xCC090C12),
            surfaceBorder = Color(0x66FFFFFF),
            borderWidthDp = 1.15f,
            dockBorderColor = Color(0x8AFFFFFF),
            dockBorderWidthDp = 1.25f,
            badgeFill = Color(0x5210141E),
            badgeBorder = Color(0x52FFFFFF),
            badgeBorderWidthDp = 0.85f,
            dockActivePill = Color(0x24FFFFFF),
            dockActivePillBorder = Color(0x6BFFFFFF),
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFB3BDD0),
            themeAmbientTint = Color(0xFF1D2638),
            isWireframe = false,
            isLightPalette = false,
            isGlassTheme = true
        )
        AppUiTheme.MATERIAL_EXPRESSIVE -> error("Handled in resolveAppThemePalette")
        AppUiTheme.AUREOLE -> AppThemePalette(
            canvasGradientTop = Color(0xFF000000),
            canvasGradientMid = Color(0xFF000000),
            canvasGradientLower = Color(0xFF000000),
            canvasGradientBottom = Color(0xFF000000),
            canvasStops = listOf(
                0.00f to Color(0xFF000000),
                0.50f to Color(0xFF000000),
                1.00f to Color(0xFF000000)
            ),
            surfaceCard = Color(0xFF161A24),
            surfaceElevated = Color(0xFF1D2230),
            modalSurface = Color(0xFF1D2230),
            surfaceBorder = Color(0xFF2E3446),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x42DDB668),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF252B3B),
            badgeBorder = Color(0x38DDB668),
            badgeBorderWidthDp = 0.85f,
            dockActivePill = Color(0xFF252B3B),
            dockActivePillBorder = Color(0x42DDB668),
            primaryText = Color(0xFFEFECE4),
            secondaryText = Color(0xFF9BA4B5),
            themeAmbientTint = Color(0xFF8EC5E2),
            isWireframe = false,
            isLightPalette = false
        )
    }
}

private fun buildDarkPalette(
    theme: AppUiTheme,
    dynamicCinemaTopColor: Color
): AppThemePalette {
    return when (theme) {
        AppUiTheme.PURE_ONYX -> AppThemePalette(
            canvasGradientTop = Color(0xFF13151B),
            canvasGradientMid = Color(0xFF12141A),
            canvasGradientLower = Color(0xFF111318),
            canvasGradientBottom = Color(0xFF101217),
            canvasStops = listOf(
                0.00f to Color(0xFF13151B),
                0.45f to Color(0xFF12141A),
                1.00f to Color(0xFF101217)
            ),
            surfaceCard = Color(0xFF1C1F28),
            surfaceElevated = Color(0xFF222631),
            modalSurface = Color(0xFF222631),
            surfaceBorder = Color(0x28FFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x2BFFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF282D3A),
            badgeBorder = Color(0x33FFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF2E3444),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA5ACB9),
            themeAmbientTint = Color(0xFF232732),
            isWireframe = false,
            isLightPalette = false
        )

        AppUiTheme.SMOKED_HORIZON -> AppThemePalette(
            canvasGradientTop = Color(0xFF2D3136),
            canvasGradientMid = Color(0xFF212429),
            canvasGradientLower = Color(0xFF191B20),
            canvasGradientBottom = Color(0xFF15171B),
            canvasStops = listOf(
                0.00f to Color(0xFF2D3136),
                0.34f to Color(0xFF212429),
                0.68f to Color(0xFF191B20),
                1.00f to Color(0xFF15171B)
            ),
            surfaceCard = Color(0xFF1F2227),
            surfaceElevated = Color(0xFF252930),
            modalSurface = Color(0xFF252930),
            surfaceBorder = Color(0x2BFFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x2EFFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF2B2F37),
            badgeBorder = Color(0x33FFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF333842),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA8ADB7),
            themeAmbientTint = Color(0xFF363B44),
            isWireframe = false,
            isLightPalette = false
        )

        AppUiTheme.DYNAMIC_CINEMA -> {
            val darkTop = clampColorHsv(
                color = dynamicCinemaTopColor,
                minSat = 0.20f,
                maxSat = 0.42f,
                minVal = 0.22f,
                maxVal = 0.28f
            )
            val darkBottom = lerp(Color(0xFF14161C), darkTop, 0.10f)
            val darkMid = lerp(darkTop, darkBottom, 0.48f)
            val darkLower = lerp(darkTop, darkBottom, 0.80f)
            val cardTint = lerp(Color(0xFF1C2029), darkTop, 0.18f)
            val dockTint = lerp(Color(0xFF222733), darkTop, 0.20f)
            val dockPill = lerp(Color(0xFF2E3443), darkTop, 0.25f)
            val badgeTint = lerp(Color(0xFF272C38), darkTop, 0.20f)
            AppThemePalette(
                canvasGradientTop = darkTop,
                canvasGradientMid = darkMid,
                canvasGradientLower = darkLower,
                canvasGradientBottom = darkBottom,
                canvasStops = listOf(
                    0.00f to darkTop,
                    0.36f to darkMid,
                    0.70f to darkLower,
                    1.00f to darkBottom
                ),
                surfaceCard = cardTint,
                surfaceElevated = dockTint,
                modalSurface = dockTint,
                surfaceBorder = Color(0x2CFFFFFF),
                borderWidthDp = 1.0f,
                dockBorderColor = Color(0x30FFFFFF),
                dockBorderWidthDp = 1.0f,
                badgeFill = badgeTint,
                badgeBorder = Color(0x34FFFFFF),
                badgeBorderWidthDp = 0.8f,
                dockActivePill = dockPill,
                dockActivePillBorder = Color.Transparent,
                primaryText = Color(0xFFFFFFFF),
                secondaryText = Color(0xFFA7AEBC),
                themeAmbientTint = darkTop,
                isWireframe = false,
                isLightPalette = false
            )
        }

        AppUiTheme.CARBON_SLATE -> AppThemePalette(
            canvasGradientTop = Color(0xFF202530),
            canvasGradientMid = Color(0xFF1C202B),
            canvasGradientLower = Color(0xFF191D27),
            canvasGradientBottom = Color(0xFF171B24),
            canvasStops = listOf(
                0.00f to Color(0xFF202530),
                0.42f to Color(0xFF1C202B),
                0.76f to Color(0xFF191D27),
                1.00f to Color(0xFF171B24)
            ),
            surfaceCard = Color(0xFF242A36),
            surfaceElevated = Color(0xFF2A3140),
            modalSurface = Color(0xFF2A3140),
            surfaceBorder = Color(0x2EFFFFFF),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x30FFFFFF),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF303849),
            badgeBorder = Color(0x36FFFFFF),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF374054),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA9B2C2),
            themeAmbientTint = Color(0xFF313D52),
            isWireframe = false,
            isLightPalette = false
        )

        AppUiTheme.MIDNIGHT_OBSIDIAN -> AppThemePalette(
            canvasGradientTop = Color(0xFF142544),
            canvasGradientMid = Color(0xFF111E37),
            canvasGradientLower = Color(0xFF0F192E),
            canvasGradientBottom = Color(0xFF0E1626),
            canvasStops = listOf(
                0.00f to Color(0xFF142544),
                0.38f to Color(0xFF111E37),
                0.72f to Color(0xFF0F192E),
                1.00f to Color(0xFF0E1626)
            ),
            surfaceCard = Color(0xFF172236),
            surfaceElevated = Color(0xFF1C2942),
            modalSurface = Color(0xFF1C2942),
            surfaceBorder = Color(0x339BB8EB),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x389BB8EB),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF21314F),
            badgeBorder = Color(0x409BB8EB),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF27395C),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFA4B6D3),
            themeAmbientTint = Color(0xFF244D8F),
            isWireframe = false,
            isLightPalette = false
        )

        AppUiTheme.TUNGSTEN_NOIR -> AppThemePalette(
            canvasGradientTop = Color(0xFF2E2116),
            canvasGradientMid = Color(0xFF241A12),
            canvasGradientLower = Color(0xFF1C1610),
            canvasGradientBottom = Color(0xFF18130F),
            canvasStops = listOf(
                0.00f to Color(0xFF2E2116),
                0.38f to Color(0xFF241A12),
                0.72f to Color(0xFF1C1610),
                1.00f to Color(0xFF18130F)
            ),
            surfaceCard = Color(0xFF241D18),
            surfaceElevated = Color(0xFF2B231D),
            modalSurface = Color(0xFF2B231D),
            surfaceBorder = Color(0x33E6CEAE),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x38E6CEAE),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF332922),
            badgeBorder = Color(0x40E6CEAE),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFF3B2F26),
            dockActivePillBorder = Color.Transparent,
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFBCB0A3),
            themeAmbientTint = Color(0xFF5D3E25),
            isWireframe = false,
            isLightPalette = false
        )

        AppUiTheme.OBSIDIAN_WIREFRAME -> AppThemePalette(
            canvasGradientTop = Color(0xFF14161C),
            canvasGradientMid = Color(0xFF14161C),
            canvasGradientLower = Color(0xFF14161C),
            canvasGradientBottom = Color(0xFF14161C),
            canvasStops = listOf(
                0.00f to Color(0xFF14161C),
                0.50f to Color(0xFF14161C),
                1.00f to Color(0xFF14161C)
            ),
            surfaceCard = Color.Transparent,
            surfaceElevated = Color(0xEB1A1D25),
            modalSurface = Color(0xF71A1D25),
            surfaceBorder = Color(0x55FFFFFF),
            borderWidthDp = 1.1f,
            dockBorderColor = Color(0x6EFFFFFF),
            dockBorderWidthDp = 1.2f,
            badgeFill = Color.Transparent,
            badgeBorder = Color(0xB3FFFFFF),
            badgeBorderWidthDp = 1.1f,
            dockActivePill = Color.Transparent,
            dockActivePillBorder = Color(0xB3FFFFFF),
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFB0B6C2),
            themeAmbientTint = Color(0xFF242833),
            isWireframe = true,
            isLightPalette = false
        )

        AppUiTheme.PURE_GLASS -> AppThemePalette(
            canvasGradientTop = Color(0xFF0A0D14),
            canvasGradientMid = Color(0xFF0D121D),
            canvasGradientLower = Color(0xFF0F1522),
            canvasGradientBottom = Color(0xFF121824),
            canvasStops = listOf(
                0.00f to Color(0xFF0A0D14),
                0.34f to Color(0xFF0D121D),
                0.68f to Color(0xFF0F1522),
                1.00f to Color(0xFF121824)
            ),
            surfaceCard = Color(0x1F0C121D),
            surfaceElevated = Color(0x1A000000),
            modalSurface = Color(0xC70E1420),
            surfaceBorder = Color(0x66FFFFFF),
            borderWidthDp = 1.15f,
            dockBorderColor = Color(0x8AFFFFFF),
            dockBorderWidthDp = 1.25f,
            badgeFill = Color(0x4D141C2B),
            badgeBorder = Color(0x52FFFFFF),
            badgeBorderWidthDp = 0.85f,
            dockActivePill = Color(0x24FFFFFF),
            dockActivePillBorder = Color(0x6BFFFFFF),
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFBCC7DB),
            themeAmbientTint = Color(0xFF283754),
            isWireframe = false,
            isLightPalette = false,
            isGlassTheme = true
        )
        AppUiTheme.MATERIAL_EXPRESSIVE -> error("Handled in resolveAppThemePalette")
        AppUiTheme.AUREOLE -> AppThemePalette(
            canvasGradientTop = Color(0xFF141720),
            canvasGradientMid = Color(0xFF141720),
            canvasGradientLower = Color(0xFF141720),
            canvasGradientBottom = Color(0xFF141720),
            canvasStops = listOf(
                0.00f to Color(0xFF141720),
                0.50f to Color(0xFF141720),
                1.00f to Color(0xFF141720)
            ),
            surfaceCard = Color(0xFF1D212D),
            surfaceElevated = Color(0xFF252B3B),
            modalSurface = Color(0xFF252B3B),
            surfaceBorder = Color(0xFF2E3446),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0x42DDB668),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFF252B3B),
            badgeBorder = Color(0x38DDB668),
            badgeBorderWidthDp = 0.85f,
            dockActivePill = Color(0xFF252B3B),
            dockActivePillBorder = Color(0x42DDB668),
            primaryText = Color(0xFFEFECE4),
            secondaryText = Color(0xFF9BA4B5),
            themeAmbientTint = Color(0xFF8EC5E2),
            isWireframe = false,
            isLightPalette = false
        )
    }
}

private fun buildLightPalette(
    theme: AppUiTheme,
    dynamicCinemaTopColor: Color
): AppThemePalette {
    val lightPrimaryInk = Color(0xFF111318)
    val lightSecondaryInk = Color(0xFF555C6B)
    return when (theme) {
        AppUiTheme.PURE_ONYX -> AppThemePalette(
            canvasGradientTop = Color(0xFFF4F5F8),
            canvasGradientMid = Color(0xFFF4F5F8),
            canvasGradientLower = Color(0xFFF4F5F8),
            canvasGradientBottom = Color(0xFFF4F5F8),
            canvasStops = listOf(
                0.00f to Color(0xFFF4F5F8),
                0.50f to Color(0xFFF4F5F8),
                1.00f to Color(0xFFF4F5F8)
            ),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFF8F9FC),
            modalSurface = Color(0xFFFFFFFF),
            surfaceBorder = Color(0xFFE2E5EC),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0xFFDCE0E8),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFFECEDF2),
            badgeBorder = Color(0xFFDCE0E8),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFFECEDF2),
            dockActivePillBorder = Color.Transparent,
            primaryText = lightPrimaryInk,
            secondaryText = lightSecondaryInk,
            themeAmbientTint = Color(0xFFDCE0EA),
            isWireframe = false,
            isLightPalette = true
        )

        AppUiTheme.SMOKED_HORIZON -> AppThemePalette(
            canvasGradientTop = Color(0xFFD8DDE6),
            canvasGradientMid = Color(0xFFEBEEF3),
            canvasGradientLower = Color(0xFFF2F4F8),
            canvasGradientBottom = Color(0xFFF5F6F9),
            canvasStops = listOf(
                0.00f to Color(0xFFD8DDE6),
                0.35f to Color(0xFFEBEEF3),
                0.70f to Color(0xFFF2F4F8),
                1.00f to Color(0xFFF5F6F9)
            ),
            surfaceCard = Color(0xEBFFFFFF),
            surfaceElevated = Color(0xF5F6F7FA),
            modalSurface = Color(0xFFFFFFFF),
            surfaceBorder = Color(0xFFD3D9E3),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0xFFCBD2DE),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFFE8ECF2),
            badgeBorder = Color(0xFFCFD6E2),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFFE5E9F0),
            dockActivePillBorder = Color.Transparent,
            primaryText = lightPrimaryInk,
            secondaryText = lightSecondaryInk,
            themeAmbientTint = Color(0xFFBEC6D4),
            isWireframe = false,
            isLightPalette = true
        )

        AppUiTheme.DYNAMIC_CINEMA -> {
            val pastelTop = clampColorHsv(
                color = dynamicCinemaTopColor,
                minSat = 0.12f,
                maxSat = 0.24f,
                minVal = 0.89f,
                maxVal = 0.95f
            )
            val pastelBorderHue = clampColorHsv(
                color = dynamicCinemaTopColor,
                minSat = 0.18f,
                maxSat = 0.30f,
                minVal = 0.78f,
                maxVal = 0.86f
            )
            val pastelAmbient = clampColorHsv(
                color = dynamicCinemaTopColor,
                minSat = 0.24f,
                maxSat = 0.38f,
                minVal = 0.76f,
                maxVal = 0.88f
            )
            val lightBottom = Color(0xFFF5F6FA)
            val lightMid = lerp(pastelTop, lightBottom, 0.50f)
            val lightLower = lerp(pastelTop, lightBottom, 0.82f)
            val tintedBorder = lerp(Color(0xFFDDE1EA), pastelBorderHue, 0.48f)
            AppThemePalette(
                canvasGradientTop = pastelTop,
                canvasGradientMid = lightMid,
                canvasGradientLower = lightLower,
                canvasGradientBottom = lightBottom,
                canvasStops = listOf(
                    0.00f to pastelTop,
                    0.36f to lightMid,
                    0.70f to lightLower,
                    1.00f to lightBottom
                ),
                surfaceCard = Color(0xFFFFFFFF),
                surfaceElevated = lerp(Color(0xFFF6F7FB), pastelTop, 0.36f),
                modalSurface = Color(0xFFFFFFFF),
                surfaceBorder = tintedBorder,
                borderWidthDp = 1.0f,
                dockBorderColor = lerp(Color(0xFFD2D8E4), pastelBorderHue, 0.54f),
                dockBorderWidthDp = 1.0f,
                badgeFill = lerp(Color(0xFFECEFF5), pastelTop, 0.45f),
                badgeBorder = tintedBorder,
                badgeBorderWidthDp = 0.8f,
                dockActivePill = lerp(Color(0xFFE7EAF2), pastelTop, 0.55f),
                dockActivePillBorder = Color.Transparent,
                primaryText = lightPrimaryInk,
                secondaryText = lightSecondaryInk,
                themeAmbientTint = pastelAmbient,
                isWireframe = false,
                isLightPalette = true
            )
        }

        AppUiTheme.CARBON_SLATE -> AppThemePalette(
            canvasGradientTop = Color(0xFFE2E6EE),
            canvasGradientMid = Color(0xFFE7EBF2),
            canvasGradientLower = Color(0xFFEAEEF4),
            canvasGradientBottom = Color(0xFFECEFF5),
            canvasStops = listOf(
                0.00f to Color(0xFFE2E6EE),
                0.45f to Color(0xFFE7EBF2),
                1.00f to Color(0xFFECEFF5)
            ),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFE6EAF2),
            modalSurface = Color(0xFFFFFFFF),
            surfaceBorder = Color(0xFFCFD6E3),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0xFFC2CBD9),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFFE1E6F0),
            badgeBorder = Color(0xFFC6CFE0),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFFDCE2ED),
            dockActivePillBorder = Color.Transparent,
            primaryText = lightPrimaryInk,
            secondaryText = lightSecondaryInk,
            themeAmbientTint = Color(0xFFB3BFD4),
            isWireframe = false,
            isLightPalette = true
        )

        AppUiTheme.MIDNIGHT_OBSIDIAN -> AppThemePalette(
            canvasGradientTop = Color(0xFFD6E4F8),
            canvasGradientMid = Color(0xFFEBF2FC),
            canvasGradientLower = Color(0xFFF2F6FC),
            canvasGradientBottom = Color(0xFFF5F8FC),
            canvasStops = listOf(
                0.00f to Color(0xFFD6E4F8),
                0.38f to Color(0xFFEBF2FC),
                0.72f to Color(0xFFF2F6FC),
                1.00f to Color(0xFFF5F8FC)
            ),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEAF1FB),
            modalSurface = Color(0xFFFFFFFF),
            surfaceBorder = Color(0xFFC8D9F2),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0xFFB8CFEA),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFFE4EEFA),
            badgeBorder = Color(0xFFBDD3F0),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFFDCE8F8),
            dockActivePillBorder = Color.Transparent,
            primaryText = lightPrimaryInk,
            secondaryText = lightSecondaryInk,
            themeAmbientTint = Color(0xFF8DB5EB),
            isWireframe = false,
            isLightPalette = true
        )

        AppUiTheme.TUNGSTEN_NOIR -> AppThemePalette(
            canvasGradientTop = Color(0xFFEFE4D6),
            canvasGradientMid = Color(0xFFF7F1E9),
            canvasGradientLower = Color(0xFFF9F5EF),
            canvasGradientBottom = Color(0xFFFAF8F4),
            canvasStops = listOf(
                0.00f to Color(0xFFEFE4D6),
                0.38f to Color(0xFFF7F1E9),
                0.72f to Color(0xFFF9F5EF),
                1.00f to Color(0xFFFAF8F4)
            ),
            surfaceCard = Color(0xFFFFFDF9),
            surfaceElevated = Color(0xFFF4ECE2),
            modalSurface = Color(0xFFFFFDF9),
            surfaceBorder = Color(0xFFE4D8C8),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0xFFDACAB6),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFFF2E8DC),
            badgeBorder = Color(0xFFDFD0BE),
            badgeBorderWidthDp = 0.8f,
            dockActivePill = Color(0xFFECE1D3),
            dockActivePillBorder = Color.Transparent,
            primaryText = lightPrimaryInk,
            secondaryText = lightSecondaryInk,
            themeAmbientTint = Color(0xFFD7B58F),
            isWireframe = false,
            isLightPalette = true
        )

        AppUiTheme.OBSIDIAN_WIREFRAME -> AppThemePalette(
            canvasGradientTop = Color(0xFFFFFFFF),
            canvasGradientMid = Color(0xFFFFFFFF),
            canvasGradientLower = Color(0xFFFFFFFF),
            canvasGradientBottom = Color(0xFFFFFFFF),
            canvasStops = listOf(
                0.00f to Color(0xFFFFFFFF),
                0.50f to Color(0xFFFFFFFF),
                1.00f to Color(0xFFFFFFFF)
            ),
            surfaceCard = Color.Transparent,
            surfaceElevated = Color(0xFFFFFFFF),
            modalSurface = Color(0xFFFFFFFF),
            surfaceBorder = Color(0x55111318),
            borderWidthDp = 1.1f,
            dockBorderColor = Color(0x66111318),
            dockBorderWidthDp = 1.2f,
            badgeFill = Color.Transparent,
            badgeBorder = Color(0x88111318),
            badgeBorderWidthDp = 1.1f,
            dockActivePill = Color.Transparent,
            dockActivePillBorder = Color(0x99111318),
            primaryText = lightPrimaryInk,
            secondaryText = lightSecondaryInk,
            themeAmbientTint = Color(0xFFD6DBE4),
            isWireframe = true,
            isLightPalette = true
        )

        AppUiTheme.PURE_GLASS -> AppThemePalette(
            canvasGradientTop = Color(0xFFE6EEF9),
            canvasGradientMid = Color(0xFFDCE6F6),
            canvasGradientLower = Color(0xFFE8EBF8),
            canvasGradientBottom = Color(0xFFEFF2FA),
            canvasStops = listOf(
                0.00f to Color(0xFFE6EEF9),
                0.35f to Color(0xFFDCE6F6),
                0.70f to Color(0xFFE8EBF8),
                1.00f to Color(0xFFEFF2FA)
            ),
            surfaceCard = Color(0x42FFFFFF),
            surfaceElevated = Color(0x47FFFFFF),
            modalSurface = Color(0xCCFFFFFF),
            surfaceBorder = Color(0xDBFFFFFF),
            borderWidthDp = 1.15f,
            dockBorderColor = Color(0xDBFFFFFF),
            dockBorderWidthDp = 1.25f,
            badgeFill = Color(0x66FFFFFF),
            badgeBorder = Color(0x220F172A),
            badgeBorderWidthDp = 0.85f,
            dockActivePill = Color(0x7AFFFFFF),
            dockActivePillBorder = Color(0xD9FFFFFF),
            primaryText = Color(0xFF111318),
            secondaryText = Color(0xFF475166),
            themeAmbientTint = Color(0xFFAEC3E8),
            isWireframe = false,
            isLightPalette = true,
            isGlassTheme = true
        )
        AppUiTheme.MATERIAL_EXPRESSIVE -> error("Handled in resolveAppThemePalette")
        AppUiTheme.AUREOLE -> AppThemePalette(
            canvasGradientTop = Color(0xFFF5F1E8),
            canvasGradientMid = Color(0xFFF5F1E8),
            canvasGradientLower = Color(0xFFF5F1E8),
            canvasGradientBottom = Color(0xFFF5F1E8),
            canvasStops = listOf(
                0.00f to Color(0xFFF5F1E8),
                0.50f to Color(0xFFF5F1E8),
                1.00f to Color(0xFFF5F1E8)
            ),
            surfaceCard = Color(0xFFFBF9F4),
            surfaceElevated = Color(0xFFEAEFF3),
            modalSurface = Color(0xFFFBF9F4),
            surfaceBorder = Color(0xFFDFD4BE),
            borderWidthDp = 1.0f,
            dockBorderColor = Color(0xFFDFD4BE),
            dockBorderWidthDp = 1.0f,
            badgeFill = Color(0xFFEAEFF3),
            badgeBorder = Color(0xFFDFD4BE),
            badgeBorderWidthDp = 0.85f,
            dockActivePill = Color(0xFFEAEFF3),
            dockActivePillBorder = Color(0x55C49A45),
            primaryText = Color(0xFF2A2D36),
            secondaryText = Color(0xFF636973),
            themeAmbientTint = Color(0xFF79B4D2),
            isWireframe = false,
            isLightPalette = true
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
    val appThemePalette: AppThemePalette = resolveAppThemePalette(AppBaseThemeMode.AMOLED, AppUiTheme.PURE_ONYX),
    val canvasBackgroundBrush: Brush = DefaultPureOnyxBrush,
    val baseThemeMode: AppBaseThemeMode = AppBaseThemeMode.AMOLED,
    val isLightTheme: Boolean = false,
    val backgroundCanvasColor: Color = Color(0xFF000000),
    val accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    val playerControlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    val playerSliderTheme: PlayerSliderTheme = PlayerSliderTheme.DEFAULT,
    val accentColor: Color = Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor),
    val cinemaSafeAccent: Color = Color.White,
    val onAccentColor: Color = Color(0xFF000000),
    val glassStyle: HudGlassStyle = HudGlassStyle.DEEP_OBSIDIAN,
    val glassSurfaceColor: Color = Color(0xFF0E1015),
    val glassElevatedColor: Color = Color(0xFF13161D),
    val modalSurfaceColor: Color = Color(0xFF13161D),
    val borderGlowIntensity: Float = 0.35f,
    val glassBorderWidth: Dp = 1.0.dp,
    val glassBorderColor: Color = Color(0x1EFFFFFF),
    val dockBorderWidth: Dp = 1.0.dp,
    val dockBorderColor: Color = Color(0x1EFFFFFF),
    val activeTabPillColor: Color = Color(0xFF222630),
    val activeTabPillBorderColor: Color = Color.Transparent,
    val badgeFillColor: Color = Color(0xFF1B1E26),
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
    val showFloatingResumeMiniBar: Boolean = true,
    val dynamicCinemaAmbientColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB),
    val enableBackdropBlur: Boolean = true,
    val enableNavBarAnimations: Boolean = true,
    val enableFolderEffects: Boolean = true,
    val isMaterialExpressive: Boolean = false,
    val m3Surface: Color = Color(0xFF000000),
    val m3SurfaceContainerLowest: Color = Color(0xFF000000),
    val m3SurfaceContainerLow: Color = Color(0xFF111318),
    val m3SurfaceContainer: Color = Color(0xFF181B22),
    val m3SurfaceContainerHigh: Color = Color(0xFF222630),
    val m3SurfaceContainerHighest: Color = Color(0xFF2B303B),
    val m3Primary: Color = Color(0xFFB3C5FF),
    val m3OnPrimary: Color = Color(0xFF102A6B),
    val m3PrimaryContainer: Color = Color(0xFF2B438A),
    val m3OnPrimaryContainer: Color = Color(0xFFDBE2FF),
    val m3SecondaryContainer: Color = Color(0xFF36415B),
    val m3OnSecondaryContainer: Color = Color(0xFFDCE2F9),
    val m3TertiaryContainer: Color = Color(0xFF563B54),
    val m3OnTertiaryContainer: Color = Color(0xFFFFD6F9),
    val m3OnSurface: Color = Color(0xFFE4E6EE),
    val m3OnSurfaceVariant: Color = Color(0xFFC0C5D4),
    val m3OutlineVariant: Color = Color(0xFF444854)
) {
    val isPureGlassActive: Boolean
        get() = !isMaterialExpressive && (appUiTheme == AppUiTheme.PURE_GLASS || glassStyle == HudGlassStyle.PURE_GLASS)

    val isMaterialTonalSurfaceActive: Boolean
        get() = isMaterialExpressive || glassStyle == HudGlassStyle.MATERIAL_TONAL

    val isStrahlGlassActive: Boolean
        get() = !isMaterialExpressive && glassStyle == HudGlassStyle.STRAHL_GLASS

    val isAureoleTheme: Boolean
        get() = appUiTheme == AppUiTheme.AUREOLE

    /**
     * Used inside the fullscreen video player so the cinema backdrop is ALWAYS strictly
     * #000000 pure OLED black with crisp white/cinema-safe accent controls across all 3 Modes x 7 App Themes.
     */
    fun asCinemaPlayerTheme(): OnyxThemeState {
        return copy(
            isLightTheme = false,
            backgroundCanvasColor = Color(0xFF000000),
            canvasBackgroundBrush = DefaultPureOnyxBrush,
            accentColor = cinemaSafeAccent,
            cinemaSafeAccent = cinemaSafeAccent,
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
    palette: AppThemePalette? = null,
    canvasBrush: Brush? = null,
    dynamicCinemaAmbientColor: Color = Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB),
    materialTonalTokens: MaterialTonalTokens? = null
): OnyxThemeState {
    val baseMode = settings.baseThemeMode
    val isLight = baseMode == AppBaseThemeMode.LIGHT
    val isM3Expressive = settings.appUiTheme == AppUiTheme.MATERIAL_EXPRESSIVE
    val isM3TonalSurface = isM3Expressive || settings.hudGlassStyle == HudGlassStyle.MATERIAL_TONAL
    val m3Tokens = materialTonalTokens ?: resolveMaterialTonalTokens(
        context = null,
        mode = baseMode,
        accentOption = settings.accentTheme
    )
    val rawAccent = Color(settings.accentTheme.hexColor)
    val cinemaSafeAccent = if (settings.accentTheme == AccentThemeOption.OBSIDIAN_MONOCHROME) {
        Color.White
    } else {
        rawAccent
    }

    val accent = if (isM3Expressive) {
        m3Tokens.m3Primary
    } else if (isLight) {
        when (settings.accentTheme) {
            AccentThemeOption.OBSIDIAN_MONOCHROME -> Color(0xFF111318)
            AccentThemeOption.TITANIUM_SILVER -> Color(0xFF374151)
            AccentThemeOption.CINEMA_GOLD -> Color(0xFF9A6B26)
            else -> rawAccent
        }
    } else {
        rawAccent
    }
    val onAccent = if (isM3Expressive) {
        m3Tokens.m3OnPrimary
    } else if (isLight && (settings.accentTheme == AccentThemeOption.OBSIDIAN_MONOCHROME || settings.accentTheme == AccentThemeOption.TITANIUM_SILVER)) {
        Color(0xFFFFFFFF)
    } else {
        Color(0xFF000000)
    }

    val effectivePalette = palette ?: resolveAppThemePalette(
        mode = baseMode,
        theme = settings.appUiTheme,
        dynamicCinemaTopColor = dynamicCinemaAmbientColor,
        materialTonalTokens = m3Tokens
    )
    val effectiveCanvasBrush = canvasBrush ?: Brush.verticalGradient(*effectivePalette.canvasStops.toTypedArray())
    val glow = settings.glassBorderGlowIntensity.coerceIn(0f, 1f)
    val extraGlowFactor = ((glow - 0.35f) / 0.65f).coerceIn(0f, 1f)

    val backdropBaseTint = if (isLight) {
        lerp(Color(0xFFFFFFFF), effectivePalette.themeAmbientTint, 0.14f)
    } else {
        lerp(Color(0xFF0A0D14), effectivePalette.themeAmbientTint, 0.22f)
    }
    val isPureGlassTheme = !isM3Expressive && settings.appUiTheme == AppUiTheme.PURE_GLASS
    val isPureGlass = !isM3TonalSurface && (isPureGlassTheme || settings.hudGlassStyle == HudGlassStyle.PURE_GLASS)
    val isStrahlGlass = !isM3TonalSurface && settings.hudGlassStyle == HudGlassStyle.STRAHL_GLASS
    val surfaceColor = when {
        isM3TonalSurface -> when {
            isLight -> m3Tokens.m3SurfaceContainerLowest
            baseMode == AppBaseThemeMode.AMOLED -> m3Tokens.m3SurfaceContainerLow
            else -> m3Tokens.m3SurfaceContainer
        }
        isPureGlassTheme -> when (settings.hudGlassStyle) {
            HudGlassStyle.PURE_GLASS -> when {
                isLight -> Color(0xFFFFFFFF).copy(alpha = 0.26f)
                baseMode == AppBaseThemeMode.AMOLED -> Color(0xFF0A0E16).copy(alpha = 0.11f)
                else -> Color(0xFF0C121D).copy(alpha = 0.11f)
            }
            HudGlassStyle.CRYSTAL_CLEAR_GLASS -> when {
                isLight -> lerp(Color(0xFFFFFFFF), effectivePalette.themeAmbientTint, 0.12f).copy(alpha = 0.24f)
                baseMode == AppBaseThemeMode.AMOLED -> Color(0xFF0A101A).copy(alpha = 0.10f)
                else -> lerp(Color(0xFF0A101A), effectivePalette.themeAmbientTint, 0.16f).copy(alpha = 0.10f)
            }
            HudGlassStyle.SIMPLE_LIQUID_GLASS -> when {
                isLight -> Color(0xFFFFFFFF).copy(alpha = 0.36f)
                else -> Color(0xFF0B101A).copy(alpha = 0.20f)
            }
            HudGlassStyle.SUSPENDED_LIQUID_GLASS -> when {
                isLight -> backdropBaseTint.copy(alpha = 0.42f)
                else -> backdropBaseTint.copy(alpha = 0.26f)
            }
            HudGlassStyle.LIGHT_BLUR -> when {
                isLight -> Color(0xFFF6F9FF).copy(alpha = 0.60f)
                else -> lerp(Color(0xFF101624), accent, 0.06f).copy(alpha = 0.48f)
            }
            HudGlassStyle.OBSIDIAN_ACRYLIC -> when {
                isLight -> lerp(Color(0xFFF3F6FB), effectivePalette.themeAmbientTint, 0.18f).copy(alpha = 0.72f)
                else -> lerp(Color(0xFF0A0D14), effectivePalette.themeAmbientTint, 0.24f).copy(alpha = 0.66f)
            }
            HudGlassStyle.ULTRA_TRANSPARENT -> when {
                isLight -> Color(0xFFEEF2F8).copy(alpha = 0.50f)
                else -> Color(0xFF0F141E).copy(alpha = 0.38f)
            }
            HudGlassStyle.DEEP_OBSIDIAN -> when {
                isLight -> Color(0xFFCBD4E2).copy(alpha = 0.56f)
                else -> Color(0xFF090C11).copy(alpha = 0.68f)
            }
            HudGlassStyle.MATERIAL_TONAL -> when {
                isLight -> m3Tokens.m3SurfaceContainerLowest
                baseMode == AppBaseThemeMode.AMOLED -> m3Tokens.m3SurfaceContainerLow
                else -> m3Tokens.m3SurfaceContainer
            }
            HudGlassStyle.STRAHL_GLASS ->
                if (isLight) Color(0xFFFAF7F0).copy(alpha = 0.84f) else Color(0xFF1B202E).copy(alpha = 0.78f)
        }
        isStrahlGlass ->
            if (isLight) Color(0xFFFAF7F0).copy(alpha = 0.84f) else Color(0xFF1B202E).copy(alpha = 0.78f)
        isPureGlass ->
            when {
                isLight -> Color(0xFFFFFFFF).copy(alpha = 0.48f)
                baseMode == AppBaseThemeMode.AMOLED -> Color(0xFF080A0F).copy(alpha = 0.44f)
                else -> Color(0xFF0C1018).copy(alpha = 0.42f)
            }
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
            backdropBaseTint.copy(alpha = if (isLight) 0.72f else 0.56f)
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
            backdropBaseTint.copy(alpha = if (isLight) 0.60f else 0.44f)
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC ->
            (if (isLight) lerp(Color(0xFFF7F8FA), effectivePalette.themeAmbientTint, 0.16f) else lerp(Color(0xFF0A0C12), effectivePalette.themeAmbientTint, 0.26f))
                .copy(alpha = if (isLight) 0.82f else 0.74f)
        effectivePalette.isWireframe -> effectivePalette.surfaceCard
        settings.hudGlassStyle == HudGlassStyle.LIGHT_BLUR ->
            lerp(effectivePalette.surfaceCard, accent.copy(alpha = effectivePalette.surfaceCard.alpha), if (isLight) 0.04f else 0.06f)
        settings.hudGlassStyle == HudGlassStyle.ULTRA_TRANSPARENT ->
            effectivePalette.surfaceCard.copy(alpha = (effectivePalette.surfaceCard.alpha * if (isLight) 0.84f else 0.72f).coerceAtLeast(0.45f))
        else -> effectivePalette.surfaceCard
    }

    val elevatedColor = when {
        isM3TonalSurface -> m3Tokens.m3SurfaceContainerHigh
        isPureGlassTheme -> when (settings.hudGlassStyle) {
            HudGlassStyle.PURE_GLASS, HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
                if (isLight) Color(0xFFFFFFFF).copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.12f)
            HudGlassStyle.SIMPLE_LIQUID_GLASS ->
                if (isLight) Color(0xFFFFFFFF).copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.22f)
            HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
                if (isLight) backdropBaseTint.copy(alpha = 0.46f) else backdropBaseTint.copy(alpha = 0.30f)
            HudGlassStyle.LIGHT_BLUR ->
                if (isLight) Color(0xFFF8FAFF).copy(alpha = 0.64f) else Color(0xFF101624).copy(alpha = 0.50f)
            HudGlassStyle.OBSIDIAN_ACRYLIC ->
                if (isLight) Color(0xFFF3F6FB).copy(alpha = 0.74f) else Color(0xFF0A0D14).copy(alpha = 0.66f)
            HudGlassStyle.ULTRA_TRANSPARENT ->
                if (isLight) Color(0xFFEEF2F8).copy(alpha = 0.54f) else Color(0xFF0F141E).copy(alpha = 0.40f)
            HudGlassStyle.DEEP_OBSIDIAN ->
                if (isLight) Color(0xFFC6D0DF).copy(alpha = 0.60f) else Color(0xFF090C11).copy(alpha = 0.70f)
            HudGlassStyle.MATERIAL_TONAL -> m3Tokens.m3SurfaceContainerHigh
            HudGlassStyle.STRAHL_GLASS ->
                if (isLight) Color(0xFFF4F1EA).copy(alpha = 0.88f) else Color(0xFF22283A).copy(alpha = 0.84f)
        }
        isStrahlGlass ->
            if (isLight) Color(0xFFF4F1EA).copy(alpha = 0.88f) else Color(0xFF22283A).copy(alpha = 0.84f)
        isPureGlass ->
            when {
                isLight -> Color(0xFFFFFFFF).copy(alpha = 0.56f)
                baseMode == AppBaseThemeMode.AMOLED -> Color.Black.copy(alpha = 0.26f)
                else -> Color.Black.copy(alpha = 0.26f)
            }
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
            backdropBaseTint.copy(alpha = if (isLight) 0.64f else 0.48f)
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
            backdropBaseTint.copy(alpha = if (isLight) 0.50f else 0.34f)
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC ->
            (if (isLight) lerp(Color(0xFFF7F8FA), effectivePalette.themeAmbientTint, 0.16f) else lerp(Color(0xFF0A0C12), effectivePalette.themeAmbientTint, 0.26f))
                .copy(alpha = if (isLight) 0.77f else 0.67f)
        effectivePalette.isWireframe -> effectivePalette.surfaceElevated
        settings.hudGlassStyle == HudGlassStyle.LIGHT_BLUR ->
            lerp(effectivePalette.surfaceElevated, accent.copy(alpha = effectivePalette.surfaceElevated.alpha), if (isLight) 0.05f else 0.08f)
        settings.hudGlassStyle == HudGlassStyle.ULTRA_TRANSPARENT ->
            effectivePalette.surfaceElevated.copy(alpha = (effectivePalette.surfaceElevated.alpha * if (isLight) 0.90f else 0.82f).coerceAtLeast(0.60f))
        else -> effectivePalette.surfaceElevated
    }

    val resolvedModalSurface = when {
        isM3TonalSurface -> when {
            isLight -> m3Tokens.m3SurfaceContainerLow
            baseMode == AppBaseThemeMode.AMOLED -> m3Tokens.m3SurfaceContainerHigh
            else -> m3Tokens.m3SurfaceContainer
        }
        isPureGlassTheme -> when (settings.hudGlassStyle) {
            HudGlassStyle.PURE_GLASS, HudGlassStyle.CRYSTAL_CLEAR_GLASS -> when {
                isLight -> Color(0xFFFFFFFF).copy(alpha = 0.80f)
                baseMode == AppBaseThemeMode.AMOLED -> Color(0xFF090C12).copy(alpha = 0.78f)
                else -> Color(0xFF0E1420).copy(alpha = 0.78f)
            }
            HudGlassStyle.SIMPLE_LIQUID_GLASS, HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
                backdropBaseTint.copy(alpha = if (isLight) 0.84f else 0.80f)
            HudGlassStyle.LIGHT_BLUR ->
                if (isLight) Color(0xFFF6F9FF).copy(alpha = 0.90f) else Color(0xFF101624).copy(alpha = 0.88f)
            HudGlassStyle.OBSIDIAN_ACRYLIC ->
                if (isLight) Color(0xFFF3F6FB).copy(alpha = 0.92f) else Color(0xFF0A0D14).copy(alpha = 0.90f)
            HudGlassStyle.ULTRA_TRANSPARENT ->
                if (isLight) Color(0xFFEEF2F8).copy(alpha = 0.86f) else Color(0xFF0F141E).copy(alpha = 0.84f)
            HudGlassStyle.DEEP_OBSIDIAN ->
                if (isLight) Color(0xFFD5DCE8).copy(alpha = 0.90f) else Color(0xFF090C11).copy(alpha = 0.92f)
            HudGlassStyle.MATERIAL_TONAL -> when {
                isLight -> m3Tokens.m3SurfaceContainerLow
                baseMode == AppBaseThemeMode.AMOLED -> m3Tokens.m3SurfaceContainerHigh
                else -> m3Tokens.m3SurfaceContainer
            }
            HudGlassStyle.STRAHL_GLASS ->
                if (isLight) Color(0xFFFAF7F0).copy(alpha = 0.94f) else Color(0xFF1B202E).copy(alpha = 0.92f)
        }
        isStrahlGlass ->
            if (isLight) Color(0xFFFAF7F0).copy(alpha = 0.94f) else Color(0xFF1B202E).copy(alpha = 0.92f)
        isPureGlass ->
            when {
                isLight -> Color(0xFFFFFFFF).copy(alpha = 0.90f)
                baseMode == AppBaseThemeMode.AMOLED -> Color(0xFF090C12).copy(alpha = 0.90f)
                else -> Color(0xFF0E131D).copy(alpha = 0.88f)
            }
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
            backdropBaseTint.copy(alpha = if (isLight) 0.88f else 0.84f)
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
            backdropBaseTint.copy(alpha = if (isLight) 0.82f else 0.78f)
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC ->
            (if (isLight) lerp(Color(0xFFF7F8FA), effectivePalette.themeAmbientTint, 0.16f) else lerp(Color(0xFF0A0C12), effectivePalette.themeAmbientTint, 0.26f))
                .copy(alpha = if (isLight) 0.92f else 0.90f)
        else -> effectivePalette.modalSurface
    }

    val baseBorderWidth = effectivePalette.borderWidthDp.dp
    val borderWidth = when {
        isM3TonalSurface -> 0.dp
        isStrahlGlass -> 1.0.dp
        isPureGlassTheme -> (1.05f + glow * 0.30f).dp
        isPureGlass -> (1.0f + extraGlowFactor * 0.28f).dp
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS -> (0.85f + extraGlowFactor * 0.25f).dp
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS -> (1.0f + extraGlowFactor * 0.25f).dp
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC -> (1.0f + extraGlowFactor * 0.25f).dp
        settings.hudGlassStyle == HudGlassStyle.ULTRA_TRANSPARENT -> if (effectivePalette.isWireframe) baseBorderWidth else maxOf(0.5.dp, (effectivePalette.borderWidthDp * (0.4f + glow * 0.6f)).dp)
        else -> (effectivePalette.borderWidthDp + extraGlowFactor * 0.45f).dp
    }

    val borderColor = when {
        isM3TonalSurface -> Color.Transparent
        isStrahlGlass -> if (isLight) Color(0xFFDFD4BE) else Color(0x42DDB668)
        isPureGlassTheme -> {
            val baseRim = if (isLight) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.38f)
            if (glow <= 0.01f) {
                baseRim
            } else {
                lerp(
                    baseRim,
                    accent.copy(alpha = (baseRim.alpha + glow * 0.26f).coerceIn(0f, 0.90f)),
                    (glow * 0.56f).coerceIn(0f, 1f)
                )
            }
        }
        isPureGlass || settings.hudGlassStyle.isBackdropGlass -> {
            val neutralRim = when {
                isPureGlass ->
                    when {
                        isLight -> Color(0x331B2433)
                        baseMode == AppBaseThemeMode.AMOLED -> Color.White.copy(alpha = 0.26f)
                        else -> Color.White.copy(alpha = 0.30f)
                    }
                settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
                    if (isLight) Color(0x36111318) else Color.White.copy(alpha = 0.24f)
                settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC ->
                    if (isLight) Color(0x2A111318) else Color.White.copy(alpha = 0.16f)
                else ->
                    if (isLight) Color(0x2E111318) else Color.White.copy(alpha = 0.18f)
            }
            if (glow <= 0.01f) {
                neutralRim
            } else {
                lerp(
                    neutralRim,
                    accent.copy(alpha = (neutralRim.alpha + glow * 0.34f).coerceIn(0f, 0.72f)),
                    (glow * 0.58f).coerceIn(0f, 1f)
                )
            }
        }
        effectivePalette.isWireframe -> {
            if (extraGlowFactor > 0.01f) {
                lerp(effectivePalette.surfaceBorder, accent.copy(alpha = 0.78f), extraGlowFactor * 0.55f)
            } else {
                effectivePalette.surfaceBorder
            }
        }
        settings.hudGlassStyle == HudGlassStyle.LIGHT_BLUR -> {
            lerp(effectivePalette.surfaceBorder, accent.copy(alpha = if (isLight) 0.45f else 0.60f), (glow * 0.5f).coerceIn(0f, 0.5f))
        }
        else -> {
            if (glow < 0.08f) {
                effectivePalette.surfaceBorder.copy(alpha = (effectivePalette.surfaceBorder.alpha * if (isLight) 0.70f else 0.55f).coerceAtLeast(0.08f))
            } else if (extraGlowFactor > 0.01f) {
                val brightenedAlpha = (effectivePalette.surfaceBorder.alpha + extraGlowFactor * 0.42f).coerceAtMost(if (isLight) 0.85f else 0.75f)
                lerp(effectivePalette.surfaceBorder, accent, extraGlowFactor * if (isLight) 0.45f else 0.60f).copy(alpha = brightenedAlpha)
            } else {
                effectivePalette.surfaceBorder
            }
        }
    }

    val dockBorderWidth = when {
        isM3TonalSurface -> if (baseMode == AppBaseThemeMode.AMOLED) 1.0.dp else 0.dp
        isStrahlGlass -> 1.0.dp
        isPureGlassTheme -> (1.10f + glow * 0.25f).dp
        isPureGlass -> (1.0f + extraGlowFactor * 0.24f).dp
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS -> (0.85f + extraGlowFactor * 0.20f).dp
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS -> (1.0f + extraGlowFactor * 0.20f).dp
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC -> (1.0f + extraGlowFactor * 0.20f).dp
        else -> effectivePalette.dockBorderWidthDp.dp
    }

    val dockBorderColor = if (isM3TonalSurface) {
        if (baseMode == AppBaseThemeMode.AMOLED) {
            m3Tokens.m3OutlineVariant.copy(alpha = 0.20f)
        } else {
            Color.Transparent
        }
    } else if (isStrahlGlass) {
        borderColor
    } else if (isPureGlass || settings.hudGlassStyle.isBackdropGlass) {
        borderColor
    } else if (extraGlowFactor > 0.01f && !effectivePalette.isWireframe) {
        val brightenedAlpha = (effectivePalette.dockBorderColor.alpha + extraGlowFactor * 0.36f).coerceAtMost(if (isLight) 0.85f else 0.75f)
        lerp(effectivePalette.dockBorderColor, accent, extraGlowFactor * if (isLight) 0.40f else 0.50f).copy(alpha = brightenedAlpha)
    } else {
        effectivePalette.dockBorderColor
    }

    val resolvedActiveTabPillColor = when {
        isM3Expressive -> m3Tokens.m3SecondaryContainer
        isStrahlGlass -> if (isLight) Color(0xFFEAEFF3).copy(alpha = 0.86f) else Color(0xFF252B3B).copy(alpha = 0.86f)
        isPureGlassTheme -> when (settings.hudGlassStyle) {
            HudGlassStyle.PURE_GLASS, HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
                if (isLight) Color.White.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.14f)
            HudGlassStyle.DEEP_OBSIDIAN ->
                if (isLight) Color(0x22111318) else Color.White.copy(alpha = 0.16f)
            else ->
                if (isLight) Color.White.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.16f)
        }
        isPureGlass ->
            if (isLight) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.16f)
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
            if (isLight) Color(0x18111318) else Color.White.copy(alpha = 0.16f)
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
            if (isLight) Color(0x16111318) else Color.White.copy(alpha = 0.15f)
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC ->
            if (isLight) Color(0x17111318) else Color.White.copy(alpha = 0.14f)
        else -> effectivePalette.dockActivePill
    }

    val resolvedActiveTabPillBorderColor = when {
        isM3Expressive -> Color.Transparent
        isStrahlGlass -> if (isLight) Color(0xFFDFD4BE) else Color(0x42DDB668)
        isPureGlassTheme -> {
            val basePillRim = if (isLight) Color.White.copy(alpha = 0.86f) else Color.White.copy(alpha = 0.42f)
            if (glow <= 0.25f) {
                basePillRim
            } else {
                val t = ((glow - 0.25f) / 0.75f).coerceIn(0f, 1f)
                lerp(basePillRim, accent.copy(alpha = (basePillRim.alpha + t * 0.16f).coerceIn(0f, 0.96f)), t * 0.42f)
            }
        }
        isPureGlass ->
            if (isLight) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.38f)
        settings.hudGlassStyle == HudGlassStyle.SUSPENDED_LIQUID_GLASS ->
            if (isLight) Color.White.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.14f)
        settings.hudGlassStyle == HudGlassStyle.CRYSTAL_CLEAR_GLASS ->
            if (isLight) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f)
        settings.hudGlassStyle == HudGlassStyle.OBSIDIAN_ACRYLIC ->
            if (isLight) Color.White.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.12f)
        else -> effectivePalette.dockActivePillBorder
    }

    val dividerColor = when {
        isM3TonalSurface -> m3Tokens.m3OutlineVariant.copy(alpha = if (isLight) 0.45f else 0.30f)
        effectivePalette.isWireframe && isLight -> Color(0x28111318)
        effectivePalette.isWireframe -> Color(0x28FFFFFF)
        isLight -> effectivePalette.surfaceBorder.copy(alpha = 0.75f)
        else -> effectivePalette.surfaceBorder.copy(alpha = (effectivePalette.surfaceBorder.alpha * 0.58f).coerceIn(0.08f, 0.22f))
    }

    return OnyxThemeState(
        appUiTheme = settings.appUiTheme,
        appThemePalette = effectivePalette,
        canvasBackgroundBrush = effectiveCanvasBrush,
        baseThemeMode = baseMode,
        isLightTheme = isLight,
        backgroundCanvasColor = effectivePalette.canvasGradientBottom,
        accentOption = settings.accentTheme,
        playerControlsTheme = settings.playerControlsTheme,
        playerSliderTheme = settings.playerSliderTheme,
        accentColor = accent,
        cinemaSafeAccent = cinemaSafeAccent,
        onAccentColor = onAccent,
        glassStyle = settings.hudGlassStyle,
        glassSurfaceColor = surfaceColor,
        glassElevatedColor = elevatedColor,
        modalSurfaceColor = resolvedModalSurface,
        borderGlowIntensity = glow,
        glassBorderWidth = borderWidth,
        glassBorderColor = borderColor,
        dockBorderWidth = dockBorderWidth,
        dockBorderColor = dockBorderColor,
        activeTabPillColor = resolvedActiveTabPillColor,
        activeTabPillBorderColor = resolvedActiveTabPillBorderColor,
        badgeFillColor = effectivePalette.badgeFill,
        badgeBorderColor = effectivePalette.badgeBorder,
        badgeBorderWidth = effectivePalette.badgeBorderWidthDp.dp,
        primaryTextColor = effectivePalette.primaryText,
        secondaryTextColor = effectivePalette.secondaryText,
        mutedTextColor = if (isLight) Color(0xFF7B8291) else effectivePalette.secondaryText.copy(alpha = 0.72f),
        hairlineDividerColor = dividerColor,
        thumbnailCornerStyle = settings.thumbnailCornerStyle,
        thumbnailCornerRadius = settings.thumbnailCornerStyle.cornerDp.dp,
        listRowDensity = settings.listRowDensity,
        rowVerticalPadding = settings.listRowDensity.verticalPaddingDp.dp,
        rowThumbnailHeight = settings.listRowDensity.thumbHeightDp.dp,
        rowVideoThumbWidth = settings.listRowDensity.videoThumbWidthDp.dp,
        rowFolderThumbWidth = settings.listRowDensity.folderThumbWidthDp.dp,
        showFloatingResumeMiniBar = settings.showFloatingResumeMiniBar,
        dynamicCinemaAmbientColor = dynamicCinemaAmbientColor,
        enableBackdropBlur = if (isM3TonalSurface) false else settings.enableBackdropBlur,
        enableNavBarAnimations = settings.enableNavBarAnimations,
        enableFolderEffects = settings.enableFolderEffects,
        isMaterialExpressive = isM3Expressive,
        m3Surface = m3Tokens.m3Surface,
        m3SurfaceContainerLowest = m3Tokens.m3SurfaceContainerLowest,
        m3SurfaceContainerLow = m3Tokens.m3SurfaceContainerLow,
        m3SurfaceContainer = m3Tokens.m3SurfaceContainer,
        m3SurfaceContainerHigh = m3Tokens.m3SurfaceContainerHigh,
        m3SurfaceContainerHighest = m3Tokens.m3SurfaceContainerHighest,
        m3Primary = m3Tokens.m3Primary,
        m3OnPrimary = m3Tokens.m3OnPrimary,
        m3PrimaryContainer = m3Tokens.m3PrimaryContainer,
        m3OnPrimaryContainer = m3Tokens.m3OnPrimaryContainer,
        m3SecondaryContainer = m3Tokens.m3SecondaryContainer,
        m3OnSecondaryContainer = m3Tokens.m3OnSecondaryContainer,
        m3TertiaryContainer = m3Tokens.m3TertiaryContainer,
        m3OnTertiaryContainer = m3Tokens.m3OnTertiaryContainer,
        m3OnSurface = m3Tokens.m3OnSurface,
        m3OnSurfaceVariant = m3Tokens.m3OnSurfaceVariant,
        m3OutlineVariant = m3Tokens.m3OutlineVariant
    )
}

val LocalNocturneAccent = staticCompositionLocalOf { Color(AccentThemeOption.OBSIDIAN_MONOCHROME.hexColor) }
val LocalOnyxThemeState = compositionLocalOf { OnyxThemeState() }
val LocalOnyxHazeState = compositionLocalOf<HazeState?> { null }
val LocalOnyxDockBottomClearance = compositionLocalOf { 0.dp }

/**
 * Luminance-safe text/icon color for any filled pill, button, or swatch.
 * Guarantees high contrast on dark obsidian/accent fills (White) and light fills (#111318).
 */
fun contrastContentColor(bg: Color): Color =
    if (bg.luminance() > 0.45f) Color(0xFF111318) else Color.White

@Immutable
private data class ThemeTransitionKey(
    val baseThemeMode: AppBaseThemeMode,
    val appUiTheme: AppUiTheme,
    val accentTheme: AccentThemeOption,
    val hudGlassStyle: HudGlassStyle
)

private class ThemeTransitionHolder(
    var lastKey: ThemeTransitionKey,
    var fromState: OnyxThemeState,
    var latestState: OnyxThemeState
)

internal fun lerpColorNoDarken(start: Color, stop: Color, fraction: Float): Color {
    if (fraction <= 0f) return start
    if (fraction >= 1f) return stop
    return when {
        start.alpha <= 0.001f && stop.alpha > 0.001f ->
            lerp(stop.copy(alpha = 0f), stop, fraction)
        stop.alpha <= 0.001f && start.alpha > 0.001f ->
            lerp(start, start.copy(alpha = 0f), fraction)
        else -> lerp(start, stop, fraction)
    }
}

private fun sampleGradientAt(stops: List<Pair<Float, Color>>, offset: Float): Color {
    if (stops.isEmpty()) return Color.Black
    if (offset <= stops.first().first) return stops.first().second
    if (offset >= stops.last().first) return stops.last().second
    for (i in 0 until stops.lastIndex) {
        val (pos0, col0) = stops[i]
        val (pos1, col1) = stops[i + 1]
        if (offset in pos0..pos1) {
            val span = pos1 - pos0
            val localT = if (span > 0.0001f) ((offset - pos0) / span).coerceIn(0f, 1f) else 1f
            return lerpColorNoDarken(col0, col1, localT)
        }
    }
    return stops.last().second
}

internal fun blendAppThemePalette(
    from: AppThemePalette,
    to: AppThemePalette,
    fraction: Float
): AppThemePalette {
    if (fraction <= 0f) return from
    if (fraction >= 1f) return to
    val bgTop = lerpColorNoDarken(from.canvasGradientTop, to.canvasGradientTop, fraction)
    val bgMid = lerpColorNoDarken(from.canvasGradientMid, to.canvasGradientMid, fraction)
    val bgLower = lerpColorNoDarken(from.canvasGradientLower, to.canvasGradientLower, fraction)
    val bgBottom = lerpColorNoDarken(from.canvasGradientBottom, to.canvasGradientBottom, fraction)
    val unifiedOffsets = buildList {
        from.canvasStops.forEach { add(it.first) }
        to.canvasStops.forEach { add(it.first) }
    }.sorted().fold(mutableListOf<Float>()) { acc, offset ->
        if (acc.isEmpty() || abs(offset - acc.last()) > 0.001f) {
            acc.add(offset)
        }
        acc
    }
    val blendedStops = if (unifiedOffsets.size >= 2) {
        unifiedOffsets.map { pos ->
            pos to lerpColorNoDarken(
                sampleGradientAt(from.canvasStops, pos),
                sampleGradientAt(to.canvasStops, pos),
                fraction
            )
        }
    } else {
        listOf(
            0f to bgTop,
            1f to bgBottom
        )
    }
    return to.copy(
        canvasGradientTop = bgTop,
        canvasGradientMid = bgMid,
        canvasGradientLower = bgLower,
        canvasGradientBottom = bgBottom,
        canvasStops = blendedStops,
        surfaceCard = lerpColorNoDarken(from.surfaceCard, to.surfaceCard, fraction),
        surfaceElevated = lerpColorNoDarken(from.surfaceElevated, to.surfaceElevated, fraction),
        modalSurface = lerpColorNoDarken(from.modalSurface, to.modalSurface, fraction),
        surfaceBorder = lerpColorNoDarken(from.surfaceBorder, to.surfaceBorder, fraction),
        borderWidthDp = from.borderWidthDp + (to.borderWidthDp - from.borderWidthDp) * fraction,
        dockBorderColor = lerpColorNoDarken(from.dockBorderColor, to.dockBorderColor, fraction),
        dockBorderWidthDp = from.dockBorderWidthDp + (to.dockBorderWidthDp - from.dockBorderWidthDp) * fraction,
        badgeFill = lerpColorNoDarken(from.badgeFill, to.badgeFill, fraction),
        badgeBorder = lerpColorNoDarken(from.badgeBorder, to.badgeBorder, fraction),
        badgeBorderWidthDp = from.badgeBorderWidthDp + (to.badgeBorderWidthDp - from.badgeBorderWidthDp) * fraction,
        dockActivePill = lerpColorNoDarken(from.dockActivePill, to.dockActivePill, fraction),
        dockActivePillBorder = lerpColorNoDarken(from.dockActivePillBorder, to.dockActivePillBorder, fraction),
        primaryText = lerpColorNoDarken(from.primaryText, to.primaryText, fraction),
        secondaryText = lerpColorNoDarken(from.secondaryText, to.secondaryText, fraction),
        themeAmbientTint = lerpColorNoDarken(from.themeAmbientTint, to.themeAmbientTint, fraction)
    )
}

private fun blendOnyxThemeState(
    from: OnyxThemeState,
    to: OnyxThemeState,
    fraction: Float
): OnyxThemeState {
    if (fraction <= 0f) return from
    if (fraction >= 1f) return to
    val blendedPalette = blendAppThemePalette(from.appThemePalette, to.appThemePalette, fraction)
    val blendedBrush = Brush.verticalGradient(*blendedPalette.canvasStops.toTypedArray())
    return to.copy(
        appThemePalette = blendedPalette,
        canvasBackgroundBrush = blendedBrush,
        backgroundCanvasColor = lerpColorNoDarken(from.backgroundCanvasColor, to.backgroundCanvasColor, fraction),
        accentColor = lerpColorNoDarken(from.accentColor, to.accentColor, fraction),
        cinemaSafeAccent = lerpColorNoDarken(from.cinemaSafeAccent, to.cinemaSafeAccent, fraction),
        onAccentColor = lerpColorNoDarken(from.onAccentColor, to.onAccentColor, fraction),
        glassSurfaceColor = lerpColorNoDarken(from.glassSurfaceColor, to.glassSurfaceColor, fraction),
        glassElevatedColor = lerpColorNoDarken(from.glassElevatedColor, to.glassElevatedColor, fraction),
        modalSurfaceColor = lerpColorNoDarken(from.modalSurfaceColor, to.modalSurfaceColor, fraction),
        glassBorderWidth = lerpDp(from.glassBorderWidth, to.glassBorderWidth, fraction),
        glassBorderColor = lerpColorNoDarken(from.glassBorderColor, to.glassBorderColor, fraction),
        dockBorderWidth = lerpDp(from.dockBorderWidth, to.dockBorderWidth, fraction),
        dockBorderColor = lerpColorNoDarken(from.dockBorderColor, to.dockBorderColor, fraction),
        activeTabPillColor = lerpColorNoDarken(from.activeTabPillColor, to.activeTabPillColor, fraction),
        activeTabPillBorderColor = lerpColorNoDarken(from.activeTabPillBorderColor, to.activeTabPillBorderColor, fraction),
        badgeFillColor = lerpColorNoDarken(from.badgeFillColor, to.badgeFillColor, fraction),
        badgeBorderColor = lerpColorNoDarken(from.badgeBorderColor, to.badgeBorderColor, fraction),
        badgeBorderWidth = lerpDp(from.badgeBorderWidth, to.badgeBorderWidth, fraction),
        m3Surface = lerpColorNoDarken(from.m3Surface, to.m3Surface, fraction),
        m3SurfaceContainerLowest = lerpColorNoDarken(from.m3SurfaceContainerLowest, to.m3SurfaceContainerLowest, fraction),
        m3SurfaceContainerLow = lerpColorNoDarken(from.m3SurfaceContainerLow, to.m3SurfaceContainerLow, fraction),
        m3SurfaceContainer = lerpColorNoDarken(from.m3SurfaceContainer, to.m3SurfaceContainer, fraction),
        m3SurfaceContainerHigh = lerpColorNoDarken(from.m3SurfaceContainerHigh, to.m3SurfaceContainerHigh, fraction),
        m3SurfaceContainerHighest = lerpColorNoDarken(from.m3SurfaceContainerHighest, to.m3SurfaceContainerHighest, fraction),
        m3Primary = lerpColorNoDarken(from.m3Primary, to.m3Primary, fraction),
        m3OnPrimary = lerpColorNoDarken(from.m3OnPrimary, to.m3OnPrimary, fraction),
        m3PrimaryContainer = lerpColorNoDarken(from.m3PrimaryContainer, to.m3PrimaryContainer, fraction),
        m3OnPrimaryContainer = lerpColorNoDarken(from.m3OnPrimaryContainer, to.m3OnPrimaryContainer, fraction),
        m3SecondaryContainer = lerpColorNoDarken(from.m3SecondaryContainer, to.m3SecondaryContainer, fraction),
        m3OnSecondaryContainer = lerpColorNoDarken(from.m3OnSecondaryContainer, to.m3OnSecondaryContainer, fraction),
        m3TertiaryContainer = lerpColorNoDarken(from.m3TertiaryContainer, to.m3TertiaryContainer, fraction),
        m3OnTertiaryContainer = lerpColorNoDarken(from.m3OnTertiaryContainer, to.m3OnTertiaryContainer, fraction),
        m3OnSurface = lerpColorNoDarken(from.m3OnSurface, to.m3OnSurface, fraction),
        m3OnSurfaceVariant = lerpColorNoDarken(from.m3OnSurfaceVariant, to.m3OnSurfaceVariant, fraction),
        m3OutlineVariant = lerpColorNoDarken(from.m3OutlineVariant, to.m3OutlineVariant, fraction),
        primaryTextColor = lerpColorNoDarken(from.primaryTextColor, to.primaryTextColor, fraction),
        secondaryTextColor = lerpColorNoDarken(from.secondaryTextColor, to.secondaryTextColor, fraction),
        mutedTextColor = lerpColorNoDarken(from.mutedTextColor, to.mutedTextColor, fraction),
        hairlineDividerColor = lerpColorNoDarken(from.hairlineDividerColor, to.hairlineDividerColor, fraction)
    )
}

@Composable
fun MyApplicationTheme(
    accentOption: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    globalSettings: NocturneGlobalSettings = NocturneGlobalSettings(accentTheme = accentOption),
    dynamicCinemaColorArgb: Int = DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB,
    isPlayerOpen: Boolean = false,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberOnyxReducedMotion()

    val targetDynamicTopColor = if (globalSettings.appUiTheme == AppUiTheme.DYNAMIC_CINEMA) {
        Color(dynamicCinemaColorArgb)
    } else {
        Color(DEFAULT_DYNAMIC_CINEMA_COLOR_ARGB)
    }

    // Smooth 450ms cross-fade when Dynamic Cinema dominant thumbnail color updates
    val animatedDynamicTopColor by animateColorAsState(
        targetValue = targetDynamicTopColor,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 450),
        label = "dynamicCinemaTopColor"
    )

    val themeContext = LocalContext.current
    val materialTonalTokens = remember(
        themeContext,
        globalSettings.baseThemeMode,
        globalSettings.accentTheme,
        globalSettings.appUiTheme,
        globalSettings.hudGlassStyle
    ) {
        resolveMaterialTonalTokens(
            context = themeContext,
            mode = globalSettings.baseThemeMode,
            accentOption = globalSettings.accentTheme
        )
    }

    val activePalette = remember(
        globalSettings.baseThemeMode,
        globalSettings.appUiTheme,
        animatedDynamicTopColor,
        materialTonalTokens
    ) {
        resolveAppThemePalette(
            mode = globalSettings.baseThemeMode,
            theme = globalSettings.appUiTheme,
            dynamicCinemaTopColor = animatedDynamicTopColor,
            materialTonalTokens = materialTonalTokens
        )
    }

    // Zero-Jank 144Hz: Strictly memoized vertical gradient brush at root level
    val targetCanvasBrush = remember(activePalette) {
        Brush.verticalGradient(*activePalette.canvasStops.toTypedArray())
    }

    val targetThemeState = remember(
        globalSettings.baseThemeMode,
        globalSettings.appUiTheme,
        globalSettings.accentTheme,
        globalSettings.hudGlassStyle,
        globalSettings.glassBorderGlowIntensity,
        globalSettings.playerControlsTheme,
        globalSettings.playerSliderTheme,
        globalSettings.thumbnailCornerStyle,
        globalSettings.listRowDensity,
        globalSettings.showFloatingResumeMiniBar,
        globalSettings.enableBackdropBlur,
        globalSettings.enableNavBarAnimations,
        globalSettings.enableFolderEffects,
        activePalette,
        targetCanvasBrush,
        animatedDynamicTopColor,
        materialTonalTokens
    ) {
        computeOnyxThemeState(
            settings = globalSettings,
            palette = activePalette,
            canvasBrush = targetCanvasBrush,
            dynamicCinemaAmbientColor = animatedDynamicTopColor,
            materialTonalTokens = materialTonalTokens
        )
    }

    // Single root-level Animatable drives silky 240ms theme switches with zero idle allocations,
    // zero coroutine overhead when settled, and no double-animation on Dynamic Cinema color shifts.
    val transitionKey = remember(
        globalSettings.baseThemeMode,
        globalSettings.appUiTheme,
        globalSettings.accentTheme,
        globalSettings.hudGlassStyle
    ) {
        ThemeTransitionKey(
            baseThemeMode = globalSettings.baseThemeMode,
            appUiTheme = globalSettings.appUiTheme,
            accentTheme = globalSettings.accentTheme,
            hudGlassStyle = globalSettings.hudGlassStyle
        )
    }
    val transitionProgress = remember { Animatable(1f) }
    val transitionHolder = remember {
        ThemeTransitionHolder(
            lastKey = transitionKey,
            fromState = targetThemeState,
            latestState = targetThemeState
        )
    }
    var activeKey by remember { mutableStateOf(transitionKey) }
    val transitionSpec = remember {
        tween<Float>(durationMillis = 240, easing = FastOutSlowInEasing)
    }
    val polarityDissolveSpec = remember {
        tween<Float>(durationMillis = 340, easing = CubicBezierEasing(0.35f, 0.0f, 0.25f, 1.0f))
    }
    val captureLayer = rememberGraphicsLayer()
    var capturePending by remember { mutableStateOf(false) }
    val captureRecordedOnce = remember { AtomicBoolean(false) }
    val captureCompleteSignal = remember { Channel<Unit>(Channel.CONFLATED) }
    var overlaySnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    val overlayAlpha = remember { Animatable(0f) }

    LaunchedEffect(transitionKey, reducedMotion) {
        if (reducedMotion) {
            capturePending = false
            overlaySnapshot = null
            overlayAlpha.snapTo(0f)
            transitionHolder.lastKey = transitionKey
            transitionHolder.fromState = targetThemeState
            transitionHolder.latestState = targetThemeState
            activeKey = transitionKey
            transitionProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (transitionKey != transitionHolder.lastKey) {
            val isPolarityFlip = transitionHolder.latestState.isLightTheme != targetThemeState.isLightTheme
            if (isPolarityFlip) {
                try {
                    captureCompleteSignal.tryReceive()
                    captureRecordedOnce.set(false)
                    capturePending = true
                    withTimeoutOrNull(120L) {
                        captureCompleteSignal.receive()
                    }
                    capturePending = false
                    val capturedBitmap = if (captureRecordedOnce.get()) {
                        runCatching { captureLayer.toImageBitmap() }.getOrNull()
                    } else {
                        null
                    }
                    if (capturedBitmap != null) {
                        overlaySnapshot = capturedBitmap
                        overlayAlpha.snapTo(1f)
                    } else {
                        overlaySnapshot = null
                        overlayAlpha.snapTo(0f)
                    }
                    transitionHolder.lastKey = transitionKey
                    transitionHolder.fromState = targetThemeState
                    transitionHolder.latestState = targetThemeState
                    transitionProgress.snapTo(1f)
                    activeKey = transitionKey
                    if (capturedBitmap != null) {
                        withFrameNanos { }
                        overlayAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = polarityDissolveSpec
                        )
                        overlaySnapshot = null
                    }
                } finally {
                    capturePending = false
                }
            } else {
                capturePending = false
                overlaySnapshot = null
                overlayAlpha.snapTo(0f)
                transitionHolder.fromState = transitionHolder.latestState
                transitionHolder.lastKey = transitionKey
                activeKey = transitionKey
                transitionProgress.snapTo(0f)
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = transitionSpec
                )
                transitionHolder.fromState = transitionHolder.latestState
            }
        }
    }

    val isPendingSwitch = !reducedMotion && transitionKey != activeKey
    val rawTransitionProgress = if (reducedMotion) 1f else transitionProgress.value
    val onyxThemeState = when {
        isPendingSwitch -> transitionHolder.latestState
        rawTransitionProgress >= 0.999f -> targetThemeState
        else -> {
            val blendFraction = rawTransitionProgress.coerceIn(0f, 1f)
            remember(transitionHolder.fromState, targetThemeState, blendFraction) {
                blendOnyxThemeState(transitionHolder.fromState, targetThemeState, blendFraction)
            }
        }
    }
    SideEffect {
        transitionHolder.latestState = onyxThemeState
    }

    val activeAccent = onyxThemeState.accentColor
    val context = LocalContext.current
    val activeCustomFamily = remember(
        globalSettings.appFontPreset,
        globalSettings.customFontFileName
    ) {
        if (globalSettings.appFontPreset == AppFontPreset.CUSTOM &&
            globalSettings.customFontFileName.isNotBlank()
        ) {
            OnyxCustomFontManager.loadCachedCustomFont(
                context = context,
                fileName = globalSettings.customFontFileName
            )
        } else {
            null
        }
    }
    val effectiveFontPreset = if (
        globalSettings.appFontPreset == AppFontPreset.CUSTOM && activeCustomFamily == null
    ) {
        AppFontPreset.DEFAULT
    } else {
        globalSettings.appFontPreset
    }
    val activeLocale = LocalConfiguration.current.locales.get(0)
    val activeScriptProfile = remember(activeLocale?.language) {
        resolveActiveScriptProfile(activeLocale)
    }
    val activeLocaleTag = activeLocale?.toLanguageTag().orEmpty()
    val activeTypography = remember(effectiveFontPreset, activeCustomFamily, activeScriptProfile, activeLocaleTag) {
        val primaryFamily = resolveScriptSafePrimaryFont(
            preset = effectiveFontPreset,
            customFontFamily = activeCustomFamily,
            scriptProfile = activeScriptProfile
        )
        val displayFamily = primaryFamily
        val monoFamily = resolveScriptSafeMonoFont(
            preset = effectiveFontPreset,
            customFontFamily = activeCustomFamily,
            primaryFamily = primaryFamily,
            scriptProfile = activeScriptProfile
        )
        updateActiveAppFont(effectiveFontPreset, activeCustomFamily, activeScriptProfile)
        buildAppTypography(
            preset = effectiveFontPreset,
            primaryFamily = primaryFamily,
            monoFamily = monoFamily,
            displayFamily = displayFamily,
            scriptProfile = activeScriptProfile,
            languageTag = activeLocaleTag
        )
    }
    val view = LocalView.current
    // Point 2: Inside the full-screen Video Player (pure #000000 cinema backdrop), system status/nav bar
    // icons MUST ALWAYS be crisp white across ALL app theme modes (Light, Dark, AMOLED).
    val useDarkStatusBarIcons = !isPlayerOpen && onyxThemeState.isLightTheme
    if (!view.isInEditMode) {
        LaunchedEffect(
            view,
            isPlayerOpen,
            useDarkStatusBarIcons,
            onyxThemeState.appUiTheme,
            onyxThemeState.baseThemeMode
        ) {
            val activity = view.context as? ComponentActivity
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val decorView = window.decorView
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (!isPlayerOpen && activity != null) {
                val barStyle = if (useDarkStatusBarIcons) {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
                activity.enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            val applyAppearance = {
                val controller = WindowCompat.getInsetsController(window, decorView)
                controller.isAppearanceLightStatusBars = useDarkStatusBarIcons
                controller.isAppearanceLightNavigationBars = useDarkStatusBarIcons
            }
            applyAppearance()
            decorView.post(applyAppearance)
        }
    }

    val colorScheme = remember(onyxThemeState, activeAccent) {
        if (onyxThemeState.isMaterialExpressive) {
            if (onyxThemeState.isLightTheme) {
                lightColorScheme(
                    primary = onyxThemeState.m3Primary,
                    onPrimary = onyxThemeState.m3OnPrimary,
                    primaryContainer = onyxThemeState.m3PrimaryContainer,
                    onPrimaryContainer = onyxThemeState.m3OnPrimaryContainer,
                    secondary = onyxThemeState.m3Primary,
                    onSecondary = onyxThemeState.m3OnPrimary,
                    secondaryContainer = onyxThemeState.m3SecondaryContainer,
                    onSecondaryContainer = onyxThemeState.m3OnSecondaryContainer,
                    tertiary = onyxThemeState.m3OnTertiaryContainer,
                    onTertiary = onyxThemeState.m3TertiaryContainer,
                    tertiaryContainer = onyxThemeState.m3TertiaryContainer,
                    onTertiaryContainer = onyxThemeState.m3OnTertiaryContainer,
                    background = onyxThemeState.m3Surface,
                    onBackground = onyxThemeState.m3OnSurface,
                    surface = onyxThemeState.m3Surface,
                    onSurface = onyxThemeState.m3OnSurface,
                    surfaceVariant = onyxThemeState.m3SurfaceContainerHigh,
                    onSurfaceVariant = onyxThemeState.m3OnSurfaceVariant,
                    surfaceContainerLowest = onyxThemeState.m3SurfaceContainerLowest,
                    surfaceContainerLow = onyxThemeState.m3SurfaceContainerLow,
                    surfaceContainer = onyxThemeState.m3SurfaceContainer,
                    surfaceContainerHigh = onyxThemeState.m3SurfaceContainerHigh,
                    surfaceContainerHighest = onyxThemeState.m3SurfaceContainerHighest,
                    outline = onyxThemeState.m3OutlineVariant,
                    outlineVariant = onyxThemeState.m3OutlineVariant,
                    error = NocturneCoral
                )
            } else {
                darkColorScheme(
                    primary = onyxThemeState.m3Primary,
                    onPrimary = onyxThemeState.m3OnPrimary,
                    primaryContainer = onyxThemeState.m3PrimaryContainer,
                    onPrimaryContainer = onyxThemeState.m3OnPrimaryContainer,
                    secondary = onyxThemeState.m3Primary,
                    onSecondary = onyxThemeState.m3OnPrimary,
                    secondaryContainer = onyxThemeState.m3SecondaryContainer,
                    onSecondaryContainer = onyxThemeState.m3OnSecondaryContainer,
                    tertiary = onyxThemeState.m3OnTertiaryContainer,
                    onTertiary = onyxThemeState.m3TertiaryContainer,
                    tertiaryContainer = onyxThemeState.m3TertiaryContainer,
                    onTertiaryContainer = onyxThemeState.m3OnTertiaryContainer,
                    background = onyxThemeState.m3Surface,
                    onBackground = onyxThemeState.m3OnSurface,
                    surface = onyxThemeState.m3Surface,
                    onSurface = onyxThemeState.m3OnSurface,
                    surfaceVariant = onyxThemeState.m3SurfaceContainerHigh,
                    onSurfaceVariant = onyxThemeState.m3OnSurfaceVariant,
                    surfaceContainerLowest = onyxThemeState.m3SurfaceContainerLowest,
                    surfaceContainerLow = onyxThemeState.m3SurfaceContainerLow,
                    surfaceContainer = onyxThemeState.m3SurfaceContainer,
                    surfaceContainerHigh = onyxThemeState.m3SurfaceContainerHigh,
                    surfaceContainerHighest = onyxThemeState.m3SurfaceContainerHighest,
                    outline = onyxThemeState.m3OutlineVariant,
                    outlineVariant = onyxThemeState.m3OutlineVariant,
                    error = NocturneCoral
                )
            }
        } else if (onyxThemeState.isLightTheme) {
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
    }

    CompositionLocalProvider(
        LocalNocturneAccent provides activeAccent,
        LocalOnyxThemeState provides onyxThemeState
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = activeTypography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            if (capturePending && captureRecordedOnce.compareAndSet(false, true)) {
                                captureLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(captureLayer)
                                captureCompleteSignal.trySend(Unit)
                            } else {
                                drawContent()
                            }
                        }
                ) {
                    content()
                }
                val snapshot = overlaySnapshot
                if (snapshot != null) {
                    Image(
                        bitmap = snapshot,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = overlayAlpha.value.coerceIn(0f, 1f)
                            }
                    )
                }
            }
        }
    }
}

@Immutable
private data class OnyxBackdropGlassVisuals(
    val hazeStyle: HazeStyle,
    val fallbackTint: Color,
    val sheenBrush: Brush,
    val rimBrush: Brush,
    val rimWidth: Dp
)

internal fun buildPureGlassDiagonalRimBrush(
    isLight: Boolean,
    glow: Float,
    accent: Color
): Brush {
    val g = glow.coerceIn(0f, 1f)
    val scale = (0.82f + g * 0.50f).coerceIn(0.78f, 1.32f)
    val accentBlend = ((g - 0.25f) / 0.75f).coerceIn(0f, 1f)

    val neutralTopLeft = if (isLight) {
        Color.White.copy(alpha = (0.86f * scale).coerceIn(0.72f, 0.98f))
    } else {
        Color.White.copy(alpha = (0.52f * scale).coerceIn(0.42f, 0.78f))
    }
    val neutralMid = if (isLight) {
        Color.White.copy(alpha = (0.16f * scale).coerceIn(0.10f, 0.30f))
    } else {
        Color.White.copy(alpha = (0.13f * scale).coerceIn(0.09f, 0.26f))
    }
    val neutralBottomRight = if (isLight) {
        Color.White.copy(alpha = (0.54f * scale).coerceIn(0.44f, 0.80f))
    } else {
        Color.White.copy(alpha = (0.30f * scale).coerceIn(0.24f, 0.52f))
    }

    val topLeft = if (accentBlend <= 0.01f) {
        neutralTopLeft
    } else {
        lerp(
            neutralTopLeft,
            accent.copy(alpha = (neutralTopLeft.alpha + accentBlend * 0.08f).coerceIn(0f, 0.98f)),
            accentBlend * 0.34f
        )
    }
    val mid = if (accentBlend <= 0.01f) {
        neutralMid
    } else {
        lerp(
            neutralMid,
            accent.copy(alpha = (neutralMid.alpha + accentBlend * 0.20f).coerceIn(0f, 0.50f)),
            accentBlend * 0.44f
        )
    }
    val bottomRight = if (accentBlend <= 0.01f) {
        neutralBottomRight
    } else {
        lerp(
            neutralBottomRight,
            accent.copy(alpha = (neutralBottomRight.alpha + accentBlend * 0.22f).coerceIn(0f, 0.72f)),
            accentBlend * 0.48f
        )
    }

    return Brush.linearGradient(
        0.00f to topLeft,
        0.48f to mid,
        1.00f to bottomRight
    )
}

internal fun buildPureGlassTopEdgeSheenBrush(
    isLight: Boolean,
    glow: Float
): Brush {
    val g = glow.coerceIn(0f, 1f)
    val scale = (0.82f + g * 0.46f).coerceIn(0.78f, 1.28f)
    return if (isLight) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.14f to Color.White.copy(alpha = (0.62f * scale).coerceIn(0.45f, 0.92f)),
            0.50f to Color.White.copy(alpha = (0.90f * scale).coerceIn(0.72f, 1.00f)),
            0.86f to Color.White.copy(alpha = (0.62f * scale).coerceIn(0.45f, 0.92f)),
            1.00f to Color.Transparent
        )
    } else {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.14f to Color.White.copy(alpha = (0.36f * scale).coerceIn(0.24f, 0.58f)),
            0.50f to Color.White.copy(alpha = (0.62f * scale).coerceIn(0.44f, 0.84f)),
            0.86f to Color.White.copy(alpha = (0.36f * scale).coerceIn(0.24f, 0.58f)),
            1.00f to Color.Transparent
        )
    }
}

private fun buildOnyxBackdropGlassVisuals(
    theme: OnyxThemeState,
    isModal: Boolean = false
): OnyxBackdropGlassVisuals {
    val isLight = theme.isLightTheme
    val glow = theme.borderGlowIntensity.coerceIn(0f, 1f)
    val accent = theme.accentColor
    val ambient = if (!isLight && theme.appThemePalette.isLightPalette) {
        Color(0xFF1A1D24)
    } else {
        theme.appThemePalette.themeAmbientTint
    }
    val extraGlow = ((glow - 0.35f).coerceAtLeast(0f) / 0.65f).coerceIn(0f, 1f)

    // For AppUiTheme.PURE_GLASS, honor the user's selected HudGlassStyle directly so every preset
    // visibly modulates body tint, blur radius, and sheen while keeping the signature specular rim.
    if (theme.appUiTheme == AppUiTheme.PURE_GLASS) {
        val isAmoled = theme.baseThemeMode == AppBaseThemeMode.AMOLED
        val rimBrush = buildPureGlassDiagonalRimBrush(isLight = isLight, glow = glow, accent = accent)
        val rimWidth = (1.05f + glow * 0.25f).dp.coerceAtLeast(0.75.dp)
        val sheenBrush = if (isLight) {
            Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.24f),
                0.34f to Color.White.copy(alpha = 0.04f),
                1.00f to Color.Transparent
            )
        } else {
            Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.12f),
                0.46f to Color.White.copy(alpha = 0.01f),
                1.00f to Color.White.copy(alpha = 0.06f)
            )
        }

        val baseColor: Color
        val liveTintAlpha: Float
        val fallbackAlpha: Float
        val blurRadiusDp: Float
        when (theme.glassStyle) {
            HudGlassStyle.PURE_GLASS -> {
                baseColor = when {
                    isModal && isLight -> Color(0xFFFFFFFF)
                    isModal && isAmoled -> Color(0xFF090C12)
                    isModal -> Color(0xFF0E1420)
                    isLight -> Color(0xFFFFFFFF)
                    else -> Color(0xFF070A10)
                }
                liveTintAlpha = if (isLight) 0.22f else 0.09f
                fallbackAlpha = if (isModal) 0.78f else (if (isLight) 0.26f else 0.11f)
                blurRadiusDp = 11f
            }
            HudGlassStyle.CRYSTAL_CLEAR_GLASS -> {
                baseColor = if (isLight) {
                    lerp(Color(0xFFFFFFFF), ambient, 0.14f)
                } else {
                    lerp(Color(0xFF090E18), ambient, 0.18f)
                }
                liveTintAlpha = if (isLight) 0.20f else 0.08f
                fallbackAlpha = if (isModal) 0.78f else (if (isLight) 0.24f else 0.10f)
                blurRadiusDp = 12f
            }
            HudGlassStyle.SIMPLE_LIQUID_GLASS -> {
                baseColor = if (isLight) Color(0xFFFFFFFF) else Color(0xFF0A0F18)
                liveTintAlpha = if (isLight) 0.32f else 0.16f
                fallbackAlpha = if (isModal) 0.82f else (if (isLight) 0.36f else 0.20f)
                blurRadiusDp = 14f
            }
            HudGlassStyle.SUSPENDED_LIQUID_GLASS -> {
                baseColor = if (isLight) {
                    lerp(Color(0xFFFFFFFF), ambient, 0.16f)
                } else {
                    lerp(Color(0xFF0A0D14), ambient, 0.22f)
                }
                liveTintAlpha = if (isLight) 0.38f else 0.22f
                fallbackAlpha = if (isModal) 0.82f else (if (isLight) 0.42f else 0.26f)
                blurRadiusDp = 15f
            }
            HudGlassStyle.LIGHT_BLUR -> {
                baseColor = if (isLight) {
                    Color(0xFFF6F9FF)
                } else {
                    lerp(Color(0xFF101624), accent, 0.06f)
                }
                liveTintAlpha = if (isLight) 0.58f else 0.44f
                fallbackAlpha = if (isModal) 0.88f else (if (isLight) 0.62f else 0.48f)
                blurRadiusDp = 18f
            }
            HudGlassStyle.OBSIDIAN_ACRYLIC -> {
                baseColor = if (isLight) {
                    lerp(Color(0xFFF3F6FB), ambient, 0.18f)
                } else {
                    lerp(Color(0xFF0A0D14), ambient, 0.24f)
                }
                liveTintAlpha = if (isLight) 0.68f else 0.60f
                fallbackAlpha = if (isModal) 0.90f else (if (isLight) 0.72f else 0.66f)
                blurRadiusDp = 16f
            }
            HudGlassStyle.ULTRA_TRANSPARENT -> {
                baseColor = if (isLight) Color(0xFFEEF2F8) else Color(0xFF0F141E)
                liveTintAlpha = if (isLight) 0.46f else 0.34f
                fallbackAlpha = if (isModal) 0.84f else (if (isLight) 0.50f else 0.38f)
                blurRadiusDp = 8f
            }
            HudGlassStyle.DEEP_OBSIDIAN -> {
                baseColor = if (isLight) Color(0xFFCBD4E2) else Color(0xFF090C11)
                liveTintAlpha = if (isLight) 0.52f else 0.62f
                fallbackAlpha = if (isModal) 0.90f else (if (isLight) 0.56f else 0.68f)
                blurRadiusDp = 14f
            }
            HudGlassStyle.MATERIAL_TONAL -> {
                baseColor = if (isModal) theme.m3SurfaceContainerHigh else theme.m3SurfaceContainer
                liveTintAlpha = 1f
                fallbackAlpha = 1f
                blurRadiusDp = 0f
            }
            HudGlassStyle.STRAHL_GLASS -> {
                baseColor = if (isLight) Color(0xFFFAF7F0) else Color(0xFF1B202E)
                liveTintAlpha = if (isLight) 0.84f else 0.78f
                fallbackAlpha = if (isModal) (if (isLight) 0.94f else 0.92f) else liveTintAlpha
                blurRadiusDp = 0f
            }
        }
        return OnyxBackdropGlassVisuals(
            hazeStyle = HazeStyle(
                backgroundColor = baseColor.copy(alpha = liveTintAlpha),
                tint = HazeTint(color = baseColor.copy(alpha = liveTintAlpha)),
                blurRadius = blurRadiusDp.dp,
                noiseFactor = 0f
            ),
            fallbackTint = baseColor.copy(alpha = fallbackAlpha),
            sheenBrush = sheenBrush,
            rimBrush = rimBrush,
            rimWidth = rimWidth
        )
    }

    val effectiveGlassStyle = theme.glassStyle
    return when (effectiveGlassStyle) {
        HudGlassStyle.SIMPLE_LIQUID_GLASS -> {
            // Pure floating translucent liquid-glass bottom navigation pill tinted from Style 1's theme palette
            val baseColor = theme.glassElevatedColor
            val liveTintAlpha = (if (isLight) 0.24f else 0.18f).coerceIn(0f, 1f)
            val fallbackAlpha = (if (isLight) 0.34f else 0.24f).coerceIn(0f, 1f)
            val sheenBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = (if (isLight) 0.28f else 0.11f).coerceIn(0f, 1f)),
                0.38f to Color.White.copy(alpha = (if (isLight) 0.05f else 0.02f).coerceIn(0f, 1f)),
                1.00f to Color.Transparent
            )
            val dockRimColor = theme.dockBorderColor

            OnyxBackdropGlassVisuals(
                hazeStyle = HazeStyle(
                    backgroundColor = baseColor.copy(alpha = (if (isLight) 0.30f else 0.22f).coerceIn(0f, 1f)),
                    tint = HazeTint(color = baseColor.copy(alpha = liveTintAlpha)),
                    blurRadius = 16.dp.coerceAtLeast(0.dp),
                    noiseFactor = 0f
                ),
                fallbackTint = baseColor.copy(alpha = fallbackAlpha),
                sheenBrush = sheenBrush,
                rimBrush = Brush.verticalGradient(
                    0.00f to dockRimColor,
                    1.00f to dockRimColor
                ),
                rimWidth = theme.dockBorderWidth.coerceAtLeast(0.5.dp)
            )
        }

        HudGlassStyle.CRYSTAL_CLEAR_GLASS -> {
            val baseColor = if (isLight) {
                lerp(Color(0xFFFFFFFF), ambient, 0.10f)
            } else {
                lerp(Color(0xFF0A0D14), ambient, 0.18f)
            }
            val liveTintAlpha = (if (isLight) 0.48f else 0.32f).coerceIn(0f, 1f)
            val fallbackAlpha = (if (isModal) (if (isLight) 0.84f else 0.78f) else (if (isLight) 0.64f else 0.46f)).coerceIn(0f, 1f)
            val sheenBrush = Brush.linearGradient(
                0.00f to Color.White.copy(alpha = (if (isLight) 0.38f else 0.14f).coerceIn(0f, 1f)),
                0.50f to Color.Transparent,
                1.00f to accent.copy(alpha = (if (isLight) 0.08f else 0.07f).coerceIn(0f, 1f))
            )
            val neutralTopLeft = if (isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.32f)
            val neutralMid = if (isLight) Color(0xFF1E2430).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.16f)
            val neutralBottomRight = if (isLight) Color(0xFF1E2430).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f)
            val rimTopLeft = if (glow <= 0.01f) {
                neutralTopLeft
            } else {
                lerp(
                    neutralTopLeft,
                    accent.copy(alpha = (neutralTopLeft.alpha + glow * 0.24f).coerceIn(0f, 0.92f)),
                    (glow * 0.45f).coerceIn(0f, 1f)
                )
            }
            val rimMid = if (glow <= 0.01f) {
                neutralMid
            } else {
                lerp(
                    neutralMid,
                    accent.copy(alpha = (neutralMid.alpha + glow * 0.28f).coerceIn(0f, 0.65f)),
                    (glow * 0.52f).coerceIn(0f, 1f)
                )
            }
            val rimBottomRight = if (glow <= 0.01f) {
                neutralBottomRight
            } else {
                lerp(
                    neutralBottomRight,
                    accent.copy(alpha = (neutralBottomRight.alpha + glow * 0.36f).coerceIn(0f, 0.75f)),
                    (glow * 0.68f).coerceIn(0f, 1f)
                )
            }

            OnyxBackdropGlassVisuals(
                hazeStyle = HazeStyle(
                    backgroundColor = baseColor.copy(alpha = (if (isLight) 0.72f else 0.56f).coerceIn(0f, 1f)),
                    tint = HazeTint(color = baseColor.copy(alpha = liveTintAlpha)),
                    blurRadius = 13.dp.coerceAtLeast(0.dp),
                    noiseFactor = 0f
                ),
                fallbackTint = baseColor.copy(alpha = fallbackAlpha),
                sheenBrush = sheenBrush,
                rimBrush = Brush.linearGradient(
                    0.00f to rimTopLeft,
                    0.50f to rimMid,
                    1.00f to rimBottomRight
                ),
                rimWidth = (1.0f + extraGlow * 0.25f).dp.coerceAtLeast(0.5.dp)
            )
        }

        HudGlassStyle.OBSIDIAN_ACRYLIC -> {
            val baseColor = if (isLight) {
                lerp(Color(0xFFF7F8FA), ambient, 0.16f)
            } else {
                lerp(Color(0xFF0A0C12), ambient, 0.26f)
            }
            val liveTintAlpha = (if (isLight) 0.77f else 0.67f).coerceIn(0f, 1f)
            val fallbackAlpha = (if (isModal) (if (isLight) 0.92f else 0.90f) else (if (isLight) 0.84f else 0.76f)).coerceIn(0f, 1f)
            val sheenBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = (if (isLight) 0.26f else 0.07f).coerceIn(0f, 1f)),
                0.42f to Color.Transparent,
                1.00f to Color.Transparent
            )
            val neutralTop = if (isLight) Color.White.copy(alpha = 0.76f) else Color.White.copy(alpha = 0.16f)
            val neutralBottom = if (isLight) Color(0xFF1E2430).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f)
            val rimTop = if (glow <= 0.01f) {
                neutralTop
            } else {
                lerp(
                    neutralTop,
                    accent.copy(alpha = (neutralTop.alpha + glow * 0.22f).coerceIn(0f, 0.82f)),
                    (glow * 0.36f).coerceIn(0f, 1f)
                )
            }
            val rimBottom = if (glow <= 0.01f) {
                neutralBottom
            } else {
                val accentBottomAlpha = (0.14f + glow * 0.34f).coerceIn(0f, 0.58f)
                lerp(
                    neutralBottom,
                    accent.copy(alpha = accentBottomAlpha),
                    (0.55f + glow * 0.45f).coerceIn(0f, 1f)
                )
            }

            OnyxBackdropGlassVisuals(
                hazeStyle = HazeStyle(
                    backgroundColor = baseColor.copy(alpha = (if (isLight) 0.88f else 0.84f).coerceIn(0f, 1f)),
                    tint = HazeTint(color = baseColor.copy(alpha = liveTintAlpha)),
                    blurRadius = 18.dp.coerceAtLeast(0.dp),
                    noiseFactor = 0f
                ),
                fallbackTint = baseColor.copy(alpha = fallbackAlpha),
                sheenBrush = sheenBrush,
                rimBrush = Brush.verticalGradient(
                    0.00f to rimTop,
                    1.00f to rimBottom
                ),
                rimWidth = (1.0f + extraGlow * 0.25f).dp.coerceAtLeast(0.5.dp)
            )
        }

        HudGlassStyle.PURE_GLASS -> {
            val isAmoled = theme.baseThemeMode == AppBaseThemeMode.AMOLED
            val baseColor = when {
                isModal && isLight -> Color(0xFFFFFFFF)
                isModal && isAmoled -> Color(0xFF090C12)
                isModal -> Color(0xFF0E131D)
                isLight -> Color(0xFFFFFFFF)
                else -> Color.Black
            }
            val liveTintAlpha = (if (isLight) 0.56f else 0.26f).coerceIn(0f, 1f)
            val fallbackAlpha = (if (isModal) {
                when {
                    isLight -> 0.90f
                    isAmoled -> 0.90f
                    else -> 0.88f
                }
            } else {
                when {
                    isLight -> 0.56f
                    isAmoled -> 0.44f
                    else -> 0.42f
                }
            }).coerceIn(0f, 1f)

            // Crisp curved liquid-crystal gloss sheen
            val sheenBrush = if (isLight) {
                Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.34f),
                    0.35f to Color.White.copy(alpha = 0.06f),
                    1.00f to Color.Transparent
                )
            } else {
                Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.14f),
                    0.48f to Color.White.copy(alpha = 0.02f),
                    1.00f to Color.White.copy(alpha = 0.08f)
                )
            }

            // Signature curved glass bevel rim modulated smoothly by Glass Border Glow Intensity
            val rimScale = (0.72f + glow * 0.56f).coerceIn(0.65f, 1.18f)
            val neutralTopLeft = if (isLight) {
                Color.White.copy(alpha = (0.90f * rimScale).coerceIn(0.65f, 0.98f))
            } else {
                Color.White.copy(alpha = (0.60f * rimScale).coerceIn(0.42f, 0.82f))
            }
            val neutralMid = if (isLight) {
                Color.White.copy(alpha = (0.35f * rimScale).coerceIn(0.20f, 0.55f))
            } else {
                Color.White.copy(alpha = (0.14f * rimScale).coerceIn(0.08f, 0.28f))
            }
            val neutralBottomRight = if (isLight) {
                Color.White.copy(alpha = (0.70f * rimScale).coerceIn(0.48f, 0.88f))
            } else {
                Color.White.copy(alpha = (0.36f * rimScale).coerceIn(0.22f, 0.56f))
            }

            val rimTopLeft = if (glow <= 0.36f) {
                neutralTopLeft
            } else {
                lerp(
                    neutralTopLeft,
                    accent.copy(alpha = neutralTopLeft.alpha),
                    (extraGlow * 0.28f).coerceIn(0f, 0.32f)
                )
            }
            val rimMid = if (glow <= 0.36f) {
                neutralMid
            } else {
                lerp(
                    neutralMid,
                    accent.copy(alpha = (neutralMid.alpha + extraGlow * 0.14f).coerceIn(0f, 0.45f)),
                    (extraGlow * 0.34f).coerceIn(0f, 0.38f)
                )
            }
            val rimBottomRight = if (glow <= 0.36f) {
                neutralBottomRight
            } else {
                lerp(
                    neutralBottomRight,
                    accent.copy(alpha = (neutralBottomRight.alpha + extraGlow * 0.18f).coerceIn(0f, 0.65f)),
                    (extraGlow * 0.38f).coerceIn(0f, 0.42f)
                )
            }

            OnyxBackdropGlassVisuals(
                hazeStyle = HazeStyle(
                    backgroundColor = baseColor.copy(alpha = (if (isLight) 0.56f else 0.26f).coerceIn(0f, 1f)),
                    tint = HazeTint(color = baseColor.copy(alpha = liveTintAlpha)),
                    blurRadius = 12.dp,
                    noiseFactor = 0f
                ),
                fallbackTint = baseColor.copy(alpha = fallbackAlpha),
                sheenBrush = sheenBrush,
                rimBrush = Brush.linearGradient(
                    0.00f to rimTopLeft,
                    0.48f to rimMid,
                    1.00f to rimBottomRight
                ),
                rimWidth = 1.25.dp
            )
        }

        HudGlassStyle.STRAHL_GLASS -> {
            // Lightweight 144 Hz frosted linen (Light) / moonlit twilight frost (Dark) — zero heavy blur recomposition
            val baseColor = if (isLight) Color(0xFFFAF7F0) else Color(0xFF1B202E)
            val tintAlpha = if (isModal) {
                if (isLight) 0.94f else 0.92f
            } else {
                if (isLight) 0.84f else 0.78f
            }
            val topSheenColor = if (isLight) {
                Color(0xFF79B4D2).copy(alpha = 0.18f)
            } else {
                Color(0xFF8EC5E2).copy(alpha = 0.12f)
            }
            val rimColor = if (isLight) {
                Color(0xFFDFD4BE)
            } else {
                Color(0x42DDB668)
            }
            OnyxBackdropGlassVisuals(
                hazeStyle = HazeStyle(
                    backgroundColor = baseColor.copy(alpha = tintAlpha),
                    tint = HazeTint(color = baseColor.copy(alpha = tintAlpha)),
                    blurRadius = 0.dp,
                    noiseFactor = 0f
                ),
                fallbackTint = baseColor.copy(alpha = tintAlpha),
                sheenBrush = Brush.verticalGradient(
                    0.00f to topSheenColor,
                    0.28f to Color.Transparent,
                    1.00f to Color.Transparent
                ),
                rimBrush = Brush.verticalGradient(
                    0.00f to rimColor,
                    1.00f to rimColor
                ),
                rimWidth = 1.0.dp
            )
        }

        // Default backdrop glass spec: SUSPENDED_LIQUID_GLASS
        else -> {
            val baseColor = if (isLight) {
                lerp(Color(0xFFFFFFFF), ambient, 0.14f)
            } else {
                lerp(Color(0xFF0A0D14), ambient, 0.22f)
            }
            val liveTintAlpha = (if (isLight) 0.62f else 0.46f).coerceIn(0f, 1f)
            val fallbackAlpha = (if (isModal) (if (isLight) 0.88f else 0.84f) else (if (isLight) 0.74f else 0.60f)).coerceIn(0f, 1f)
            val sheenBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = (if (isLight) 0.34f else 0.09f).coerceIn(0f, 1f)),
                0.45f to Color.Transparent,
                1.00f to Color.Transparent
            )
            val neutralTop = if (isLight) Color.White.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.24f)
            val neutralBottom = if (isLight) Color(0xFF1E2430).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f)
            val rimTop = if (glow <= 0.01f) {
                neutralTop
            } else {
                lerp(
                    neutralTop,
                    accent.copy(alpha = (neutralTop.alpha + glow * 0.28f).coerceIn(0f, 0.88f)),
                    (glow * 0.48f).coerceIn(0f, 1f)
                )
            }
            val rimBottom = if (glow <= 0.01f) {
                neutralBottom
            } else {
                lerp(
                    neutralBottom,
                    accent.copy(alpha = (neutralBottom.alpha + glow * 0.34f).coerceIn(0f, 0.70f)),
                    (glow * 0.64f).coerceIn(0f, 1f)
                )
            }

            OnyxBackdropGlassVisuals(
                hazeStyle = HazeStyle(
                    backgroundColor = baseColor.copy(alpha = (if (isLight) 0.78f else 0.68f).coerceIn(0f, 1f)),
                    tint = HazeTint(color = baseColor.copy(alpha = liveTintAlpha)),
                    blurRadius = 16.dp.coerceAtLeast(0.dp),
                    noiseFactor = 0f
                ),
                fallbackTint = baseColor.copy(alpha = fallbackAlpha),
                sheenBrush = sheenBrush,
                rimBrush = Brush.verticalGradient(
                    0.00f to rimTop,
                    1.00f to rimBottom
                ),
                rimWidth = (0.9f + extraGlow * 0.25f).dp.coerceAtLeast(0.5.dp)
            )
        }
    }
}

/**
 * Shared Onyx glass surface modifier.
 * - For the 3 opaque-backed styles (Smoked Charcoal, Deep Frosted Glass, Ultra-Minimal Matte):
 *   preserves exact existing background + border visuals 100% untouched.
 * - For the 4 floating backdrop glass styles (Simple Liquid Glass, Suspended Liquid Glass,
 *   Crystal Clear Glass, Obsidian Acrylic): applies live Haze backdrop blur when
 *   [useLiveBackdropBlur] is true and a [LocalOnyxHazeState] is provided (NEVER blurring
 *   foreground icons/text), plus vertical sheen and hairline rim gradient respecting
 *   Glass Border Glow Intensity.
 */
fun resolveSolidFallbackSurfaceColor(
    theme: OnyxThemeState,
    isModal: Boolean = false,
    isDock: Boolean = false,
    isElevated: Boolean = false
): Color {
    val isLight = theme.isLightTheme
    val isAmoled = theme.baseThemeMode == AppBaseThemeMode.AMOLED
    val palette = theme.appThemePalette
    if (theme.isPureGlassActive) {
        return when {
            isLight && (isModal || isDock || isElevated) -> Color(0xFFFFFFFF)
            isLight -> Color(0xFFF6F8FC)
            isAmoled && (isModal || isDock || isElevated) -> Color(0xFF0B0E14)
            isAmoled -> Color(0xFF080A0F)
            isModal || isDock || isElevated -> Color(0xFF121824)
            else -> Color(0xFF0E131D)
        }
    }
    if (palette.isWireframe) {
        return when {
            isModal -> theme.modalSurfaceColor
            isDock || isElevated -> theme.glassElevatedColor
            else -> theme.glassSurfaceColor
        }
    }
    return when {
        isModal -> theme.modalSurfaceColor.copy(alpha = 1f)
        isDock || isElevated -> palette.surfaceElevated.copy(alpha = 1f)
        else -> palette.surfaceCard.copy(alpha = 1f)
    }
}

fun resolveSolidFallbackBorderColor(theme: OnyxThemeState): Color {
    if (theme.isPureGlassActive) {
        return when {
            theme.isLightTheme -> Color(0xFF1B2433).copy(alpha = 0.14f)
            theme.baseThemeMode == AppBaseThemeMode.AMOLED -> Color.White.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.16f)
        }
    }
    if (theme.appThemePalette.isWireframe) {
        return theme.glassBorderColor
    }
    return if (theme.isLightTheme) {
        theme.appThemePalette.surfaceBorder.copy(alpha = 0.85f)
    } else {
        theme.appThemePalette.surfaceBorder.copy(alpha = 0.65f)
    }
}

@Composable
fun Modifier.onyxGlassSurface(
    shape: Shape,
    theme: OnyxThemeState = LocalOnyxThemeState.current,
    useLiveBackdropBlur: Boolean = false,
    blurEnabled: Boolean = true,
    isElevated: Boolean = false,
    isDock: Boolean = false,
    isModal: Boolean = false
): Modifier {
    if (theme.isMaterialTonalSurfaceActive) {
        val tonalFill = when {
            isModal || isDock || isElevated -> theme.m3SurfaceContainerHigh
            theme.baseThemeMode == AppBaseThemeMode.AMOLED -> theme.m3SurfaceContainerLow
            else -> theme.m3SurfaceContainer
        }
        val needsSubtleHairline = (isDock || isModal) &&
            (theme.isLightTheme || theme.baseThemeMode == AppBaseThemeMode.AMOLED)
        return this
            .clip(shape)
            .background(tonalFill)
            .then(
                if (needsSubtleHairline) {
                    Modifier.border(0.75.dp, theme.m3OutlineVariant.copy(alpha = 0.25f), shape)
                } else {
                    Modifier
                }
            )
    }
    if (theme.isStrahlGlassActive) {
        val fill = if (theme.enableBackdropBlur) {
            when {
                isModal -> if (theme.isLightTheme) Color(0xFFFAF7F0).copy(alpha = 0.94f) else Color(0xFF1B202E).copy(alpha = 0.92f)
                else -> if (theme.isLightTheme) Color(0xFFFAF7F0).copy(alpha = 0.84f) else Color(0xFF1B202E).copy(alpha = 0.78f)
            }
        } else {
            if (theme.isLightTheme) Color(0xFFFAF7F0) else Color(0xFF1B202E)
        }
        val rim = if (theme.isLightTheme) Color(0xFFDFD4BE) else Color(0x42DDB668)
        val topSheen = if (theme.enableBackdropBlur) {
            Brush.verticalGradient(
                0.00f to if (theme.isLightTheme) Color(0xFF79B4D2).copy(alpha = 0.18f) else Color(0xFF8EC5E2).copy(alpha = 0.12f),
                0.26f to Color.Transparent,
                1.00f to Color.Transparent
            )
        } else {
            null
        }
        return this
            .clip(shape)
            .background(fill)
            .then(if (topSheen != null) Modifier.background(topSheen) else Modifier)
            .border(1.dp, rim, shape)
    }
    val useFloatingBackdrop = theme.isPureGlassActive ||
        theme.glassStyle.isBackdropGlass ||
        (isDock && theme.glassStyle == HudGlassStyle.SIMPLE_LIQUID_GLASS)
    if (!theme.enableBackdropBlur && useFloatingBackdrop && !theme.appThemePalette.isWireframe) {
        val solidFill = resolveSolidFallbackSurfaceColor(
            theme = theme,
            isModal = isModal,
            isDock = isDock,
            isElevated = isElevated
        )
        val flatBorder = resolveSolidFallbackBorderColor(theme)
        return this
            .clip(shape)
            .background(solidFill)
            .border(1.dp, flatBorder, shape)
    }
    if (!useFloatingBackdrop) {
        val fill = when {
            isModal -> theme.modalSurfaceColor
            isDock || isElevated -> theme.glassElevatedColor
            else -> theme.glassSurfaceColor
        }
        val borderW = if (isDock) theme.dockBorderWidth else theme.glassBorderWidth
        val borderC = if (isDock) theme.dockBorderColor else theme.glassBorderColor
        return this
            .clip(shape)
            .background(fill)
            .border(borderW, borderC, shape)
    }

    // Keep live backdrop blur strictly off full-screen/sliding modal sheets in Pure Glass
    // to prevent left-edge recession sampling seams and per-frame slide re-blurring.
    val allowLiveBlur = theme.enableBackdropBlur && useLiveBackdropBlur && !(isModal && theme.isPureGlassActive)
    val hazeState = if (allowLiveBlur) LocalOnyxHazeState.current else null
    val isPureGlassLightOuterHairline = theme.isPureGlassActive && theme.isLightTheme && !isModal && theme.enableBackdropBlur
    val visuals = remember(
        theme.appUiTheme,
        theme.glassStyle,
        theme.baseThemeMode,
        theme.isLightTheme,
        theme.accentColor,
        theme.borderGlowIntensity,
        theme.appThemePalette.themeAmbientTint,
        theme.glassElevatedColor,
        theme.dockBorderColor,
        theme.dockBorderWidth,
        isModal
    ) {
        buildOnyxBackdropGlassVisuals(theme = theme, isModal = isModal)
    }

    return if (hazeState != null) {
        this
            .then(
                if (isPureGlassLightOuterHairline) {
                    Modifier.border(0.6.dp, Color.Black.copy(alpha = 0.10f), shape)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .hazeEffect(state = hazeState, style = visuals.hazeStyle) {
                inputScale = HazeInputScale.Fixed(0.5f)
                this.blurEnabled = blurEnabled
            }
            .background(visuals.sheenBrush)
            .border(visuals.rimWidth, visuals.rimBrush, shape)
    } else {
        this
            .then(
                if (isPureGlassLightOuterHairline) {
                    Modifier.border(0.6.dp, Color.Black.copy(alpha = 0.10f), shape)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(visuals.fallbackTint)
            .background(visuals.sheenBrush)
            .border(visuals.rimWidth, visuals.rimBrush, shape)
    }
}

/**
 * Video-player safe glass surface modifier (NEVER attaches Haze backdrop blur over hardware SurfaceView).
 * - For the 3 opaque-backed styles: preserves [fallbackFill] + [fallbackBorderColor] 100% untouched.
 * - For the 4 floating glass styles: renders crisp translucent tinted glass + sheen + hairline rim gradient.
 */
@Composable
fun Modifier.onyxPlayerGlassSurface(
    shape: Shape,
    fallbackFill: Color,
    fallbackBorderWidth: Dp,
    fallbackBorderColor: Color,
    theme: OnyxThemeState = LocalOnyxThemeState.current
): Modifier {
    if (theme.isMaterialTonalSurfaceActive) {
        return this
            .clip(shape)
            .background(theme.m3SurfaceContainerHigh)
    }
    if (theme.isStrahlGlassActive) {
        val fill = if (theme.enableBackdropBlur) Color(0xFF1B202E).copy(alpha = 0.78f) else Color(0xFF1B202E)
        val topSheen = if (theme.enableBackdropBlur) {
            Brush.verticalGradient(
                0.00f to Color(0xFF8EC5E2).copy(alpha = 0.12f),
                0.28f to Color.Transparent,
                1.00f to Color.Transparent
            )
        } else {
            null
        }
        return this
            .clip(shape)
            .background(fill)
            .then(if (topSheen != null) Modifier.background(topSheen) else Modifier)
            .border(1.dp, Color(0x42DDB668), shape)
    }
    if (!theme.glassStyle.isBackdropGlass) {
        return this
            .clip(shape)
            .background(fallbackFill)
            .border(fallbackBorderWidth, fallbackBorderColor, shape)
    }
    if (!theme.enableBackdropBlur && !theme.appThemePalette.isWireframe) {
        return this
            .clip(shape)
            .background(resolveSolidFallbackSurfaceColor(theme = theme, isModal = true))
            .border(1.dp, resolveSolidFallbackBorderColor(theme), shape)
    }
    val visuals = remember(
        theme.appUiTheme,
        theme.glassStyle,
        theme.baseThemeMode,
        theme.isLightTheme,
        theme.accentColor,
        theme.borderGlowIntensity,
        theme.appThemePalette.themeAmbientTint,
        theme.glassElevatedColor,
        theme.dockBorderColor,
        theme.dockBorderWidth
    ) {
        buildOnyxBackdropGlassVisuals(theme = theme, isModal = true)
    }
    return this
        .clip(shape)
        .background(visuals.fallbackTint)
        .background(visuals.sheenBrush)
        .border(visuals.rimWidth, visuals.rimBrush, shape)
}

/**
 * Subtle studio ambient radial blooms rendered STRICTLY for [AppUiTheme.PURE_GLASS]
 * in Dark and Light modes. AMOLED remains pure pitch-black `#000000` with zero lift,
 * and all other 7 App Themes are untouched.
 */
fun Modifier.onyxPureGlassCanvasBackdrop(theme: OnyxThemeState): Modifier {
    if (theme.appUiTheme != AppUiTheme.PURE_GLASS || theme.baseThemeMode == AppBaseThemeMode.AMOLED) {
        return this
    }
    val isLight = theme.isLightTheme
    return this.drawWithCache {
        val w = size.width
        val h = size.height
        val bloomA = Brush.radialGradient(
            colors = if (isLight) {
                listOf(Color(0x4738BDF8), Color(0x0038BDF8))
            } else {
                listOf(Color(0x2838BDF8), Color(0x00000000))
            },
            center = Offset(w * 0.16f, h * 0.12f),
            radius = maxOf(w, h) * 0.58f
        )
        val bloomB = Brush.radialGradient(
            colors = if (isLight) {
                listOf(Color(0x3BA78BFA), Color(0x00A78BFA))
            } else {
                listOf(Color(0x22A78BFA), Color(0x00000000))
            },
            center = Offset(w * 0.88f, h * 0.44f),
            radius = maxOf(w, h) * 0.56f
        )
        val bloomC = Brush.radialGradient(
            colors = if (isLight) {
                listOf(Color(0x42FFFFFF), Color(0x00FFFFFF))
            } else {
                listOf(Color(0x1C38BDF8), Color(0x00000000))
            },
            center = Offset(w * 0.28f, h * 0.84f),
            radius = maxOf(w, h) * 0.58f
        )
        onDrawBehind {
            drawRect(bloomA)
            drawRect(bloomB)
            drawRect(bloomC)
        }
    }
}


