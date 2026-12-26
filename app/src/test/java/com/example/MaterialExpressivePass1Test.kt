package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.HudGlassStyle
import com.example.model.NocturneGlobalSettings
import com.example.ui.theme.computeOnyxThemeState
import com.example.ui.theme.resolveAppThemePalette
import com.example.ui.theme.resolveMaterialTonalTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaterialExpressivePass1Test {

    @Test
    fun `material expressive and material tonal enum serialization and flags`() {
        assertEquals(10, AppUiTheme.entries.size)
        assertEquals("Material Expressive", AppUiTheme.MATERIAL_EXPRESSIVE.label)
        assertEquals(
            AppUiTheme.MATERIAL_EXPRESSIVE,
            AppUiTheme.entries.find { it.name == AppUiTheme.MATERIAL_EXPRESSIVE.name }
        )

        assertEquals(10, HudGlassStyle.entries.size)
        assertEquals("Material Tonal", HudGlassStyle.MATERIAL_TONAL.label)
        assertEquals(
            HudGlassStyle.MATERIAL_TONAL,
            HudGlassStyle.fromStorageName(HudGlassStyle.MATERIAL_TONAL.name)
        )
        assertEquals(HudGlassStyle.DEEP_OBSIDIAN, HudGlassStyle.fromStorageName("UNKNOWN_STYLE"))
        assertFalse(HudGlassStyle.MATERIAL_TONAL.isBackdropGlass)
        assertTrue(HudGlassStyle.MATERIAL_TONAL.hasFloatingGlassBottomBar)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()
        prefs.globalSettings = prefs.globalSettings.copy(
            appUiTheme = AppUiTheme.MATERIAL_EXPRESSIVE,
            hudGlassStyle = HudGlassStyle.MATERIAL_TONAL
        )
        val reloaded = prefs.globalSettings
        assertEquals(AppUiTheme.MATERIAL_EXPRESSIVE, reloaded.appUiTheme)
        assertEquals(HudGlassStyle.MATERIAL_TONAL, reloaded.hudGlassStyle)
    }

    @Test
    fun `material expressive disables backdrop blur and keeps pure black canvas in amoled`() {
        val amoledTokens = resolveMaterialTonalTokens(
            context = null,
            mode = AppBaseThemeMode.AMOLED,
            accentOption = AccentThemeOption.OBSIDIAN_MONOCHROME
        )
        val settings = NocturneGlobalSettings(
            baseThemeMode = AppBaseThemeMode.AMOLED,
            appUiTheme = AppUiTheme.MATERIAL_EXPRESSIVE,
            hudGlassStyle = HudGlassStyle.PURE_GLASS,
            enableBackdropBlur = true
        )
        val palette = resolveAppThemePalette(
            mode = settings.baseThemeMode,
            theme = settings.appUiTheme,
            dynamicCinemaTopColor = Color(0xFF1A1D24),
            materialTonalTokens = amoledTokens
        )
        val state = computeOnyxThemeState(
            settings = settings,
            palette = palette,
            materialTonalTokens = amoledTokens
        )

        assertTrue(state.isMaterialExpressive)
        assertTrue(state.isMaterialTonalSurfaceActive)
        assertFalse(state.enableBackdropBlur)
        assertFalse(state.isPureGlassActive)
        assertEquals(Color.Black, state.m3Surface)
        assertEquals(Color.Black, state.m3SurfaceContainerLowest)
        assertEquals(Color.Black, state.backgroundCanvasColor)
        assertNotEquals(state.m3SurfaceContainerLow, state.m3SurfaceContainer)
        assertNotEquals(state.m3SurfaceContainer, state.m3SurfaceContainerHigh)
    }

    @Test
    fun `material tonal surface disables backdrop blur even when paired with another app theme`() {
        val settings = NocturneGlobalSettings(
            baseThemeMode = AppBaseThemeMode.DARK,
            appUiTheme = AppUiTheme.PURE_ONYX,
            hudGlassStyle = HudGlassStyle.MATERIAL_TONAL,
            enableBackdropBlur = true
        )
        val state = computeOnyxThemeState(settings = settings)

        assertFalse(state.isMaterialExpressive)
        assertTrue(state.isMaterialTonalSurfaceActive)
        assertFalse(state.enableBackdropBlur)
    }

    @Test
    fun `existing themes keep backdrop blur enabled when user setting is true`() {
        val onyxSettings = NocturneGlobalSettings(
            baseThemeMode = AppBaseThemeMode.AMOLED,
            appUiTheme = AppUiTheme.PURE_ONYX,
            hudGlassStyle = HudGlassStyle.DEEP_OBSIDIAN,
            enableBackdropBlur = true
        )
        val onyxState = computeOnyxThemeState(settings = onyxSettings)
        assertFalse(onyxState.isMaterialExpressive)
        assertFalse(onyxState.isMaterialTonalSurfaceActive)
        assertTrue(onyxState.enableBackdropBlur)

        val glassSettings = NocturneGlobalSettings(
            baseThemeMode = AppBaseThemeMode.DARK,
            appUiTheme = AppUiTheme.PURE_GLASS,
            hudGlassStyle = HudGlassStyle.PURE_GLASS,
            enableBackdropBlur = true
        )
        val glassState = computeOnyxThemeState(settings = glassSettings)
        assertFalse(glassState.isMaterialExpressive)
        assertFalse(glassState.isMaterialTonalSurfaceActive)
        assertTrue(glassState.isPureGlassActive)
        assertTrue(glassState.enableBackdropBlur)
    }

    @Test
    fun `chromatic accent option harmoniously tints material expressive primary`() {
        val defaultTokens = resolveMaterialTonalTokens(
            context = null,
            mode = AppBaseThemeMode.DARK,
            accentOption = AccentThemeOption.OBSIDIAN_MONOCHROME
        )
        val emeraldTokens = resolveMaterialTonalTokens(
            context = null,
            mode = AppBaseThemeMode.DARK,
            accentOption = AccentThemeOption.EMERALD_OBSIDIAN
        )
        assertNotEquals(defaultTokens.m3Primary, emeraldTokens.m3Primary)
        assertNotEquals(defaultTokens.m3PrimaryContainer, emeraldTokens.m3PrimaryContainer)
    }
}
