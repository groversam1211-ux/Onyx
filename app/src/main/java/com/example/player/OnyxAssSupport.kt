package com.example.player

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.NoSampleRenderer
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.ui.PlayerView
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.extractor.AssMatroskaExtractor
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import io.github.peerless2012.ass.media.widget.AssSubtitleView

internal object OnyxAssSupport {

    private const val ASS_OVERLAY_VIEW_TAG = "onyx_ass_subtitle_overlay"
    private const val ASS_HANDLER_TAG_KEY = 0x4F4E5958

    private val ASS_OVERRIDE_TAG_REGEX = Regex("\\{\\\\[^}]*\\}")
    private val HTML_STYLE_TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_SPLIT_REGEX = Regex("\\s+")
    private val ASS_VECTOR_NUMBER_REGEX = Regex("^[+-]?(?:\\d+(?:\\.\\d+)?|\\.\\d+)$")
    private val ASS_VECTOR_START_COMMANDS = setOf("m", "n")
    private val ASS_VECTOR_ALL_COMMANDS = setOf("m", "n", "l", "b", "s", "p", "c")

    fun isAssVectorDrawingLine(
        line: String,
        allowContinuationCommands: Boolean = false
    ): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        val tokens = trimmed.split(WHITESPACE_SPLIT_REGEX)
        if (tokens.isEmpty()) return false
        val firstCmd = tokens.first().lowercase()
        val validFirst = if (allowContinuationCommands) {
            firstCmd in ASS_VECTOR_ALL_COMMANDS
        } else {
            firstCmd in ASS_VECTOR_START_COMMANDS
        }
        if (!validFirst) return false

        var commandCount = 0
        var numberCount = 0
        for (token in tokens) {
            val lower = token.lowercase()
            when {
                lower in ASS_VECTOR_ALL_COMMANDS -> commandCount++
                ASS_VECTOR_NUMBER_REGEX.matches(token) -> numberCount++
                else -> return false
            }
        }
        if (commandCount == 0) return false
        return numberCount >= 2 || (allowContinuationCommands && tokens.size == 1 && firstCmd == "c")
    }

    fun sanitizeFallbackCueText(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val cleaned = rawText
            .replace(ASS_OVERRIDE_TAG_REGEX, "")
            .replace(HTML_STYLE_TAG_REGEX, "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val lines = cleaned.split('\n')
        val keptLines = ArrayList<String>(lines.size)
        var inVectorDrawingBlock = false
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    inVectorDrawingBlock = false
                    if (keptLines.isNotEmpty()) {
                        keptLines.add("")
                    }
                }
                isAssVectorDrawingLine(trimmed, allowContinuationCommands = inVectorDrawingBlock) -> {
                    inVectorDrawingBlock = true
                }
                else -> {
                    inVectorDrawingBlock = false
                    keptLines.add(trimmed)
                }
            }
        }
        while (keptLines.isNotEmpty() && keptLines.last().isEmpty()) {
            keptLines.removeAt(keptLines.lastIndex)
        }
        val joined = keptLines.joinToString("\n").trim()
        return joined.ifEmpty { null }
    }

    @OptIn(UnstableApi::class)
    fun sanitizeFallbackCueGroup(cues: List<Cue>): List<Cue> {
        if (cues.isEmpty()) return emptyList()
        val seenTexts = LinkedHashSet<String>(cues.size)
        val sanitized = ArrayList<Cue>(cues.size)
        for (cue in cues) {
            val raw = cue.text?.toString()
            if (raw.isNullOrBlank()) {
                if (cue.bitmap != null) {
                    sanitized.add(cue)
                }
                continue
            }
            val cleanText = sanitizeFallbackCueText(raw) ?: continue
            if (!seenTexts.add(cleanText)) continue
            sanitized.add(
                cue.buildUpon()
                    .setText(cleanText)
                    .build()
            )
        }
        return sanitized
    }

    fun formatSanitizedFallbackCuesText(cues: List<Cue>): String? {
        if (cues.isEmpty()) return null
        val seenTexts = LinkedHashSet<String>(cues.size)
        for (cue in cues) {
            val cleanText = sanitizeFallbackCueText(cue.text?.toString()) ?: continue
            seenTexts.add(cleanText)
        }
        if (seenTexts.isEmpty()) return null
        return seenTexts.joinToString("\n")
    }

    fun isAssSubtitleFormat(format: Format?): Boolean {
        if (format == null) return false
        return format.sampleMimeType == MimeTypes.TEXT_SSA ||
            format.codecs == MimeTypes.TEXT_SSA
    }

    fun hasSelectedAssSubtitleTrack(tracks: Tracks?): Boolean {
        if (tracks == null) return false
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_TEXT) continue
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i) && isAssSubtitleFormat(group.getTrackFormat(i))) {
                    return true
                }
            }
        }
        return false
    }

    fun computeEffectiveAssTimeUs(
        mediaTimeUs: Long,
        syncOffsetMs: Long,
        speedMultiplier: Float
    ): Long {
        val safeMediaUs = mediaTimeUs.coerceAtLeast(0L)
        val clampedSpeed = speedMultiplier.coerceIn(0.5f, 2.0f).toDouble()
        val shiftedUs = safeMediaUs - (syncOffsetMs * 1_000L)
        return (shiftedUs * clampedSpeed).toLong().coerceAtLeast(0L)
    }

    fun pushImmediateAssVideoTime(
        assHandler: AssHandler?,
        timeUs: Long
    ) {
        if (assHandler == null) return
        assHandler.videoTime = timeUs
        assHandler.videoTimeCallback?.invoke(timeUs)
    }

    @OptIn(UnstableApi::class)
    fun syncAssOverlayInPlayerView(
        playerView: PlayerView?,
        assHandler: AssHandler?,
        visible: Boolean,
        forceRebind: Boolean = false
    ) {
        val container = playerView
            ?.findViewById<ViewGroup>(androidx.media3.ui.R.id.exo_content_frame)
            ?: return
        val existing = findAssOverlayView(container)

        if (assHandler == null) {
            if (existing != null) {
                container.removeView(existing)
            }
            return
        }

        val boundHandler = existing?.getTag(ASS_HANDLER_TAG_KEY) as? AssHandler
        val needsRebind = existing == null ||
            boundHandler !== assHandler ||
            forceRebind ||
            (visible && assHandler.videoTimeCallback == null)

        val targetView: AssSubtitleView = if (needsRebind) {
            if (existing != null) {
                container.removeView(existing)
            }
            AssSubtitleView(container.context, assHandler).apply {
                tag = ASS_OVERLAY_VIEW_TAG
                setTag(ASS_HANDLER_TAG_KEY, assHandler)
                isClickable = false
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }.also { created ->
                container.addView(created)
            }
        } else {
            existing!!
        }

        val desiredVisibility = if (visible) View.VISIBLE else View.GONE
        if (targetView.visibility != desiredVisibility) {
            targetView.visibility = desiredVisibility
        }
    }

    @OptIn(UnstableApi::class)
    fun removeAssOverlayFromPlayerView(playerView: PlayerView?) {
        val container = playerView
            ?.findViewById<ViewGroup>(androidx.media3.ui.R.id.exo_content_frame)
            ?: return
        findAssOverlayView(container)?.let { container.removeView(it) }
    }

    private fun findAssOverlayView(container: ViewGroup): AssSubtitleView? {
        for (i in container.childCount - 1 downTo 0) {
            val child = container.getChildAt(i)
            if (child is AssSubtitleView || child.tag == ASS_OVERLAY_VIEW_TAG) {
                return child as? AssSubtitleView
            }
        }
        return null
    }
}

/**
 * Custom NoSampleRenderer driving libass via [AssHandler] while honoring ExoPlayer's stream
 * offset, Onyx's subtitle sync delay, subtitle speed multiplier, enable/disable state, and
 * active scrubbing suppression.
 */
@OptIn(UnstableApi::class)
internal class OnyxAssRenderer(
    private val assHandler: AssHandler,
    private val shouldRenderAss: () -> Boolean,
    private val getSyncOffsetMs: () -> Long,
    private val getSpeedMultiplier: () -> Float
) : NoSampleRenderer() {

    private var streamOffsetUs: Long = DEFAULT_RENDERER_OFFSET_US

    override fun getName(): String = "OnyxAssRenderer"

    override fun onRendererOffsetChanged(rendererOffsetUs: Long) {
        streamOffsetUs = rendererOffsetUs
    }

    override fun onPositionReset(positionUs: Long, joining: Boolean, resetPosition: Boolean) {
        val targetUs = if (shouldRenderAss()) {
            OnyxAssSupport.computeEffectiveAssTimeUs(
                mediaTimeUs = positionUs.coerceAtLeast(0L),
                syncOffsetMs = getSyncOffsetMs(),
                speedMultiplier = getSpeedMultiplier()
            )
        } else {
            -1L
        }
        OnyxAssSupport.pushImmediateAssVideoTime(assHandler, targetUs)
    }

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        val targetUs = if (shouldRenderAss()) {
            val mediaTimeUs = (positionUs - streamOffsetUs).coerceAtLeast(0L)
            OnyxAssSupport.computeEffectiveAssTimeUs(
                mediaTimeUs = mediaTimeUs,
                syncOffsetMs = getSyncOffsetMs(),
                speedMultiplier = getSpeedMultiplier()
            )
        } else {
            -1L
        }
        assHandler.videoTime = targetUs
    }

    private companion object {
        const val DEFAULT_RENDERER_OFFSET_US = 1_000_000_000_000L
    }
}

/**
 * Wraps an [ExtractorsFactory] (such as DefaultExtractorsFactory) to substitute Media3's
 * MatroskaExtractor with libass-backed [AssMatroskaExtractor], preserving MKV seek flags
 * (e.g. FLAG_DISABLE_SEEK_FOR_CUES) and embedded font attachment extraction while delegating
 * SRT/VTT/PGS and all other containers untouched.
 */
@OptIn(UnstableApi::class)
internal class OnyxAssExtractorsFactory(
    private val delegate: ExtractorsFactory,
    assSubtitleParserFactory: AssSubtitleParserFactory,
    private val assHandler: AssHandler,
    private val matroskaFlags: Int
) : ExtractorsFactory {

    @Volatile
    private var currentSubtitleParserFactory: SubtitleParser.Factory = assSubtitleParserFactory

    init {
        delegate.setSubtitleParserFactory(assSubtitleParserFactory)
        @Suppress("DEPRECATION")
        delegate.experimentalSetTextTrackTranscodingEnabled(true)
    }

    override fun createExtractors(): Array<Extractor> {
        return replaceMatroskaExtractors(delegate.createExtractors())
    }

    override fun createExtractors(
        uri: android.net.Uri,
        responseHeaders: Map<String, List<String>>
    ): Array<Extractor> {
        return replaceMatroskaExtractors(delegate.createExtractors(uri, responseHeaders))
    }

    override fun setSubtitleParserFactory(
        subtitleParserFactory: SubtitleParser.Factory
    ): ExtractorsFactory {
        currentSubtitleParserFactory = subtitleParserFactory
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

    private fun replaceMatroskaExtractors(extractors: Array<Extractor>): Array<Extractor> {
        for (i in extractors.indices) {
            if (extractors[i] is MatroskaExtractor && extractors[i] !is AssMatroskaExtractor) {
                extractors[i] = AssMatroskaExtractor(
                    currentSubtitleParserFactory,
                    assHandler,
                    matroskaFlags
                )
            }
        }
        return extractors
    }
}
