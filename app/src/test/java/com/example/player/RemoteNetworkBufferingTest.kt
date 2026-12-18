package com.example.player

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.StreamQualityOption
import com.example.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemoteNetworkBufferingTest {

    private fun sampleVideo(uri: Uri, isSampleStream: Boolean = false): VideoItem = VideoItem(
        id = 1L,
        uri = uri,
        title = "Sample",
        displayName = "Sample.mp4",
        durationMs = 120_000L,
        sizeBytes = 10_000_000L,
        dateAddedSec = 1L,
        dateModifiedSec = 1L,
        width = 1920,
        height = 1080,
        frameRate = 24f,
        bucketId = "b1",
        bucketName = "Movies",
        path = uri.toString(),
        isSampleStream = isSampleStream
    )

    @Test
    fun isRemoteNetworkUriMatchesOnlyHttpAndHttpsCaseInsensitively() {
        assertTrue(isRemoteNetworkUri(Uri.parse("http://example.com/video.mp4")))
        assertTrue(isRemoteNetworkUri(Uri.parse("https://cdn.example.com/stream.m3u8")))
        assertTrue(isRemoteNetworkUri(Uri.parse("HTTP://EXAMPLE.COM/VIDEO.MKV")))
        assertTrue(isRemoteNetworkUri(Uri.parse("HTTPS://CDN.EXAMPLE.COM/VIDEO.MP4")))

        assertFalse(isRemoteNetworkUri(null))
        assertFalse(isRemoteNetworkUri(Uri.parse("file:///storage/emulated/0/Movies/film.mkv")))
        assertFalse(isRemoteNetworkUri(Uri.parse("content://media/external/video/media/42")))
        assertFalse(isRemoteNetworkUri(Uri.parse("/storage/emulated/0/Movies/film.mkv")))
        assertFalse(isRemoteNetworkUri(Uri.parse("rtsp://example.com/live")))
    }

    @Test
    fun isRemoteNetworkLoadControlTargetRespectsActivePlaybackUriAndStreamQuality() {
        val localFile = sampleVideo(Uri.parse("file:///storage/emulated/0/Movies/local.mkv"))
        val localContent = sampleVideo(Uri.parse("content://media/external/video/media/101"))
        val remoteHttps = sampleVideo(Uri.parse("https://cdn.example.com/movie.mkv"), isSampleStream = true)
        val httpsQuality = StreamQualityOption(
            label = "1080p",
            resolutionHeight = 1080,
            streamUrl = "https://cdn.example.com/1080p.mp4"
        )

        assertFalse(isRemoteNetworkLoadControlTarget(localFile, null))
        assertFalse(isRemoteNetworkLoadControlTarget(localContent, null))
        assertTrue(isRemoteNetworkLoadControlTarget(remoteHttps, null))
        assertTrue(isRemoteNetworkLoadControlTarget(localFile, httpsQuality))
    }

    @Test
    fun computeRemoteNetworkTargetBufferBytesScalesAndClampsStrictlyTo64Through144Mb() {
        val minBytes = 64 * 1024 * 1024
        val maxBytes = 144 * 1024 * 1024

        assertEquals(minBytes, computeRemoteNetworkTargetBufferBytes(0))
        assertEquals(minBytes, computeRemoteNetworkTargetBufferBytes(128))
        assertEquals(minBytes, computeRemoteNetworkTargetBufferBytes(192))

        val mid256 = computeRemoteNetworkTargetBufferBytes(256)
        assertTrue(mid256 in minBytes..maxBytes)
        assertEquals(((256L * 1024L * 1024L * 28L) / 100L).toInt(), mid256)

        val mid384 = computeRemoteNetworkTargetBufferBytes(384)
        assertTrue(mid384 in minBytes..maxBytes)
        assertEquals(((384L * 1024L * 1024L * 28L) / 100L).toInt(), mid384)

        assertEquals(maxBytes, computeRemoteNetworkTargetBufferBytes(576))
        assertEquals(maxBytes, computeRemoteNetworkTargetBufferBytes(1024))
    }

    @OptIn(UnstableApi::class)
    @Test
    fun networkLoadControlUsesAggressiveForwardAnd15sBackBufferWhileLocalRemainsIntact() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val networkLoadControl = buildNetworkLoadControl(app)
        val localLoadControl = buildFastLocalLoadControl(app)

        assertNotNull(networkLoadControl)
        assertNotNull(localLoadControl)
        assertEquals(90_000, REMOTE_NETWORK_MIN_BUFFER_MS)
        assertEquals(120_000, REMOTE_NETWORK_MAX_BUFFER_MS)
        assertEquals(2_500, REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_MS)
        assertEquals(5_000, REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)
        assertEquals(15_000, REMOTE_NETWORK_BACK_BUFFER_MS)
        assertEquals(64 * 1024 * 1024, REMOTE_NETWORK_MIN_TARGET_BUFFER_BYTES)
        assertEquals(144 * 1024 * 1024, REMOTE_NETWORK_MAX_TARGET_BUFFER_BYTES)

        assertEquals(15_000L * 1_000L, networkLoadControl.getBackBufferDurationUs(PlayerId.UNSET))
        assertTrue(networkLoadControl.retainBackBufferFromKeyframe(PlayerId.UNSET))
    }

    @Test
    fun switchingBetweenLocalAndRemoteVideosRebuildsExoPlayerCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = PlayerEngineManager(
            context = app,
            prefs = NocturnePrefs(app),
            eagerInitExoPlayer = true
        )
        try {
            val initialLocalPlayer = engine.exoPlayerFlow.value
            assertNotNull(initialLocalPlayer)

            // Playing a remote HTTPS video must rebuild ExoPlayer with network LoadControl
            val remoteVideo = sampleVideo(Uri.parse("https://example.com/stream.mp4"), isSampleStream = true)
            engine.loadAndPlayVideo(remoteVideo)
            val remotePlayer = engine.exoPlayerFlow.value
            assertNotNull(remotePlayer)
            assertNotSame(initialLocalPlayer, remotePlayer)

            // Reusing the engine for a local file:// video must rebuild back to local LoadControl
            val localVideo = sampleVideo(Uri.parse("file:///storage/emulated/0/Movies/local.mp4"))
            engine.loadAndPlayVideo(localVideo)
            val rebuiltLocalPlayer = engine.exoPlayerFlow.value
            assertNotNull(rebuiltLocalPlayer)
            assertNotSame(remotePlayer, rebuiltLocalPlayer)
        } finally {
            engine.release()
        }
    }
}
