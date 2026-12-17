package com.example.data

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.model.VideoItem
import java.io.File
import java.util.Locale

/**
 * Shared system-share helper for Onyx Video Player and Library/Folder screens.
 *
 * - Local videos (`content://`, `file://`, or raw filesystem paths) are shared via
 *   `Intent.ACTION_SEND` + `Intent.EXTRA_STREAM` + `ClipData.newRawUri` +
 *   `FLAG_GRANT_READ_URI_PERMISSION`, converting `file://` / raw paths through `FileProvider`.
 * - Remote network streams (`http://`, `https://`, `rtsp://`, etc.) are shared as `text/plain`.
 * - Private Vault `.oxv` items are blocked from sharing raw encrypted/header-locked bytes.
 */
object OnyxShareHelper {

    private val STREAM_PREFIXES = listOf(
        "http://",
        "https://",
        "rtsp://",
        "rtmp://",
        "udp://",
        "rtp://",
        "mms://",
        "mmsh://"
    )

    private val EXTENSION_MIME_OVERRIDES = mapOf(
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "3gp" to "video/3gpp",
        "3gpp" to "video/3gpp",
        "ts" to "video/mp2ts",
        "mts" to "video/mp2ts",
        "m2ts" to "video/mp2ts",
        "flv" to "video/x-flv",
        "wmv" to "video/x-ms-wmv"
    )

    internal enum class ShareSourceKind {
        REMOTE_STREAM,
        LOCAL_CONTENT_URI,
        LOCAL_FILE_PATH,
        VAULT_PROTECTED
    }

    internal fun classifyShareSource(
        uriString: String?,
        filePath: String?,
        isSampleStream: Boolean = false
    ): ShareSourceKind {
        val trimmedUri = uriString.orEmpty().trim()
        val trimmedPath = filePath.orEmpty().trim()
        if (OnyxVaultHeaderLock.isVaultPath(trimmedUri) ||
            OnyxVaultHeaderLock.isVaultPath(trimmedPath) ||
            trimmedUri.lowercase(Locale.US).endsWith(OnyxVaultHeaderLock.VAULT_FILE_EXTENSION) ||
            trimmedPath.lowercase(Locale.US).endsWith(OnyxVaultHeaderLock.VAULT_FILE_EXTENSION)
        ) {
            return ShareSourceKind.VAULT_PROTECTED
        }
        if (isSampleStream || isRemoteStreamUri(trimmedUri)) {
            return ShareSourceKind.REMOTE_STREAM
        }
        val lowerUri = trimmedUri.lowercase(Locale.US)
        return if (lowerUri.startsWith("content://")) {
            ShareSourceKind.LOCAL_CONTENT_URI
        } else {
            ShareSourceKind.LOCAL_FILE_PATH
        }
    }

    internal fun isRemoteStreamUri(uriString: String?): Boolean {
        val lower = uriString.orEmpty().trim().lowercase(Locale.US)
        if (lower.isEmpty()) return false
        return STREAM_PREFIXES.any { lower.startsWith(it) }
    }

    internal fun isVaultProtected(video: VideoItem): Boolean {
        return classifyShareSource(
            uriString = video.uriString,
            filePath = video.path,
            isSampleStream = video.isSampleStream
        ) == ShareSourceKind.VAULT_PROTECTED
    }

    internal fun resolveShareMimeType(
        rawMime: String?,
        resolverMime: String? = null,
        pathOrUri: String? = null,
        systemMimeFromExtension: ((String) -> String?)? = null
    ): String {
        val candidates = listOfNotNull(
            resolverMime?.trim(),
            rawMime?.trim()
        )
        for (candidate in candidates) {
            val normalized = candidate.lowercase(Locale.US)
            if (normalized.startsWith("video/") &&
                normalized != "video/*" &&
                normalized != "video/unknown"
            ) {
                return normalized
            }
        }
        val ext = extractLowerExtension(pathOrUri)
        if (ext.isNotEmpty()) {
            EXTENSION_MIME_OVERRIDES[ext]?.let { return it }
            val mapped = try {
                (systemMimeFromExtension ?: { e ->
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(e)
                })(ext)
            } catch (_: Throwable) {
                null
            }
            val normalizedMapped = mapped?.trim()?.lowercase(Locale.US).orEmpty()
            if (normalizedMapped.startsWith("video/") &&
                normalizedMapped != "video/*" &&
                normalizedMapped != "video/unknown"
            ) {
                return normalizedMapped
            }
        }
        return "video/*"
    }

    internal fun resolveCommonVideoMimeType(mimeTypes: List<String>): String {
        val distinct = mimeTypes
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.startsWith("video/") && it != "video/*" }
            .distinct()
        return if (distinct.size == 1) distinct.first() else "video/*"
    }

    private fun extractLowerExtension(pathOrUri: String?): String {
        val raw = pathOrUri.orEmpty().trim()
        if (raw.isEmpty()) return ""
        val withoutQuery = raw.substringBefore('?').substringBefore('#')
        val lastSegment = withoutQuery.substringAfterLast('/').substringAfterLast('\\')
        val dotIdx = lastSegment.lastIndexOf('.')
        if (dotIdx <= 0 || dotIdx == lastSegment.lastIndex) return ""
        return lastSegment.substring(dotIdx + 1).lowercase(Locale.US)
    }

    fun shareVideo(
        context: Context,
        video: VideoItem,
        onFeedback: ((String) -> Unit)? = null
    ): Boolean {
        val notify: (String) -> Unit = onFeedback ?: { msg ->
            Toast.makeText(context.applicationContext, msg, Toast.LENGTH_SHORT).show()
        }

        val kind = classifyShareSource(
            uriString = video.uriString,
            filePath = video.path,
            isSampleStream = video.isSampleStream
        )
        if (kind == ShareSourceKind.VAULT_PROTECTED) {
            notify("Restore video from Private Vault before sharing")
            return false
        }

        val title = video.title.ifBlank { video.displayName }.ifBlank { "Video" }
        if (kind == ShareSourceKind.REMOTE_STREAM) {
            val streamIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "$title\n${video.uri}")
            }
            return launchChooser(context, streamIntent, "Share Stream", notify)
        }

        val shareableUri = resolveShareableLocalUri(context, video)
        if (shareableUri == null) {
            notify("Video file is unavailable or inaccessible")
            return false
        }

        val resolverMime = runCatching { context.contentResolver.getType(shareableUri) }.getOrNull()
        val mimeType = resolveShareMimeType(
            rawMime = video.mimeType,
            resolverMime = resolverMime,
            pathOrUri = video.path.ifBlank { video.displayName.ifBlank { shareableUri.toString() } }
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareableUri)
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, shareableUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return launchChooser(context, sendIntent, "Share Video", notify)
    }

    fun shareVideos(
        context: Context,
        videos: List<VideoItem>,
        onFeedback: ((String) -> Unit)? = null
    ): Boolean {
        if (videos.isEmpty()) return false
        if (videos.size == 1) {
            return shareVideo(context, videos.first(), onFeedback)
        }
        val notify: (String) -> Unit = onFeedback ?: { msg ->
            Toast.makeText(context.applicationContext, msg, Toast.LENGTH_SHORT).show()
        }

        val nonVault = videos.filterNot(::isVaultProtected)
        if (nonVault.isEmpty()) {
            notify("Restore videos from Private Vault before sharing")
            return false
        }

        val localResolved = ArrayList<Pair<Uri, String>>()
        val streamItems = ArrayList<VideoItem>()
        for (item in nonVault) {
            if (isRemoteStreamUri(item.uriString) || item.isSampleStream) {
                streamItems.add(item)
            } else {
                val shareable = resolveShareableLocalUri(context, item) ?: continue
                val resolverMime = runCatching { context.contentResolver.getType(shareable) }.getOrNull()
                val mime = resolveShareMimeType(
                    rawMime = item.mimeType,
                    resolverMime = resolverMime,
                    pathOrUri = item.path.ifBlank { item.displayName.ifBlank { shareable.toString() } }
                )
                localResolved.add(shareable to mime)
            }
        }

        if (localResolved.size == 1 && streamItems.isEmpty()) {
            val single = nonVault.firstOrNull { !isRemoteStreamUri(it.uriString) && !it.isSampleStream }
            if (single != null) {
                return shareVideo(context, single, onFeedback)
            }
        }

        if (localResolved.isNotEmpty()) {
            val uris = ArrayList<Uri>(localResolved.map { it.first })
            val sharedMime = resolveCommonVideoMimeType(localResolved.map { it.second })
            val clip = ClipData.newRawUri("Videos", uris.first()).apply {
                for (index in 1 until uris.size) {
                    addItem(ClipData.Item(uris[index]))
                }
            }
            val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = sharedMime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            return launchChooser(context, sendIntent, "Share Videos", notify)
        }

        if (streamItems.isNotEmpty()) {
            val text = streamItems.joinToString("\n\n") { item ->
                val title = item.title.ifBlank { item.displayName }.ifBlank { "Stream" }
                "$title\n${item.uri}"
            }
            val streamIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            return launchChooser(context, streamIntent, "Share Streams", notify)
        }

        notify("Selected video files are unavailable or inaccessible")
        return false
    }

    private fun resolveShareableLocalUri(context: Context, video: VideoItem): Uri? {
        val rawUri = video.uri
        val scheme = rawUri.scheme?.lowercase(Locale.US).orEmpty()

        if (scheme == "content") {
            if (!video.isExternalIntent || isReadableContentUri(context, rawUri)) {
                return rawUri
            }
            val matched = video.matchedInternalUriString
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            if (matched != null && matched.scheme.equals("content", ignoreCase = true) &&
                isReadableContentUri(context, matched)
            ) {
                return matched
            }
        }

        val candidatePaths = linkedSetOf<String>()
        if (scheme == "file" || scheme.isEmpty()) {
            rawUri.path?.takeIf { it.isNotBlank() }?.let(candidatePaths::add)
        }
        video.path.takeIf { it.isNotBlank() }?.let(candidatePaths::add)
        if (scheme.isEmpty()) {
            video.uriString.takeIf { it.isNotBlank() }?.let(candidatePaths::add)
        }

        for (path in candidatePaths) {
            val file = File(path)
            if (file.exists() && file.isFile && file.canRead()) {
                val providerUri = fileToProviderUri(context, file)
                if (providerUri != null) {
                    return providerUri
                }
            }
        }

        return if (scheme == "content") rawUri else null
    }

    private fun isReadableContentUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    private fun fileToProviderUri(context: Context, file: File): Uri? {
        val authority = "${context.packageName}.fileprovider"
        val direct = runCatching { FileProvider.getUriForFile(context, authority, file) }.getOrNull()
        if (direct != null) return direct
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return null
        return runCatching { FileProvider.getUriForFile(context, authority, canonical) }.getOrNull()
    }

    private fun launchChooser(
        context: Context,
        sendIntent: Intent,
        chooserTitle: String,
        onFeedback: (String) -> Unit
    ): Boolean {
        return try {
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            onFeedback("No app available to share this video")
            false
        } catch (_: SecurityException) {
            onFeedback("Unable to grant permission to share this video")
            false
        } catch (_: Exception) {
            onFeedback("Unable to open share sheet")
            false
        }
    }
}
