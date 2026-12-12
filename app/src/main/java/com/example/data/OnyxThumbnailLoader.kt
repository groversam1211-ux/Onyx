package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

internal fun computeOnyxThumbMemoryCacheKb(maxMemoryBytes: Long, percent: Int, minKb: Int, maxKb: Int): Int {
    val maxMemoryKb = (maxMemoryBytes / 1024L).toInt().coerceAtLeast(1)
    return ((maxMemoryKb.toLong() * percent.toLong()) / 100L)
        .toInt()
        .coerceIn(minKb, maxKb)
}

/**
 * Dedicated multi-tier video thumbnail engine for Onyx.
 *
 * - Strictly unique cache keys per file + size + lastModified + target resolution (zero mix-ups).
 * - Hard concurrency cap via Dispatchers.IO.limitedParallelism(3) + per-key in-flight deduplication.
 * - Layer 1 (RAM): ~12% heap LruCache for public videos; completely separate RAM-only LruCache for Private Vault.
 * - Layer 2 (Disk): bounded 40 MB LRU cache in context.cacheDir/onyx_thumb_cache for public videos ONLY.
 *   Private Vault thumbnails NEVER touch disk storage and are wiped immediately when Vault closes/locks.
 * - 4-step fallback extraction chain (Disk -> ContentResolver.loadThumbnail -> MediaMetadataRetriever with
 *   URI/PFD/path + safeTimeUs + -1L keyframe retry -> ThumbnailUtils.createVideoThumbnail) + 1 transient retry.
 * - Never caches null / failed decodes or placeholder bitmaps.
 */
object OnyxThumbnailLoader {
    const val DEFAULT_WIDTH_PX: Int = 320
    const val DEFAULT_HEIGHT_PX: Int = 180

    private const val DISK_CACHE_DIR_NAME = "onyx_thumb_cache"
    private const val MAX_DISK_CACHE_BYTES = 40L * 1024L * 1024L
    private const val TARGET_DISK_TRIM_BYTES = 30L * 1024L * 1024L
    private const val DISK_PRUNE_INTERVAL = 24
    private const val DISK_JPEG_QUALITY = 85

    private class CachedThumb(
        val bitmap: Bitmap,
        val imageBitmap: ImageBitmap
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(3)

    private val publicCacheSizeKb: Int = computeOnyxThumbMemoryCacheKb(
        maxMemoryBytes = Runtime.getRuntime().maxMemory(),
        percent = 12,
        minKb = 12 * 1024,
        maxKb = 64 * 1024
    )

    private val vaultCacheSizeKb: Int = computeOnyxThumbMemoryCacheKb(
        maxMemoryBytes = Runtime.getRuntime().maxMemory(),
        percent = 4,
        minKb = 4 * 1024,
        maxKb = 24 * 1024
    )

    private val activePublicKeys = ConcurrentHashMap.newKeySet<String>()
    private val activeVaultKeys = ConcurrentHashMap.newKeySet<String>()

    private val publicMemoryCache = object : LruCache<String, CachedThumb>(publicCacheSizeKb) {
        override fun sizeOf(key: String, value: CachedThumb): Int {
            val bytes = value.bitmap.allocationByteCount.takeIf { it > 0 } ?: value.bitmap.byteCount
            return (bytes / 1024).coerceAtLeast(1)
        }

        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: CachedThumb,
            newValue: CachedThumb?
        ) {
            if (newValue == null) {
                activePublicKeys.remove(key)
            }
        }
    }

    /**
     * Separate RAM-only cache exclusively for Private Vault thumbnails.
     * Cleared immediately on Vault exit / lock; never persisted to disk.
     */
    private val vaultMemoryCache = object : LruCache<String, CachedThumb>(vaultCacheSizeKb) {
        override fun sizeOf(key: String, value: CachedThumb): Int {
            val bytes = value.bitmap.allocationByteCount.takeIf { it > 0 } ?: value.bitmap.byteCount
            return (bytes / 1024).coerceAtLeast(1)
        }

        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: CachedThumb,
            newValue: CachedThumb?
        ) {
            if (newValue == null) {
                activeVaultKeys.remove(key)
            }
        }
    }

    private val inFlightLoads = ConcurrentHashMap<String, CompletableDeferred<CachedThumb?>>()
    private val diskWriteCounter = AtomicInteger(0)

    @Volatile
    private var diskCacheDir: File? = null

    fun isVaultVideo(video: VideoItem): Boolean {
        return video.path.contains("/.onyx_vault/") ||
            video.uri.toString().contains("/.onyx_vault/")
    }

    /**
     * Strictly unique cache key per file + size + lastModified + target decode dimensions.
     */
    fun thumbKeyFor(
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX
    ): String {
        val uriStr = video.uri.toString()
        val uriOrPath = if (video.path.isNotBlank() && video.path != uriStr) {
            "${video.path}|$uriStr"
        } else {
            uriStr
        }
        return "${uriOrPath}_${video.sizeBytes}_${video.dateModifiedSec}_${widthPx}x${heightPx}"
    }

    /**
     * Synchronous O(1) RAM lookup for Composables (`remember(thumbKey)`).
     */
    fun getFromMemory(thumbKey: String, isVault: Boolean = false): ImageBitmap? {
        return if (isVault) {
            vaultMemoryCache.get(thumbKey)?.imageBitmap
        } else {
            publicMemoryCache.get(thumbKey)?.imageBitmap
        }
    }

    fun getFromMemory(
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX,
        isVault: Boolean = isVaultVideo(video)
    ): ImageBitmap? = getFromMemory(thumbKeyFor(video, widthPx, heightPx), isVault)

    fun getBitmapFromMemory(
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX,
        isVault: Boolean = isVaultVideo(video)
    ): Bitmap? {
        val key = thumbKeyFor(video, widthPx, heightPx)
        return if (isVault) {
            vaultMemoryCache.get(key)?.bitmap
        } else {
            publicMemoryCache.get(key)?.bitmap
        }
    }

    fun getBitmapByRawKey(key: String): Bitmap? {
        return publicMemoryCache.get(key)?.bitmap ?: vaultMemoryCache.get(key)?.bitmap
    }

    fun getImageBitmapByRawKey(key: String): ImageBitmap? {
        return publicMemoryCache.get(key)?.imageBitmap ?: vaultMemoryCache.get(key)?.imageBitmap
    }

    /**
     * Loads a video thumbnail as an [ImageBitmap], returning null if extraction fails
     * (never caching failures or placeholder bitmaps).
     */
    suspend fun loadThumbnail(
        context: Context,
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX,
        isVault: Boolean = isVaultVideo(video)
    ): ImageBitmap? {
        return loadCachedThumb(context, video, widthPx, heightPx, isVault)?.imageBitmap
    }

    /**
     * Loads a video thumbnail as an Android [Bitmap] (used by dynamic ambient color extraction).
     */
    suspend fun loadThumbnailBitmap(
        context: Context,
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX,
        isVault: Boolean = isVaultVideo(video)
    ): Bitmap? {
        return loadCachedThumb(context, video, widthPx, heightPx, isVault)?.bitmap
    }

    private suspend fun loadCachedThumb(
        context: Context,
        video: VideoItem,
        widthPx: Int,
        heightPx: Int,
        isVaultParam: Boolean
    ): CachedThumb? {
        val isVault = isVaultParam || isVaultVideo(video)
        val safeW = widthPx.coerceIn(64, 720)
        val safeH = heightPx.coerceIn(64, 720)
        val thumbKey = thumbKeyFor(video, safeW, safeH)
        val memCache = if (isVault) vaultMemoryCache else publicMemoryCache

        memCache.get(thumbKey)?.let { return it }

        val appContext = context.applicationContext
        if (!isVault && diskCacheDir == null) {
            diskCacheDir = ensureDiskCacheDir(appContext)
        }

        // Deduplicate concurrent requests for the exact same thumbKey while respecting caller cancellation
        while (true) {
            memCache.get(thumbKey)?.let { return it }

            val newDeferred = CompletableDeferred<CachedThumb?>()
            val existing = inFlightLoads.putIfAbsent(thumbKey, newDeferred)
            if (existing != null) {
                return try {
                    existing.await()
                } catch (ce: CancellationException) {
                    if (!currentCoroutineContext().isActive) {
                        throw ce
                    }
                    // The owner coroutine cancelled because its row scrolled off-screen; retry for this active caller.
                    continue
                }
            }

            return try {
                val decoded: CachedThumb? = withContext(decodeDispatcher) {
                    // Re-check RAM after acquiring a limitedParallelism(3) slot
                    memCache.get(thumbKey)?.let { return@withContext it }

                    // Layer 2 (Disk): public library videos ONLY (Vault NEVER reads or writes disk cache)
                    if (!isVault) {
                        readFromDiskCache(appContext, thumbKey)?.let { diskBmp ->
                            val cached = CachedThumb(diskBmp, diskBmp.asImageBitmap())
                            activePublicKeys.add(thumbKey)
                            publicMemoryCache.put(thumbKey, cached)
                            return@withContext cached
                        }
                    }

                    // Cold extraction with 4-step fallback chain + 1 quick retry (150ms) on transient null
                    var bitmap = extractThumbnailWithFallbacks(
                        context = appContext,
                        video = video,
                        widthPx = safeW,
                        heightPx = safeH,
                        isVault = isVault
                    )
                    if (bitmap == null && currentCoroutineContext().isActive) {
                        delay(150L)
                        bitmap = extractThumbnailWithFallbacks(
                            context = appContext,
                            video = video,
                            widthPx = safeW,
                            heightPx = safeH,
                            isVault = isVault
                        )
                    }

                    if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                        bitmap.prepareToDraw()
                        val cached = CachedThumb(bitmap, bitmap.asImageBitmap())
                        if (isVault) {
                            activeVaultKeys.add(thumbKey)
                            vaultMemoryCache.put(thumbKey, cached)
                        } else {
                            activePublicKeys.add(thumbKey)
                            publicMemoryCache.put(thumbKey, cached)
                            writeToDiskCache(appContext, thumbKey, bitmap)
                        }
                        cached
                    } else {
                        // Never cache null or monochrome placeholders so returning to viewport can retry cleanly
                        null
                    }
                }
                newDeferred.complete(decoded)
                decoded
            } catch (ce: CancellationException) {
                newDeferred.cancel(ce)
                throw ce
            } catch (t: Throwable) {
                newDeferred.complete(null)
                null
            } finally {
                inFlightLoads.remove(thumbKey, newDeferred)
            }
        }
    }

    private fun extractThumbnailWithFallbacks(
        context: Context,
        video: VideoItem,
        widthPx: Int,
        heightPx: Int,
        isVault: Boolean
    ): Bitmap? {
        val uriString = video.uri.toString()
        val isLocalContentUri = uriString.startsWith("content://", ignoreCase = true)
        val isRemoteUrl = uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true) ||
            uriString.startsWith("rtsp://", ignoreCase = true)
        if (isRemoteUrl) return null

        var extracted: Bitmap? = null

        // Step 1: API 29+ ContentResolver.loadThumbnail (local content:// URIs only, never Vault)
        if (!isVault && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isLocalContentUri) {
            extracted = try {
                context.contentResolver.loadThumbnail(
                    video.uri,
                    Size(widthPx, heightPx),
                    null
                )
            } catch (_: Throwable) {
                null
            }
        }

        // Step 2: MediaMetadataRetriever with URI -> ParcelFileDescriptor -> filePath + safeTimeUs + -1L retry
        if (extracted == null) {
            extracted = extractViaMediaMetadataRetriever(context, video, widthPx, heightPx)
        }

        // Step 3: ThumbnailUtils.createVideoThumbnail fallback for direct readable local files
        if (extracted == null) {
            extracted = extractViaThumbnailUtils(video, widthPx, heightPx)
        }

        return extracted?.let { downscaleIfNeeded(it, widthPx, heightPx) }
    }

    private fun extractViaMediaMetadataRetriever(
        context: Context,
        video: VideoItem,
        widthPx: Int,
        heightPx: Int
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        var pfd: ParcelFileDescriptor? = null
        try {
            val uriString = video.uri.toString()
            var dataSourceReady = false

            // 2a. Try setDataSource(context, uri) for content:// URIs
            if (uriString.startsWith("content://", ignoreCase = true)) {
                dataSourceReady = try {
                    retriever.setDataSource(context, video.uri)
                    true
                } catch (_: Throwable) {
                    false
                }
            }

            // 2b. Fallback to ParcelFileDescriptor ("r") for scoped-storage / SAF / MediaStore URIs
            if (!dataSourceReady && uriString.startsWith("content://", ignoreCase = true)) {
                dataSourceReady = try {
                    val descriptor = context.contentResolver.openFileDescriptor(video.uri, "r")
                    if (descriptor != null) {
                        pfd = descriptor
                        retriever.setDataSource(descriptor.fileDescriptor)
                        true
                    } else {
                        false
                    }
                } catch (_: Throwable) {
                    false
                }
            }

            // 2c. Fallback to direct filesystem path (covers Vault files, file:// URIs, and MediaStore DATA paths)
            if (!dataSourceReady) {
                val resolvedFile = resolveReadableLocalFile(video)
                if (resolvedFile != null) {
                    dataSourceReady = try {
                        retriever.setDataSource(resolvedFile.absolutePath)
                        true
                    } catch (_: Throwable) {
                        false
                    }
                }
            }

            if (!dataSourceReady) return null

            val durationMs = try {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    ?: video.durationMs
            } catch (_: Throwable) {
                video.durationMs
            }.coerceAtLeast(0L)

            val safeTimeUs = when {
                durationMs > 2500L -> 1_000_000L
                durationMs > 0L -> (durationMs * 1000L) / 3L
                else -> 0L
            }

            var bmp: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                try {
                    retriever.getScaledFrameAtTime(
                        safeTimeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        widthPx,
                        heightPx
                    )
                } catch (_: Throwable) {
                    null
                }
            } else {
                try {
                    retriever.getFrameAtTime(safeTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (_: Throwable) {
                    null
                }
            }

            // Critical Retry: sparse-keyframe MKVs / HEVC / HDR / very short clips often return null at fixed timestamps
            if (bmp == null) {
                bmp = try {
                    retriever.getFrameAtTime(-1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (_: Throwable) {
                    null
                }
            }
            if (bmp == null) {
                bmp = try {
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                } catch (_: Throwable) {
                    null
                }
            }

            return bmp
        } catch (_: Throwable) {
            return null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
            try {
                pfd?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun extractViaThumbnailUtils(
        video: VideoItem,
        widthPx: Int,
        heightPx: Int
    ): Bitmap? {
        val localFile = resolveReadableLocalFile(video) ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ThumbnailUtils.createVideoThumbnail(localFile, Size(widthPx, heightPx), null)
            } else {
                @Suppress("DEPRECATION")
                ThumbnailUtils.createVideoThumbnail(
                    localFile.absolutePath,
                    MediaStore.Images.Thumbnails.MINI_KIND
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveReadableLocalFile(video: VideoItem): File? {
        val pathCandidate = video.path.takeIf { it.isNotBlank() && !it.startsWith("content://") }
        if (pathCandidate != null) {
            val f = File(pathCandidate)
            if (f.exists() && f.isFile && f.canRead()) return f
        }
        val uriPath = video.uri.path
        if (video.uri.scheme.equals("file", ignoreCase = true) && !uriPath.isNullOrBlank()) {
            val f = File(uriPath)
            if (f.exists() && f.isFile && f.canRead()) return f
        }
        return null
    }

    private fun downscaleIfNeeded(source: Bitmap, maxWidthPx: Int, maxHeightPx: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0 || (w <= maxWidthPx && h <= maxHeightPx)) return source
        val scale = minOf(maxWidthPx.toFloat() / w.toFloat(), maxHeightPx.toFloat() / h.toFloat())
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            if (scaled !== source) {
                source.recycle()
            }
            scaled
        } catch (_: Throwable) {
            source
        }
    }

    private fun ensureDiskCacheDir(context: Context): File? {
        return try {
            val dir = File(context.cacheDir, DISK_CACHE_DIR_NAME)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            if (dir.exists() && dir.isDirectory) dir else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun diskFileForKey(dir: File, thumbKey: String): File {
        return File(dir, "${sha256Hex(thumbKey)}.jpg")
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private fun readFromDiskCache(context: Context, thumbKey: String): Bitmap? {
        val dir = diskCacheDir ?: ensureDiskCacheDir(context)?.also { diskCacheDir = it } ?: return null
        val file = diskFileForKey(dir, thumbKey)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return try {
            val decoded = BitmapFactory.decodeFile(file.absolutePath)
            if (decoded != null && decoded.width > 0 && decoded.height > 0) {
                decoded.prepareToDraw()
                // Touch lastModified to maintain LRU recency without blocking
                try {
                    file.setLastModified(System.currentTimeMillis())
                } catch (_: Throwable) {
                }
                decoded
            } else {
                file.delete()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeToDiskCache(context: Context, thumbKey: String, bitmap: Bitmap) {
        val dir = diskCacheDir ?: ensureDiskCacheDir(context)?.also { diskCacheDir = it } ?: return
        val targetFile = diskFileForKey(dir, thumbKey)
        val tmpFile = File(dir, "${targetFile.name}.${Thread.currentThread().id}.tmp")
        try {
            FileOutputStream(tmpFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, DISK_JPEG_QUALITY, fos)
                fos.flush()
            }
            if (tmpFile.length() > 0L) {
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.delete()
                }
            } else {
                tmpFile.delete()
            }
        } catch (_: Throwable) {
            try {
                tmpFile.delete()
            } catch (_: Throwable) {
            }
        }

        if (diskWriteCounter.incrementAndGet() % DISK_PRUNE_INTERVAL == 0) {
            pruneDiskCacheIfNeeded(dir)
        }
    }

    private fun pruneDiskCacheIfNeeded(dir: File) {
        try {
            val files = dir.listFiles()?.filter { it.isFile } ?: return
            var totalBytes = 0L
            for (file in files) {
                totalBytes += file.length()
            }
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return

            val oldestFirst = files.sortedBy { it.lastModified() }
            for (file in oldestFirst) {
                if (totalBytes <= TARGET_DISK_TRIM_BYTES) break
                val len = file.length()
                if (file.delete()) {
                    totalBytes -= len
                }
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Immediately wipes ALL Private Vault thumbnails from RAM when Vault closes or locks.
     */
    fun clearVaultMemoryCache() {
        vaultMemoryCache.evictAll()
        activeVaultKeys.clear()
    }

    fun evictVideo(video: VideoItem) {
        val uriStr = video.uri.toString()
        evict(uriStr)
        if (video.path.isNotBlank()) {
            evict(video.path)
        }
    }

    fun evict(uriOrPath: String) {
        if (uriOrPath.isBlank()) return
        val dir = diskCacheDir

        val matchingPublic = activePublicKeys.filter { key ->
            key == uriOrPath ||
                key.startsWith("${uriOrPath}_") ||
                key.startsWith("$uriOrPath|") ||
                key.contains("|$uriOrPath")
        }
        for (key in matchingPublic) {
            publicMemoryCache.remove(key)
            activePublicKeys.remove(key)
            if (dir != null) {
                try {
                    diskFileForKey(dir, key).delete()
                } catch (_: Throwable) {
                }
            }
        }

        val matchingVault = activeVaultKeys.filter { key ->
            key == uriOrPath ||
                key.startsWith("${uriOrPath}_") ||
                key.startsWith("$uriOrPath|") ||
                key.contains("|$uriOrPath")
        }
        for (key in matchingVault) {
            vaultMemoryCache.remove(key)
            activeVaultKeys.remove(key)
        }
    }

    fun trimHalf() {
        val pubSize = publicMemoryCache.size()
        if (pubSize > 0) {
            publicMemoryCache.trimToSize(pubSize / 2)
        }
        val vaultSize = vaultMemoryCache.size()
        if (vaultSize > 0) {
            vaultMemoryCache.trimToSize(vaultSize / 2)
        }
    }
}
