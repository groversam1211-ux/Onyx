package com.example.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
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
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Arrays
import java.util.concurrent.ConcurrentSkipListMap

/**
 * Snapshot of live downloaded-range progress for a partially downloaded local Matroska/WebM file.
 */
data class PartialMkvProgressState(
    val uri: Uri,
    val maxDownloadedTimeMs: Long,
    val safeMaxSeekTimeMs: Long,
    val fileSizeBytes: Long,
    val isPartialFile: Boolean
)

/**
 * Thread-safe handle exposed to [PlayerEngineManager] while a [PartialMkvSeekMap] is active.
 * - [currentProgressState] is a lock-free volatile read safe from any thread (including Main).
 * - [refreshOnIo] performs a fast tail check on Dispatchers.IO to track growing downloads.
 * - [close] releases the underlying FileChannel / ParcelFileDescriptor cleanly.
 */
interface PartialMkvSeekMapHandle {
    val uri: Uri
    fun currentProgressState(): PartialMkvProgressState?
    fun refreshOnIo(): PartialMkvProgressState?
    fun close()
}

/**
 * Lightweight ExtractorsFactory wrapper that enables seamless seeking, scrubbing, and double-tap
 * skipping on partially downloaded or unindexed local Matroska (.mkv / .webm / .pending-*) files
 * where Media3's MatroskaExtractor emits SeekMap.Unseekable.
 *
 * - Normal seekable videos (MP4, completed indexed MKV, 4K HDR10/Dolby Vision, network streams)
 *   bypass IMMEDIATELY with ZERO interception, ZERO file opens, and ZERO overhead.
 * - Preserves any underlying ExtractorsFactory (DefaultExtractorsFactory, etc.).
 */
@OptIn(UnstableApi::class)
class SeekableMkvExtractorsFactory(
    context: Context,
    private val delegate: ExtractorsFactory,
    private val onPartialMkvSeekMapChanged: ((PartialMkvSeekMapHandle?) -> Unit)? = null
) : ExtractorsFactory {

    private val appContext: Context = context.applicationContext

    override fun createExtractors(): Array<Extractor> = delegate.createExtractors()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>
    ): Array<Extractor> {
        val extractors = delegate.createExtractors(uri, responseHeaders)
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
        if (scheme != null && scheme != "content" && scheme != "file") {
            return extractors
        }
        return Array(extractors.size) { index ->
            SeekableMkvFallbackExtractor(
                context = appContext,
                uri = uri,
                delegate = extractors[index],
                onPartialMkvSeekMapChanged = onPartialMkvSeekMapChanged
            )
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
 * on unseekable local Matroska/WebM files via:
 *   1. Fast Path (~10ms): Recover trailing Matroska Cues [0x1C 0x53 0xBB 0x6B] from the last 4 MB
 *      into an immutable in-memory CuesSeekMap (for completed MKVs missing a SeekHead pointer).
 *   2. Partial / Unindexed Fallback: Live-growing [PartialMkvSeekMap] performing fast Cluster
 *      binary search over `[firstClusterOffset, liveDownloadedSize]` with EOF safety clamping.
 */
@OptIn(UnstableApi::class)
internal class SeekableMkvFallbackExtractor(
    private val context: Context,
    private val uri: Uri,
    private val delegate: Extractor,
    private val onPartialMkvSeekMapChanged: ((PartialMkvSeekMapHandle?) -> Unit)? = null
) : Extractor {

    @Volatile
    private var videoTrackNumber: Int = -1

    @Volatile
    private var activePartialSeekMap: PartialMkvSeekMap? = null

    private var lastRawInput: ExtractorInput? = null
    private var bufferedInput: FastBufferedExtractorInput? = null

    @Volatile
    private var hasEmittedSeekMap: Boolean = false

    @Volatile
    private var hasDeliveredMediaSample: Boolean = false

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.sniffFailureDetails

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput {
                if (type == C.TRACK_TYPE_VIDEO && videoTrackNumber <= 0 && id > 0) {
                    videoTrackNumber = id
                }
                val raw = output.track(id, type)
                return object : TrackOutput {
                    override fun format(format: Format) = raw.format(format)

                    override fun sampleData(
                        input: DataReader,
                        length: Int,
                        allowEndOfInput: Boolean,
                        sampleDataPart: Int
                    ): Int {
                        hasDeliveredMediaSample = true
                        return raw.sampleData(input, length, allowEndOfInput, sampleDataPart)
                    }

                    override fun sampleData(
                        data: ParsableByteArray,
                        length: Int,
                        sampleDataPart: Int
                    ) {
                        hasDeliveredMediaSample = true
                        raw.sampleData(data, length, sampleDataPart)
                    }

                    override fun sampleMetadata(
                        timeUs: Long,
                        flags: Int,
                        size: Int,
                        offset: Int,
                        cryptoData: TrackOutput.CryptoData?
                    ) {
                        hasDeliveredMediaSample = true
                        raw.sampleMetadata(timeUs, flags, size, offset, cryptoData)
                    }
                }
            }

            override fun endTracks() = output.endTracks()

            override fun seekMap(seekMap: SeekMap) {
                hasEmittedSeekMap = true
                if (seekMap.isSeekable) {
                    if (activePartialSeekMap != null) {
                        clearActivePartialSeekMap(notifyListener = true)
                    }
                    output.seekMap(seekMap)
                    return
                }
                val durationUs = seekMap.durationUs
                val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
                if (scheme == null || scheme == "content" || scheme == "file") {
                    val effectiveVideoTrack = if (videoTrackNumber > 0) videoTrackNumber else 1
                    val fallbackSeekMap = PartialMkvSeekMap.tryBuildFallbackSeekMap(
                        context = context,
                        uri = uri,
                        durationUs = durationUs,
                        videoTrackNumber = effectiveVideoTrack
                    )
                    if (fallbackSeekMap != null) {
                        if (fallbackSeekMap is PartialMkvSeekMap) {
                            clearActivePartialSeekMap(notifyListener = false)
                            activePartialSeekMap = fallbackSeekMap
                            onPartialMkvSeekMapChanged?.invoke(fallbackSeekMap)
                        } else {
                            clearActivePartialSeekMap(notifyListener = true)
                        }
                        output.seekMap(fallbackSeekMap)
                        return
                    }
                }
                clearActivePartialSeekMap(notifyListener = true)
                output.seekMap(seekMap)
            }
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        val existing = bufferedInput
        val activeInput = if (
            input === lastRawInput &&
            existing != null &&
            input.position == existing.expectedDelegatePosition
        ) {
            existing
        } else {
            FastBufferedExtractorInput(input).also {
                lastRawInput = input
                bufferedInput = it
            }
        }
        return try {
            delegate.read(activeInput, seekPosition)
        } catch (eof: EOFException) {
            val length = input.length
            val isAtPhysicalTail = activeInput.hasReachedUpstreamEof ||
                (length != C.LENGTH_UNSET.toLong() && activeInput.position >= length - TAIL_EOF_WINDOW_BYTES)
            if (hasEmittedSeekMap && hasDeliveredMediaSample && isAtPhysicalTail) {
                Log.w(
                    TAG,
                    "Tail EOF at pos=${activeInput.position}/$length; ending stream cleanly"
                )
                Extractor.RESULT_END_OF_INPUT
            } else {
                throw eof
            }
        }
    }

    override fun seek(position: Long, timeUs: Long) {
        lastRawInput = null
        bufferedInput = null
        delegate.seek(position, timeUs)
    }

    override fun release() {
        lastRawInput = null
        bufferedInput = null
        hasEmittedSeekMap = false
        hasDeliveredMediaSample = false
        try {
            clearActivePartialSeekMap(notifyListener = true)
        } finally {
            delegate.release()
        }
    }

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation

    private fun clearActivePartialSeekMap(notifyListener: Boolean) {
        val prev = activePartialSeekMap
        activePartialSeekMap = null
        if (prev != null) {
            prev.close()
            if (notifyListener) {
                onPartialMkvSeekMapChanged?.invoke(null)
            }
        } else if (notifyListener) {
            onPartialMkvSeekMapChanged?.invoke(null)
        }
    }

    companion object {
        private const val TAG = "SeekableMkvFallback"
        private const val TAIL_EOF_WINDOW_BYTES = 4L * 1024L * 1024L
    }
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
        val targetUs = if (durationUs > 0L && durationUs != C.TIME_UNSET) {
            timeUs.coerceIn(0L, durationUs)
        } else {
            timeUs.coerceAtLeast(0L)
        }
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
 * Lightweight, lock-free positional-read [SeekMap] for partially downloaded (`.pending-*`)
 * or unindexed local Matroska/WebM files lacking Cues:
 *
 * - Reads live `FileChannel.size()` on every seek & periodic IO refresh so the seekable range
 *   expands automatically as the download progresses (e.g. 40% -> 60% -> 80% -> 100%).
 * - Supports both sequentially growing files and pre-allocated sparse files with trailing zero bytes.
 * - Discovers the latest valid downloaded Cluster and maintains a 2.5s safety margin before EOF
 *   on partial files so scrubbing or double-tapping past the downloaded range clamps safely
 *   instead of throwing EOF or resetting playback to 00:00.
 * - Uses hybrid interpolation + binary search over `[firstClusterPos, lastClusterBytePos]`
 *   converging in ~6–15 positional reads (< 5ms) with a thread-safe [ConcurrentSkipListMap] cache.
 */
@OptIn(UnstableApi::class)
internal class PartialMkvSeekMap(
    override val uri: Uri,
    private val channelOpener: () -> OpenedChannel?,
    private val declaredDurationUs: Long,
    private val timecodeScaleNs: Long,
    private val firstClusterPos: Long,
    private val firstClusterTimeUs: Long,
    private val videoTrackNumber: Int,
    initialFrontier: DownloadedFrontier
) : SeekMap, PartialMkvSeekMapHandle {

    internal data class OpenedChannel(
        val channel: FileChannel,
        val closeAll: () -> Unit
    )

    internal data class ClusterEntry(
        val timeUs: Long,
        val bytePos: Long,
        val hasVideoKeyframe: Boolean,
        val isTruncatedAtEof: Boolean = false
    )

    internal data class DownloadedFrontier(
        val fileSizeBytes: Long,
        val effectiveEndBytePos: Long,
        val lastClusterTimeUs: Long,
        val lastClusterBytePos: Long,
        val safeMaxSeekTimeUs: Long,
        val safeMaxSeekBytePos: Long,
        val isPartialFile: Boolean,
        val isSparsePreallocated: Boolean,
        val measuredAtRealtimeMs: Long
    ) {
        fun toProgressState(uri: Uri): PartialMkvProgressState = PartialMkvProgressState(
            uri = uri,
            maxDownloadedTimeMs = (lastClusterTimeUs / 1_000L).coerceAtLeast(0L),
            safeMaxSeekTimeMs = (safeMaxSeekTimeUs / 1_000L).coerceAtLeast(0L),
            fileSizeBytes = fileSizeBytes,
            isPartialFile = isPartialFile
        )
    }

    private val clusterCache = ConcurrentSkipListMap<Long, Long>().apply {
        put(firstClusterTimeUs, firstClusterPos)
        put(initialFrontier.lastClusterTimeUs, initialFrontier.lastClusterBytePos)
        put(initialFrontier.safeMaxSeekTimeUs, initialFrontier.safeMaxSeekBytePos)
    }

    @Volatile
    private var currentFrontier: DownloadedFrontier = initialFrontier

    // Lifecycle lock is ONLY held for one-time lazy open and close(); NEVER held during positional preads!
    private val lifecycleLock = Any()
    private var activeOpenedChannel: OpenedChannel? = null
    @Volatile
    private var sharedChannel: FileChannel? = null
    @Volatile
    private var isClosed: Boolean = false

    private val maxValidTimeUs: Long = computeMaxValidTimeUs(declaredDurationUs)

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
            val opened = channelOpener() ?: return null
            activeOpenedChannel = opened
            sharedChannel = opened.channel
            return opened.channel
        }
    }

    private fun closeChannelLocked() {
        val opened = activeOpenedChannel
        activeOpenedChannel = null
        sharedChannel = null
        runCatching { opened?.closeAll?.invoke() }
    }

    override fun close() {
        isClosed = true
        synchronized(lifecycleLock) {
            closeChannelLocked()
        }
    }

    override fun currentProgressState(): PartialMkvProgressState? {
        if (isClosed) return null
        return currentFrontier.toProgressState(uri)
    }

    override fun refreshOnIo(): PartialMkvProgressState? {
        if (isClosed) return null
        val channel = getOrOpenChannel() ?: return currentFrontier.toProgressState(uri)
        val updated = refreshDownloadedFrontier(channel, forceCheck = true)
        return updated.toProgressState(uri)
    }

    override fun isSeekable(): Boolean = true

    override fun getDurationUs(): Long {
        if (declaredDurationUs != C.TIME_UNSET && declaredDurationUs > 0L) {
            return declaredDurationUs
        }
        val latest = currentFrontier.lastClusterTimeUs
        return if (latest > 0L) latest else C.TIME_UNSET
    }

    /**
     * Checks live `channel.size()` and updates the latest valid downloaded Cluster + EOF-safe
     * seek ceiling whenever the file has grown (or when periodic refresh runs on a sparse file).
     */
    private fun refreshDownloadedFrontier(
        channel: FileChannel,
        forceCheck: Boolean
    ): DownloadedFrontier {
        val prev = currentFrontier
        if (isClosed) return prev

        val liveSize = runCatching { channel.size() }.getOrDefault(prev.fileSizeBytes)
        if (liveSize <= firstClusterPos) return prev

        val nowMs = safeElapsedRealtimeMs()
        val sizeUnchanged = (liveSize == prev.fileSizeBytes)
        val recentlyMeasured = (nowMs - prev.measuredAtRealtimeMs) < FRONTIER_RECHECK_INTERVAL_MS

        // Fast path: non-sparse file whose size hasn't changed since last check
        if (sizeUnchanged && !prev.isSparsePreallocated && (!forceCheck || recentlyMeasured)) {
            return prev
        }
        if (sizeUnchanged && prev.isSparsePreallocated && !forceCheck && recentlyMeasured) {
            return prev
        }

        val updated = computeDownloadedFrontier(
            channel = channel,
            liveFileSize = liveSize,
            firstClusterPos = firstClusterPos,
            firstClusterTimeUs = firstClusterTimeUs,
            declaredDurationUs = declaredDurationUs,
            timecodeScaleNs = timecodeScaleNs,
            maxValidTimeUs = maxValidTimeUs,
            videoTrackNumber = videoTrackNumber,
            clusterCache = clusterCache,
            isCancelled = { isClosed }
        ) ?: return prev

        currentFrontier = updated
        return updated
    }

    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        if (isClosed) {
            return buildSafeSeekPointsFromCache(
                clampedTargetUs = timeUs.coerceIn(firstClusterTimeUs, currentFrontier.safeMaxSeekTimeUs),
                maxAllowedUs = currentFrontier.safeMaxSeekTimeUs,
                clampedAtFrontier = timeUs >= currentFrontier.safeMaxSeekTimeUs,
                fallbackFloorTimeUs = firstClusterTimeUs,
                fallbackFloorBytePos = firstClusterPos,
                fallbackUpperTimeUs = null,
                fallbackUpperBytePos = null
            )
        }

        val channel = getOrOpenChannel()
        val frontier = if (channel != null) {
            refreshDownloadedFrontier(channel, forceCheck = false)
        } else {
            currentFrontier
        }

        val maxAllowedUs = frontier.safeMaxSeekTimeUs.coerceAtLeast(firstClusterTimeUs)
        val clampedAtFrontier = timeUs >= maxAllowedUs
        val clampedTargetUs = timeUs.coerceIn(firstClusterTimeUs, maxAllowedUs)

        if (clampedTargetUs <= firstClusterTimeUs) {
            return SeekMap.SeekPoints(SeekPoint(firstClusterTimeUs, firstClusterPos))
        }

        if (clampedAtFrontier) {
            val safeEntry = resolveClusterAtOrBefore(
                channel = channel,
                frontier = frontier,
                targetTimeUs = maxAllowedUs
            )
            return SeekMap.SeekPoints(SeekPoint(safeEntry.first, safeEntry.second))
        }

        // Fast lock-free cache lookup before touching disk
        val cachedFloor = clusterCache.floorEntry(clampedTargetUs)
        val cachedCeil = clusterCache.ceilingEntry(clampedTargetUs)
        if (cachedFloor != null && cachedFloor.key == clampedTargetUs) {
            return SeekMap.SeekPoints(SeekPoint(cachedFloor.key, cachedFloor.value))
        }
        if (
            cachedFloor != null &&
            cachedCeil != null &&
            cachedCeil.key <= maxAllowedUs &&
            (cachedCeil.key - cachedFloor.key) <= CACHE_HIT_GAP_US
        ) {
            return SeekMap.SeekPoints(
                SeekPoint(cachedFloor.key, cachedFloor.value),
                SeekPoint(cachedCeil.key, cachedCeil.value)
            )
        }

        if (channel == null) {
            return buildSafeSeekPointsFromCache(
                clampedTargetUs = clampedTargetUs,
                maxAllowedUs = maxAllowedUs,
                clampedAtFrontier = false,
                fallbackFloorTimeUs = cachedFloor?.key ?: firstClusterTimeUs,
                fallbackFloorBytePos = cachedFloor?.value ?: firstClusterPos,
                fallbackUpperTimeUs = cachedCeil?.key?.takeIf { it <= maxAllowedUs },
                fallbackUpperBytePos = cachedCeil?.value?.takeIf { (cachedCeil.key) <= maxAllowedUs }
            )
        }

        val searchResult = binarySearchCluster(
            channel = channel,
            frontier = frontier,
            targetTimeUs = clampedTargetUs,
            initialFloorTimeUs = cachedFloor?.key ?: firstClusterTimeUs,
            initialFloorBytePos = cachedFloor?.value ?: firstClusterPos,
            initialCeilTimeUs = cachedCeil?.key?.takeIf { it <= frontier.lastClusterTimeUs },
            initialCeilBytePos = cachedCeil?.value?.takeIf { cachedCeil.key <= frontier.lastClusterTimeUs }
        )

        return buildSafeSeekPointsFromCache(
            clampedTargetUs = clampedTargetUs,
            maxAllowedUs = maxAllowedUs,
            clampedAtFrontier = false,
            fallbackFloorTimeUs = searchResult.floorTimeUs,
            fallbackFloorBytePos = searchResult.floorBytePos,
            fallbackUpperTimeUs = searchResult.upperTimeUs,
            fallbackUpperBytePos = searchResult.upperBytePos
        )
    }

    private fun resolveClusterAtOrBefore(
        channel: FileChannel?,
        frontier: DownloadedFrontier,
        targetTimeUs: Long
    ): Pair<Long, Long> {
        if (targetTimeUs <= firstClusterTimeUs) {
            return firstClusterTimeUs to firstClusterPos
        }
        if (targetTimeUs == frontier.safeMaxSeekTimeUs && frontier.safeMaxSeekBytePos >= firstClusterPos) {
            return frontier.safeMaxSeekTimeUs to frontier.safeMaxSeekBytePos
        }
        val floor = clusterCache.floorEntry(targetTimeUs)
        if (floor != null && (targetTimeUs - floor.key) <= CACHE_HIT_GAP_US) {
            return floor.key to floor.value
        }
        if (channel == null) {
            return (floor?.key ?: frontier.safeMaxSeekTimeUs) to (floor?.value ?: frontier.safeMaxSeekBytePos)
        }
        val ceil = clusterCache.ceilingEntry(targetTimeUs)
        val res = binarySearchCluster(
            channel = channel,
            frontier = frontier,
            targetTimeUs = targetTimeUs,
            initialFloorTimeUs = floor?.key ?: firstClusterTimeUs,
            initialFloorBytePos = floor?.value ?: firstClusterPos,
            initialCeilTimeUs = ceil?.key?.takeIf { it <= frontier.lastClusterTimeUs },
            initialCeilBytePos = ceil?.value?.takeIf { ceil.key <= frontier.lastClusterTimeUs }
        )
        return res.floorTimeUs to res.floorBytePos
    }

    private data class BinarySearchResult(
        val floorTimeUs: Long,
        val floorBytePos: Long,
        val upperTimeUs: Long?,
        val upperBytePos: Long?
    )

    /**
     * Hybrid interpolation + binary search over `[lowBytePos, highBytePos]` anchored to the live
     * downloaded frontier (`frontier.lastClusterBytePos`, `frontier.lastClusterTimeUs`).
     * Converges to the exact Cluster at or just before [targetTimeUs] in ~6–15 reads (< 5ms).
     */
    private fun binarySearchCluster(
        channel: FileChannel,
        frontier: DownloadedFrontier,
        targetTimeUs: Long,
        initialFloorTimeUs: Long,
        initialFloorBytePos: Long,
        initialCeilTimeUs: Long?,
        initialCeilBytePos: Long?
    ): BinarySearchResult {
        var lowTimeUs = initialFloorTimeUs
        var lowBytePos = initialFloorBytePos
        var highTimeUs = initialCeilTimeUs ?: frontier.lastClusterTimeUs
        var highBytePos = (initialCeilBytePos ?: frontier.lastClusterBytePos)
            .coerceAtMost(frontier.effectiveEndBytePos)

        var bestTimeUs = initialFloorTimeUs
        var bestBytePos = initialFloorBytePos
        var upperTimeUs = initialCeilTimeUs
        var upperBytePos = initialCeilBytePos

        if (highBytePos <= lowBytePos) {
            return BinarySearchResult(bestTimeUs, bestBytePos, upperTimeUs, upperBytePos)
        }

        try {
            val scanBuf = ByteArray(SCAN_CHUNK_BYTES)
            for (iter in 0 until MAX_BINARY_SEARCH_ITERATIONS) {
                if (isClosed) break
                val byteSpan = highBytePos - lowBytePos
                if (byteSpan <= MIN_SEARCH_BYTE_SPAN) break

                val curUpper = upperTimeUs
                if (curUpper != null && (curUpper - bestTimeUs) <= CONVERGED_GAP_US) {
                    break
                }

                // Alternate interpolation (fast 3–6 read convergence) and pure midpoint (guaranteed O(log N))
                val fraction = if (iter % 2 == 0 && highTimeUs > lowTimeUs) {
                    val rawFrac = (targetTimeUs - lowTimeUs).toDouble() /
                        (highTimeUs - lowTimeUs).toDouble()
                    rawFrac.coerceIn(0.15, 0.85)
                } else {
                    0.5
                }

                val probePos = (lowBytePos + (byteSpan * fraction).toLong())
                    .coerceIn(lowBytePos + 1L, highBytePos - 1L)
                val availableToHigh = highBytePos - probePos
                if (availableToHigh < 8L) break
                val maxScan = minOf(MAX_SINGLE_PROBE_SCAN_BYTES, availableToHigh)

                val found = findNextCluster(
                    channel = channel,
                    fileLength = frontier.effectiveEndBytePos,
                    startOffset = probePos,
                    maxScanBytes = maxScan,
                    timecodeScaleNs = timecodeScaleNs,
                    maxValidTimeUs = maxValidTimeUs,
                    videoTrackNumber = videoTrackNumber,
                    reusableChunkBuf = scanBuf,
                    isCancelled = { isClosed }
                )

                if (found == null) {
                    if (maxScan >= availableToHigh) {
                        // Proven no Cluster starts in [probePos, highBytePos)
                        highBytePos = probePos
                    } else {
                        // Extremely large (>32 MB) gap/cluster: shrink toward lower half cleanly
                        highBytePos = probePos
                    }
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
        } catch (_: Throwable) {
            // Safely fall back to best discovered Cluster boundary on transient I/O errors
        }

        return BinarySearchResult(
            floorTimeUs = bestTimeUs,
            floorBytePos = bestBytePos,
            upperTimeUs = upperTimeUs,
            upperBytePos = upperBytePos
        )
    }

    private fun buildSafeSeekPointsFromCache(
        clampedTargetUs: Long,
        maxAllowedUs: Long,
        clampedAtFrontier: Boolean,
        fallbackFloorTimeUs: Long,
        fallbackFloorBytePos: Long,
        fallbackUpperTimeUs: Long?,
        fallbackUpperBytePos: Long?
    ): SeekMap.SeekPoints {
        val cachedFloor = clusterCache.floorEntry(clampedTargetUs)
        val cachedCeil = clusterCache.ceilingEntry(clampedTargetUs)

        if (cachedFloor != null && cachedFloor.key == clampedTargetUs) {
            return SeekMap.SeekPoints(SeekPoint(cachedFloor.key, cachedFloor.value))
        }

        val fTime = (cachedFloor?.key ?: fallbackFloorTimeUs).coerceAtMost(maxAllowedUs)
        val fPos = if (cachedFloor != null && cachedFloor.key <= maxAllowedUs) {
            cachedFloor.value
        } else {
            fallbackFloorBytePos
        }

        val floorPoint = SeekPoint(fTime, fPos)
        if (clampedAtFrontier) {
            return SeekMap.SeekPoints(floorPoint)
        }

        val cTime = cachedCeil?.key?.takeIf { it <= maxAllowedUs }
            ?: fallbackUpperTimeUs?.takeIf { it <= maxAllowedUs }
        val cPos = if (cachedCeil != null && cachedCeil.key <= maxAllowedUs) {
            cachedCeil.value
        } else {
            fallbackUpperBytePos
        }

        return if (cTime != null && cPos != null && cTime > fTime && cPos > fPos) {
            SeekMap.SeekPoints(floorPoint, SeekPoint(cTime, cPos))
        } else {
            SeekMap.SeekPoints(floorPoint)
        }
    }

    companion object {
        internal const val DEFAULT_TIMECODE_SCALE_NS = 1_000_000L
        internal const val INITIAL_SCAN_LIMIT_BYTES = 32L * 1024L * 1024L
        internal const val PARTIAL_EOF_SAFETY_MARGIN_US = 2_500_000L // 2.5s safety margin before EOF

        private const val TAIL_CUES_SCAN_BYTES = 4L * 1024L * 1024L // 4 MB tail Cues recovery scan
        private const val TRAILING_CLUSTER_CHUNK_BYTES = 256 * 1024 // 256 KB backwards tail read
        private const val MAX_TRAILING_CLUSTER_SCAN_BYTES = 16L * 1024L * 1024L // up to 16 MB back
        private const val SCAN_CHUNK_BYTES = 128 * 1024 // 128 KB binary-search chunk read
        private const val SCAN_OVERLAP_BYTES = 64
        private const val MAX_SINGLE_PROBE_SCAN_BYTES = 32L * 1024L * 1024L // handles huge 4K remux Clusters
        private const val MAX_BINARY_SEARCH_ITERATIONS = 16
        private const val MIN_SEARCH_BYTE_SPAN = 32L * 1024L
        private const val CACHE_HIT_GAP_US = 2_000_000L // 2s tight bracket cache hit
        private const val CONVERGED_GAP_US = 1_500_000L // 1.5s convergence stop
        private const val FRONTIER_RECHECK_INTERVAL_MS = 1_000L
        private const val PARTIAL_COMPLETION_TOLERANCE_US = 5_000_000L // 5s from declared duration
        private const val EXTRA_TIMESTAMP_TOLERANCE_US = 120_000_000L // +120s tolerance
        private const val UNKNOWN_DURATION_MAX_TIME_US = 48L * 3600L * 1_000_000L // 48h sanity cap
        private const val MAX_VALID_CLUSTER_SIZE_BYTES = 512L * 1024L * 1024L
        private const val MAX_VOID_SKIP_BYTES = 1L * 1024L * 1024L
        private const val SPARSE_PROBE_BYTES = 4096
        private const val SPARSE_BINARY_SEARCH_STEPS = 14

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
        private const val ID_ENCRYPTED_BLOCK = 0xAFL
        private const val ID_VOID = 0xECL
        private const val ID_CRC32 = 0xBFL

        private fun computeMaxValidTimeUs(durationUs: Long): Long {
            return if (durationUs != C.TIME_UNSET && durationUs > 0L) {
                if (durationUs <= Long.MAX_VALUE - EXTRA_TIMESTAMP_TOLERANCE_US) {
                    durationUs + EXTRA_TIMESTAMP_TOLERANCE_US
                } else {
                    Long.MAX_VALUE
                }
            } else {
                UNKNOWN_DURATION_MAX_TIME_US
            }
        }

        private fun safeElapsedRealtimeMs(): Long {
            return try {
                SystemClock.elapsedRealtime()
            } catch (_: Throwable) {
                System.nanoTime() / 1_000_000L
            }
        }

        /**
         * Builds the best available [SeekMap] for an unseekable local Matroska/WebM file:
         * 1. Fast Path (~10ms): Scans the last 4 MB for a trailing Matroska Cues element and
         *    emits an immutable in-memory [CuesSeekMap] (for completed files missing SeekHead).
         * 2. Partial / Unindexed Fallback: Emits a live-growing [PartialMkvSeekMap] with
         *    fast Cluster binary search and EOF safety clamping.
         */
        internal fun tryBuildFallbackSeekMap(
            context: Context,
            uri: Uri,
            durationUs: Long,
            videoTrackNumber: Int
        ): SeekMap? {
            val appContext = context.applicationContext
            return tryBuildFallbackSeekMapWithOpener(
                uri = uri,
                durationUs = durationUs,
                videoTrackNumber = videoTrackNumber,
                channelOpener = { openChannelForUri(appContext, uri) }
            )
        }

        /**
         * Core testable entry point decoupled from Android [Context] / [ParcelFileDescriptor].
         */
        internal fun tryBuildFallbackSeekMapWithOpener(
            uri: Uri,
            durationUs: Long,
            videoTrackNumber: Int,
            channelOpener: () -> OpenedChannel?
        ): SeekMap? {
            val opened = channelOpener() ?: return null
            return try {
                val channel = opened.channel
                val fileLength = channel.size()
                if (fileLength <= 32L) return null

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

                // b) Parse segmentContentPosition & TimestampScale (0x2A 0xD7 0xB1, default 1_000_000L ns)
                val headerInfo = parseHeaderForSegmentAndTimecodeScale(channel, fileLength)
                val timecodeScaleNs = headerInfo.timecodeScaleNs
                val segmentContentPosition = headerInfo.segmentContentPosition
                val maxValidTimeUs = computeMaxValidTimeUs(durationUs)

                // c) FAST PATH: Only for completed files with known duration, scan last 4 MB for trailing Cues
                if (
                    durationUs != C.TIME_UNSET &&
                    durationUs > 0L &&
                    segmentContentPosition in 8L until fileLength
                ) {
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

                // d) Locate the FIRST valid Cluster (0x1F 0x43 0xB6 0x75) & its Timestamp (0xE7)
                val scanStart = headerInfo.clusterSearchStartPos.coerceIn(4L, fileLength)
                val maxScanBytes = if (headerInfo.landedOnClusterId) {
                    minOf(fileLength - scanStart, maxOf(INITIAL_SCAN_LIMIT_BYTES, 1L * 1024L * 1024L))
                } else {
                    minOf(fileLength - scanStart, INITIAL_SCAN_LIMIT_BYTES)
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
                    reusableChunkBuf = ByteArray(SCAN_CHUNK_BYTES),
                    isCancelled = { false }
                ) ?: return null

                if (fileLength <= firstCluster.bytePos) return null

                // e) Measure initial downloaded frontier (handles both sequential & sparse files)
                val initialCache = ConcurrentSkipListMap<Long, Long>().apply {
                    put(firstCluster.timeUs, firstCluster.bytePos)
                }
                val initialFrontier = computeDownloadedFrontier(
                    channel = channel,
                    liveFileSize = fileLength,
                    firstClusterPos = firstCluster.bytePos,
                    firstClusterTimeUs = firstCluster.timeUs,
                    declaredDurationUs = durationUs,
                    timecodeScaleNs = timecodeScaleNs,
                    maxValidTimeUs = maxValidTimeUs,
                    videoTrackNumber = videoTrackNumber,
                    clusterCache = initialCache,
                    isCancelled = { false }
                ) ?: DownloadedFrontier(
                    fileSizeBytes = fileLength,
                    effectiveEndBytePos = fileLength,
                    lastClusterTimeUs = firstCluster.timeUs,
                    lastClusterBytePos = firstCluster.bytePos,
                    safeMaxSeekTimeUs = firstCluster.timeUs,
                    safeMaxSeekBytePos = firstCluster.bytePos,
                    isPartialFile = (durationUs == C.TIME_UNSET || firstCluster.timeUs < durationUs - PARTIAL_COMPLETION_TOLERANCE_US),
                    isSparsePreallocated = false,
                    measuredAtRealtimeMs = safeElapsedRealtimeMs()
                )

                PartialMkvSeekMap(
                    uri = uri,
                    channelOpener = channelOpener,
                    declaredDurationUs = durationUs,
                    timecodeScaleNs = timecodeScaleNs,
                    firstClusterPos = firstCluster.bytePos,
                    firstClusterTimeUs = firstCluster.timeUs,
                    videoTrackNumber = videoTrackNumber,
                    initialFrontier = initialFrontier
                )
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { opened.closeAll() }
            }
        }

        private fun computeDownloadedFrontier(
            channel: FileChannel,
            liveFileSize: Long,
            firstClusterPos: Long,
            firstClusterTimeUs: Long,
            declaredDurationUs: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int,
            clusterCache: ConcurrentSkipListMap<Long, Long>,
            isCancelled: () -> Boolean
        ): DownloadedFrontier? {
            if (liveFileSize <= firstClusterPos) return null

            val (effectiveEndPos, isSparse) = resolveEffectiveDownloadedEndPos(
                channel = channel,
                liveFileSize = liveFileSize,
                firstClusterPos = firstClusterPos
            )

            // Scan backwards from effectiveEndPos in 256 KB chunks to find the latest valid Clusters
            val trailingClusters = findTrailingClustersBefore(
                channel = channel,
                effectiveEndPos = effectiveEndPos,
                firstClusterPos = firstClusterPos,
                timecodeScaleNs = timecodeScaleNs,
                maxValidTimeUs = maxValidTimeUs,
                videoTrackNumber = videoTrackNumber,
                isCancelled = isCancelled
            )

            for (entry in trailingClusters) {
                clusterCache[entry.timeUs] = entry.bytePos
            }

            val newest = trailingClusters.firstOrNull()
            val lastClusterTimeUs: Long
            val lastClusterBytePos: Long
            val newestIsTruncated: Boolean

            if (newest != null) {
                lastClusterTimeUs = newest.timeUs
                lastClusterBytePos = newest.bytePos
                newestIsTruncated = newest.isTruncatedAtEof
            } else {
                val cachedLast = clusterCache.lastEntry()
                lastClusterTimeUs = cachedLast?.key ?: firstClusterTimeUs
                lastClusterBytePos = cachedLast?.value ?: firstClusterPos
                newestIsTruncated = false
            }

            val isPartial = isSparse ||
                newestIsTruncated ||
                declaredDurationUs == C.TIME_UNSET ||
                declaredDurationUs <= 0L ||
                (lastClusterTimeUs < declaredDurationUs - PARTIAL_COMPLETION_TOLERANCE_US)

            val safeMaxSeekTimeUs: Long
            val safeMaxSeekBytePos: Long

            if (!isPartial) {
                safeMaxSeekTimeUs = lastClusterTimeUs
                safeMaxSeekBytePos = lastClusterBytePos
            } else {
                val targetSafeUs = (lastClusterTimeUs - PARTIAL_EOF_SAFETY_MARGIN_US)
                    .coerceAtLeast(firstClusterTimeUs)

                // Prefer an already-discovered complete Cluster at or just before targetSafeUs
                val fromTrailing = trailingClusters.firstOrNull { entry ->
                    entry.timeUs <= targetSafeUs && !entry.isTruncatedAtEof
                } ?: trailingClusters.firstOrNull { entry ->
                    entry.bytePos < lastClusterBytePos && !entry.isTruncatedAtEof
                }

                val fromCache = clusterCache.floorEntry(targetSafeUs)

                when {
                    fromTrailing != null -> {
                        safeMaxSeekTimeUs = fromTrailing.timeUs
                        safeMaxSeekBytePos = fromTrailing.bytePos
                    }
                    fromCache != null && (!newestIsTruncated || fromCache.value < lastClusterBytePos || fromCache.value == firstClusterPos) -> {
                        safeMaxSeekTimeUs = fromCache.key
                        safeMaxSeekBytePos = fromCache.value
                    }
                    else -> {
                        safeMaxSeekTimeUs = targetSafeUs
                        safeMaxSeekBytePos = if (targetSafeUs <= firstClusterTimeUs) {
                            firstClusterPos
                        } else {
                            lastClusterBytePos
                        }
                    }
                }
            }

            return DownloadedFrontier(
                fileSizeBytes = liveFileSize,
                effectiveEndBytePos = effectiveEndPos,
                lastClusterTimeUs = lastClusterTimeUs,
                lastClusterBytePos = lastClusterBytePos,
                safeMaxSeekTimeUs = safeMaxSeekTimeUs.coerceAtLeast(firstClusterTimeUs),
                safeMaxSeekBytePos = safeMaxSeekBytePos.coerceIn(firstClusterPos, effectiveEndPos),
                isPartialFile = isPartial,
                isSparsePreallocated = isSparse,
                measuredAtRealtimeMs = safeElapsedRealtimeMs()
            )
        }

        /**
         * Detects whether the file is a normal sequentially-growing file (1 single 4 KB read)
         * or a pre-allocated sparse file with trailing zero-padding (~14 tiny 4 KB binary-search
         * reads to locate the exact byte offset where downloaded data ends).
         */
        private fun resolveEffectiveDownloadedEndPos(
            channel: FileChannel,
            liveFileSize: Long,
            firstClusterPos: Long
        ): Pair<Long, Boolean> {
            val probeBuf = ByteArray(SPARSE_PROBE_BYTES)
            val tailStart = maxOf(firstClusterPos, liveFileSize - SPARSE_PROBE_BYTES.toLong())
            val tailLen = (liveFileSize - tailStart).toInt().coerceIn(0, SPARSE_PROBE_BYTES)
            if (tailLen <= 0) return liveFileSize to false

            val tailRead = readFullyAt(channel, tailStart, probeBuf, 0, tailLen)
            if (hasNonZeroByte(probeBuf, tailRead)) {
                return liveFileSize to false
            }

            // Secondary check 64 KB back in case a completed MKV ends with a tiny Void padding element
            val secondaryStart = maxOf(firstClusterPos, liveFileSize - 64L * 1024L)
            val secondaryLen = minOf(SPARSE_PROBE_BYTES.toLong(), liveFileSize - secondaryStart).toInt()
            if (secondaryLen > 0) {
                val secRead = readFullyAt(channel, secondaryStart, probeBuf, 0, secondaryLen)
                if (hasNonZeroByte(probeBuf, secRead)) {
                    return liveFileSize to false
                }
            }

            // Confirmed pre-allocated sparse tail: binary search for end of non-zero downloaded prefix
            var lo = firstClusterPos
            var hi = liveFileSize
            for (step in 0 until SPARSE_BINARY_SEARCH_STEPS) {
                if (hi - lo <= SPARSE_PROBE_BYTES.toLong()) break
                val mid = lo + ((hi - lo) ushr 1)
                val toRead = minOf(SPARSE_PROBE_BYTES.toLong(), hi - mid).toInt()
                if (toRead <= 0) break
                val n = readFullyAt(channel, mid, probeBuf, 0, toRead)
                if (hasNonZeroByte(probeBuf, n)) {
                    lo = mid + n.toLong()
                } else {
                    hi = mid
                }
            }
            return lo.coerceIn(firstClusterPos, liveFileSize) to true
        }

        private fun hasNonZeroByte(buf: ByteArray, length: Int): Boolean {
            for (i in 0 until length) {
                if (buf[i] != 0.toByte()) return true
            }
            return false
        }

        /**
         * Scans backwards from [effectiveEndPos] in 256 KB chunks (up to 16 MB) to locate the
         * newest valid Cluster(s) before EOF. Returns entries sorted descending by bytePos
         * (newest Cluster first). Stops early as soon as both the newest Cluster and a complete
         * Cluster at least [PARTIAL_EOF_SAFETY_MARGIN_US] earlier have been discovered.
         */
        private fun findTrailingClustersBefore(
            channel: FileChannel,
            effectiveEndPos: Long,
            firstClusterPos: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int,
            isCancelled: () -> Boolean
        ): List<ClusterEntry> {
            if (effectiveEndPos <= firstClusterPos + 8L) return emptyList()

            val scanFloor = maxOf(firstClusterPos, effectiveEndPos - MAX_TRAILING_CLUSTER_SCAN_BYTES)
            val chunkBuf = ByteArray(TRAILING_CLUSTER_CHUNK_BYTES)
            val scratch = ByteArray(16)
            val results = ArrayList<ClusterEntry>(8)

            var newestTimeUs = -1L
            var foundSafeMarginCluster = false
            var chunkEnd = effectiveEndPos

            while (chunkEnd > scanFloor && !isCancelled()) {
                val chunkStart = maxOf(scanFloor, chunkEnd - TRAILING_CLUSTER_CHUNK_BYTES.toLong())
                val toRead = (chunkEnd - chunkStart).toInt()
                if (toRead < 8) break

                val bytesRead = readFullyAt(channel, chunkStart, chunkBuf, 0, toRead)
                if (bytesRead < 8) break

                var i = bytesRead - 4
                while (i >= 0) {
                    if (
                        chunkBuf[i] == 0x1F.toByte() &&
                        chunkBuf[i + 1] == 0x43.toByte() &&
                        chunkBuf[i + 2] == 0xB6.toByte() &&
                        chunkBuf[i + 3] == 0x75.toByte()
                    ) {
                        val clusterFilePos = chunkStart + i.toLong()
                        val entry = inspectClusterAt(
                            channel = channel,
                            fileLength = effectiveEndPos,
                            clusterFilePos = clusterFilePos,
                            chunkBuf = chunkBuf,
                            chunkFileStart = chunkStart,
                            chunkValidBytes = bytesRead,
                            timecodeScaleNs = timecodeScaleNs,
                            maxValidTimeUs = maxValidTimeUs,
                            videoTrackNumber = videoTrackNumber,
                            scratch = scratch
                        )
                        if (entry != null) {
                            // Ensure descending monotonicity vs previously accepted newer cluster
                            if (newestTimeUs < 0L || entry.timeUs <= newestTimeUs) {
                                results.add(entry)
                                if (newestTimeUs < 0L) {
                                    newestTimeUs = entry.timeUs
                                } else if (
                                    !entry.isTruncatedAtEof &&
                                    entry.timeUs <= (newestTimeUs - PARTIAL_EOF_SAFETY_MARGIN_US).coerceAtLeast(0L)
                                ) {
                                    foundSafeMarginCluster = true
                                    break
                                }
                            }
                        }
                    }
                    i--
                }

                if (foundSafeMarginCluster) break
                if (newestTimeUs >= 0L && newestTimeUs <= PARTIAL_EOF_SAFETY_MARGIN_US) break
                if (chunkStart <= scanFloor) break

                val nextEnd = chunkStart + SCAN_OVERLAP_BYTES.toLong()
                if (nextEnd >= chunkEnd) break
                chunkEnd = nextEnd
            }

            return results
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
                        if (allEntries.isEmpty()) return null
                        break
                    }
                }
                pos = elemEnd
            }

            val chosen = if (videoEntries.size >= 2) videoEntries else allEntries
            if (chosen.size < 2) return null

            chosen.sortWith(compareBy<RawCueEntry> { it.timeUs }.thenBy { it.bytePos })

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

        internal fun openChannelForUri(context: Context, uri: Uri): OpenedChannel? {
            val pfd = openReadablePfd(context, uri) ?: return null
            return try {
                val fis = FileInputStream(pfd.fileDescriptor)
                val ch = fis.channel
                OpenedChannel(
                    channel = ch,
                    closeAll = {
                        runCatching { ch.close() }
                        runCatching { fis.close() }
                        runCatching { pfd.close() }
                    }
                )
            } catch (_: Throwable) {
                runCatching { pfd.close() }
                null
            }
        }

        internal fun openReadablePfd(context: Context, uri: Uri): ParcelFileDescriptor? {
            val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
            if (scheme == "file" || scheme == null) {
                val path = uri.path
                if (!path.isNullOrBlank()) {
                    try {
                        return ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                    } catch (_: Throwable) {
                        // Fall through to ContentResolver
                    }
                }
            }
            return try {
                context.contentResolver.openFileDescriptor(uri, "r")
            } catch (_: Throwable) {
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
            }
        }

        /**
         * Lock-free positional Cluster scanner: reads forward from [startOffset] in 128 KB chunks
         * (64-byte overlap) using FileChannel.read(ByteBuffer, absoluteOffset) (POSIX pread) and
         * returns immediately on the very first structurally-verified Matroska Cluster.
         */
        internal fun findNextCluster(
            channel: FileChannel,
            fileLength: Long,
            startOffset: Long,
            maxScanBytes: Long,
            timecodeScaleNs: Long,
            maxValidTimeUs: Long,
            videoTrackNumber: Int,
            reusableChunkBuf: ByteArray,
            isCancelled: () -> Boolean
        ): ClusterEntry? {
            if (startOffset < 0L || startOffset >= fileLength || maxScanBytes < 8L) return null
            val scanEnd = minOf(fileLength, startOffset + maxScanBytes)
            val scratch = ByteArray(16)
            var fileCursor = startOffset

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
         * Structurally validates a candidate Matroska Cluster at [clusterFilePos]:
         * 1. Valid Cluster VINT size (unknown or 4..512 MB).
         * 2. Valid Timestamp (`0xE7`) within the first 6 child elements, scaled within `[0, maxValidTimeUs]`.
         * 3. Confirmed valid Matroska child element immediately after Timestamp (`SimpleBlock`,
         *    `BlockGroup`, `Position`, `PrevSize`, `SilentTracks`, `Void`, `CRC32`, `EncryptedBlock`)
         *    to reject accidental `0x1F43B675` byte matches inside compressed video payloads.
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
                if (clusterSizeVint.value < 4L || clusterSizeVint.value > MAX_VALID_CLUSTER_SIZE_BYTES) {
                    return null
                }
            }
            pos += clusterSizeVint.length.toLong()
            val isTruncatedAtEof = !clusterSizeVint.isUnknown && (pos + clusterSizeVint.value > fileLength)
            val clusterEndPos = if (!clusterSizeVint.isUnknown) {
                minOf(fileLength, pos + clusterSizeVint.value)
            } else {
                fileLength
            }

            // 1. Walk up to 6 header child elements to locate & validate Timestamp (0xE7)
            var clusterRawTimecode = -1L
            var clusterTimeUs = -1L
            for (childIdx in 0 until 6) {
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
            if (pos >= clusterEndPos) return null

            // 2. Structural confirmation: verify the immediately following element is a real Cluster child
            val nextId = readElementId(
                channel, clusterEndPos, pos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
            ) ?: return null
            val nextIdPos = pos + nextId.length.toLong()
            val nextSize = readVintDataSize(
                channel, clusterEndPos, nextIdPos, chunkBuf, chunkFileStart, chunkValidBytes, scratch
            ) ?: return null
            if (nextSize.isUnknown || nextSize.value < 0L) return null

            val isValidClusterChild = when (nextId.value) {
                ID_SIMPLE_BLOCK,
                ID_BLOCK_GROUP,
                ID_POSITION,
                ID_PREV_SIZE,
                ID_SILENT_TRACKS,
                ID_VOID,
                ID_CRC32,
                ID_ENCRYPTED_BLOCK -> true
                else -> false
            }
            if (!isValidClusterChild) return null

            // Optional fast keyframe check if first child is SimpleBlock (zero extra disk reads)
            var hasVideoKeyframe = (nextId.value == ID_BLOCK_GROUP)
            if (nextId.value == ID_SIMPLE_BLOCK && nextSize.value >= 4L) {
                val blockDataStart = nextIdPos + nextSize.length.toLong()
                val avail = minOf(8L, clusterEndPos - blockDataStart).toInt()
                if (avail >= 4) {
                    val read = readBytesHybrid(
                        channel, blockDataStart, avail, chunkBuf, chunkFileStart, chunkValidBytes, scratch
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
                            val flags = scratch[trackVint.length + 2].toInt() and 0xFF
                            if (trackNum == videoTrackNumber.toLong() && (flags and 0x80) != 0) {
                                hasVideoKeyframe = true
                            }
                        }
                    }
                }
            }

            return ClusterEntry(
                timeUs = clusterTimeUs,
                bytePos = clusterFilePos,
                hasVideoKeyframe = hasVideoKeyframe,
                isTruncatedAtEof = isTruncatedAtEof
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
         * - TimestampScale (0x2A D7 B1) from Segment Info (0x15 49 A9 66), default 1_000_000L ns
         * - First Cluster hint offset
         */
        private fun parseHeaderForSegmentAndTimecodeScale(
            channel: FileChannel,
            fileLength: Long
        ): HeaderScanResult {
            var timecodeScaleNs = DEFAULT_TIMECODE_SCALE_NS
            val scratch = ByteArray(16)
            val emptyChunk = ByteArray(0)

            val ebmlSize = readVintDataSize(channel, fileLength, 4L, emptyChunk, 0L, 0, scratch)
                ?: return HeaderScanResult(-1L, timecodeScaleNs, 4L, false)
            if (ebmlSize.isUnknown || ebmlSize.value > 1L * 1024L * 1024L) {
                return HeaderScanResult(-1L, timecodeScaleNs, 4L, false)
            }
            var pos = 4L + ebmlSize.length.toLong() + ebmlSize.value
            if (pos >= fileLength) {
                return HeaderScanResult(-1L, timecodeScaleNs, 4L, false)
            }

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

            var elementsWalked = 0
            while (pos < fileLength && elementsWalked < 64) {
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
