package com.example

import androidx.compose.ui.graphics.Color
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.NocturneGlobalSettings
import com.example.ui.theme.computeOnyxThemeState
import com.example.ui.theme.resolveAppThemePalette
import com.example.ui.theme.resolveM3eAdaptiveFabColors
import com.example.ui.theme.resolveM3eFolderPastelPair
import com.example.ui.theme.resolveMaterialTonalTokens
import org.junit.Assert.assertEquals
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

    @Test
    fun `folder pastel harmonizer clamps neon seeds into whisper-soft bounds across light dark and amoled`() {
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
            val pair = resolveM3eFolderPastelPair(seed, lightTheme)
            val (frontS, frontL) = hslOf(pair.frontSurface)
            val (backS, backL) = hslOf(pair.backSurface)
            assertTrue("Light front L=$frontL S=$frontS", frontL in 0.945f..0.965f && frontS in 0.16f..0.28f)
            assertTrue("Light back L=$backL S=$backS", backL in 0.90f..0.92f && backS in 0.18f..0.30f)
            assertTrue("Light backwall must be deeper than front sleeve", backL < frontL)
        }

        for (mode in listOf(AppBaseThemeMode.DARK, AppBaseThemeMode.AMOLED)) {
            val theme = makeM3eThemeState(mode)
            for (seed in vibrantSeeds) {
                val pair = resolveM3eFolderPastelPair(seed, theme)
                val (frontS, frontL) = hslOf(pair.frontSurface)
                val (backS, backL) = hslOf(pair.backSurface)
                assertTrue("$mode front L=$frontL S=$frontS", frontL in 0.15f..0.18f && frontS in 0.18f..0.28f)
                assertTrue("$mode back L=$backL S=$backS", backL in 0.10f..0.12f && backS in 0.16f..0.24f)
                assertTrue("$mode backwall must be deeper than front sleeve", backL < frontL)
            }
        }
    }

    @Test
    fun `folder pastel harmonizer falls back cleanly on null and grayscale seeds`() {
        val neutralSeeds = listOf(null, Color(0xFF808080), Color(0xFF141414), Color(0xFFF2F2F2))
        for (mode in AppBaseThemeMode.entries) {
            val theme = makeM3eThemeState(mode)
            val expectedFront = if (theme.isLightTheme) theme.m3SurfaceContainerLowest else theme.m3SurfaceContainerHigh
            val expectedBack = theme.m3SurfaceContainer
            for (seed in neutralSeeds) {
                val pair = resolveM3eFolderPastelPair(seed, theme)
                assertEquals("$mode seed=$seed front", expectedFront, pair.frontSurface)
                assertEquals("$mode seed=$seed back", expectedBack, pair.backSurface)
            }
        }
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
            assertTrue("Light FAB bg L=$l S=$s", l in 0.35f..0.42f && s in 0.50f..0.62f)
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
                assertTrue("$mode FAB bg L=$bgL S=$bgS", bgL in 0.77f..0.81f && bgS in 0.48f..0.56f)
                assertTrue("$mode FAB icon L=$iconL", iconL in 0.12f..0.16f)
            }
            assertEquals(theme.m3Primary to theme.m3OnPrimary, resolveM3eAdaptiveFabColors(null, theme))
            assertEquals(theme.m3Primary to theme.m3OnPrimary, resolveM3eAdaptiveFabColors(Color(0xFF555555), theme))
        }
    }
}
