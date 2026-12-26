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

    private fun testVideoItem(
        id: Long,
        uriStr: String,
        durationMs: Long,
        lastPositionMs: Long = 0L,
        watchCount: Int = 0,
        lastPlayedTimestamp: Long = 0L,
        explicitWatched: Boolean? = null,
        dateModifiedSec: Long = System.currentTimeMillis() / 1000L,
        newThresholdSeconds: Long = 7L * 24L * 3600L
    ): com.example.model.VideoItem {
        return com.example.model.VideoItem(
            id = id,
            uri = android.net.Uri.parse(uriStr),
            title = "Video $id",
            displayName = "video_$id.mp4",
            path = "/storage/emulated/0/Movies/video_$id.mp4",
            bucketId = "movies_bucket",
            bucketName = "Movies",
            durationMs = durationMs,
            sizeBytes = 100_000_000L,
            width = 1920,
            height = 1080,
            frameRate = 24f,
            dateAddedSec = dateModifiedSec,
            dateModifiedSec = dateModifiedSec,
            mimeType = "video/mp4",
            lastPositionMs = lastPositionMs,
            watchCount = watchCount,
            lastPlayedTimestamp = lastPlayedTimestamp,
            explicitWatched = explicitWatched,
            newThresholdSeconds = newThresholdSeconds
        )
    }

    @Test
    fun `resolveContextResumeTarget handles in-progress, watched advance, wrap, deleted, and all-watched`() {
        val v1 = testVideoItem(1, "content://v/1", 600_000L, watchCount = 1, lastPositionMs = 600_000L) // WATCHED
        val v2 = testVideoItem(2, "content://v/2", 600_000L, lastPositionMs = 120_000L, lastPlayedTimestamp = 200L) // IN_PROGRESS
        val v3 = testVideoItem(3, "content://v/3", 600_000L) // UNWATCHED

        // Resumes in-progress lastPlayedUri
        assertEquals(v2, com.example.model.resolveContextResumeTarget(listOf(v1, v2, v3), "content://v/2"))

        // Advances to next unwatched video when lastPlayedUri is WATCHED
        val v1Watched = testVideoItem(1, "content://v/1", 600_000L, explicitWatched = true)
        val v2Watched = testVideoItem(2, "content://v/2", 600_000L, explicitWatched = true)
        val v3Unwatched = testVideoItem(3, "content://v/3", 600_000L)
        assertEquals(
            v3Unwatched,
            com.example.model.resolveContextResumeTarget(listOf(v1Watched, v2Watched, v3Unwatched), "content://v/2")
        )

        // Wraps around from last index to first unwatched
        val v1Unwatched = testVideoItem(1, "content://v/1", 600_000L)
        val v3Watched = testVideoItem(3, "content://v/3", 600_000L, explicitWatched = true)
        assertEquals(
            v1Unwatched,
            com.example.model.resolveContextResumeTarget(listOf(v1Unwatched, v2Watched, v3Watched), "content://v/3")
        )

        // Missing/deleted lastPlayedUri falls back to most recent IN_PROGRESS, else first UNWATCHED
        val olderInProg = testVideoItem(10, "content://v/10", 600_000L, lastPositionMs = 30_000L, lastPlayedTimestamp = 100L)
        val newerInProg = testVideoItem(11, "content://v/11", 600_000L, lastPositionMs = 60_000L, lastPlayedTimestamp = 500L)
        assertEquals(
            newerInProg,
            com.example.model.resolveContextResumeTarget(listOf(olderInProg, newerInProg, v3), "content://v/deleted")
        )
        assertEquals(
            v1Unwatched,
            com.example.model.resolveContextResumeTarget(listOf(v1Unwatched, v3Unwatched), null)
        )

        // All watched falls back to first item
        assertEquals(
            v1Watched,
            com.example.model.resolveContextResumeTarget(listOf(v1Watched, v2Watched, v3Watched), "content://v/2")
        )

        // Empty list returns null
        assertNull(com.example.model.resolveContextResumeTarget(emptyList(), "content://v/1"))
    }

    @Test
    fun `hybrid watchStatus threshold distinguishes 3h movie vs 20m episode`() {
        val threeHoursMs = 3L * 60L * 60_000L
        val movie91 = testVideoItem(
            id = 1,
            uriStr = "content://v/movie91",
            durationMs = threeHoursMs,
            lastPositionMs = (threeHoursMs * 0.91).toLong(),
            watchCount = 1
        )
        assertEquals(com.example.model.WatchStatus.IN_PROGRESS, movie91.watchStatus)

        val movie96 = testVideoItem(
            id = 2,
            uriStr = "content://v/movie96",
            durationMs = threeHoursMs,
            lastPositionMs = (threeHoursMs * 0.96).toLong(),
            watchCount = 1
        )
        assertEquals(com.example.model.WatchStatus.WATCHED, movie96.watchStatus)

        val twentyMinMs = 20L * 60_000L
        val episode91 = testVideoItem(
            id = 3,
            uriStr = "content://v/ep91",
            durationMs = twentyMinMs,
            lastPositionMs = (twentyMinMs * 0.91).toLong(),
            watchCount = 1
        )
        assertEquals(com.example.model.WatchStatus.WATCHED, episode91.watchStatus)
    }

    @Test
    fun `NEW badge clears once video is in progress, watched, or has play history`() {
        val freshUnplayed = testVideoItem(1, "content://v/fresh", 600_000L)
        assertTrue(freshUnplayed.isNew)

        val inProgress = testVideoItem(2, "content://v/inprog", 600_000L, lastPositionMs = 45_000L)
        assertEquals(com.example.model.WatchStatus.IN_PROGRESS, inProgress.watchStatus)
        assertFalse(inProgress.isNew)

        val watched = testVideoItem(3, "content://v/watched", 600_000L, explicitWatched = true)
        assertEquals(com.example.model.WatchStatus.WATCHED, watched.watchStatus)
        assertFalse(watched.isNew)

        val playedOnce = testVideoItem(4, "content://v/played", 600_000L, watchCount = 1, lastPlayedTimestamp = 1_700_000_000_000L)
        assertFalse(playedOnce.isNew)
    }

    @Test
    fun `backup manager strips vault video_progress entries and defaults smartContextResume to true`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        assertTrue(NocturneGlobalSettings().smartContextResume)
        assertTrue(prefs.globalSettings.smartContextResume)

        val vaultUri = android.net.Uri.parse("file:///storage/emulated/0/Movies/.onyx_vault/secret_clip.mp4")
        val publicUri = android.net.Uri.parse("content://media/external/video/media/900")
        prefs.saveVideoProgress(
            uri = vaultUri,
            title = "Secret Clip",
            folderName = "Private Vault",
            positionMs = 12_000L,
            durationMs = 60_000L
        )
        prefs.saveVideoProgress(
            uri = publicUri,
            title = "Public Clip",
            folderName = "Movies",
            positionMs = 22_000L,
            durationMs = 120_000L
        )
        prefs.recordFolderLastPlayed("movies_bucket", publicUri.toString())
        prefs.recordFolderLastPlayed("vault_bucket", vaultUri.toString())
        prefs.recordPlaylistLastPlayed("pl_1", publicUri.toString())
        prefs.recordPlaylistLastPlayed("pl_1", vaultUri.toString())

        assertEquals(publicUri.toString(), prefs.getFolderLastPlayedUri("movies_bucket"))
        assertNull(prefs.getFolderLastPlayedUri("vault_bucket"))
        assertEquals(publicUri.toString(), prefs.getPlaylistLastPlayedUri("pl_1"))

        val exported = com.example.data.NocturneBackupManager.exportBackup(prefs)
        assertFalse(exported.json.contains(".onyx_vault"))
        assertFalse(exported.json.contains("Secret Clip"))
        assertTrue(exported.json.contains("Public Clip"))
        assertTrue(exported.json.contains(com.example.data.NocturnePrefs.KEY_FOLDER_LAST_PLAYED_MAP))
        assertTrue(exported.json.contains(com.example.data.NocturnePrefs.KEY_PLAYLIST_LAST_PLAYED_MAP))

        // Crafted import containing a vault video_progress entry and missing smartContextResume
        val craftedJson = """
            {
              "app": "Onyx",
              "schemaVersion": 1,
              "exportedAtMs": 1700000000000,
              "settings": {},
              "historyAndState": {
                "video_progress_99999": "{\"uriString\":\"file:///storage/emulated/0/.onyx_vault/injected.mp4\",\"positionMs\":5000,\"durationMs\":10000,\"watchCount\":1,\"lastPlayedTimestamp\":1700000000000}"
              }
            }
        """.trimIndent()
        val parsed = com.example.data.NocturneBackupManager.parseAndValidateBackup(craftedJson).getOrThrow()
        prefs.getSharedPreferencesForBackup().edit().clear().commit()
        prefs.globalSettings = prefs.globalSettings.copy(smartContextResume = false)
        com.example.data.NocturneBackupManager.applyBackup(prefs, parsed, includeHistory = true)

        assertTrue(prefs.globalSettings.smartContextResume)
        assertNull(prefs.getSharedPreferencesForBackup().getString("video_progress_99999", null))

        val searchItem = com.example.ui.settings.searchSettingsRegistry("smart resume")
            .firstOrNull { it.id == "list_smart_context_resume" }
        assertTrue(searchItem != null)
        assertTrue(searchItem!!.isToggle)
        assertEquals(com.example.model.SettingsCategory.LIST, searchItem.category)
    }

    @Test
    fun `resolveThumbnailProgressFillColor lifts dark muted teal and displayProgress enforces 8 percent floor`() {
        val mutedTeal = androidx.compose.ui.graphics.Color(0xFF1F6A63)
        val lifted = com.example.ui.library.resolveThumbnailProgressFillColor(mutedTeal)
        val hsv = FloatArray(3)
        val argb = android.graphics.Color.argb(
            (lifted.alpha * 255f).toInt(),
            (lifted.red * 255f).toInt(),
            (lifted.green * 255f).toInt(),
            (lifted.blue * 255f).toInt()
        )
        android.graphics.Color.colorToHSV(argb, hsv)
        assertTrue("Expected vivid saturation >= 0.70f, got ${hsv[1]}", hsv[1] >= 0.70f)
        assertTrue("Expected lifted value >= 0.88f, got ${hsv[2]}", hsv[2] >= 0.88f)

        val unplayed = testVideoItem(10, "content://v/unplayed", 1_000_000L)
        assertEquals(0f, com.example.ui.library.resolveThumbnailDisplayProgress(unplayed))

        val earlyInProgress = testVideoItem(11, "content://v/early", 1_000_000L, lastPositionMs = 20_000L)
        assertEquals(com.example.model.WatchStatus.IN_PROGRESS, earlyInProgress.watchStatus)
        assertEquals(0.08f, com.example.ui.library.resolveThumbnailDisplayProgress(earlyInProgress))

        val midpoint = testVideoItem(12, "content://v/mid", 1_000_000L, lastPositionMs = 450_000L)
        assertEquals(0.45f, com.example.ui.library.resolveThumbnailDisplayProgress(midpoint), 0.001f)

        val watched = testVideoItem(13, "content://v/done", 1_000_000L, explicitWatched = true)
        assertEquals(1f, com.example.ui.library.resolveThumbnailDisplayProgress(watched))
    }

    @Test
    fun `hiddenPlayerToolIds defaults empty, hides restores resets, and round-trips through backup`() {
        assertTrue(NocturneGlobalSettings().hiddenPlayerToolIds.isEmpty())

        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = com.example.data.NocturnePrefs(app)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        val vm = com.example.ui.NocturneViewModel(app)
        assertTrue(vm.globalSettings.value.hiddenPlayerToolIds.isEmpty())

        vm.hidePlayerToolTile(com.example.model.PlayerToolTile.SHARE.id)
        vm.hidePlayerToolTile(com.example.model.PlayerToolTile.NETWORK_STREAM.id)
        vm.hidePlayerToolTile("non_existent_tool_id")
        assertEquals(
            setOf(
                com.example.model.PlayerToolTile.SHARE.id,
                com.example.model.PlayerToolTile.NETWORK_STREAM.id
            ),
            vm.globalSettings.value.hiddenPlayerToolIds
        )
        assertEquals(
            setOf(
                com.example.model.PlayerToolTile.SHARE.id,
                com.example.model.PlayerToolTile.NETWORK_STREAM.id
            ),
            prefs.globalSettings.hiddenPlayerToolIds
        )

        vm.restorePlayerToolTile(com.example.model.PlayerToolTile.SHARE.id)
        assertEquals(
            setOf(com.example.model.PlayerToolTile.NETWORK_STREAM.id),
            vm.globalSettings.value.hiddenPlayerToolIds
        )

        // Export & restore round-trip
        val exported = com.example.data.NocturneBackupManager.exportBackup(prefs)
        assertTrue(exported.json.contains(com.example.data.NocturnePrefs.KEY_HIDDEN_PLAYER_TOOL_IDS))
        val parsed = com.example.data.NocturneBackupManager.parseAndValidateBackup(exported.json).getOrThrow()

        prefs.getSharedPreferencesForBackup().edit().clear().commit()
        com.example.data.NocturneBackupManager.applyBackup(prefs, parsed, includeHistory = false)
        assertEquals(
            setOf(com.example.model.PlayerToolTile.NETWORK_STREAM.id),
            prefs.globalSettings.hiddenPlayerToolIds
        )

        // Reset clears all hidden tools
        vm.resetHiddenPlayerToolTiles()
        assertTrue(vm.globalSettings.value.hiddenPlayerToolIds.isEmpty())

        // Legacy backup missing hidden tools key resets to emptySet()
        prefs.globalSettings = prefs.globalSettings.copy(
            hiddenPlayerToolIds = setOf(com.example.model.PlayerToolTile.EQUALIZER.id)
        )
        val legacyJson = """
            {"app":"Onyx","schemaVersion":1,"exportedAtMs":1700000000000,"settings":{},"historyAndState":{}}
        """.trimIndent()
        val legacyParsed = com.example.data.NocturneBackupManager.parseAndValidateBackup(legacyJson).getOrThrow()
        com.example.data.NocturneBackupManager.applyBackup(prefs, legacyParsed, includeHistory = false)
        assertTrue(prefs.globalSettings.hiddenPlayerToolIds.isEmpty())
    }

    @Test
    fun `stage1 localization languages, script profiles, typography, and multilingual search invariants`() {
        val langs = com.example.locale.OnyxAppLanguage.entries
        assertEquals(16, langs.size) // SYSTEM + 15 LTR languages
        assertEquals("values-in", com.example.locale.OnyxAppLanguage.INDONESIAN.androidResourceDir)
        assertEquals("values-pt-rBR", com.example.locale.OnyxAppLanguage.PORTUGUESE_BR.androidResourceDir)
        assertEquals("values-zh-rCN", com.example.locale.OnyxAppLanguage.CHINESE_SIMPLIFIED.androidResourceDir)
        assertEquals(
            com.example.locale.OnyxAppLanguage.INDONESIAN,
            com.example.locale.OnyxAppLanguage.fromTag("in")
        )
        assertEquals(
            com.example.locale.OnyxAppLanguage.SYSTEM,
            com.example.locale.OnyxAppLanguage.fromTag("")
        )

        assertEquals(
            com.example.locale.ScriptProfile.DEVANAGARI,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("hi"))
        )
        assertEquals(
            com.example.locale.ScriptProfile.EXTENDED_DIACRITIC_LATIN,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("vi"))
        )
        assertEquals(
            com.example.locale.ScriptProfile.CYRILLIC,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("ru"))
        )
        assertEquals(
            com.example.locale.ScriptProfile.CJK_HANGUL,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("zh-CN"))
        )
        assertEquals(
            com.example.locale.ScriptProfile.CJK_HANGUL,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("ja"))
        )
        assertEquals(
            com.example.locale.ScriptProfile.CJK_HANGUL,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("ko"))
        )
        assertEquals(
            com.example.locale.ScriptProfile.LATIN,
            com.example.locale.resolveActiveScriptProfile(java.util.Locale.forLanguageTag("en"))
        )

        // Latin retains custom font & negative display letterSpacing unchanged
        val latinTypo = com.example.ui.theme.buildAppTypography(
            preset = com.example.model.AppFontPreset.SPACE_GROTESK,
            primaryFamily = com.example.ui.theme.RawSpaceGroteskFontFamily,
            monoFamily = com.example.ui.theme.RawSpaceGroteskFontFamily,
            scriptProfile = com.example.locale.ScriptProfile.LATIN
        )
        assertEquals(null, latinTypo.bodyLarge.platformStyle)
        assertEquals(-0.25f, latinTypo.displayLarge.letterSpacing.value, 0.001f)
        assertEquals(
            com.example.ui.theme.RawSpaceGroteskFontFamily,
            com.example.ui.theme.resolveScriptSafePrimaryFont(
                preset = com.example.model.AppFontPreset.SPACE_GROTESK,
                customFontFamily = null,
                scriptProfile = com.example.locale.ScriptProfile.LATIN
            )
        )

        // Devanagari & Vietnamese zero letterSpacing and enable includeFontPadding with fallback font
        val hiFont = com.example.ui.theme.resolveScriptSafePrimaryFont(
            preset = com.example.model.AppFontPreset.ONYX_DUNE,
            customFontFamily = null,
            scriptProfile = com.example.locale.ScriptProfile.DEVANAGARI
        )
        assertEquals(androidx.compose.ui.text.font.FontFamily.Default, hiFont)
        val hiTypo = com.example.ui.theme.buildAppTypography(
            preset = com.example.model.AppFontPreset.DEFAULT,
            primaryFamily = hiFont,
            monoFamily = hiFont,
            scriptProfile = com.example.locale.ScriptProfile.DEVANAGARI
        )
        assertEquals(0f, hiTypo.labelSmall.letterSpacing.value, 0.001f)
        assertEquals(0f, hiTypo.displayLarge.letterSpacing.value, 0.001f)
        assertEquals(true, hiTypo.bodyMedium.platformStyle?.paragraphStyle?.includeFontPadding)

        val viTypo = com.example.ui.theme.buildAppTypography(
            preset = com.example.model.AppFontPreset.DEFAULT,
            primaryFamily = androidx.compose.ui.text.font.FontFamily.Default,
            monoFamily = androidx.compose.ui.text.font.FontFamily.Default,
            scriptProfile = com.example.locale.ScriptProfile.EXTENDED_DIACRITIC_LATIN
        )
        assertEquals(0f, viTypo.labelLarge.letterSpacing.value, 0.001f)
        assertEquals(true, viTypo.titleMedium.platformStyle?.paragraphStyle?.includeFontPadding)

        // Multilingual Settings Search resolves gen_app_language
        assertTrue(com.example.ui.settings.searchSettingsRegistry("language").any { it.id == "gen_app_language" })
        assertTrue(com.example.ui.settings.searchSettingsRegistry("hindi").any { it.id == "gen_app_language" })
        assertTrue(com.example.ui.settings.searchSettingsRegistry("deutsch").any { it.id == "gen_app_language" })
        assertTrue(com.example.ui.settings.searchSettingsRegistry("日本語").any { it.id == "gen_app_language" })
    }
}
