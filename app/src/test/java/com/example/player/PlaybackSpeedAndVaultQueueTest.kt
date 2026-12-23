package com.example.player

import android.net.Uri
import com.example.data.OnyxVaultHeaderLock
import com.example.model.LoopMode
import com.example.model.VideoItem
import com.example.ui.player.PLAYBACK_SPEED_PRESETS
import com.example.ui.player.formatSpeedLabel
import com.example.ui.player.isSpeedPresetActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class PlaybackSpeedAndVaultQueueTest {

    private fun makeVideo(
        id: Long,
        path: String,
        title: String = "Video $id"
    ): VideoItem = VideoItem(
        id = id,
        uri = Uri.parse("file://$path"),
        title = title,
        displayName = "$title.mp4",
        durationMs = 60_000L,
        sizeBytes = 1_024L,
        dateAddedSec = 100L,
        dateModifiedSec = 100L,
        width = 1920,
        height = 1080,
        frameRate = 30f,
        bucketId = "b$id",
        bucketName = "Folder",
        path = path
    )

    @Test
    fun quantizePlaybackSpeedPreservesQuarterAndFiveHundredthSteps() {
        assertEquals(0.75f, quantizePlaybackSpeed(0.75f), 0.0001f)
        assertEquals(1.25f, quantizePlaybackSpeed(1.25f), 0.0001f)
        assertEquals(1.75f, quantizePlaybackSpeed(1.75f), 0.0001f)
        assertEquals(1.0f, quantizePlaybackSpeed(1.0f), 0.0001f)
        assertEquals(2.3f, quantizePlaybackSpeed(2.3f), 0.0001f)
        assertEquals(0.1f, quantizePlaybackSpeed(0.01f), 0.0001f)
        assertEquals(5.0f, quantizePlaybackSpeed(9.9f), 0.0001f)
        assertEquals(1.0f, quantizePlaybackSpeed(Float.NaN), 0.0001f)

        PLAYBACK_SPEED_PRESETS.forEach { preset ->
            assertEquals(preset, quantizePlaybackSpeed(preset), 0.0001f)
        }
    }

    @Test
    fun formatSpeedLabelUsesTwoDecimalsOnlyWhenNeeded() {
        assertEquals("0.75x", formatSpeedLabel(0.75f))
        assertEquals("1.25x", formatSpeedLabel(1.25f))
        assertEquals("1.75x", formatSpeedLabel(1.75f))
        assertEquals("0.5x", formatSpeedLabel(0.5f))
        assertEquals("1.0x", formatSpeedLabel(1.0f))
        assertEquals("1.5x", formatSpeedLabel(1.5f))
        assertEquals("2.0x", formatSpeedLabel(2.0f))
        assertEquals("2.3x", formatSpeedLabel(2.3f))
        assertEquals("1.0x", formatSpeedLabel(Float.POSITIVE_INFINITY))
    }

    @Test
    fun presetHighlightUsesStrictTolerance() {
        assertTrue(isSpeedPresetActive(0.75f, 0.75f))
        assertTrue(isSpeedPresetActive(1.25f, 1.25f))
        assertTrue(isSpeedPresetActive(1.254f, 1.25f))
        assertFalse(isSpeedPresetActive(1.256f, 1.25f))
        assertFalse(isSpeedPresetActive(0.8f, 0.75f))
        assertFalse(isSpeedPresetActive(0.77f, 0.75f))
        assertFalse(isSpeedPresetActive(1.3f, 1.25f))
        assertFalse(isSpeedPresetActive(Float.NaN, 1.0f))
    }

    @Test
    fun vaultQueueStrictlyDetachesFromPublicLibraryAndPreservesV2AndLegacyOrder() {
        val vaultA = makeVideo(1L, "/storage/emulated/0/.OnyxVault/a.oxv", "A")
        val public1 = makeVideo(2L, "/storage/emulated/0/Movies/pub1.mp4", "Pub1")
        val vaultB = makeVideo(3L, "/data/user/0/com.example/files/.onyx_vault/b.bin", "B")
        val public2 = makeVideo(4L, "/storage/emulated/0/DCIM/pub2.mp4", "Pub2")
        val vaultC = makeVideo(5L, "/storage/emulated/0/.OnyxVault/c.oxv", "C")
        val mixed = listOf(vaultA, public1, vaultB, public2, vaultC)

        val isVault: (VideoItem) -> Boolean = {
            OnyxVaultHeaderLock.isVaultPath(it.uri.toString()) ||
                OnyxVaultHeaderLock.isVaultPath(it.path)
        }

        val vaultQueue = isolateScopedQueue(mixed, vaultB, isVault)
        assertEquals(listOf(vaultA.uri, vaultB.uri, vaultC.uri), vaultQueue.map { it.uri })

        val publicQueue = isolateScopedQueue(mixed, public1, isVault)
        assertEquals(listOf(public1.uri, public2.uri), publicQueue.map { it.uri })

        val missingTargetQueue = isolateScopedQueue(listOf(public1, public2), vaultA, isVault)
        assertEquals(listOf(vaultA.uri), missingTargetQueue.map { it.uri })

        val emptyQueue = isolateScopedQueue(emptyList(), vaultA, isVault)
        assertEquals(listOf(vaultA.uri), emptyQueue.map { it.uri })
    }

    @Test
    fun sequentialQueueNavigationHandlesWrapStopAndSingleItemVault() {
        // Multi-item Vault queue: OFF stops after last; LOOP_FOLDER wraps last -> first and first -> last
        assertEquals(1, resolveSequentialNextQueueIndex(3, 0, LoopMode.OFF))
        assertEquals(2, resolveSequentialNextQueueIndex(3, 1, LoopMode.OFF))
        assertNull(resolveSequentialNextQueueIndex(3, 2, LoopMode.OFF))
        assertNull(resolveSequentialNextQueueIndex(3, 2, LoopMode.LOOP_ONE))
        assertEquals(0, resolveSequentialNextQueueIndex(3, 2, LoopMode.LOOP_FOLDER))

        assertEquals(0, resolveSequentialPreviousQueueIndex(3, 1, LoopMode.OFF))
        assertEquals(0, resolveSequentialPreviousQueueIndex(3, 0, LoopMode.OFF))
        assertEquals(2, resolveSequentialPreviousQueueIndex(3, 0, LoopMode.LOOP_FOLDER))

        // Single-item Vault queue
        assertNull(resolveSequentialNextQueueIndex(1, 0, LoopMode.OFF))
        assertNull(resolveSequentialNextQueueIndex(1, 0, LoopMode.LOOP_ONE))
        assertEquals(0, resolveSequentialNextQueueIndex(1, 0, LoopMode.LOOP_FOLDER))
        assertEquals(0, resolveSequentialPreviousQueueIndex(1, 0, LoopMode.OFF))
        assertEquals(0, resolveSequentialPreviousQueueIndex(1, 0, LoopMode.LOOP_FOLDER))

        // Empty Vault queue
        assertNull(resolveSequentialNextQueueIndex(0, 0, LoopMode.LOOP_FOLDER))
        assertNull(resolveSequentialPreviousQueueIndex(0, 0, LoopMode.LOOP_FOLDER))
    }
}
