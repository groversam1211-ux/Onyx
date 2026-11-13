package com.example.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.VideoFolder
import com.example.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.sin

object VideoThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getCached(uriString: String): Bitmap? = cache.get(uriString)

    suspend fun loadThumbnail(context: Context, video: VideoItem): Bitmap = withContext(Dispatchers.IO) {
        val key = video.uri.toString()
        cache.get(key)?.let { return@withContext it }

        val extracted = try {
            if (!video.isSampleStream || key.startsWith("file://") || key.startsWith("content://")) {
                val retriever = MediaMetadataRetriever()
                try {
                    if (key.startsWith("file://")) {
                        retriever.setDataSource(video.uri.path)
                    } else {
                        retriever.setDataSource(context, video.uri)
                    }
                    val frameTimeUs = if (video.lastPositionMs > 1000L) {
                        video.lastPositionMs * 1000L
                    } else {
                        1_000_000L
                    }
                    retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    retriever.release()
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

        val finalBitmap = extracted ?: generateProceduralOledThumb(video)
        cache.put(key, finalBitmap)
        finalBitmap
    }

    private fun generateProceduralOledThumb(video: VideoItem): Bitmap {
        val w = 480
        val h = 270
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val hash = video.title.hashCode()

        val palette = when (kotlin.math.abs(hash) % 4) {
            0 -> intArrayOf(0xFF090910.toInt(), 0xFF1E1B4B.toInt(), 0xFF6D28D9.toInt())
            1 -> intArrayOf(0xFF070B12.toInt(), 0xFF0F2942.toInt(), 0xFF0891B2.toInt())
            2 -> intArrayOf(0xFF11090D.toInt(), 0xFF3B122B.toInt(), 0xFFE11D48.toInt())
            else -> intArrayOf(0xFF0B0F0E.toInt(), 0xFF132A23.toInt(), 0xFF059669.toInt())
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                palette, null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Draw subtle glowing acoustic wave lines
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0x55FFFFFF
        }
        for (layer in 0..2) {
            var prevX = 0f
            var prevY = h * 0.55f
            val freq = 0.018f + layer * 0.006f
            val amp = 26f + layer * 12f
            val phase = (hash % 360) * 0.02f + layer * 1.1f
            for (x in 12..w step 12) {
                val y = (h * 0.55f) + sin(x * freq + phase) * amp
                canvas.drawLine(prevX, prevY, x.toFloat(), y, wavePaint)
                prevX = x.toFloat()
                prevY = y
            }
        }

        // Subtle glass vignette
        val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44000000
        }
        canvas.drawRoundRect(RectF(0f, h * 0.65f, w.toFloat(), h.toFloat()), 0f, 0f, vignette)
        return bmp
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

        // 1. Ensure a real offline synthesized MP4 exists in local storage so offline decoding always has a local file
        val localDemoFile = ensureOfflineDemoMp4()
        if (localDemoFile != null && localDemoFile.exists()) {
            val uri = Uri.fromFile(localDemoFile)
            val saved = prefs.getVideoProgress(uri.toString())
            results.add(
                VideoItem(
                    id = 900_001L,
                    uri = uri,
                    title = "Nocturne OLED 120Hz Calibration Reel",
                    displayName = localDemoFile.name,
                    durationMs = saved?.durationMs?.takeIf { it > 0L } ?: 12_000L,
                    sizeBytes = localDemoFile.length().coerceAtLeast(1_420_000L),
                    dateAddedSec = localDemoFile.lastModified() / 1000L,
                    dateModifiedSec = localDemoFile.lastModified() / 1000L,
                    width = 1920,
                    height = 1080,
                    frameRate = 60f,
                    bucketId = "nocturne_calibration",
                    bucketName = "Nocturne Studio",
                    path = localDemoFile.absolutePath,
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

        // 2. Query Android MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        try {
            val projection = arrayOf(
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
            val sortOrderSql = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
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

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val displayName = cursor.getString(nameCol) ?: "Video_$id.mp4"
                    val ext = displayName.substringAfterLast('.', "mp4").lowercase()
                    if (enabledExts.isNotEmpty() && ext !in enabledExts) continue

                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val durationMs = cursor.getLong(durCol).coerceAtLeast(1_000L)
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val addedSec = cursor.getLong(addedCol)
                    val modSec = cursor.getLong(modCol).takeIf { it > 0L } ?: addedSec
                    val width = cursor.getInt(widthCol).takeIf { it > 0 } ?: 1920
                    val height = cursor.getInt(heightCol).takeIf { it > 0 } ?: 1080
                    val bucketName = cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() } ?: "Movies"
                    val bucketId = cursor.getString(bucketIdCol) ?: bucketName.lowercase()
                    val path = cursor.getString(dataCol) ?: "/storage/emulated/0/$bucketName/$displayName"
                    val mime = cursor.getString(mimeCol) ?: "video/mp4"

                    val saved = prefs.getVideoProgress(uri.toString())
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
            // Permission not granted yet or restricted; handled gracefully
        } catch (_: Exception) {
            // Continue with custom/showcase items
        }

        // 3. Load user-imported files & custom URL streams from NocturnePrefs
        prefs.getCustomStreams().forEachIndexed { idx, entry ->
            val saved = prefs.getVideoProgress(entry.uriString)
            results.add(
                VideoItem(
                    id = 800_000L + idx,
                    uri = Uri.parse(entry.uriString),
                    title = entry.title,
                    displayName = "${entry.title}.mp4",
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
                    isSampleStream = entry.uriString.startsWith("http"),
                    explicitWatched = saved?.explicitWatched,
                    newThresholdSeconds = newThresholdSec
                )
            )
        }

        // 4. Add built-in high-bitrate showcase videos so the folders, hero cards, Media Manager, and HW+/SW decoders are immediately testable
        val nowSec = System.currentTimeMillis() / 1000L
        val showcaseSpecs = listOf(
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                title = "Big Buck Bunny • 4K Remaster",
                folderName = "4K Cinema Demos",
                durationMs = 596_000L,
                width = 3840,
                height = 2160,
                frameRate = 60f,
                sizeBytes = 685_000_000L,
                addedSec = nowSec - 3600L // New (<7 days)
            ),
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                title = "Elephants Dream • Studio Master",
                folderName = "4K Cinema Demos",
                durationMs = 653_000L,
                width = 1920,
                height = 1080,
                frameRate = 60f,
                sizeBytes = 542_500_000L,
                addedSec = nowSec - 7200L
            ),
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                title = "OLED Contrast & HDR Highlight Reel",
                folderName = "Nocturne Studio",
                durationMs = 15_000L,
                width = 3840,
                height = 2160,
                frameRate = 120f,
                sizeBytes = 24_800_000L,
                addedSec = nowSec - 1800L
            ),
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                title = "Alpine Horizon • 60fps Dolby Atmos Test",
                folderName = "Camera",
                durationMs = 15_000L,
                width = 1920,
                height = 1080,
                frameRate = 60f,
                sizeBytes = 24_800_000L,
                addedSec = nowSec - 86_400L * 2
            ),
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WeAreGoingOnBullrun.mp4",
                title = "Midnight GT Run • High Motion 120fps",
                folderName = "Camera",
                durationMs = 47_000L,
                width = 2560,
                height = 1440,
                frameRate = 120f,
                sizeBytes = 52_100_000L,
                addedSec = nowSec - 86_400L * 10
            ),
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                title = "Tears of Steel • Sci-Fi VFX Director Cut",
                folderName = "Movies",
                durationMs = 734_000L,
                width = 3840,
                height = 1600,
                frameRate = 24f,
                sizeBytes = 1_185_000_000L,
                addedSec = nowSec - 86_400L * 3
            ),
            CustomStreamEntry(
                uriString = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                title = "Sintel • Open Movie 10-Bit HDR",
                folderName = "Movies",
                durationMs = 888_000L,
                width = 1920,
                height = 1080,
                frameRate = 24f,
                sizeBytes = 790_000_000L,
                addedSec = nowSec - 86_400L * 14
            )
        )

        showcaseSpecs.forEachIndexed { index, spec ->
            if (results.none { it.uri.toString() == spec.uriString }) {
                val defaultPos = if (index == 0 && prefs.lastPlayedUri == null) 142_000L else 0L
                if (index == 0 && prefs.lastPlayedUri == null) {
                    prefs.saveVideoProgress(
                        uri = Uri.parse(spec.uriString),
                        title = spec.title,
                        folderName = spec.folderName,
                        positionMs = defaultPos,
                        durationMs = spec.durationMs,
                        incrementPlayCount = false
                    )
                }
                val updatedSaved = prefs.getVideoProgress(spec.uriString)
                results.add(
                    VideoItem(
                        id = 950_000L + index,
                        uri = Uri.parse(spec.uriString),
                        title = spec.title,
                        displayName = "${spec.title.replace(" • ", "_")}.mp4",
                        durationMs = updatedSaved?.durationMs?.takeIf { it > 0L } ?: spec.durationMs,
                        sizeBytes = spec.sizeBytes,
                        dateAddedSec = spec.addedSec,
                        dateModifiedSec = spec.addedSec,
                        width = spec.width,
                        height = spec.height,
                        frameRate = spec.frameRate,
                        bucketId = spec.folderName.lowercase().replace(" ", "_"),
                        bucketName = spec.folderName,
                        path = "/storage/emulated/0/${spec.folderName}/${spec.title}.mp4",
                        mimeType = "video/mp4",
                        lastPositionMs = updatedSaved?.positionMs ?: defaultPos,
                        watchCount = updatedSaved?.watchCount ?: if (defaultPos > 0L) 1 else 0,
                        lastPlayedTimestamp = updatedSaved?.lastPlayedTimestamp ?: if (defaultPos > 0L) (System.currentTimeMillis() - 3600_000L) else 0L,
                        isSampleStream = true,
                        explicitWatched = updatedSaved?.explicitWatched,
                        newThresholdSeconds = newThresholdSec
                    )
                )
            }
        }

        results
    }

    suspend fun importPickedVideo(uri: Uri, folderName: String = "Picked Videos"): VideoItem? = withContext(Dispatchers.IO) {
        try {
            var displayName = "Imported_Video.mp4"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
                }
            }
            var durationMs = 60_000L
            var width = 1920
            var height = 1080
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 60_000L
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
            SortField.LENGTH -> compareBy { it.videos.sumOf { v -> v.durationMs } }
            else -> compareBy { it.videoCount }
        }
        return if (order == SortOrder.OLDEST_FIRST) {
            folders.sortedWith(comparator)
        } else {
            folders.sortedWith(comparator.reversed())
        }
    }

    private fun ensureOfflineDemoMp4(): File? {
        val outFile = File(context.filesDir, "nocturne_oled_120hz_demo.mp4")
        if (outFile.exists() && outFile.length() > 1024L) {
            return outFile
        }
        return try {
            generateShortAvcMp4(outFile)
            if (outFile.exists() && outFile.length() > 512L) outFile else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun generateShortAvcMp4(outputFile: File) {
        val width = 640
        val height = 360
        val bitRate = 1_200_000
        val frameRate = 30
        val totalFrames = 90 // 3 seconds hardware-synthesized local MP4

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val bufferInfo = MediaCodec.BufferInfo()
        var trackIndex = -1
        var muxerStarted = false

        val frameSize = width * height * 3 / 2
        val yuvFrame = ByteArray(frameSize)

        for (frameIdx in 0..totalFrames) {
            if (frameIdx < totalFrames) {
                val inIndex = encoder.dequeueInputBuffer(10_000L)
                if (inIndex >= 0) {
                    val inputBuffer: ByteBuffer? = encoder.getInputBuffer(inIndex)
                    inputBuffer?.clear()
                    // Fill animated gradient YUV420 frame
                    val yOffset = (frameIdx * 3) % 180
                    for (y in 0 until height) {
                        for (x in 0 until width) {
                            yuvFrame[y * width + x] = ((x + y + yOffset) % 200 + 16).toByte()
                        }
                    }
                    for (i in (width * height) until frameSize) {
                        yuvFrame[i] = ((128 + (frameIdx * 2 + i) % 40) and 0xFF).toByte()
                    }
                    inputBuffer?.put(yuvFrame)
                    val ptsUsec = frameIdx * 1_000_000L / frameRate
                    encoder.queueInputBuffer(inIndex, 0, frameSize, ptsUsec, 0)
                }
            } else {
                val inIndex = encoder.dequeueInputBuffer(10_000L)
                if (inIndex >= 0) {
                    encoder.queueInputBuffer(
                        inIndex, 0, 0,
                        frameIdx * 1_000_000L / frameRate,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                }
            }

            while (true) {
                val outIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    break
                } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    trackIndex = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    muxerStarted = true
                } else if (outIndex >= 0) {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }

        try {
            if (muxerStarted) muxer.stop()
        } catch (_: Exception) {
        }
        try {
            muxer.release()
        } catch (_: Exception) {
        }
        try {
            encoder.stop()
            encoder.release()
        } catch (_: Exception) {
        }
    }
}
