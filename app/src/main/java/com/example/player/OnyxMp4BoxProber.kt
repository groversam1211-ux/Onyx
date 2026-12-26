package com.example.player

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Arrays

/**
 * Compact, immutable fragment seek index produced by [OnyxMp4BoxProber].
 * Maps video fragment start timestamps (microseconds) to top-level `moof` byte offsets.
 */
class Fmp4SeekIndex(
    val timesUs: LongArray,
    val offsets: LongArray,
    val totalDurationUs: Long
)

/**
 * Result of an O(1)-`mdat`-skipping ISO-BMFF container header / fragment walk.
 */
data class Mp4BoxProbeResult(
    val isMp4Family: Boolean,
    val isFragmented: Boolean,
    val mvhdDurationMs: Long,
    val mehdDurationMs: Long,
    val realDurationMs: Long,
    val realFps: Float,
    val videoTrackId: Int,
    val seekIndex: Fmp4SeekIndex?
) {
    val needsFmp4Repair: Boolean
        get() {
            val idx = seekIndex ?: return false
            if (!isFragmented || idx.timesUs.isEmpty() || idx.totalDurationUs <= 0L) return false
            if (mvhdDurationMs <= 0L) return true
            if (mehdDurationMs > 0L && realDurationMs > mehdDurationMs + TRUNCATION_TOLERANCE_MS) return true
            return realDurationMs > mvhdDurationMs + TRUNCATION_TOLERANCE_MS
        }

    companion object {
        const val TRUNCATION_TOLERANCE_MS = 5_000L
    }
}

/**
 * Lightweight, pure-Kotlin ISO-BMFF (MP4 / M4V / MOV / fMP4) box prober.
 *
 * - **Zero media reads:** Every `mdat` payload is skipped in O(1) via [FileChannel] positional
 *   offset arithmetic, so walking a 5.5 GB fragmented MP4 reads only headers/tables (~ms).
 * - **Zero-cost fast path for normal MP4s:** When `mvhd.duration > 0` and no `mvex` box exists
 *   (or `mvex/mehd` is present, consistent, and non-anomalous relative to file size), returns
 *   immediately right after reading `moov` without touching the rest of the file.
 * - **Fragmented MP4 repair:** When `mvhd.duration == 0` or `mvex` has a missing/truncated `mehd`
 *   duration (common in `Lavf60.16.100` recordings/remuxes), walks all `sidx` and `moof` boxes to
 *   compute true total duration, exact video FPS, and a full-file `(timesUs, moofOffsets)` index.
 */
object OnyxMp4BoxProber {

    private const val LARGE_FILE_THRESHOLD_BYTES = 50L * 1024L * 1024L
    private const val SUSPICIOUS_SHORT_DURATION_MS = 120_000L
    private const val MAX_MOOV_BYTES = 64L * 1024L * 1024L
    private const val MAX_MOOF_BYTES = 4L * 1024L * 1024L
    private const val MAX_SIDX_BYTES = 2L * 1024L * 1024L
    private const val MAX_FPS_SAMPLES = 256
    private const val MAX_TOP_LEVEL_BOXES = 200_000
    private const val MIN_VALID_FPS = 1f
    private const val MAX_VALID_FPS = 240f

    private const val BOX_FTYP = 0x66747970
    private const val BOX_MOOV = 0x6D6F6F76
    private const val BOX_MVHD = 0x6D766864
    private const val BOX_MVEX = 0x6D766578
    private const val BOX_MEHD = 0x6D656864
    private const val BOX_TREX = 0x74726578
    private const val BOX_TRAK = 0x7472616B
    private const val BOX_TKHD = 0x746B6864
    private const val BOX_MDIA = 0x6D646961
    private const val BOX_MDHD = 0x6D646864
    private const val BOX_HDLR = 0x68646C72
    private const val BOX_MINF = 0x6D696E66
    private const val BOX_STBL = 0x7374626C
    private const val BOX_STTS = 0x73747473
    private const val BOX_MOOF = 0x6D6F6F66
    private const val BOX_TRAF = 0x74726166
    private const val BOX_TFHD = 0x74666864
    private const val BOX_TFDT = 0x74666474
    private const val BOX_TRUN = 0x7472756E
    private const val BOX_SIDX = 0x73696478
    private const val BOX_MDAT = 0x6D646174
    private const val HANDLER_VIDE = 0x76696465

    private const val MAX_HEADER_PROBE_BYTES = 16

    fun probe(file: File): Mp4BoxProbeResult? {
        if (!file.exists() || !file.isFile || !file.canRead()) return null
        return try {
            RandomAccessFile(file, "r").use { raf ->
                probe(raf.channel)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun probe(context: Context, uri: Uri): Mp4BoxProbeResult? {
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: return null
            return probe(File(path))
        }
        if (scheme != "content") return null
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    probe(fis.channel)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Probes an open [FileChannel] using positional reads (safe for concurrent readers; never
     * relies on the channel's mutable position pointer).
     */
    fun probe(channel: FileChannel): Mp4BoxProbeResult? {
        val fileSize = try {
            channel.size()
        } catch (_: Throwable) {
            return null
        }
        if (fileSize < 16L) return null

        val headerBuf = ByteArray(MAX_HEADER_PROBE_BYTES)
        var pos = 0L
        var sawFtyp = false
        var moovOffset = -1L
        var moovHeaderSize = 0L
        var moovSize = 0L
        var firstFragmentBoxOffset = -1L
        var scannedTop = 0

        // Pass 1: Locate ftyp and moov (skip mdat/free/etc. in O(1))
        while (pos + 8L <= fileSize && scannedTop < MAX_TOP_LEVEL_BOXES) {
            scannedTop++
            val box = readBoxHeader(channel, pos, fileSize, headerBuf) ?: break
            when (box.type) {
                BOX_FTYP -> {
                    sawFtyp = true
                }
                BOX_MOOV -> {
                    if (moovOffset < 0L) {
                        moovOffset = pos
                        moovHeaderSize = box.headerSize
                        moovSize = box.size
                    }
                    if (sawFtyp) break
                }
                BOX_MOOF, BOX_SIDX -> {
                    if (firstFragmentBoxOffset < 0L) {
                        firstFragmentBoxOffset = pos
                    }
                }
            }
            if (box.nextOffset <= pos) break
            pos = box.nextOffset
        }

        if (!sawFtyp || moovOffset < 0L) return null
        val moovPayloadSize = moovSize - moovHeaderSize
        if (moovPayloadSize <= 0L || moovPayloadSize > MAX_MOOV_BYTES) return null

        val moovBytes = ByteArray(moovPayloadSize.toInt())
        if (readFullyAt(channel, moovOffset + moovHeaderSize, moovBytes, 0, moovBytes.size) < moovBytes.size) {
            return null
        }

        val moov = parseMoov(moovBytes) ?: return null
        if (moov.videoTrackId <= 0 || moov.videoTimescale <= 0L) return null

        val mvhdDurationMs = scaleToMs(moov.mvhdDurationTicks, moov.mvhdTimescale)
        val mehdDurationMs = if (moov.mehdDurationTicks > 0L && moov.mvhdTimescale > 0L) {
            scaleToMs(moov.mehdDurationTicks, moov.mvhdTimescale)
        } else {
            0L
        }
        val sttsFps = moov.sttsFps

        val hasSuspiciousShortDuration = fileSize > LARGE_FILE_THRESHOLD_BYTES &&
            maxOf(mvhdDurationMs, mehdDurationMs) < SUSPICIOUS_SHORT_DURATION_MS
        val needsFullWalk = mvhdDurationMs <= 0L ||
            (moov.hasMvex && (mehdDurationMs <= 0L || hasSuspiciousShortDuration))

        if (!needsFullWalk) {
            val resolvedMs = maxOf(mvhdDurationMs, mehdDurationMs)
            return Mp4BoxProbeResult(
                isMp4Family = true,
                isFragmented = moov.hasMvex,
                mvhdDurationMs = mvhdDurationMs,
                mehdDurationMs = mehdDurationMs,
                realDurationMs = resolvedMs,
                realFps = sttsFps,
                videoTrackId = moov.videoTrackId,
                seekIndex = null
            )
        }

        // Pass 2: Full-file walk skipping every `mdat` payload in O(1)
        val walkStart = when {
            firstFragmentBoxOffset >= 0L -> minOf(firstFragmentBoxOffset, moovOffset + moovSize)
            else -> moovOffset + moovSize
        }
        val trexDefaultDur = moov.trexDefaultDurationByTrackId[moov.videoTrackId] ?: 0L

        val moofTimes = GrowableLongList(64)
        val moofOffsets = GrowableLongList(64)
        val sidxTimes = GrowableLongList(64)
        val sidxOffsets = GrowableLongList(64)
        val sampleDurations = GrowableLongList(64)

        var runningVideoTicks = 0L
        var maxFragmentEndUs = 0L
        var sidxMaxEndUs = 0L
        var sawMoof = false
        var cursor = walkStart
        var walkedBoxes = 0

        while (cursor + 8L <= fileSize && walkedBoxes < MAX_TOP_LEVEL_BOXES) {
            walkedBoxes++
            val box = readBoxHeader(channel, cursor, fileSize, headerBuf) ?: break
            when (box.type) {
                BOX_MDAT -> {
                    // O(1) skip — never read media bytes
                }
                BOX_SIDX -> {
                    val payloadSize = box.size - box.headerSize
                    if (payloadSize in 12L..MAX_SIDX_BYTES) {
                        val sidxBuf = ByteArray(payloadSize.toInt())
                        if (readFullyAt(channel, cursor + box.headerSize, sidxBuf, 0, sidxBuf.size) == sidxBuf.size) {
                            val sidxEndUs = parseSidx(
                                data = sidxBuf,
                                sidxEndOffset = box.nextOffset,
                                videoTrackId = moov.videoTrackId,
                                outTimes = sidxTimes,
                                outOffsets = sidxOffsets
                            )
                            if (sidxEndUs > sidxMaxEndUs) {
                                sidxMaxEndUs = sidxEndUs
                            }
                        }
                    }
                }
                BOX_MOOF -> {
                    val payloadSize = box.size - box.headerSize
                    if (payloadSize in 8L..MAX_MOOF_BYTES) {
                        val moofBuf = ByteArray(payloadSize.toInt())
                        if (readFullyAt(channel, cursor + box.headerSize, moofBuf, 0, moofBuf.size) == moofBuf.size) {
                            val frag = parseMoofForVideoTrack(
                                data = moofBuf,
                                videoTrackId = moov.videoTrackId,
                                defaultTrexDuration = trexDefaultDur,
                                runningVideoTicks = runningVideoTicks,
                                sampleDurationsOut = sampleDurations,
                                maxFpsSamples = MAX_FPS_SAMPLES
                            )
                            if (frag != null) {
                                sawMoof = true
                                val startUs = scaleToUs(frag.startTicks, moov.videoTimescale)
                                val endUs = scaleToUs(frag.startTicks + frag.durationTicks, moov.videoTimescale)
                                moofTimes.add(startUs)
                                moofOffsets.add(cursor)
                                if (endUs > maxFragmentEndUs) {
                                    maxFragmentEndUs = endUs
                                }
                                runningVideoTicks = maxOf(
                                    runningVideoTicks + frag.durationTicks,
                                    frag.startTicks + frag.durationTicks
                                )
                            }
                        }
                    }
                }
            }
            if (box.nextOffset <= cursor) break
            cursor = box.nextOffset
        }

        val moofDurationUs = maxOf(scaleToUs(runningVideoTicks, moov.videoTimescale), maxFragmentEndUs)
        val totalDurationUs = maxOf(moofDurationUs, sidxMaxEndUs)
        val probedFps = computeFpsFromSampleDurations(moov.videoTimescale, sampleDurations)
            .takeIf { it > 0f } ?: sttsFps

        val chosenTimes: GrowableLongList
        val chosenOffsets: GrowableLongList
        if (moofTimes.size > 0) {
            chosenTimes = moofTimes
            chosenOffsets = moofOffsets
        } else {
            chosenTimes = sidxTimes
            chosenOffsets = sidxOffsets
        }

        val seekIndex = if (chosenTimes.size > 0 && totalDurationUs > 0L) {
            buildMonotonicSeekIndex(chosenTimes, chosenOffsets, totalDurationUs)
        } else {
            null
        }

        val resolvedDurationMs = when {
            totalDurationUs > 0L -> (totalDurationUs + 500L) / 1_000L
            else -> maxOf(mvhdDurationMs, mehdDurationMs)
        }

        return Mp4BoxProbeResult(
            isMp4Family = true,
            isFragmented = moov.hasMvex || sawMoof || sidxMaxEndUs > 0L,
            mvhdDurationMs = mvhdDurationMs,
            mehdDurationMs = mehdDurationMs,
            realDurationMs = resolvedDurationMs,
            realFps = probedFps,
            videoTrackId = moov.videoTrackId,
            seekIndex = seekIndex
        )
    }

    private data class BoxHeader(
        val type: Int,
        val size: Long,
        val headerSize: Long,
        val nextOffset: Long
    )

    private fun readBoxHeader(
        channel: FileChannel,
        offset: Long,
        containerEnd: Long,
        scratch: ByteArray
    ): BoxHeader? {
        if (offset + 8L > containerEnd) return null
        if (readFullyAt(channel, offset, scratch, 0, 8) < 8) return null
        val size32 = readUInt32(scratch, 0)
        val type = readInt32(scratch, 4)
        var headerSize = 8L
        val boxSize = when (size32) {
            1L -> {
                if (offset + 16L > containerEnd) return null
                if (readFullyAt(channel, offset + 8L, scratch, 8, 8) < 8) return null
                headerSize = 16L
                val large = readInt64(scratch, 8)
                if (large < headerSize) return null
                large
            }
            0L -> containerEnd - offset
            else -> size32
        }
        if (boxSize < headerSize) return null
        if (offset > Long.MAX_VALUE - boxSize) return null
        val next = offset + boxSize
        if (next > containerEnd) return null
        return BoxHeader(type = type, size = boxSize, headerSize = headerSize, nextOffset = next)
    }

    private data class MemBox(
        val type: Int,
        val contentStart: Int,
        val end: Int
    )

    private fun readMemBox(data: ByteArray, offset: Int, containerEnd: Int): MemBox? {
        if (offset + 8 > containerEnd || offset < 0) return null
        val size32 = readUInt32(data, offset)
        val type = readInt32(data, offset + 4)
        var headerSize = 8L
        val boxSize = when (size32) {
            1L -> {
                if (offset + 16 > containerEnd) return null
                headerSize = 16L
                val large = readInt64(data, offset + 8)
                if (large < headerSize) return null
                large
            }
            0L -> (containerEnd - offset).toLong()
            else -> size32
        }
        if (boxSize < headerSize) return null
        val endLong = offset.toLong() + boxSize
        if (endLong > containerEnd.toLong() || endLong > Int.MAX_VALUE.toLong()) return null
        return MemBox(type = type, contentStart = offset + headerSize.toInt(), end = endLong.toInt())
    }

    private class MoovInfo(
        val mvhdTimescale: Long,
        val mvhdDurationTicks: Long,
        val hasMvex: Boolean,
        val mehdDurationTicks: Long,
        val trexDefaultDurationByTrackId: Map<Int, Long>,
        val videoTrackId: Int,
        val videoTimescale: Long,
        val sttsFps: Float
    )

    private fun parseMoov(data: ByteArray): MoovInfo? {
        var mvhdTimescale = 0L
        var mvhdDurationTicks = 0L
        var hasMvex = false
        var mehdDurationTicks = 0L
        val trexDefaults = HashMap<Int, Long>(4)
        var videoTrackId = -1
        var videoTimescale = 0L
        var videoSttsFps = 0f

        var pos = 0
        while (pos + 8 <= data.size) {
            val box = readMemBox(data, pos, data.size) ?: break
            when (box.type) {
                BOX_MVHD -> {
                    val len = box.end - box.contentStart
                    if (len >= 20) {
                        val version = data[box.contentStart].toInt() and 0xFF
                        if (version == 0 && len >= 20) {
                            mvhdTimescale = readUInt32(data, box.contentStart + 12)
                            mvhdDurationTicks = readUInt32(data, box.contentStart + 16)
                        } else if (version == 1 && len >= 32) {
                            mvhdTimescale = readUInt32(data, box.contentStart + 20)
                            val d = readInt64(data, box.contentStart + 24)
                            mvhdDurationTicks = if (d >= 0L) d else 0L
                        }
                    }
                }
                BOX_MVEX -> {
                    hasMvex = true
                    var mvPos = box.contentStart
                    while (mvPos + 8 <= box.end) {
                        val child = readMemBox(data, mvPos, box.end) ?: break
                        val len = child.end - child.contentStart
                        when (child.type) {
                            BOX_MEHD -> {
                                if (len >= 8) {
                                    val version = data[child.contentStart].toInt() and 0xFF
                                    if (version == 0 && len >= 8) {
                                        mehdDurationTicks = readUInt32(data, child.contentStart + 4)
                                    } else if (version == 1 && len >= 12) {
                                        val d = readInt64(data, child.contentStart + 4)
                                        mehdDurationTicks = if (d >= 0L) d else 0L
                                    }
                                }
                            }
                            BOX_TREX -> {
                                if (len >= 20) {
                                    val trackId = readUInt32(data, child.contentStart + 4).toInt()
                                    val defaultDur = readUInt32(data, child.contentStart + 12)
                                    if (trackId > 0 && defaultDur > 0L) {
                                        trexDefaults[trackId] = defaultDur
                                    }
                                }
                            }
                        }
                        if (child.end <= mvPos) break
                        mvPos = child.end
                    }
                }
                BOX_TRAK -> {
                    if (videoTrackId <= 0) {
                        val parsedTrak = parseTrak(data, box.contentStart, box.end)
                        if (parsedTrak != null && parsedTrak.isVideo && parsedTrak.trackId > 0) {
                            videoTrackId = parsedTrak.trackId
                            videoTimescale = parsedTrak.timescale
                            videoSttsFps = parsedTrak.sttsFps
                        }
                    }
                }
            }
            if (box.end <= pos) break
            pos = box.end
        }

        if (mvhdTimescale <= 0L && videoTimescale <= 0L) return null
        return MoovInfo(
            mvhdTimescale = if (mvhdTimescale > 0L) mvhdTimescale else videoTimescale,
            mvhdDurationTicks = mvhdDurationTicks,
            hasMvex = hasMvex,
            mehdDurationTicks = mehdDurationTicks,
            trexDefaultDurationByTrackId = trexDefaults,
            videoTrackId = videoTrackId,
            videoTimescale = videoTimescale,
            sttsFps = videoSttsFps
        )
    }

    private data class TrakInfo(
        val trackId: Int,
        val isVideo: Boolean,
        val timescale: Long,
        val sttsFps: Float
    )

    private fun parseTrak(data: ByteArray, start: Int, end: Int): TrakInfo? {
        var trackId = -1
        var isVideo = false
        var timescale = 0L
        var sttsFps = 0f

        var pos = start
        while (pos + 8 <= end) {
            val box = readMemBox(data, pos, end) ?: break
            when (box.type) {
                BOX_TKHD -> {
                    val len = box.end - box.contentStart
                    if (len >= 16) {
                        val version = data[box.contentStart].toInt() and 0xFF
                        if (version == 0 && len >= 16) {
                            trackId = readUInt32(data, box.contentStart + 12).toInt()
                        } else if (version == 1 && len >= 24) {
                            trackId = readUInt32(data, box.contentStart + 20).toInt()
                        }
                    }
                }
                BOX_MDIA -> {
                    var mPos = box.contentStart
                    while (mPos + 8 <= box.end) {
                        val mBox = readMemBox(data, mPos, box.end) ?: break
                        when (mBox.type) {
                            BOX_MDHD -> {
                                val len = mBox.end - mBox.contentStart
                                if (len >= 16) {
                                    val version = data[mBox.contentStart].toInt() and 0xFF
                                    if (version == 0 && len >= 16) {
                                        timescale = readUInt32(data, mBox.contentStart + 12)
                                    } else if (version == 1 && len >= 24) {
                                        timescale = readUInt32(data, mBox.contentStart + 20)
                                    }
                                }
                            }
                            BOX_HDLR -> {
                                val len = mBox.end - mBox.contentStart
                                if (len >= 12) {
                                    val handler = readInt32(data, mBox.contentStart + 8)
                                    if (handler == HANDLER_VIDE) {
                                        isVideo = true
                                    }
                                }
                            }
                            BOX_MINF -> {
                                if (sttsFps <= 0f) {
                                    sttsFps = parseMinfForSttsFps(data, mBox.contentStart, mBox.end, timescale)
                                }
                            }
                        }
                        if (mBox.end <= mPos) break
                        mPos = mBox.end
                    }
                }
            }
            if (box.end <= pos) break
            pos = box.end
        }
        // Re-check stts FPS if minf appeared before mdhd in non-standard order
        if (isVideo && sttsFps <= 0f && timescale > 0L) {
            var p = start
            while (p + 8 <= end) {
                val box = readMemBox(data, p, end) ?: break
                if (box.type == BOX_MDIA) {
                    var mPos = box.contentStart
                    while (mPos + 8 <= box.end) {
                        val mBox = readMemBox(data, mPos, box.end) ?: break
                        if (mBox.type == BOX_MINF) {
                            sttsFps = parseMinfForSttsFps(data, mBox.contentStart, mBox.end, timescale)
                        }
                        if (mBox.end <= mPos) break
                        mPos = mBox.end
                    }
                }
                if (box.end <= p) break
                p = box.end
            }
        }
        return if (trackId > 0) TrakInfo(trackId, isVideo, timescale, sttsFps) else null
    }

    private fun parseMinfForSttsFps(data: ByteArray, start: Int, end: Int, timescale: Long): Float {
        if (timescale <= 0L) return 0f
        var pos = start
        while (pos + 8 <= end) {
            val box = readMemBox(data, pos, end) ?: break
            if (box.type == BOX_STBL) {
                var sPos = box.contentStart
                while (sPos + 8 <= box.end) {
                    val sBox = readMemBox(data, sPos, box.end) ?: break
                    if (sBox.type == BOX_STTS) {
                        val len = sBox.end - sBox.contentStart
                        if (len >= 8) {
                            val entryCount = readUInt32(data, sBox.contentStart + 4)
                                .coerceAtMost(MAX_FPS_SAMPLES.toLong()).toInt()
                            var off = sBox.contentStart + 8
                            var totalSamples = 0L
                            var totalTicks = 0L
                            var i = 0
                            while (i < entryCount && off + 8 <= sBox.end) {
                                val count = readUInt32(data, off)
                                val delta = readUInt32(data, off + 4)
                                if (count > 0L && delta > 0L) {
                                    totalSamples += count
                                    totalTicks += count * delta
                                }
                                off += 8
                                i++
                            }
                            if (totalSamples > 0L && totalTicks > 0L) {
                                val avgDelta = totalTicks.toDouble() / totalSamples.toDouble()
                                val fps = (timescale.toDouble() / avgDelta).toFloat()
                                if (fps in MIN_VALID_FPS..MAX_VALID_FPS) return fps
                            }
                        }
                    }
                    if (sBox.end <= sPos) break
                    sPos = sBox.end
                }
            }
            if (box.end <= pos) break
            pos = box.end
        }
        return 0f
    }

    private fun parseSidx(
        data: ByteArray,
        sidxEndOffset: Long,
        videoTrackId: Int,
        outTimes: GrowableLongList,
        outOffsets: GrowableLongList
    ): Long {
        if (data.size < 20) return 0L
        val version = data[0].toInt() and 0xFF
        val referenceId = readUInt32(data, 4).toInt()
        if (referenceId != videoTrackId) return 0L
        val timescale = readUInt32(data, 8)
        if (timescale <= 0L) return 0L

        var off = 12
        val earliestPresentationTime: Long
        val firstOffset: Long
        if (version == 0) {
            if (off + 8 > data.size) return 0L
            earliestPresentationTime = readUInt32(data, off)
            firstOffset = readUInt32(data, off + 4)
            off += 8
        } else {
            if (off + 16 > data.size) return 0L
            earliestPresentationTime = readInt64(data, off).coerceAtLeast(0L)
            firstOffset = readInt64(data, off + 8).coerceAtLeast(0L)
            off += 16
        }
        if (off + 4 > data.size) return 0L
        val refCount = readUInt16(data, off + 2)
        off += 4

        var curTimeTicks = earliestPresentationTime
        var curByteOffset = sidxEndOffset + firstOffset
        var i = 0
        while (i < refCount && off + 12 <= data.size) {
            val word0 = readUInt32(data, off)
            val refType = (word0 ushr 31) and 1L
            val refSize = word0 and 0x7FFF_FFFFL
            val subsegDuration = readUInt32(data, off + 4)
            off += 12
            if (refType == 0L) {
                outTimes.add(scaleToUs(curTimeTicks, timescale))
                outOffsets.add(curByteOffset)
                curTimeTicks += subsegDuration
                curByteOffset += refSize
            }
            i++
        }
        return scaleToUs(curTimeTicks, timescale)
    }

    private data class FragmentInfo(
        val startTicks: Long,
        val durationTicks: Long
    )

    private fun parseMoofForVideoTrack(
        data: ByteArray,
        videoTrackId: Int,
        defaultTrexDuration: Long,
        runningVideoTicks: Long,
        sampleDurationsOut: GrowableLongList,
        maxFpsSamples: Int
    ): FragmentInfo? {
        var matched = false
        var tfdtTicks: Long? = null
        var totalDurTicks = 0L

        var pos = 0
        while (pos + 8 <= data.size) {
            val box = readMemBox(data, pos, data.size) ?: break
            if (box.type == BOX_TRAF) {
                var trackId = -1
                var defaultSampleDuration = defaultTrexDuration
                var localTfdt: Long? = null
                var localDurTicks = 0L
                val pendingDurations = if (sampleDurationsOut.size < maxFpsSamples) {
                    GrowableLongList(16)
                } else {
                    null
                }

                var tPos = box.contentStart
                while (tPos + 8 <= box.end) {
                    val tBox = readMemBox(data, tPos, box.end) ?: break
                    when (tBox.type) {
                        BOX_TFHD -> {
                            val len = tBox.end - tBox.contentStart
                            if (len >= 8) {
                                val flags = readUInt32(data, tBox.contentStart) and 0x00FF_FFFFL
                                trackId = readUInt32(data, tBox.contentStart + 4).toInt()
                                var off = tBox.contentStart + 8
                                if ((flags and 0x000001L) != 0L) off += 8 // base-data-offset
                                if ((flags and 0x000002L) != 0L) off += 4 // sample-description-index
                                if ((flags and 0x000008L) != 0L && off + 4 <= tBox.end) {
                                    defaultSampleDuration = readUInt32(data, off)
                                }
                            }
                        }
                        BOX_TFDT -> {
                            val len = tBox.end - tBox.contentStart
                            if (len >= 8) {
                                val version = data[tBox.contentStart].toInt() and 0xFF
                                localTfdt = if (version == 0) {
                                    readUInt32(data, tBox.contentStart + 4)
                                } else if (len >= 12) {
                                    readInt64(data, tBox.contentStart + 4).coerceAtLeast(0L)
                                } else {
                                    null
                                }
                            }
                        }
                        BOX_TRUN -> {
                            if (trackId == videoTrackId || trackId <= 0) {
                                val len = tBox.end - tBox.contentStart
                                if (len >= 8) {
                                    val flags = readUInt32(data, tBox.contentStart) and 0x00FF_FFFFL
                                    val sampleCount = readUInt32(data, tBox.contentStart + 4).toInt()
                                        .coerceAtLeast(0)
                                    var off = tBox.contentStart + 8
                                    if ((flags and 0x000001L) != 0L) off += 4 // data-offset
                                    if ((flags and 0x000004L) != 0L) off += 4 // first-sample-flags
                                    val hasDur = (flags and 0x000100L) != 0L
                                    val hasSize = (flags and 0x000200L) != 0L
                                    val hasFlags = (flags and 0x000400L) != 0L
                                    val hasCto = (flags and 0x000800L) != 0L
                                    val entryStride =
                                        (if (hasDur) 4 else 0) +
                                            (if (hasSize) 4 else 0) +
                                            (if (hasFlags) 4 else 0) +
                                            (if (hasCto) 4 else 0)

                                    if (hasDur && entryStride > 0) {
                                        var i = 0
                                        while (i < sampleCount && off + entryStride <= tBox.end) {
                                            val dur = readUInt32(data, off)
                                            localDurTicks += dur
                                            if (pendingDurations != null &&
                                                dur > 0L &&
                                                sampleDurationsOut.size + pendingDurations.size < maxFpsSamples
                                            ) {
                                                pendingDurations.add(dur)
                                            }
                                            off += entryStride
                                            i++
                                        }
                                    } else if (defaultSampleDuration > 0L && sampleCount > 0) {
                                        localDurTicks += sampleCount.toLong() * defaultSampleDuration
                                        if (pendingDurations != null &&
                                            sampleDurationsOut.size + pendingDurations.size < maxFpsSamples
                                        ) {
                                            val take = minOf(
                                                sampleCount,
                                                maxFpsSamples - sampleDurationsOut.size - pendingDurations.size
                                            )
                                            for (k in 0 until take) {
                                                pendingDurations.add(defaultSampleDuration)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (tBox.end <= tPos) break
                    tPos = tBox.end
                }

                if (trackId == videoTrackId) {
                    matched = true
                    if (tfdtTicks == null) {
                        tfdtTicks = localTfdt
                    }
                    totalDurTicks += localDurTicks
                    if (pendingDurations != null) {
                        for (i in 0 until pendingDurations.size) {
                            if (sampleDurationsOut.size >= maxFpsSamples) break
                            sampleDurationsOut.add(pendingDurations[i])
                        }
                    }
                }
            }
            if (box.end <= pos) break
            pos = box.end
        }

        if (!matched) return null
        return FragmentInfo(
            startTicks = tfdtTicks ?: runningVideoTicks,
            durationTicks = totalDurTicks.coerceAtLeast(0L)
        )
    }

    private fun computeFpsFromSampleDurations(
        videoTimescale: Long,
        sampleDurations: GrowableLongList
    ): Float {
        if (videoTimescale <= 0L || sampleDurations.size == 0) return 0f
        val sorted = sampleDurations.toLongArray()
        Arrays.sort(sorted)
        val medianDelta = sorted[sorted.size / 2]
        if (medianDelta <= 0L) return 0f
        val fps = videoTimescale.toDouble() / medianDelta.toDouble()
        val f = fps.toFloat()
        return if (f in MIN_VALID_FPS..MAX_VALID_FPS) f else 0f
    }

    private fun buildMonotonicSeekIndex(
        times: GrowableLongList,
        offsets: GrowableLongList,
        totalDurationUs: Long
    ): Fmp4SeekIndex {
        val count = minOf(times.size, offsets.size)
        val outTimes = LongArray(count)
        val outOffsets = LongArray(count)
        var outSize = 0
        var lastTime = -1L
        for (i in 0 until count) {
            val t = times[i].coerceAtLeast(0L)
            val o = offsets[i].coerceAtLeast(0L)
            if (t > lastTime) {
                outTimes[outSize] = t
                outOffsets[outSize] = o
                lastTime = t
                outSize++
            }
        }
        return Fmp4SeekIndex(
            timesUs = if (outSize == count) outTimes else outTimes.copyOf(outSize),
            offsets = if (outSize == count) outOffsets else outOffsets.copyOf(outSize),
            totalDurationUs = totalDurationUs
        )
    }

    private fun scaleToUs(ticks: Long, timescale: Long): Long {
        if (ticks <= 0L || timescale <= 0L) return 0L
        val q = ticks / timescale
        val r = ticks % timescale
        return q * 1_000_000L + (r * 1_000_000L) / timescale
    }

    private fun scaleToMs(ticks: Long, timescale: Long): Long {
        if (ticks <= 0L || timescale <= 0L) return 0L
        val q = ticks / timescale
        val r = ticks % timescale
        return q * 1_000L + (r * 1_000L) / timescale
    }

    private fun readFullyAt(
        channel: FileChannel,
        position: Long,
        dst: ByteArray,
        offset: Int,
        length: Int
    ): Int {
        var total = 0
        val bb = ByteBuffer.wrap(dst, offset, length)
        while (total < length) {
            val n = try {
                channel.read(bb, position + total.toLong())
            } catch (_: Throwable) {
                return total
            }
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun readUInt16(data: ByteArray, off: Int): Int {
        return ((data[off].toInt() and 0xFF) shl 8) or
            (data[off + 1].toInt() and 0xFF)
    }

    private fun readInt32(data: ByteArray, off: Int): Int {
        return ((data[off].toInt() and 0xFF) shl 24) or
            ((data[off + 1].toInt() and 0xFF) shl 16) or
            ((data[off + 2].toInt() and 0xFF) shl 8) or
            (data[off + 3].toInt() and 0xFF)
    }

    private fun readUInt32(data: ByteArray, off: Int): Long {
        return readInt32(data, off).toLong() and 0xFFFF_FFFFL
    }

    private fun readInt64(data: ByteArray, off: Int): Long {
        return ((readUInt32(data, off)) shl 32) or readUInt32(data, off + 4)
    }

    private class GrowableLongList(initialCapacity: Int = 32) {
        private var data = LongArray(initialCapacity.coerceAtLeast(8))
        var size: Int = 0
            private set

        fun add(value: Long) {
            if (size >= data.size) {
                data = data.copyOf(data.size * 2)
            }
            data[size++] = value
        }

        operator fun get(index: Int): Long = data[index]

        fun toLongArray(): LongArray = data.copyOf(size)
    }
}
