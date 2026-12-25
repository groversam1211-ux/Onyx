package com.example

import androidx.compose.ui.graphics.Color
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.NocturneGlobalSettings
import com.example.ui.library.extractDominantHueSeedArgb
import com.example.ui.theme.computeOnyxThemeState
import com.example.ui.theme.resolveAppThemePalette
import com.example.ui.theme.resolveM3eAdaptiveFabColors
import com.example.ui.theme.resolveM3eFolderPastelPair
import com.example.ui.theme.resolveMaterialTonalTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaterialExpressivePass6Test {

    private fun hslOf(color: Color): Pair<Float, Float> {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta < 0.0001f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f)).coerceAtLeast(0.0001f)
        }
        return s to l
    }

    private fun makeM3eThemeState(mode: AppBaseThemeMode) = computeOnyxThemeState(
        settings = NocturneGlobalSettings(
            baseThemeMode = mode,
            appUiTheme = AppUiTheme.MATERIAL_EXPRESSIVE,
            accentTheme = AccentThemeOption.CYAN_ICE
        ),
        palette = resolveAppThemePalette(
            mode = mode,
            theme = AppUiTheme.MATERIAL_EXPRESSIVE,
            materialTonalTokens = resolveMaterialTonalTokens(
                context = null,
                mode = mode,
                accentOption = AccentThemeOption.CYAN_ICE
            )
        ),
        materialTonalTokens = resolveMaterialTonalTokens(
            context = null,
            mode = mode,
            accentOption = AccentThemeOption.CYAN_ICE
        )
    )

    private fun hueOf(color: Color): Float {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val delta = maxC - minC
        if (delta < 0.001f) return 0f
        val raw = when (maxC) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return ((raw % 360f) + 360f) % 360f
    }

    @Test
    fun `folder pastel harmonizer produces juicy Pass 7 tonal bounds and hue-matched titles across light dark and amoled`() {
        val vibrantSeeds = listOf(
            Color(0xFFFF0033), // neon red
            Color(0xFFFFAA00), // bright amber
            Color(0xFF00FF66), // neon green
            Color(0xFF00E5FF), // neon cyan
            Color(0xFF2962FF), // electric blue
            Color(0xFFD500F9)  // vivid magenta
        )

        val lightTheme = makeM3eThemeState(AppBaseThemeMode.LIGHT)
        for (seed in vibrantSeeds) {
            val pair = resolveM3eFolderPastelPair(seed, lightTheme, fallbackKey = "telegram")
            val (frontS, frontL) = hslOf(pair.frontSurface)
            val (backS, backL) = hslOf(pair.backSurface)
            val (titleS, titleL) = hslOf(pair.titleColor)
            val (subS, subL) = hslOf(pair.subtitleColor)
            assertTrue("Light front L=$frontL S=$frontS", frontL in 0.855f..0.89f && frontS in 0.45f..0.65f)
            assertTrue("Light back L=$backL S=$backS", backL in 0.79f..0.83f && backS in 0.48f..0.65f)
            assertTrue("Light title L=$titleL S=$titleS", titleL in 0.16f..0.21f && titleS in 0.50f..0.70f)
            assertTrue("Light subtitle L=$subL S=$subS", subL in 0.28f..0.35f && subS in 0.40f..0.58f)
            assertTrue("Light backwall must be deeper than front sleeve", backL < frontL)
            assertTrue("Light title must be deeper than subtitle", titleL < subL)
        }

        for (mode in listOf(AppBaseThemeMode.DARK, AppBaseThemeMode.AMOLED)) {
            val theme = makeM3eThemeState(mode)
            for (seed in vibrantSeeds) {
                val pair = resolveM3eFolderPastelPair(seed, theme, fallbackKey = "telegram")
                val (frontS, frontL) = hslOf(pair.frontSurface)
                val (backS, backL) = hslOf(pair.backSurface)
                val (titleS, titleL) = hslOf(pair.titleColor)
                val (subS, subL) = hslOf(pair.subtitleColor)
                assertTrue("$mode front L=$frontL S=$frontS", frontL in 0.19f..0.23f && frontS in 0.38f..0.54f)
                assertTrue("$mode back L=$backL S=$backS", backL in 0.12f..0.15f && backS in 0.34f..0.48f)
                assertTrue("$mode title L=$titleL S=$titleS", titleL in 0.90f..0.94f && titleS in 0.32f..0.48f)
                assertTrue("$mode subtitle L=$subL S=$subS", subL in 0.76f..0.82f && subS in 0.28f..0.44f)
                assertTrue("$mode backwall must be deeper than front sleeve", backL < frontL)
                assertTrue("$mode title must be brighter than subtitle", titleL > subL)
            }
        }
    }

    @Test
    fun `neutral or uncached folders cycle deterministically through 5-hue pastel fallback when fallbackKey given`() {
        val neutralSeeds = listOf(null, Color(0xFF808080), Color(0xFF141414), Color(0xFFF2F2F2))
        val lightTheme = makeM3eThemeState(AppBaseThemeMode.LIGHT)
        for (seed in neutralSeeds) {
            val pairWithKey = resolveM3eFolderPastelPair(seed, lightTheme, fallbackKey = "Telegram")
            val (frontS, frontL) = hslOf(pairWithKey.frontSurface)
            assertTrue("Fallback pastel L=$frontL S=$frontS", frontL in 0.855f..0.89f && frontS in 0.45f..0.65f)
            assertNotEquals("Fallback pastel must not be stark white", Color.White, pairWithKey.frontSurface)
            assertEquals(
                "Same folder key must always resolve same pastel",
                pairWithKey,
                resolveM3eFolderPastelPair(seed, lightTheme, fallbackKey = "Telegram")
            )
        }

        // Without fallbackKey, preserves standard M3E tonal fallback
        for (mode in AppBaseThemeMode.entries) {
            val theme = makeM3eThemeState(mode)
            val expectedFront = if (theme.isLightTheme) theme.m3SurfaceContainerLowest else theme.m3SurfaceContainerHigh
            val expectedBack = theme.m3SurfaceContainer
            for (seed in neutralSeeds) {
                val pair = resolveM3eFolderPastelPair(seed, theme, fallbackKey = null)
                assertEquals("$mode seed=$seed front", expectedFront, pair.frontSurface)
                assertEquals("$mode seed=$seed back", expectedBack, pair.backSurface)
                assertEquals("$mode seed=$seed title", theme.m3OnSurface, pair.titleColor)
                assertEquals("$mode seed=$seed subtitle", theme.m3OnSurfaceVariant, pair.subtitleColor)
            }
        }
    }

    @Test
    fun `dominant hue histogram extracts crimson subject on dark background instead of grey or green`() {
        // Simulate a dark letterboxed thumbnail (80% black/charcoal, 12% white text, 8% crimson logo)
        val pixels = IntArray(1000) { idx ->
            when {
                idx < 650 -> 0xFF0A0A0D.toInt() // dark border/letterbox
                idx < 800 -> 0xFF28282C.toInt() // dark charcoal background
                idx < 920 -> 0xFFF2F2F4.toInt() // bright neutral text
                else -> 0xFFDC1E3C.toInt()      // crimson subject accent (hue ~ 351°)
            }
        }
        val argb = extractDominantHueSeedArgb(pixels)
        assertNotNull("Chromatic crimson accent must not fall back to neutral", argb)
        val seed = Color(argb!!)
        val hue = hueOf(seed)
        val distToRed = minOf(hue, 360f - hue)
        assertTrue("Expected crimson/red hue near 351°/0°, got $hue°", distToRed <= 25f)

        val lightTheme = makeM3eThemeState(AppBaseThemeMode.LIGHT)
        val pair = resolveM3eFolderPastelPair(seed, lightTheme, fallbackKey = "Telegram")
        val frontHue = hueOf(pair.frontSurface)
        val frontDistToRed = minOf(frontHue, 360f - frontHue)
        assertTrue("Telegram crimson front sleeve must stay blush/red, got $frontHue°", frontDistToRed <= 25f)

        // Genuinely monochrome frame returns null so fallback pastel cycle activates
        val monoPixels = IntArray(500) { idx -> if (idx % 2 == 0) 0xFF1A1A1A.toInt() else 0xFFD0D0D0.toInt() }
        assertNull("Monochrome frame must return null", extractDominantHueSeedArgb(monoPixels))
    }

    @Test
    fun `adaptive resume fab enforces perceptual tone bounds and falls back on neutral seeds`() {
        val vibrantSeeds = listOf(
            Color(0xFFFF0033),
            Color(0xFFFFFF00),
            Color(0xFF00FF88),
            Color(0xFF00E5FF),
            Color(0xFF6200EA)
        )

        val lightTheme = makeM3eThemeState(AppBaseThemeMode.LIGHT)
        for (seed in vibrantSeeds) {
            val (bg, icon) = resolveM3eAdaptiveFabColors(seed, lightTheme)
            val (s, l) = hslOf(bg)
            assertTrue("Light FAB bg L=$l S=$s", l in 0.37f..0.42f && s in 0.50f..0.68f)
            assertEquals("Light FAB icon must be pure white", Color(0xFFFFFFFF), icon)
        }
        assertEquals(lightTheme.m3Primary to lightTheme.m3OnPrimary, resolveM3eAdaptiveFabColors(null, lightTheme))
        assertEquals(lightTheme.m3Primary to lightTheme.m3OnPrimary, resolveM3eAdaptiveFabColors(Color(0xFF7A7A7A), lightTheme))

        for (mode in listOf(AppBaseThemeMode.DARK, AppBaseThemeMode.AMOLED)) {
            val theme = makeM3eThemeState(mode)
            for (seed in vibrantSeeds) {
                val (bg, icon) = resolveM3eAdaptiveFabColors(seed, theme)
                val (bgS, bgL) = hslOf(bg)
                val (_, iconL) = hslOf(icon)
                assertTrue("$mode FAB bg L=$bgL S=$bgS", bgL in 0.78f..0.82f && bgS in 0.48f..0.62f)
                assertTrue("$mode FAB icon L=$iconL", iconL in 0.12f..0.16f)
            }
            assertEquals(theme.m3Primary to theme.m3OnPrimary, resolveM3eAdaptiveFabColors(null, theme))
            assertEquals(theme.m3Primary to theme.m3OnPrimary, resolveM3eAdaptiveFabColors(Color(0xFF555555), theme))
        }
    }
}
