package com.example.player

import android.content.Context
import android.net.Uri
import com.example.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

object SubtitleParser {
    private val srtTimeRegex = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val vttShortTimeRegex = Regex(
        """(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val htmlTagRegex = Regex("""<[^>]*>""")
    private val assTagRegex = Regex("""\{[^}]*\}""")

    suspend fun parseFromUri(context: Context, uri: Uri): List<SubtitleCue> = withContext(Dispatchers.IO) {
        try {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            } ?: return@withContext emptyList()
            parseRawContent(content)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseRawContent(rawText: String): List<SubtitleCue> {
        val trimmed = rawText.trimStart('\uFEFF')
        if (trimmed.contains("[Events]", ignoreCase = true) || trimmed.contains("Dialogue:", ignoreCase = true)) {
            return parseAssOrSsa(trimmed)
        }
        return parseSrtOrVtt(trimmed)
    }

    private fun parseSrtOrVtt(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split(Regex("\n\\s*\n"))

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true)) continue

            var timeLineIndex = -1
            var startMs = 0L
            var endMs = 0L

            for (i in lines.indices) {
                val line = lines[i]
                val fullMatch = srtTimeRegex.find(line)
                if (fullMatch != null) {
                    timeLineIndex = i
                    startMs = toMillis(
                        fullMatch.groupValues[1],
                        fullMatch.groupValues[2],
                        fullMatch.groupValues[3],
                        fullMatch.groupValues[4]
                    )
                    endMs = toMillis(
                        fullMatch.groupValues[5],
                        fullMatch.groupValues[6],
                        fullMatch.groupValues[7],
                        fullMatch.groupValues[8]
                    )
                    break
                }
                val shortMatch = vttShortTimeRegex.find(line)
                if (shortMatch != null) {
                    timeLineIndex = i
                    startMs = toMillis(
                        "0",
                        shortMatch.groupValues[1],
                        shortMatch.groupValues[2],
                        shortMatch.groupValues[3]
                    )
                    endMs = toMillis(
                        "0",
                        shortMatch.groupValues[4],
                        shortMatch.groupValues[5],
                        shortMatch.groupValues[6]
                    )
                    break
                }
            }

            if (timeLineIndex >= 0 && timeLineIndex < lines.lastIndex && endMs > startMs) {
                val rawBody = lines.subList(timeLineIndex + 1, lines.size).joinToString("\n")
                val cleaned = cleanSubtitleText(rawBody)
                if (cleaned.isNotBlank()) {
                    cues.add(SubtitleCue(startTimeMs = startMs, endTimeMs = endMs, text = cleaned))
                }
            }
        }
        return cues.sortedBy { it.startTimeMs }
    }

    private fun parseAssOrSsa(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (!trimmed.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = trimmed.substringAfter("Dialogue:").trim()
            val parts = payload.split(",", limit = 10)
            if (parts.size < 10) continue
            val startMs = parseAssTimestamp(parts[1].trim())
            val endMs = parseAssTimestamp(parts[2].trim())
            val rawDialogue = parts[9].replace("\\N", "\n").replace("\\n", "\n")
            val cleaned = cleanSubtitleText(rawDialogue)
            if (endMs > startMs && cleaned.isNotBlank()) {
                cues.add(SubtitleCue(startTimeMs = startMs, endTimeMs = endMs, text = cleaned))
            }
        }
        return cues.sortedBy { it.startTimeMs }
    }

    private fun parseAssTimestamp(ts: String): Long {
        // Format: H:MM:SS.cc (centiseconds)
        val segments = ts.split(":", ".")
        if (segments.size < 4) return 0L
        val h = segments[0].toLongOrNull() ?: 0L
        val m = segments[1].toLongOrNull() ?: 0L
        val s = segments[2].toLongOrNull() ?: 0L
        val cs = segments[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return ((h * 3600L + m * 60L + s) * 1000L) + cs
    }

    private fun toMillis(hStr: String, mStr: String, sStr: String, msStr: String): Long {
        val h = hStr.toLongOrNull() ?: 0L
        val m = mStr.toLongOrNull() ?: 0L
        val s = sStr.toLongOrNull() ?: 0L
        val ms = msStr.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return ((h * 3600L + m * 60L + s) * 1000L) + ms
    }

    private fun cleanSubtitleText(raw: String): String {
        return raw
            .replace(assTagRegex, "")
            .replace(htmlTagRegex, "")
            .trim()
    }

    fun buildDefaultBuiltInCues(videoTitle: String): List<SubtitleCue> {
        // Generate rich timed cues across a 15-minute timeline so live subtitle styling, sync, and speed scaling work immediately out-of-the-box
        val lines = listOf(
            "♪ Nocturne Hybrid HW+ Cinema Engine Active ♪",
            "Now playing: $videoTitle",
            "Live 60fps Subtitle Overlay • Zero-Jitter Sync",
            "Tip: Adjust Subtitle Sync (±0.10s) or Speed Multiplier in the Subtitle Drawer.",
            "Customise Font Size, Cinema Yellow / Neon Cyan swatches, and Glass Pill styling live.",
            "Swipe right side for 200% Loudness Boost DSP • Swipe left side for Sub-Zero Night Dimmer.",
            "Hold anywhere for 2.0x Temporary Speed FF • Double-tap edges to skip.",
            "True OLED #000000 • 120Hz High-Refresh-Rate Motion Pipeline."
        )
        val cues = mutableListOf<SubtitleCue>()
        var currentStart = 500L
        for (i in 0 until 120) {
            val text = lines[i % lines.size]
            val duration = 4_200L
            cues.add(
                SubtitleCue(
                    startTimeMs = currentStart,
                    endTimeMs = currentStart + duration,
                    text = text
                )
            )
            currentStart += 5_000L
        }
        return cues
    }
}
