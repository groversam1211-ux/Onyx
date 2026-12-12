package com.example.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.VideoFolder
import com.example.model.VideoItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal fun computeThumbnailCacheSizeKb(maxMemoryBytes: Long): Int {
    val maxMemoryKb = (maxMemoryBytes / 1024L).toInt().coerceAtLeast(1)
    return (maxMemoryKb / 10).coerceIn(8 * 1024, 64 * 1024)
}

object VideoThumbnailCache {
    private const val MAX_THUMB_WIDTH = 320
    private const val MAX_THUMB_HEIGHT = 180

    private val cacheSizeKb: Int = computeThumbnailCacheSizeKb(Runtime.getRuntime().maxMemory())

    private val imageBitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val activeCacheKeys = ConcurrentHashMap.newKeySet<String>()

    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)

        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: Bitmap,
            newValue: Bitmap?
        ) {
            if (newValue == null) {
                imageBitmapCache.remove(key)
                activeCacheKeys.remove(key)
            }
        }
    }

    // Deduplicate concurrent thumbnail decodes for the same unique video key during fast 144Hz scrolling
    private val inFlightLoads = ConcurrentHashMap<String, CompletableDeferred<Bitmap>>()

    // Cap concurrent video frame decodes on Dispatchers.IO so fast flings never thrash low-RAM devices
    private val decodeSemaphore = Semaphore(permits = 3)

    /**
     * Strictly unique per-file cache key combining full path/URI, size, and lastModified timestamp
     * so recycled list slots or reused IDs can NEVER resolve another video's bitmap.
     */
    fun cacheKeyFor(video: VideoItem): String {
        val primaryIdentity = video.path.takeIf { it.isNotBlank() } ?: video.uri.toString()
        return "$primaryIdentity|${video.uri}|${video.sizeBytes}|${video.dateModifiedSec}"
    }

    fun getCached(uriString: String): Bitmap? = bitmapCache.get(uriString)

    fun getCached(video: VideoItem): Bitmap? = bitmapCache.get(cacheKeyFor(video))

    fun getCachedById(id: Long): Bitmap? = null

    fun getCachedImageBitmap(uriString: String): ImageBitmap? {
        imageBitmapCache[uriString]?.let { return it }
        val bmp = bitmapCache.get(uriString) ?: return null
        return bmp.asImageBitmap().also { imageBitmapCache[uriString] = it }
    }

    fun getCachedImageBitmap(video: VideoItem): ImageBitmap? =
        getCachedImageBitmap(cacheKeyFor(video))

    fun getCachedImageBitmapById(id: Long): ImageBitmap? = null

    suspend fun loadThumbnailImageBitmap(context: Context, video: VideoItem): ImageBitmap {
        val cacheKey = cacheKeyFor(video)
        getCachedImageBitmap(cacheKey)?.let { return it }
        val bmp = loadThumbnail(context, video)
        return imageBitmapCache[cacheKey] ?: bmp.asImageBitmap()
    }

    fun evictVideo(video: VideoItem) {
        val exactKey = cacheKeyFor(video)
        bitmapCache.remove(exactKey)
        imageBitmapCache.remove(exactKey)
        activeCacheKeys.remove(exactKey)
        evict(video.uri.toString())
        if (video.path.isNotBlank()) {
            evict(video.path)
        }
    }

    fun evict(uriString: String, id: Long = 0L) {
        if (uriString.isBlank()) return
        bitmapCache.remove(uriString)
        imageBitmapCache.remove(uriString)
        activeCacheKeys.remove(uriString)

        val matchingKeys = activeCacheKeys.filter { key ->
            key == uriString || key.startsWith("$uriString|") || key.contains("|$uriString|")
        }
        matchingKeys.forEach { key ->
            bitmapCache.remove(key)
            imageBitmapCache.remove(key)
            activeCacheKeys.remove(key)
        }
    }

    fun trimHalf() {
        val currentKb = bitmapCache.size()
        if (currentKb > 0) {
            bitmapCache.trimToSize(currentKb / 2)
        }
    }

    private fun downscaleIfNeeded(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= MAX_THUMB_WIDTH && h <= MAX_THUMB_HEIGHT) return source
        val scale = minOf(MAX_THUMB_WIDTH.toFloat() / w.toFloat(), MAX_THUMB_HEIGHT.toFloat() / h.toFloat())
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            if (scaled !== source) {
                source.recycle()
            }
            scaled
        } catch (_: Exception) {
            source
        }
    }

    suspend fun loadThumbnail(context: Context, video: VideoItem): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = cacheKeyFor(video)
        val uriString = video.uri.toString()
        bitmapCache.get(cacheKey)?.let { return@withContext it }

        // Join an already in-flight decode for this exact unique video key instead of running duplicate I/O
        val newDeferred = CompletableDeferred<Bitmap>()
        val existingDeferred = inFlightLoads.putIfAbsent(cacheKey, newDeferred)
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        try {
            val extracted: Bitmap? = decodeSemaphore.withPermit {
                // Re-check cache after acquiring semaphore permit in case another coroutine already decoded it
                bitmapCache.get(cacheKey)?.let { return@withPermit it }

                try {
                    var bmp: Bitmap? = null
                    // 1. Prefer Android 10+ ContentResolver.loadThumbnail at compact 320x180 dimensions
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uriString.startsWith("content://")) {
                        try {
                            bmp = context.contentResolver.loadThumbnail(
                                video.uri,
                                Size(MAX_THUMB_WIDTH, MAX_THUMB_HEIGHT),
                                null
                            )
                        } catch (_: Exception) {
                        }
                    }
                    // 2. Fallback to MediaStore.Video.Thumbnails for local MediaStore IDs
                    if (bmp == null && video.id > 0L && uriString.startsWith("content://media")) {
                        @Suppress("DEPRECATION")
                        try {
                            bmp = MediaStore.Video.Thumbnails.getThumbnail(
                                context.contentResolver,
                                video.id,
                                MediaStore.Video.Thumbnails.MINI_KIND,
                                null
                            )
                        } catch (_: Exception) {
                        }
                    }
                    // 3. Fallback to MediaMetadataRetriever with scaled frame decoding to prevent full-4K bitmap OOMs
                    if (bmp == null && (uriString.startsWith("file://") || uriString.startsWith("content://"))) {
                        val retriever = MediaMetadataRetriever()
                        try {
                            if (uriString.startsWith("file://")) {
                                retriever.setDataSource(video.uri.path)
                            } else {
                                retriever.setDataSource(context, video.uri)
                            }
                            val frameTimeUs = if (video.lastPositionMs > 1000L) {
                                video.lastPositionMs * 1000L
                            } else {
                                1_000_000L
                            }
                            bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                                retriever.getScaledFrameAtTime(
                                    frameTimeUs,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    MAX_THUMB_WIDTH,
                                    MAX_THUMB_HEIGHT
                                ) ?: retriever.getScaledFrameAtTime(
                                    0L,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    MAX_THUMB_WIDTH,
                                    MAX_THUMB_HEIGHT
                                )
                            } else {
                                retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    ?: retriever.getFrameAtTime(0L)
                            }
                        } catch (_: Exception) {
                        } finally {
                            try {
                                retriever.release()
                            } catch (_: Exception) {
                            }
                        }
                    }
                    bmp?.let { downscaleIfNeeded(it) }
                } catch (_: Exception) {
                    null
                }
            }

            val finalBitmap = if (extracted != null) {
                activeCacheKeys.add(cacheKey)
                imageBitmapCache[cacheKey] = extracted.asImageBitmap()
                bitmapCache.put(cacheKey, extracted)
                extracted
            } else {
                // Never poison memory cache with a monochrome placeholder on transient MediaStore locks
                generateMonochromeOnyxPlaceholder(video)
            }
            newDeferred.complete(finalBitmap)
            finalBitmap
        } catch (t: Throwable) {
            newDeferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightLoads.remove(cacheKey, newDeferred)
        }
    }

    private fun generateMonochromeOnyxPlaceholder(video: VideoItem): Bitmap {
        val w = MAX_THUMB_WIDTH
        val h = MAX_THUMB_HEIGHT
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF101012.toInt(), 0xFF1A1A1E.toInt(), 0xFF121215.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle monochrome film frame border & center play glyph
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x26FFFFFF
        }
        canvas.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), 12f, 12f, borderPaint)

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x22FFFFFF
        }
        val cx = w / 2f
        val cy = h / 2f
        canvas.drawCircle(cx, cy, 20f, circlePaint)
        return bmp
    }
}

@Composable
fun NetworkStreamThumbnail(
    entry: CustomStreamEntry,
    modifier: Modifier = Modifier
) {
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = entry.uriString, key2 = entry.thumbnailUrl) {
        value = withContext(Dispatchers.IO) {
            try {
                val thumbUrl = entry.thumbnailUrl.trim()
                if (thumbUrl.isNotBlank()) {
                    val conn = (java.net.URL(thumbUrl).openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 2500
                        readTimeout = 2500
                        instanceFollowRedirects = true
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            android.graphics.BitmapFactory.decodeStream(conn.inputStream)
                        } else null
                    } finally {
                        conn.disconnect()
                    }
                } else null
            } catch (_: Exception) {
                null
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF141418))
    ) {
        val loaded = bmp
        if (loaded != null) {
            val imageBmp = androidx.compose.runtime.remember(loaded) { loaded.asImageBitmap() }
            Image(
                bitmap = imageBmp,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "STREAM",
                color = Color(0xFFA1A1AA),
                fontSize = 9.sp
            )
        }
    }
}

class VideoLibraryScanner(
    private val context: Context,
    private val prefs: NocturnePrefs
) {
    suspend fun scanFullLibrary(): List<VideoItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<VideoItem>()
        val globalSettings = prefs.globalSettings
        val newThresholdSec = globalSettings.newTagPeriod.durationSeconds
        val enabledExts = globalSettings.enabledFileExtensions
        val deletedUris = prefs.deletedVideoUris
        val vaultHiddenUris = prefs.vaultHiddenUris

        // Clean up any legacy demo file if present from older builds
        try {
            val legacyFile = File(context.filesDir, "nocturne_oled_120hz_demo.mp4")
            if (legacyFile.exists()) {
                legacyFile.delete()
            }
        } catch (_: Exception) {
        }

        // 1. Query Android MediaStore.Video.Media.EXTERNAL_CONTENT_URI for 100% real local videos
        try {
            val baseProjection = mutableListOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.BUCKET_ID,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.MIME_TYPE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                baseProjection.add(MediaStore.Video.Media.RELATIVE_PATH)
            }

            val sortOrderSql = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                baseProjection.toTypedArray(),
                null,
                null,
                sortOrderSql
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val uriString = uri.toString()
                    if (uriString in deletedUris || uriString in vaultHiddenUris) continue

                    val displayName = cursor.getString(nameCol) ?: "Video_$id.mp4"
                    val ext = displayName.substringAfterLast('.', "mp4").lowercase()
                    if (enabledExts.isNotEmpty() && ext !in enabledExts) continue

                    val defaultTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val title = prefs.getCustomVideoTitle(uriString) ?: defaultTitle
                    val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val addedSec = cursor.getLong(addedCol)
                    val modSec = cursor.getLong(modCol).takeIf { it > 0L } ?: addedSec
                    val width = cursor.getInt(widthCol).takeIf { it > 0 } ?: 1920
                    val height = cursor.getInt(heightCol).takeIf { it > 0 } ?: 1080
                    val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) else null
                    val bucketName = cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() }
                        ?: relativePath?.trim('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                        ?: "Internal Storage"
                    val bucketId = cursor.getString(bucketIdCol) ?: bucketName.lowercase()
                    val path = cursor.getString(dataCol)
                        ?: if (!relativePath.isNullOrBlank()) "/storage/emulated/0/$relativePath$displayName"
                        else "/storage/emulated/0/$bucketName/$displayName"
                    if (path.contains("/.onyx_vault/") || path in vaultHiddenUris) continue
                    val mime = cursor.getString(mimeCol) ?: "video/mp4"

                    val saved = prefs.getVideoProgress(uriString)
                    results.add(
                        VideoItem(
                            id = id,
                            uri = uri,
                            title = title,
                            displayName = displayName,
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            dateAddedSec = addedSec,
                            dateModifiedSec = modSec,
                            width = width,
                            height = height,
                            frameRate = 60f,
                            bucketId = bucketId,
                            bucketName = bucketName,
                            path = path,
                            mimeType = mime,
                            lastPositionMs = saved?.positionMs ?: 0L,
                            watchCount = saved?.watchCount ?: 0,
                            lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
                            isSampleStream = false,
                            explicitWatched = saved?.explicitWatched,
                            newThresholdSeconds = newThresholdSec
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet; handled by UI permission state
        } catch (_: Exception) {
        }

        // 2. Load any user-imported local files only (NEVER inject "URL Streams" or http/https network URLs into local library)
        prefs.getCustomStreams().forEachIndexed { idx, entry ->
            val isNetworkUrl = entry.uriString.startsWith("http://", ignoreCase = true) ||
                entry.uriString.startsWith("https://", ignoreCase = true) ||
                entry.folderName.equals("URL Streams", ignoreCase = true)
            if (isNetworkUrl) return@forEachIndexed
            if (entry.uriString in deletedUris || entry.uriString in vaultHiddenUris || entry.uriString.contains("/.onyx_vault/")) return@forEachIndexed
            if (results.any { it.uri.toString() == entry.uriString }) return@forEachIndexed
            val saved = prefs.getVideoProgress(entry.uriString)
            val customTitle = prefs.getCustomVideoTitle(entry.uriString) ?: entry.title
            results.add(
                VideoItem(
                    id = 800_000L + idx,
                    uri = Uri.parse(entry.uriString),
                    title = customTitle,
                    displayName = "${customTitle}.mp4",
                    durationMs = saved?.durationMs?.takeIf { it > 0L } ?: entry.durationMs,
                    sizeBytes = entry.sizeBytes,
                    dateAddedSec = entry.addedSec,
                    dateModifiedSec = entry.addedSec,
                    width = entry.width,
                    height = entry.height,
                    frameRate = entry.frameRate,
                    bucketId = entry.folderName.lowercase().replace(" ", "_"),
                    bucketName = entry.folderName,
                    path = entry.uriString,
                    mimeType = "video/mp4",
                    lastPositionMs = saved?.positionMs ?: 0L,
                    watchCount = saved?.watchCount ?: 0,
                    lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
                    isSampleStream = false,
                    explicitWatched = saved?.explicitWatched,
                    newThresholdSeconds = newThresholdSec
                )
            )
        }

        results
    }

    suspend fun importPickedVideo(uri: Uri, folderName: String = "Picked Videos"): VideoItem? = withContext(Dispatchers.IO) {
        try {
            var displayName = "Local_Video.mp4"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
                }
            }
            var durationMs = 0L
            var width = 1920
            var height = 1080
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1920
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1080
                retriever.release()
            } catch (_: Exception) {
            }

            val title = displayName.substringBeforeLast('.')
            val nowSec = System.currentTimeMillis() / 1000L
            val entry = CustomStreamEntry(
                uriString = uri.toString(),
                title = title,
                folderName = folderName,
                durationMs = durationMs,
                width = width,
                height = height,
                frameRate = 60f,
                sizeBytes = sizeBytes,
                addedSec = nowSec
            )
            prefs.addCustomStream(entry)
            VideoItem(
                id = System.currentTimeMillis(),
                uri = uri,
                title = title,
                displayName = displayName,
                durationMs = durationMs,
                sizeBytes = sizeBytes,
                dateAddedSec = nowSec,
                dateModifiedSec = nowSec,
                width = width,
                height = height,
                frameRate = 60f,
                bucketId = folderName.lowercase().replace(" ", "_"),
                bucketName = folderName,
                path = uri.toString(),
                mimeType = "video/mp4",
                isSampleStream = false
            )
        } catch (_: Exception) {
            null
        }
    }

    fun groupIntoFolders(videos: List<VideoItem>, lastPlayedUri: String?): List<VideoFolder> {
        return videos
            .groupBy { it.bucketId to it.bucketName }
            .map { (bucketPair, folderVideos) ->
                val (bucketId, bucketName) = bucketPair
                val samplePath = folderVideos.firstOrNull()?.path?.substringBeforeLast('/')
                    ?: "/storage/emulated/0/$bucketName"
                VideoFolder(
                    bucketId = bucketId,
                    name = bucketName,
                    path = samplePath,
                    videos = folderVideos,
                    containsLastPlayed = lastPlayedUri != null && folderVideos.any { it.uri.toString() == lastPlayedUri }
                )
            }
    }

    fun sortVideos(videos: List<VideoItem>, field: SortField, order: SortOrder): List<VideoItem> {
        val comparator: Comparator<VideoItem> = when (field) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE -> compareBy { it.dateModifiedSec }
            SortField.PLAYED_TIME -> compareBy { it.lastPlayedTimestamp }
            SortField.STATUS -> compareBy { it.watchStatus.ordinal }
            SortField.LENGTH -> compareBy { it.durationMs }
            SortField.SIZE -> compareBy { it.sizeBytes }
            SortField.RESOLUTION -> compareBy { it.resolutionPixels }
            SortField.FRAME_RATE -> compareBy { it.frameRate }
            SortField.VIDEO_COUNT -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        }
        return if (order == SortOrder.OLDEST_FIRST) {
            videos.sortedWith(comparator)
        } else {
            videos.sortedWith(comparator.reversed())
        }
    }

    fun sortFolders(folders: List<VideoFolder>, field: SortField, order: SortOrder): List<VideoFolder> {
        val comparator: Comparator<VideoFolder> = when (field) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.DATE -> compareBy { it.newestModifiedSec }
            SortField.SIZE -> compareBy { it.totalSizeBytes }
            SortField.VIDEO_COUNT -> compareBy { it.videoCount }
            SortField.LENGTH -> compareBy { it.videos.sumOf { v -> v.durationMs } }
            SortField.PLAYED_TIME -> compareBy { it.videos.maxOfOrNull { v -> v.lastPlayedTimestamp } ?: 0L }
            else -> compareBy { it.videoCount }
        }
        return if (order == SortOrder.OLDEST_FIRST) {
            folders.sortedWith(comparator)
        } else {
            folders.sortedWith(comparator.reversed())
        }
    }
}
