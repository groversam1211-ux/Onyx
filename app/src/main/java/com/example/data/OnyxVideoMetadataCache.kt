package com.example.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight persistent metadata cache for Private Vault and hidden-folder videos.
 *
 * Keyed by `path|sizeBytes|lastModifiedMs` so any modified/replaced file automatically invalidates
 * its stale entry. Keeps all reads O(1) in RAM and flushes updates to a compact JSON file in
 * `context.filesDir` asynchronously with debouncing so UI and scanning never block on disk writes.
 */
data class CachedVideoMeta(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Float = 0f
)

object OnyxVideoMetadataCache {
    private const val CACHE_FILE_NAME = "onyx_video_meta_cache_v1.json"
    private const val MAX_CACHE_ENTRIES = 4_000
    private const val FLUSH_DEBOUNCE_MS = 1_200L

    private val cache = ConcurrentHashMap<String, CachedVideoMeta>()
    private val byPathAndSize = ConcurrentHashMap<String, CachedVideoMeta>()
    private val isLoaded = AtomicBoolean(false)
    private val ioLock = Any()
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var flushJob: Job? = null

    fun keyFor(path: String, sizeBytes: Long, lastModifiedMs: Long): String {
        return "$path|$sizeBytes|$lastModifiedMs"
    }

    private fun pathSizeKeyFor(path: String, sizeBytes: Long): String = "$path|$sizeBytes"

    private fun indexPathSize(fullKey: String, meta: CachedVideoMeta) {
        val lastSep = fullKey.lastIndexOf('|')
        if (lastSep > 0) {
            byPathAndSize[fullKey.substring(0, lastSep)] = meta
        }
    }

    /**
     * Loads persisted cache entries into memory once on Dispatchers.IO. Safe to call repeatedly.
     */
    fun ensureLoaded(context: Context) {
        if (isLoaded.get()) return
        synchronized(ioLock) {
            if (isLoaded.get()) return
            try {
                val file = File(context.applicationContext.filesDir, CACHE_FILE_NAME)
                if (file.exists() && file.isFile && file.length() > 0L) {
                    val raw = file.readText()
                    val root = JSONObject(raw)
                    val keys = root.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val obj = root.optJSONObject(key) ?: continue
                        val durationMs = obj.optLong("d", 0L).coerceAtLeast(0L)
                        val width = obj.optInt("w", 0).coerceAtLeast(0)
                        val height = obj.optInt("h", 0).coerceAtLeast(0)
                        val fps = obj.optDouble("f", 0.0).toFloat().takeIf { it in 1f..240f } ?: 0f
                        if (durationMs > 0L || (width > 0 && height > 0)) {
                            val loaded = CachedVideoMeta(
                                durationMs = durationMs,
                                width = width,
                                height = height,
                                frameRate = fps
                            )
                            cache[key] = loaded
                            indexPathSize(key, loaded)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                isLoaded.set(true)
            }
        }
    }

    fun get(path: String, sizeBytes: Long, lastModifiedMs: Long): CachedVideoMeta? {
        if (path.isBlank() || sizeBytes <= 0L) return null
        return cache[keyFor(path, sizeBytes, lastModifiedMs)]
    }

    /**
     * O(1) RAM fallback lookup keyed only by `path|sizeBytes`, useful for MediaStore rows where
     * `DATE_MODIFIED` (seconds) differs slightly from `File.lastModified()` (milliseconds).
     */
    fun getLatestByPathAndSize(path: String, sizeBytes: Long): CachedVideoMeta? {
        if (path.isBlank() || sizeBytes <= 0L) return null
        return byPathAndSize[pathSizeKeyFor(path, sizeBytes)]
    }

    fun put(
        context: Context,
        path: String,
        sizeBytes: Long,
        lastModifiedMs: Long,
        meta: CachedVideoMeta
    ) {
        if (path.isBlank() || sizeBytes <= 0L) return
        if (meta.durationMs <= 0L && (meta.width <= 0 || meta.height <= 0)) return
        val key = keyFor(path, sizeBytes, lastModifiedMs)
        val prev = cache.put(key, meta)
        byPathAndSize[pathSizeKeyFor(path, sizeBytes)] = meta
        if (prev != meta) {
            scheduleFlush(context.applicationContext)
        }
    }

    fun removeForPath(context: Context, path: String) {
        if (path.isBlank()) return
        val prefix = "$path|"
        var removed = false
        val iterator = cache.keys.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            if (key.startsWith(prefix)) {
                iterator.remove()
                removed = true
            }
        }
        val psIterator = byPathAndSize.keys.iterator()
        while (psIterator.hasNext()) {
            if (psIterator.next().startsWith(prefix)) {
                psIterator.remove()
                removed = true
            }
        }
        if (removed) {
            scheduleFlush(context.applicationContext)
        }
    }

    private fun scheduleFlush(appContext: Context) {
        flushJob?.cancel()
        flushJob = cacheScope.launch {
            delay(FLUSH_DEBOUNCE_MS)
            flushNow(appContext)
        }
    }

    private fun flushNow(appContext: Context) {
        synchronized(ioLock) {
            try {
                // Keep cache size bounded without evicting actively used entries unnecessarily
                if (cache.size > MAX_CACHE_ENTRIES) {
                    val toRemove = cache.size - MAX_CACHE_ENTRIES
                    val it = cache.keys.iterator()
                    var count = 0
                    while (it.hasNext() && count < toRemove) {
                        it.next()
                        it.remove()
                        count++
                    }
                }
                val root = JSONObject()
                cache.forEach { (key, meta) ->
                    root.put(
                        key,
                        JSONObject().apply {
                            put("d", meta.durationMs)
                            put("w", meta.width)
                            put("h", meta.height)
                            put("f", meta.frameRate.toDouble())
                        }
                    )
                }
                val target = File(appContext.filesDir, CACHE_FILE_NAME)
                val temp = File(appContext.filesDir, "$CACHE_FILE_NAME.tmp")
                temp.writeText(root.toString())
                if (!temp.renameTo(target)) {
                    target.writeText(root.toString())
                    temp.delete()
                }
            } catch (_: Exception) {
            }
        }
    }
}
