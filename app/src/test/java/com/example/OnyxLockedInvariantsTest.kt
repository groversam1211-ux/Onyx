package com.example

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.example.model.NocturneGlobalSettings
import com.example.player.LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
import com.example.player.LOCAL_BUFFER_FOR_PLAYBACK_MS
import com.example.player.buildScrubbingModeParameters
import com.example.player.resolveLocalLoadControlConfig
import com.example.player.resolveScrubFractionalSeekTolerance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Contract test suite locking Onyx's 4K Remux + Long-GOP WEB-DL playback & scrubbing invariants
 * so future changes cannot silently regress keyframe seeking, buffer sizing, or default settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnyxLockedInvariantsTest {

    @Test
    fun `resolveScrubFractionalSeekTolerance stays locked at 1_0 when fastKeyframeScrubbing enabled`() {
        assertEquals(1.0, resolveScrubFractionalSeekTolerance(fastKeyframeScrubbing = true))
        assertNull(resolveScrubFractionalSeekTolerance(fastKeyframeScrubbing = false))
    }

    @UnstableApi
    @Test
    fun `buildScrubbingModeParameters locks all 4K Remux and Long-GOP scrubbing flags`() {
        val params = buildScrubbingModeParameters(tolerance = 1.0)
        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO))
        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_METADATA))
        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT))
        assertTrue(params.shouldIncreaseCodecOperatingRate)
        assertTrue(params.allowSkippingMediaCodecFlush)
        assertTrue(params.shouldEnableDynamicScheduling)
        assertEquals(1.0, params.fractionalSeekToleranceBefore)
        assertEquals(1.0, params.fractionalSeekToleranceAfter)
    }

    @Test
    fun `buildFastLocalLoadControl RAM tiers and playback buffer thresholds stay locked`() {
        assertEquals(250, LOCAL_BUFFER_FOR_PLAYBACK_MS)
        assertEquals(500, LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)

        val highRam = resolveLocalLoadControlConfig(isLowRam = false, isHighRam = true)
        assertEquals(5_000, highRam.minBufferMs)
        assertEquals(20_000, highRam.maxBufferMs)
        assertEquals(250, highRam.bufferForPlaybackMs)
        assertEquals(500, highRam.bufferForPlaybackAfterRebufferMs)
        assertEquals(8_000, highRam.backBufferDurationMs)
        assertTrue(highRam.retainBackBufferFromKeyframe)
        assertTrue(highRam.prioritizeTimeOverSizeThresholds)
        assertEquals(128 * 1024 * 1024, highRam.targetBufferBytes)

        val midRam = resolveLocalLoadControlConfig(isLowRam = false, isHighRam = false)
        assertEquals(5_000, midRam.minBufferMs)
        assertEquals(20_000, midRam.maxBufferMs)
        assertEquals(250, midRam.bufferForPlaybackMs)
        assertEquals(500, midRam.bufferForPlaybackAfterRebufferMs)
        assertEquals(8_000, midRam.backBufferDurationMs)
        assertTrue(midRam.retainBackBufferFromKeyframe)
        assertTrue(midRam.prioritizeTimeOverSizeThresholds)
        assertEquals(64 * 1024 * 1024, midRam.targetBufferBytes)

        val lowRam = resolveLocalLoadControlConfig(isLowRam = true, isHighRam = false)
        assertEquals(3_000, lowRam.minBufferMs)
        assertEquals(10_000, lowRam.maxBufferMs)
        assertEquals(250, lowRam.bufferForPlaybackMs)
        assertEquals(500, lowRam.bufferForPlaybackAfterRebufferMs)
        assertEquals(4_000, lowRam.backBufferDurationMs)
        assertTrue(lowRam.retainBackBufferFromKeyframe)
        assertFalse(lowRam.prioritizeTimeOverSizeThresholds)
        assertEquals(24 * 1024 * 1024, lowRam.targetBufferBytes)
    }

    @Test
    fun `edgeAlignedLandscapeHud defaults to false`() {
        assertFalse(NocturneGlobalSettings().edgeAlignedLandscapeHud)
    }

    @Test
    fun `rememberManualZoom defaults to false and enforces mutual exclusivity and LRU cap`() {
        val defaults = NocturneGlobalSettings()
        assertFalse(defaults.rememberManualZoomAllVideos)
        assertFalse(defaults.rememberManualZoomPerVideo)

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        assertFalse(prefs.globalSettings.rememberManualZoomAllVideos)
        assertFalse(prefs.globalSettings.rememberManualZoomPerVideo)

        // Saving both true normalizes to mutual exclusivity (only All Videos stays active)
        prefs.globalSettings = prefs.globalSettings.copy(
            rememberManualZoomAllVideos = true,
            rememberManualZoomPerVideo = true
        )
        assertFalse(
            prefs.globalSettings.rememberManualZoomAllVideos &&
                prefs.globalSettings.rememberManualZoomPerVideo
        )

        // Per-video map clamps scales, removes 1.0f resets, and enforces LRU cap
        prefs.setVideoManualZoomScale("content://media/external/video/media/1", 12.0f)
        assertEquals(8.0f, prefs.getVideoManualZoomScale("content://media/external/video/media/1"))
        prefs.setVideoManualZoomScale("content://media/external/video/media/1", 1.0f)
        assertNull(prefs.getVideoManualZoomScale("content://media/external/video/media/1"))

        val overflow = LinkedHashMap<String, Float>()
        for (i in 0 until com.example.data.NocturnePrefs.MAX_MANUAL_ZOOM_VIDEO_ENTRIES + 25) {
            overflow["content://video/$i"] = 1.5f
        }
        prefs.videoManualZoomScales = overflow
        assertEquals(
            com.example.data.NocturnePrefs.MAX_MANUAL_ZOOM_VIDEO_ENTRIES,
            prefs.videoManualZoomScales.size
        )
        assertNull(prefs.getVideoManualZoomScale("content://video/0"))
        assertEquals(1.5f, prefs.getVideoManualZoomScale("content://video/${com.example.data.NocturnePrefs.MAX_MANUAL_ZOOM_VIDEO_ENTRIES + 24}"))
    }

    @Test
    fun `rememberManualZoom round-trips in JSON backup and missing legacy keys default to false`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        prefs.globalSettings = prefs.globalSettings.copy(
            rememberManualZoomAllVideos = false,
            rememberManualZoomPerVideo = true
        )
        prefs.globalManualZoomScale = 1.75f
        prefs.setVideoManualZoomScale("content://video/42", 2.25f)

        val exported = com.example.data.NocturneBackupManager.exportBackup(prefs)
        val parsed = com.example.data.NocturneBackupManager.parseAndValidateBackup(exported.json).getOrThrow()

        prefs.getSharedPreferencesForBackup().edit().clear().commit()
        com.example.data.NocturneBackupManager.applyBackup(prefs, parsed, includeHistory = false)
        assertFalse(prefs.globalSettings.rememberManualZoomAllVideos)
        assertTrue(prefs.globalSettings.rememberManualZoomPerVideo)
        assertEquals(1.75f, prefs.globalManualZoomScale)
        assertEquals(2.25f, prefs.getVideoManualZoomScale("content://video/42"))

        // Legacy backup missing manual zoom keys resets both flags to false
        val legacyJson = """
            {"app":"Onyx","schemaVersion":1,"exportedAtMs":1700000000000,"settings":{},"historyAndState":{}}
        """.trimIndent()
        val legacyParsed = com.example.data.NocturneBackupManager.parseAndValidateBackup(legacyJson).getOrThrow()
        com.example.data.NocturneBackupManager.applyBackup(prefs, legacyParsed, includeHistory = false)
        assertFalse(prefs.globalSettings.rememberManualZoomAllVideos)
        assertFalse(prefs.globalSettings.rememberManualZoomPerVideo)
        assertEquals(1.0f, prefs.globalManualZoomScale)
        assertTrue(prefs.videoManualZoomScales.isEmpty())
    }

    @Test
    fun `settings search returns tight actionable zoom results and exact edge-to-edge subtitle`() {
        val zoomResults = com.example.ui.settings.searchSettingsRegistry("zoom")
        val zoomTitles = zoomResults.map { it.title }
        assertTrue(zoomTitles.contains("Pinch to Zoom"))
        assertTrue(zoomTitles.contains("Zoom & Pan"))
        assertTrue(zoomTitles.contains("Manual Zoom (All Videos)"))
        assertTrue(zoomTitles.contains("Manual Zoom (Per Video)"))
        assertTrue(zoomTitles.contains("Aspect Ratios"))

        assertTrue(zoomResults.first { it.title == "Pinch to Zoom" }.isToggle)
        assertTrue(zoomResults.first { it.title == "Zoom & Pan" }.isToggle)
        assertTrue(zoomResults.first { it.title == "Manual Zoom (All Videos)" }.isToggle)
        assertTrue(zoomResults.first { it.title == "Manual Zoom (Per Video)" }.isToggle)
        assertFalse(zoomResults.first { it.title == "Aspect Ratios" }.isToggle)

        val edgeItem = com.example.ui.settings.SETTINGS_SEARCH_REGISTRY
            .first { it.id == "player_edge_aligned_landscape_hud" }
        assertTrue(edgeItem.isToggle)
        assertEquals(
            "Push landscape controls closer to screen sides while clearing camera cutouts",
            edgeItem.subtitle
        )
    }

    @Test
    fun `vault biometric defaults are false and backup export and import strip both biometric keys`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        assertFalse(prefs.vaultBiometricEnabled)
        assertFalse(prefs.vaultBiometricPromptDismissed)

        prefs.vaultBiometricEnabled = true
        prefs.vaultBiometricPromptDismissed = true

        val exported = com.example.data.NocturneBackupManager.exportBackup(prefs)
        assertFalse(exported.json.contains(com.example.data.NocturnePrefs.KEY_VAULT_BIOMETRIC_ENABLED))
        assertFalse(exported.json.contains(com.example.data.NocturnePrefs.KEY_VAULT_BIOMETRIC_PROMPT_DISMISSED))

        // Importing a crafted backup attempting to inject biometric keys must ignore them.
        val craftedJson = """
            {
              "app": "Onyx",
              "schemaVersion": 1,
              "exportedAtMs": 1700000000000,
              "settings": {
                "stage3_vault_biometric_enabled": true,
                "stage3_vault_biometric_prompt_dismissed": true
              },
              "historyAndState": {}
            }
        """.trimIndent()
        val parsed = com.example.data.NocturneBackupManager.parseAndValidateBackup(craftedJson).getOrThrow()

        prefs.getSharedPreferencesForBackup().edit().clear().commit()
        com.example.data.NocturneBackupManager.applyBackup(prefs, parsed, includeHistory = false)
        assertFalse(prefs.vaultBiometricEnabled)
        assertFalse(prefs.vaultBiometricPromptDismissed)
    }

    @Test
    fun `vault biometric enable sets promptDismissed, clear PIN disables biometric, and invalidation posts notice`() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = com.example.data.NocturnePrefs(app)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        val vm = com.example.ui.NocturneViewModel(app)
        assertFalse(vm.isVaultBiometricEnabled.value)
        assertFalse(vm.isVaultBiometricPromptDismissed.value)

        // Enabling without a configured PIN must remain false.
        vm.setVaultBiometricEnabled(true)
        assertFalse(vm.isVaultBiometricEnabled.value)
        assertFalse(vm.isVaultBiometricPromptDismissed.value)

        // Configuring PIN then enabling biometrics marks onboarding prompt dismissed.
        vm.setupOrUpdateVaultPin("1234", "")
        vm.setVaultBiometricEnabled(true)
        assertTrue(vm.isVaultBiometricEnabled.value)
        assertTrue(vm.isVaultBiometricPromptDismissed.value)
        assertTrue(prefs.vaultBiometricEnabled)
        assertTrue(prefs.vaultBiometricPromptDismissed)

        // Keystore enrollment change disables biometric unlock and posts calm notice.
        vm.handleVaultBiometricKeyInvalidated()
        assertFalse(vm.isVaultBiometricEnabled.value)
        assertFalse(prefs.vaultBiometricEnabled)
        assertEquals("New biometric detected — enter your Vault PIN", vm.vaultBiometricNotice.value)

        // Clearing PIN resets biometric flag and notice.
        vm.setVaultBiometricEnabled(true)
        assertTrue(vm.isVaultBiometricEnabled.value)
        vm.clearVaultPinAndResetSecurity()
        assertFalse(vm.isVaultPinConfigured.value)
        assertFalse(vm.isVaultBiometricEnabled.value)
        assertFalse(prefs.vaultBiometricEnabled)
        assertNull(vm.vaultBiometricNotice.value)
    }

    @Test
    fun `settings search returns Vault Fingerprint Unlock as navigation-only entry`() {
        val fpResults = com.example.ui.settings.searchSettingsRegistry("fingerprint")
        val fpItem = fpResults.firstOrNull { it.id == "gen_vault_fingerprint" }
        assertTrue(fpItem != null)
        assertEquals("Vault Fingerprint Unlock", fpItem!!.title)
        assertEquals(com.example.model.SettingsCategory.GENERAL, fpItem.category)
        assertFalse(fpItem.isToggle)

        val bioResults = com.example.ui.settings.searchSettingsRegistry("biometric")
        val bioItem = bioResults.firstOrNull { it.id == "gen_vault_fingerprint" }
        assertTrue(bioItem != null)
        assertFalse(bioItem!!.isToggle)
    }
}
