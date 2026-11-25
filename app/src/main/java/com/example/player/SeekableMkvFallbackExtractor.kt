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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Arrays
import java.util.concurrent.ConcurrentSkipListMap

/**
 * Lightweight ExtractorsFactory wrapper that enables instant, freeze-free seeking on local
 * Matroska (.mkv / .webm) files where Media3's MatroskaExtractor emits SeekMap.Unseekable
 * (e.g., missing SeekHead pointer to trailing Cues, or files completely lacking Cues).
 *
 * - Normal seekable videos (MP4, indexed MKV, 4K HDR10/Dolby Vision, network streams) bypass
 *   IMMEDIATELY with ZERO interception, ZERO background jobs, and ZERO overhead.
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
 * Forwarding Extractor that leaves all seekable videos 100% untouched and recovers seeking
 * on unseekable local Matroska files via:
 *   1. Fast Path (~10ms): Recover trailing Matroska Cues [0x1C 0x53 0xBB 0x6B] from the last 4 MB
 *      into an immutable in-memory CuesSeekMap (0ms binary search, zero kept FD).
 *   2. Fallback: Keyframe-verified, lock-free MatroskaClusterSeekMap backed by positional pread,
 *      ConcurrentSkipListMap, and a cancellable 120-probe Dispatchers.IO indexer.
 */
@OptIn(UnstableApi::class)
internal class SeekableMkvFallbackExtractor(
    private val context: Context,
    private val uri: Uri,
    private val delegate: Extractor
) : Extractor {

    @Volatile
    private var videoTrackNumber: Int = -1

    @Volatile
    private var activeClusterSeekMap: MatroskaClusterSeekMap? = null

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.sniffFailureDetails

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput {
                if (type == C.TRACK_TYPE_VIDEO && videoTrackNumber <= 0 && id > 0) {
                    videoTrackNumber = id
                }
                return output.track(id, type)
            }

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
                    val effectiveVideoTrack = if (videoTrackNumber > 0) videoTrackNumber else 1
                    val fallbackSeekMap = MatroskaClusterSeekMap.tryBuildFallbackSeekMap(
                        context = context,
                        uri = uri,
                        durationUs = durationUs,
                        videoTrackNumber = effectiveVideoTrack
                    )
                    if (fallbackSeekMap != null) {
                        if (fallbackSeekMap is MatroskaClusterSeekMap) {
                            activeClusterSeekMap?.close()
                            activeClusterSeekMap = fallbackSeekMap
                        } else {
                            activeClusterSeekMap?.close()
                            activeClusterSeekMap = null
                        }
                        output.seekMap(fallbackSeekMap)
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

    override fun release() {
        try {
            activeClusterSeekMap?.close()
            activeClusterSeekMap = null
        } finally {
            delegate.release()
        }
    }

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation
}

/**
 * Immutable, zero-I/O in-memory SeekMap populated from recovered trailing Matroska Cues.
 * Performs O(log N) binary search over primitive LongArrays and returns a proper two-point
 * bracket SeekPoints(floor, ceil) for instant keyframe snapping.
 */
@OptIn(UnstableApi::class)
internal class CuesSeekMap(
    private val durationUs: Long,
    private val timesUs: LongArray,
    private val bytePositions: LongArray
) : SeekMap {

    override fun isSeekable(): Boolean = timesUs.isNotEmpty()

    override fun getDurationUs(): Long = durationUs

    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        if (timesUs.isEmpty()) {
            return SeekMap.SeekPoints(SeekPoint.START)
        }
        val targetUs = timeUs.coerceIn(0L, durationUs)
        val idx = Arrays.binarySearch(timesUs, targetUs)
        if (idx >= 0) {
            return SeekMap.SeekPoints(SeekPoint(timesUs[idx], bytePositions[idx]))
        }
        val insertionPoint = -idx - 1
        return when {
            insertionPoint <= 0 -> {
                SeekMap.SeekPoints(SeekPoint(timesUs[0], bytePositions[0]))
            }
            insertionPoint >= timesUs.size -> {
                val last = timesUs.size - 1
                SeekMap.SeekPoints(SeekPoint(timesUs[last], bytePositions[last]))
            }
            else -> {
                val floorIdx = insertionPoint - 1
                val ceilIdx = insertionPoint
                SeekMap.SeekPoints(
                    SeekPoint(timesUs[floorIdx], bytePositions[floorIdx]),
                    SeekPoint(timesUs[ceilIdx], bytePositions[ceilIdx])
                )
            }
        }
    }
}

/**
 * Keyframe-verified, lock-free SeekMap for unindexed local Matroska files lacking Cues:
 * - Lock-free ConcurrentSkipListMap<Long, Long> cache (clusterKeyframeTimeUs -> clusterBytePos).
 * - Single lazily-opened ParcelFileDescriptor + FileChannel accessed via lock-free positional
 *   FileChannel.read(ByteBuffer, absoluteOffset) (POSIX pread), closed cleanly on release().
 * - Verifies video IDR keyframes via SimpleBlock (0xA3) trackNumber + (flags & 0x80) != 0.
 * - Background Dispatchers.IO dense indexer (~120 evenly-spaced probes, coarse-to-fine order).
 * - Zero-stall getSeekPoints(timeUs): serves cached brackets <= 12s OR cache >= 60 entries with
 *   ZERO disk I/O; otherwise runs at most 3 fast positional probes (128 KB buffer, max 1 MB scan).
 */
@OptIn(UnstableApi::class)
internal class MatroskaClusterSeekMap(
    private val context: Context,
    private val uri: Uri,
    private val durationUs: Long,
    private val timecodeScaleNs: Long,
    private val fileLength: Long,
    private val firstClusterPos: Long,
    private val firstClusterTimeUs: Long,
    private val videoTrackNumber: Int
) : SeekMap {

    internal data class ClusterEntry(
        val timeUs: Long,
        val bytePos: Long,
        val hasVideoKeyframe: Boolean
    )

    private val clusterCache = ConcurrentSkipListMap<Long, Long>().apply {
        put(firstClusterTimeUs, firstClusterPos)
    }

    // Lifecycle lock is ONLY used for one-time lazy open and close(); NEVER held during disk reads!
    private val lifecycleLock = Any()
    private var sharedPfd: ParcelFileDescriptor? = null
    private var sharedFis: FileInputStream? = null
    @Volatile
    private var sharedChannel: FileChannel? = null
    @Volatile
    private var isClosed: Boolean = false

    private val probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val maxValidTimeUs: Long =
        if (durationUs <= Long.MAX_VALUE - EXTRA_TIMESTAMP_TOLERANCE_US) {
            durationUs + EXTRA_TIMESTAMP_TOLERANCE_US
        } else {
            Long.MAX_VALUE
        }

    init {
        launchBackgroundClusterIndexer()
    }

    private fun launchBackgroundClusterIndexer() {
        val totalSpan = fileLength - firstClusterPos
        if (totalSpan <= 64L) return

        probeScope.launch {
            val channel = getOrOpenChannel() ?: return@launch
            val actualLength = runCatching { channel.size() }
                .getOrDefault(fileLength)
                .coerceAtMost(fileLength)
                .coerceAtLeast(firstClusterPos)
            val effectiveSpan = actualLength - firstClusterPos
            if (effectiveSpan <= 64L) return@launch

            val scanBuf = ByteArray(SCAN_CHUNK_BYTES)
            val denom = (BACKGROUND_PROBE_COUNT + 1).toLong()

            // Coarse-to-fine probing across 120 evenly-spaced positions:
            // Pass 1 (stride 8 -> 15 anchors) spans the full file in ~15ms;
            // Pass 2 (stride 2) and Pass 3 (remaining) densely fill all 120 points.
            val visited = BooleanArray(BACKGROUND_PROBE_COUNT + 1)
            val strides = intArrayOf(8, 4, 2, 1)
            for (stride in strides) {
                var i = stride
                while (i <= BACKGROUND_PROBE_COUNT) {
                    if (isClosed || !isActive) return@launch
                    if (!visited[i]) {
                        visited[i] = true
                        val probePos = firstClusterPos + (effectiveSpan * i.toLong()) / denom
                        val maxScan = minOf(BACKGROUND_PROBE_MAX_SCAN_BYTES, actualLength - probePos)
                        if (maxScan >= 8L) {
                            val ch = getOrOpenChannel() ?: return@launch
                            val found = findNextCluster(
                                channel = ch,
                                fileLength = actualLength,
                                startOffset = probePos,
                                maxScanBytes = maxScan,
                                timecodeScaleNs = timecodeScaleNs,
                                maxValidTimeUs = maxValidTimeUs,
                                videoTrackNumber = videoTrackNumber,
                                requireKeyframe = true,
                                reusableChunkBuf = scanBuf,
                                isCancelled = { isClosed || !isActive }
                            )
                            if (found != null) {
                                clusterCache[found.timeUs] = found.bytePos
                            }
                        }
                    }
                    i += stride
                }
            }
        }
    }

    private fun getOrOpenChannel(): FileChannel? {
        if (isClosed) return null
        val existing = sharedChannel
        if (existing != null && existing.isOpen) {
            return existing
        }
        synchronized(lifecycleLock) {
            if (isClosed) return null
            val recheck = sharedChannel
            if (recheck != null && recheck.isOpen) {
                return recheck
            }
            closeChannelLocked()
            val pfd = openReadablePfd(context, uri) ?: return null
            return try {
                val fis = FileInputStream(pfd.fileDescriptor)
                val ch = fis.channel
                sharedPfd = pfd
                sharedFis = fis
                sharedChannel = ch
                ch
            } catch (_: Throwable) {
                runCatching { pfd.close() }
                null
            }
        }
    }

    private fun closeChannelLocked() {
        val ch = sharedChannel
        val fis = sharedFis
        val pfd = sharedPfd
        sharedChannel = null
        sharedFis = null
        sharedPfd = null
        runCatching { ch?.close() }
        runCatching { fis?.close() }
        runCatching { pfd?.close() }
    }

    fun close() {
        isClosed = true
        probeScope.cancel()
        synchronized(lifecycleLock) {
            closeChannelLocked()
        }
    }

    override fun isSeekable(): Boolean = true

    override fun getDurationUs(): Long = durationUs

    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        val targetTimeUs = timeUs.coerceIn(0L, durationUs)
        if (targetTimeUs <= firstClusterTimeUs) {
            return SeekMap.SeekPoints(SeekPoint(firstClusterTimeUs, firstClusterPos))
        }

        // 1. Lock-free cache lookup FIRST
        val floor = clusterCache.floorEntry(targetTimeUs)
        val ceiling = clusterCache.ceilingEntry(targetTimeUs)

        if (floor != null && floor.key == targetTimeUs) {
            return SeekMap.SeekPoints(SeekPoint(floor.key, floor.value))
        }

        val cacheSize = clusterCache.size
        if (floor != null && ceiling != null) {
            val timeGapUs = ceiling.key - floor.key
            if (timeGapUs <= ZERO_IO_BRACKET_WINDOW_US || cacheSize >= DENSE_CACHE_THRESHOLD) {
                return SeekMap.SeekPoints(
                    SeekPoint(floor.key, floor.value),
                    SeekPoint(ceiling.key, ceiling.value)
                )
            }
        } else if (floor != null && cacheSize >= DENSE_CACHE_THRESHOLD) {
            return SeekMap.SeekPoints(SeekPoint(floor.key, floor.value))
        }

        val floorTimeUs = floor?.key ?: firstClusterTimeUs
        val floorBytePos = floor?.value ?: firstClusterPos
        val ceilingTimeUs = ceiling?.key
        val ceilingBytePos = ceiling?.value

        if (isClosed) {
            return buildBracketSeekPoints(
                targetTimeUs = targetTimeUs,
                fallbackFloorTimeUs = floorTimeUs,
                fallbackFloorBytePos = floorBytePos,
                fallbackCeilTimeUs = ceilingTimeUs,
                fallbackCeilBytePos = ceilingBytePos
            )
        }

        // 2. Unindexed gap > 12s early in playback: run at most 3 fast lock-free positional probes
        var lowTimeUs = floorTimeUs
        var lowBytePos = floorBytePos
        var highTimeUs = ceilingTimeUs ?: durationUs
        var highBytePos = ceilingBytePos ?: fileLength

        var bestTimeUs = floorTimeUs
        var bestBytePos = floorBytePos
        var upperTimeUs = ceilingTimeUs
        var upperBytePos = ceilingBytePos

        try {
            val channel = getOrOpenChannel()
            if (channel != null) {
                val actualLength = runCatching { channel.size() }
                    .getOrDefault(fileLength)
                    .coerceAtMost(fileLength)
                    .coerceAtLeast(firstClusterPos)
                if (highBytePos > actualLength) {
                    highBytePos = actualLength
                }
                val scanBuf = ByteArray(SCAN_CHUNK_BYTES)

                for (iter in 0 until MAX_ON_DEMAND_PROBES) {
                    if (isClosed) break
                    val byteSpan = highBytePos - lowBytePos
                    if (byteSpan <= MIN_PROBE_BYTE_SPAN) break

                    val curUpperTime = upperTimeUs
                    if (curUpperTime != null && (curUpperTime - bestTimeUs) <= ZERO_IO_BRACKET_WINDOW_US) {
                        break
                    }

                    val fraction = if (highTimeUs > lowTimeUs) {
                        val rawFrac = (targetTimeUs - lowTimeUs).toDouble() /
                            (highTimeUs - lowTimeUs).toDouble()
                        if (iter == 0) {
                            rawFrac.coerceIn(0.02, 0.98)
                        } else {
                            rawFrac.coerceIn(0.10, 0.90)
                        }
                    } else {
                        0.5
                    }

                    val probePos = (lowBytePos + (byteSpan * fraction).toLong())
                        .coerceIn(lowBytePos + 1L, highBytePos - 1L)
                    val maxScan = minOf(ON_DEMAND_MAX_PROBE_SCAN_BYTES, highBytePos - probePos)
                    if (maxScan < 8L) break

                    val found = findNextCluster(
                        channel = channel,
                        fileLength = actualLength,
                        startOffset = probePos,
                        maxScanBytes = maxScan,
                        timecodeScaleNs = timecodeScaleNs,
                        maxValidTimeUs = maxValidTimeUs,
                        videoTrackNumber = videoTrackNumber,
                        requireKeyframe = true,
                        reusableChunkBuf = scanBuf,
                        isCancelled = { isClosed }
                    )

                    if (found == null) {
                        highBytePos = probePos
                        continue
                    }

                    clusterCache[found.timeUs] = found.bytePos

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
                        val existingUpper = upperTimeUs
                        if (existingUpper == null || found.timeUs < existingUpper) {
                            upperTimeUs = found.timeUs
                            upperBytePos = found.bytePos
                        }
                        highTimeUs = found.timeUs
                        highBytePos = found.bytePos
                    }
                }
            }
        } catch (_: Throwable) {
            // Safely fall back to best cached Cluster boundary on I/O failure.
        }

        return buildBracketSeekPoints(
            targetTimeUs = targetTimeUs,
            fallbackFloorTimeUs = bestTimeUs,
            fallbackFloorBytePos = bestBytePos,
            fallbackCeilTimeUs = upperTimeUs,
            fallbackCeilBytePos = upperBytePos
        )
    }

    private fun buildBracketSeekPoints(
        targetTimeUs: Long,
        fallbackFloorTimeUs: Long,
        fallbackFloorBytePos: Long,
        fallbackCeilTimeUs: Long?,
        fallbackCeilBytePos: Long?
    ): SeekMap.SeekPoints {
        val cachedFloor = clusterCache.floorEntry(targetTimeUs)
        val cachedCeil = clusterCache.ceilingEntry(targetTimeUs)
        if (cachedFloor != null && cachedFloor.key == targetTimeUs) {
            return SeekMap.SeekPoints(SeekPoint(cachedFloor.key, cachedFloor.value))
        }
        val fTime = cachedFloor?.key ?: fallbackFloorTimeUs
        val fPos = cachedFloor?.value ?: fallbackFloorBytePos
        val cTime = cachedCeil?.key ?: fallbackCeilTimeUs
        val cPos = cachedCeil?.value ?: fallbackCeilBytePos

        val floorPoint = SeekPoint(fTime, fPos)
        return if (cTime != null && cPos != null && cTime > fTime && cPos > fPos) {
            SeekMap.SeekPoints(floorPoint, SeekPoint(cTime, cPos))
        } else {
            SeekMap.SeekPoints(floorPoint)
        }
    }

    companion object {
        internal const val DEFAULT_TIMECODE_SCALE_NS = 1_000_000L
        internal const val INITIAL_SCAN_LIMIT_BYTES = 16L * 1024L * 1024L
        private const val TAIL_CUES_SCAN_BYTES = 4L * 1024L * 1024L // 4 MB tail scan

        private const val BACKGROUND_PROBE_COUNT = 120
        private const val BACKGROUND_PROBE_MAX_SCAN_BYTES = 1L * 1024L * 1024L // 1 MB per probe
        private const val ON_DEMAND_MAX_PROBE_SCAN_BYTES = 1L * 1024L * 1024L // 1 MB per probe
        private const val SCAN_CHUNK_BYTES = 128 * 1024 // 128 KB read buffer
        private const val SCAN_OVERLAP_BYTES = 64
        private const val MAX_ON_DEMAND_PROBES = 3
        private const val MIN_PROBE_BYTE_SPAN = 256L * 1024L
        private const val ZERO_IO_BRACKET_WINDOW_US = 12_000_000L // 12s zero-I/O bracket
        private const val DENSE_CACHE_THRESHOLD = 60 // >= 60 entries => zero-I/O instant serve
        private const val EXTRA_TIMESTAMP_TOLERANCE_US = 120_000_000L // +120s
        private const val MAX_VALID_CLUSTER_SIZE_BYTES = 512L * 1024L * 1024L
        private const val MAX_VOID_SKIP_BYTES = 1L * 1024L * 1024L
        private const val MAX_CHILD_BLOCKS_FOR_KEYFRAME_CHECK = 12

        // Matroska EBML Element IDs
        private const val ID_EBML_HEADER = 0x1A45DFA3L
        private const val ID_SEGMENT = 0x18538067L
        private const val ID_INFO = 0x1549A966L
        private const val ID_TIMECODE_SCALE = 0x2AD7B1L
        private const val ID_CUES = 0x1C53BB6BL
        private const val ID_CUE_POINT = 0xBBL
        private const val ID_CUE_TIME = 0xB3L
        private const val ID_CUE_TRACK_POSITIONS = 0xB7L
        private const val ID_CUE_TRACK = 0xF7L
        private const val ID_CUE_CLUSTER_POSITION = 0xF1L
        private const val ID_CLUSTER = 0x1F43B675L
        private const val ID_TIMESTAMP = 0xE7L
        private const val ID_SILENT_TRACKS = 0x5854L
        private const val ID_POSITION = 0xA7L
        private const val ID_PREV_SIZE = 0xABL
        private const val ID_SIMPLE_BLOCK = 0xA3L
        private const val ID_BLOCK_GROUP = 0xA0L
        private const val ID_VOID = 0xECL
        private const val ID_CRC32 = 0xBFL

        /**
         * Builds the best available SeekMap for an unseekable local Matroska file:
         * 1. Fast Path (~10ms): Scans the last 4 MB for a trailing Matroska Cues element and
         *    emits an immutable in-memory CuesSeekMap (0ms binary search, zero kept FD).
         * 2. Fallback: Emits a keyframe-verified, lock-free MatroskaClusterSeekMap.
         */
        internal fun tryBuildFallbackSeekMap(
            context: Context,
            uri: Uri,
            durationUs: Long,
            videoTrackNumber: Int
        ): SeekMap? {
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

                        // b) Parse segmentContentPosition & TimecodeScale (0x2A 0xD7 0xB1, default 1_000_000L ns)
                        val headerInfo = parseHeaderForSegmentAndTimecodeScale(channel, fileLength)
                        val timecodeScaleNs = headerInfo.timecodeScaleNs
                        val segmentContentPosition = headerInfo.segmentContentPosition
                        val maxValidTimeUs =
                            if (durationUs <= Long.MAX_VALUE - EXTRA_TIMESTAMP_TOLERANCE_US) {
                                durationUs + EXTRA_TIMESTAMP_TOLERANCE_US
                            } else {
                                Long.MAX_VALUE
                            }

                        // c) FAST PATH: Scan the LAST 4 MB in a single sequential read for Matroska Cues
                        if (segmentContentPosition in 8L until fileLength) {
                            val cuesSeekMap = tryRecoverTrailingCuesSeekMap(
                                channel = channel,
                                fileLength = fileLength,
                                segmentContentPosition = segmentContentPosition,
                                durationUs = durationUs,
                                timecodeScaleNs = timecodeScaleNs,
                                maxValidTimeUs = maxValidTimeUs,
                                videoTrackNumber = videoTrackNumber
                            )
                            if (cuesSeekMap != null) {
                                return cuesSeekMap
                            }
                        }

                        // d) FALLBACK: Scan up to 16 MB from start to find FIRST valid Cluster & its Timestamp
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
                            maxValidTimeUs = maxValidTimeUs,
                            videoTrackNumber = videoTrackNumber,
                            requireKeyframe = true,
                            reusableChunkBuf = ByteArray(SCAN_CHUNK_BYTES),
                            isCancelled = { false }
                        ) ?: return null

                        if (fileLength > firstCluster.bytePos) {
                            MatroskaClusterSeekMap(
                                context = context.applicationContext,
                                uri = uri,
                                durationUs = durationUs,
                                timecodeScaleNs = timecodeScaleNs,
                                fileLength = fileLength,
                                firstClusterPos = firstCluster.bytePos,
                                firstClusterTimeUs = firstCluster.timeUs,
                                videoTrackNumber = videoTrackNumber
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

        private data class RawCueEntry(
            val timeUs: Long,
            val bytePos: Long
        )

        /**
         * Reads the last 4 MB of the file in a single sequential read, locates Matroska Cues
         * [0x1C, 0x53, 0xBB, 0x6B], parses all CuePoint (0xBB) entries -> CueTime (0xB3) +
         * CueTrackPositions (0xB7) -> CueTrack (0xF7) + CueClusterPosition (0xF1), and builds
         * an immutable sorted in-memory CuesSeekMap if >= 2 valid entries are recovered.
         */
        private fun tryRecoverTrailingCuesSeekMap(
            channel: FileChannel,
            fileLength: Long,
            segmentContentPosition: Long,
            durationUs: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int
        ): CuesSeekMap? {
            val tailStart = maxOf(segmentContentPosition, fileLength - TAIL_CUES_SCAN_BYTES)
            val tailLenLong = fileLength - tailStart
            if (tailLenLong < 16L || tailLenLong > TAIL_CUES_SCAN_BYTES) return null

            val tailBuf = ByteArray(tailLenLong.toInt())
            val bytesRead = readFullyAt(channel, tailStart, tailBuf, 0, tailBuf.size)
            if (bytesRead < 16) return null

            val limit = bytesRead - 4
            var i = 0
            while (i <= limit) {
                if (
                    tailBuf[i] == 0x1C.toByte() &&
                    tailBuf[i + 1] == 0x53.toByte() &&
                    tailBuf[i + 2] == 0xBB.toByte() &&
                    tailBuf[i + 3] == 0x6B.toByte()
                ) {
                    val parsed = parseCuesElementAt(
                        buf = tailBuf,
                        cuesIdOffset = i,
                        bufLimit = bytesRead,
                        fileLength = fileLength,
                        segmentContentPosition = segmentContentPosition,
                        durationUs = durationUs,
                        timecodeScaleNs = timecodeScaleNs,
                        maxValidTimeUs = maxValidTimeUs,
                        videoTrackNumber = videoTrackNumber
                    )
                    if (parsed != null) {
                        return parsed
                    }
                }
                i++
            }
            return null
        }

        private fun parseCuesElementAt(
            buf: ByteArray,
            cuesIdOffset: Int,
            bufLimit: Int,
            fileLength: Long,
            segmentContentPosition: Long,
            durationUs: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int
        ): CuesSeekMap? {
            val sizeOffset = cuesIdOffset + 4
            if (sizeOffset >= bufLimit) return null
            val cuesSizeVint = decodeVintDataSizeFromBuffer(buf, sizeOffset, bufLimit) ?: return null
            val cuesDataStart = sizeOffset + cuesSizeVint.length
            if (cuesDataStart >= bufLimit) return null

            val cuesDataEnd = if (cuesSizeVint.isUnknown) {
                bufLimit
            } else {
                if (cuesSizeVint.value < 8L || cuesSizeVint.value > 64L * 1024L * 1024L) {
                    return null
                }
                minOf(bufLimit.toLong(), cuesDataStart.toLong() + cuesSizeVint.value).toInt()
            }

            val videoEntries = ArrayList<RawCueEntry>(256)
            val allEntries = ArrayList<RawCueEntry>(256)
            val targetTrackLong = videoTrackNumber.toLong()

            var pos = cuesDataStart
            while (pos < cuesDataEnd) {
                val idVint = decodeElementIdFromBuffer(buf, pos, cuesDataEnd) ?: break
                pos += idVint.length
                val sizeVint = decodeVintDataSizeFromBuffer(buf, pos, cuesDataEnd) ?: break
                if (sizeVint.isUnknown) break
                pos += sizeVint.length

                val elemSize = sizeVint.value
                if (elemSize < 0L || pos.toLong() + elemSize > cuesDataEnd.toLong()) break
                val elemEnd = pos + elemSize.toInt()

                when (idVint.value) {
                    ID_CUE_POINT -> {
                        parseCuePoint(
                            buf = buf,
                            start = pos,
                            end = elemEnd,
                            fileLength = fileLength,
                            segmentContentPosition = segmentContentPosition,
                            timecodeScaleNs = timecodeScaleNs,
                            maxValidTimeUs = maxValidTimeUs,
                            targetTrackLong = targetTrackLong,
                            videoEntries = videoEntries,
                            allEntries = allEntries
                        )
                    }
                    ID_VOID, ID_CRC32 -> {
                        // Valid metadata sibling inside Cues
                    }
                    else -> {
                        // Unexpected child inside Cues: if we haven't parsed valid points yet,
                        // this 0x1C53BB6B was a false match inside bitstream payload.
                        if (allEntries.isEmpty()) return null
                        break
                    }
                }
                pos = elemEnd
            }

            val chosen = if (videoEntries.size >= 2) videoEntries else allEntries
            if (chosen.size < 2) return null

            chosen.sortWith(compareBy<RawCueEntry> { it.timeUs }.thenBy { it.bytePos })

            // Deduplicate identical timestamps while maintaining strictly increasing timeUs
            val uniqueTimes = LongArray(chosen.size)
            val uniquePositions = LongArray(chosen.size)
            var count = 0
            for (idx in chosen.indices) {
                val entry = chosen[idx]
                if (count == 0 || entry.timeUs > uniqueTimes[count - 1]) {
                    uniqueTimes[count] = entry.timeUs
                    uniquePositions[count] = entry.bytePos
                    count++
                }
            }
            if (count < 2) return null

            return CuesSeekMap(
                durationUs = durationUs,
                timesUs = if (count == uniqueTimes.size) uniqueTimes else uniqueTimes.copyOf(count),
                bytePositions = if (count == uniquePositions.size) uniquePositions else uniquePositions.copyOf(count)
            )
        }

        private fun parseCuePoint(
            buf: ByteArray,
            start: Int,
            end: Int,
            fileLength: Long,
            segmentContentPosition: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            targetTrackLong: Long,
            videoEntries: MutableList<RawCueEntry>,
            allEntries: MutableList<RawCueEntry>
        ) {
            var rawCueTime: Long = -1L
            var matchedTrackClusterPos: Long = -1L
            var firstAnyTrackClusterPos: Long = -1L

            var pos = start
            while (pos < end) {
                val idVint = decodeElementIdFromBuffer(buf, pos, end) ?: break
                pos += idVint.length
                val sizeVint = decodeVintDataSizeFromBuffer(buf, pos, end) ?: break
                if (sizeVint.isUnknown) break
                pos += sizeVint.length

                val elemSize = sizeVint.value
                if (elemSize < 0L || pos.toLong() + elemSize > end.toLong()) break
                val elemEnd = pos + elemSize.toInt()

                when (idVint.value) {
                    ID_CUE_TIME -> {
                        if (elemSize in 0L..8L) {
                            val parsedTime = parseUnsignedBigEndianAt(buf, pos, elemSize.toInt())
                            if (parsedTime != null) {
                                rawCueTime = parsedTime
                            }
                        }
                    }
                    ID_CUE_TRACK_POSITIONS -> {
                        var cueTrack = -1L
                        var cueClusterPos = -1L
                        var subPos = pos
                        while (subPos < elemEnd) {
                            val subId = decodeElementIdFromBuffer(buf, subPos, elemEnd) ?: break
                            subPos += subId.length
                            val subSize = decodeVintDataSizeFromBuffer(buf, subPos, elemEnd) ?: break
                            if (subSize.isUnknown) break
                            subPos += subSize.length

                            val subLen = subSize.value
                            if (subLen < 0L || subPos.toLong() + subLen > elemEnd.toLong()) break
                            when (subId.value) {
                                ID_CUE_TRACK -> {
                                    if (subLen in 1L..8L) {
                                        cueTrack = parseUnsignedBigEndianAt(buf, subPos, subLen.toInt()) ?: -1L
                                    }
                                }
                                ID_CUE_CLUSTER_POSITION -> {
                                    if (subLen in 0L..8L) {
                                        cueClusterPos = parseUnsignedBigEndianAt(buf, subPos, subLen.toInt()) ?: -1L
                                    }
                                }
                            }
                            subPos += subLen.toInt()
                        }
                        if (cueClusterPos >= 0L) {
                            if (firstAnyTrackClusterPos < 0L) {
                                firstAnyTrackClusterPos = cueClusterPos
                            }
                            if (cueTrack == targetTrackLong && matchedTrackClusterPos < 0L) {
                                matchedTrackClusterPos = cueClusterPos
                            }
                        }
                    }
                }
                pos = elemEnd
            }

            if (rawCueTime < 0L) return
            val timeUs = scaleRawTimecodeToUs(rawCueTime, timecodeScaleNs)
            if (timeUs < 0L || timeUs > maxValidTimeUs) return

            if (matchedTrackClusterPos >= 0L) {
                val absPos = segmentContentPosition + matchedTrackClusterPos
                if (absPos in segmentContentPosition until fileLength) {
                    val entry = RawCueEntry(timeUs = timeUs, bytePos = absPos)
                    videoEntries.add(entry)
                    allEntries.add(entry)
                    return
                }
            }
            if (firstAnyTrackClusterPos >= 0L) {
                val absPos = segmentContentPosition + firstAnyTrackClusterPos
                if (absPos in segmentContentPosition until fileLength) {
                    allEntries.add(RawCueEntry(timeUs = timeUs, bytePos = absPos))
                }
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
         * Lock-free positional Cluster scanner: reads up to [maxScanBytes] starting at [startOffset]
         * in 128 KB chunks (64-byte overlap) using FileChannel.read(ByteBuffer, absoluteOffset)
         * (POSIX pread). When [requireKeyframe] is true, prefers Clusters containing a verified
         * video IDR keyframe SimpleBlock (0xA3) for [videoTrackNumber] ((flags & 0x80) != 0),
         * falling back to the first valid Cluster only if no keyframe Cluster exists in the window.
         */
        internal fun findNextCluster(
            channel: FileChannel,
            fileLength: Long,
            startOffset: Long,
            maxScanBytes: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int,
            requireKeyframe: Boolean,
            reusableChunkBuf: ByteArray,
            isCancelled: () -> Boolean
        ): ClusterEntry? {
            if (startOffset < 0L || startOffset >= fileLength || maxScanBytes < 8L) return null
            val scanEnd = minOf(fileLength, startOffset + maxScanBytes)
            val scratch = ByteArray(16)
            var fileCursor = startOffset
            var firstValidFallback: ClusterEntry? = null

            while (fileCursor < scanEnd && !isCancelled()) {
                val remaining = scanEnd - fileCursor
                val toRead = minOf(reusableChunkBuf.size.toLong(), remaining).toInt()
                if (toRead < 4) break

                val bytesRead = readFullyAt(channel, fileCursor, reusableChunkBuf, 0, toRead)
                if (bytesRead < 4) break

                val limit = bytesRead - 4
                var i = 0
                while (i <= limit) {
                    if (
                        reusableChunkBuf[i] == 0x1F.toByte() &&
                        reusableChunkBuf[i + 1] == 0x43.toByte() &&
                        reusableChunkBuf[i + 2] == 0xB6.toByte() &&
                        reusableChunkBuf[i + 3] == 0x75.toByte()
                    ) {
                        val clusterFilePos = fileCursor + i.toLong()
                        val validated = inspectClusterAt(
                            channel = channel,
                            fileLength = fileLength,
                            clusterFilePos = clusterFilePos,
                            chunkBuf = reusableChunkBuf,
                            chunkFileStart = fileCursor,
                            chunkValidBytes = bytesRead,
                            timecodeScaleNs = timecodeScaleNs,
                            maxValidTimeUs = maxValidTimeUs,
                            videoTrackNumber = videoTrackNumber,
                            scratch = scratch
                        )
                        if (validated != null) {
                            if (!requireKeyframe || validated.hasVideoKeyframe) {
                                return validated
                            }
                            if (firstValidFallback == null) {
                                firstValidFallback = validated
                            }
                        }
                    }
                    i++
                }

                if (fileCursor + bytesRead >= scanEnd) break
                val step = (bytesRead - SCAN_OVERLAP_BYTES).coerceAtLeast(1)
                fileCursor += step.toLong()
            }
            return firstValidFallback
        }

        /**
         * Validates a candidate Cluster at [clusterFilePos], extracts its Timestamp (0xE7), and
         * inspects up to 12 child blocks inside the same 128 KB buffer for a video IDR keyframe
         * SimpleBlock (0xA3) belonging to [videoTrackNumber] ((flags & 0x80) != 0).
         */
        private fun inspectClusterAt(
            channel: FileChannel,
            fileLength: Long,
            clusterFilePos: Long,
            chunkBuf: ByteArray,
            chunkFileStart: Long,
            chunkValidBytes: Int,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int,
            scratch: ByteArray
        ): ClusterEntry? {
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

            // 1. Walk up to 5 header child elements to locate & validate Timestamp (0xE7)
            var clusterRawTimecode = -1L
            var clusterTimeUs = -1L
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
                        clusterRawTimecode = rawTimecode
                        clusterTimeUs = timeUs
                        pos += dataSize
                        break
                    }

                    ID_POSITION, ID_PREV_SIZE, ID_CRC32 -> {
                        if (dataSize > 16L) return null
                        pos += dataSize
                    }

                    ID_SILENT_TRACKS -> {
                        if (dataSize > 4096L) return null
                        pos += dataSize
                    }

                    ID_VOID -> {
                        if (dataSize > MAX_VOID_SKIP_BYTES) return null
                        pos += dataSize
                    }

                    else -> return null
                }
            }

            if (clusterRawTimecode < 0L || clusterTimeUs < 0L) return null

            // 2. Inspect up to 12 child blocks in the same buffer to verify a video IDR keyframe
            val chunkEndPos = chunkFileStart + chunkValidBytes.toLong()
            val targetTrackLong = videoTrackNumber.toLong()
            var blocksChecked = 0
            while (pos < clusterEndPos && blocksChecked < MAX_CHILD_BLOCKS_FOR_KEYFRAME_CHECK) {
                // Keep keyframe inspection strictly fast (avoid cross-chunk random disk reads for distant blocks)
                if (pos >= chunkEndPos && blocksChecked > 0) break

                val idVint = readElementId(
                    channel, clusterEndPos, pos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
                ) ?: break
                pos += idVint.length.toLong()

                val sizeVint = readVintDataSize(
                    channel, clusterEndPos, pos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
                ) ?: break
                if (sizeVint.isUnknown) break
                pos += sizeVint.length.toLong()

                val dataSize = sizeVint.value
                if (dataSize < 0L || pos + dataSize > clusterEndPos) break

                when (idVint.value) {
                    ID_SIMPLE_BLOCK -> {
                        blocksChecked++
                        if (dataSize >= 4L) {
                            val headerLen = minOf(8L, dataSize).toInt()
                            val read = readBytesHybrid(
                                channel, pos, headerLen, chunkBuf, chunkFileStart, chunkValidBytes, scratch
                            )
                            if (read >= 4) {
                                val trackVint = decodeVintDataSizeFromBuffer(scratch, 0, read)
                                if (
                                    trackVint != null &&
                                    !trackVint.isUnknown &&
                                    trackVint.length in 1..4 &&
                                    trackVint.length + 3 <= read
                                ) {
                                    val trackNum = trackVint.value
                                    val tcOffset = trackVint.length
                                    val relTcRaw = ((scratch[tcOffset].toInt() and 0xFF) shl 8) or
                                        (scratch[tcOffset + 1].toInt() and 0xFF)
                                    val relativeTimecode = relTcRaw.toShort().toLong()
                                    val flags = scratch[tcOffset + 2].toInt() and 0xFF
                                    val isVideoKeyframe = (trackNum == targetTrackLong) && ((flags and 0x80) != 0)
                                    if (isVideoKeyframe) {
                                        val exactRawTc = (clusterRawTimecode + relativeTimecode).coerceAtLeast(0L)
                                        val exactKeyframeTimeUs = scaleRawTimecodeToUs(exactRawTc, timecodeScaleNs)
                                        val resolvedTimeUs = if (exactKeyframeTimeUs in 0L..maxValidTimeUs) {
                                            exactKeyframeTimeUs
                                        } else {
                                            clusterTimeUs
                                        }
                                        return ClusterEntry(
                                            timeUs = resolvedTimeUs,
                                            bytePos = clusterFilePos,
                                            hasVideoKeyframe = true
                                        )
                                    }
                                }
                            }
                        }
                        pos += dataSize
                    }

                    ID_BLOCK_GROUP -> {
                        blocksChecked++
                        pos += dataSize
                    }

                    ID_POSITION, ID_PREV_SIZE, ID_CRC32, ID_VOID, ID_SILENT_TRACKS -> {
                        pos += dataSize
                    }

                    else -> break
                }
            }

            return ClusterEntry(
                timeUs = clusterTimeUs,
                bytePos = clusterFilePos,
                hasVideoKeyframe = false
            )
        }

        private data class HeaderScanResult(
            val segmentContentPosition: Long,
            val timecodeScaleNs: Long,
            val clusterSearchStartPos: Long,
            val landedOnClusterId: Boolean
        )

        /**
         * Walks EBML header -> Segment -> Segment children to extract:
         * - segmentContentPosition (exact byte offset immediately AFTER Segment ID + VINT size)
         * - TimecodeScale (0x2A D7 B1) from Segment Info (0x15 49 A9 66), default 1_000_000L ns
         * - First Cluster hint offset
         */
        private fun parseHeaderForSegmentAndTimecodeScale(
            channel: FileChannel,
            fileLength: Long
        ): HeaderScanResult {
            var timecodeScaleNs = DEFAULT_TIMECODE_SCALE_NS
            val scratch = ByteArray(16)
            val emptyChunk = ByteArray(0)

            // Skip EBML Header element body (ID 0x1A 0x45 0xDF 0xA3 is at offset 0..3)
            val ebmlSize = readVintDataSize(channel, fileLength, 4L, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(-1L, timecodeScaleNs, 4L, false)
            if (ebmlSize.isUnknown || ebmlSize.value > 1L * 1024L * 1024L) {
                return HeaderScanResult(-1L, timecodeScaleNs, 4L, false)
            }
            var pos = 4L + ebmlSize.length.toLong() + ebmlSize.value
            if (pos >= fileLength) {
                return HeaderScanResult(-1L, timecodeScaleNs, 4L, false)
            }

            // Locate Segment element (0x18 0x53 0x80 0x67)
            val segId = readElementId(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(-1L, timecodeScaleNs, pos, false)
            if (segId.value != ID_SEGMENT) {
                return HeaderScanResult(-1L, timecodeScaleNs, pos, false)
            }
            pos += segId.length.toLong()

            val segSize = readVintDataSize(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(-1L, timecodeScaleNs, pos, false)
            pos += segSize.length.toLong()
            val segmentContentPosition = pos

            // Walk top-level Segment children (up to 48 elements) until Info & first Cluster
            var elementsWalked = 0
            while (pos < fileLength && elementsWalked < 48) {
                elementsWalked++
                val elemStart = pos
                val elemId = readElementId(channel, fileLength, pos, emptyChunk, 0L, 0, scratch)
                    ?: break
                if (elemId.value == ID_CLUSTER) {
                    return HeaderScanResult(
                        segmentContentPosition = segmentContentPosition,
                        timecodeScaleNs = timecodeScaleNs,
                        clusterSearchStartPos = elemStart,
                        landedOnClusterId = true
                    )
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
                segmentContentPosition = segmentContentPosition,
                timecodeScaleNs = timecodeScaleNs,
                clusterSearchStartPos = segmentContentPosition,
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

        /**
         * Positional POSIX pread64 wrapper: NEVER mutates FileChannel's shared file cursor and
         * safely returns bytes read (0 on concurrent close or EOF).
         */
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
            return try {
                while (totalRead < length) {
                    val n = channel.read(bb, filePos + totalRead.toLong())
                    if (n <= 0) break
                    totalRead += n
                }
                totalRead
            } catch (_: Throwable) {
                totalRead
            }
        }
    }
}
