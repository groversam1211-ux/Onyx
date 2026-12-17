package com.example

import com.example.data.OnyxShareHelper
import com.example.data.VideoLibraryScanner
import com.example.model.NocturneGlobalSettings
import com.example.model.SubtitleCustomization
import com.example.model.WatchStatus
import com.example.model.isVideoSeenOrWatched
import com.example.model.matchesPlaybackTargetStrings
import com.example.model.normalizeFolderPath
import com.example.model.normalizeMediaPathForMatch
import com.example.model.withUniqueLazyKeys
import com.example.player.OnyxAssSupport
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
}
