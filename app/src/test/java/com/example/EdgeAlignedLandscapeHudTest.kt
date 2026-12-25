package com.example

import android.content.Context
import android.graphics.Rect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturneBackupManager
import com.example.data.NocturnePrefs
import com.example.model.NocturneGlobalSettings
import com.example.ui.player.resolveEdgeAlignedHorizontalPadding
import com.example.ui.player.resolveObstructedCutoutWidthsPx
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
        // Flat / gesture phone: 0.dp / 0.dp -> 12.dp / 12.dp
        assertEquals(
            12.dp to 12.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = 0.dp,
                cutoutEnd = 0.dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )

        // Left punch-hole: 34.dp / 0.dp -> 38.dp / 12.dp
        assertEquals(
            38.dp to 12.dp,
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

    @Test
    fun `resolveObstructedCutoutWidthsPx ignores center punch-hole and resolves symmetric 12dp padding`() {
        val (leftPx, rightPx) = resolveObstructedCutoutWidthsPx(
            boundingRects = listOf(Rect(0, 490, 95, 590)),
            screenWidthPx = 2400,
            screenHeightPx = 1080
        )
        assertEquals(0, leftPx)
        assertEquals(0, rightPx)

        val density = 3f
        assertEquals(
            12.dp to 12.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = (leftPx / density).dp,
                cutoutEnd = (rightPx / density).dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )
    }

    @Test
    fun `resolveObstructedCutoutWidthsPx clears top-left corner punch-hole only on left`() {
        val (leftPx, rightPx) = resolveObstructedCutoutWidthsPx(
            boundingRects = listOf(Rect(0, 24, 110, 120)),
            screenWidthPx = 2400,
            screenHeightPx = 1080
        )
        assertEquals(110, leftPx)
        assertEquals(0, rightPx)

        val leftDp = (leftPx / 2.75f).dp
        assertEquals(
            (leftDp + 4.dp) to 12.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = leftDp,
                cutoutEnd = 0.dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )
    }

    @Test
    fun `resolveObstructedCutoutWidthsPx clears tall wide left notch only on left`() {
        val (leftPx, rightPx) = resolveObstructedCutoutWidthsPx(
            boundingRects = listOf(Rect(0, 260, 115, 820)),
            screenWidthPx = 2400,
            screenHeightPx = 1080
        )
        assertEquals(115, leftPx)
        assertEquals(0, rightPx)

        val leftDp = (leftPx / 2.75f).dp
        assertEquals(
            (leftDp + 4.dp) to 12.dp,
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = leftDp,
                cutoutEnd = 0.dp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )
    }

    @Test
    fun `resolveObstructedCutoutWidthsPx clears double left and right corner cutouts`() {
        val (leftPx, rightPx) = resolveObstructedCutoutWidthsPx(
            boundingRects = listOf(
                Rect(0, 20, 108, 116),
                Rect(2284, 960, 2400, 1056)
            ),
            screenWidthPx = 2400,
            screenHeightPx = 1080
        )
        assertEquals(108, leftPx)
        assertEquals(116, rightPx)

        val leftDp = (leftPx / 3f).dp
        val rightDp = (rightPx / 3f).dp
        assertEquals(
            (leftDp + 4.dp) to (rightDp + 4.dp),
            resolveEdgeAlignedHorizontalPadding(
                cutoutStart = leftDp,
                cutoutEnd = rightDp,
                waterfallStart = 0.dp,
                waterfallEnd = 0.dp,
                navBarStart = 0.dp,
                navBarEnd = 0.dp
            )
        )
    }
}
