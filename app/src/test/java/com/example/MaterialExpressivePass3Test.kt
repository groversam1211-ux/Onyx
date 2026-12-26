package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.GestureBarSize
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.ui.player.defaultVerticalMeterHeightDp
import com.example.ui.player.expandedVerticalMeterHeightDp
import com.example.ui.player.resolveM3eCinemaTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaterialExpressivePass3Test {

    @Test
    fun `player controls and slider enums include material expressive as 9th entry`() {
        assertEquals(10, PlayerControlsTheme.entries.size)
        assertEquals("Material Expressive", PlayerControlsTheme.MATERIAL_EXPRESSIVE.label)
        assertEquals(
            PlayerControlsTheme.MATERIAL_EXPRESSIVE,
            PlayerControlsTheme.entries[8]
        )
        assertEquals(PlayerControlsTheme.ENDE, PlayerControlsTheme.entries.last())

        assertEquals(10, PlayerSliderTheme.entries.size)
        assertEquals("Material Expressive", PlayerSliderTheme.MATERIAL_EXPRESSIVE.label)
        assertEquals(
            PlayerSliderTheme.MATERIAL_EXPRESSIVE,
            PlayerSliderTheme.entries[8]
        )
        assertEquals(PlayerSliderTheme.ERA, PlayerSliderTheme.entries.last())
    }

    @Test
    fun `prefs round trip persists material expressive player controls and slider`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        prefs.globalSettings = prefs.globalSettings.copy(
            playerControlsTheme = PlayerControlsTheme.MATERIAL_EXPRESSIVE,
            playerSliderTheme = PlayerSliderTheme.MATERIAL_EXPRESSIVE
        )

        val reloaded = prefs.globalSettings
        assertEquals(PlayerControlsTheme.MATERIAL_EXPRESSIVE, reloaded.playerControlsTheme)
        assertEquals(PlayerSliderTheme.MATERIAL_EXPRESSIVE, reloaded.playerSliderTheme)

        // Unknown persisted values safely fall back to DEFAULT
        prefs.getSharedPreferencesForBackup().edit()
            .putString("onyx_player_controls_theme", "FUTURE_UNKNOWN_HUD")
            .putString("onyx_player_slider_theme", "FUTURE_UNKNOWN_SLIDER")
            .commit()

        val fallback = prefs.globalSettings
        assertEquals(PlayerControlsTheme.DEFAULT_ONYX_CLASSIC, fallback.playerControlsTheme)
        assertEquals(PlayerSliderTheme.DEFAULT, fallback.playerSliderTheme)
    }

    @Test
    fun `resolveM3eCinemaTokens produces cinema safe dark tonal surfaces for neutral and chromatic accents`() {
        val neutral = resolveM3eCinemaTokens(Color.White)
        val chromatic = resolveM3eCinemaTokens(Color(0xFF34D399))

        assertTrue(neutral.surfaceContainer.luminance() < 0.08f)
        assertTrue(neutral.surfaceContainerHigh.luminance() < 0.12f)
        assertTrue(chromatic.surfaceContainer.luminance() < 0.08f)
        assertTrue(chromatic.surfaceContainerHigh.luminance() < 0.12f)

        assertTrue(neutral.onSurface.luminance() > 0.70f)
        assertTrue(chromatic.onSurface.luminance() > 0.70f)
        assertNotEquals(neutral.primary, chromatic.primary)
        assertNotEquals(neutral.primaryContainer, chromatic.primaryContainer)
    }

    @Test
    fun `material expressive vertical gesture meter height scales across bar sizes`() {
        val base = defaultVerticalMeterHeightDp(PlayerControlsTheme.MATERIAL_EXPRESSIVE)
        assertEquals(160.dp, base)

        val defaultScaled = expandedVerticalMeterHeightDp(
            theme = PlayerControlsTheme.MATERIAL_EXPRESSIVE,
            barSize = GestureBarSize.DEFAULT
        )
        val mediumScaled = expandedVerticalMeterHeightDp(
            theme = PlayerControlsTheme.MATERIAL_EXPRESSIVE,
            barSize = GestureBarSize.MEDIUM
        )
        val largeScaled = expandedVerticalMeterHeightDp(
            theme = PlayerControlsTheme.MATERIAL_EXPRESSIVE,
            barSize = GestureBarSize.LARGE
        )

        assertEquals(base, defaultScaled)
        assertTrue(mediumScaled > defaultScaled)
        assertTrue(largeScaled > mediumScaled)
    }
}
