package com.example.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale

private const val MAX_SUBTITLE_BYTES = 15 * 1024 * 1024 // 15 MB safety cap
private const val MAX_CACHED_UTF8_SUBTITLE_FILES = 20

internal data class DecodedSubtitleResult(
    val text: String,
    val detectedCharsetName: String,
    val needsNormalization: Boolean
)

/**
 * Pure encoding detector & decoder for external .srt / .vtt / .ass / .ssa subtitle files:
 * 1. BOM detection: UTF-8 BOM (EF BB BF), UTF-16LE (FF FE), UTF-16BE (FE FF).
 * 2. Strict UTF-8 validation (fast path with zero temp-file overhead when already UTF-8).
 * 3. Safe Windows-1252 fallback for legacy non-UTF-8 subtitle files.
 */
internal fun decodeSubtitleBytes(bytes: ByteArray): DecodedSubtitleResult {
    if (bytes.isEmpty()) {
        return DecodedSubtitleResult(
            text = "",
            detectedCharsetName = "UTF-8",
            needsNormalization = false
        )
    }

    // 1. Check BOM headers first
    if (bytes.size >= 3 &&
        bytes[0] == 0xEF.toByte() &&
        bytes[1] == 0xBB.toByte() &&
        bytes[2] == 0xBF.toByte()
    ) {
        val text = String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        return DecodedSubtitleResult(
            text = text,
            detectedCharsetName = "UTF-8-BOM",
            needsNormalization = false
        )
    }
    if (bytes.size >= 2 &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xFE.toByte()
    ) {
        val text = String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        return DecodedSubtitleResult(
            text = text,
            detectedCharsetName = "UTF-16LE",
            needsNormalization = true
        )
    }
    if (bytes.size >= 2 &&
        bytes[0] == 0xFE.toByte() &&
        bytes[1] == 0xFF.toByte()
    ) {
        val text = String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        return DecodedSubtitleResult(
            text = text,
            detectedCharsetName = "UTF-16BE",
            needsNormalization = true
        )
    }

    // 2. Strict UTF-8 validation (zero false positives on Latin-1 / Windows-1252 high bytes)
    val strictUtf8 = try {
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    if (strictUtf8 != null) {
        return DecodedSubtitleResult(
            text = strictUtf8,
            detectedCharsetName = "UTF-8",
            needsNormalization = false
        )
    }

    // 3. Fallback: legacy Windows-1252 (maps all 0x00..0xFF Western/Latin-1 bytes cleanly without throwing)
    val cp1252 = runCatching { Charset.forName("windows-1252") }
        .getOrElse { StandardCharsets.ISO_8859_1 }
    val decoded = String(bytes, cp1252)
    return DecodedSubtitleResult(
        text = decoded,
        detectedCharsetName = cp1252.name(),
        needsNormalization = true
    )
}

private fun resolveSubtitleExtension(context: Context, sourceUri: Uri): String {
    var displayName: String? = null
    if (sourceUri.scheme.equals("content", ignoreCase = true)) {
        try {
            context.contentResolver.query(
                sourceUri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx)
                }
            }
        } catch (_: Exception) {
        }
    }
    val candidate = (displayName ?: sourceUri.lastPathSegment ?: sourceUri.toString())
        .substringAfterLast('/')
        .substringBefore('?')
        .lowercase(Locale.US)
    return when {
        candidate.endsWith(".vtt") -> "vtt"
        candidate.endsWith(".ass") -> "ass"
        candidate.endsWith(".ssa") -> "ssa"
        else -> "srt"
    }
}

private fun readSubtitleBytesCapped(context: Context, sourceUri: Uri): ByteArray? {
    val stream = try {
        if (sourceUri.scheme.equals("file", ignoreCase = true)) {
            val path = sourceUri.path ?: return null
            val file = File(path)
            if (!file.exists() || !file.canRead() || file.length() > MAX_SUBTITLE_BYTES) return null
            FileInputStream(file)
        } else {
            context.contentResolver.openInputStream(sourceUri) ?: return null
        }
    } catch (_: Exception) {
        return null
    }

    return try {
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_SUBTITLE_BYTES) return null
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Normalizes non-UTF-8 external subtitles (UTF-16LE, UTF-16BE, Windows-1252) into a cached UTF-8 file
 * strictly on Dispatchers.IO. Already-valid UTF-8 files return [sourceUri] directly with zero temp-file overhead.
 */
suspend fun normalizeSubtitleToUtf8Uri(context: Context, sourceUri: Uri): Uri = withContext(Dispatchers.IO) {
    val rawBytes = readSubtitleBytesCapped(context, sourceUri) ?: return@withContext sourceUri
    val decoded = decodeSubtitleBytes(rawBytes)
    if (!decoded.needsNormalization) {
        return@withContext sourceUri
    }

    return@withContext try {
        val ext = resolveSubtitleExtension(context, sourceUri)
        val cacheFolder = File(context.cacheDir, "subtitles_utf8").apply { mkdirs() }
        val existingFiles = cacheFolder.listFiles()?.filter { it.isFile }.orEmpty()
        if (existingFiles.size >= MAX_CACHED_UTF8_SUBTITLE_FILES) {
            existingFiles
                .sortedBy { it.lastModified() }
                .take(existingFiles.size - MAX_CACHED_UTF8_SUBTITLE_FILES + 1)
                .forEach { runCatching { it.delete() } }
        }
        val targetFile = File(cacheFolder, "sub_${sourceUri.toString().hashCode()}.$ext")
        targetFile.writeText(decoded.text, StandardCharsets.UTF_8)
        Uri.fromFile(targetFile)
    } catch (_: Exception) {
        sourceUri
    }
}
