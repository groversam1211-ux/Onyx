package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturneBackupManager
import com.example.data.NocturnePrefs
import com.example.model.NocturneGlobalSettings
import com.example.model.PerformanceEffectsPreset
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceEffectsSettingsTest {

    @Test
    fun `default global settings enable all performance and effects toggles`() {
        val defaults = NocturneGlobalSettings()
        assertTrue(defaults.enableBackdropBlur)
        assertTrue(defaults.enableNavBarAnimations)
        assertTrue(defaults.enableFolderEffects)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        val loaded = prefs.globalSettings
        assertTrue(loaded.enableBackdropBlur)
        assertTrue(loaded.enableNavBarAnimations)
        assertTrue(loaded.enableFolderEffects)
    }

    @Test
    fun `preset resolve and summary subtitles match expected combinations`() {
        assertEquals(
            PerformanceEffectsPreset.FULL,
            PerformanceEffectsPreset.resolve(true, true, true)
        )
        assertEquals(
            "Full • All blur & animations",
            PerformanceEffectsPreset.summarySubtitle(true, true, true)
        )

        assertEquals(
            PerformanceEffectsPreset.BALANCED,
            PerformanceEffectsPreset.resolve(false, true, false)
        )
        assertEquals(
            "Balanced • Blur & folder effects off",
            PerformanceEffectsPreset.summarySubtitle(false, true, false)
        )

        assertEquals(
            PerformanceEffectsPreset.LITE,
            PerformanceEffectsPreset.resolve(false, false, false)
        )
        assertEquals(
            "Lite • Maximum speed",
            PerformanceEffectsPreset.summarySubtitle(false, false, false)
        )

        assertNull(PerformanceEffectsPreset.resolve(true, false, false))
        assertEquals(
            "Custom • 1 of 3 enabled",
            PerformanceEffectsPreset.summarySubtitle(true, false, false)
        )

        assertNull(PerformanceEffectsPreset.resolve(true, true, false))
        assertEquals(
            "Custom • 2 of 3 enabled",
            PerformanceEffectsPreset.summarySubtitle(true, true, false)
        )
    }

    @Test
    fun `backup export and import round trip preserves performance and effects flags`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        val sp = prefs.getSharedPreferencesForBackup()
        sp.edit().clear().commit()

        prefs.globalSettings = prefs.globalSettings.copy(
            enableBackdropBlur = false,
            enableNavBarAnimations = true,
            enableFolderEffects = false
        )
        val exportedBalanced = NocturneBackupManager.exportBackup(prefs)
        val parsedBalanced = NocturneBackupManager.parseAndValidateBackup(exportedBalanced.json).getOrThrow()

        // Overwrite with Lite before restoring Balanced.
        prefs.globalSettings = prefs.globalSettings.copy(
            enableBackdropBlur = false,
            enableNavBarAnimations = false,
            enableFolderEffects = false
        )
        NocturneBackupManager.applyBackup(prefs, parsedBalanced, includeHistory = false)
        val restoredBalanced = prefs.globalSettings
        assertFalse(restoredBalanced.enableBackdropBlur)
        assertTrue(restoredBalanced.enableNavBarAnimations)
        assertFalse(restoredBalanced.enableFolderEffects)

        // Export and restore a custom mix.
        prefs.globalSettings = prefs.globalSettings.copy(
            enableBackdropBlur = true,
            enableNavBarAnimations = false,
            enableFolderEffects = true
        )
        val exportedCustom = NocturneBackupManager.exportBackup(prefs)
        val parsedCustom = NocturneBackupManager.parseAndValidateBackup(exportedCustom.json).getOrThrow()

        prefs.globalSettings = prefs.globalSettings.copy(
            enableBackdropBlur = false,
            enableNavBarAnimations = false,
            enableFolderEffects = false
        )
        NocturneBackupManager.applyBackup(prefs, parsedCustom, includeHistory = false)
        val restoredCustom = prefs.globalSettings
        assertTrue(restoredCustom.enableBackdropBlur)
        assertFalse(restoredCustom.enableNavBarAnimations)
        assertTrue(restoredCustom.enableFolderEffects)
    }

    @Test
    fun `restoring older backup without performance keys defaults all three toggles to true`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        val sp = prefs.getSharedPreferencesForBackup()
        sp.edit().clear().commit()

        // Set device to Lite (all false) first.
        prefs.globalSettings = prefs.globalSettings.copy(
            enableBackdropBlur = false,
            enableNavBarAnimations = false,
            enableFolderEffects = false
        )

        val legacyBackupJson = JSONObject().apply {
            put("app", NocturneBackupManager.APP_IDENTIFIER)
            put("schemaVersion", NocturneBackupManager.CURRENT_SCHEMA_VERSION)
            put("exportedAt", 1700000000000L)
            put("settings", JSONObject())
            put("historyAndState", JSONObject())
        }.toString()

        val parsedLegacy = NocturneBackupManager.parseAndValidateBackup(legacyBackupJson).getOrThrow()
        NocturneBackupManager.applyBackup(prefs, parsedLegacy, includeHistory = false)

        val restored = prefs.globalSettings
        assertTrue(restored.enableBackdropBlur)
        assertTrue(restored.enableNavBarAnimations)
        assertTrue(restored.enableFolderEffects)
    }
}
