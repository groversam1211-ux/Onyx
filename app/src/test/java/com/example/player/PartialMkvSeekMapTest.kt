package com.example.player

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.abs

@UnstableApi
@RunWith(RobolectricTestRunner::class)
class PartialMkvSeekMapTest {

    private data class ClusterSpec(
        val rawTimestamp: Long,
        val payloadBytes: Int,
        val useBlockGroup: Boolean = false,
        val embedDecoyClusterId: Boolean = false
    )

    private data class BuiltMkv(
        val file: File,
        val clusterOffsets: List<Pair<Long, Long>> // (timeUs, bytePos)
    )

    @Test
    fun partialMkv_binarySearch_seeksAccurately_andClampsBeyondDownloadedFrontier() {
        val durationUs = 200_000_000L // 200s declared movie duration
        // Only first 80s (40%) downloaded: 40 clusters every 2 seconds (0s..78s), ~48 KB each
        val clusters = (0 until 40).map { i ->
            ClusterSpec(
                rawTimestamp = i * 2_000L, // ms with 1_000_000 ns scale
                payloadBytes = 48 * 1024,
                useBlockGroup = (i % 5 == 0),
                embedDecoyClusterId = (i % 3 == 0)
            )
        }
        val built = createSyntheticMkv(
            timecodeScaleNs = 1_000_000L,
            clusters = clusters,
            appendTruncatedTrailingClusterAtMs = 80_000L
        )
        try {
            val seekMap = buildSeekMap(built.file, durationUs)
            assertNotNull(seekMap)
            assertTrue(seekMap!!.isSeekable)
            assertEquals(durationUs, seekMap.durationUs)

            val progress = seekMap.currentProgressState()
            assertNotNull(progress)
            assertTrue(progress!!.isPartialFile)
            assertTrue(
                "Expected maxDownloadedTimeMs >= 78000, was ${progress.maxDownloadedTimeMs}",
                progress.maxDownloadedTimeMs >= 78_000L
            )
            assertTrue(
                "Expected safeMaxSeekTimeMs to leave safety margin below EOF, was ${progress.safeMaxSeekTimeMs}",
                progress.safeMaxSeekTimeMs in 74_000L..77_500L
            )

            // 1. Seek inside downloaded region (35s -> should land at 34s cluster or tight 34s/36s bracket)
            val pts35 = seekMap.getSeekPoints(35_000_000L)
            assertTrue("Seek at 35s must not jump to 00:00", pts35.first.timeUs >= 32_000_000L)
            assertTrue("Seek at 35s must not overshoot target", pts35.first.timeUs <= 35_000_000L)
            val expected34Offset = built.clusterOffsets.first { it.first == pts35.first.timeUs }.second
            assertEquals(expected34Offset, pts35.first.position)

            // 2. Seek at exact cluster timestamp (60s)
            val pts60 = seekMap.getSeekPoints(60_000_000L)
            assertTrue("Seek at 60s should land close to 60s, got ${pts60.first.timeUs}", abs(pts60.first.timeUs - 60_000_000L) <= 2_000_000L)
            val expected60Offset = built.clusterOffsets.first { it.first == pts60.first.timeUs }.second
            assertEquals(expected60Offset, pts60.first.position)

            // 3. Scrubbing / double-tap past downloaded range (75% = 150s, 100% = 200s) MUST clamp safely!
            val pts150 = seekMap.getSeekPoints(150_000_000L)
            assertEquals("Clamped seek should emit a single safe SeekPoint", pts150.first, pts150.second)
            assertTrue("Clamped seek must NOT jump back to 00:00", pts150.first.timeUs >= 72_000_000L)
            assertTrue("Clamped seek must stay below truncated EOF cluster", pts150.first.timeUs <= 78_000_000L)
            val clampedOffset = built.clusterOffsets.first { it.first == pts150.first.timeUs }.second
            assertEquals(clampedOffset, pts150.first.position)

            seekMap.close()
        } finally {
            built.file.delete()
        }
    }

    @Test
    fun partialMkv_liveGrowingFile_expandsSeekableRangeAutomatically() {
        val durationUs = 200_000_000L
        // Initial 40%: 0s..78s (clusters every 2s)
        val initialClusters = (0 until 40).map { i ->
            ClusterSpec(rawTimestamp = i * 2_000L, payloadBytes = 32 * 1024)
        }
        val built = createSyntheticMkv(timecodeScaleNs = 1_000_000L, clusters = initialClusters)
        try {
            val seekMap = buildSeekMap(built.file, durationUs)!!
            // Initially seeking to 130s (65%) clamps near ~76s
            val beforeGrow = seekMap.getSeekPoints(130_000_000L)
            assertTrue("Before growth, 130s must clamp <= 78s", beforeGrow.first.timeUs <= 78_000_000L)

            // Now simulate downloader appending 40% -> 80% (80s..158s) live to the same file on disk!
            val appendedOffsets = mutableListOf<Pair<Long, Long>>()
            FileOutputStream(built.file, true).use { out ->
                var currentPos = built.file.length()
                for (i in 40 until 80) {
                    val timeMs = i * 2_000L
                    val bytes = encodeCluster(ClusterSpec(rawTimestamp = timeMs, payloadBytes = 32 * 1024))
                    appendedOffsets.add((timeMs * 1_000L) to currentPos)
                    out.write(bytes)
                    currentPos += bytes.size
                }
                out.flush()
            }

            // Without recreating SeekMap, seeking to 130s (65%) MUST immediately resolve the newly downloaded Cluster!
            val afterGrow = seekMap.getSeekPoints(130_000_000L)
            assertTrue(
                "After file grew to 80%, seek at 130s should resolve ~130s, got ${afterGrow.first.timeUs}",
                afterGrow.first.timeUs in 128_000_000L..130_000_000L
            )
            val expectedOffset = appendedOffsets.first { it.first == afterGrow.first.timeUs }.second
            assertEquals(expectedOffset, afterGrow.first.position)

            val refreshed = seekMap.refreshOnIo()
            assertNotNull(refreshed)
            assertTrue("Refreshed maxDownloadedTimeMs should advance to ~158s", refreshed!!.maxDownloadedTimeMs >= 156_000L)
            assertTrue("Still partial at 80%", refreshed.isPartialFile)

            // Append remaining 80% -> 100% (160s..200s) -> completes download!
            FileOutputStream(built.file, true).use { out ->
                for (i in 80..100) {
                    out.write(encodeCluster(ClusterSpec(rawTimestamp = i * 2_000L, payloadBytes = 32 * 1024)))
                }
                out.flush()
            }
            val completed = seekMap.refreshOnIo()
            assertNotNull(completed)
            assertFalse("Once 100% downloaded, isPartialFile should become false", completed!!.isPartialFile)

            seekMap.close()
        } finally {
            built.file.delete()
        }
    }

    @Test
    fun partialMkv_preallocatedSparseFile_detectsDownloadedFrontierAndSeeksCleanly() {
        val durationUs = 200_000_000L
        // 40% downloaded (0s..78s) + 60% trailing zero bytes pre-allocated on disk
        val clusters = (0 until 40).map { i ->
            ClusterSpec(rawTimestamp = i * 2_000L, payloadBytes = 32 * 1024)
        }
        val built = createSyntheticMkv(
            timecodeScaleNs = 1_000_000L,
            clusters = clusters,
            trailingZeroPaddingBytes = 3 * 1024 * 1024 // 3 MB trailing zeros
        )
        try {
            val seekMap = buildSeekMap(built.file, durationUs)!!
            val progress = seekMap.currentProgressState()!!
            assertTrue("Sparse file must be detected as partial", progress.isPartialFile)
            assertTrue("Sparse frontier should be ~78s, got ${progress.maxDownloadedTimeMs}", progress.maxDownloadedTimeMs in 76_000L..79_000L)

            val pts50 = seekMap.getSeekPoints(50_000_000L)
            assertTrue("Seek at 50s in sparse file should land near 50s, got ${pts50.first.timeUs}", pts50.first.timeUs in 48_000_000L..50_000_000L)

            val pts170 = seekMap.getSeekPoints(170_000_000L)
            assertTrue("Seek past sparse frontier must clamp safely near 74-76s, got ${pts170.first.timeUs}", pts170.first.timeUs in 72_000_000L..77_000_000L)

            seekMap.close()
        } finally {
            built.file.delete()
        }
    }

    @Test
    fun partialMkv_large4kClusters_andNonDefaultTimestampScale_doNotCollapseToZero() {
        // Non-default TimestampScale = 500_000 ns (0.5ms per tick) + large 2.5 MB 4K clusters!
        val durationUs = 100_000_000L // 100s total
        // 10 clusters * 4s each = 40s downloaded, each cluster = 2.5 MB (> old 1 MB scan cap!)
        val clusters = (0 until 10).map { i ->
            ClusterSpec(
                rawTimestamp = i * 8_000L, // 8000 ticks * 0.5ms = 4s per cluster
                payloadBytes = 2560 * 1024, // 2.5 MB
                embedDecoyClusterId = true
            )
        }
        val built = createSyntheticMkv(timecodeScaleNs = 500_000L, clusters = clusters)
        try {
            val seekMap = buildSeekMap(built.file, durationUs)!!
            val pts22 = seekMap.getSeekPoints(22_000_000L)
            assertTrue(
                "Large 4K cluster seek at 22s must land on 20s cluster (not collapse to 00:00!), got ${pts22.first.timeUs}",
                pts22.first.timeUs == 20_000_000L
            )
            val expectedOffset = built.clusterOffsets.first { it.first == 20_000_000L }.second
            assertEquals(expectedOffset, pts22.first.position)

            seekMap.close()
        } finally {
            built.file.delete()
        }
    }

    private fun buildSeekMap(file: File, durationUs: Long): PartialMkvSeekMap? {
        val uri = Uri.fromFile(file)
        val built = PartialMkvSeekMap.tryBuildFallbackSeekMapWithOpener(
            uri = uri,
            durationUs = durationUs,
            videoTrackNumber = 1,
            channelOpener = {
                val raf = RandomAccessFile(file, "r")
                PartialMkvSeekMap.OpenedChannel(
                    channel = raf.channel,
                    closeAll = {
                        runCatching { raf.channel.close() }
                        runCatching { raf.close() }
                    }
                )
            }
        )
        return built as? PartialMkvSeekMap
    }

    private fun createSyntheticMkv(
        timecodeScaleNs: Long,
        clusters: List<ClusterSpec>,
        appendTruncatedTrailingClusterAtMs: Long? = null,
        trailingZeroPaddingBytes: Int = 0
    ): BuiltMkv {
        val file = File.createTempFile("partial_test_", ".pending-test.mkv")
        val clusterOffsets = mutableListOf<Pair<Long, Long>>()

        FileOutputStream(file).use { out ->
            // EBML Header (0x1A45DFA3) with minimal body
            val ebmlBody = byteArrayOf(0x42, 0x86.toByte(), 0x81.toByte(), 0x01) // EBMLVersion = 1
            out.write(byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()))
            out.write(encodeVintSize(ebmlBody.size.toLong()))
            out.write(ebmlBody)

            // Segment (0x18538067) with unknown size (0x01 FF FF FF FF FF FF FF)
            out.write(byteArrayOf(0x18, 0x53, 0x80.toByte(), 0x67))
            out.write(
                byteArrayOf(
                    0x01, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
                    0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()
                )
            )

            // Segment Info (0x1549A966) containing TimestampScale (0x2AD7B1)
            val scaleBytes = encodeUnsignedBigEndian(timecodeScaleNs)
            val infoBody = ByteArrayOutputStream().apply {
                write(byteArrayOf(0x2A, 0xD7.toByte(), 0xB1.toByte()))
                write(encodeVintSize(scaleBytes.size.toLong()))
                write(scaleBytes)
            }.toByteArray()
            out.write(byteArrayOf(0x15, 0x49, 0xA9.toByte(), 0x66))
            out.write(encodeVintSize(infoBody.size.toLong()))
            out.write(infoBody)

            var pos = file.length()
            out.flush()
            pos = out.channel.position()

            for (spec in clusters) {
                val timeUs = PartialMkvSeekMap.scaleRawTimecodeToUs(spec.rawTimestamp, timecodeScaleNs)
                clusterOffsets.add(timeUs to pos)
                val clusterBytes = encodeCluster(spec)
                out.write(clusterBytes)
                pos += clusterBytes.size
            }

            if (appendTruncatedTrailingClusterAtMs != null) {
                // Write a valid cluster header declaring a 500 KB body, but truncate after 1 KB to simulate active EOF!
                val tsBytes = encodeUnsignedBigEndian(appendTruncatedTrailingClusterAtMs)
                out.write(byteArrayOf(0x1F, 0x43, 0xB6.toByte(), 0x75))
                out.write(encodeVintSize(500L * 1024L))
                out.write(byteArrayOf(0xE7.toByte()))
                out.write(encodeVintSize(tsBytes.size.toLong()))
                out.write(tsBytes)
                out.write(byteArrayOf(0xA3.toByte()))
                out.write(encodeVintSize(100L * 1024L))
                out.write(byteArrayOf(0x81.toByte(), 0x00, 0x00, 0x80.toByte()))
                out.write(ByteArray(1024) { 0x5A })
            }

            if (trailingZeroPaddingBytes > 0) {
                out.write(ByteArray(trailingZeroPaddingBytes))
            }
            out.flush()
        }

        return BuiltMkv(file = file, clusterOffsets = clusterOffsets)
    }

    private fun encodeCluster(spec: ClusterSpec): ByteArray {
        val body = ByteArrayOutputStream()
        // Timestamp (0xE7)
        val tsBytes = encodeUnsignedBigEndian(spec.rawTimestamp)
        body.write(0xE7)
        body.write(encodeVintSize(tsBytes.size.toLong()))
        body.write(tsBytes)

        val payload = ByteArray(spec.payloadBytes) { 0x33 }
        if (spec.embedDecoyClusterId && payload.size > 64) {
            // Embed a decoy 0x1F 0x43 0xB6 0x75 followed by garbage inside video bitstream!
            payload[32] = 0x1F
            payload[33] = 0x43
            payload[34] = 0xB6.toByte()
            payload[35] = 0x75
            payload[36] = 0x40
            payload[37] = 0x20
            payload[38] = 0x99.toByte() // invalid cluster child ID
        }

        if (spec.useBlockGroup) {
            // BlockGroup (0xA0) -> Block (0xA1)
            val blockBody = ByteArrayOutputStream().apply {
                write(byteArrayOf(0x81.toByte(), 0x00, 0x00, 0x00)) // track 1, relTs 0, flags 0
                write(payload)
            }.toByteArray()
            val bgBody = ByteArrayOutputStream().apply {
                write(0xA1)
                write(encodeVintSize(blockBody.size.toLong()))
                write(blockBody)
            }.toByteArray()
            body.write(0xA0)
            body.write(encodeVintSize(bgBody.size.toLong()))
            body.write(bgBody)
        } else {
            // SimpleBlock (0xA3): track=1 (0x81), relTs=0 (0x00 0x00), keyframe flag=0x80
            val sbBody = ByteArrayOutputStream().apply {
                write(byteArrayOf(0x81.toByte(), 0x00, 0x00, 0x80.toByte()))
                write(payload)
            }.toByteArray()
            body.write(0xA3)
            body.write(encodeVintSize(sbBody.size.toLong()))
            body.write(sbBody)
        }

        val bodyBytes = body.toByteArray()
        return ByteArrayOutputStream().apply {
            write(byteArrayOf(0x1F, 0x43, 0xB6.toByte(), 0x75))
            write(encodeVintSize(bodyBytes.size.toLong()))
            write(bodyBytes)
        }.toByteArray()
    }

    private fun encodeVintSize(value: Long): ByteArray {
        return when {
            value < 0x7FL -> byteArrayOf((0x80 or value.toInt()).toByte())
            value < 0x3FFFL -> byteArrayOf(
                (0x40 or ((value shr 8) and 0x3F).toInt()).toByte(),
                (value and 0xFF).toByte()
            )
            value < 0x1FFFFFL -> byteArrayOf(
                (0x20 or ((value shr 16) and 0x1F).toInt()).toByte(),
                ((value shr 8) and 0xFF).toByte(),
                (value and 0xFF).toByte()
            )
            else -> byteArrayOf(
                (0x10 or ((value shr 24) and 0x0F).toInt()).toByte(),
                ((value shr 16) and 0xFF).toByte(),
                ((value shr 8) and 0xFF).toByte(),
                (value and 0xFF).toByte()
            )
        }
    }

    private fun encodeUnsignedBigEndian(value: Long): ByteArray {
        if (value == 0L) return byteArrayOf(0x00)
        val bytes = ArrayList<Byte>(8)
        var v = value
        while (v > 0L) {
            bytes.add(0, (v and 0xFF).toByte())
            v = v ushr 8
        }
        return bytes.toByteArray()
    }
}
