package com.example.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.SniffFailure
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.SubtitleParser
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.TreeMap

/**
 * Lightweight ExtractorsFactory wrapper that enables seeking on local Matroska (.mkv / .webm)
 * files missing a Cues index (where Media3's MatroskaExtractor emits SeekMap.Unseekable).
 *
 * - Normal seekable videos (MP4, indexed MKV, 4K HDR10/Dolby Vision, network streams) bypass
 *   immediately with ZERO overhead.
 * - Preserves any underlying ExtractorsFactory (DefaultExtractorsFactory, FfmpegSubtitleExtractorsFactory, etc.).
 */
@OptIn(UnstableApi::class)
class SeekableMkvExtractorsFactory(
    context: Context,
    private val delegate: ExtractorsFactory
) : ExtractorsFactory {

    private val appContext: Context = context.applicationContext

    override fun createExtractors(): Array<Extractor> = delegate.createExtractors()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>
    ): Array<Extractor> {
        val extractors = delegate.createExtractors(uri, responseHeaders)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") {
            return extractors
        }
        return Array(extractors.size) { index ->
            SeekableMkvFallbackExtractor(appContext, uri, extractors[index])
        }
    }

    override fun setSubtitleParserFactory(
        subtitleParserFactory: SubtitleParser.Factory
    ): ExtractorsFactory {
        delegate.setSubtitleParserFactory(subtitleParserFactory)
        return this
    }

    @Deprecated("Deprecated in Media3 ExtractorsFactory")
    @Suppress("DEPRECATION")
    override fun experimentalSetTextTrackTranscodingEnabled(
        textTrackTranscodingEnabled: Boolean
    ): ExtractorsFactory {
        delegate.experimentalSetTextTrackTranscodingEnabled(textTrackTranscodingEnabled)
        return this
    }

    override fun experimentalSetCodecsToParseWithinGopSampleDependencies(
        codecsToParseWithinGopSampleDependencies: Int
    ): ExtractorsFactory {
        delegate.experimentalSetCodecsToParseWithinGopSampleDependencies(
            codecsToParseWithinGopSampleDependencies
        )
        return this
    }
}

/**
 * Forwarding Extractor that intercepts SeekMap.Unseekable on local Matroska files and supplies
 * a validated MatroskaClusterSeekMap backed by on-demand Cluster boundary discovery.
 */
@OptIn(UnstableApi::class)
internal class SeekableMkvFallbackExtractor(
    private val context: Context,
    private val uri: Uri,
    private val delegate: Extractor
) : Extractor {

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.sniffFailureDetails

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput = output.track(id, type)

            override fun endTracks() = output.endTracks()

            override fun seekMap(seekMap: SeekMap) {
                if (seekMap.isSeekable) {
                    output.seekMap(seekMap)
                    return
                }
                val durationUs = seekMap.durationUs
                val scheme = uri.scheme?.lowercase()
                if (
                    durationUs != C.TIME_UNSET &&
                    durationUs > 0L &&
                    (scheme == "content" || scheme == "file")
                ) {
                    val clusterSeekMap = MatroskaClusterSeekMap.tryBuildMatroskaClusterSeekMap(
                        context = context,
                        uri = uri,
                        durationUs = durationUs
                    )
                    if (clusterSeekMap != null) {
                        output.seekMap(clusterSeekMap)
                        return
                    }
                }
                output.seekMap(seekMap)
            }
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int =
        delegate.read(input, seekPosition)

    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)

    override fun release() = delegate.release()

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation
}

/**
 * SeekMap implementation for unindexed Matroska files that locates exact Cluster element
 * boundaries (0x1F 0x43 0xB6 0x75) via interpolated binary search with a synchronized TreeMap cache.
 */
@OptIn(UnstableApi::class)
internal class MatroskaClusterSeekMap(
    private val context: Context,
    private val uri: Uri,
    private val durationUs: Long,
    private val timecodeScaleNs: Long,
    private val fileLength: Long,
    private val firstClusterPos: Long,
    private val firstClusterTimeUs: Long
) : SeekMap {

    internal data class ClusterEntry(
        val timeUs: Long,
        val bytePos: Long
    )

    private val cacheLock = Any()
    private val clusterCache = TreeMap<Long, Long>().apply {
        put(firstClusterTimeUs, firstClusterPos)
    }
    private val maxValidTimeUs: Long =
        if (durationUs <= Long.MAX_VALUE - EXTRA_TIMESTAMP_TOLERANCE_US) {
            durationUs + EXTRA_TIMESTAMP_TOLERANCE_US
        } else {
            Long.MAX_VALUE
        }

    override fun isSeekable(): Boolean = true

    override fun getDurationUs(): Long = durationUs

    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        val targetTimeUs = timeUs.coerceIn(0L, durationUs)
        if (targetTimeUs <= firstClusterTimeUs) {
            return SeekMap.SeekPoints(SeekPoint(firstClusterTimeUs, firstClusterPos))
        }

        val floorTimeUs: Long
        val floorBytePos: Long
        val ceilingTimeUs: Long?
        val ceilingBytePos: Long?

        synchronized(cacheLock) {
            val floor = clusterCache.floorEntry(targetTimeUs)
            val ceiling = clusterCache.ceilingEntry(targetTimeUs)

            if (floor != null && floor.key == targetTimeUs) {
                return SeekMap.SeekPoints(SeekPoint(floor.key, floor.value))
            }
            if (floor != null && ceiling != null) {
                val timeGapUs = ceiling.key - floor.key
                val byteGap = ceiling.value - floor.value
                if (timeGapUs <= CACHE_HIT_WINDOW_US || byteGap <= MIN_SEARCH_BYTE_SPAN) {
                    return SeekMap.SeekPoints(
                        SeekPoint(floor.key, floor.value),
                        SeekPoint(ceiling.key, ceiling.value)
                    )
                }
            }

            floorTimeUs = floor?.key ?: firstClusterTimeUs
            floorBytePos = floor?.value ?: firstClusterPos
            ceilingTimeUs = ceiling?.key
            ceilingBytePos = ceiling?.value
        }

        var lowTimeUs = floorTimeUs
        var lowBytePos = floorBytePos
        var highTimeUs = ceilingTimeUs ?: durationUs
        var highBytePos = ceilingBytePos ?: fileLength

        var bestTimeUs = floorTimeUs
        var bestBytePos = floorBytePos
        var upperTimeUs = ceilingTimeUs
        var upperBytePos = ceilingBytePos

        try {
            openReadablePfd(context, uri)?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).channel.use { channel ->
                    val actualLength = channel.size().coerceAtMost(fileLength).coerceAtLeast(firstClusterPos)
                    if (highBytePos > actualLength) {
                        highBytePos = actualLength
                    }
                    val scanBuf = ByteArray(SCAN_CHUNK_BYTES)

                    for (iter in 0 until MAX_SEARCH_ITERATIONS) {
                        val byteSpan = highBytePos - lowBytePos
                        if (byteSpan <= MIN_SEARCH_BYTE_SPAN) break
                        val bestDeltaUs = targetTimeUs - bestTimeUs
                        if (bestDeltaUs in 0L..TARGET_TOLERANCE_US) break

                        val fraction = if (iter < 7 && highTimeUs > lowTimeUs) {
                            val rawFrac = (targetTimeUs - lowTimeUs).toDouble() /
                                (highTimeUs - lowTimeUs).toDouble()
                            if (iter == 0) {
                                rawFrac.coerceIn(0.005, 0.995)
                            } else {
                                rawFrac.coerceIn(0.08, 0.92)
                            }
                        } else {
                            0.5
                        }

                        val probePos = (lowBytePos + (byteSpan * fraction).toLong())
                            .coerceIn(lowBytePos + 1L, highBytePos - 1L)
                        val maxScan = minOf(MAX_PROBE_SCAN_BYTES, highBytePos - probePos)
                        if (maxScan < 8L) break

                        val found = findNextCluster(
                            channel = channel,
                            fileLength = actualLength,
                            startOffset = probePos,
                            maxScanBytes = maxScan,
                            timecodeScaleNs = timecodeScaleNs,
                            maxValidTimeUs = maxValidTimeUs,
                            reusableChunkBuf = scanBuf
                        )

                        if (found == null) {
                            // No valid cluster found between probePos and probePos + maxScan;
                            // narrow the upper byte bound so subsequent probes inspect earlier bytes.
                            highBytePos = probePos
                            continue
                        }

                        synchronized(cacheLock) {
                            clusterCache[found.timeUs] = found.bytePos
                        }

                        if (found.bytePos >= highBytePos || found.bytePos <= lowBytePos) {
                            highBytePos = probePos
                            continue
                        }

                        if (found.timeUs == targetTimeUs) {
                            bestTimeUs = found.timeUs
                            bestBytePos = found.bytePos
                            upperTimeUs = found.timeUs
                            upperBytePos = found.bytePos
                            break
                        } else if (found.timeUs < targetTimeUs) {
                            if (found.timeUs >= bestTimeUs) {
                                bestTimeUs = found.timeUs
                                bestBytePos = found.bytePos
                            }
                            lowTimeUs = found.timeUs
                            lowBytePos = found.bytePos
                        } else {
                            val curUpper = upperTimeUs
                            if (curUpper == null || found.timeUs < curUpper) {
                                upperTimeUs = found.timeUs
                                upperBytePos = found.bytePos
                            }
                            highTimeUs = found.timeUs
                            highBytePos = found.bytePos
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Safely fall back to best cached Cluster boundary on I/O failure.
        }

        val firstPoint = SeekPoint(bestTimeUs, bestBytePos)
        val uTime = upperTimeUs
        val uPos = upperBytePos
        return if (uTime != null && uPos != null && uTime > bestTimeUs && uPos > bestBytePos) {
            SeekMap.SeekPoints(firstPoint, SeekPoint(uTime, uPos))
        } else {
            SeekMap.SeekPoints(firstPoint)
        }
    }

    companion object {
        internal const val DEFAULT_TIMECODE_SCALE_NS = 1_000_000L
        internal const val INITIAL_SCAN_LIMIT_BYTES = 16L * 1024L * 1024L
        private const val MAX_PROBE_SCAN_BYTES = 16L * 1024L * 1024L
        private const val SCAN_CHUNK_BYTES = 256 * 1024 // 256 KB
        private const val SCAN_OVERLAP_BYTES = 64
        private const val MAX_SEARCH_ITERATIONS = 10
        private const val MIN_SEARCH_BYTE_SPAN = 32L * 1024L
        private const val TARGET_TOLERANCE_US = 500_000L
        private const val CACHE_HIT_WINDOW_US = 1_500_000L
        private const val EXTRA_TIMESTAMP_TOLERANCE_US = 120_000_000L // +120s
        private const val MAX_VALID_CLUSTER_SIZE_BYTES = 512L * 1024L * 1024L
        private const val MAX_VOID_SKIP_BYTES = 1L * 1024L * 1024L

        private const val ID_EBML_HEADER = 0x1A45DFA3L
        private const val ID_SEGMENT = 0x18538067L
        private const val ID_INFO = 0x1549A966L
        private const val ID_TIMECODE_SCALE = 0x2AD7B1L
        private const val ID_CLUSTER = 0x1F43B675L
        private const val ID_TIMESTAMP = 0xE7L
        private const val ID_POSITION = 0xA7L
        private const val ID_PREV_SIZE = 0xABL
        private const val ID_VOID = 0xECL
        private const val ID_CRC32 = 0xBFL

        internal fun tryBuildMatroskaClusterSeekMap(
            context: Context,
            uri: Uri,
            durationUs: Long
        ): MatroskaClusterSeekMap? {
            return try {
                openReadablePfd(context, uri)?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).channel.use { channel ->
                        val fileLength = channel.size()
                        if (fileLength <= 64L) return null

                        // a) Verify EBML header [0x1A, 0x45, 0xDF, 0xA3]
                        val magic = ByteArray(4)
                        if (readFullyAt(channel, 0L, magic, 0, 4) < 4) return null
                        if (
                            magic[0] != 0x1A.toByte() ||
                            magic[1] != 0x45.toByte() ||
                            magic[2] != 0xDF.toByte() ||
                            magic[3] != 0xA3.toByte()
                        ) {
                            return null
                        }

                        // b) Read TimecodeScale (0x2A 0xD7 0xB1, default 1_000_000L ns) & find Segment start
                        val headerInfo = parseHeaderForTimecodeScaleAndClusterHint(channel, fileLength)
                        val timecodeScaleNs = headerInfo.timecodeScaleNs
                        val maxValidTimeUs =
                            if (durationUs <= Long.MAX_VALUE - EXTRA_TIMESTAMP_TOLERANCE_US) {
                                durationUs + EXTRA_TIMESTAMP_TOLERANCE_US
                            } else {
                                Long.MAX_VALUE
                            }

                        // c) Scan up to 16 MB from start to find FIRST valid Cluster & its Timestamp
                        val scanStart = headerInfo.clusterSearchStartPos.coerceIn(4L, fileLength)
                        val remainingWithin16Mb = (INITIAL_SCAN_LIMIT_BYTES - scanStart).coerceAtLeast(0L)
                        val maxScanBytes = if (headerInfo.landedOnClusterId) {
                            maxOf(remainingWithin16Mb, 256L * 1024L)
                        } else {
                            remainingWithin16Mb
                        }
                        if (maxScanBytes < 8L) return null

                        val firstCluster = findNextCluster(
                            channel = channel,
                            fileLength = fileLength,
                            startOffset = scanStart,
                            maxScanBytes = maxScanBytes,
                            timecodeScaleNs = timecodeScaleNs,
                            maxValidTimeUs = maxValidTimeUs
                        ) ?: return null

                        // d) Emit MatroskaClusterSeekMap only if fileLength > firstClusterPos
                        if (fileLength > firstCluster.bytePos) {
                            MatroskaClusterSeekMap(
                                context = context.applicationContext,
                                uri = uri,
                                durationUs = durationUs,
                                timecodeScaleNs = timecodeScaleNs,
                                fileLength = fileLength,
                                firstClusterPos = firstCluster.bytePos,
                                firstClusterTimeUs = firstCluster.timeUs
                            )
                        } else {
                            null
                        }
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }

        internal fun openReadablePfd(context: Context, uri: Uri): ParcelFileDescriptor? {
            return try {
                context.contentResolver.openFileDescriptor(uri, "r")
            } catch (_: Throwable) {
                if (uri.scheme.equals("file", ignoreCase = true)) {
                    val path = uri.path
                    if (!path.isNullOrBlank()) {
                        try {
                            ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                        } catch (_: Throwable) {
                            null
                        }
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        }

        /**
         * Scans up to [maxScanBytes] starting at [startOffset] in 256 KB chunks (64-byte overlap)
         * for a validated Matroska Cluster element (0x1F 0x43 0xB6 0x75) whose child elements
         * contain a valid Timestamp (0xE7) within [0..maxValidTimeUs].
         */
        internal fun findNextCluster(
            channel: FileChannel,
            fileLength: Long,
            startOffset: Long,
            maxScanBytes: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            reusableChunkBuf: ByteArray? = null
        ): ClusterEntry? {
            if (startOffset < 0L || startOffset >= fileLength || maxScanBytes < 8L) return null
            val scanEnd = minOf(fileLength, startOffset + maxScanBytes)
            val chunkBuf = reusableChunkBuf ?: ByteArray(SCAN_CHUNK_BYTES)
            var fileCursor = startOffset

            while (fileCursor < scanEnd) {
                val remaining = scanEnd - fileCursor
                val toRead = minOf(chunkBuf.size.toLong(), remaining).toInt()
                if (toRead < 4) break

                val bytesRead = readFullyAt(channel, fileCursor, chunkBuf, 0, toRead)
                if (bytesRead < 4) break

                val limit = bytesRead - 4
                var i = 0
                while (i <= limit) {
                    if (
                        chunkBuf[i] == 0x1F.toByte() &&
                        chunkBuf[i + 1] == 0x43.toByte() &&
                        chunkBuf[i + 2] == 0xB6.toByte() &&
                        chunkBuf[i + 3] == 0x75.toByte()
                    ) {
                        val clusterFilePos = fileCursor + i.toLong()
                        val validated = validateClusterAt(
                            channel = channel,
                            fileLength = fileLength,
                            clusterFilePos = clusterFilePos,
                            chunkBuf = chunkBuf,
                            chunkFileStart = fileCursor,
                            chunkValidBytes = bytesRead,
                            timecodeScaleNs = timecodeScaleNs,
                            maxValidTimeUs = maxValidTimeUs
                        )
                        if (validated != null) {
                            return validated
                        }
                    }
                    i++
                }

                if (fileCursor + bytesRead >= scanEnd) break
                val step = (bytesRead - SCAN_OVERLAP_BYTES).coerceAtLeast(1)
                fileCursor += step.toLong()
            }
            return null
        }

        /**
         * Validates a candidate Cluster at [clusterFilePos] by decoding its VINT size and walking
         * up to 5 child elements for Timestamp (0xE7), skipping only valid Matroska sibling
         * metadata elements (0xA7 Position, 0xAB PrevSize, 0xEC Void, 0xBF CRC-32).
         */
        private fun validateClusterAt(
            channel: FileChannel,
            fileLength: Long,
            clusterFilePos: Long,
            chunkBuf: ByteArray,
            chunkFileStart: Long,
            chunkValidBytes: Int,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long
        ): ClusterEntry? {
            val scratch = ByteArray(16)
            var pos = clusterFilePos + 4L
            if (pos >= fileLength) return null

            val clusterSizeVint = readVintDataSize(
                channel, fileLength, pos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
            ) ?: return null

            if (!clusterSizeVint.isUnknown) {
                if (clusterSizeVint.value < 2L || clusterSizeVint.value > MAX_VALID_CLUSTER_SIZE_BYTES) {
                    return null
                }
            }
            pos += clusterSizeVint.length.toLong()
            val clusterEndPos = if (!clusterSizeVint.isUnknown) {
                minOf(fileLength, pos + clusterSizeVint.value)
            } else {
                fileLength
            }

            // Walk up to 5 child elements to find & validate Timestamp (0xE7)
            for (childIdx in 0 until 5) {
                if (pos >= clusterEndPos) return null

                val idVint = readElementId(
                    channel, clusterEndPos, pos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
                ) ?: return null
                pos += idVint.length.toLong()

                val sizeVint = readVintDataSize(
                    channel, clusterEndPos, pos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
                ) ?: return null
                if (sizeVint.isUnknown) return null
                pos += sizeVint.length.toLong()

                val dataSize = sizeVint.value
                if (dataSize < 0L || pos + dataSize > clusterEndPos) return null

                when (idVint.value) {
                    ID_TIMESTAMP -> {
                        if (dataSize > 8L) return null
                        val len = dataSize.toInt()
                        if (len > 0) {
                            val read = readBytesHybrid(
                                channel, pos, len, chunkBuf, chunkFileStart, chunkValidBytes, scratch
                            )
                            if (read < len) return null
                        }
                        val rawTimecode = parseUnsignedBigEndian(scratch, len) ?: return null
                        val timeUs = scaleRawTimecodeToUs(rawTimecode, timecodeScaleNs)
                        if (timeUs < 0L || timeUs > maxValidTimeUs) return null
                        return ClusterEntry(timeUs = timeUs, bytePos = clusterFilePos)
                    }

                    ID_POSITION, ID_PREV_SIZE, ID_CRC32 -> {
                        if (dataSize > 16L) return null
                        pos += dataSize
                    }

                    ID_VOID -> {
                        if (dataSize > MAX_VOID_SKIP_BYTES) return null
                        pos += dataSize
                    }

                    else -> return null
                }
            }

            return null
        }

        private data class HeaderScanResult(
            val timecodeScaleNs: Long,
            val clusterSearchStartPos: Long,
            val landedOnClusterId: Boolean
        )

        /**
         * Walks EBML header -> Segment -> Segment children to extract TimecodeScale (0x2A D7 B1)
         * from Segment Info (0x15 49 A9 66) and locate the start offset of the first Cluster.
         */
        private fun parseHeaderForTimecodeScaleAndClusterHint(
            channel: FileChannel,
            fileLength: Long
        ): HeaderScanResult {
            var timecodeScaleNs = DEFAULT_TIMECODE_SCALE_NS
            val scratch = ByteArray(16)
            val emptyChunk = ByteArray(0)

            // Skip EBML Header element body (ID 0x1A 0x45 0xDF 0xA3 is at offset 0..3)
            val ebmlSize = readVintDataSize(channel, fileLength, 4L, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(timecodeScaleNs, 4L, false)
            if (ebmlSize.isUnknown || ebmlSize.value > 1L * 1024L * 1024L) {
                return HeaderScanResult(timecodeScaleNs, 4L, false)
            }
            var pos = 4L + ebmlSize.length.toLong() + ebmlSize.value
            if (pos >= fileLength) {
                return HeaderScanResult(timecodeScaleNs, 4L, false)
            }

            // Locate Segment element (0x18 0x53 0x80 0x67)
            val segId = readElementId(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(timecodeScaleNs, pos, false)
            if (segId.value != ID_SEGMENT) {
                return HeaderScanResult(timecodeScaleNs, pos, false)
            }
            pos += segId.length.toLong()

            val segSize = readVintDataSize(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(timecodeScaleNs, pos, false)
            pos += segSize.length.toLong()
            val segmentStartPos = pos

            // Walk top-level Segment children (up to 48 elements) until Info & first Cluster
            var elementsWalked = 0
            while (pos < fileLength && elementsWalked < 48) {
                elementsWalked++
                val elemStart = pos
                val elemId = readElementId(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                    ?: break
                if (elemId.value == ID_CLUSTER) {
                    return HeaderScanResult(timecodeScaleNs, elemStart, landedOnClusterId = true)
                }
                pos += elemId.length.toLong()
                val elemSize = readVintDataSize(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                    ?: break
                pos += elemSize.length.toLong()

                if (elemSize.isUnknown) {
                    break
                }
                val elemEnd = pos + elemSize.value
                if (elemEnd > fileLength) break

                if (elemId.value == ID_INFO && elemSize.value in 4L..(256L * 1024L)) {
                    val parsedScale = parseTimecodeScaleFromInfoElement(channel, pos, elemEnd)
                    if (parsedScale != null) {
                        timecodeScaleNs = parsedScale
                    }
                }
                pos = elemEnd
            }

            return HeaderScanResult(
                timecodeScaleNs = timecodeScaleNs,
                clusterSearchStartPos = segmentStartPos,
                landedOnClusterId = false
            )
        }

        private fun parseTimecodeScaleFromInfoElement(
            channel: FileChannel,
            infoStart: Long,
            infoEnd: Long
        ): Long? {
            val size = (infoEnd - infoStart).toInt()
            if (size <= 0 || size > 256 * 1024) return null
            val buf = ByteArray(size)
            val bytesRead = readFullyAt(channel, infoStart, buf, 0, size)
            if (bytesRead <= 0) return null

            var offset = 0
            var childrenWalked = 0
            while (offset < bytesRead && childrenWalked < 64) {
                childrenWalked++
                val idVint = decodeElementIdFromBuffer(buf, offset, bytesRead) ?: break
                offset += idVint.length
                val sizeVint = decodeVintDataSizeFromBuffer(buf, offset, bytesRead) ?: break
                if (sizeVint.isUnknown) break
                offset += sizeVint.length

                val dataLen = sizeVint.value
                if (dataLen < 0L || offset + dataLen > bytesRead) break

                if (idVint.value == ID_TIMECODE_SCALE && dataLen in 1L..8L) {
                    val scale = parseUnsignedBigEndianAt(buf, offset, dataLen.toInt())
                    if (scale != null && scale in 1L..1_000_000_000L) {
                        return scale
                    }
                }
                offset += dataLen.toInt()
            }
            return null
        }

        private data class VintResult(
            val value: Long,
            val length: Int,
            val isUnknown: Boolean = false
        )

        private fun readElementId(
            channel: FileChannel,
            limitPos: Long,
            filePos: Long,
            chunkBuf: ByteArray,
            chunkFileStart: Long,
            chunkValidBytes: Int,
            scratch: ByteArray
        ): VintResult? {
            if (filePos >= limitPos) return null
            val avail = minOf(4L, limitPos - filePos).toInt()
            val read = readBytesHybrid(
                channel, filePos, avail, chunkBuf, chunkFileStart, chunkValidBytes, scratch
            )
            if (read <= 0) return null
            return decodeElementIdFromBuffer(scratch, 0, read)
        }

        private fun decodeElementIdFromBuffer(
            buf: ByteArray,
            offset: Int,
            limit: Int
        ): VintResult? {
            if (offset >= limit) return null
            val b0 = buf[offset].toInt() and 0xFF
            if (b0 == 0) return null
            val leadingZeros = Integer.numberOfLeadingZeros(b0) - 24
            val len = leadingZeros + 1
            if (len !in 1..4 || offset + len > limit) return null
            var id = 0L
            for (i in 0 until len) {
                id = (id shl 8) or (buf[offset + i].toLong() and 0xFFL)
            }
            return VintResult(value = id, length = len)
        }

        private fun readVintDataSize(
            channel: FileChannel,
            limitPos: Long,
            filePos: Long,
            chunkBuf: ByteArray,
            chunkFileStart: Long,
            chunkValidBytes: Int,
            scratch: ByteArray
        ): VintResult? {
            if (filePos >= limitPos) return null
            val avail = minOf(8L, limitPos - filePos).toInt()
            val read = readBytesHybrid(
                channel, filePos, avail, chunkBuf, chunkFileStart, chunkValidBytes, scratch
            )
            if (read <= 0) return null
            return decodeVintDataSizeFromBuffer(scratch, 0, read)
        }

        private fun decodeVintDataSizeFromBuffer(
            buf: ByteArray,
            offset: Int,
            limit: Int
        ): VintResult? {
            if (offset >= limit) return null
            val b0 = buf[offset].toInt() and 0xFF
            if (b0 == 0) return null
            val leadingZeros = Integer.numberOfLeadingZeros(b0) - 24
            val len = leadingZeros + 1
            if (len !in 1..8 || offset + len > limit) return null
            val firstByteMask = (1 shl (7 - leadingZeros)) - 1
            var value = (b0 and firstByteMask).toLong()
            for (i in 1 until len) {
                value = (value shl 8) or (buf[offset + i].toLong() and 0xFFL)
            }
            val allOnes = (1L shl (7 * len)) - 1L
            return if (value == allOnes) {
                VintResult(value = -1L, length = len, isUnknown = true)
            } else {
                VintResult(value = value, length = len, isUnknown = false)
            }
        }

        private fun parseUnsignedBigEndian(buf: ByteArray, len: Int): Long? =
            parseUnsignedBigEndianAt(buf, 0, len)

        private fun parseUnsignedBigEndianAt(buf: ByteArray, offset: Int, len: Int): Long? {
            if (len == 0) return 0L
            if (len !in 1..8) return null
            if (len == 8 && (buf[offset].toInt() and 0x80) != 0) {
                // Exceeds signed Long.MAX_VALUE
                return null
            }
            var value = 0L
            for (i in 0 until len) {
                value = (value shl 8) or (buf[offset + i].toLong() and 0xFFL)
            }
            return value
        }

        internal fun scaleRawTimecodeToUs(rawTimecode: Long, timecodeScaleNs: Long): Long {
            if (rawTimecode < 0L || timecodeScaleNs <= 0L) return -1L
            if (rawTimecode == 0L) return 0L
            val wholeUs = timecodeScaleNs / 1_000L
            val remNs = timecodeScaleNs % 1_000L
            if (wholeUs > 0L && rawTimecode > Long.MAX_VALUE / wholeUs) return -1L
            val part1 = rawTimecode * wholeUs
            val part2 = if (remNs == 0L) {
                0L
            } else {
                val q = rawTimecode / 1_000L
                val r = rawTimecode % 1_000L
                if (q > Long.MAX_VALUE / remNs) return -1L
                q * remNs + (r * remNs) / 1_000L
            }
            if (part1 > Long.MAX_VALUE - part2) return -1L
            return part1 + part2
        }

        private fun readBytesHybrid(
            channel: FileChannel,
            filePos: Long,
            length: Int,
            chunkBuf: ByteArray,
            chunkFileStart: Long,
            chunkValidBytes: Int,
            dest: ByteArray
        ): Int {
            val chunkEnd = chunkFileStart + chunkValidBytes.toLong()
            if (
                chunkValidBytes > 0 &&
                filePos >= chunkFileStart &&
                filePos + length.toLong() <= chunkEnd
            ) {
                val localOffset = (filePos - chunkFileStart).toInt()
                System.arraycopy(chunkBuf, localOffset, dest, 0, length)
                return length
            }
            return readFullyAt(channel, filePos, dest, 0, length)
        }

        private fun readFullyAt(
            channel: FileChannel,
            filePos: Long,
            dest: ByteArray,
            offset: Int,
            length: Int
        ): Int {
            if (length <= 0) return 0
            val bb = ByteBuffer.wrap(dest, offset, length)
            var totalRead = 0
            while (totalRead < length) {
                val n = channel.read(bb, filePos + totalRead.toLong())
                if (n <= 0) break
                totalRead += n
            }
            return totalRead
        }
    }
}
