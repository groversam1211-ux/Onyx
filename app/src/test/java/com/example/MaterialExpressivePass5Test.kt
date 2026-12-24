package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.NocturneGlobalSettings
import com.example.ui.theme.computeOnyxThemeState
import com.example.ui.theme.resolveAppThemePalette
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
class MaterialExpressivePass5Test {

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

    @Test
    fun `all 10 curated accents enforce perceptual tonal bounds in light mode with zero neon leaks`() {
        for (accent in AccentThemeOption.entries) {
            val tokens = resolveMaterialTonalTokens(
                context = null,
                mode = AppBaseThemeMode.LIGHT,
                accentOption = accent
            )
            val (surfaceS, surfaceL) = hslOf(tokens.m3Surface)
            val (highS, highL) = hslOf(tokens.m3SurfaceContainerHigh)
            val (primaryS, primaryL) = hslOf(tokens.m3Primary)
            val (primaryContS, primaryContL) = hslOf(tokens.m3PrimaryContainer)
            val (secContS, secContL) = hslOf(tokens.m3SecondaryContainer)
            val (tertContS, tertContL) = hslOf(tokens.m3TertiaryContainer)

            // Crisp airy root canvas + pure white cards + bright airy Tone 96 dock
            assertTrue("${accent.name} m3Surface L=$surfaceL", surfaceL in 0.955f..0.978f && surfaceS <= 0.16f)
            assertEquals("${accent.name} cards must be pure white", Color.White, tokens.m3SurfaceContainerLowest)
            assertTrue("${accent.name} m3SurfaceContainerHigh L=$highL", highL in 0.945f..0.970f && highS <= 0.16f)

            // Deep refined primary paired with pure white ink
            assertTrue("${accent.name} m3Primary L=$primaryL S=$primaryS", primaryL in 0.30f..0.44f && primaryS <= 0.68f)
            assertEquals("${accent.name} m3OnPrimary must be white in light mode", Color.White, tokens.m3OnPrimary)

            // Calm pastel containers (zero neon cyan / saturated glare)
            assertTrue(
                "${accent.name} m3PrimaryContainer L=$primaryContL S=$primaryContS",
                primaryContL in 0.875f..0.915f && primaryContS <= 0.50f
            )
            assertTrue(
                "${accent.name} m3SecondaryContainer L=$secContL S=$secContS",
                secContL in 0.885f..0.925f && secContS <= 0.40f
            )
            assertTrue(
                "${accent.name} m3TertiaryContainer L=$tertContL S=$tertContS",
                tertContL in 0.880f..0.920f && tertContS <= 0.48f
            )
        }
    }

    @Test
    fun `all 10 curated accents enforce dark and amoled tonal hierarchy`() {
        for (mode in listOf(AppBaseThemeMode.DARK, AppBaseThemeMode.AMOLED)) {
            for (accent in AccentThemeOption.entries) {
                val tokens = resolveMaterialTonalTokens(
                    context = null,
                    mode = mode,
                    accentOption = accent
                )
                val (_, lowL) = hslOf(tokens.m3SurfaceContainerLow)
                val (_, contL) = hslOf(tokens.m3SurfaceContainer)
                val (_, highL) = hslOf(tokens.m3SurfaceContainerHigh)
                val (primaryS, primaryL) = hslOf(tokens.m3Primary)
                val (primContS, primContL) = hslOf(tokens.m3PrimaryContainer)

                if (mode == AppBaseThemeMode.AMOLED) {
                    assertEquals(Color.Black, tokens.m3Surface)
                    assertEquals(Color.Black, tokens.m3SurfaceContainerLowest)
                } else {
                    val (_, darkRootL) = hslOf(tokens.m3Surface)
                    assertTrue("${accent.name} dark root L=$darkRootL", darkRootL in 0.055f..0.085f)
                }
                assertTrue(lowL < contL && contL < highL)
                assertTrue("${accent.name} $mode m3Primary L=$primaryL S=$primaryS", primaryL in 0.75f..0.83f && primaryS <= 0.65f)
                assertTrue("${accent.name} $mode m3PrimaryContainer L=$primContL S=$primContS", primContL in 0.24f..0.32f && primContS <= 0.52f)
            }
        }
    }

    @Test
    fun `dock active pill uses calm secondary container and hairline border only in amoled`() {
        for (mode in AppBaseThemeMode.entries) {
            val tokens = resolveMaterialTonalTokens(
                context = null,
                mode = mode,
                accentOption = AccentThemeOption.CYAN_ICE
            )
            val settings = NocturneGlobalSettings(
                baseThemeMode = mode,
                appUiTheme = AppUiTheme.MATERIAL_EXPRESSIVE,
                accentTheme = AccentThemeOption.CYAN_ICE
            )
            val palette = resolveAppThemePalette(
                mode = mode,
                theme = AppUiTheme.MATERIAL_EXPRESSIVE,
                materialTonalTokens = tokens
            )
            val state = computeOnyxThemeState(
                settings = settings,
                palette = palette,
                materialTonalTokens = tokens
            )
            assertEquals(tokens.m3SecondaryContainer, state.activeTabPillColor)
            if (mode == AppBaseThemeMode.AMOLED) {
                assertEquals(1.0.dp, state.dockBorderWidth)
                assertEquals(tokens.m3OutlineVariant.copy(alpha = 0.20f), state.dockBorderColor)
            } else {
                assertEquals(0.dp, state.dockBorderWidth)
                assertEquals(Color.Transparent, state.dockBorderColor)
            }
        }
    }
}
