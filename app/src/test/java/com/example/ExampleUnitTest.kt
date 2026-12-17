package com.example

import com.example.model.normalizeFolderPath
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
}
