package com.example

import com.example.model.WatchStatus
import com.example.model.isVideoSeenOrWatched
import com.example.model.matchesPlaybackTargetStrings
import com.example.model.normalizeFolderPath
import com.example.model.normalizeMediaPathForMatch
import com.example.model.withUniqueLazyKeys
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
}
