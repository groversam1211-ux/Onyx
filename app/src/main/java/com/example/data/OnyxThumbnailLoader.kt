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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

internal fun computeOnyxThumbMemoryCacheKb(maxMemoryBytes: Long, percent: Int, minKb: Int, maxKb: Int): Int {
    val maxMemoryKb = (maxMemoryBytes / 1024L).toInt().coerceAtLeast(1)
    return ((maxMemoryKb.toLong() * percent.toLong()) / 100L)
        .toInt()
        .coerceIn(minKb, maxKb)
}

/**
 * Dedicated multi-tier video thumbnail engine for Onyx.
 *
 * - Strictly unique cache keys per file + size + lastModified + normalized target resolution (zero mix-ups).
 * - Two-lane IO dispatcher architecture:
 *   - Fast Disk Lane (`Dispatchers.IO.limitedParallelism(6)`): exclusively reads cached `.webp` files into RAM.
 *   - Slow Extraction Lane (`Dispatchers.IO.limitedParallelism(3)`): `MediaMetadataRetriever` / `ContentResolver`
 *     frame extraction for uncached videos, never blocking fast disk reads.
 * - Layer 1 (RAM): 25% heap (32–96 MB) LruCache of RGB_565 thumbnails (~2x item capacity vs ARGB_8888)
 *   for public videos; completely separate RAM-only LruCache for Private Vault.
 * - Layer 2 (Disk): OS-wipe-resistant 120 MB LRU WebP cache in `context.noBackupFilesDir/onyx_thumbs_v3` for public videos ONLY.
 *   Private Vault thumbnails NEVER touch disk storage and are wiped immediately when Vault closes/locks.
 * - Strict bounded target-resolution buckets (`240x160` deck back cards, `320x240` list/grid cards,
 *   `480x270` cinema banners) with fast keyframe (`OPTION_CLOSEST_SYNC`) extraction and RGB_565 bitmaps.
 * - Never caches null / failed decodes or placeholder bitmaps.
 */
object OnyxThumbnailLoader {
    const val DEFAULT_WIDTH_PX: Int = 320
    const val DEFAULT_HEIGHT_PX: Int = 240

    private const val BUCKET_MINI_BACK_W: Int = 180
    private const val BUCKET_MINI_BACK_H: Int = 120
    private const val BUCKET_SMALL_W: Int = 240
    private const val BUCKET_SMALL_H: Int = 160
    private const val BUCKET_MINI_FRONT_W: Int = 260
    private const val BUCKET_MINI_FRONT_H: Int = 180
    private const val BUCKET_MEDIUM_W: Int = 320
    private const val BUCKET_MEDIUM_H: Int = 240
    private const val BUCKET_FOLIO_FRONT_W: Int = 360
    private const val BUCKET_FOLIO_FRONT_H: Int = 240
    private const val BUCKET_LARGE_W: Int = 480
    private const val BUCKET_LARGE_H: Int = 270

    private const val DISK_CACHE_DIR_NAME = "onyx_thumbs_v3"
    private const val LEGACY_CACHE_DIR_V3 = "onyx_thumb_cache_v3"
    private const val LEGACY_CACHE_DIR_V1 = "onyx_thumb_cache"
    private const val DISK_CACHE_VERSION_PREFIX = "v3_"
    private const val MAX_DISK_CACHE_BYTES = 120L * 1024L * 1024L
    private const val TARGET_DISK_TRIM_BYTES = 95L * 1024L * 1024L
    private const val DISK_PRUNE_INTERVAL = 20
    private const val DISK_WEBP_QUALITY = 82

    private class CachedThumb(
        val bitmap: Bitmap,
        val imageBitmap: ImageBitmap
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val fastDiskDispatcher = Dispatchers.IO.limitedParallelism(6)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val slowExtractDispatcher = Dispatchers.IO.limitedParallelism(3)

    private val publicCacheSizeKb: Int = computeOnyxThumbMemoryCacheKb(
        maxMemoryBytes = Runtime.getRuntime().maxMemory(),
        percent = 25,
        minKb = 32 * 1024,
        maxKb = 96 * 1024
    )

    private val vaultCacheSizeKb: Int = computeOnyxThumbMemoryCacheKb(
        maxMemoryBytes = Runtime.getRuntime().maxMemory(),
        percent = 6,
        minKb = 8 * 1024,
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
    private val cachedDiskFilenames = ConcurrentHashMap.newKeySet<String>()
    private val diskWriteCounter = AtomicInteger(0)
    private val estimatedDiskCacheBytes = AtomicLong(0L)
    private val isPruneRunning = AtomicBoolean(false)
    private val diskInitLock = Any()

    @Volatile
    private var isDiskIndexPopulated: Boolean = false

    @Volatile
    private var diskCacheDir: File? = null

    fun isVaultVideo(video: VideoItem): Boolean {
        return OnyxVaultHeaderLock.isVaultPath(video.path) ||
            OnyxVaultHeaderLock.isVaultPath(video.uri.toString())
    }

    private fun normalizeBucketWidth(widthPx: Int): Int {
        val clamped = widthPx.coerceIn(64, 1440)
        return when {
            clamped <= 180 -> BUCKET_MINI_BACK_W
            clamped <= 240 -> BUCKET_SMALL_W
            clamped <= 260 -> BUCKET_MINI_FRONT_W
            clamped <= 320 -> BUCKET_MEDIUM_W
            clamped <= 360 -> BUCKET_FOLIO_FRONT_W
            else -> BUCKET_LARGE_W
        }
    }

    private fun normalizeBucketHeight(widthPx: Int, heightPx: Int): Int {
        val clampedW = widthPx.coerceIn(64, 1440)
        val clampedH = heightPx.coerceIn(64, 1440)
        return when {
            clampedW <= 180 && clampedH <= 120 -> BUCKET_MINI_BACK_H
            clampedW <= 240 && clampedH <= 160 -> BUCKET_SMALL_H
            clampedW <= 260 && clampedH <= 180 -> BUCKET_MINI_FRONT_H
            clampedW <= 320 && clampedH <= 240 -> BUCKET_MEDIUM_H
            clampedW <= 360 && clampedH <= 240 -> BUCKET_FOLIO_FRONT_H
            else -> BUCKET_LARGE_H
        }
    }

    /**
     * Strictly unique cache key per file + size + lastModified + normalized target resolution bucket
     * so folder preview decks, list rows, and grids share RAM/disk entries while staying strictly downsampled.
     */
    fun thumbKeyFor(
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX
    ): String {
        val normW = normalizeBucketWidth(widthPx)
        val normH = normalizeBucketHeight(widthPx, heightPx)
        val uriStr = video.uriString
        val uriOrPath = if (video.path.isNotBlank() && video.path != uriStr) {
            "${video.path}|$uriStr"
        } else {
            uriStr
        }
        return "${uriOrPath}_${video.sizeBytes}_${video.dateModifiedSec}_${normW}x${normH}"
    }

    /**
     * Fast, thread-safe O(1) synchronous RAM cache lookup for Frame-0 composition.
     */
    fun getFromRamCache(cacheKey: String, isVault: Boolean = false): ImageBitmap? {
        return if (isVault) {
            vaultMemoryCache.get(cacheKey)?.imageBitmap
        } else {
            publicMemoryCache.get(cacheKey)?.imageBitmap ?: vaultMemoryCache.get(cacheKey)?.imageBitmap
        }
    }

    /**
     * Synchronous O(1) RAM lookup for Composables (`remember(thumbKey)`).
     */
    fun getFromMemory(thumbKey: String, isVault: Boolean = false): ImageBitmap? =
        getFromRamCache(thumbKey, isVault)

    fun getFromMemory(
        video: VideoItem,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX,
        isVault: Boolean = isVaultVideo(video)
    ): ImageBitmap? = getFromRamCache(thumbKeyFor(video, widthPx, heightPx), isVault)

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

    /**
     * Startup and visible-item pre-warm helper for non-Vault videos ONLY.
     * Runs on the Fast Disk Lane to decode already-cached `.webp` files in `onyx_thumbs_v3`
     * into the RAM LruCache in parallel, skipping uncached items so startup never triggers
     * heavy video frame extraction.
     */
    suspend fun prewarmVisibleFromDisk(
        context: Context,
        items: List<VideoItem>,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX
    ) {
        if (items.isEmpty()) return
        val appContext = context.applicationContext
        val safeW = widthPx.coerceIn(64, 1440)
        val safeH = heightPx.coerceIn(64, 1440)
        withContext(fastDiskDispatcher) {
            val dir = ensureDiskCacheDir(appContext) ?: return@withContext
            coroutineScope {
                for (video in items) {
                    if (isVaultVideo(video)) continue
                    val uriStr = video.uri.toString()
                    if (uriStr.startsWith("http://", ignoreCase = true) ||
                        uriStr.startsWith("https://", ignoreCase = true) ||
                        uriStr.startsWith("rtsp://", ignoreCase = true)
                    ) {
                        continue
                    }
                    val thumbKey = thumbKeyFor(video, safeW, safeH)
                    if (publicMemoryCache.get(thumbKey) != null) continue
                    val fileName = diskFileNameForKey(thumbKey)
                    if (!cachedDiskFilenames.contains(fileName)) continue
                    launch {
                        if (publicMemoryCache.get(thumbKey) != null) return@launch
                        val diskBmp = readFromDiskCache(appContext, thumbKey, dir) ?: return@launch
                        if (publicMemoryCache.get(thumbKey) != null) {
                            if (!diskBmp.isRecycled) {
                                try {
                                    diskBmp.recycle()
                                } catch (_: Throwable) {
                                }
                            }
                            return@launch
                        }
                        val cached = CachedThumb(diskBmp, diskBmp.asImageBitmap())
                        activePublicKeys.add(thumbKey)
                        publicMemoryCache.put(thumbKey, cached)
                    }
                }
            }
        }
    }

    /**
     * Pre-warms up to 12 non-Vault folder thumbnails from disk cache into RAM in parallel on
     * the Fast Disk Lane the moment a folder is opened so evicted folder items are already in RAM on Frame 0.
     */
    suspend fun prewarmFromDiskToRam(
        context: Context,
        videos: List<VideoItem>,
        widthPx: Int = DEFAULT_WIDTH_PX,
        heightPx: Int = DEFAULT_HEIGHT_PX
    ) {
        prewarmVisibleFromDisk(context, videos.take(12), widthPx, heightPx)
    }

    private suspend fun loadCachedThumb(
        context: Context,
        video: VideoItem,
        widthPx: Int,
        heightPx: Int,
        isVaultParam: Boolean
    ): CachedThumb? {
        val isVault = isVaultParam || isVaultVideo(video)
        val safeW = widthPx.coerceIn(64, 1440)
        val safeH = heightPx.coerceIn(64, 1440)
        val thumbKey = thumbKeyFor(video, safeW, safeH)
        val memCache = if (isVault) vaultMemoryCache else publicMemoryCache

        memCache.get(thumbKey)?.let { return it }

        val appContext = context.applicationContext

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
                // Fast Disk Lane (limitedParallelism(6)): public library videos ONLY (Vault NEVER touches disk)
                if (!isVault) {
                    val fastHit: CachedThumb? = withContext(fastDiskDispatcher) {
                        memCache.get(thumbKey)?.let { return@withContext it }
                        readFromDiskCache(appContext, thumbKey)?.let { diskBmp ->
                            val cached = CachedThumb(diskBmp, diskBmp.asImageBitmap())
                            activePublicKeys.add(thumbKey)
                            publicMemoryCache.put(thumbKey, cached)
                            cached
                        }
                    }
                    if (fastHit != null) {
                        newDeferred.complete(fastHit)
                        return fastHit
                    }
                }

                // Slow Extraction Lane (limitedParallelism(3)): cold video frame decode
                val decoded: CachedThumb? = withContext(slowExtractDispatcher) {
                    memCache.get(thumbKey)?.let { return@withContext it }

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

                    if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0 && !isBitmapBlankOrBlack(bitmap)) {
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
                        if (bitmap != null && !bitmap.isRecycled) {
                            try {
                                bitmap.recycle()
                            } catch (_: Throwable) {
                            }
                        }
                        // Never cache null, all-black frames, or monochrome placeholders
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

        val decodeWidthPx = normalizeBucketWidth(widthPx)
        val decodeHeightPx = normalizeBucketHeight(widthPx, heightPx)
        // Allow enough vertical room for tall portrait videos (up to 9:22.5) so Scale.FILL
        // never crushes portrait screen recordings below the target card pixel width before cropping.
        val decodePortraitHeightPx = (decodeWidthPx * 2.5f).toInt().coerceAtLeast(decodeHeightPx)
        val minValidWidthPx = (decodeWidthPx * 0.72f).toInt().coerceAtLeast(120)
        val minValidHeightPx = (decodeHeightPx * 0.65f).toInt().coerceAtLeast(72)
        var extracted: Bitmap? = null

        // Step 1: API 29+ ContentResolver.loadThumbnail (local content:// URIs only, never Vault).
        // Reject tiny blurry MediaStore micro-thumbnails below proportional target sharpness.
        if (!isVault && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isLocalContentUri) {
            val mediaStoreBmp = try {
                context.contentResolver.loadThumbnail(
                    video.uri,
                    Size(decodeWidthPx, decodePortraitHeightPx),
                    null
                )
            } catch (_: Throwable) {
                null
            }
            if (mediaStoreBmp != null &&
                (mediaStoreBmp.width < minValidWidthPx || mediaStoreBmp.height < minValidHeightPx)
            ) {
                if (!mediaStoreBmp.isRecycled) {
                    try {
                        mediaStoreBmp.recycle()
                    } catch (_: Throwable) {
                    }
                }
            } else if (mediaStoreBmp != null) {
                extracted = acceptNonBlank(ensureRgb565SoftwareBitmap(mediaStoreBmp))
            }
        }

        // Step 2: MediaMetadataRetriever with safe FileDescriptor / URI / path + fast keyframe scaled decode
        if (extracted == null) {
            extracted = extractViaMediaMetadataRetriever(
                context = context,
                video = video,
                widthPx = decodeWidthPx,
                heightPx = decodePortraitHeightPx,
                isVault = isVault
            )
        }

        // Step 3: ThumbnailUtils.createVideoThumbnail fallback for direct readable local files
        // (skip for header-locked .oxv Vault files so decoding stays strictly RAM-only via OnyxVaultMediaDataSource)
        val isHeaderLockedVault = isVault &&
            OnyxVaultHeaderLock.resolveHeaderLockedVaultId(video.uri, video.path, context) != null
        if (extracted == null && !isHeaderLockedVault) {
            extracted = extractViaThumbnailUtils(
                video = video,
                widthPx = decodeWidthPx,
                heightPx = decodePortraitHeightPx
            )?.let { acceptNonBlank(ensureRgb565SoftwareBitmap(it)) }
        }

        return extracted?.let { finalizeDecodedBitmap(it, decodeWidthPx, decodeHeightPx) }
    }

    /**
     * Samples an 8x6 luminance grid across the inner 80% of the bitmap to detect
     * completely blank or all-black frames (common at t=0 on 4K WEBM/VP9/AV1/MKV and Vault files).
     */
    private fun isBitmapBlankOrBlack(bitmap: Bitmap): Boolean {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            return false
        }
        return try {
            val w = bitmap.width
            val h = bitmap.height
            val cols = 8
            val rows = 6
            var totalLum = 0L
            var maxChannel = 0
            var sampleCount = 0
            for (row in 1..rows) {
                val y = ((h * row) / (rows + 1)).coerceIn(0, h - 1)
                for (col in 1..cols) {
                    val x = ((w * col) / (cols + 1)).coerceIn(0, w - 1)
                    val pixel = bitmap.getPixel(x, y)
                    val r = (pixel shr 16) and 0xFF
                    val g = (pixel shr 8) and 0xFF
                    val b = pixel and 0xFF
                    totalLum += (r + g + b) / 3
                    val peak = maxOf(r, g, b)
                    if (peak > maxChannel) maxChannel = peak
                    sampleCount++
                }
            }
            if (sampleCount == 0) return true
            val avgLum = totalLum.toFloat() / sampleCount.toFloat()
            avgLum < 5.5f && maxChannel <= 12
        } catch (_: Throwable) {
            false
        }
    }

    private fun acceptNonBlank(candidate: Bitmap?): Bitmap? {
        if (candidate == null || candidate.isRecycled || candidate.width <= 0 || candidate.height <= 0) {
            return null
        }
        if (isBitmapBlankOrBlack(candidate)) {
            try {
                candidate.recycle()
            } catch (_: Throwable) {
            }
            return null
        }
        return candidate
    }

    private fun decodeRetrieverFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        option: Int,
        widthPx: Int,
        heightPx: Int,
        scaled: Boolean
    ): Bitmap? {
        val raw = try {
            if (scaled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, option, widthPx, heightPx)
            } else {
                retriever.getFrameAtTime(timeUs, option)?.let { unscaled ->
                    downscaleIfNeeded(unscaled, widthPx, heightPx)
                }
            }
        } catch (_: Throwable) {
            null
        } ?: return null
        val normalized = ensureRgb565SoftwareBitmap(raw)
        return acceptNonBlank(normalized)
    }

    private fun extractViaMediaMetadataRetriever(
        context: Context,
        video: VideoItem,
        widthPx: Int,
        heightPx: Int,
        isVault: Boolean
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        var fis: FileInputStream? = null
        var pfd: ParcelFileDescriptor? = null
        var vaultDataSource: OnyxVaultMediaDataSource? = null
        try {
            val uriString = video.uri.toString()
            val resolvedFile = resolveReadableLocalFile(video)
            var dataSourceReady = false

            // For v2 header-locked `.oxv` Private Vault files, decode strictly in RAM via
            // OnyxVaultMediaDataSource (API 23+) with zero temp files written to disk.
            val headerLockedVaultId = if (isVault) {
                OnyxVaultHeaderLock.resolveHeaderLockedVaultId(
                    uri = video.uri,
                    filePath = resolvedFile?.absolutePath ?: video.path,
                    context = context
                )
            } else {
                null
            }
            if (headerLockedVaultId != null) {
                if (resolvedFile == null) return null
                dataSourceReady = try {
                    val ds = OnyxVaultMediaDataSource(resolvedFile, headerLockedVaultId)
                    vaultDataSource = ds
                    retriever.setDataSource(ds)
                    true
                } catch (_: Throwable) {
                    try {
                        vaultDataSource?.close()
                    } catch (_: Throwable) {
                    }
                    vaultDataSource = null
                    false
                }
                if (!dataSourceReady) return null
            }

            // For legacy Private Vault (.bin / extensionless) or direct local files, prefer a raw FileDescriptor
            // so MediaExtractor sniffs container headers (WEBM/MKV/MP4/AV1/VP9) without relying on file extension.
            if (!dataSourceReady && (isVault || !uriString.startsWith("content://", ignoreCase = true)) && resolvedFile != null) {
                dataSourceReady = try {
                    val stream = FileInputStream(resolvedFile)
                    fis = stream
                    val fd: FileDescriptor = stream.fd
                    retriever.setDataSource(fd)
                    true
                } catch (_: Throwable) {
                    try {
                        fis?.close()
                    } catch (_: Throwable) {
                    }
                    fis = null
                    false
                }

                if (!dataSourceReady) {
                    dataSourceReady = try {
                        val descriptor = ParcelFileDescriptor.open(resolvedFile, ParcelFileDescriptor.MODE_READ_ONLY)
                        pfd = descriptor
                        retriever.setDataSource(descriptor.fileDescriptor)
                        true
                    } catch (_: Throwable) {
                        try {
                            pfd?.close()
                        } catch (_: Throwable) {
                        }
                        pfd = null
                        false
                    }
                }
            }

            // Try setDataSource(context, uri) for content:// URIs (or fallback)
            if (!dataSourceReady && uriString.startsWith("content://", ignoreCase = true)) {
                dataSourceReady = try {
                    retriever.setDataSource(context, video.uri)
                    true
                } catch (_: Throwable) {
                    false
                }
            }

            // Fallback to ParcelFileDescriptor ("r") for scoped-storage / SAF / MediaStore URIs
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

            // Fallback to FileDescriptor / direct filesystem path for any remaining local files
            if (!dataSourceReady && resolvedFile != null) {
                dataSourceReady = try {
                    val stream = FileInputStream(resolvedFile)
                    fis = stream
                    val fd: FileDescriptor = stream.fd
                    retriever.setDataSource(fd)
                    true
                } catch (_: Throwable) {
                    try {
                        fis?.close()
                    } catch (_: Throwable) {
                    }
                    fis = null
                    false
                }
                if (!dataSourceReady) {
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
            val durationUs = durationMs * 1000L

            val oneSecUs = if (durationUs in 1L..1_499_999L) {
                (durationUs / 3L).coerceAtLeast(0L)
            } else {
                1_000_000L
            }
            val deepProbeUs = when {
                durationUs > 6_000_000L -> minOf(durationUs / 5L, 5_000_000L)
                durationUs > 2_000_000L -> durationUs / 2L
                else -> oneSecUs
            }

            // 1. Primary fast keyframe decode at 0L (4K WEBM / VP9 / AV1 / MKV / Vault)
            var bmp: Bitmap? = decodeRetrieverFrame(
                retriever, 0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, widthPx, heightPx, scaled = true
            )

            // 2. If null or all-black/blank, probe 1s with OPTION_NEXT_SYNC, OPTION_PREVIOUS_SYNC, and OPTION_CLOSEST_SYNC
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, oneSecUs, MediaMetadataRetriever.OPTION_NEXT_SYNC, widthPx, heightPx, scaled = true
                )
            }
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, oneSecUs, MediaMetadataRetriever.OPTION_PREVIOUS_SYNC, widthPx, heightPx, scaled = true
                )
            }
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, oneSecUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, widthPx, heightPx, scaled = true
                )
            }

            // 3. Deeper timestamp + unscaled frame fallback (bypasses OEM hardware-scaler black frames on 4K WEBM/VP9/AV1)
            if (bmp == null && deepProbeUs != oneSecUs) {
                bmp = decodeRetrieverFrame(
                    retriever, deepProbeUs, MediaMetadataRetriever.OPTION_NEXT_SYNC, widthPx, heightPx, scaled = true
                )
            }
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, oneSecUs, MediaMetadataRetriever.OPTION_NEXT_SYNC, widthPx, heightPx, scaled = false
                )
            }
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, deepProbeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, widthPx, heightPx, scaled = false
                )
            }
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, -1L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, widthPx, heightPx, scaled = false
                )
            }
            if (bmp == null) {
                bmp = decodeRetrieverFrame(
                    retriever, 0L, MediaMetadataRetriever.OPTION_CLOSEST, widthPx, heightPx, scaled = false
                )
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
                fis?.close()
            } catch (_: Throwable) {
            }
            try {
                pfd?.close()
            } catch (_: Throwable) {
            }
            try {
                vaultDataSource?.close()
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

    /**
     * Converts decoded video frames to software [Bitmap.Config.RGB_565] (2 bytes/px vs 4 bytes/px
     * for ARGB_8888). Video frames are opaque, so RGB_565 halves thumbnail RAM usage and doubles
     * RAM cache capacity with faster GPU texture uploads during 120Hz/144Hz scrolling.
     */
    private fun ensureRgb565SoftwareBitmap(source: Bitmap): Bitmap {
        if (source.isRecycled) return source
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE
        if (source.config == Bitmap.Config.RGB_565 && !isHardware) return source
        return try {
            val converted = source.copy(Bitmap.Config.RGB_565, false)
            if (converted != null) {
                if (converted !== source && !source.isRecycled) {
                    try {
                        source.recycle()
                    } catch (_: Throwable) {
                    }
                }
                converted
            } else if (isHardware) {
                val fallback = source.copy(Bitmap.Config.ARGB_8888, false)
                if (fallback != null && fallback !== source && !source.isRecycled) {
                    try {
                        source.recycle()
                    } catch (_: Throwable) {
                    }
                }
                fallback ?: source
            } else {
                source
            }
        } catch (_: Throwable) {
            source
        }
    }

    private fun finalizeDecodedBitmap(source: Bitmap, targetWidthPx: Int, targetHeightPx: Int): Bitmap? {
        var bmp = ensureRgb565SoftwareBitmap(source)
        bmp = fillScaleAndCenterCropIfNeeded(bmp, targetWidthPx, targetHeightPx)
        bmp = ensureRgb565SoftwareBitmap(bmp)
        return acceptNonBlank(bmp)
    }

    /**
     * Scales with `maxOf(targetW / w, targetH / h)` (Scale.FILL semantics) and center-crops to
     * exact target bounds so portrait screen recordings and wide 16:9 movies stay 1:1 sharp
     * without ever being crushed below the card's pixel width or height before cropping.
     */
    private fun fillScaleAndCenterCropIfNeeded(
        source: Bitmap,
        targetWidthPx: Int,
        targetHeightPx: Int
    ): Bitmap {
        if (source.isRecycled) return source
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0 || targetWidthPx <= 0 || targetHeightPx <= 0) return source
        if (srcW == targetWidthPx && srcH == targetHeightPx) return source

        val srcRatio = srcW.toFloat() / srcH.toFloat()
        val dstRatio = targetWidthPx.toFloat() / targetHeightPx.toFloat()

        // First center-crop the source to the exact target aspect ratio, avoiding excess decode
        // pixels and preventing any portrait/ultrawide axis from shrinking below target bounds.
        val cropW: Int
        val cropH: Int
        val cropLeft: Int
        val cropTop: Int
        if (srcRatio > dstRatio) {
            cropH = srcH
            cropW = (srcH * dstRatio).toInt().coerceIn(1, srcW)
            cropLeft = ((srcW - cropW) / 2).coerceAtLeast(0)
            cropTop = 0
        } else {
            cropW = srcW
            cropH = (srcW / dstRatio).toInt().coerceIn(1, srcH)
            cropLeft = 0
            cropTop = ((srcH - cropH) / 2).coerceAtLeast(0)
        }

        val cropped = if (cropW != srcW || cropH != srcH) {
            try {
                val c = Bitmap.createBitmap(source, cropLeft, cropTop, cropW, cropH)
                if (c !== source && !source.isRecycled) {
                    try {
                        source.recycle()
                    } catch (_: Throwable) {
                    }
                }
                c
            } catch (_: Throwable) {
                source
            }
        } else {
            source
        }

        // Only downscale if cropped source exceeds target bounds (never upscale small frames).
        if (cropped.width <= targetWidthPx && cropped.height <= targetHeightPx) return cropped
        return try {
            val scaled = Bitmap.createScaledBitmap(cropped, targetWidthPx, targetHeightPx, true)
            if (scaled !== cropped && !cropped.isRecycled) {
                try {
                    cropped.recycle()
                } catch (_: Throwable) {
                }
            }
            scaled
        } catch (_: Throwable) {
            cropped
        }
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
            if (scaled !== source && !source.isRecycled) {
                try {
                    source.recycle()
                } catch (_: Throwable) {
                }
            }
            scaled
        } catch (_: Throwable) {
            source
        }
    }

    private fun ensureDiskCacheDir(context: Context): File? {
        diskCacheDir?.let { existing ->
            if (isDiskIndexPopulated && existing.exists() && existing.isDirectory) {
                return existing
            }
        }
        return synchronized(diskInitLock) {
            try {
                val baseDir = context.noBackupFilesDir ?: context.filesDir
                val dir = File(baseDir, DISK_CACHE_DIR_NAME)
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                diskCacheDir = dir
                if (!isDiskIndexPopulated) {
                    cleanupLegacyCacheDirs(context, dir)
                    populateDiskFilenameIndex(dir)
                    isDiskIndexPopulated = true
                }
                if (dir.exists() && dir.isDirectory) dir else null
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun cleanupLegacyCacheDirs(context: Context, currentDir: File?) {
        try {
            val legacyV1 = File(context.cacheDir, LEGACY_CACHE_DIR_V1)
            if (legacyV1.exists()) {
                legacyV1.deleteRecursively()
            }
        } catch (_: Throwable) {
        }
        try {
            val legacyV3 = File(context.cacheDir, LEGACY_CACHE_DIR_V3)
            if (legacyV3.exists()) {
                legacyV3.deleteRecursively()
            }
        } catch (_: Throwable) {
        }
        try {
            currentDir?.listFiles()?.forEach { file ->
                if (file.isFile && (!file.name.startsWith(DISK_CACHE_VERSION_PREFIX) || file.name.endsWith(".tmp"))) {
                    file.delete()
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun populateDiskFilenameIndex(dir: File) {
        var totalBytes = 0L
        try {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith(DISK_CACHE_VERSION_PREFIX) && file.name.endsWith(".webp") && file.length() > 0L) {
                    cachedDiskFilenames.add(file.name)
                    totalBytes += file.length()
                }
            }
        } catch (_: Throwable) {
        }
        estimatedDiskCacheBytes.set(totalBytes)
    }

    private fun diskFileNameForKey(thumbKey: String): String {
        return "$DISK_CACHE_VERSION_PREFIX${sha256Hex(thumbKey)}.webp"
    }

    private fun diskFileForKey(dir: File, thumbKey: String): File {
        return File(dir, diskFileNameForKey(thumbKey))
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

    private fun readFromDiskCache(context: Context, thumbKey: String, resolvedDir: File? = null): Bitmap? {
        val dir = resolvedDir ?: ensureDiskCacheDir(context) ?: return null
        val fileName = diskFileNameForKey(thumbKey)
        if (!cachedDiskFilenames.contains(fileName)) return null
        val file = File(dir, fileName)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            cachedDiskFilenames.remove(fileName)
            return null
        }
        return try {
            val decodeOpts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                ?.let { ensureRgb565SoftwareBitmap(it) }
            if (decoded != null && decoded.width > 0 && decoded.height > 0 && !isBitmapBlankOrBlack(decoded)) {
                decoded.prepareToDraw()
                // Touch lastModified to maintain LRU recency without blocking
                try {
                    file.setLastModified(System.currentTimeMillis())
                } catch (_: Throwable) {
                }
                decoded
            } else {
                if (decoded != null && !decoded.isRecycled) {
                    try {
                        decoded.recycle()
                    } catch (_: Throwable) {
                    }
                }
                cachedDiskFilenames.remove(fileName)
                file.delete()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeToDiskCache(context: Context, thumbKey: String, bitmap: Bitmap) {
        val dir = ensureDiskCacheDir(context) ?: return
        val fileName = diskFileNameForKey(thumbKey)
        val targetFile = File(dir, fileName)
        val tmpFile = File(dir, "$fileName.${Thread.currentThread().id}.tmp")
        var writtenBytes = 0L
        try {
            val compressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(tmpFile).use { fos ->
                bitmap.compress(compressFormat, DISK_WEBP_QUALITY, fos)
                fos.flush()
            }
            val tmpLen = tmpFile.length()
            if (tmpLen > 0L) {
                val prevLen = if (targetFile.exists()) targetFile.length() else 0L
                if (prevLen > 0L) {
                    targetFile.delete()
                }
                if (tmpFile.renameTo(targetFile)) {
                    cachedDiskFilenames.add(fileName)
                    writtenBytes = tmpLen - prevLen
                } else {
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

        val currentEst = if (writtenBytes != 0L) {
            estimatedDiskCacheBytes.addAndGet(writtenBytes)
        } else {
            estimatedDiskCacheBytes.get()
        }
        val writeCount = diskWriteCounter.incrementAndGet()
        if (currentEst > MAX_DISK_CACHE_BYTES || writeCount % DISK_PRUNE_INTERVAL == 0) {
            pruneDiskCacheIfNeeded(dir)
        }
    }

    private fun pruneDiskCacheIfNeeded(dir: File) {
        if (!isPruneRunning.compareAndSet(false, true)) return
        try {
            val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".webp") } ?: return
            var totalBytes = 0L
            for (file in files) {
                totalBytes += file.length()
            }
            estimatedDiskCacheBytes.set(totalBytes)
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return

            val oldestFirst = files.sortedBy { it.lastModified() }
            for (file in oldestFirst) {
                if (totalBytes <= TARGET_DISK_TRIM_BYTES) break
                val len = file.length()
                if (file.delete()) {
                    cachedDiskFilenames.remove(file.name)
                    totalBytes -= len
                }
            }
            estimatedDiskCacheBytes.set(totalBytes.coerceAtLeast(0L))
        } catch (_: Throwable) {
        } finally {
            isPruneRunning.set(false)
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
            val fileName = diskFileNameForKey(key)
            cachedDiskFilenames.remove(fileName)
            if (dir != null) {
                try {
                    File(dir, fileName).delete()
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
