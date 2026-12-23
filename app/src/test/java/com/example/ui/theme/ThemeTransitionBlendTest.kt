package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTransitionBlendTest {

    @Test
    fun lerpColorNoDarkenPreservesRgbWhenFadingToTransparent() {
        val warmLight = Color(0xFFFFFDF9)
        val mid = lerpColorNoDarken(warmLight, Color.Transparent, 0.5f)

        assertEquals(0.5f, mid.alpha, 0.01f)
        assertEquals(warmLight.red, mid.red, 0.02f)
        assertEquals(warmLight.green, mid.green, 0.02f)
        assertEquals(warmLight.blue, mid.blue, 0.02f)
    }

    @Test
    fun lerpColorNoDarkenPreservesRgbWhenFadingFromTransparent() {
        val warmLight = Color(0xFFFFFDF9)
        val mid = lerpColorNoDarken(Color.Transparent, warmLight, 0.5f)

        assertEquals(0.5f, mid.alpha, 0.01f)
        assertEquals(warmLight.red, mid.red, 0.02f)
        assertEquals(warmLight.green, mid.green, 0.02f)
        assertEquals(warmLight.blue, mid.blue, 0.02f)
    }

    @Test
    fun blendAppThemePaletteUnifiesThreeStopAndFourStopGradientsSmoothly() {
        val wireframe = resolveAppThemePalette(
            mode = AppBaseThemeMode.LIGHT,
            theme = AppUiTheme.OBSIDIAN_WIREFRAME
        )
        val tungsten = resolveAppThemePalette(
            mode = AppBaseThemeMode.LIGHT,
            theme = AppUiTheme.TUNGSTEN_NOIR
        )
        assertEquals(3, wireframe.canvasStops.size)
        assertEquals(4, tungsten.canvasStops.size)

        val blended = blendAppThemePalette(tungsten, wireframe, 0.5f)
        val offsets = blended.canvasStops.map { it.first }

        // Unified sorted offsets contain both 3-stop (0, 0.5, 1) and 4-stop (0, 0.38, 0.72, 1) positions
        assertEquals(5, offsets.size)
        assertEquals(offsets.sorted(), offsets)
        assertEquals(0f, offsets.first(), 0.001f)
        assertEquals(1f, offsets.last(), 0.001f)
        assertTrue(offsets.any { kotlin.math.abs(it - 0.38f) < 0.01f })
        assertTrue(offsets.any { kotlin.math.abs(it - 0.50f) < 0.01f })
        assertTrue(offsets.any { kotlin.math.abs(it - 0.72f) < 0.01f })

        // No dark spikes anywhere along the blended gradient
        for ((_, color) in blended.canvasStops) {
            assertTrue("Expected bright blended stop, got $color", color.red > 0.90f)
            assertTrue("Expected bright blended stop, got $color", color.green > 0.88f)
            assertTrue("Expected bright blended stop, got $color", color.blue > 0.84f)
        }

        // Alpha-safe surfaceCard fade keeps Tungsten's warm cream RGB without darkening
        assertEquals(0.5f, blended.surfaceCard.alpha, 0.02f)
        assertEquals(tungsten.surfaceCard.red, blended.surfaceCard.red, 0.02f)
        assertEquals(tungsten.surfaceCard.green, blended.surfaceCard.green, 0.02f)
        assertEquals(tungsten.surfaceCard.blue, blended.surfaceCard.blue, 0.02f)

        // Border widths interpolate instead of snapping
        val expectedBorder = (tungsten.borderWidthDp + wireframe.borderWidthDp) * 0.5f
        assertEquals(expectedBorder, blended.borderWidthDp, 0.001f)
    }
}
