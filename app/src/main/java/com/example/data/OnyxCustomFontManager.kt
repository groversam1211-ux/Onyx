package com.example.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed class CustomFontImportResult {
    data class Success(
        val storedFileName: String,
        val displayName: String,
        val fontFamily: FontFamily
    ) : CustomFontImportResult()

    data class Failure(val message: String) : CustomFontImportResult()
}

/**
 * Offline, crash-safe manager for user-imported .ttf / .otf fonts via Android SAF.
 * Copies picked fonts into internal app storage (filesDir/custom_fonts/) and validates
 * with android.graphics.Typeface.createFromFile before activating.
 */
object OnyxCustomFontManager {
    private const val CUSTOM_FONTS_DIR = "custom_fonts"
    private const val MAX_FONT_BYTES = 25L * 1024L * 1024L // 25 MB safety cap
    private val cache = ConcurrentHashMap<String, FontFamily>()

    private fun getFontsDir(context: Context): File {
        val dir = File(context.filesDir, CUSTOM_FONTS_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun safeFileInDir(context: Context, fileName: String): File? {
        val cleanName = fileName.trim()
        if (cleanName.isEmpty()) return null
        val dir = getFontsDir(context)
        val candidate = File(dir, File(cleanName).name)
        val canonicalDir = runCatching { dir.canonicalPath }.getOrNull() ?: return null
        val canonicalFile = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!canonicalFile.startsWith(canonicalDir + File.separator)) return null
        return candidate
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        val raw = queried?.trim().takeIf { !it.isNullOrEmpty() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
        return raw.ifEmpty { "custom_font.ttf" }
    }

    private fun sanitizeDisplayName(rawName: String): String {
        val base = rawName.substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        return base.ifEmpty { "Custom Font" }
    }

    private fun buildSafeStorageName(ext: String): String {
        return "onyx_custom_${System.currentTimeMillis()}.$ext"
    }

    fun importFontFromUri(
        context: Context,
        uri: Uri,
        previousFileName: String = ""
    ): CustomFontImportResult {
        val rawName = queryDisplayName(context, uri)
        val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext != "ttf" && ext != "otf") {
            return CustomFontImportResult.Failure(
                "Please select a valid .ttf or .otf font file."
            )
        }

        val targetName = buildSafeStorageName(ext)
        val targetFile = safeFileInDir(context, targetName)
            ?: return CustomFontImportResult.Failure("Unable to prepare internal font storage.")

        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return CustomFontImportResult.Failure("Unable to read the selected font file.")
            var totalBytes = 0L
            input.use { stream ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FONT_BYTES) {
                            throw IllegalStateException("Font file exceeds the 25 MB size limit.")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            if (totalBytes < 128L) {
                targetFile.delete()
                return CustomFontImportResult.Failure("Selected font file appears empty or corrupt.")
            }

            // Validate typeface strictly before activating
            val typeface = Typeface.createFromFile(targetFile)
            if (typeface == null || typeface == Typeface.DEFAULT && ext != "ttf") {
                targetFile.delete()
                return CustomFontImportResult.Failure("Font file could not be loaded by Android.")
            }
            val family = FontFamily(typeface)

            // Replace old custom font copy only after the new font validates cleanly
            if (previousFileName.isNotBlank() && previousFileName != targetName) {
                deleteCustomFontFile(context, previousFileName)
            }
            cache[targetName] = family

            CustomFontImportResult.Success(
                storedFileName = targetName,
                displayName = sanitizeDisplayName(rawName),
                fontFamily = family
            )
        } catch (e: Throwable) {
            runCatching { targetFile.delete() }
            CustomFontImportResult.Failure(
                e.message?.takeIf { it.isNotBlank() && it.length < 100 }
                    ?: "Invalid or corrupted font file. Keeping your previous font."
            )
        }
    }

    fun loadCachedCustomFont(context: Context, fileName: String): FontFamily? {
        if (fileName.isBlank()) return null
        cache[fileName]?.let { return it }
        val file = safeFileInDir(context, fileName) ?: return null
        if (!file.exists() || !file.isFile || file.length() < 128L) return null
        return try {
            val typeface = Typeface.createFromFile(file) ?: return null
            val family = FontFamily(typeface)
            cache[fileName] = family
            family
        } catch (_: Throwable) {
            null
        }
    }

    fun deleteCustomFontFile(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        cache.remove(fileName)
        runCatching {
            safeFileInDir(context, fileName)?.let { file ->
                if (file.exists()) file.delete()
            }
        }
    }
}
