package com.example.player

import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OnyxSubtitleTagResolverTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun normalizeExtensionToTag_mapsSupportedFormatsAndIgnoresUnknown() {
        assertEquals("SRT", OnyxSubtitleTagResolver.normalizeExtensionToTag("file:///movies/demo.srt"))
        assertEquals("ASS", OnyxSubtitleTagResolver.normalizeExtensionToTag("content://subs/ep1.ass?token=1"))
        assertEquals("ASS", OnyxSubtitleTagResolver.normalizeExtensionToTag("episode.SSA"))
        assertEquals("VTT", OnyxSubtitleTagResolver.normalizeExtensionToTag("lecture%201.vtt#frag"))
        assertEquals("PGS", OnyxSubtitleTagResolver.normalizeExtensionToTag("bluray.sup"))
        assertEquals("SUB", OnyxSubtitleTagResolver.normalizeExtensionToTag("classic.sub"))
        assertEquals("SUB", OnyxSubtitleTagResolver.normalizeExtensionToTag("classic.idx"))
        assertNull(OnyxSubtitleTagResolver.normalizeExtensionToTag("video.mkv"))
        assertNull(OnyxSubtitleTagResolver.normalizeExtensionToTag("no_extension"))
    }

    @Test
    fun normalizeMimeToTag_mapsExoPlayerMimeAndLabels() {
        assertEquals("SRT", OnyxSubtitleTagResolver.normalizeMimeToTag(MimeTypes.APPLICATION_SUBRIP))
        assertEquals("ASS", OnyxSubtitleTagResolver.normalizeMimeToTag(MimeTypes.TEXT_SSA))
        assertEquals("ASS", OnyxSubtitleTagResolver.normalizeMimeToTag("ASS / SSA"))
        assertEquals("VTT", OnyxSubtitleTagResolver.normalizeMimeToTag(MimeTypes.TEXT_VTT))
        assertEquals("PGS", OnyxSubtitleTagResolver.normalizeMimeToTag(MimeTypes.APPLICATION_PGS))
        assertEquals("SUB", OnyxSubtitleTagResolver.normalizeMimeToTag(MimeTypes.APPLICATION_VOBSUB))
        assertEquals("SUB", OnyxSubtitleTagResolver.normalizeMimeToTag("VobSub · Image"))
        assertNull(OnyxSubtitleTagResolver.normalizeMimeToTag("video/avc"))
    }

    @Test
    fun indexFolderSidecars_matchesExactAndLanguageTaggedSidecarsWithPriority() {
        val dir = tempFolder.newFolder("Anime")
        java.io.File(dir, "Show.E01.mkv").createNewFile()
        java.io.File(dir, "Show.E01.ass").createNewFile()
        java.io.File(dir, "Show.E01.srt").createNewFile()
        java.io.File(dir, "Movie.2025.en.vtt").createNewFile()
        java.io.File(dir, "Ignore.txt").createNewFile()

        val index = OnyxSubtitleTagResolver.indexFolderSidecars(dir.absolutePath)
        assertEquals("SRT", index["show.e01"])
        assertEquals("VTT", index["movie.2025.en"])
        assertEquals("VTT", index["movie.2025"])
        assertNull(index["ignore"])
    }

    @Test
    fun resolveSubtitleTag_enforcesManualThenSidecarThenEmbeddedPriority() {
        val videoUri = "content://media/video/1"
        val videoPath = "/storage/emulated/0/Movies/Clip.mkv"
        val sidecars = mapOf(
            "/storage/emulated/0/Movies" to mapOf("clip" to "ASS")
        )
        val embedded = mapOf(videoUri to "PGS")

        assertEquals(
            "VTT",
            OnyxSubtitleTagResolver.resolveSubtitleTag(
                videoUri = videoUri,
                videoPath = videoPath,
                displayName = "Clip.mkv",
                manualExternalTags = mapOf(videoUri to "VTT"),
                folderSidecarMaps = sidecars,
                cachedEmbeddedTags = embedded
            )
        )
        assertEquals(
            "ASS",
            OnyxSubtitleTagResolver.resolveSubtitleTag(
                videoUri = videoUri,
                videoPath = videoPath,
                displayName = "Clip.mkv",
                manualExternalTags = emptyMap(),
                folderSidecarMaps = sidecars,
                cachedEmbeddedTags = embedded
            )
        )
        assertEquals(
            "PGS",
            OnyxSubtitleTagResolver.resolveSubtitleTag(
                videoUri = videoUri,
                videoPath = videoPath,
                displayName = "Clip.mkv",
                manualExternalTags = emptyMap(),
                folderSidecarMaps = emptyMap(),
                cachedEmbeddedTags = embedded
            )
        )
        assertNull(
            OnyxSubtitleTagResolver.resolveSubtitleTag(
                videoUri = videoUri,
                videoPath = videoPath,
                displayName = "Clip.mkv",
                manualExternalTags = emptyMap(),
                folderSidecarMaps = emptyMap(),
                cachedEmbeddedTags = emptyMap()
            )
        )
    }
}
