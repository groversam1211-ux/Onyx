package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

// Single-line kill-switch for future Play Store builds: set to false to disable updater completely.
const val ENABLE_IN_APP_UPDATER = true

const val UPDATE_MANIFEST_URL =
    "https://raw.githubusercontent.com/groversam1211-ux/Onyx/main/update.json"

enum class UpdateNoticeType {
    UPDATE,
    ANNOUNCEMENT
}

data class UpdateNoticeManifest(
    val enabled: Boolean,
    val id: String,
    val type: UpdateNoticeType,
    val badge: String,
    val latestVersionName: String,
    val latestVersionCode: Int,
    val title: String,
    val message: String,
    val changelog: List<String>,
    val apkUrls: Map<String, String>,
    val actionText: String,
    val actionUrl: String,
    val maxTargetVersionCode: Int
)

sealed class UpdateCheckOutcome {
    data class ShowNotice(val manifest: UpdateNoticeManifest) : UpdateCheckOutcome()
    data object UpToDate : UpdateCheckOutcome()
    data object Skipped : UpdateCheckOutcome()
    data class NetworkError(val reason: String) : UpdateCheckOutcome()
}

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long) : UpdateDownloadState()
    data class ReadyToInstall(val apkFile: File, val needsInstallPermission: Boolean) : UpdateDownloadState()
    data class Error(val message: String, val fallbackUrl: String?) : UpdateDownloadState()
}

object UpdateNoticeManager {
    private const val MANIFEST_CONNECT_TIMEOUT_MS = 10_000
    private const val MANIFEST_READ_TIMEOUT_MS = 10_000
    private const val APK_CONNECT_TIMEOUT_MS = 15_000
    private const val APK_READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECT_HOPS = 6
    private const val USER_AGENT = "Onyx-Android"
    private const val UPDATES_CACHE_DIR = "updates"
    private const val UPDATE_APK_FILENAME = "Onyx-update.apk"
    private const val UPDATE_APK_PART_FILENAME = "Onyx-update.apk.part"

    private class HttpStatusException(
        val statusCode: Int,
        message: String
    ) : IllegalStateException(message)

    fun currentInstalledVersionName(): String {
        val raw = BuildConfig.VERSION_NAME.trim()
        return if (raw.isBlank()) "1.0.0" else raw
    }

    fun currentInstalledVersionCode(): Int = BuildConfig.VERSION_CODE

    fun cleanupCachedUpdates(context: Context) {
        try {
            val dir = File(context.cacheDir, UPDATES_CACHE_DIR)
            if (!dir.exists() || !dir.isDirectory) return
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".apk", ignoreCase = true) ||
                        file.name.endsWith(".part", ignoreCase = true))
                ) {
                    runCatching { file.delete() }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun deletePartialDownload(context: Context) {
        try {
            val partFile = File(File(context.cacheDir, UPDATES_CACHE_DIR), UPDATE_APK_PART_FILENAME)
            if (partFile.exists()) {
                partFile.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun evaluateNotice(
        manifest: UpdateNoticeManifest,
        isManualCheck: Boolean,
        ignoredIds: Set<String>,
        currentVersionCode: Int = currentInstalledVersionCode()
    ): UpdateCheckOutcome {
        if (!ENABLE_IN_APP_UPDATER) return UpdateCheckOutcome.Skipped
        if (!manifest.enabled) {
            return if (isManualCheck) UpdateCheckOutcome.UpToDate else UpdateCheckOutcome.Skipped
        }

        val isIgnored = manifest.id.isNotBlank() && manifest.id in ignoredIds
        if (isIgnored) {
            return if (isManualCheck) UpdateCheckOutcome.UpToDate else UpdateCheckOutcome.Skipped
        }
        return when (manifest.type) {
            UpdateNoticeType.UPDATE -> {
                if (manifest.latestVersionCode <= currentVersionCode) {
                    if (isManualCheck) UpdateCheckOutcome.UpToDate else UpdateCheckOutcome.Skipped
                } else {
                    UpdateCheckOutcome.ShowNotice(manifest)
                }
            }

            UpdateNoticeType.ANNOUNCEMENT -> {
                val matchesVersion = manifest.maxTargetVersionCode <= 0 ||
                    currentVersionCode <= manifest.maxTargetVersionCode
                if (!matchesVersion) {
                    if (isManualCheck) UpdateCheckOutcome.UpToDate else UpdateCheckOutcome.Skipped
                } else {
                    UpdateCheckOutcome.ShowNotice(manifest)
                }
            }
        }
    }

    suspend fun fetchManifest(urlString: String = UPDATE_MANIFEST_URL): Result<UpdateNoticeManifest> =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val separator = if ('?' in urlString) "&" else "?"
                val cacheBustedUrl = "$urlString${separator}t=${System.currentTimeMillis()}"
                connection = openConnectionFollowingRedirects(
                    urlString = cacheBustedUrl,
                    connectTimeoutMs = MANIFEST_CONNECT_TIMEOUT_MS,
                    readTimeoutMs = MANIFEST_READ_TIMEOUT_MS,
                    includeNoCacheHeaders = true
                )
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(HttpStatusException(code, "HTTP $code"))
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = parseManifestJson(body)
                Result.success(parsed)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try {
                    connection?.disconnect()
                } catch (_: Exception) {
                }
            }
        }

    fun parseManifestJson(rawJson: String): UpdateNoticeManifest {
        val obj = JSONObject(rawJson)
        val enabled = obj.optBoolean("enabled", false)
        val id = obj.optString("id", "").trim()
        val rawType = obj.optString("type", "update").trim().lowercase(Locale.US)
        val type = if (rawType == "announcement") {
            UpdateNoticeType.ANNOUNCEMENT
        } else {
            UpdateNoticeType.UPDATE
        }
        val badge = obj.optString("badge", "").trim()
        val latestVersionName = obj.optString("latestVersionName", "").trim()
        val latestVersionCode = obj.optInt("latestVersionCode", 0)
        val title = obj.optString("title", "").trim()
        val message = obj.optString("message", "").trim()

        val changelog = buildList {
            val arr = obj.optJSONArray("changelog")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val line = arr.optString(i, "").trim()
                    if (line.isNotEmpty()) add(line)
                }
            }
        }

        val apkUrls = linkedMapOf<String, String>()
        val apkObj = obj.optJSONObject("apkUrls")
        if (apkObj != null) {
            val keys = apkObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = apkObj.optString(key, "").trim()
                if (value.isNotEmpty()) {
                    apkUrls[key] = value
                }
            }
        }

        val actionText = obj.optString("actionText", "").trim()
        val actionUrl = obj.optString("actionUrl", "").trim()
        val maxTargetVersionCode = obj.optInt("maxTargetVersionCode", 0)

        return UpdateNoticeManifest(
            enabled = enabled,
            id = id,
            type = type,
            badge = badge,
            latestVersionName = latestVersionName,
            latestVersionCode = latestVersionCode,
            title = title,
            message = message,
            changelog = changelog,
            apkUrls = apkUrls,
            actionText = actionText,
            actionUrl = actionUrl,
            maxTargetVersionCode = maxTargetVersionCode
        )
    }

    fun selectBestApkUrl(apkUrls: Map<String, String>): String? {
        if (apkUrls.isEmpty()) return null
        val supportedAbis = Build.SUPPORTED_ABIS ?: emptyArray()
        if ("arm64-v8a" in supportedAbis) {
            apkUrls["arm64-v8a"]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        if ("armeabi-v7a" in supportedAbis) {
            apkUrls["armeabi-v7a"]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        apkUrls["universal"]?.takeIf { it.isNotBlank() }?.let { return it }
        return apkUrls.values.firstOrNull { it.isNotBlank() }
    }

    suspend fun downloadApkWithFallback(
        context: Context,
        apkUrls: Map<String, String>,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): Result<File> {
        val primaryUrl = selectBestApkUrl(apkUrls)
            ?: return Result.failure(IllegalStateException("No compatible APK download link found for this device."))
        val primaryResult = downloadApk(
            context = context,
            apkUrl = primaryUrl,
            onProgress = onProgress
        )
        if (primaryResult.isSuccess) return primaryResult

        val error = primaryResult.exceptionOrNull()
        val universalUrl = apkUrls["universal"]?.trim()?.takeIf { it.isNotEmpty() }
        if (error is HttpStatusException && universalUrl != null && universalUrl != primaryUrl) {
            onProgress(0L, -1L)
            return downloadApk(
                context = context,
                apkUrl = universalUrl,
                onProgress = onProgress
            )
        }
        return primaryResult
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }
        val partFile = File(updatesDir, UPDATE_APK_PART_FILENAME)
        val finalFile = File(updatesDir, UPDATE_APK_FILENAME)
        if (partFile.exists()) runCatching { partFile.delete() }
        if (finalFile.exists()) runCatching { finalFile.delete() }

        var connection: HttpURLConnection? = null
        try {
            connection = openConnectionFollowingRedirects(
                urlString = apkUrl,
                connectTimeoutMs = APK_CONNECT_TIMEOUT_MS,
                readTimeoutMs = APK_READ_TIMEOUT_MS,
                includeNoCacheHeaders = false
            )
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(HttpStatusException(code, "Download failed (HTTP $code)"))
            }

            val totalBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connection.contentLengthLong
            } else {
                connection.contentLength.toLong()
            }

            var downloaded = 0L
            var lastEmitMs = 0L
            onProgress(0L, totalBytes)

            BufferedInputStream(connection.inputStream, 32 * 1024).use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 65L) {
                            lastEmitMs = now
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            coroutineContext.ensureActive()
            if (!partFile.exists() || partFile.length() <= 0L) {
                runCatching { partFile.delete() }
                return@withContext Result.failure(IllegalStateException("Downloaded file was empty"))
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                runCatching { partFile.delete() }
            }

            onProgress(finalFile.length(), if (totalBytes > 0L) totalBytes else finalFile.length())
            Result.success(finalFile)
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            runCatching { finalFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(e)
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun openConnectionFollowingRedirects(
        urlString: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        includeNoCacheHeaders: Boolean
    ): HttpURLConnection {
        var currentUrl = urlString
        var redirects = 0
        while (redirects <= MAX_REDIRECT_HOPS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                useCaches = false
                instanceFollowRedirects = false
                // Minimal headers per hop so signed CDN URLs (e.g. objects.githubusercontent.com) never reject forwarded headers
                setRequestProperty("User-Agent", USER_AGENT)
                if (includeNoCacheHeaders) {
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("Pragma", "no-cache")
                }
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                runCatching { conn.disconnect() }
                throw e
            }
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")?.trim()
                runCatching { conn.disconnect() }
                if (location.isNullOrEmpty()) {
                    throw IllegalStateException("Redirect without Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                context.packageManager.canRequestPackageInstalls()
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openUrlInBrowser(context: Context, rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "https" && scheme != "http") return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatDownloadBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 0.1) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(Locale.US, "%.0f KB", kb)
        }
    }
}
