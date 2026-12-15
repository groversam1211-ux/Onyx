package com.example.data

import android.content.Context
import com.example.model.VideoItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight persisted snapshot of a video discovered inside a dot-prefixed hidden folder.
 * Stored as compact JSON in `context.filesDir` for near-instant cold-start hydration (<20ms).
 */
data class CachedHiddenVideoEntry(
    val path: String,
    val name: String,
    val folderPath: String,
    val folderName: String,
    val size: Long,
    val lastModified: Long,
    val duration: Long,
    val width: Int,
    val height: Int
)

/**
 * Persistent JSON disk cache for hidden dot-folder videos.
 *
 * - Never stores Private Vault paths (`.OnyxVault`, `.onyx_vault`, `.oxv`, `.tmp`).
 * - Validates on-disk existence (`File.exists() && File.isFile`) when hydrating so deleted files
 *   are dropped immediately before emission.
 * - Keeps a fast in-memory lookup map by path so background scans reuse known durations/dimensions
 *   in O(1) RAM without blocking on `MediaMetadataRetriever`.
 */
object OnyxHiddenFolderCache {
    private const val CACHE_FILE_NAME = "onyx_hidden_folders_cache_v1.json"
    private const val CACHE_SCHEMA_VERSION = 1

    private val ioLock = Any()
    private val inMemoryByPath = ConcurrentHashMap<String, CachedHiddenVideoEntry>()

    @Volatile
    private var hasAttemptedLoad: Boolean = false

    fun lookupInMemory(path: String, sizeBytes: Long, lastModifiedMs: Long): CachedHiddenVideoEntry? {
        if (path.isBlank() || sizeBytes <= 0L) return null
        val entry = inMemoryByPath[path] ?: return null
        if (entry.size != sizeBytes) return null
        // Allow either exact ms match or same-second match (since VideoItem stores seconds)
        val sameTime = entry.lastModified == lastModifiedMs ||
            (entry.lastModified / 1000L) == (lastModifiedMs / 1000L)
        return if (sameTime) entry else null
    }

    /**
     * Reads the persisted JSON cache from `context.filesDir` on `Dispatchers.IO`, quickly drops
     * any entries whose file no longer exists on disk or violates Vault exclusion rules, and
     * refreshes the in-memory lookup map.
     */
    fun loadValidEntries(context: Context): List<CachedHiddenVideoEntry> {
        val rawEntries = readRawEntries(context.applicationContext)
        if (rawEntries.isEmpty()) {
            inMemoryByPath.clear()
            return emptyList()
        }

        val valid = ArrayList<CachedHiddenVideoEntry>(rawEntries.size)
        val refreshedMap = HashMap<String, CachedHiddenVideoEntry>(rawEntries.size)

        for (entry in rawEntries) {
            if (entry.path.isBlank() || entry.name.isBlank()) continue
            val nameLower = entry.name.lowercase(Locale.US)
            if (nameLower.endsWith(OnyxVaultHeaderLock.VAULT_FILE_EXTENSION) ||
                nameLower.endsWith(".tmp") ||
                nameLower.startsWith("._") ||
                nameLower.startsWith(".trashed") ||
                nameLower.startsWith(".thumbdata")
            ) {
                continue
            }
            if (VideoLibraryScanner.hasVaultPathSegment(entry.path) ||
                VideoLibraryScanner.hasVaultPathSegment(entry.folderPath)
            ) {
                continue
            }
            val file = File(entry.path)
            val exists = try {
                file.exists() && file.isFile
            } catch (_: Exception) {
                false
            }
            if (!exists) continue

            valid.add(entry)
            refreshedMap[entry.path] = entry
        }

        inMemoryByPath.clear()
        inMemoryByPath.putAll(refreshedMap)
        return valid
    }

    /**
     * Ensures the in-memory lookup map is populated from disk once without running file-exists
     * checks (fast metadata lookup during background scans).
     */
    fun ensureMetadataMapLoaded(context: Context) {
        if (hasAttemptedLoad) return
        val rawEntries = readRawEntries(context.applicationContext)
        if (rawEntries.isNotEmpty()) {
            for (entry in rawEntries) {
                if (entry.path.isNotBlank() && !VideoLibraryScanner.hasVaultPathSegment(entry.path)) {
                    inMemoryByPath.putIfAbsent(entry.path, entry)
                }
            }
        }
    }

    /**
     * Atomically persists the latest authoritative hidden-folder video list to `context.filesDir`.
     * Must be called from `Dispatchers.IO`.
     */
    fun saveEntries(context: Context, videos: List<VideoItem>) {
        val appContext = context.applicationContext
        val entries = ArrayList<CachedHiddenVideoEntry>(videos.size)
        val refreshedMap = HashMap<String, CachedHiddenVideoEntry>(videos.size)

        for (video in videos) {
            val path = video.path
            if (path.isBlank() || video.displayName.isBlank()) continue
            val nameLower = video.displayName.lowercase(Locale.US)
            if (nameLower.endsWith(OnyxVaultHeaderLock.VAULT_FILE_EXTENSION) ||
                nameLower.endsWith(".tmp")
            ) {
                continue
            }
            if (VideoLibraryScanner.hasVaultPathSegment(path)) continue

            val normalizedPath = path.replace('\\', '/')
            val folderPath = normalizedPath.substringBeforeLast('/', missingDelimiterValue = "")
            if (folderPath.isBlank() || VideoLibraryScanner.hasVaultPathSegment(folderPath)) continue
            val folderName = video.bucketName.ifBlank {
                folderPath.substringAfterLast('/', missingDelimiterValue = "Hidden").ifBlank { "Hidden" }
            }
            val lastModifiedMs = video.dateModifiedSec.coerceAtLeast(0L) * 1000L
            val entry = CachedHiddenVideoEntry(
                path = path,
                name = video.displayName,
                folderPath = folderPath,
                folderName = folderName,
                size = video.sizeBytes.coerceAtLeast(0L),
                lastModified = lastModifiedMs,
                duration = video.durationMs.coerceAtLeast(0L),
                width = video.width.coerceAtLeast(0),
                height = video.height.coerceAtLeast(0)
            )
            entries.add(entry)
            refreshedMap[path] = entry
        }

        inMemoryByPath.clear()
        inMemoryByPath.putAll(refreshedMap)
        hasAttemptedLoad = true

        synchronized(ioLock) {
            try {
                val target = File(appContext.filesDir, CACHE_FILE_NAME)
                if (entries.isEmpty()) {
                    if (target.exists()) {
                        target.delete()
                    }
                    return
                }
                val itemsArray = JSONArray()
                for (entry in entries) {
                    itemsArray.put(
                        JSONObject().apply {
                            put("path", entry.path)
                            put("name", entry.name)
                            put("folderPath", entry.folderPath)
                            put("folderName", entry.folderName)
                            put("size", entry.size)
                            put("lastModified", entry.lastModified)
                            put("duration", entry.duration)
                            put("width", entry.width)
                            put("height", entry.height)
                        }
                    )
                }
                val root = JSONObject().apply {
                    put("v", CACHE_SCHEMA_VERSION)
                    put("items", itemsArray)
                }
                val serialized = root.toString()
                val temp = File(appContext.filesDir, "$CACHE_FILE_NAME.tmp")
                temp.writeText(serialized)
                if (!temp.renameTo(target)) {
                    target.writeText(serialized)
                    temp.delete()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun readRawEntries(appContext: Context): List<CachedHiddenVideoEntry> {
        return synchronized(ioLock) {
            hasAttemptedLoad = true
            try {
                val file = File(appContext.filesDir, CACHE_FILE_NAME)
                if (!file.exists() || !file.isFile || file.length() <= 0L) {
                    return@synchronized emptyList()
                }
                val raw = file.readText()
                if (raw.isBlank()) return@synchronized emptyList()
                val root = JSONObject(raw)
                val items = root.optJSONArray("items") ?: return@synchronized emptyList()
                val out = ArrayList<CachedHiddenVideoEntry>(items.length())
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val path = obj.optString("path", "")
                    val name = obj.optString("name", "")
                    val folderPath = obj.optString("folderPath", "")
                    val folderName = obj.optString("folderName", "")
                    val size = obj.optLong("size", 0L).coerceAtLeast(0L)
                    val lastModified = obj.optLong("lastModified", 0L).coerceAtLeast(0L)
                    val duration = obj.optLong("duration", 0L).coerceAtLeast(0L)
                    val width = obj.optInt("width", 0).coerceAtLeast(0)
                    val height = obj.optInt("height", 0).coerceAtLeast(0)
                    if (path.isNotBlank() && name.isNotBlank() && size > 0L) {
                        val resolvedFolderPath = folderPath.ifBlank {
                            path.replace('\\', '/').substringBeforeLast('/', missingDelimiterValue = "")
                        }
                        val resolvedFolderName = folderName.ifBlank {
                            resolvedFolderPath.substringAfterLast('/', missingDelimiterValue = "Hidden")
                                .ifBlank { "Hidden" }
                        }
                        out.add(
                            CachedHiddenVideoEntry(
                                path = path,
                                name = name,
                                folderPath = resolvedFolderPath,
                                folderName = resolvedFolderName,
                                size = size,
                                lastModified = lastModified,
                                duration = duration,
                                width = width,
                                height = height
                            )
                        )
                    }
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
