package com.example.player

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.NoSampleRenderer
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SimpleSubtitleDecoder
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleDecoder
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.ui.PlayerView
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.extractor.AssMatroskaExtractor
import io.github.peerless2012.ass.media.parser.AssNoOpSubtitleParser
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
        val firstCmd = tokens.first().lowercase(java.util.Locale.ROOT)
        val validFirst = if (allowContinuationCommands) {
            firstCmd in ASS_VECTOR_ALL_COMMANDS
        } else {
            firstCmd in ASS_VECTOR_START_COMMANDS
        }
        if (!validFirst) return false

        var commandCount = 0
        var numberCount = 0
        for (token in tokens) {
            val lower = token.lowercase(java.util.Locale.ROOT)
            when {
                lower in ASS_VECTOR_ALL_COMMANDS -> commandCount++
                ASS_VECTOR_NUMBER_REGEX.matches(token) -> numberCount++
                else -> return false
            }
        }
        if (commandCount == 0) return false
        return numberCount >= 2 || (allowContinuationCommands && tokens.size == 1 && firstCmd == "c")
    }

    private val NON_STYLE_HTML_TAG_REGEX = Regex("<(?!/?(?:i|b|u)\\b)[^>]+>", RegexOption.IGNORE_CASE)
    private val SAFE_STYLE_TAG_REGEX = Regex("<(/?)(i|b|u)>", RegexOption.IGNORE_CASE)
    private val ASS_LINE_BREAK_REGEX = Regex("\\\\[Nn]")
    private val ASS_HARD_SPACE_REGEX = Regex("\\\\h")
    private val ASS_SUBTITLE_MIMES = setOf(
        MimeTypes.TEXT_SSA.lowercase(java.util.Locale.ROOT),
        "text/x-ass",
        "application/x-ssa"
    )
    private val BITMAP_SUBTITLE_MIMES = setOf(
        MimeTypes.APPLICATION_PGS.lowercase(java.util.Locale.ROOT),
        MimeTypes.APPLICATION_VOBSUB.lowercase(java.util.Locale.ROOT),
        MimeTypes.APPLICATION_DVBSUBS.lowercase(java.util.Locale.ROOT)
    )

    fun sanitizeFallbackCueText(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val cleaned = rawText
            .replace(ASS_OVERRIDE_TAG_REGEX, "")
            .replace(ASS_LINE_BREAK_REGEX, "\n")
            .replace(ASS_HARD_SPACE_REGEX, " ")
            .replace(HTML_STYLE_TAG_REGEX, "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        return filterVectorDrawingLines(cleaned)
    }

    /**
     * Sanitizes SRT/VTT/ASS cue text for Onyx's custom Compose renderer while preserving
     * ONLY safe inline emphasis tags (<i>, <b>, <u>) and Media3 Spanned italic/bold/underline
     * spans. Inline color/font/size tags (<font>, <c>, ASS override blocks) and vector drawing
     * lines are strictly stripped so Onyx's custom color, font size, font family, and pill
     * background always take precedence.
     */
    fun sanitizeFallbackCueMarkup(rawText: CharSequence?): String? {
        if (rawText.isNullOrBlank()) return null
        val withInlineTags = if (rawText is Spanned) {
            convertSpansToSafeMarkup(rawText)
        } else {
            rawText.toString()
        }
        val cleaned = withInlineTags
            .replace(ASS_OVERRIDE_TAG_REGEX, "")
            .replace(ASS_LINE_BREAK_REGEX, "\n")
            .replace(ASS_HARD_SPACE_REGEX, " ")
            .replace(NON_STYLE_HTML_TAG_REGEX, "")
            .replace(SAFE_STYLE_TAG_REGEX) { match ->
                "<${match.groupValues[1]}${match.groupValues[2].lowercase(java.util.Locale.ROOT)}>"
            }
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        return filterVectorDrawingLines(cleaned, stripTagsWhenCheckingVectors = true)
    }

    fun stripSubtitleMarkupTags(markup: String?): String? {
        if (markup.isNullOrBlank()) return null
        val stripped = markup.replace(HTML_STYLE_TAG_REGEX, "").trim()
        return stripped.ifEmpty { null }
    }

    private fun convertSpansToSafeMarkup(spanned: Spanned): String {
        val len = spanned.length
        if (len == 0) return ""
        val opensAt = arrayOfNulls<ArrayList<String>>(len + 1)
        val closesAt = arrayOfNulls<ArrayList<String>>(len + 1)

        fun addRange(tag: String, start: Int, end: Int) {
            val s = start.coerceIn(0, len)
            val e = end.coerceIn(0, len)
            if (e <= s) return
            (opensAt[s] ?: ArrayList<String>(2).also { opensAt[s] = it }).add("<$tag>")
            (closesAt[e] ?: ArrayList<String>(2).also { closesAt[e] = it }).add(0, "</$tag>")
        }

        val styleSpans = spanned.getSpans(0, len, StyleSpan::class.java)
        for (span in styleSpans) {
            val start = spanned.getSpanStart(span)
            val end = spanned.getSpanEnd(span)
            when (span.style) {
                Typeface.ITALIC -> addRange("i", start, end)
                Typeface.BOLD -> addRange("b", start, end)
                Typeface.BOLD_ITALIC -> {
                    addRange("b", start, end)
                    addRange("i", start, end)
                }
            }
        }
        val underlineSpans = spanned.getSpans(0, len, UnderlineSpan::class.java)
        for (span in underlineSpans) {
            addRange("u", spanned.getSpanStart(span), spanned.getSpanEnd(span))
        }

        val sb = StringBuilder(len + 16)
        for (i in 0..len) {
            closesAt[i]?.forEach { sb.append(it) }
            opensAt[i]?.forEach { sb.append(it) }
            if (i < len) {
                sb.append(spanned[i])
            }
        }
        return sb.toString()
    }

    private fun filterVectorDrawingLines(
        cleaned: String,
        stripTagsWhenCheckingVectors: Boolean = false
    ): String? {
        val lines = cleaned.split('\n')
        val keptLines = ArrayList<String>(lines.size)
        var inVectorDrawingBlock = false
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            val plainCheck = if (stripTagsWhenCheckingVectors) {
                trimmed.replace(HTML_STYLE_TAG_REGEX, "").trim()
            } else {
                trimmed
            }
            when {
                plainCheck.isEmpty() -> {
                    inVectorDrawingBlock = false
                    if (keptLines.isNotEmpty()) {
                        keptLines.add("")
                    }
                }
                isAssVectorDrawingLine(plainCheck, allowContinuationCommands = inVectorDrawingBlock) -> {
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

    fun formatSanitizedFallbackCuesMarkup(cues: List<Cue>): String? {
        if (cues.isEmpty()) return null
        val seenPlain = LinkedHashSet<String>(cues.size)
        val markupLines = ArrayList<String>(cues.size)
        for (cue in cues) {
            val cleanMarkup = sanitizeFallbackCueMarkup(cue.text) ?: continue
            val plainKey = stripSubtitleMarkupTags(cleanMarkup) ?: continue
            if (!seenPlain.add(plainKey)) continue
            markupLines.add(cleanMarkup)
        }
        if (markupLines.isEmpty()) return null
        return markupLines.joinToString("\n")
    }

    private val SUBRIP_TOKEN_REGEX = Regex("""\b(?:subrip|srt)\b""")
    private val ASS_TOKEN_REGEX = Regex("""\b(?:ssa|ass)\b""")
    private val VTT_TOKEN_REGEX = Regex("""\b(?:webvtt|vtt)\b""")
    private val TTML_TOKEN_REGEX = Regex("""\b(?:ttml|dfxp)\b""")
    private val TX3G_TOKEN_REGEX = Regex("""\b(?:tx3g|mov_text)\b""")
    private val PGS_TOKEN_REGEX = Regex("""\b(?:pgs|hdmv_pgs_subtitle)\b""")
    private val VOBSUB_TOKEN_REGEX = Regex("""\b(?:vobsub|dvd_subtitle)\b""")
    private val DVBSUB_TOKEN_REGEX = Regex("""\b(?:dvbsubs|dvb_subtitle|dvb)\b""")
    private val CEA608_TOKEN_REGEX = Regex("""\b(?:cea[-_]?608|eia[-_]?608)\b""")
    private val CEA708_TOKEN_REGEX = Regex("""\b(?:cea[-_]?708|eia[-_]?708)\b""")

    private fun normalizeKnownSubtitleMime(raw: String?): String? {
        val lower = raw?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf { it.isNotEmpty() }
            ?: return null
        if (lower == MimeTypes.APPLICATION_MEDIA3_CUES.lowercase(java.util.Locale.ROOT)) {
            return null
        }
        return when {
            lower == MimeTypes.APPLICATION_SUBRIP.lowercase(java.util.Locale.ROOT) ||
                lower == "text/srt" -> MimeTypes.APPLICATION_SUBRIP
            lower in ASS_SUBTITLE_MIMES || lower == "application/x-ass" -> MimeTypes.TEXT_SSA
            lower == MimeTypes.TEXT_VTT.lowercase(java.util.Locale.ROOT) -> MimeTypes.TEXT_VTT
            lower == MimeTypes.APPLICATION_TTML.lowercase(java.util.Locale.ROOT) ||
                lower == "text/ttml" -> MimeTypes.APPLICATION_TTML
            lower == MimeTypes.APPLICATION_TX3G.lowercase(java.util.Locale.ROOT) -> MimeTypes.APPLICATION_TX3G
            lower == MimeTypes.APPLICATION_PGS.lowercase(java.util.Locale.ROOT) -> MimeTypes.APPLICATION_PGS
            lower == MimeTypes.APPLICATION_VOBSUB.lowercase(java.util.Locale.ROOT) -> MimeTypes.APPLICATION_VOBSUB
            lower == MimeTypes.APPLICATION_DVBSUBS.lowercase(java.util.Locale.ROOT) -> MimeTypes.APPLICATION_DVBSUBS
            lower == MimeTypes.APPLICATION_CEA608.lowercase(java.util.Locale.ROOT) ||
                lower == "application/x-cea-608" -> MimeTypes.APPLICATION_CEA608
            lower == MimeTypes.APPLICATION_CEA708.lowercase(java.util.Locale.ROOT) ||
                lower == "application/x-cea-708" -> MimeTypes.APPLICATION_CEA708
            SUBRIP_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_SUBRIP
            ASS_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.TEXT_SSA
            VTT_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.TEXT_VTT
            TTML_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_TTML
            TX3G_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_TX3G
            PGS_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_PGS
            VOBSUB_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_VOBSUB
            DVBSUB_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_DVBSUBS
            CEA608_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_CEA608
            CEA708_TOKEN_REGEX.containsMatchIn(lower) -> MimeTypes.APPLICATION_CEA708
            else -> null
        }
    }

    /**
     * Resolves the true subtitle MIME type from a Media3 [Format], unwrapping
     * [MimeTypes.APPLICATION_MEDIA3_CUES] via [Format.codecs] (and [Format.containerMimeType]
     * if needed) so UI labels, format badges, and ASS/bitmap routing remain accurate when
     * Media3 subtitle transcoding is enabled.
     */
    fun resolveEffectiveSubtitleMimeType(format: Format?): String? {
        if (format == null) return null
        return resolveEffectiveSubtitleMimeType(
            sampleMimeType = format.sampleMimeType,
            codecs = format.codecs,
            containerMimeType = format.containerMimeType
        )
    }

    fun resolveEffectiveSubtitleMimeType(
        sampleMimeType: String?,
        codecs: String? = null,
        containerMimeType: String? = null
    ): String? {
        val sampleLower = sampleMimeType?.trim()?.lowercase(java.util.Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
        val isMedia3Cues = sampleLower == MimeTypes.APPLICATION_MEDIA3_CUES.lowercase(java.util.Locale.ROOT)
        if (sampleLower != null && !isMedia3Cues) {
            return normalizeKnownSubtitleMime(sampleLower) ?: sampleLower
        }
        return normalizeKnownSubtitleMime(codecs)
            ?: normalizeKnownSubtitleMime(containerMimeType)
    }

    fun resolveSubtitleMimeFromFileName(fileName: String?): String? {
        val ext = fileName?.substringAfterLast('.', "")
            ?.trim()
            ?.lowercase(java.util.Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return when (ext) {
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "vtt" -> MimeTypes.TEXT_VTT
            "ttml", "dfxp" -> MimeTypes.APPLICATION_TTML
            "sup" -> MimeTypes.APPLICATION_PGS
            "sub", "idx" -> MimeTypes.APPLICATION_VOBSUB
            else -> null
        }
    }

    fun isAssSubtitleMime(mime: String?): Boolean {
        val normalized = normalizeKnownSubtitleMime(mime) ?: mime?.trim()?.lowercase(java.util.Locale.ROOT) ?: return false
        return normalized in ASS_SUBTITLE_MIMES
    }

    fun isBitmapSubtitleMime(mime: String?): Boolean {
        val normalized = normalizeKnownSubtitleMime(mime) ?: mime?.trim()?.lowercase(java.util.Locale.ROOT) ?: return false
        return normalized in BITMAP_SUBTITLE_MIMES
    }

    fun isAssSubtitleFormat(format: Format?): Boolean {
        if (format == null) return false
        val effectiveMime = resolveEffectiveSubtitleMimeType(format) ?: return false
        if (effectiveMime == MimeTypes.APPLICATION_SUBRIP ||
            effectiveMime == MimeTypes.TEXT_VTT ||
            isBitmapSubtitleMime(effectiveMime)
        ) {
            return false
        }
        return isAssSubtitleMime(effectiveMime)
    }

    fun isBitmapSubtitleFormat(format: Format?): Boolean {
        if (format == null) return false
        return isBitmapSubtitleMime(resolveEffectiveSubtitleMimeType(format))
    }

    /**
     * Formats a clean, human-readable subtitle subheading for the player drawer.
     * Never exposes raw `MEDIA3-CUES` or raw MIME type strings.
     */
    fun formatSubtitleFormatLabel(
        mimeType: String?,
        fallbackCodecInfo: String? = null,
        isExternal: Boolean = false,
        fileName: String? = null
    ): String {
        val resolvedMime = resolveEffectiveSubtitleMimeType(mimeType)
            ?: resolveSubtitleMimeFromFileName(fileName)
            ?: normalizeKnownSubtitleMime(fallbackCodecInfo)
        val baseLabel = when (resolvedMime) {
            MimeTypes.APPLICATION_SUBRIP -> "SRT"
            MimeTypes.TEXT_SSA -> "ASS / SSA"
            MimeTypes.TEXT_VTT -> "WebVTT"
            MimeTypes.APPLICATION_TTML -> "TTML"
            MimeTypes.APPLICATION_TX3G -> "TX3G"
            MimeTypes.APPLICATION_PGS -> "PGS · Image"
            MimeTypes.APPLICATION_VOBSUB -> "VobSub · Image"
            MimeTypes.APPLICATION_DVBSUBS -> "DVB · Image"
            MimeTypes.APPLICATION_CEA608,
            MimeTypes.APPLICATION_CEA708 -> "CC"
            else -> null
        }
        return if (isExternal) {
            if (baseLabel != null) "External · $baseLabel" else "External Subtitle"
        } else {
            baseLabel ?: "Embedded"
        }
    }

    fun formatSubtitleBadge(mimeType: String?, fallbackCodecInfo: String = ""): String {
        val resolvedMime = resolveEffectiveSubtitleMimeType(mimeType)
            ?: normalizeKnownSubtitleMime(fallbackCodecInfo)
        return when (resolvedMime) {
            MimeTypes.TEXT_SSA -> "ASS"
            MimeTypes.APPLICATION_SUBRIP -> "SRT"
            MimeTypes.TEXT_VTT -> "VTT"
            MimeTypes.APPLICATION_PGS -> "PGS"
            MimeTypes.APPLICATION_VOBSUB -> "VOBSUB"
            MimeTypes.APPLICATION_DVBSUBS -> "DVB"
            MimeTypes.APPLICATION_TTML -> "TTML"
            MimeTypes.APPLICATION_TX3G -> "TX3G"
            MimeTypes.APPLICATION_CEA608,
            MimeTypes.APPLICATION_CEA708 -> "CC"
            else -> "TEXT"
        }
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
    private val matroskaFlags: Int,
    private val isScrubbingActive: () -> Boolean = { false }
) : ExtractorsFactory {

    @Volatile
    private var currentSubtitleParserFactory: SubtitleParser.Factory = assSubtitleParserFactory

    init {
        delegate.setSubtitleParserFactory(assSubtitleParserFactory)
        @Suppress("DEPRECATION")
        delegate.experimentalSetTextTrackTranscodingEnabled(false)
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
        val rawFlags = matroskaFlags or MatroskaExtractor.FLAG_EMIT_RAW_SUBTITLE_DATA
        for (i in extractors.indices) {
            if (extractors[i] is MatroskaExtractor && extractors[i] !is AssMatroskaExtractor) {
                val parserFactory = currentSubtitleParserFactory
                val inner = AssMatroskaExtractor(
                    parserFactory,
                    assHandler,
                    rawFlags
                )
                extractors[i] = OnyxRawAssMatroskaExtractor(
                    delegate = inner,
                    subtitleParserFactory = parserFactory,
                    isScrubbingActive = isScrubbingActive
                )
            }
        }
        return extractors
    }
}

/**
 * Forwarding wrapper around [AssMatroskaExtractor] for raw-subtitle extraction mode
 * (`FLAG_EMIT_RAW_SUBTITLE_DATA`). Ensures `AssHandler.createTrack(format)` is still triggered
 * once per embedded MKV ASS/SSA track (via [SubtitleParser.Factory.create]) even though Media3's
 * `SubtitleTranscodingExtractorOutput` is bypassed (fixing androidx/media#2667), so PGS/VobSub/
 * SRT/VTT tracks are never decoded on the extraction thread during open or seek.
 *
 * Also suppresses downstream text/ASS packet buffering and dispatch while [isScrubbingActive] is
 * true so rapid scrubbing over 4K 10-bit HEVC MKVs never wastes work queueing subtitle samples.
 */
@OptIn(UnstableApi::class)
private class OnyxRawAssMatroskaExtractor(
    private val delegate: AssMatroskaExtractor,
    private val subtitleParserFactory: SubtitleParser.Factory,
    private val isScrubbingActive: () -> Boolean
) : Extractor by delegate {

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput {
                val raw = output.track(id, type)
                if (type != C.TRACK_TYPE_TEXT) return raw
                return object : TrackOutput by raw {
                    private var createdAssTrack = false
                    private var scrubDiscardBuffer: ByteArray? = null

                    override fun format(format: Format) {
                        if (!createdAssTrack &&
                            (format.sampleMimeType == MimeTypes.TEXT_SSA ||
                                format.codecs == MimeTypes.TEXT_SSA)
                        ) {
                            createdAssTrack = true
                            runCatching { subtitleParserFactory.create(format) }
                        }
                        raw.format(format)
                    }

                    override fun sampleData(
                        input: DataReader,
                        length: Int,
                        allowEndOfInput: Boolean,
                        sampleDataPart: Int
                    ): Int {
                        if (!isScrubbingActive()) {
                            return raw.sampleData(input, length, allowEndOfInput, sampleDataPart)
                        }
                        val buf = scrubDiscardBuffer ?: ByteArray(4096).also { scrubDiscardBuffer = it }
                        val toRead = length.coerceAtMost(buf.size)
                        val bytesRead = input.read(buf, 0, toRead)
                        if (bytesRead == C.RESULT_END_OF_INPUT) {
                            if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                            throw java.io.EOFException()
                        }
                        return bytesRead
                    }

                    override fun sampleData(
                        data: ParsableByteArray,
                        length: Int,
                        sampleDataPart: Int
                    ) {
                        if (!isScrubbingActive()) {
                            raw.sampleData(data, length, sampleDataPart)
                            return
                        }
                        data.skipBytes(length)
                    }

                    override fun sampleMetadata(
                        timeUs: Long,
                        flags: Int,
                        size: Int,
                        offset: Int,
                        cryptoData: TrackOutput.CryptoData?
                    ) {
                        if (isScrubbingActive()) return
                        raw.sampleMetadata(timeUs, flags, size, offset, cryptoData)
                    }
                }
            }

            override fun endTracks() = output.endTracks()

            override fun seekMap(seekMap: SeekMap) = output.seekMap(seekMap)
        })
    }

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation
}

@OptIn(UnstableApi::class)
internal fun buildOnyxSubtitleDecoderFactory(
    assHandler: AssHandler,
    assParserFactory: AssSubtitleParserFactory?
): SubtitleDecoderFactory {
    val defaultFactory = SubtitleDecoderFactory.DEFAULT
    val resolvedAssFactory = assParserFactory ?: AssSubtitleParserFactory(assHandler)
    return object : SubtitleDecoderFactory {
        override fun supportsFormat(format: Format): Boolean = defaultFactory.supportsFormat(format)

        override fun createDecoder(format: Format): SubtitleDecoder {
            if (format.sampleMimeType == MimeTypes.TEXT_SSA) {
                return if (format.containerMimeType == MimeTypes.VIDEO_MATROSKA) {
                    // Track creation and dialogue feeding are handled directly by OnyxRawAssMatroskaExtractor
                    // + AssTrackOutput; avoid calling assHandler.createTrack() a second time here.
                    OnyxDelegatingSubtitleDecoder("AssMatroskaNoOpDecoder", AssNoOpSubtitleParser())
                } else {
                    // External .ass/.ssa or non-MKV embedded SSA: delegate to libass full parser.
                    OnyxDelegatingSubtitleDecoder("AssSubtitleDecoder", resolvedAssFactory.create(format))
                }
            }
            return defaultFactory.createDecoder(format)
        }
    }
}

@OptIn(UnstableApi::class)
private class OnyxDelegatingSubtitleDecoder(
    name: String,
    private val parser: SubtitleParser
) : SimpleSubtitleDecoder(name) {
    override fun decode(data: ByteArray, length: Int, reset: Boolean): Subtitle {
        if (reset) {
            parser.reset()
        }
        return parser.parseToLegacySubtitle(data, 0, length)
    }
}

