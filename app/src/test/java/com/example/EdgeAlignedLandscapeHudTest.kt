package com.example

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturneBackupManager
import com.example.data.NocturnePrefs
import com.example.model.NocturneGlobalSettings
import com.example.ui.player.resolveEdgeAlignedHorizontalPadding
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EdgeAlignedLandscapeHudTest {

    @Test
    fun `edgeAlignedLandscapeHud defaults to false in model and prefs`() {
        assertFalse(NocturneGlobalSettings().edgeAlignedLandscapeHud)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        assertFalse(prefs.globalSettings.edgeAlignedLandscapeHud)
    }

    @Test
    fun `backup export and import round trip preserves edgeAlignedLandscapeHud and defaults missing key to false`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = NocturnePrefs(context)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()

        prefs.globalSettings = prefs.globalSettings.copy(edgeAlignedLandscapeHud = true)
        assertTrue(prefs.globalSettings.edgeAlignedLandscapeHud)

        val exported = NocturneBackupManager.exportBackup(prefs)
        val parsed = NocturneBackupManager.parseAndValidateBackup(exported.json).getOrThrow()

        // Overwrite with false, then restore backup containing true.
        prefs.globalSettings = prefs.globalSettings.copy(edgeAlignedLandscapeHud = false)
        assertFalse(prefs.globalSettings.edgeAlignedLandscapeHud)
        NocturneBackupManager.applyBackup(prefs, parsed, includeHistory = false)
        assertTrue(prefs.globalSettings.edgeAlignedLandscapeHud)

        // Simulate older backup missing the key entirely -> must restore cleanly to false.
        val legacyRoot = JSONObject(exported.json)
        legacyRoot.getJSONObject("settings").remove("edge_aligned_landscape_hud")
        val legacyParsed = NocturneBackupManager.parseAndValidateBackup(legacyRoot.toString()).getOrThrow()
        NocturneBackupManager.applyBackup(prefs, legacyParsed, includeHistory = false)
        assertFalse(prefs.globalSettings.edgeAlignedLandscapeHud)
    }

    @Test
    fun `resolveEdgeAlignedHorizontalPadding handles flat phone punch-hole and notch plus 3-button nav`() {
        // Flat / gesture phone: 0.dp / 0.dp -> 10.dp / 10.dp
        assertEquals(
            10.dp to 10.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = 0.dp,
                cutoutEnd = 0.dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )

        // Left punch-hole: 34.dp / 0.dp -> 38.dp / 10.dp
        assertEquals(
            38.dp to 10.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = 34.dp,
                cutoutEnd = 0.dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )

        // Left notch + right 3-button nav: 42.dp / 48.dp -> 46.dp / 54.dp
        assertEquals(
            46.dp to 54.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = 42.dp,
                cutoutEnd = 0.dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 48.dp
            )
        )
    }
}
