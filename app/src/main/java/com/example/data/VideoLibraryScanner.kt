package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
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
import com.example.model.NocturneGlobalSettings
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.normalizeFolderPath
import com.example.player.OnyxMp4BoxProber
import java.util.Arrays
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.file.FileVisitOption
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.EnumSet
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext

internal fun computeThumbnailCacheSizeKb(maxMemoryBytes: Long): Int {
    return computeOnyxThumbMemoryCacheKb(
        maxMemoryBytes = maxMemoryBytes,
        percent = 12,
        minKb = 12 * 1024,
        maxKb = 64 * 1024
    )
}

/**
 * Compatibility facade delegating all thumbnail caching, eviction, and loading to [OnyxThumbnailLoader].
 */
object VideoThumbnailCache {
    fun cacheKeyFor(
        video: VideoItem,
        widthPx: Int = OnyxThumbnailLoader.DEFAULT_WIDTH_PX,
        heightPx: Int = OnyxThumbnailLoader.DEFAULT_HEIGHT_PX
    ): String = OnyxThumbnailLoader.thumbKeyFor(video, widthPx, heightPx)

    fun getCached(uriString: String): Bitmap? = OnyxThumbnailLoader.getBitmapByRawKey(uriString)

    fun getCached(video: VideoItem): Bitmap? = OnyxThumbnailLoader.getBitmapFromMemory(video)

    fun getCachedById(id: Long): Bitmap? = null

    fun getCachedImageBitmap(uriString: String): ImageBitmap? =
        OnyxThumbnailLoader.getImageBitmapByRawKey(uriString)

    fun getCachedImageBitmap(video: VideoItem): ImageBitmap? =
        OnyxThumbnailLoader.getFromMemory(video)

    fun getCachedImageBitmapById(id: Long): ImageBitmap? = null

    suspend fun loadThumbnailImageBitmap(
        context: Context,
        video: VideoItem,
        widthPx: Int = OnyxThumbnailLoader.DEFAULT_WIDTH_PX,
        heightPx: Int = OnyxThumbnailLoader.DEFAULT_HEIGHT_PX,
        isVault: Boolean = OnyxThumbnailLoader.isVaultVideo(video)
    ): ImageBitmap? = OnyxThumbnailLoader.loadThumbnail(context, video, widthPx, heightPx, isVault)

    suspend fun loadThumbnail(
        context: Context,
        video: VideoItem,
        widthPx: Int = OnyxThumbnailLoader.DEFAULT_WIDTH_PX,
        heightPx: Int = OnyxThumbnailLoader.DEFAULT_HEIGHT_PX,
        isVault: Boolean = OnyxThumbnailLoader.isVaultVideo(video)
    ): Bitmap? = OnyxThumbnailLoader.loadThumbnailBitmap(context, video, widthPx, heightPx, isVault)

    fun evictVideo(video: VideoItem) = OnyxThumbnailLoader.evictVideo(video)

    fun evict(uriString: String, id: Long = 0L) = OnyxThumbnailLoader.evict(uriString)

    fun clearVaultMemoryCache() = OnyxThumbnailLoader.clearVaultMemoryCache()

    fun trimHalf() = OnyxThumbnailLoader.trimHalf()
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
                filterQuality = FilterQuality.High,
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
    data class MediaStoreSignature(
        val generation: Long,
        val count: Int,
        val maxDateModified: Long,
        val maxId: Long
    )

    data class FastVaultScanResult(
        val videos: List<VideoItem>,
        val headerLockedByUri: Map<String, String>
    )

    data class UnindexedSupplementResult(
        val regularVideos: List<VideoItem>,
        val hiddenNomediaVideos: List<VideoItem>,
        val newlyDiscoveredPathsToIndex: List<Pair<String, String>>
    )

    /**
     * Ultra-lightweight (~1-3ms) MediaStore change probe comparing OS MediaStore generation
     * (API 30+), video count, max DATE_MODIFIED, and max _ID so ON_RESUME skips redundant full
     * rescans whenever nothing changed on disk.
     */
    suspend fun queryMediaStoreSignature(): MediaStoreSignature? = withContext(Dispatchers.IO) {
        try {
            val generation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    MediaStore.getGeneration(context, MediaStore.VOLUME_EXTERNAL)
                } catch (_: Exception) {
                    -1L
                }
            } else {
                -1L
            }
            var count = 0
            var maxDateModified = 0L
            var maxId = 0L
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                SIGNATURE_PROJECTION,
                NON_EMPTY_VIDEO_SELECTION,
                null,
                null
            )?.use { cursor ->
                count = cursor.count
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    if (idCol >= 0) {
                        val id = cursor.getLong(idCol)
                        if (id > maxId) maxId = id
                    }
                    if (modCol >= 0) {
                        val mod = cursor.getLong(modCol)
                        if (mod > maxDateModified) maxDateModified = mod
                    }
                }
            } ?: return@withContext null

            MediaStoreSignature(
                generation = generation,
                count = count,
                maxDateModified = maxDateModified,
                maxId = maxId
            )
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun scanFullLibrary(): List<VideoItem> = withContext(Dispatchers.IO) {
        val globalSettings = prefs.globalSettings
        val newThresholdSec = globalSettings.newTagPeriod.durationSeconds
        val enabledExts = globalSettings.enabledFileExtensions
        val deletedUris = prefs.deletedVideoUris
        val vaultHiddenUris = prefs.vaultHiddenUris
        OnyxVideoMetadataCache.ensureLoaded(context)
        val savedProgressMap = prefs.getAllSavedProgressMap()
        val customTitlesMap = prefs.getCustomVideoTitlesSnapshot()
        val hasCustomTitles = customTitlesMap.isNotEmpty()
        val checkExtensions = enabledExts.isNotEmpty()

        // Clean up any legacy demo file at most once per process
        if (!hasCheckedLegacyDemoFile) {
            hasCheckedLegacyDemoFile = true
            try {
                val legacyFile = File(context.filesDir, "nocturne_oled_120hz_demo.mp4")
                if (legacyFile.exists()) {
                    legacyFile.delete()
                }
            } catch (_: Exception) {
            }
        }

        val results = ArrayList<VideoItem>(128)
        val seenUriStrings = HashSet<String>(192)
        val seenNormalizedPaths = HashSet<String>(192)

        // 1. Fast MediaStore query with strict minimal projection & SQL SIZE > 0 filter
        // Zero File.exists(), zero File.canonicalPath, zero MediaMetadataRetriever, zero per-row JSON parsing!
        try {
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MINIMAL_PROJECTION_Q_PLUS
            } else {
                MINIMAL_PROJECTION_LEGACY
            }

            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                NON_EMPTY_VIDEO_SELECTION,
                null,
                SORT_ORDER_DATE_MODIFIED_DESC
            )?.use { cursor ->
                if (cursor.count > results.size) {
                    results.ensureCapacity(cursor.count + 16)
                }
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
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
                    val dotIdx = displayName.lastIndexOf('.')
                    val ext = if (dotIdx > 0 && dotIdx < displayName.lastIndex) {
                        displayName.substring(dotIdx + 1).lowercase(Locale.US)
                    } else {
                        "mp4"
                    }
                    if (checkExtensions && ext !in enabledExts) continue

                    val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) else null
                    val bucketName = cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() }
                        ?: relativePath?.trim('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                        ?: "Internal Storage"
                    val bucketId = cursor.getString(bucketIdCol)?.trim()?.takeIf { it.isNotEmpty() }
                        ?: bucketName.lowercase(Locale.US)
                    val rawPath = cursor.getString(dataCol)
                        ?: if (!relativePath.isNullOrBlank()) "/storage/emulated/0/$relativePath$displayName"
                        else "/storage/emulated/0/$bucketName/$displayName"
                    val path = normalizeFolderPath(rawPath).ifBlank { rawPath }
                    if (OnyxVaultHeaderLock.isVaultPath(path) || path in vaultHiddenUris) continue
                    val normPathKey = path.lowercase(Locale.US)
                    if (!seenUriStrings.add(uriString)) continue
                    if (normPathKey.isNotEmpty() && !seenNormalizedPaths.add(normPathKey)) continue

                    val defaultTitle = if (dotIdx > 0) displayName.substring(0, dotIdx) else displayName
                    val title = if (hasCustomTitles) {
                        customTitlesMap[prefs.customTitleKeyFor(uriString)] ?: defaultTitle
                    } else {
                        defaultTitle
                    }
                    val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val modSec = cursor.getLong(modCol).coerceAtLeast(0L)
                    val width = cursor.getInt(widthCol).takeIf { it > 0 } ?: 1920
                    val height = cursor.getInt(heightCol).takeIf { it > 0 } ?: 1080
                    val mime = cursor.getString(mimeCol) ?: "video/mp4"

                    val cachedHeal = OnyxVideoMetadataCache.getLatestByPathAndSize(path, sizeBytes)
                    val healedDurMs = when {
                        cachedHeal != null && cachedHeal.durationMs > durationMs + 5_000L -> cachedHeal.durationMs
                        durationMs <= 0L && cachedHeal != null && cachedHeal.durationMs > 0L -> cachedHeal.durationMs
                        else -> durationMs
                    }
                    val healedFps = cachedHeal?.frameRate?.takeIf { it in 1f..240f } ?: 0f

                    val saved = savedProgressMap[uriString]
                    results.add(
                        VideoItem(
                            id = id,
                            uri = uri,
                            title = title,
                            displayName = displayName,
                            durationMs = healedDurMs,
                            sizeBytes = sizeBytes,
                            dateAddedSec = modSec,
                            dateModifiedSec = modSec,
                            width = width,
                            height = height,
                            frameRate = healedFps,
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
            if (entry.uriString in deletedUris || entry.uriString in vaultHiddenUris || OnyxVaultHeaderLock.isVaultPath(entry.uriString)) return@forEachIndexed
            if (!seenUriStrings.add(entry.uriString)) return@forEachIndexed
            val saved = savedProgressMap[entry.uriString]
            val customTitle = if (hasCustomTitles) {
                customTitlesMap[prefs.customTitleKeyFor(entry.uriString)] ?: entry.title
            } else {
                entry.title
            }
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
                    bucketId = entry.folderName.lowercase(Locale.US).replace(" ", "_"),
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

    /**
     * Instant (<50ms) Private Vault scanner built from fast `File.listFiles()` metadata, persisted
     * [VaultMediaEntry] records, and [OnyxVideoMetadataCache] — NEVER runs `MediaMetadataRetriever`
     * synchronously while opening or refreshing the Vault.
     */
    suspend fun scanVaultVideosFast(
        rawVideos: List<VideoItem>,
        lockedVaultUris: Set<String>,
        newThresholdSec: Long
    ): FastVaultScanResult = withContext(Dispatchers.IO) {
        OnyxVideoMetadataCache.ensureLoaded(context)
        val vaultEntries = prefs.getVaultMediaEntries()
        val savedProgressMap = prefs.getAllSavedProgressMap()
        val vaultOriginalUris = HashSet<String>(vaultEntries.size * 2 + 4)
        val vaultOriginalPaths = HashSet<String>(vaultEntries.size * 2 + 4)
        val headerLockedByUri = HashMap<String, String>(vaultEntries.size * 2 + 4)

        // Single fast directory listing for both primary `.OnyxVault` and legacy `.onyx_vault`
        val diskFilesByPath = HashMap<String, File>(vaultEntries.size * 2 + 16)
        val primaryDir = OnyxVaultHeaderLock.primaryVaultDir()
        val legacyDir = OnyxVaultHeaderLock.legacyVaultDir(context)
        for (dir in listOf(primaryDir, legacyDir)) {
            val children = try {
                dir.listFiles()
            } catch (_: Exception) {
                null
            } ?: continue
            for (child in children) {
                if (!child.isFile) continue
                val nameLower = child.name.lowercase(Locale.US)
                if (nameLower == ".nomedia" || nameLower == "vault_metadata.json" || nameLower.endsWith(".tmp")) {
                    continue
                }
                diskFilesByPath[child.absolutePath] = child
            }
        }

        val items = ArrayList<VideoItem>(vaultEntries.size + 8)
        val seenUris = HashSet<String>(vaultEntries.size * 2 + 16)

        for (entry in vaultEntries) {
            if (entry.originalUriString.isNotBlank()) vaultOriginalUris.add(entry.originalUriString)
            if (entry.originalPath.isNotBlank()) vaultOriginalPaths.add(entry.originalPath)

            val listedFile = entry.vaultFilePath.takeIf { it.isNotBlank() }?.let { diskFilesByPath[it] }
            val vaultFile = listedFile ?: entry.vaultFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
            val hasDiskFile = listedFile != null || (vaultFile != null && vaultFile.exists())
            val playUri = if (hasDiskFile && vaultFile != null) {
                Uri.fromFile(vaultFile)
            } else {
                Uri.parse(entry.originalUriString)
            }
            val playUriStr = playUri.toString()
            if (!seenUris.add(playUriStr)) continue

            val effectivePath = entry.vaultFilePath.ifBlank { entry.originalPath }
            val diskSize = if (hasDiskFile && vaultFile != null) {
                try { vaultFile.length().takeIf { it > 0L } } catch (_: Exception) { null }
            } else null
            val effectiveSize = diskSize ?: entry.sizeBytes

            val diskLastModMs = if (hasDiskFile && vaultFile != null) {
                try { vaultFile.lastModified().takeIf { it > 0L } } catch (_: Exception) { null }
            } else null
            val effectiveModifiedSec = (diskLastModMs?.div(1000L))
                ?: entry.dateModifiedSec.takeIf { it > 0L }
                ?: entry.dateAddedSec

            val cachedMeta = if (effectivePath.isNotBlank() && effectiveSize > 0L) {
                OnyxVideoMetadataCache.get(
                    path = effectivePath,
                    sizeBytes = effectiveSize,
                    lastModifiedMs = diskLastModMs ?: (effectiveModifiedSec * 1000L)
                )
            } else null

            val resolvedDurationMs = entry.durationMs.takeIf { it > 0L }
                ?: cachedMeta?.durationMs?.takeIf { it > 0L }
                ?: 0L
            val resolvedWidth = entry.width.takeIf { it > 0 }
                ?: cachedMeta?.width?.takeIf { it > 0 }
                ?: 0
            val resolvedHeight = entry.height.takeIf { it > 0 }
                ?: cachedMeta?.height?.takeIf { it > 0 }
                ?: 0
            val resolvedFps = cachedMeta?.frameRate?.takeIf { it in 1f..240f } ?: 0f

            if (entry.isHeaderLocked && effectivePath.isNotBlank()) {
                val vaultId = entry.id.ifBlank { File(effectivePath).nameWithoutExtension }
                if (vaultId.isNotBlank()) {
                    headerLockedByUri[playUriStr] = vaultId
                }
            }

            val uniqueIdentity = effectivePath.ifBlank { entry.originalUriString }
            val stableVaultId = (fnv1a64(uniqueIdentity) and Long.MAX_VALUE).coerceAtLeast(1_000_000_000L)
            val saved = savedProgressMap[entry.originalUriString] ?: savedProgressMap[playUriStr]

            items.add(
                VideoItem(
                    id = stableVaultId,
                    uri = playUri,
                    title = entry.title,
                    displayName = entry.originalFileName,
                    durationMs = resolvedDurationMs,
                    sizeBytes = effectiveSize,
                    dateAddedSec = entry.dateAddedSec,
                    dateModifiedSec = effectiveModifiedSec,
                    width = resolvedWidth,
                    height = resolvedHeight,
                    frameRate = resolvedFps,
                    bucketId = entry.originalBucketId,
                    bucketName = entry.originalBucketName,
                    path = effectivePath,
                    mimeType = entry.mimeType,
                    lastPositionMs = saved?.positionMs ?: 0L,
                    watchCount = saved?.watchCount ?: 0,
                    lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
                    isSampleStream = false,
                    explicitWatched = saved?.explicitWatched,
                    newThresholdSeconds = newThresholdSec
                )
            )
        }

        // Include any locked URI references still present in rawVideos without a relocated VaultMediaEntry
        for (video in rawVideos) {
            val u = video.uri.toString()
            if ((u in lockedVaultUris || video.path in lockedVaultUris) &&
                u !in vaultOriginalUris &&
                video.path !in vaultOriginalPaths &&
                seenUris.add(u)
            ) {
                items.add(
                    if (video.newThresholdSeconds == newThresholdSec) video
                    else video.copy(newThresholdSeconds = newThresholdSec)
                )
            }
        }

        FastVaultScanResult(
            videos = items,
            headerLockedByUri = headerLockedByUri
        )
    }

    /**
     * Probes missing duration/resolution for a single Private Vault video on a bounded IO thread
     * (supports both 4 KB header-locked `.oxv` via RAM-only [OnyxVaultMediaDataSource] and
     * legacy unscrambled files), and persists the result into [OnyxVideoMetadataCache].
     */
    suspend fun probeVaultVideoMetadata(
        video: VideoItem,
        headerLockedVaultId: String?
    ): VideoItem? = withContext(Dispatchers.IO) {
        if (video.path.isBlank()) return@withContext null
        val file = File(video.path)
        if (!file.exists() || !file.isFile || !file.canRead()) return@withContext null
        val sizeBytes = file.length().coerceAtLeast(0L)
        if (sizeBytes <= 0L) return@withContext null
        val lastModifiedMs = file.lastModified().coerceAtLeast(0L)

        OnyxVideoMetadataCache.ensureLoaded(context)
        val cached = OnyxVideoMetadataCache.get(file.absolutePath, sizeBytes, lastModifiedMs)
        val meta = if (cached != null && cached.durationMs > 0L && cached.width > 0 && cached.height > 0) {
            ProbedVideoMeta(
                sizeBytes = sizeBytes,
                lastModifiedMs = lastModifiedMs,
                durationMs = cached.durationMs,
                width = cached.width,
                height = cached.height,
                frameRate = cached.frameRate
            )
        } else {
            val resolvedLockId = headerLockedVaultId
                ?: OnyxVaultHeaderLock.lookupHeaderLockedVaultId(video.uri, file.absolutePath)
            probeVaultFileMetadata(file, sizeBytes, lastModifiedMs, resolvedLockId)?.also { probed ->
                OnyxVideoMetadataCache.put(
                    context = context,
                    path = file.absolutePath,
                    sizeBytes = sizeBytes,
                    lastModifiedMs = lastModifiedMs,
                    meta = CachedVideoMeta(
                        durationMs = probed.durationMs,
                        width = probed.width,
                        height = probed.height,
                        frameRate = probed.frameRate
                    )
                )
            }
        } ?: return@withContext null

        val nextDuration = meta.durationMs.takeIf { it > 0L } ?: video.durationMs
        val nextWidth = meta.width.takeIf { it > 0 } ?: video.width
        val nextHeight = meta.height.takeIf { it > 0 } ?: video.height
        val nextFps = meta.frameRate.takeIf { it in 1f..240f } ?: video.frameRate
        if (nextDuration == video.durationMs && nextWidth == video.width && nextHeight == video.height && nextFps == video.frameRate) {
            return@withContext null
        }
        video.copy(
            durationMs = nextDuration,
            width = nextWidth,
            height = nextHeight,
            frameRate = nextFps
        )
    }

    private fun probeVaultFileMetadata(
        file: File,
        sizeBytes: Long,
        lastModifiedMs: Long,
        headerLockedVaultId: String?
    ): ProbedVideoMeta? {
        if (headerLockedVaultId.isNullOrBlank()) {
            return probeVideoMetadata(file, sizeBytes, lastModifiedMs)
        }
        val retriever = MediaMetadataRetriever()
        var vaultSource: OnyxVaultMediaDataSource? = null
        return try {
            val ds = OnyxVaultMediaDataSource(file, headerLockedVaultId)
            vaultSource = ds
            retriever.setDataSource(ds)
            extractMetadataFromRetriever(retriever, sizeBytes, lastModifiedMs)
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
            try {
                vaultSource?.close()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Hydrates previously discovered hidden dot-folder videos from the lightweight JSON disk cache
     * in `context.filesDir` (<20ms on `Dispatchers.IO`), dropping any entries that no longer exist
     * on disk or fail Private Vault / extension / deletion checks.
     */
    suspend fun loadCachedHiddenVideos(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String> = prefs.globalSettings.enabledFileExtensions,
        newThresholdSec: Long = prefs.globalSettings.newTagPeriod.durationSeconds
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        if (!hasHiddenFolderScanPermission()) return@withContext emptyList()
        currentCoroutineContext().ensureActive()
        val cachedEntries = OnyxHiddenFolderCache.loadValidEntries(context)
        if (cachedEntries.isEmpty()) return@withContext emptyList()
        OnyxVideoMetadataCache.ensureLoaded(context)

        val scanCtx = buildHiddenScanContext(
            existingVideos = existingVideos,
            enabledExts = enabledExts,
            deletedUris = prefs.deletedVideoUris,
            vaultHiddenUris = prefs.vaultHiddenUris,
            newThresholdSec = newThresholdSec
        )

        val hydrated = ArrayList<VideoItem>(cachedEntries.size)
        for (entry in cachedEntries) {
            currentCoroutineContext().ensureActive()
            val fileName = entry.name
            val dotIndex = fileName.lastIndexOf('.')
            if (dotIndex <= 0 || dotIndex >= fileName.lastIndex) continue
            val ext = fileName.substring(dotIndex + 1).lowercase(Locale.US)
            if (ext !in scanCtx.effectiveExts) continue

            val absPath = entry.path
            val normalizedPath = absPath.replace('\\', '/')
            val folderPath = entry.folderPath.replace('\\', '/').trimEnd('/')
            if (folderPath.isBlank()) continue
            val fileUri = Uri.fromFile(File(absPath))
            val fileUriStr = fileUri.toString()

            if (scanCtx.isBlockedOrSeenFile(fileUriStr, normalizedPath, normalizedPath)) continue
            if (!scanCtx.claimFileKey(fileUriStr, normalizedPath, normalizedPath)) continue

            val lastModifiedMs = entry.lastModified.coerceAtLeast(0L)
            val lastModifiedSec = lastModifiedMs / 1000L
            val cachedPersistent = OnyxVideoMetadataCache.get(normalizedPath, entry.size, lastModifiedMs)
            val probed = probedMetaCache[normalizedPath]?.takeIf {
                it.sizeBytes == entry.size && it.lastModifiedMs == lastModifiedMs
            }

            val saved = scanCtx.savedProgressMap[fileUriStr]
            val defaultTitle = fileName.substring(0, dotIndex).ifBlank { fileName }
            val title = if (scanCtx.hasCustomTitles) {
                scanCtx.customTitlesMap[prefs.customTitleKeyFor(fileUriStr)] ?: defaultTitle
            } else {
                defaultTitle
            }
            val bucketName = entry.folderName.ifBlank {
                folderPath.substringAfterLast('/', missingDelimiterValue = "Hidden").ifBlank { "Hidden" }
            }
            val bucketId = "hidden_dir_${fnv1a64Hex(folderPath.lowercase(Locale.US))}"
            val stableId = -((fnv1a64(normalizedPath) and Long.MAX_VALUE).coerceAtLeast(1L))
            val durationMs = entry.duration.takeIf { it > 0L }
                ?: cachedPersistent?.durationMs?.takeIf { it > 0L }
                ?: probed?.durationMs?.takeIf { it > 0L }
                ?: saved?.durationMs?.takeIf { it > 0L }
                ?: 0L
            val width = entry.width.takeIf { it > 0 }
                ?: cachedPersistent?.width?.takeIf { it > 0 }
                ?: probed?.width?.takeIf { it > 0 }
                ?: 0
            val height = entry.height.takeIf { it > 0 }
                ?: cachedPersistent?.height?.takeIf { it > 0 }
                ?: probed?.height?.takeIf { it > 0 }
                ?: 0
            val frameRate = cachedPersistent?.frameRate?.takeIf { it > 0f }
                ?: probed?.frameRate?.takeIf { it > 0f }
                ?: 60f

            hydrated.add(
                VideoItem(
                    id = stableId,
                    uri = fileUri,
                    title = title,
                    displayName = fileName,
                    durationMs = durationMs,
                    sizeBytes = entry.size,
                    dateAddedSec = lastModifiedSec,
                    dateModifiedSec = lastModifiedSec,
                    width = width,
                    height = height,
                    frameRate = frameRate,
                    bucketId = bucketId,
                    bucketName = bucketName,
                    path = absPath,
                    mimeType = mimeTypeForExtension(ext),
                    lastPositionMs = saved?.positionMs ?: 0L,
                    watchCount = saved?.watchCount ?: 0,
                    lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
                    isSampleStream = false,
                    explicitWatched = saved?.explicitWatched,
                    newThresholdSeconds = newThresholdSec
                )
            )
        }

        hydrated.sortWith(HIDDEN_VIDEO_ORDER)
        hydrated
    }

    /**
     * Strictly read-only, cancellable, two-phase progressive filesystem scan targeting ONLY
     * dot-prefixed hidden folders across mounted external storage volumes.
     *
     * - Phase 1 (<50ms): Scans depth-1 dot-folders directly under each storage root and depth-2
     *   dot-folders inside common top user directories (`Download`, `Movies`, `DCIM`, `Documents`,
     *   `Videos`), immediately emitting via [onPhase1Complete].
     * - Phase 2: Concurrently scans remaining storage directories (bounded to 4 workers, max depth 4
     *   for discovering dot-folders + 3 levels inside any discovered dot-folder) using `Files.walkFileTree`
     *   on API 26+ (clean `File` fallback on API 24-25), skipping `/Android`, heavy media leaf folders,
     *   system junk, and strictly excluding Onyx Private Vault paths.
     * - Never inspects regular files outside dot-prefixed folders and never blocks on `MediaMetadataRetriever`.
     */
    suspend fun scanHiddenDotFoldersProgressive(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String> = prefs.globalSettings.enabledFileExtensions,
        newThresholdSec: Long = prefs.globalSettings.newTagPeriod.durationSeconds,
        onPhase1Complete: (suspend (List<VideoItem>) -> Unit)? = null
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        if (!hasHiddenFolderScanPermission()) return@withContext emptyList()
        OnyxVideoMetadataCache.ensureLoaded(context)
        OnyxHiddenFolderCache.ensureMetadataMapLoaded(context)
        currentCoroutineContext().ensureActive()
        scanHiddenDotFoldersTwoPhase(
            existingVideos = existingVideos,
            enabledExts = enabledExts,
            deletedUris = prefs.deletedVideoUris,
            vaultHiddenUris = prefs.vaultHiddenUris,
            newThresholdSec = newThresholdSec,
            onPhase1Complete = onPhase1Complete
        )
    }

    suspend fun scanHiddenDotFoldersOnly(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String> = prefs.globalSettings.enabledFileExtensions,
        newThresholdSec: Long = prefs.globalSettings.newTagPeriod.durationSeconds
    ): List<VideoItem> = scanHiddenDotFoldersProgressive(
        existingVideos = existingVideos,
        enabledExts = enabledExts,
        newThresholdSec = newThresholdSec,
        onPhase1Complete = null
    )

    fun hasDirectFilesystemAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasHiddenFolderScanPermission(): Boolean = hasDirectFilesystemAccess()

    private fun resolveExternalStorageRoots(): List<File> {
        val rootsByCanonical = LinkedHashMap<String, File>()
        fun addRoot(candidate: File?) {
            if (candidate == null) return
            try {
                if (!candidate.exists() || !candidate.isDirectory || !candidate.canRead()) return
                val canonical = canonicalOrAbsolute(candidate)
                if (canonical.isNotBlank() && !rootsByCanonical.containsKey(canonical)) {
                    rootsByCanonical[canonical] = candidate
                }
            } catch (_: Exception) {
            }
        }

        try {
            addRoot(Environment.getExternalStorageDirectory())
        } catch (_: Exception) {
        }

        try {
            context.getExternalFilesDirs(null)?.forEach { appDir ->
                val path = appDir?.absolutePath ?: return@forEach
                val markerIdx = path.indexOf("/Android/data/", ignoreCase = true)
                if (markerIdx > 0) {
                    val rootPath = path.substring(0, markerIdx)
                    addRoot(File(rootPath))
                }
            }
        } catch (_: Exception) {
        }

        return rootsByCanonical.values.toList()
    }

    private class HiddenScanContext(
        val effectiveExts: Set<String>,
        val blockedVaultDirs: List<String>,
        val vaultEntryKeys: Set<String>,
        val deletedUris: Set<String>,
        val vaultHiddenUris: Set<String>,
        val seenNormalKeys: Set<String>,
        val savedProgressMap: Map<String, SavedVideoProgress>,
        val customTitlesMap: Map<String, String>,
        val hasCustomTitles: Boolean,
        val newThresholdSec: Long
    ) {
        val claimedFileKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
        val scannedDotDirs: MutableSet<String> = ConcurrentHashMap.newKeySet()

        fun isVaultDirectoryFast(dirName: String, absNormalized: String): Boolean {
            val nameLower = dirName.lowercase(Locale.US)
            if (nameLower == ".onyxvault" || nameLower == ".onyx_vault") return true
            if (hasVaultPathSegment(absNormalized)) return true
            return blockedVaultDirs.any { vaultDir ->
                absNormalized.equals(vaultDir, ignoreCase = true) ||
                    absNormalized.startsWith("$vaultDir/", ignoreCase = true)
            }
        }

        fun isVaultPathCanonical(canonicalNormalized: String): Boolean {
            if (hasVaultPathSegment(canonicalNormalized)) return true
            return blockedVaultDirs.any { vaultDir ->
                canonicalNormalized.equals(vaultDir, ignoreCase = true) ||
                    canonicalNormalized.startsWith("$vaultDir/", ignoreCase = true)
            }
        }

        fun isExcludedDirectory(
            dirName: String,
            absNormalized: String,
            rootNormalized: String,
            depthFromRoot: Int,
            parentDirNameLower: String
        ): Boolean {
            // Private Vault exclusion is ALWAYS evaluated first, before any directory listing or descent
            if (isVaultDirectoryFast(dirName, absNormalized)) return true

            val nameLower = dirName.lowercase(Locale.US)
            if (nameLower in EXCLUDED_DIR_NAMES) return true
            if (EXCLUDED_DIR_PREFIXES.any { nameLower.startsWith(it) }) return true

            // Skip /Android at storage root completely (no user dot-folders live here)
            if (depthFromRoot == 1 && nameLower == "android") return true
            if (parentDirNameLower == "android" && nameLower in ANDROID_RESTRICTED_SUBDIRS) return true

            val absLower = absNormalized.lowercase(Locale.US)
            val rootPrefix = if (rootNormalized.endsWith("/")) rootNormalized else "$rootNormalized/"
            val relLower = if (absNormalized.startsWith(rootPrefix, ignoreCase = true)) {
                absLower.substring(rootPrefix.length)
            } else {
                ""
            }
            if (relLower.isNotEmpty() && relLower in EXCLUDED_HEAVY_RELATIVE_PATHS) return true
            if (EXCLUDED_HEAVY_PATH_SUFFIXES.any { absLower.endsWith(it) }) return true
            return false
        }

        fun isBlockedOrSeenFile(fileUriStr: String, absNormalized: String, canonicalNormalized: String): Boolean {
            if (hasVaultPathSegment(absNormalized) || hasVaultPathSegment(canonicalNormalized)) return true
            if (blockedVaultDirs.any { vaultDir ->
                    canonicalNormalized.startsWith("$vaultDir/", ignoreCase = true) ||
                        absNormalized.startsWith("$vaultDir/", ignoreCase = true)
                }
            ) {
                return true
            }
            if (fileUriStr in deletedUris || absNormalized in deletedUris || canonicalNormalized in deletedUris) return true
            if (fileUriStr in vaultHiddenUris || absNormalized in vaultHiddenUris || canonicalNormalized in vaultHiddenUris) return true
            if (fileUriStr in vaultEntryKeys || absNormalized in vaultEntryKeys || canonicalNormalized in vaultEntryKeys) return true
            if (fileUriStr in seenNormalKeys || absNormalized in seenNormalKeys || canonicalNormalized in seenNormalKeys) return true
            return false
        }

        fun claimFileKey(fileUriStr: String, absNormalized: String, canonicalNormalized: String): Boolean {
            if (!claimedFileKeys.add(canonicalNormalized)) return false
            claimedFileKeys.add(fileUriStr)
            claimedFileKeys.add(absNormalized)
            return true
        }
    }

    private fun buildHiddenScanContext(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String>,
        deletedUris: Set<String>,
        vaultHiddenUris: Set<String>,
        newThresholdSec: Long
    ): HiddenScanContext {
        val effectiveExts = enabledExts
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .toSet()
            .ifEmpty { NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS }

        // Pure in-memory deduplication set (ZERO per-file canonicalPath syscalls on MediaStore videos)
        val seenNormalKeys = HashSet<String>(existingVideos.size * 2 + 32)
        for (video in existingVideos) {
            seenNormalKeys.add(video.uri.toString())
            if (video.path.isNotBlank()) {
                val normalized = video.path.replace('\\', '/')
                seenNormalKeys.add(normalized)
                canonicalPathCache[video.path]?.let { seenNormalKeys.add(it) }
            }
        }

        // Strict Vault exclusion boundaries (Private Vault videos & staging files MUST NEVER be listed or exposed)
        val primaryVaultFile = OnyxVaultHeaderLock.primaryVaultDir()
        val legacyVaultFile = OnyxVaultHeaderLock.legacyVaultDir(context)
        val blockedVaultDirs = LinkedHashSet<String>().apply {
            add(primaryVaultFile.absolutePath.replace('\\', '/').trimEnd('/'))
            canonicalOrNull(primaryVaultFile)?.let { add(it.replace('\\', '/').trimEnd('/')) }
            add(legacyVaultFile.absolutePath.replace('\\', '/').trimEnd('/'))
            canonicalOrNull(legacyVaultFile)?.let { add(it.replace('\\', '/').trimEnd('/')) }
        }.filter { it.isNotBlank() }

        val vaultEntryKeys = HashSet<String>()
        prefs.getVaultMediaEntries().forEach { entry ->
            if (entry.originalUriString.isNotBlank()) vaultEntryKeys.add(entry.originalUriString)
            if (entry.originalPath.isNotBlank()) {
                val norm = entry.originalPath.replace('\\', '/')
                vaultEntryKeys.add(norm)
                canonicalPathCache[entry.originalPath]?.let { vaultEntryKeys.add(it) }
            }
            if (entry.vaultFilePath.isNotBlank()) {
                val norm = entry.vaultFilePath.replace('\\', '/')
                vaultEntryKeys.add(norm)
                canonicalPathCache[entry.vaultFilePath]?.let { vaultEntryKeys.add(it) }
            }
        }

        val savedProgressMap = prefs.getAllSavedProgressMap()
        val customTitlesMap = prefs.getCustomVideoTitlesSnapshot()
        return HiddenScanContext(
            effectiveExts = effectiveExts,
            blockedVaultDirs = blockedVaultDirs,
            vaultEntryKeys = vaultEntryKeys,
            deletedUris = deletedUris,
            vaultHiddenUris = vaultHiddenUris,
            seenNormalKeys = seenNormalKeys,
            savedProgressMap = savedProgressMap,
            customTitlesMap = customTitlesMap,
            hasCustomTitles = customTitlesMap.isNotEmpty(),
            newThresholdSec = newThresholdSec
        )
    }

    private data class RootTopDirTask(
        val dir: File,
        val rootNormalized: String
    )

    private suspend fun scanHiddenDotFoldersTwoPhase(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String>,
        deletedUris: Set<String>,
        vaultHiddenUris: Set<String>,
        newThresholdSec: Long,
        onPhase1Complete: (suspend (List<VideoItem>) -> Unit)?
    ): List<VideoItem> {
        val roots = resolveExternalStorageRoots()
        if (roots.isEmpty()) return emptyList()

        val scanCtx = buildHiddenScanContext(
            existingVideos = existingVideos,
            enabledExts = enabledExts,
            deletedUris = deletedUris,
            vaultHiddenUris = vaultHiddenUris,
            newThresholdSec = newThresholdSec
        )

        val phase1DotDirs = ArrayList<RootTopDirTask>()
        val phase2TopDirs = ArrayList<RootTopDirTask>()

        // =========================================================================
        // PHASE 1 DISCOVERY (<50ms):
        // Depth 1 directly under each storage root + Depth 2 inside top user folders
        // (Download, Movies, DCIM, Documents, Videos)
        // =========================================================================
        for (root in roots) {
            currentCoroutineContext().ensureActive()
            val rootNormalized = (canonicalOrNull(root) ?: root.absolutePath)
                .replace('\\', '/')
                .trimEnd('/')
            val depth1Dirs = listImmediateChildDirectories(root)
            for (d1 in depth1Dirs) {
                currentCoroutineContext().ensureActive()
                val d1Name = d1.name
                val d1Norm = d1.absolutePath.replace('\\', '/').trimEnd('/')
                if (scanCtx.isExcludedDirectory(d1Name, d1Norm, rootNormalized, depthFromRoot = 1, parentDirNameLower = "")) {
                    continue
                }
                if (d1Name.length > 1 && d1Name.startsWith(".")) {
                    if (scanCtx.scannedDotDirs.add(d1Norm.lowercase(Locale.US))) {
                        phase1DotDirs.add(RootTopDirTask(d1, rootNormalized))
                    }
                } else {
                    phase2TopDirs.add(RootTopDirTask(d1, rootNormalized))
                    val d1Lower = d1Name.lowercase(Locale.US)
                    if (d1Lower in PHASE1_TOP_USER_FOLDERS) {
                        val depth2Dirs = listImmediateChildDirectories(d1)
                        for (d2 in depth2Dirs) {
                            currentCoroutineContext().ensureActive()
                            val d2Name = d2.name
                            if (d2Name.length <= 1 || !d2Name.startsWith(".")) continue
                            val d2Norm = d2.absolutePath.replace('\\', '/').trimEnd('/')
                            if (scanCtx.isExcludedDirectory(d2Name, d2Norm, rootNormalized, depthFromRoot = 2, parentDirNameLower = d1Lower)) {
                                continue
                            }
                            if (scanCtx.scannedDotDirs.add(d2Norm.lowercase(Locale.US))) {
                                phase1DotDirs.add(RootTopDirTask(d2, rootNormalized))
                            }
                        }
                    }
                }
            }
        }

        // Scan Phase 1 dot-folders concurrently (max 4 workers) and emit immediately
        val phase1Videos: List<VideoItem> = if (phase1DotDirs.isEmpty()) {
            emptyList()
        } else {
            coroutineScope {
                phase1DotDirs.map { task ->
                    async(hiddenScanDispatcher) {
                        scanSingleDotFolderTree(task.dir, task.rootNormalized, scanCtx)
                    }
                }.awaitAll().flatten().sortedWith(HIDDEN_VIDEO_ORDER)
            }
        }

        currentCoroutineContext().ensureActive()
        if (phase1Videos.isNotEmpty() && onPhase1Complete != null) {
            onPhase1Complete(phase1Videos)
        }

        // =========================================================================
        // PHASE 2 DEEP PASS (bounded parallelism = 4 workers):
        // Remaining storage tree up to depth 4 for discovering dot-folders,
        // plus max 3 levels inside any newly discovered dot-folder.
        // =========================================================================
        val phase2Videos: List<VideoItem> = if (phase2TopDirs.isEmpty()) {
            emptyList()
        } else {
            coroutineScope {
                phase2TopDirs.map { task ->
                    async(hiddenScanDispatcher) {
                        scanNonDotTopDirectoryForHiddenFolders(task.dir, task.rootNormalized, scanCtx)
                    }
                }.awaitAll().flatten()
            }
        }

        currentCoroutineContext().ensureActive()
        val combined = if (phase2Videos.isEmpty()) {
            phase1Videos
        } else if (phase1Videos.isEmpty()) {
            phase2Videos.sortedWith(HIDDEN_VIDEO_ORDER)
        } else {
            ArrayList<VideoItem>(phase1Videos.size + phase2Videos.size).apply {
                addAll(phase1Videos)
                addAll(phase2Videos)
                sortWith(HIDDEN_VIDEO_ORDER)
            }
        }

        OnyxHiddenFolderCache.saveEntries(context, combined)
        return combined
    }

    private fun listImmediateChildDirectories(dir: File): List<File> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return listImmediateChildDirectoriesNio(dir)
        }
        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        val dirs = ArrayList<File>(16)
        for (child in children) {
            if (child.isDirectory) {
                dirs.add(child)
            }
        }
        return dirs
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun listImmediateChildDirectoriesNio(dir: File): List<File> {
        val dirs = ArrayList<File>(16)
        try {
            Files.newDirectoryStream(dir.toPath()).use { stream ->
                for (entry in stream) {
                    try {
                        if (Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) {
                            dirs.add(entry.toFile())
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Exception) {
        }
        return dirs
    }

    private suspend fun scanNonDotTopDirectoryForHiddenFolders(
        topDir: File,
        rootNormalized: String,
        scanCtx: HiddenScanContext
    ): List<VideoItem> {
        val ctx = currentCoroutineContext()
        ctx.ensureActive()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            scanNonDotTopDirectoryNio(topDir, rootNormalized, scanCtx, ctx)
        } else {
            val out = ArrayList<VideoItem>()
            scanNonDotDirectoryLegacy(
                dir = topDir,
                depthFromRoot = 1,
                parentDirNameLower = "",
                rootNormalized = rootNormalized,
                scanCtx = scanCtx,
                out = out
            )
            out
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun scanNonDotTopDirectoryNio(
        topDir: File,
        rootNormalized: String,
        scanCtx: HiddenScanContext,
        coroutineContext: CoroutineContext
    ): List<VideoItem> {
        val discovered = ArrayList<VideoItem>()
        val startPath = try {
            topDir.toPath()
        } catch (_: Exception) {
            return emptyList()
        }
        val startNameCount = startPath.nameCount

        try {
            Files.walkFileTree(
                startPath,
                EnumSet.noneOf(FileVisitOption::class.java),
                MAX_HIDDEN_DISCOVERY_DEPTH,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (!coroutineContext.isActive) throw CancellationException()
                        if (attrs.isSymbolicLink) return FileVisitResult.SKIP_SUBTREE

                        val depthFromRoot = 1 + (dir.nameCount - startNameCount)
                        val dirName = dir.fileName?.toString().orEmpty()
                        val absNormalized = dir.toString().replace('\\', '/').trimEnd('/')
                        val parentLower = dir.parent?.fileName?.toString()?.lowercase(Locale.US).orEmpty()

                        if (scanCtx.isExcludedDirectory(dirName, absNormalized, rootNormalized, depthFromRoot, parentLower)) {
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        // Discovered a dot-prefixed directory at depth 2..4 -> hand off to bounded dot-folder scanner
                        if (depthFromRoot > 1 && dirName.length > 1 && dirName.startsWith(".")) {
                            if (scanCtx.scannedDotDirs.add(absNormalized.lowercase(Locale.US))) {
                                scanSingleDotFolderTreeNio(dir, rootNormalized, scanCtx, coroutineContext, discovered)
                            }
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        // Do NOT descend past max discovery depth (4) for non-dot directories
                        if (depthFromRoot >= MAX_HIDDEN_DISCOVERY_DEPTH) {
                            return FileVisitResult.SKIP_SUBTREE
                        }
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        // Outside dot-prefixed folders: NEVER inspect regular files, extensions, sizes, or canonicalPath
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFileFailed(file: Path, exc: IOException?): FileVisitResult {
                        return FileVisitResult.CONTINUE
                    }
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        }

        return discovered
    }

    private suspend fun scanNonDotDirectoryLegacy(
        dir: File,
        depthFromRoot: Int,
        parentDirNameLower: String,
        rootNormalized: String,
        scanCtx: HiddenScanContext,
        out: MutableList<VideoItem>
    ) {
        currentCoroutineContext().ensureActive()
        if (depthFromRoot >= MAX_HIDDEN_DISCOVERY_DEPTH) return
        val dirNameLower = dir.name.lowercase(Locale.US)
        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        } ?: return

        val nextDepth = depthFromRoot + 1
        for (child in children) {
            currentCoroutineContext().ensureActive()
            // Outside dot-folders: skip regular files completely without inspecting name/size/canonicalPath
            if (!child.isDirectory) continue
            val childName = child.name
            val childNorm = child.absolutePath.replace('\\', '/').trimEnd('/')
            if (scanCtx.isExcludedDirectory(childName, childNorm, rootNormalized, nextDepth, dirNameLower)) {
                continue
            }
            if (childName.length > 1 && childName.startsWith(".")) {
                if (scanCtx.scannedDotDirs.add(childNorm.lowercase(Locale.US))) {
                    scanDotFolderTreeLegacy(
                        dir = child,
                        insideDepth = 0,
                        parentDirNameLower = dirNameLower,
                        rootNormalized = rootNormalized,
                        scanCtx = scanCtx,
                        out = out
                    )
                }
            } else if (nextDepth < MAX_HIDDEN_DISCOVERY_DEPTH) {
                scanNonDotDirectoryLegacy(
                    dir = child,
                    depthFromRoot = nextDepth,
                    parentDirNameLower = dirNameLower,
                    rootNormalized = rootNormalized,
                    scanCtx = scanCtx,
                    out = out
                )
            }
        }
    }

    private suspend fun scanSingleDotFolderTree(
        dotDir: File,
        rootNormalized: String,
        scanCtx: HiddenScanContext
    ): List<VideoItem> {
        val ctx = currentCoroutineContext()
        ctx.ensureActive()
        val discovered = ArrayList<VideoItem>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val dotPath = try {
                dotDir.toPath()
            } catch (_: Exception) {
                return emptyList()
            }
            scanSingleDotFolderTreeNio(dotPath, rootNormalized, scanCtx, ctx, discovered)
        } else {
            val parentLower = dotDir.parentFile?.name?.lowercase(Locale.US).orEmpty()
            scanDotFolderTreeLegacy(
                dir = dotDir,
                insideDepth = 0,
                parentDirNameLower = parentLower,
                rootNormalized = rootNormalized,
                scanCtx = scanCtx,
                out = discovered
            )
        }
        return discovered
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun scanSingleDotFolderTreeNio(
        dotStartPath: Path,
        rootNormalized: String,
        scanCtx: HiddenScanContext,
        coroutineContext: CoroutineContext,
        out: MutableList<VideoItem>
    ) {
        val startNameCount = dotStartPath.nameCount
        // Resolve canonical parent once per visited subdirectory inside the dot-folder (never per file)
        var currentCanonicalDir = ""
        var currentBucketId = ""
        var currentBucketName = "Hidden"
        var currentDirPathKey = ""

        try {
            Files.walkFileTree(
                dotStartPath,
                EnumSet.noneOf(FileVisitOption::class.java),
                MAX_INSIDE_DOT_FOLDER_DEPTH + 1,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (!coroutineContext.isActive) throw CancellationException()
                        if (attrs.isSymbolicLink) return FileVisitResult.SKIP_SUBTREE

                        val insideDepth = dir.nameCount - startNameCount
                        if (insideDepth > MAX_INSIDE_DOT_FOLDER_DEPTH) {
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        val dirName = dir.fileName?.toString().orEmpty()
                        val absNormalized = dir.toString().replace('\\', '/').trimEnd('/')
                        val parentLower = dir.parent?.fileName?.toString()?.lowercase(Locale.US).orEmpty()
                        if (scanCtx.isExcludedDirectory(dirName, absNormalized, rootNormalized, depthFromRoot = 2, parentDirNameLower = parentLower)) {
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        val canonicalDir = (canonicalOrNull(dir.toFile()) ?: absNormalized)
                            .replace('\\', '/')
                            .trimEnd('/')
                        if (scanCtx.isVaultPathCanonical(canonicalDir)) {
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        currentDirPathKey = absNormalized
                        currentCanonicalDir = canonicalDir
                        currentBucketName = dirName.ifBlank { "Hidden" }
                        currentBucketId = "hidden_dir_${fnv1a64Hex(canonicalDir.lowercase(Locale.US))}"
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (!coroutineContext.isActive) throw CancellationException()
                        if (!attrs.isRegularFile || attrs.isSymbolicLink) return FileVisitResult.CONTINUE
                        val sizeBytes = attrs.size()
                        if (sizeBytes <= 0L) return FileVisitResult.CONTINUE

                        val parentPath = file.parent ?: return FileVisitResult.CONTINUE
                        val parentNorm = parentPath.toString().replace('\\', '/').trimEnd('/')
                        if (parentNorm != currentDirPathKey) {
                            val canonicalDir = (canonicalOrNull(parentPath.toFile()) ?: parentNorm)
                                .replace('\\', '/')
                                .trimEnd('/')
                            if (scanCtx.isVaultPathCanonical(canonicalDir)) return FileVisitResult.CONTINUE
                            currentDirPathKey = parentNorm
                            currentCanonicalDir = canonicalDir
                            currentBucketName = parentPath.fileName?.toString()?.takeIf { it.isNotBlank() } ?: "Hidden"
                            currentBucketId = "hidden_dir_${fnv1a64Hex(canonicalDir.lowercase(Locale.US))}"
                        }

                        val fileName = file.fileName?.toString() ?: return FileVisitResult.CONTINUE
                        val lastModifiedMs = attrs.lastModifiedTime()?.toMillis()?.coerceAtLeast(0L) ?: 0L
                        val item = buildDiscoveredHiddenVideoItem(
                            file = file.toFile(),
                            fileName = fileName,
                            sizeBytes = sizeBytes,
                            lastModifiedMs = lastModifiedMs,
                            canonicalDir = currentCanonicalDir,
                            bucketId = currentBucketId,
                            bucketName = currentBucketName,
                            scanCtx = scanCtx
                        )
                        if (item != null) {
                            out.add(item)
                        }
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFileFailed(file: Path, exc: IOException?): FileVisitResult {
                        return FileVisitResult.CONTINUE
                    }
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        }
    }

    private suspend fun scanDotFolderTreeLegacy(
        dir: File,
        insideDepth: Int,
        parentDirNameLower: String,
        rootNormalized: String,
        scanCtx: HiddenScanContext,
        out: MutableList<VideoItem>
    ) {
        currentCoroutineContext().ensureActive()
        if (insideDepth > MAX_INSIDE_DOT_FOLDER_DEPTH) return
        val dirName = dir.name
        val absNormalized = dir.absolutePath.replace('\\', '/').trimEnd('/')
        if (scanCtx.isExcludedDirectory(dirName, absNormalized, rootNormalized, depthFromRoot = 2, parentDirNameLower = parentDirNameLower)) {
            return
        }
        val canonicalDir = (canonicalOrNull(dir) ?: absNormalized).replace('\\', '/').trimEnd('/')
        if (scanCtx.isVaultPathCanonical(canonicalDir)) return

        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        } ?: return

        val dirNameLower = dirName.lowercase(Locale.US)
        val bucketName = dirName.ifBlank { "Hidden" }
        val bucketId = "hidden_dir_${fnv1a64Hex(canonicalDir.lowercase(Locale.US))}"

        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) {
                if (insideDepth < MAX_INSIDE_DOT_FOLDER_DEPTH) {
                    scanDotFolderTreeLegacy(
                        dir = child,
                        insideDepth = insideDepth + 1,
                        parentDirNameLower = dirNameLower,
                        rootNormalized = rootNormalized,
                        scanCtx = scanCtx,
                        out = out
                    )
                }
            } else if (child.isFile) {
                val sizeBytes = try {
                    child.length()
                } catch (_: Exception) {
                    0L
                }
                if (sizeBytes <= 0L) continue
                val lastModifiedMs = try {
                    child.lastModified().coerceAtLeast(0L)
                } catch (_: Exception) {
                    0L
                }
                val item = buildDiscoveredHiddenVideoItem(
                    file = child,
                    fileName = child.name,
                    sizeBytes = sizeBytes,
                    lastModifiedMs = lastModifiedMs,
                    canonicalDir = canonicalDir,
                    bucketId = bucketId,
                    bucketName = bucketName,
                    scanCtx = scanCtx
                )
                if (item != null) {
                    out.add(item)
                }
            }
        }
    }

    private fun buildDiscoveredHiddenVideoItem(
        file: File,
        fileName: String,
        sizeBytes: Long,
        lastModifiedMs: Long,
        canonicalDir: String,
        bucketId: String,
        bucketName: String,
        scanCtx: HiddenScanContext
    ): VideoItem? {
        if (fileName.isBlank()) return null
        val fileNameLower = fileName.lowercase(Locale.US)
        if (fileNameLower.endsWith(OnyxVaultHeaderLock.VAULT_FILE_EXTENSION) ||
            fileNameLower.endsWith(".tmp") ||
            fileNameLower.startsWith("._") ||
            fileNameLower.startsWith(".trashed") ||
            fileNameLower.startsWith(".thumbdata")
        ) {
            return null
        }

        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex >= fileName.lastIndex) return null
        val ext = fileName.substring(dotIndex + 1).lowercase(Locale.US)
        if (ext !in scanCtx.effectiveExts) return null

        val absPath = file.absolutePath
        val absNormalized = absPath.replace('\\', '/')
        val canonicalFile = "$canonicalDir/$fileName"
        val fileUri = Uri.fromFile(file)
        val fileUriStr = fileUri.toString()

        if (scanCtx.isBlockedOrSeenFile(fileUriStr, absNormalized, canonicalFile)) return null
        if (!scanCtx.claimFileKey(fileUriStr, absNormalized, canonicalFile)) return null

        val lastModifiedSec = lastModifiedMs / 1000L

        // O(1) RAM metadata lookup (NEVER invokes MediaMetadataRetriever during scan)
        val cachedPersistent = OnyxVideoMetadataCache.get(canonicalFile, sizeBytes, lastModifiedMs)
            ?: OnyxVideoMetadataCache.get(absPath, sizeBytes, lastModifiedMs)
        val cachedHidden = OnyxHiddenFolderCache.lookupInMemory(absPath, sizeBytes, lastModifiedMs)
            ?: OnyxHiddenFolderCache.lookupInMemory(canonicalFile, sizeBytes, lastModifiedMs)
        val probed = probedMetaCache[canonicalFile]?.takeIf {
            it.sizeBytes == sizeBytes && it.lastModifiedMs == lastModifiedMs
        }

        val saved = scanCtx.savedProgressMap[fileUriStr]
        val defaultTitle = fileName.substring(0, dotIndex).ifBlank { fileName }
        val title = if (scanCtx.hasCustomTitles) {
            scanCtx.customTitlesMap[prefs.customTitleKeyFor(fileUriStr)] ?: defaultTitle
        } else {
            defaultTitle
        }
        val stableId = -((fnv1a64(canonicalFile) and Long.MAX_VALUE).coerceAtLeast(1L))
        val durationMs = cachedPersistent?.durationMs?.takeIf { it > 0L }
            ?: cachedHidden?.duration?.takeIf { it > 0L }
            ?: probed?.durationMs?.takeIf { it > 0L }
            ?: saved?.durationMs?.takeIf { it > 0L }
            ?: 0L
        val width = cachedPersistent?.width?.takeIf { it > 0 }
            ?: cachedHidden?.width?.takeIf { it > 0 }
            ?: probed?.width?.takeIf { it > 0 }
            ?: 0
        val height = cachedPersistent?.height?.takeIf { it > 0 }
            ?: cachedHidden?.height?.takeIf { it > 0 }
            ?: probed?.height?.takeIf { it > 0 }
            ?: 0
        val frameRate = cachedPersistent?.frameRate?.takeIf { it in 1f..240f }
            ?: probed?.frameRate?.takeIf { it in 1f..240f }
            ?: 0f

        return VideoItem(
            id = stableId,
            uri = fileUri,
            title = title,
            displayName = fileName,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            dateAddedSec = lastModifiedSec,
            dateModifiedSec = lastModifiedSec,
            width = width,
            height = height,
            frameRate = frameRate,
            bucketId = bucketId,
            bucketName = bucketName,
            path = absPath,
            mimeType = mimeTypeForExtension(ext),
            lastPositionMs = saved?.positionMs ?: 0L,
            watchCount = saved?.watchCount ?: 0,
            lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
            isSampleStream = false,
            explicitWatched = saved?.explicitWatched,
            newThresholdSeconds = scanCtx.newThresholdSec
        )
    }

    suspend fun probeFileVideoMetadata(video: VideoItem): VideoItem? = withContext(Dispatchers.IO) {
        if (video.uri.scheme != "file" || video.path.isBlank()) return@withContext null
        val file = File(video.path)
        if (!file.exists() || !file.isFile || !file.canRead()) return@withContext null
        val sizeBytes = file.length().coerceAtLeast(0L)
        if (sizeBytes <= 0L) return@withContext null
        val lastModifiedMs = file.lastModified().coerceAtLeast(0L)
        val canonical = canonicalOrNull(file) ?: file.absolutePath
        OnyxVideoMetadataCache.ensureLoaded(context)
        val persistent = OnyxVideoMetadataCache.get(canonical, sizeBytes, lastModifiedMs)
            ?: OnyxVideoMetadataCache.get(file.absolutePath, sizeBytes, lastModifiedMs)
        val ext = file.extension.lowercase(Locale.US)
        val cachedAnomalousMp4 = persistent != null && isAnomalousMp4Duration(ext, sizeBytes, persistent.durationMs)
        val meta = if (persistent != null && !cachedAnomalousMp4 && persistent.durationMs > 0L && persistent.width > 0 && persistent.height > 0) {
            ProbedVideoMeta(
                sizeBytes = sizeBytes,
                lastModifiedMs = lastModifiedMs,
                durationMs = persistent.durationMs,
                width = persistent.width,
                height = persistent.height,
                frameRate = persistent.frameRate
            )
        } else {
            probedMetaCache[canonical]?.takeIf {
                it.sizeBytes == sizeBytes && it.lastModifiedMs == lastModifiedMs
            } ?: probeVideoMetadata(file, sizeBytes, lastModifiedMs)?.also { probed ->
                probedMetaCache[canonical] = probed
                OnyxVideoMetadataCache.put(
                    context = context,
                    path = canonical,
                    sizeBytes = sizeBytes,
                    lastModifiedMs = lastModifiedMs,
                    meta = CachedVideoMeta(
                        durationMs = probed.durationMs,
                        width = probed.width,
                        height = probed.height,
                        frameRate = probed.frameRate
                    )
                )
            }
        } ?: return@withContext null

        val nextDuration = meta.durationMs.takeIf { it > 0L } ?: video.durationMs
        val nextWidth = meta.width.takeIf { it > 0 } ?: video.width
        val nextHeight = meta.height.takeIf { it > 0 } ?: video.height
        if (nextDuration == video.durationMs && nextWidth == video.width && nextHeight == video.height) {
            return@withContext null
        }
        video.copy(
            durationMs = nextDuration,
            width = nextWidth,
            height = nextHeight,
            frameRate = meta.frameRate.takeIf { it > 0f } ?: video.frameRate
        )
    }

    private data class UnindexedCandidate(
        val file: File,
        val fileName: String,
        val absPath: String,
        val canonicalDir: String,
        val canonicalFile: String,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
        val ext: String,
        val bucketName: String,
        val isInsideHiddenBoundary: Boolean
    )

    private class SupplementScanContext(
        val enabledExts: Set<String>,
        val showHiddenFolders: Boolean,
        val blockedVaultDirs: List<String>,
        val knownMediaKeysLower: Set<String>,
        val existingBucketByDirLower: Map<String, Pair<String, String>>,
        val blockedFileKeysLower: Set<String>,
        val deletedUris: Set<String>,
        val vaultHiddenUris: Set<String>,
        val savedProgressMap: Map<String, SavedVideoProgress>,
        val customTitlesMap: Map<String, String>,
        val hasCustomTitles: Boolean,
        val newThresholdSec: Long
    ) {
        val visitedCanonicalDirsLower: MutableSet<String> = ConcurrentHashMap.newKeySet()
        val claimedCanonicalFilesLower: MutableSet<String> = ConcurrentHashMap.newKeySet()

        fun isVaultDirectoryFast(dirName: String, absNormalized: String): Boolean {
            val nameLower = dirName.lowercase(Locale.US)
            if (nameLower == ".onyxvault" || nameLower == ".onyx_vault") return true
            if (hasVaultPathSegment(absNormalized)) return true
            return blockedVaultDirs.any { vaultDir ->
                absNormalized.equals(vaultDir, ignoreCase = true) ||
                    absNormalized.startsWith("$vaultDir/", ignoreCase = true)
            }
        }

        fun isVaultPathCanonical(canonicalNormalized: String): Boolean {
            if (hasVaultPathSegment(canonicalNormalized)) return true
            return blockedVaultDirs.any { vaultDir ->
                canonicalNormalized.equals(vaultDir, ignoreCase = true) ||
                    canonicalNormalized.startsWith("$vaultDir/", ignoreCase = true)
            }
        }

        fun isHeavyExcludedPath(absNormalized: String, rootNormalized: String): Boolean {
            val absLower = absNormalized.lowercase(Locale.US)
            val rootPrefix = if (rootNormalized.endsWith("/")) rootNormalized else "$rootNormalized/"
            val relLower = if (absNormalized.startsWith(rootPrefix, ignoreCase = true)) {
                absLower.substring(rootPrefix.length)
            } else {
                ""
            }
            if (relLower.isNotEmpty() && relLower in EXCLUDED_HEAVY_RELATIVE_PATHS) return true
            if (EXCLUDED_HEAVY_PATH_SUFFIXES.any { absLower.endsWith(it) }) return true
            return false
        }

        fun isKnownOrBlockedFile(
            fileUriStr: String,
            absNormalizedLower: String,
            canonicalFileLower: String
        ): Boolean {
            if (hasVaultPathSegment(absNormalizedLower) || hasVaultPathSegment(canonicalFileLower)) return true
            if (blockedVaultDirs.any { vaultDir ->
                    canonicalFileLower.startsWith("${vaultDir.lowercase(Locale.US)}/") ||
                        absNormalizedLower.startsWith("${vaultDir.lowercase(Locale.US)}/")
                }
            ) {
                return true
            }
            if (fileUriStr in deletedUris || fileUriStr in vaultHiddenUris) return true
            if (absNormalizedLower in deletedUris || canonicalFileLower in deletedUris) return true
            if (absNormalizedLower in vaultHiddenUris || canonicalFileLower in vaultHiddenUris) return true
            if (fileUriStr.lowercase(Locale.US) in blockedFileKeysLower ||
                absNormalizedLower in blockedFileKeysLower ||
                canonicalFileLower in blockedFileKeysLower
            ) {
                return true
            }
            if (fileUriStr.lowercase(Locale.US) in knownMediaKeysLower ||
                absNormalizedLower in knownMediaKeysLower ||
                canonicalFileLower in knownMediaKeysLower
            ) {
                return true
            }
            return false
        }
    }

    /**
     * Permission-safe supplemental walk over user-facing storage directories (Download, Movies,
     * DCIM, Videos, Documents, and standard top-level user folders) to discover valid local videos
     * that Android's MediaStore has not indexed yet (e.g., freshly downloaded/torrented `.mkv` files).
     *
     * Never requests or prompts for permissions; returns empty immediately unless direct filesystem
     * access is already granted. Verifies unindexed candidates via [MediaMetadataRetriever] before
     * surfacing them so incomplete/corrupted downloads are skipped cleanly.
     */
    suspend fun scanUnindexedUserVideos(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String> = prefs.globalSettings.enabledFileExtensions,
        showHiddenFolders: Boolean = prefs.globalSettings.showHiddenFolders,
        newThresholdSec: Long = prefs.globalSettings.newTagPeriod.durationSeconds
    ): UnindexedSupplementResult = withContext(Dispatchers.IO) {
        if (!hasDirectFilesystemAccess()) {
            return@withContext UnindexedSupplementResult(emptyList(), emptyList(), emptyList())
        }
        currentCoroutineContext().ensureActive()
        val roots = resolveExternalStorageRoots()
        if (roots.isEmpty()) {
            return@withContext UnindexedSupplementResult(emptyList(), emptyList(), emptyList())
        }
        OnyxVideoMetadataCache.ensureLoaded(context)

        val scanCtx = buildSupplementScanContext(
            existingVideos = existingVideos,
            enabledExts = enabledExts,
            showHiddenFolders = showHiddenFolders,
            newThresholdSec = newThresholdSec
        )

        val priorityTasks = ArrayList<RootTopDirTask>()
        val otherTopTasks = ArrayList<RootTopDirTask>()
        for (root in roots) {
            currentCoroutineContext().ensureActive()
            val rootNormalized = (canonicalOrNull(root) ?: root.absolutePath)
                .replace('\\', '/')
                .trimEnd('/')
            val topDirs = listImmediateChildDirectories(root)
            for (dir in topDirs) {
                currentCoroutineContext().ensureActive()
                val dirName = dir.name
                val absNorm = dir.absolutePath.replace('\\', '/').trimEnd('/')
                val isVault = scanCtx.isVaultDirectoryFast(dirName, absNorm)
                if (shouldSkipSupplementDirectory(
                        dirName = dirName,
                        hasNomedia = false,
                        showHiddenFolders = showHiddenFolders,
                        isVaultDir = isVault
                    )
                ) {
                    continue
                }
                if (scanCtx.isHeavyExcludedPath(absNorm, rootNormalized)) continue
                val task = RootTopDirTask(dir = dir, rootNormalized = rootNormalized)
                if (dirName.lowercase(Locale.US) in PHASE1_TOP_USER_FOLDERS) {
                    priorityTasks.add(task)
                } else {
                    otherTopTasks.add(task)
                }
            }
        }

        val orderedTasks = priorityTasks + otherTopTasks
        if (orderedTasks.isEmpty()) {
            return@withContext UnindexedSupplementResult(emptyList(), emptyList(), emptyList())
        }

        val allCandidates = coroutineScope {
            orderedTasks.map { task ->
                async(supplementScanDispatcher) {
                    collectUnindexedCandidatesInTopDir(task.dir, task.rootNormalized, scanCtx)
                }
            }.awaitAll().flatten()
        }
        currentCoroutineContext().ensureActive()
        if (allCandidates.isEmpty()) {
            return@withContext UnindexedSupplementResult(emptyList(), emptyList(), emptyList())
        }

        // Verify playability strictly for unindexed candidate files (never slows down MediaStore items)
        val verifiedItems = coroutineScope {
            allCandidates.chunked(8).flatMap { chunk ->
                currentCoroutineContext().ensureActive()
                chunk.map { candidate ->
                    async(supplementProbeDispatcher) {
                        verifyAndBuildSupplementVideoItem(candidate, scanCtx)
                    }
                }.awaitAll().filterNotNull()
            }
        }

        val regular = ArrayList<VideoItem>(verifiedItems.size)
        val hiddenBoundary = ArrayList<VideoItem>()
        val pathsToIndex = ArrayList<Pair<String, String>>(verifiedItems.size)
        for ((video, isHiddenBoundary) in verifiedItems) {
            if (isHiddenBoundary) {
                hiddenBoundary.add(video)
            } else {
                regular.add(video)
            }
            if (video.path.isNotBlank()) {
                pathsToIndex.add(video.path to video.mimeType)
            }
        }

        UnindexedSupplementResult(
            regularVideos = regular,
            hiddenNomediaVideos = hiddenBoundary,
            newlyDiscoveredPathsToIndex = pathsToIndex
        )
    }

    /**
     * Asynchronously submits newly discovered valid unindexed video paths to Android's
     * [MediaScannerConnection] so MediaStore indexes them natively for future launches.
     * Debounced per `(path, size, lastModified)` within the process to prevent redundant broadcasts.
     */
    fun requestMediaStoreIndexingAsync(pathsAndMimes: List<Pair<String, String>>) {
        if (pathsAndMimes.isEmpty()) return
        val pendingPaths = ArrayList<String>(pathsAndMimes.size)
        val pendingMimes = ArrayList<String>(pathsAndMimes.size)
        for ((path, mime) in pathsAndMimes) {
            if (path.isBlank()) continue
            val file = File(path)
            if (!file.isFile) continue
            val sigKey = "${path.lowercase(Locale.US)}|${file.length()}|${file.lastModified()}"
            if (mediaScannerRequestedSignatures.add(sigKey)) {
                pendingPaths.add(path)
                pendingMimes.add(mime.ifBlank { "video/*" })
            }
        }
        if (pendingPaths.isEmpty()) return
        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                pendingPaths.toTypedArray(),
                pendingMimes.toTypedArray(),
                null
            )
        } catch (_: Exception) {
        }
    }

    private fun buildSupplementScanContext(
        existingVideos: List<VideoItem>,
        enabledExts: Set<String>,
        showHiddenFolders: Boolean,
        newThresholdSec: Long
    ): SupplementScanContext {
        val knownMediaKeysLower = HashSet<String>(existingVideos.size * 3 + 32)
        val existingBucketByDirLower = HashMap<String, Pair<String, String>>()
        val dirCanonicalLookup = HashMap<String, String>()

        for (video in existingVideos) {
            val uriLower = video.uri.toString().lowercase(Locale.US)
            knownMediaKeysLower.add(uriLower)
            val rawPath = video.path
            if (rawPath.isNotBlank() &&
                !rawPath.startsWith("content://", ignoreCase = true) &&
                !rawPath.startsWith("http://", ignoreCase = true) &&
                !rawPath.startsWith("https://", ignoreCase = true)
            ) {
                val normPath = normalizeFolderPath(rawPath)
                knownMediaKeysLower.add(normPath.lowercase(Locale.US))

                val slashIdx = normPath.lastIndexOf('/')
                if (slashIdx > 0) {
                    val parentNorm = normPath.substring(0, slashIdx)
                    val fileName = normPath.substring(slashIdx + 1)
                    val canonicalParent = dirCanonicalLookup.getOrPut(parentNorm) {
                        val resolved = canonicalOrNull(File(parentNorm)) ?: parentNorm
                        normalizeFolderPath(resolved)
                    }
                    val canonicalFile = "$canonicalParent/$fileName"
                    canonicalPathCache.putIfAbsent(rawPath, canonicalFile)
                    knownMediaKeysLower.add(canonicalFile.lowercase(Locale.US))

                    val canonicalDirLower = canonicalParent.lowercase(Locale.US)
                    if (video.bucketId.isNotBlank() && !existingBucketByDirLower.containsKey(canonicalDirLower)) {
                        existingBucketByDirLower[canonicalDirLower] = video.bucketId to video.bucketName
                    }
                }
            }
        }

        val primaryVaultFile = OnyxVaultHeaderLock.primaryVaultDir()
        val legacyVaultFile = OnyxVaultHeaderLock.legacyVaultDir(context)
        val blockedVaultDirs = LinkedHashSet<String>().apply {
            add(primaryVaultFile.absolutePath.replace('\\', '/').trimEnd('/'))
            canonicalOrNull(primaryVaultFile)?.let { add(it.replace('\\', '/').trimEnd('/')) }
            add(legacyVaultFile.absolutePath.replace('\\', '/').trimEnd('/'))
            canonicalOrNull(legacyVaultFile)?.let { add(it.replace('\\', '/').trimEnd('/')) }
        }.filter { it.isNotBlank() }

        val blockedFileKeysLower = HashSet<String>()
        prefs.getVaultMediaEntries().forEach { entry ->
            if (entry.originalUriString.isNotBlank()) {
                blockedFileKeysLower.add(entry.originalUriString.lowercase(Locale.US))
            }
            if (entry.originalPath.isNotBlank()) {
                val norm = normalizeFolderPath(entry.originalPath)
                blockedFileKeysLower.add(norm.lowercase(Locale.US))
                resolveAndCacheCanonicalPath(entry.originalPath)?.let {
                    blockedFileKeysLower.add(normalizeFolderPath(it).lowercase(Locale.US))
                }
            }
            if (entry.vaultFilePath.isNotBlank()) {
                val norm = normalizeFolderPath(entry.vaultFilePath)
                blockedFileKeysLower.add(norm.lowercase(Locale.US))
            }
        }

        val deletedLower = prefs.deletedVideoUris.mapTo(HashSet()) { it.lowercase(Locale.US) }
        val vaultHiddenLower = prefs.vaultHiddenUris.mapTo(HashSet()) { it.lowercase(Locale.US) }
        val savedProgressMap = prefs.getAllSavedProgressMap()
        val customTitlesMap = prefs.getCustomVideoTitlesSnapshot()

        return SupplementScanContext(
            enabledExts = enabledExts,
            showHiddenFolders = showHiddenFolders,
            blockedVaultDirs = blockedVaultDirs,
            knownMediaKeysLower = knownMediaKeysLower,
            existingBucketByDirLower = existingBucketByDirLower,
            blockedFileKeysLower = blockedFileKeysLower,
            deletedUris = deletedLower,
            vaultHiddenUris = vaultHiddenLower,
            savedProgressMap = savedProgressMap,
            customTitlesMap = customTitlesMap,
            hasCustomTitles = customTitlesMap.isNotEmpty(),
            newThresholdSec = newThresholdSec
        )
    }

    private suspend fun collectUnindexedCandidatesInTopDir(
        topDir: File,
        rootNormalized: String,
        scanCtx: SupplementScanContext
    ): List<UnindexedCandidate> {
        val ctx = currentCoroutineContext()
        ctx.ensureActive()
        val candidates = ArrayList<UnindexedCandidate>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            collectUnindexedCandidatesNio(topDir, rootNormalized, scanCtx, ctx, candidates)
        } else {
            collectUnindexedCandidatesLegacy(
                dir = topDir,
                depthFromTopDir = 0,
                rootNormalized = rootNormalized,
                insideHiddenBoundary = false,
                scanCtx = scanCtx,
                out = candidates
            )
        }
        return candidates
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun collectUnindexedCandidatesNio(
        topDir: File,
        rootNormalized: String,
        scanCtx: SupplementScanContext,
        coroutineContext: CoroutineContext,
        out: MutableList<UnindexedCandidate>
    ) {
        val startPath = try {
            topDir.toPath()
        } catch (_: Exception) {
            return
        }
        val startNameCount = startPath.nameCount
        var currentDirPathKey = ""
        var currentCanonicalDir = ""
        var currentBucketName = topDir.name.ifBlank { "Internal Storage" }
        var firstHiddenDepth: Int? = null

        try {
            Files.walkFileTree(
                startPath,
                EnumSet.noneOf(FileVisitOption::class.java),
                MAX_SUPPLEMENT_DEPTH + 1,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (!coroutineContext.isActive) throw CancellationException()
                        if (attrs.isSymbolicLink) return FileVisitResult.SKIP_SUBTREE

                        val depth = dir.nameCount - startNameCount
                        if (depth > MAX_SUPPLEMENT_DEPTH) return FileVisitResult.SKIP_SUBTREE

                        val dirFile = dir.toFile()
                        val dirName = dir.fileName?.toString().orEmpty()
                        val absNormalized = dir.toString().replace('\\', '/').trimEnd('/')
                        if (scanCtx.isHeavyExcludedPath(absNormalized, rootNormalized)) {
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        val canonicalDir = (canonicalOrNull(dirFile) ?: absNormalized)
                            .replace('\\', '/')
                            .trimEnd('/')
                        val isVault = scanCtx.isVaultDirectoryFast(dirName, absNormalized) ||
                            scanCtx.isVaultPathCanonical(canonicalDir)
                        val hasNomedia = try {
                            File(dirFile, ".nomedia").exists()
                        } catch (_: Exception) {
                            false
                        }
                        if (shouldSkipSupplementDirectory(
                                dirName = dirName,
                                hasNomedia = hasNomedia,
                                showHiddenFolders = scanCtx.showHiddenFolders,
                                isVaultDir = isVault
                            )
                        ) {
                            return FileVisitResult.SKIP_SUBTREE
                        }
                        if (!scanCtx.visitedCanonicalDirsLower.add(canonicalDir.lowercase(Locale.US))) {
                            return FileVisitResult.SKIP_SUBTREE
                        }

                        if (firstHiddenDepth == null && (hasNomedia || dirName.startsWith("."))) {
                            firstHiddenDepth = depth
                        }
                        currentDirPathKey = absNormalized
                        currentCanonicalDir = canonicalDir
                        currentBucketName = dirName.ifBlank { "Internal Storage" }
                        return FileVisitResult.CONTINUE
                    }

                    override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                        val depth = dir.nameCount - startNameCount
                        if (firstHiddenDepth == depth) {
                            firstHiddenDepth = null
                        }
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (!coroutineContext.isActive) throw CancellationException()
                        if (!attrs.isRegularFile || attrs.isSymbolicLink) return FileVisitResult.CONTINUE
                        val sizeBytes = attrs.size()
                        val fileName = file.fileName?.toString() ?: return FileVisitResult.CONTINUE
                        if (!isEligibleUnindexedVideoFile(fileName, sizeBytes, scanCtx.enabledExts)) {
                            return FileVisitResult.CONTINUE
                        }

                        val parentPath = file.parent ?: return FileVisitResult.CONTINUE
                        val parentNorm = parentPath.toString().replace('\\', '/').trimEnd('/')
                        if (parentNorm != currentDirPathKey) {
                            val canonicalDir = (canonicalOrNull(parentPath.toFile()) ?: parentNorm)
                                .replace('\\', '/')
                                .trimEnd('/')
                            if (scanCtx.isVaultPathCanonical(canonicalDir)) return FileVisitResult.CONTINUE
                            currentDirPathKey = parentNorm
                            currentCanonicalDir = canonicalDir
                            currentBucketName = parentPath.fileName?.toString()?.takeIf { it.isNotBlank() } ?: "Internal Storage"
                        }

                        val lastModifiedMs = attrs.lastModifiedTime()?.toMillis()?.coerceAtLeast(0L) ?: 0L
                        buildCandidateIfUnindexed(
                            file = file.toFile(),
                            fileName = fileName,
                            sizeBytes = sizeBytes,
                            lastModifiedMs = lastModifiedMs,
                            canonicalDir = currentCanonicalDir,
                            bucketName = currentBucketName,
                            isInsideHiddenBoundary = firstHiddenDepth != null,
                            scanCtx = scanCtx
                        )?.let { out.add(it) }
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFileFailed(file: Path, exc: IOException?): FileVisitResult {
                        return FileVisitResult.CONTINUE
                    }
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        }
    }

    private suspend fun collectUnindexedCandidatesLegacy(
        dir: File,
        depthFromTopDir: Int,
        rootNormalized: String,
        insideHiddenBoundary: Boolean,
        scanCtx: SupplementScanContext,
        out: MutableList<UnindexedCandidate>
    ) {
        currentCoroutineContext().ensureActive()
        if (depthFromTopDir > MAX_SUPPLEMENT_DEPTH) return

        val dirName = dir.name
        val absNormalized = dir.absolutePath.replace('\\', '/').trimEnd('/')
        if (scanCtx.isHeavyExcludedPath(absNormalized, rootNormalized)) return

        val canonicalDir = (canonicalOrNull(dir) ?: absNormalized).replace('\\', '/').trimEnd('/')
        val isVault = scanCtx.isVaultDirectoryFast(dirName, absNormalized) ||
            scanCtx.isVaultPathCanonical(canonicalDir)
        val hasNomedia = try {
            File(dir, ".nomedia").exists()
        } catch (_: Exception) {
            false
        }
        if (shouldSkipSupplementDirectory(
                dirName = dirName,
                hasNomedia = hasNomedia,
                showHiddenFolders = scanCtx.showHiddenFolders,
                isVaultDir = isVault
            )
        ) {
            return
        }
        if (!scanCtx.visitedCanonicalDirsLower.add(canonicalDir.lowercase(Locale.US))) {
            return
        }

        val nowInsideHiddenBoundary = insideHiddenBoundary || hasNomedia || dirName.startsWith(".")
        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        } ?: return

        val bucketName = dirName.ifBlank { "Internal Storage" }
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) {
                if (depthFromTopDir < MAX_SUPPLEMENT_DEPTH) {
                    collectUnindexedCandidatesLegacy(
                        dir = child,
                        depthFromTopDir = depthFromTopDir + 1,
                        rootNormalized = rootNormalized,
                        insideHiddenBoundary = nowInsideHiddenBoundary,
                        scanCtx = scanCtx,
                        out = out
                    )
                }
            } else if (child.isFile) {
                val sizeBytes = try {
                    child.length()
                } catch (_: Exception) {
                    0L
                }
                val fileName = child.name
                if (!isEligibleUnindexedVideoFile(fileName, sizeBytes, scanCtx.enabledExts)) {
                    continue
                }
                val lastModifiedMs = try {
                    child.lastModified().coerceAtLeast(0L)
                } catch (_: Exception) {
                    0L
                }
                buildCandidateIfUnindexed(
                    file = child,
                    fileName = fileName,
                    sizeBytes = sizeBytes,
                    lastModifiedMs = lastModifiedMs,
                    canonicalDir = canonicalDir,
                    bucketName = bucketName,
                    isInsideHiddenBoundary = nowInsideHiddenBoundary,
                    scanCtx = scanCtx
                )?.let { out.add(it) }
            }
        }
    }

    private fun buildCandidateIfUnindexed(
        file: File,
        fileName: String,
        sizeBytes: Long,
        lastModifiedMs: Long,
        canonicalDir: String,
        bucketName: String,
        isInsideHiddenBoundary: Boolean,
        scanCtx: SupplementScanContext
    ): UnindexedCandidate? {
        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex >= fileName.lastIndex) return null
        val ext = fileName.substring(dotIndex + 1).lowercase(Locale.US)
        val absPath = file.absolutePath
        val absNormLower = normalizeFolderPath(absPath).lowercase(Locale.US)
        val canonicalFile = "$canonicalDir/$fileName"
        val canonicalFileLower = normalizeFolderPath(canonicalFile).lowercase(Locale.US)
        val fileUriStr = Uri.fromFile(File(canonicalFile)).toString()

        if (scanCtx.isKnownOrBlockedFile(fileUriStr, absNormLower, canonicalFileLower)) {
            return null
        }
        val altFileUriStr = Uri.fromFile(file).toString()
        if (altFileUriStr != fileUriStr && scanCtx.isKnownOrBlockedFile(altFileUriStr, absNormLower, canonicalFileLower)) {
            return null
        }
        if (!scanCtx.claimedCanonicalFilesLower.add(canonicalFileLower)) {
            return null
        }

        canonicalPathCache[absPath] = canonicalFile
        canonicalPathCache[canonicalFile] = canonicalFile

        return UnindexedCandidate(
            file = file,
            fileName = fileName,
            absPath = absPath,
            canonicalDir = canonicalDir,
            canonicalFile = canonicalFile,
            sizeBytes = sizeBytes,
            lastModifiedMs = lastModifiedMs,
            ext = ext,
            bucketName = bucketName,
            isInsideHiddenBoundary = isInsideHiddenBoundary
        )
    }

    private fun verifyAndBuildSupplementVideoItem(
        candidate: UnindexedCandidate,
        scanCtx: SupplementScanContext
    ): Pair<VideoItem, Boolean>? {
        val cachedPersistent = OnyxVideoMetadataCache.get(candidate.canonicalFile, candidate.sizeBytes, candidate.lastModifiedMs)
            ?: OnyxVideoMetadataCache.get(candidate.absPath, candidate.sizeBytes, candidate.lastModifiedMs)
        val cachedRam = probedMetaCache[candidate.canonicalFile]?.takeIf {
            it.sizeBytes == candidate.sizeBytes && it.lastModifiedMs == candidate.lastModifiedMs
        }

        val cachedAnomalousMp4 = cachedPersistent != null &&
            isAnomalousMp4Duration(candidate.ext, candidate.sizeBytes, cachedPersistent.durationMs)
        val resolvedMeta = when {
            cachedPersistent != null &&
                !cachedAnomalousMp4 &&
                isPlayableProbedMetadata(cachedPersistent.durationMs, cachedPersistent.width, cachedPersistent.height) -> {
                ProbedVideoMeta(
                    sizeBytes = candidate.sizeBytes,
                    lastModifiedMs = candidate.lastModifiedMs,
                    durationMs = cachedPersistent.durationMs,
                    width = cachedPersistent.width,
                    height = cachedPersistent.height,
                    frameRate = cachedPersistent.frameRate
                )
            }
            cachedRam != null && isPlayableProbedMetadata(cachedRam.durationMs, cachedRam.width, cachedRam.height) -> {
                cachedRam
            }
            else -> {
                val probed = probeVideoMetadata(candidate.file, candidate.sizeBytes, candidate.lastModifiedMs)
                    ?: return null
                if (!isPlayableProbedMetadata(probed.durationMs, probed.width, probed.height)) {
                    return null
                }
                probedMetaCache[candidate.canonicalFile] = probed
                OnyxVideoMetadataCache.put(
                    context = context,
                    path = candidate.canonicalFile,
                    sizeBytes = candidate.sizeBytes,
                    lastModifiedMs = candidate.lastModifiedMs,
                    meta = CachedVideoMeta(
                        durationMs = probed.durationMs,
                        width = probed.width,
                        height = probed.height,
                        frameRate = probed.frameRate
                    )
                )
                probed
            }
        }

        val canonicalFileObj = File(candidate.canonicalFile)
        val fileUri = Uri.fromFile(canonicalFileObj)
        val fileUriStr = fileUri.toString()
        val lastModifiedSec = (candidate.lastModifiedMs / 1000L).coerceAtLeast(0L)
        val dotIndex = candidate.fileName.lastIndexOf('.')
        val defaultTitle = if (dotIndex > 0) candidate.fileName.substring(0, dotIndex) else candidate.fileName
        val title = if (scanCtx.hasCustomTitles) {
            scanCtx.customTitlesMap[prefs.customTitleKeyFor(fileUriStr)] ?: defaultTitle
        } else {
            defaultTitle
        }

        val existingBucket = scanCtx.existingBucketByDirLower[candidate.canonicalDir.lowercase(Locale.US)]
        val bucketId = existingBucket?.first?.takeIf { it.isNotBlank() }
            ?: "sup_dir_${fnv1a64Hex(candidate.canonicalDir.lowercase(Locale.US))}"
        val bucketName = existingBucket?.second?.takeIf { it.isNotBlank() }
            ?: candidate.bucketName

        val saved = scanCtx.savedProgressMap[fileUriStr]
        val stableId = -((fnv1a64("sup:${candidate.canonicalFile}") and Long.MAX_VALUE).coerceAtLeast(1L))
        val width = resolvedMeta.width.takeIf { it > 0 } ?: 1920
        val height = resolvedMeta.height.takeIf { it > 0 } ?: 1080
        val frameRate = resolvedMeta.frameRate.takeIf { it in 1f..240f } ?: 0f

        val video = VideoItem(
            id = stableId,
            uri = fileUri,
            title = title,
            displayName = candidate.fileName,
            durationMs = resolvedMeta.durationMs,
            sizeBytes = candidate.sizeBytes,
            dateAddedSec = lastModifiedSec,
            dateModifiedSec = lastModifiedSec,
            width = width,
            height = height,
            frameRate = frameRate,
            bucketId = bucketId,
            bucketName = bucketName,
            path = candidate.canonicalFile,
            mimeType = mimeTypeForExtension(candidate.ext),
            lastPositionMs = saved?.positionMs ?: 0L,
            watchCount = saved?.watchCount ?: 0,
            lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
            isSampleStream = false,
            explicitWatched = saved?.explicitWatched,
            newThresholdSeconds = scanCtx.newThresholdSec
        )
        return video to candidate.isInsideHiddenBoundary
    }

    private fun extractMetadataFromRetriever(
        retriever: MediaMetadataRetriever,
        sizeBytes: Long,
        lastModifiedMs: Long
    ): ProbedVideoMeta {
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        val (width, height) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
        val fps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toFloatOrNull()?.takeIf { it in 1f..240f } ?: 0f
        } else {
            0f
        }
        return ProbedVideoMeta(
            sizeBytes = sizeBytes,
            lastModifiedMs = lastModifiedMs,
            durationMs = durationMs,
            width = width,
            height = height,
            frameRate = fps
        )
    }

    private fun isAnomalousMp4Duration(ext: String, sizeBytes: Long, durationMs: Long): Boolean {
        val norm = ext.lowercase(Locale.US)
        if (norm != "mp4" && norm != "m4v" && norm != "mov") return false
        return durationMs <= 0L || (sizeBytes > 50L * 1024L * 1024L && durationMs < 120_000L)
    }

    private fun probeMissingFpsViaMediaExtractor(file: File): Float {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            var videoTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrack = i
                    format = f
                    break
                }
            }
            if (videoTrack < 0 || format == null) return 0f
            if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                val fps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                    .getOrElse { runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrDefault(0f) }
                if (fps in 1f..240f) return fps
            }
            extractor.selectTrack(videoTrack)
            val timestamps = LongArray(11)
            var count = 0
            while (count < timestamps.size) {
                val t = extractor.sampleTime
                if (t < 0L) break
                timestamps[count++] = t
                if (!extractor.advance()) break
            }
            if (count < 3) return 0f
            val deltas = LongArray(count - 1)
            var valid = 0
            for (i in 0 until count - 1) {
                val d = timestamps[i + 1] - timestamps[i]
                if (d in 4_000L..1_000_000L) {
                    deltas[valid++] = d
                }
            }
            if (valid < 2) return 0f
            Arrays.sort(deltas, 0, valid)
            val medianUs = deltas[valid / 2]
            if (medianUs <= 0L) return 0f
            val fps = (1_000_000.0 / medianUs.toDouble()).toFloat()
            if (fps in 1f..240f) fps else 0f
        } catch (_: Throwable) {
            0f
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun probeVideoMetadata(
        file: File,
        sizeBytes: Long,
        lastModifiedMs: Long
    ): ProbedVideoMeta? {
        val retriever = MediaMetadataRetriever()
        var fis: FileInputStream? = null
        val baseMeta = try {
            var sourceSet = try {
                val stream = FileInputStream(file)
                fis = stream
                retriever.setDataSource(stream.fd)
                true
            } catch (_: Throwable) {
                try {
                    fis?.close()
                } catch (_: Throwable) {
                }
                fis = null
                false
            }
            if (!sourceSet) {
                sourceSet = try {
                    retriever.setDataSource(file.absolutePath)
                    true
                } catch (_: Throwable) {
                    false
                }
            }
            if (!sourceSet) null else extractMetadataFromRetriever(retriever, sizeBytes, lastModifiedMs)
        } catch (_: Throwable) {
            null
        } finally {
            try {
                fis?.close()
            } catch (_: Throwable) {
            }
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        } ?: return null

        val ext = file.extension.lowercase(Locale.US)
        val isMp4Family = ext == "mp4" || ext == "m4v" || ext == "mov"
        var resolvedDurationMs = baseMeta.durationMs
        var resolvedFps = baseMeta.frameRate
        val anomalousMp4 = isAnomalousMp4Duration(ext, sizeBytes, resolvedDurationMs)

        if (isMp4Family && (anomalousMp4 || resolvedFps <= 0f)) {
            val mp4Probe = runCatching { OnyxMp4BoxProber.probe(file) }.getOrNull()
            if (mp4Probe != null) {
                if (anomalousMp4 && mp4Probe.realDurationMs > resolvedDurationMs) {
                    resolvedDurationMs = mp4Probe.realDurationMs
                }
                if (resolvedFps <= 0f && mp4Probe.realFps in 1f..240f) {
                    resolvedFps = mp4Probe.realFps
                }
            }
        }
        if (resolvedFps <= 0f) {
            resolvedFps = probeMissingFpsViaMediaExtractor(file)
        }

        return if (resolvedDurationMs != baseMeta.durationMs || resolvedFps != baseMeta.frameRate) {
            baseMeta.copy(durationMs = resolvedDurationMs, frameRate = resolvedFps)
        } else {
            baseMeta
        }
    }

    companion object {
        private const val MAX_HIDDEN_DISCOVERY_DEPTH = 4
        private const val MAX_INSIDE_DOT_FOLDER_DEPTH = 3
        private const val MAX_SUPPLEMENT_DEPTH = 6
        const val MIN_SUPPLEMENT_VIDEO_SIZE_BYTES = 256L * 1024L

        @OptIn(ExperimentalCoroutinesApi::class)
        private val hiddenScanDispatcher = Dispatchers.IO.limitedParallelism(4)

        @OptIn(ExperimentalCoroutinesApi::class)
        private val supplementScanDispatcher = Dispatchers.IO.limitedParallelism(4)

        @OptIn(ExperimentalCoroutinesApi::class)
        private val supplementProbeDispatcher = Dispatchers.IO.limitedParallelism(3)

        private val HIDDEN_VIDEO_ORDER: Comparator<VideoItem> =
            compareBy<VideoItem> { it.bucketId }.thenBy { it.path }

        private val PHASE1_TOP_USER_FOLDERS: Set<String> = setOf(
            "download",
            "movies",
            "dcim",
            "documents",
            "videos"
        )

        val STRICT_SUPPLEMENT_VIDEO_EXTENSIONS: Set<String> = setOf(
            "mkv", "mp4", "m4v", "webm", "mov", "avi",
            "ts", "m2ts", "flv", "3gp", "wmv", "mpg", "mpeg"
        )

        val EXTRA_SUPPLEMENT_VIDEO_EXTENSIONS: Set<String> = setOf(
            "m2ts", "wmv", "mpg", "mpeg"
        )

        val TEMP_PARTIAL_FILE_SUFFIXES: List<String> = listOf(
            ".part", ".tmp", ".!qb", ".crdownload", ".download"
        )

        private val SUPPLEMENT_ALWAYS_BLOCKED_DIR_NAMES: Set<String> = setOf(
            "android",
            "lost.dir",
            "lost+found",
            ".thumbnails",
            ".trash",
            "trash",
            "cache",
            "temp",
            ".cache",
            ".temp",
            ".tmp",
            ".exo",
            ".okhttp",
            ".onyxvault",
            ".onyx_vault",
            ".recyclebin",
            ".recycle",
            ".android_secure",
            ".spotlight-v100",
            ".fseventsd",
            ".trashes",
            ".temporaryitems"
        )

        private val mediaScannerRequestedSignatures = ConcurrentHashMap.newKeySet<String>()

        internal fun isAlwaysBlockedSupplementDirName(dirName: String): Boolean {
            if (dirName.isBlank()) return true
            val lower = dirName.lowercase(Locale.US)
            if (lower in SUPPLEMENT_ALWAYS_BLOCKED_DIR_NAMES) return true
            if (EXCLUDED_DIR_PREFIXES.any { lower.startsWith(it) }) return true
            return false
        }

        internal fun shouldSkipSupplementDirectory(
            dirName: String,
            hasNomedia: Boolean,
            showHiddenFolders: Boolean,
            isVaultDir: Boolean = false
        ): Boolean {
            if (isVaultDir) return true
            if (isAlwaysBlockedSupplementDirName(dirName)) return true
            if (dirName.startsWith(".") && !showHiddenFolders) return true
            if (hasNomedia && !showHiddenFolders) return true
            return false
        }

        internal fun isExtensionAllowedForSupplement(
            extLower: String,
            enabledExts: Set<String>
        ): Boolean {
            if (extLower !in STRICT_SUPPLEMENT_VIDEO_EXTENSIONS) return false
            if (enabledExts.isEmpty()) return true
            val normalizedEnabled = enabledExts
                .map { it.trim().lowercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .toSet()
            if (normalizedEnabled.isEmpty()) return true
            val disabledDefaults = NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS - normalizedEnabled
            return extLower !in disabledDefaults
        }

        internal fun isEligibleUnindexedVideoFile(
            fileName: String,
            sizeBytes: Long,
            enabledExts: Set<String> = NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS
        ): Boolean {
            if (fileName.isBlank()) return false
            val trimmed = fileName.trim()
            if (trimmed.startsWith(".")) return false
            val lower = trimmed.lowercase(Locale.US)
            if (lower.endsWith(OnyxVaultHeaderLock.VAULT_FILE_EXTENSION)) return false
            if (TEMP_PARTIAL_FILE_SUFFIXES.any { lower.endsWith(it) }) return false
            if (sizeBytes < MIN_SUPPLEMENT_VIDEO_SIZE_BYTES) return false

            val dotIdx = trimmed.lastIndexOf('.')
            if (dotIdx <= 0 || dotIdx >= trimmed.lastIndex) return false
            val ext = trimmed.substring(dotIdx + 1).lowercase(Locale.US)
            return isExtensionAllowedForSupplement(ext, enabledExts)
        }

        internal fun isPlayableProbedMetadata(durationMs: Long, width: Int, height: Int): Boolean {
            return durationMs > 0L || (width > 0 && height > 0)
        }

        private const val NON_EMPTY_VIDEO_SELECTION = "${MediaStore.Video.Media.SIZE} > 0"
        private const val SORT_ORDER_DATE_MODIFIED_DESC = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        private val SIGNATURE_PROJECTION: Array<String> = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATE_MODIFIED
        )

        private val MINIMAL_PROJECTION_LEGACY: Array<String> = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE
        )

        private val MINIMAL_PROJECTION_Q_PLUS: Array<String> = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.RELATIVE_PATH,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE
        )

        @Volatile
        private var hasCheckedLegacyDemoFile: Boolean = false

        private val ANDROID_RESTRICTED_SUBDIRS: Set<String> = setOf("data", "obb", "media")

        private val EXCLUDED_HEAVY_RELATIVE_PATHS: Set<String> = setOf(
            "android",
            "whatsapp/media/whatsapp images",
            "whatsapp/media/whatsapp stickers",
            "whatsapp/media/whatsapp voice notes",
            "whatsapp/media/whatsapp animated gifs",
            "telegram/telegram images",
            "dcim/.thumbnails"
        )

        private val EXCLUDED_HEAVY_PATH_SUFFIXES: List<String> = listOf(
            "/whatsapp/media/whatsapp images",
            "/whatsapp/media/whatsapp stickers",
            "/whatsapp/media/whatsapp voice notes",
            "/whatsapp/media/whatsapp animated gifs",
            "/telegram/telegram images",
            "/dcim/.thumbnails"
        )

        private val EXCLUDED_DIR_NAMES: Set<String> = setOf(
            ".onyxvault",
            ".onyx_vault",
            ".thumbnails",
            ".trash",
            ".recyclebin",
            ".recycle",
            ".cache",
            ".temp",
            ".tmp",
            ".exo",
            ".okhttp",
            "lost+found",
            ".android_secure",
            ".spotlight-v100",
            ".fseventsd",
            ".trashes",
            ".temporaryitems"
        )

        private val EXCLUDED_DIR_PREFIXES: List<String> = listOf(
            ".thumbdata",
            ".trashed"
        )

        private data class ProbedVideoMeta(
            val sizeBytes: Long,
            val lastModifiedMs: Long,
            val durationMs: Long,
            val width: Int,
            val height: Int,
            val frameRate: Float
        )

        private val probedMetaCache = ConcurrentHashMap<String, ProbedVideoMeta>()
        private val canonicalPathCache = ConcurrentHashMap<String, String>()

        /**
         * Resolves and caches [File.canonicalPath] strictly on a background IO thread.
         */
        internal fun resolveAndCacheCanonicalPath(path: String): String? {
            if (path.isBlank()) return null
            canonicalPathCache[path]?.let { return it }
            val resolved = canonicalOrNull(File(path)) ?: return null
            canonicalPathCache[path] = resolved
            return resolved
        }

        /**
         * Pure in-memory merge + canonical deduplication used by Flow `combine(...)`.
         * Never performs disk I/O (uses canonical paths pre-resolved on Dispatchers.IO).
         */
        fun mergeAndDeduplicateVideos(
            normalVideos: List<VideoItem>,
            hiddenVideos: List<VideoItem>,
            showHiddenFolders: Boolean
        ): List<VideoItem> {
            val includeHidden = showHiddenFolders && hiddenVideos.isNotEmpty()
            val estimatedSize = normalVideos.size + (if (includeHidden) hiddenVideos.size else 0)
            if (estimatedSize == 0) return emptyList()
            val merged = ArrayList<VideoItem>(estimatedSize)
            val seenKeys = HashSet<String>(estimatedSize * 3 + 16)

            for (video in normalVideos) {
                val uriStr = video.uri.toString()
                val normalizedPath = normalizeFolderPath(video.path).lowercase(Locale.US)
                val cachedCanonical = if (video.path.isNotBlank()) {
                    canonicalPathCache[video.path]?.let { normalizeFolderPath(it).lowercase(Locale.US) }
                } else {
                    null
                }
                if (uriStr in seenKeys) continue
                if (normalizedPath.isNotBlank() && normalizedPath in seenKeys) continue
                if (cachedCanonical != null && cachedCanonical in seenKeys) continue

                merged.add(video)
                seenKeys.add(uriStr)
                if (normalizedPath.isNotBlank()) seenKeys.add(normalizedPath)
                if (cachedCanonical != null) seenKeys.add(cachedCanonical)
            }

            if (includeHidden) {
                for (hidden in hiddenVideos) {
                    val uriStr = hidden.uri.toString()
                    val rawPath = hidden.path
                    if (hasVaultPathSegment(rawPath) || hasVaultPathSegment(uriStr)) continue
                    val normalizedPath = normalizeFolderPath(rawPath).lowercase(Locale.US)
                    val cachedCanonical = if (rawPath.isNotBlank()) {
                        canonicalPathCache[rawPath]?.let { normalizeFolderPath(it).lowercase(Locale.US) }
                    } else {
                        null
                    }
                    if (cachedCanonical != null && hasVaultPathSegment(cachedCanonical)) continue

                    if (uriStr in seenKeys) continue
                    if (normalizedPath.isNotBlank() && normalizedPath in seenKeys) continue
                    if (cachedCanonical != null && cachedCanonical in seenKeys) continue

                    merged.add(hidden)
                    seenKeys.add(uriStr)
                    if (normalizedPath.isNotBlank()) seenKeys.add(normalizedPath)
                    if (cachedCanonical != null) seenKeys.add(cachedCanonical)
                }
            }

            return merged
        }

        fun hasVaultPathSegment(pathOrUri: String?): Boolean {
            if (pathOrUri.isNullOrBlank()) return false
            if (OnyxVaultHeaderLock.isVaultPath(pathOrUri)) return true
            val normalized = pathOrUri.replace('\\', '/')
            return normalized.split('/').any { segment ->
                segment.equals(OnyxVaultHeaderLock.PRIMARY_VAULT_DIR_NAME, ignoreCase = true) ||
                    segment.equals(OnyxVaultHeaderLock.LEGACY_VAULT_DIR_NAME, ignoreCase = true)
            }
        }

        fun isInsideDotFolderPath(path: String?): Boolean {
            if (path.isNullOrBlank()) return false
            val normalized = path.replace('\\', '/')
            val parentPath = normalized.substringBeforeLast('/', missingDelimiterValue = "")
            if (parentPath.isBlank()) return false
            return parentPath.split('/').any { segment ->
                segment.length > 1 && segment.startsWith(".") && segment != ".."
            }
        }

        private fun canonicalOrNull(file: File): String? {
            return try {
                file.canonicalPath
            } catch (_: Exception) {
                try {
                    file.absolutePath
                } catch (_: Exception) {
                    null
                }
            }
        }

        private fun canonicalOrAbsolute(file: File): String {
            return canonicalOrNull(file).orEmpty()
        }

        private fun fnv1a64(input: String): Long {
            var hash = -3750763034362895579L
            for (ch in input) {
                hash = (hash xor ch.code.toLong()) * 1099511628211L
            }
            return hash
        }

        private fun fnv1a64Hex(input: String): String {
            return java.lang.Long.toHexString(fnv1a64(input))
        }

        private fun mimeTypeForExtension(ext: String): String {
            val lower = ext.lowercase(Locale.US)
            return when (lower) {
                "mkv" -> "video/x-matroska"
                "mp4", "m4v" -> "video/mp4"
                "webm" -> "video/webm"
                "avi" -> "video/x-msvideo"
                "mov" -> "video/quicktime"
                "flv" -> "video/x-flv"
                "ts", "m2ts", "mts" -> "video/mp2t"
                "3gp" -> "video/3gpp"
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(lower) ?: "video/*"
            }
        }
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
                frameRate = 0f,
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
                frameRate = 0f,
                bucketId = folderName.lowercase(java.util.Locale.ROOT).replace(" ", "_"),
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
        if (videos.isEmpty()) return emptyList()

        class FolderBucket(
            val groupKey: String,
            val rawBucketId: String,
            var displayName: String,
            val folderPath: String,
            val videos: MutableList<VideoItem> = ArrayList(),
            val seenVideoKeys: HashSet<String> = HashSet()
        )

        val buckets = LinkedHashMap<String, FolderBucket>()
        for (video in videos) {
            val rawFolderPath = if (
                video.path.isNotBlank() &&
                !video.path.startsWith("content://", ignoreCase = true) &&
                !video.path.startsWith("http://", ignoreCase = true) &&
                !video.path.startsWith("https://", ignoreCase = true)
            ) {
                normalizeFolderPath(
                    video.path.replace('\\', '/').substringBeforeLast('/', missingDelimiterValue = "")
                )
            } else {
                ""
            }
            val normPathLower = rawFolderPath.lowercase(Locale.US)
            val rawBucketId = video.bucketId.trim()
            val groupKey = if (normPathLower.isNotBlank()) {
                "path:$normPathLower"
            } else {
                "bucket:${rawBucketId.lowercase(Locale.US)}"
            }

            val bucket = buckets.getOrPut(groupKey) {
                val fallbackPath = rawFolderPath.ifBlank {
                    normalizeFolderPath("/storage/emulated/0/${video.bucketName.ifBlank { "Internal Storage" }}")
                }
                FolderBucket(
                    groupKey = groupKey,
                    rawBucketId = rawBucketId,
                    displayName = video.bucketName.ifBlank {
                        fallbackPath.substringAfterLast('/', "Internal Storage").ifBlank { "Internal Storage" }
                    },
                    folderPath = fallbackPath
                )
            }

            if (bucket.displayName == "Internal Storage" &&
                video.bucketName.isNotBlank() &&
                video.bucketName != "Internal Storage"
            ) {
                bucket.displayName = video.bucketName
            }

            val uriDedupKey = "u:${video.uriString}"
            val pathDedupKey = normalizeFolderPath(video.path).lowercase(Locale.US)
            val isNewUri = bucket.seenVideoKeys.add(uriDedupKey)
            val isNewPath = pathDedupKey.isBlank() || bucket.seenVideoKeys.add("p:$pathDedupKey")
            if (isNewUri && isNewPath) {
                bucket.videos.add(video)
            }
        }

        // Disambiguate colliding bucketIds across genuinely distinct folder paths
        // (e.g., cloned storage / secondary volumes or 32-bit MediaStore BUCKET_ID collisions).
        val orderedBuckets = buckets.values.sortedWith(
            compareByDescending<FolderBucket> {
                it.folderPath.startsWith("/storage/emulated/0", ignoreCase = true)
            }.thenBy { it.folderPath.length }
        )
        val usedBucketIds = HashSet<String>(orderedBuckets.size * 2)
        val result = ArrayList<VideoFolder>(orderedBuckets.size)

        for (bucket in orderedBuckets) {
            val baseBucketId = bucket.rawBucketId.ifBlank {
                "dir_${fnv1a64Hex(bucket.groupKey).take(8)}"
            }
            var resolvedBucketId = baseBucketId
            if (!usedBucketIds.add(resolvedBucketId)) {
                val pathSuffix = fnv1a64Hex(bucket.groupKey).take(8)
                resolvedBucketId = "${baseBucketId}_$pathSuffix"
                var counter = 1
                while (!usedBucketIds.add(resolvedBucketId)) {
                    resolvedBucketId = "${baseBucketId}_${pathSuffix}_$counter"
                    counter++
                }
            }
            val normalizedVideos = if (resolvedBucketId == bucket.rawBucketId) {
                bucket.videos
            } else {
                bucket.videos.map { v ->
                    if (v.bucketId == resolvedBucketId) v else v.copy(bucketId = resolvedBucketId)
                }
            }
            result.add(
                VideoFolder(
                    bucketId = resolvedBucketId,
                    name = bucket.displayName,
                    path = bucket.folderPath,
                    videos = normalizedVideos,
                    containsLastPlayed = lastPlayedUri != null && normalizedVideos.any { it.uriString == lastPlayedUri }
                )
            )
        }
        return result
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
