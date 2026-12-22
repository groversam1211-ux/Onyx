package com.example.data

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import com.example.R
import com.example.model.AppFontPreset
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleCustomization
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class SavedCustomFont(
    val fileName: String,
    val displayName: String,
    val addedAtMs: Long
)

sealed class CustomFontImportResult {
    data class Success(
        val savedFont: SavedCustomFont,
        val fontFamily: FontFamily
    ) : CustomFontImportResult() {
        val storedFileName: String get() = savedFont.fileName
        val displayName: String get() = savedFont.displayName
    }

    data class Failure(val message: String) : CustomFontImportResult()
}

/**
 * Offline, crash-safe shared custom font library stored permanently inside
 * context.filesDir/custom_fonts/.
 *
 * Every imported .ttf/.otf file is copied into private app storage so deleting or moving
 * the original file on device storage never breaks App UI or Subtitle fonts.
 * App Font and Subtitle Font preferences remain completely independent while sharing
 * this single saved library and in-memory Typeface/FontFamily caches (0 KB APK bloat).
 */
object OnyxCustomFontManager {
    private const val CUSTOM_FONTS_DIR = "custom_fonts"
    private const val MANIFEST_FILE = "library_manifest.json"
    private const val MAX_FONT_BYTES = 25L * 1024L * 1024L // 25 MB safety cap
    private const val MIN_FONT_BYTES = 128L

    private val sequenceCounter = AtomicInteger(0)
    private val manifestLock = Any()
    private val fontFamilyCache = ConcurrentHashMap<String, FontFamily>()
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()

    private val _savedFonts = MutableStateFlow<List<SavedCustomFont>>(emptyList())
    val savedFonts: StateFlow<List<SavedCustomFont>> = _savedFonts.asStateFlow()

    @Volatile
    private var libraryInitialized = false

    private fun getFontsDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, CUSTOM_FONTS_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun getManifestFile(context: Context): File = File(getFontsDir(context), MANIFEST_FILE)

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
        val seq = sequenceCounter.incrementAndGet()
        return "onyx_custom_${System.currentTimeMillis()}_$seq.$ext"
    }

    private fun isValidTypefaceFile(file: File, ext: String): Typeface? {
        if (!file.exists() || !file.isFile || file.length() < MIN_FONT_BYTES) return null
        return try {
            val tf = Typeface.createFromFile(file) ?: return null
            if (tf == Typeface.DEFAULT && ext != "ttf") return null
            tf
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Loads the shared library manifest from internal storage and migrates any legacy
     * single-slot custom font files already stored inside filesDir/custom_fonts/.
     */
    fun ensureLibraryLoaded(
        context: Context,
        legacyFileName: String = "",
        legacyDisplayName: String = ""
    ): List<SavedCustomFont> {
        val appContext = context.applicationContext
        synchronized(manifestLock) {
            if (libraryInitialized) {
                if (legacyFileName.isNotBlank() && _savedFonts.value.none { it.fileName == legacyFileName }) {
                    val migrated = tryMigrateLegacyLocked(appContext, legacyFileName, legacyDisplayName)
                    if (migrated) return _savedFonts.value
                }
                return _savedFonts.value
            }

            val dir = getFontsDir(appContext)
            val parsed = mutableListOf<SavedCustomFont>()
            val manifestFile = getManifestFile(appContext)
            var dirty = false

            if (manifestFile.exists()) {
                runCatching {
                    val arr = JSONArray(manifestFile.readText(Charsets.UTF_8))
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val fileName = obj.optString("fileName").trim()
                        val displayName = obj.optString("displayName").trim()
                        val addedAt = obj.optLong("addedAtMs", 0L)
                        if (fileName.isEmpty()) continue
                        val file = safeFileInDir(appContext, fileName)
                        if (file != null && file.exists() && file.isFile && file.length() >= MIN_FONT_BYTES) {
                            parsed.add(
                                SavedCustomFont(
                                    fileName = fileName,
                                    displayName = displayName.ifEmpty { sanitizeDisplayName(fileName) },
                                    addedAtMs = addedAt
                                )
                            )
                        } else {
                            dirty = true
                        }
                    }
                }.onFailure {
                    dirty = true
                }
            }

            // Migrate any font files already present on disk that aren't in the manifest yet
            val existingFiles = dir.listFiles { f ->
                f.isFile && f.name.lowercase(Locale.US).let { it.endsWith(".ttf") || it.endsWith(".otf") }
            }.orEmpty().sortedBy { it.lastModified() }

            val knownNames = parsed.map { it.fileName }.toMutableSet()
            for (file in existingFiles) {
                if (file.name in knownNames) continue
                val ext = file.extension.lowercase(Locale.US)
                if (isValidTypefaceFile(file, ext) != null) {
                    val display = if (file.name == legacyFileName && legacyDisplayName.isNotBlank()) {
                        legacyDisplayName.trim()
                    } else {
                        sanitizeDisplayName(file.name.removePrefix("onyx_custom_"))
                    }
                    parsed.add(
                        SavedCustomFont(
                            fileName = file.name,
                            displayName = display,
                            addedAtMs = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                        )
                    )
                    knownNames.add(file.name)
                    dirty = true
                }
            }

            if (dirty) {
                writeManifestLocked(appContext, parsed)
            }
            _savedFonts.value = parsed.toList()
            libraryInitialized = true
            return _savedFonts.value
        }
    }

    private fun tryMigrateLegacyLocked(
        appContext: Context,
        legacyFileName: String,
        legacyDisplayName: String
    ): Boolean {
        val file = safeFileInDir(appContext, legacyFileName) ?: return false
        val ext = file.extension.lowercase(Locale.US)
        if (ext != "ttf" && ext != "otf") return false
        if (isValidTypefaceFile(file, ext) == null) return false
        val updated = _savedFonts.value.toMutableList()
        if (updated.any { it.fileName == file.name }) return false
        updated.add(
            SavedCustomFont(
                fileName = file.name,
                displayName = legacyDisplayName.ifBlank { sanitizeDisplayName(file.name) },
                addedAtMs = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        )
        writeManifestLocked(appContext, updated)
        _savedFonts.value = updated.toList()
        return true
    }

    private fun writeManifestLocked(context: Context, list: List<SavedCustomFont>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { item ->
                val obj = JSONObject()
                obj.put("fileName", item.fileName)
                obj.put("displayName", item.displayName)
                obj.put("addedAtMs", item.addedAtMs)
                arr.put(obj)
            }
            getManifestFile(context).writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    /**
     * Permanently imports a .ttf/.otf font via SAF into filesDir/custom_fonts/,
     * validates it with Typeface.createFromFile, and appends it to the shared
     * multi-font library without overwriting previously saved fonts.
     */
    fun importFontFromUri(
        context: Context,
        uri: Uri
    ): CustomFontImportResult {
        val appContext = context.applicationContext
        val rawName = queryDisplayName(appContext, uri)
        val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext != "ttf" && ext != "otf") {
            return CustomFontImportResult.Failure(
                "Please select a valid .ttf or .otf font file."
            )
        }

        val targetName = buildSafeStorageName(ext)
        val targetFile = safeFileInDir(appContext, targetName)
            ?: return CustomFontImportResult.Failure("Unable to prepare internal font storage.")

        return try {
            val input = appContext.contentResolver.openInputStream(uri)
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

            if (totalBytes < MIN_FONT_BYTES) {
                targetFile.delete()
                return CustomFontImportResult.Failure("Selected font file appears empty or corrupt.")
            }

            // Validate strictly before persisting to the shared library
            val typeface = isValidTypefaceFile(targetFile, ext)
            if (typeface == null) {
                targetFile.delete()
                return CustomFontImportResult.Failure("Invalid or unsupported font file.")
            }
            val family = FontFamily(typeface)

            val savedEntry = SavedCustomFont(
                fileName = targetName,
                displayName = sanitizeDisplayName(rawName),
                addedAtMs = System.currentTimeMillis()
            )

            synchronized(manifestLock) {
                ensureLibraryLoaded(appContext)
                val updated = _savedFonts.value.toMutableList()
                updated.add(savedEntry)
                writeManifestLocked(appContext, updated)
                _savedFonts.value = updated.toList()
            }

            typefaceCache[targetName] = typeface
            fontFamilyCache[targetName] = family

            CustomFontImportResult.Success(
                savedFont = savedEntry,
                fontFamily = family
            )
        } catch (e: Throwable) {
            runCatching { targetFile.delete() }
            CustomFontImportResult.Failure(
                e.message?.takeIf { it.isNotBlank() && it.length < 100 }
                    ?: "Invalid or corrupted font file."
            )
        }
    }

    fun loadCachedCustomTypeface(context: Context, fileName: String): Typeface? {
        if (fileName.isBlank()) return null
        typefaceCache[fileName]?.let { return it }
        val appContext = context.applicationContext
        val file = safeFileInDir(appContext, fileName) ?: return null
        val ext = file.extension.lowercase(Locale.US)
        val tf = isValidTypefaceFile(file, ext) ?: return null
        typefaceCache[fileName] = tf
        return tf
    }

    fun loadCachedCustomFont(context: Context, fileName: String): FontFamily? {
        if (fileName.isBlank()) return null
        fontFamilyCache[fileName]?.let { return it }
        val tf = loadCachedCustomTypeface(context, fileName) ?: return null
        val family = FontFamily(tf)
        fontFamilyCache[fileName] = family
        return family
    }

    fun deleteFontFromLibrary(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        val appContext = context.applicationContext
        fontFamilyCache.remove(fileName)
        typefaceCache.remove(fileName)
        // Clear any derived bold cache entries for this file
        typefaceCache.keys.filter { it.startsWith("${fileName}#") }.forEach { typefaceCache.remove(it) }

        synchronized(manifestLock) {
            ensureLibraryLoaded(appContext)
            val updated = _savedFonts.value.filterNot { it.fileName == fileName }
            writeManifestLocked(appContext, updated)
            _savedFonts.value = updated
        }
        runCatching {
            safeFileInDir(appContext, fileName)?.let { file ->
                if (file.exists()) file.delete()
            }
        }
    }

    private fun loadDefaultRobotoTypeface(appContext: Context, isBold: Boolean): Typeface {
        return runCatching {
            ResourcesCompat.getFont(
                appContext,
                if (isBold) R.font.roboto_bold else R.font.roboto
            )
        }.getOrNull() ?: if (isBold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
    }

    /**
     * Resolves a cached android.graphics.Typeface for subtitle rendering (e.g. Media3 SubtitleView,
     * CaptionStyleCompat, and System PiP TextView) reusing existing res/font/ assets (0 KB bloat).
     */
    fun resolveSubtitleTypeface(
        context: Context,
        preset: AppFontPreset,
        customFileName: String,
        isBold: Boolean
    ): Typeface {
        val appContext = context.applicationContext
        val cacheKey = "${preset.name}#${if (preset == AppFontPreset.CUSTOM) customFileName else ""}#$isBold"
        typefaceCache[cacheKey]?.let { return it }

        val styled: Typeface = when (preset) {
            AppFontPreset.DEFAULT -> loadDefaultRobotoTypeface(appContext, isBold)
            AppFontPreset.DEVICE_FONT -> {
                if (isBold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
            }
            AppFontPreset.ONYX_DUNE ->
                runCatching { ResourcesCompat.getFont(appContext, R.font.onyx_dune) }.getOrNull()
                    ?: loadDefaultRobotoTypeface(appContext, isBold)
            AppFontPreset.PLUS_JAKARTA_SANS ->
                runCatching {
                    ResourcesCompat.getFont(
                        appContext,
                        if (isBold) R.font.plus_jakarta_sans_bold else R.font.plus_jakarta_sans
                    )
                }.getOrNull() ?: loadDefaultRobotoTypeface(appContext, isBold)
            AppFontPreset.SPACE_GROTESK ->
                runCatching {
                    ResourcesCompat.getFont(
                        appContext,
                        if (isBold) R.font.space_grotesk_bold else R.font.space_grotesk
                    )
                }.getOrNull() ?: loadDefaultRobotoTypeface(appContext, isBold)
            AppFontPreset.SORA ->
                runCatching {
                    ResourcesCompat.getFont(appContext, if (isBold) R.font.sora_bold else R.font.sora)
                }.getOrNull() ?: loadDefaultRobotoTypeface(appContext, isBold)
            AppFontPreset.JETBRAINS_MONO ->
                runCatching {
                    ResourcesCompat.getFont(
                        appContext,
                        if (isBold) R.font.jetbrains_mono_bold else R.font.jetbrains_mono
                    )
                }.getOrNull() ?: Typeface.MONOSPACE
            AppFontPreset.INTER ->
                runCatching {
                    ResourcesCompat.getFont(
                        appContext,
                        if (isBold) R.font.inter_bold else R.font.inter
                    )
                }.getOrNull() ?: loadDefaultRobotoTypeface(appContext, isBold)
            AppFontPreset.CUSTOM -> {
                val customTf = loadCachedCustomTypeface(appContext, customFileName)
                if (customTf != null) {
                    if (isBold) Typeface.create(customTf, Typeface.BOLD) else customTf
                } else {
                    loadDefaultRobotoTypeface(appContext, isBold)
                }
            }
        }
        typefaceCache[cacheKey] = styled
        return styled
    }

    /**
     * Builds a Media3 CaptionStyleCompat preserving all user subtitle preferences
     * (color, background opacity, edge/outline/shadow, bold, and selected typeface).
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun buildSubtitleCaptionStyle(
        context: Context,
        customization: SubtitleCustomization
    ): CaptionStyleCompat {
        val fgColor = customization.textColorHex.toInt()
        val bgAlpha = (customization.backgroundOpacity.coerceIn(0f, 1f) * 255f).toInt()
        val bgColor = AndroidColor.argb(bgAlpha, 14, 16, 22)
        val edgeType = when (customization.borderStyle) {
            SubtitleBorderStyle.CRISP_OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
            SubtitleBorderStyle.DROP_SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
            else -> CaptionStyleCompat.EDGE_TYPE_NONE
        }
        val edgeColor = AndroidColor.argb(225, 0, 0, 0)
        val typeface = resolveSubtitleTypeface(
            context = context,
            preset = customization.fontPreset,
            customFileName = customization.customFontFileName,
            isBold = customization.isBold
        )
        return CaptionStyleCompat(
            fgColor,
            bgColor,
            AndroidColor.TRANSPARENT,
            edgeType,
            edgeColor,
            typeface
        )
    }
}
