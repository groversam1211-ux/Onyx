package com.example

import androidx.compose.ui.unit.dp
import com.example.data.OnyxShareHelper
import com.example.data.VideoLibraryScanner
import com.example.model.BottomTab
import com.example.model.NavigationBarMode
import com.example.model.NocturneGlobalSettings
import com.example.model.SubtitleCustomization
import com.example.model.WatchStatus
import com.example.model.isVideoSeenOrWatched
import com.example.model.matchesPlaybackTargetStrings
import com.example.model.normalizeFolderPath
import com.example.model.normalizeMediaPathForMatch
import com.example.model.withUniqueLazyKeys
import com.example.player.OnyxAssSupport
import com.example.ui.components.OnyxAutoHideScrollTracker
import com.example.ui.components.computeNextAutoHideProgress
import com.example.ui.components.onyxDockClearanceAboveNavBarDp
import com.example.ui.components.onyxDockPillHeightDp
import com.example.ui.components.resolveAutoHideSettleTarget
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun normalizeFolderPathHandlesSlashesWhitespaceAndTrailingSeparator() {
    assertEquals("", normalizeFolderPath(null))
    assertEquals("", normalizeFolderPath("   "))
    assertEquals(
      "/storage/emulated/0/Movies",
      normalizeFolderPath("  /storage/emulated/0//Movies\\  ")
    )
    assertEquals("/", normalizeFolderPath("///"))
  }

  @Test
  fun withUniqueLazyKeysPreservesUniqueKeysAndDisambiguatesAcrossSections() {
    val sharedCounts = HashMap<String, Int>()
    val pinned = listOf("-1739773001_/storage/emulated/0/movies")
      .withUniqueLazyKeys(sharedCounts) { it }
    val unpinned = listOf(
      "-1739773001_/storage/emulated/0/movies",
      "-1739773001_/storage/emulated/999/movies",
      ""
    ).withUniqueLazyKeys(sharedCounts) { it }

    assertEquals(listOf("-1739773001_/storage/emulated/0/movies"), pinned.map { it.second })
    assertEquals(
      listOf(
        "-1739773001_/storage/emulated/0/movies#dup1",
        "-1739773001_/storage/emulated/999/movies",
        "empty"
      ),
      unpinned.map { it.second }
    )
  }

  @Test
  fun normalizeMediaPathForMatchNormalizesFileSchemeAndCase() {
    assertEquals("", normalizeMediaPathForMatch(null))
    assertEquals(
      "/storage/emulated/0/movies/episode_01.mp4",
      normalizeMediaPathForMatch("  file:///storage/emulated/0/Movies/Episode_01.mp4/  ")
    )
  }

  @Test
  fun matchesPlaybackTargetStringsMatchesExactMatchedAndCanonicalPaths() {
    // Exact URI match
    assertTrue(
      matchesPlaybackTargetStrings(
        selfUri = "content://media/external/video/media/42",
        selfMatchedUri = null,
        selfPath = "/storage/emulated/0/Anime/Ep1.mkv",
        selfId = 42L,
        selfBucketId = "100",
        targetUri = "content://media/external/video/media/42",
        targetMatchedUri = null,
        targetPath = "/storage/emulated/0/Anime/Ep1.mkv",
        targetId = 42L,
        targetBucketId = "100"
      )
    )

    // External URI matched to internal library item
    assertTrue(
      matchesPlaybackTargetStrings(
        selfUri = "content://media/external/video/media/42",
        selfMatchedUri = null,
        selfPath = "/storage/emulated/0/Anime/Ep1.mkv",
        selfId = 42L,
        selfBucketId = "100",
        targetUri = "content://com.android.providers.downloads/doc/9",
        targetMatchedUri = "content://media/external/video/media/42",
        targetPath = "",
        targetId = -1L,
        targetBucketId = ""
      )
    )

    // Canonical path match when URI scheme differs (content:// vs file://)
    assertTrue(
      matchesPlaybackTargetStrings(
        selfUri = "content://media/external/video/media/42",
        selfMatchedUri = null,
        selfPath = "/storage/emulated/0/Anime/Ep1.mkv",
        selfId = 42L,
        selfBucketId = "100",
        targetUri = "file:///storage/emulated/0/Anime/Ep1.mkv",
        targetMatchedUri = null,
        targetPath = "/storage/emulated/0/anime/ep1.mkv",
        targetId = 999L,
        targetBucketId = "100"
      )
    )

    // Distinct files in the same folder do not match
    assertFalse(
      matchesPlaybackTargetStrings(
        selfUri = "content://media/external/video/media/42",
        selfMatchedUri = null,
        selfPath = "/storage/emulated/0/Anime/Ep1.mkv",
        selfId = 42L,
        selfBucketId = "100",
        targetUri = "content://media/external/video/media/43",
        targetMatchedUri = null,
        targetPath = "/storage/emulated/0/Anime/Ep2.mkv",
        targetId = 43L,
        targetBucketId = "100"
      )
    )
  }

  @Test
  fun isVideoSeenOrWatchedRespectsExplicitOverrideAndHistoryProgress() {
    // Explicit Unwatched clears seen state even when prior playback existed
    assertFalse(
      isVideoSeenOrWatched(
        explicitWatched = false,
        watchStatus = WatchStatus.UNWATCHED,
        watchCount = 2,
        lastPlayedTimestamp = 1_700_000_000_000L,
        lastPositionMs = 45_000L
      )
    )

    // Explicit Watched marks video as seen
    assertTrue(
      isVideoSeenOrWatched(
        explicitWatched = true,
        watchStatus = WatchStatus.WATCHED,
        watchCount = 0,
        lastPlayedTimestamp = 0L,
        lastPositionMs = 0L
      )
    )

    // Completed or previously played video counts as seen
    assertTrue(
      isVideoSeenOrWatched(
        explicitWatched = null,
        watchStatus = WatchStatus.WATCHED,
        watchCount = 1,
        lastPlayedTimestamp = 1_700_000_000_000L,
        lastPositionMs = 95_000L
      )
    )
    assertTrue(
      isVideoSeenOrWatched(
        explicitWatched = null,
        watchStatus = WatchStatus.IN_PROGRESS,
        watchCount = 1,
        lastPlayedTimestamp = 1_700_000_000_000L,
        lastPositionMs = 15_000L
      )
    )

    // Fresh unplayed video remains crisp/unseen
    assertFalse(
      isVideoSeenOrWatched(
        explicitWatched = null,
        watchStatus = WatchStatus.UNWATCHED,
        watchCount = 0,
        lastPlayedTimestamp = 0L,
        lastPositionMs = 0L
      )
    )
  }

  @Test
  fun onyxShareHelperClassifiesLocalContentFilesVaultAndStreams() {
    assertEquals(
      OnyxShareHelper.ShareSourceKind.LOCAL_CONTENT_URI,
      OnyxShareHelper.classifyShareSource(
        uriString = "content://media/external/video/media/1000698548",
        filePath = "/storage/emulated/0/Download/stash_deck.mp4"
      )
    )
    assertEquals(
      OnyxShareHelper.ShareSourceKind.LOCAL_FILE_PATH,
      OnyxShareHelper.classifyShareSource(
        uriString = "file:///storage/emulated/0/.Hidden/episode.mkv",
        filePath = "/storage/emulated/0/.Hidden/episode.mkv"
      )
    )
    assertEquals(
      OnyxShareHelper.ShareSourceKind.LOCAL_FILE_PATH,
      OnyxShareHelper.classifyShareSource(
        uriString = "/storage/emulated/0/Movies/sample.webm",
        filePath = "/storage/emulated/0/Movies/sample.webm"
      )
    )
    assertEquals(
      OnyxShareHelper.ShareSourceKind.VAULT_PROTECTED,
      OnyxShareHelper.classifyShareSource(
        uriString = "file:///storage/emulated/0/.OnyxVault/locked_clip.oxv",
        filePath = "/storage/emulated/0/.OnyxVault/locked_clip.oxv"
      )
    )
    assertEquals(
      OnyxShareHelper.ShareSourceKind.REMOTE_STREAM,
      OnyxShareHelper.classifyShareSource(
        uriString = "https://cdn.example.com/stream/playlist.m3u8",
        filePath = ""
      )
    )
    assertEquals(
      OnyxShareHelper.ShareSourceKind.REMOTE_STREAM,
      OnyxShareHelper.classifyShareSource(
        uriString = "rtsp://192.168.1.20:554/live",
        filePath = ""
      )
    )
    assertEquals(
      OnyxShareHelper.ShareSourceKind.REMOTE_STREAM,
      OnyxShareHelper.classifyShareSource(
        uriString = "content://media/external/video/media/42",
        filePath = "",
        isSampleStream = true
      )
    )
  }

  @Test
  fun onyxShareHelperResolvesSpecificVideoMimeAndFallsBackSafely() {
    assertEquals(
      "video/x-matroska",
      OnyxShareHelper.resolveShareMimeType(
        rawMime = "video/x-matroska",
        resolverMime = null,
        pathOrUri = "/storage/emulated/0/Movies/episode.mkv"
      )
    )
    assertEquals(
      "video/mp4",
      OnyxShareHelper.resolveShareMimeType(
        rawMime = "application/octet-stream",
        resolverMime = "video/*",
        pathOrUri = "/storage/emulated/0/Movies/stash_deck.mp4"
      )
    )
    assertEquals(
      "video/webm",
      OnyxShareHelper.resolveShareMimeType(
        rawMime = "",
        resolverMime = null,
        pathOrUri = "file:///storage/emulated/0/Clips/demo.webm?foo=1"
      )
    )
    assertEquals(
      "video/*",
      OnyxShareHelper.resolveShareMimeType(
        rawMime = "",
        resolverMime = null,
        pathOrUri = "/storage/emulated/0/Clips/unknown_container",
        systemMimeFromExtension = { null }
      )
    )
    assertEquals(
      "video/mp4",
      OnyxShareHelper.resolveCommonVideoMimeType(listOf("video/mp4", "video/mp4"))
    )
    assertEquals(
      "video/*",
      OnyxShareHelper.resolveCommonVideoMimeType(listOf("video/mp4", "video/x-matroska"))
    )
  }

  @Test
  fun nativeAssStylingDefaultsOnAndTimingComputesSyncAndSpeed() {
    assertTrue(SubtitleCustomization().nativeAssStylingEnabled)
    assertEquals(
      10_000_000L,
      OnyxAssSupport.computeEffectiveAssTimeUs(
        mediaTimeUs = 10_000_000L,
        syncOffsetMs = 0L,
        speedMultiplier = 1.0f
      )
    )
    assertEquals(
      11_400_000L,
      OnyxAssSupport.computeEffectiveAssTimeUs(
        mediaTimeUs = 10_000_000L,
        syncOffsetMs = 500L,
        speedMultiplier = 1.2f
      )
    )
    assertEquals(
      0L,
      OnyxAssSupport.computeEffectiveAssTimeUs(
        mediaTimeUs = 200_000L,
        syncOffsetMs = 500L,
        speedMultiplier = 1.0f
      )
    )
  }

  @Test
  fun fallbackCueSanitizerFiltersAssVectorDrawingsAndDeduplicatesConcurrentCues() {
    assertTrue(OnyxAssSupport.isAssVectorDrawingLine("m 0 0 l 804 0 804 3 0 3"))
    assertTrue(OnyxAssSupport.isAssVectorDrawingLine("  n -12.5 4.25 b 1 2 3 4 5 6 s 7 8 p 9 10 c "))
    assertFalse(OnyxAssSupport.isAssVectorDrawingLine("Meet at 10:30"))
    assertFalse(OnyxAssSupport.isAssVectorDrawingLine("The total is $12.50"))
    assertFalse(OnyxAssSupport.isAssVectorDrawingLine("1 2 3"))
    assertFalse(OnyxAssSupport.isAssVectorDrawingLine("m 12 is fine"))

    // Vector-only cue is dropped completely
    assertEquals(
      null,
      OnyxAssSupport.sanitizeFallbackCueText("{\\p1}m 0 0 l 804 0 804 3 0 3{\\p0}")
    )

    // Multi-line vector continuation lines are dropped, keeping actual dialogue
    assertEquals(
      "Episode Title",
      OnyxAssSupport.sanitizeFallbackCueText("{\\p1}m 0 0\nl 100 0 100 50\nc\n{\\p0}Episode Title")
    )

    // Normal dialogue containing numbers or prices is preserved intact
    assertEquals(
      "Meet at 10:30\nBring $12.50",
      OnyxAssSupport.sanitizeFallbackCueText("<i>Meet at 10:30</i>\nBring $12.50")
    )

    // Concurrent duplicate fansub layers (outline + glow + fill) collapse cleanly while keeping order
    val cues = listOf(
      androidx.media3.common.text.Cue.Builder().setText("{\\p1}m 0 0 l 804 0 804 3 0 3{\\p0}").build(),
      androidx.media3.common.text.Cue.Builder().setText("{\\blur3\\3c&H000000&}Don't move!").build(),
      androidx.media3.common.text.Cue.Builder().setText("{\\c&HFFFFFF&}Don't move!").build(),
      androidx.media3.common.text.Cue.Builder().setText("{\\an8}Chapter 2: 14:30").build(),
      androidx.media3.common.text.Cue.Builder().setText("{\\an8\\bord2}Chapter 2: 14:30").build()
    )
    assertEquals(
      "Don't move!\nChapter 2: 14:30",
      OnyxAssSupport.formatSanitizedFallbackCuesText(cues)
    )
    val sanitizedCues = OnyxAssSupport.sanitizeFallbackCueGroup(cues)
    assertEquals(2, sanitizedCues.size)
    assertEquals("Don't move!", sanitizedCues[0].text?.toString())
    assertEquals("Chapter 2: 14:30", sanitizedCues[1].text?.toString())
  }

  @Test
  fun subtitleFormatLabelUnwrapsMedia3CuesAndNeverShowsRawMimeOrMedia3Cues() {
    val cuesMime = androidx.media3.common.MimeTypes.APPLICATION_MEDIA3_CUES
    assertEquals(
      androidx.media3.common.MimeTypes.APPLICATION_SUBRIP,
      OnyxAssSupport.resolveEffectiveSubtitleMimeType(cuesMime, codecs = "application/x-subrip")
    )
    assertEquals(
      androidx.media3.common.MimeTypes.TEXT_SSA,
      OnyxAssSupport.resolveEffectiveSubtitleMimeType(cuesMime, codecs = "text/x-ssa")
    )
    assertEquals(
      androidx.media3.common.MimeTypes.TEXT_VTT,
      OnyxAssSupport.resolveEffectiveSubtitleMimeType(cuesMime, codecs = "webvtt")
    )
    assertEquals(
      androidx.media3.common.MimeTypes.APPLICATION_PGS,
      OnyxAssSupport.resolveEffectiveSubtitleMimeType(cuesMime, codecs = "hdmv_pgs_subtitle")
    )
    assertEquals(
      androidx.media3.common.MimeTypes.APPLICATION_VOBSUB,
      OnyxAssSupport.resolveEffectiveSubtitleMimeType(cuesMime, codecs = "dvd_subtitle")
    )
    assertEquals(
      null,
      OnyxAssSupport.resolveEffectiveSubtitleMimeType(cuesMime, codecs = null)
    )

    // Labels are clean and human-readable — never MEDIA3-CUES or raw MIME strings
    assertEquals("SRT", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_SUBRIP))
    assertEquals("ASS / SSA", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.TEXT_SSA))
    assertEquals("WebVTT", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.TEXT_VTT))
    assertEquals("TTML", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_TTML))
    assertEquals("TX3G", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_TX3G))
    assertEquals("PGS · Image", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_PGS))
    assertEquals("VobSub · Image", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_VOBSUB))
    assertEquals("DVB · Image", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_DVBSUBS))
    assertEquals("CC", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_CEA608))
    assertEquals("CC", OnyxAssSupport.formatSubtitleFormatLabel(androidx.media3.common.MimeTypes.APPLICATION_CEA708))
    assertEquals("Embedded", OnyxAssSupport.formatSubtitleFormatLabel(cuesMime, fallbackCodecInfo = "MEDIA3-CUES"))
    assertEquals("TEXT", OnyxAssSupport.formatSubtitleBadge(cuesMime, fallbackCodecInfo = "MEDIA3-CUES"))

    // External sideloaded files prefix cleanly
    assertEquals(
      "External · SRT",
      OnyxAssSupport.formatSubtitleFormatLabel(null, isExternal = true, fileName = "movie.srt")
    )
    assertEquals(
      "External · ASS / SSA",
      OnyxAssSupport.formatSubtitleFormatLabel(null, isExternal = true, fileName = "anime.ass")
    )
    assertEquals(
      "External · WebVTT",
      OnyxAssSupport.formatSubtitleFormatLabel(null, isExternal = true, fileName = "captions.vtt")
    )
    assertEquals(
      "External Subtitle",
      OnyxAssSupport.formatSubtitleFormatLabel(null, isExternal = true, fileName = "captions.unknown")
    )

    // Media3 transcoded Format routing checks
    val assTranscoded = androidx.media3.common.Format.Builder()
      .setSampleMimeType(cuesMime)
      .setCodecs("text/x-ass")
      .build()
    val srtTranscoded = androidx.media3.common.Format.Builder()
      .setSampleMimeType(cuesMime)
      .setCodecs("application/x-subrip")
      .build()
    val pgsTranscoded = androidx.media3.common.Format.Builder()
      .setSampleMimeType(cuesMime)
      .setCodecs("application/pgs")
      .build()
    assertTrue(OnyxAssSupport.isAssSubtitleFormat(assTranscoded))
    assertFalse(OnyxAssSupport.isAssSubtitleFormat(srtTranscoded))
    assertFalse(OnyxAssSupport.isAssSubtitleFormat(pgsTranscoded))
    assertTrue(OnyxAssSupport.isBitmapSubtitleFormat(pgsTranscoded))
    assertFalse(OnyxAssSupport.isBitmapSubtitleFormat(srtTranscoded))
  }

  @Test
  fun supplementDirectoryBlocklistAndNomediaRulesRespectHiddenPreference() {
    val systemBlockedDirs = listOf(
      "Android",
      "android",
      "LOST.DIR",
      ".thumbnails",
      ".trash",
      ".Trash",
      "Trash",
      "cache",
      "temp",
      ".OnyxVault",
      ".onyx_vault",
      ".trashed-1739773001"
    )
    for (dir in systemBlockedDirs) {
      assertTrue(
        "Expected $dir blocked when hidden OFF",
        VideoLibraryScanner.shouldSkipSupplementDirectory(dir, hasNomedia = false, showHiddenFolders = false)
      )
      assertTrue(
        "Expected $dir blocked even when hidden ON",
        VideoLibraryScanner.shouldSkipSupplementDirectory(dir, hasNomedia = false, showHiddenFolders = true)
      )
    }

    assertTrue(
      VideoLibraryScanner.shouldSkipSupplementDirectory("Download", hasNomedia = false, showHiddenFolders = false, isVaultDir = true)
    )

    // Dot folders & .nomedia folders are skipped unless showHiddenFolders is enabled
    assertTrue(
      VideoLibraryScanner.shouldSkipSupplementDirectory(".SecretAnime", hasNomedia = false, showHiddenFolders = false)
    )
    assertFalse(
      VideoLibraryScanner.shouldSkipSupplementDirectory(".SecretAnime", hasNomedia = false, showHiddenFolders = true)
    )
    assertTrue(
      VideoLibraryScanner.shouldSkipSupplementDirectory("Torrents", hasNomedia = true, showHiddenFolders = false)
    )
    assertFalse(
      VideoLibraryScanner.shouldSkipSupplementDirectory("Torrents", hasNomedia = true, showHiddenFolders = true)
    )

    // Normal user directories always pass
    assertFalse(
      VideoLibraryScanner.shouldSkipSupplementDirectory("Download", hasNomedia = false, showHiddenFolders = false)
    )
  }

  @Test
  fun supplementVideoFileFilterValidatesExtensionsTempSuffixesAndMinSize() {
    val validSize = VideoLibraryScanner.MIN_SUPPLEMENT_VIDEO_SIZE_BYTES
    val allowedExts = listOf(
      "mkv", "mp4", "m4v", "webm", "mov", "avi",
      "ts", "m2ts", "flv", "3gp", "wmv", "mpg", "mpeg"
    )
    assertEquals(allowedExts.toSet(), VideoLibraryScanner.STRICT_SUPPLEMENT_VIDEO_EXTENSIONS)

    for (ext in allowedExts) {
      assertTrue(
        "Expected .$ext to be eligible",
        VideoLibraryScanner.isEligibleUnindexedVideoFile("Episode_01.$ext", validSize)
      )
      assertTrue(
        "Expected .${ext.uppercase()} to be eligible (case-insensitive)",
        VideoLibraryScanner.isEligibleUnindexedVideoFile("Episode_01.${ext.uppercase()}", validSize)
      )
    }

    // Reject dot-prefixed / pending / trashed files
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile(".pending-12345-episode.mkv", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile(".trashed-12345-episode.mp4", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("._episode.mkv", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile(".hidden.mp4", validSize))

    // Reject temp / partial download suffixes & vault files
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("episode.mkv.part", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("episode.mkv.tmp", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("episode.mkv.!qb", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("episode.mp4.crdownload", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("episode.mp4.download", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("locked.oxv", validSize))

    // Reject < 256 KB
    assertFalse(
      VideoLibraryScanner.isEligibleUnindexedVideoFile(
        "tiny_sample.mkv",
        VideoLibraryScanner.MIN_SUPPLEMENT_VIDEO_SIZE_BYTES - 1L
      )
    )

    // Reject non-video extensions & files without extensions
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("poster.jpg", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("subtitles.ass", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("installer.apk", validSize))
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("README", validSize))

    // Respect user-disabled default extension while still allowing extra strict extensions like m2ts/wmv
    val customWithoutFlv = NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS - "flv"
    assertFalse(VideoLibraryScanner.isEligibleUnindexedVideoFile("clip.flv", validSize, customWithoutFlv))
    assertTrue(VideoLibraryScanner.isEligibleUnindexedVideoFile("bluray.m2ts", validSize, customWithoutFlv))

    // Playability metadata check
    assertTrue(VideoLibraryScanner.isPlayableProbedMetadata(durationMs = 120_000L, width = 0, height = 0))
    assertTrue(VideoLibraryScanner.isPlayableProbedMetadata(durationMs = 0L, width = 1920, height = 1080))
    assertFalse(VideoLibraryScanner.isPlayableProbedMetadata(durationMs = 0L, width = 0, height = 0))
    assertFalse(VideoLibraryScanner.isPlayableProbedMetadata(durationMs = 0L, width = 1920, height = 0))
  }

  @Test
  fun bottomTabSanitizeTabsAllowsHomeReorderingAndAlwaysPreservesHomeAndSettings() {
    assertEquals(BottomTab.DEFAULT_TABS, BottomTab.sanitizeTabs(null))
    assertEquals(BottomTab.DEFAULT_TABS, BottomTab.sanitizeTabs(emptyList()))
    assertEquals(BottomTab.DEFAULT_TABS, BottomTab.sanitizeTabs(listOf("UNKNOWN_TAB")))

    // User missing both HOME and SETTINGS gets both restored (HOME inserted at 0, SETTINGS appended)
    assertEquals(
      listOf(BottomTab.HOME, BottomTab.HISTORY, BottomTab.SETTINGS),
      BottomTab.sanitizeTabs(listOf("HISTORY"))
    )

    // Reordered HOME position is strictly preserved
    assertEquals(
      listOf(BottomTab.SEARCH, BottomTab.HOME, BottomTab.SETTINGS),
      BottomTab.sanitizeTabs(listOf("SEARCH", "HOME", "SETTINGS"))
    )
    assertEquals(
      listOf(BottomTab.HISTORY, BottomTab.SEARCH, BottomTab.SETTINGS, BottomTab.HOME),
      BottomTab.sanitizeTabs(listOf("HISTORY", "SEARCH", "SETTINGS", "HOME"))
    )

    // Missing SETTINGS with 5 non-Settings tabs keeps HOME + SETTINGS while trimming non-locked tabs from right
    assertEquals(
      listOf(BottomTab.HOME, BottomTab.HISTORY, BottomTab.SEARCH, BottomTab.VAULT, BottomTab.SETTINGS),
      BottomTab.sanitizeTabs(listOf("HISTORY", "SEARCH", "VAULT", "PLAYLISTS", "FAVORITES"))
    )

    // Deduplication and SETTINGS preservation when list exceeds MAX_ACTIVE_TABS
    assertEquals(
      listOf(BottomTab.HISTORY, BottomTab.HOME, BottomTab.SEARCH, BottomTab.VAULT, BottomTab.SETTINGS),
      BottomTab.sanitizeTabs(listOf("HISTORY", "HOME", "HISTORY", "SEARCH", "VAULT", "PLAYLISTS", "SETTINGS"))
    )

    // 5 valid tabs including HOME and SETTINGS preserves order
    assertEquals(
      listOf(BottomTab.PLAYLISTS, BottomTab.HOME, BottomTab.SETTINGS, BottomTab.SEARCH, BottomTab.FAVORITES),
      BottomTab.sanitizeTabs(listOf("PLAYLISTS", "HOME", "SETTINGS", "SEARCH", "FAVORITES"))
    )

    assertTrue(BottomTab.HOME.isLocked)
    assertTrue(BottomTab.SETTINGS.isLocked)
    assertFalse(BottomTab.HISTORY.isLocked)
  }

  @Test
  fun navigationBarModeAndDockPillSizingBehaveAsExpected() {
    assertEquals(NavigationBarMode.FIXED, NavigationBarMode.fromStorageName(null))
    assertEquals(NavigationBarMode.FIXED, NavigationBarMode.fromStorageName("invalid"))
    assertEquals(NavigationBarMode.AUTO_HIDE, NavigationBarMode.fromStorageName("auto_hide"))
    assertEquals(NavigationBarMode.HIDDEN, NavigationBarMode.fromStorageName("HIDDEN"))

    assertEquals(70.dp, onyxDockPillHeightDp(showLabels = true, heightPercent = 100))
    assertEquals(52.5.dp, onyxDockPillHeightDp(showLabels = true, heightPercent = 75))
    assertEquals(91.dp, onyxDockPillHeightDp(showLabels = true, heightPercent = 130))
    assertEquals(58.dp, onyxDockPillHeightDp(showLabels = false, heightPercent = 100))
    assertEquals(43.5.dp, onyxDockPillHeightDp(showLabels = false, heightPercent = 75))
    // Out-of-range percents clamp cleanly to 75..130
    assertEquals(52.5.dp, onyxDockPillHeightDp(showLabels = true, heightPercent = 10))
    assertEquals(91.dp, onyxDockPillHeightDp(showLabels = true, heightPercent = 999))

    assertEquals(94.dp, onyxDockClearanceAboveNavBarDp(showLabels = true, heightPercent = 100))
    assertEquals(82.dp, onyxDockClearanceAboveNavBarDp(showLabels = false, heightPercent = 100))
    assertEquals(115.dp, onyxDockClearanceAboveNavBarDp(showLabels = true, heightPercent = 130))
  }

  @Test
  fun onyxAutoHideScrollTrackerAppliesThresholdIgnoresHorizontalAndResetsOnReversal() {
    val tracker = OnyxAutoHideScrollTracker(thresholdPx = 40f)
    assertTrue(tracker.isVisible)

    // Horizontal gesture (|x| >= |y|) and sub-0.5f noise must not affect accumulator or visibility
    tracker.onPostScroll(consumedX = -50f, consumedY = -45f)
    tracker.onPostScroll(consumedX = 0f, consumedY = -0.5f)
    assertTrue(tracker.isVisible)
    assertEquals(0f, tracker.accumulatedDeltaY, 0.01f)

    // Sub-threshold downward scroll leaves dock visible
    tracker.onPostScroll(consumedX = 0f, consumedY = -25f)
    assertTrue(tracker.isVisible)

    // Crossing threshold hides dock
    tracker.onPostScroll(consumedX = 0f, consumedY = -20f)
    assertFalse(tracker.isVisible)

    // Partial upward scroll, then reversal cancels partial upward progress
    tracker.onPostScroll(consumedX = 0f, consumedY = 25f)
    assertFalse(tracker.isVisible)
    tracker.onPostScroll(consumedX = 0f, consumedY = -10f)
    assertFalse(tracker.isVisible)

    // Upward scroll crossing threshold reveals dock
    tracker.onPostScroll(consumedX = 0f, consumedY = 30f)
    assertFalse(tracker.isVisible)
    tracker.onPostScroll(consumedX = 0f, consumedY = 15f)
    assertTrue(tracker.isVisible)

    // Gesture end clears partial accumulation so tiny leftover deltas don't carry over
    tracker.onPostScroll(consumedX = 0f, consumedY = -30f)
    tracker.onGestureEnd()
    assertEquals(0f, tracker.accumulatedDeltaY, 0.01f)
    tracker.onPostScroll(consumedX = 0f, consumedY = -15f)
    assertTrue(tracker.isVisible)

    // Hide then force reveal
    tracker.onPostScroll(consumedX = 0f, consumedY = -30f)
    assertFalse(tracker.isVisible)
    tracker.reveal()
    assertTrue(tracker.isVisible)
  }

  @Test
  fun continuousAutoHideProgressAndFlingSettleMathWork1To1() {
    // Ignores horizontal jitter and tiny noise
    assertNull(computeNextAutoHideProgress(0f, availableDeltaX = -40f, availableDeltaY = -30f, travelDistancePx = 100f))
    assertNull(computeNextAutoHideProgress(0f, availableDeltaX = 0f, availableDeltaY = -0.3f, travelDistancePx = 100f))

    // 1:1 tracking downward scroll (availableDeltaY < 0 increases hideProgress) and upward reveal
    assertEquals(0.25f, computeNextAutoHideProgress(0f, 0f, -25f, 100f)!!, 0.001f)
    assertEquals(1f, computeNextAutoHideProgress(0.8f, 0f, -50f, 100f)!!, 0.001f)
    assertEquals(0.4f, computeNextAutoHideProgress(0.75f, 0f, 35f, 100f)!!, 0.001f)
    assertEquals(0f, computeNextAutoHideProgress(0.2f, 0f, 50f, 100f)!!, 0.001f)

    // Fast fling overrides partial progress immediately
    assertEquals(1f, resolveAutoHideSettleTarget(0.15f, velocityY = -1800f, fastFlingThresholdPxPerSec = 900f), 0.001f)
    assertEquals(0f, resolveAutoHideSettleTarget(0.9f, velocityY = 1800f, fastFlingThresholdPxPerSec = 900f), 0.001f)

    // Gentle release settles around 0.45f threshold
    assertEquals(0f, resolveAutoHideSettleTarget(0.44f, velocityY = 0f, fastFlingThresholdPxPerSec = 900f), 0.001f)
    assertEquals(1f, resolveAutoHideSettleTarget(0.45f, velocityY = 0f, fastFlingThresholdPxPerSec = 900f), 0.001f)
  }
}
