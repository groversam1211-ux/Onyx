package com.example.player

import android.content.Context
import android.net.Uri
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
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.text.SubtitleParser
import java.io.EOFException
import java.util.Arrays

/**
 * Lightweight [ExtractorsFactory] wrapper that repairs truncated / `mvhd.duration = 0`
 * fragmented MP4s (e.g., `Lavf60.16.100`) without touching normal MP4, MKV, TS, WebM, or AV1 files.
 *
 * - Intercepts only local `FragmentedMp4Extractor` instances (supporting both `file://` and
 *   extension-less MediaStore `content://` URIs).
 * - Leaves normal seekable fMP4s as a fast pass-through.
 * - Replaces truncated/unset `SeekMap`s with an O(log N) [Fmp4SeekMap] backed by real `moof`
 *   byte offsets, locks it against subsequent partial `sidx` overwrites, and fills missing video
 *   `Format.frameRate` when probed from the container.
 */
@OptIn(UnstableApi::class)
class SeekableFmp4ExtractorsFactory(
    context: Context,
    private val delegate: ExtractorsFactory,
    private val onFmp4MetadataResolved: ((uri: Uri, durationMs: Long, fps: Float) -> Unit)? = null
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
            val extractor = extractors[index]
            if (extractor.underlyingImplementation is FragmentedMp4Extractor) {
                SeekableFmp4ExtractorWrapper(
                    context = appContext,
                    uri = uri,
                    delegate = extractor,
                    onFmp4MetadataResolved = onFmp4MetadataResolved
                )
            } else {
                extractor
            }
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

@OptIn(UnstableApi::class)
internal class SeekableFmp4ExtractorWrapper(
    private val context: Context,
    private val uri: Uri,
    private val delegate: Extractor,
    private val onFmp4MetadataResolved: ((uri: Uri, durationMs: Long, fps: Float) -> Unit)? = null
) : Extractor {

    @Volatile
    private var probeAttempted = false

    @Volatile
    private var cachedProbe: Mp4BoxProbeResult? = null

    @Volatile
    private var repairedSeekMapEmitted = false

    @Volatile
    private var hasEmittedSeekMap = false

    @Volatile
    private var hasDeliveredMediaSample = false

    private fun getOrProbe(): Mp4BoxProbeResult? {
        if (probeAttempted) return cachedProbe
        synchronized(this) {
            if (probeAttempted) return cachedProbe
            probeAttempted = true
            cachedProbe = runCatching { OnyxMp4BoxProber.probe(context, uri) }.getOrNull()
            return cachedProbe
        }
    }

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.sniffFailureDetails

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput {
                val raw = output.track(id, type)
                if (type != C.TRACK_TYPE_VIDEO) {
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
                return object : TrackOutput {
                    override fun format(format: Format) {
                        val isVideo = format.sampleMimeType?.startsWith("video/") == true
                        if (isVideo && format.frameRate <= 0f) {
                            val probe = getOrProbe()
                            val fps = probe?.realFps ?: 0f
                            if (fps > 0f) {
                                raw.format(format.buildUpon().setFrameRate(fps).build())
                                onFmp4MetadataResolved?.invoke(uri, probe?.realDurationMs ?: 0L, fps)
                                return
                            }
                        }
                        raw.format(format)
                    }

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
                if (repairedSeekMapEmitted) {
                    // Prevent subsequent partial `sidx` updates from overwriting the full-file SeekMap
                    return
                }
                val probe = getOrProbe()
                val idx = probe?.seekIndex
                val innerDurUs = seekMap.durationUs
                val shouldRepair = probe != null &&
                    probe.needsFmp4Repair &&
                    idx != null &&
                    (innerDurUs == C.TIME_UNSET || innerDurUs <= 0L || idx.totalDurationUs > innerDurUs + REPAIR_THRESHOLD_US)

                if (shouldRepair && idx != null) {
                    repairedSeekMapEmitted = true
                    onFmp4MetadataResolved?.invoke(uri, probe!!.realDurationMs, probe.realFps)
                    output.seekMap(Fmp4SeekMap(idx))
                    return
                }
                output.seekMap(seekMap)
            }
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int =
        try {
            delegate.read(input, seekPosition)
        } catch (eof: EOFException) {
            val upstreamEof = (input as? FastBufferedExtractorInput)?.hasReachedUpstreamEof == true
            val length = input.length
            val isAtPhysicalTail = upstreamEof ||
                (length != C.LENGTH_UNSET.toLong() && input.position >= length - TAIL_EOF_WINDOW_BYTES)
            if (hasEmittedSeekMap && hasDeliveredMediaSample && isAtPhysicalTail) {
                Log.w(
                    TAG,
                    "Tail EOF at pos=${input.position}/$length; ending fMP4 stream cleanly"
                )
                Extractor.RESULT_END_OF_INPUT
            } else {
                throw eof
            }
        }

    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)

    override fun release() {
        hasEmittedSeekMap = false
        hasDeliveredMediaSample = false
        delegate.release()
    }

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation

    companion object {
        private const val TAG = "SeekableFmp4Fallback"
        private const val REPAIR_THRESHOLD_US = 5_000_000L
        private const val TAIL_EOF_WINDOW_BYTES = 4L * 1024L * 1024L
    }
}

/**
 * Immutable O(log N) [SeekMap] backed by probed fragmented-MP4 `moof` byte offsets.
 */
@OptIn(UnstableApi::class)
internal class Fmp4SeekMap(
    private val index: Fmp4SeekIndex
) : SeekMap {

    override fun isSeekable(): Boolean = index.timesUs.isNotEmpty()

    override fun getDurationUs(): Long = index.totalDurationUs

    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        val times = index.timesUs
        val offsets = index.offsets
        if (times.isEmpty()) {
            return SeekMap.SeekPoints(SeekPoint.START)
        }
        val targetUs = if (index.totalDurationUs > 0L) {
            timeUs.coerceIn(0L, index.totalDurationUs)
        } else {
            timeUs.coerceAtLeast(0L)
        }
        val pos = Arrays.binarySearch(times, targetUs)
        if (pos >= 0) {
            return SeekMap.SeekPoints(SeekPoint(times[pos], offsets[pos]))
        }
        val insertionPoint = -pos - 1
        return when {
            insertionPoint <= 0 -> SeekMap.SeekPoints(SeekPoint(times[0], offsets[0]))
            insertionPoint >= times.size -> {
                val last = times.size - 1
                SeekMap.SeekPoints(SeekPoint(times[last], offsets[last]))
            }
            else -> {
                val floor = insertionPoint - 1
                SeekMap.SeekPoints(
                    SeekPoint(times[floor], offsets[floor]),
                    SeekPoint(times[insertionPoint], offsets[insertionPoint])
                )
            }
        }
    }
}
