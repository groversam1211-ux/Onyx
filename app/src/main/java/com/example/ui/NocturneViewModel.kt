package com.example.ui

import android.Manifest
import android.app.Application
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ActivePlayerSessionSnapshot
import com.example.locale.OnyxLocaleManager
import com.example.data.BackupExportResult
import com.example.data.BackupRestoreResult
import com.example.data.CustomStreamEntry
import com.example.data.ExternalFallbackPosition
import com.example.data.NetworkStreamResolver
import com.example.data.NocturneBackupManager
import com.example.data.NocturnePrefs
import com.example.data.OnyxHiddenFolderCache
import com.example.data.OnyxVaultHeaderLock
import com.example.data.OnyxVideoMetadataCache
import com.example.data.ParsedOnyxBackup
import com.example.data.SavedVideoProgress
import com.example.data.VideoLibraryScanner
import com.example.model.AspectRatioMode
import com.example.model.BackgroundPipBehavior
import com.example.model.BottomTab
import com.example.model.DecoderMode
import com.example.model.ExternalLaunchRequest
import com.example.model.FolderLayoutStyles
import com.example.model.FolderViewMode
import com.example.model.GestureCustomizationConfig
import com.example.model.HistoryGroupsState
import com.example.model.HudSlotPosition
import com.example.model.LayoutMode
import com.example.model.LibrarySubScreen
import com.example.model.NavBarSizePreviewState
import com.example.model.NocturneGlobalSettings
import com.example.model.QuickActionItem
import com.example.model.QuickFilter
import com.example.model.RememberStateConfig
import com.example.model.ResolvedStreamMetadata
import com.example.model.ResumeMode
import com.example.model.SearchQuickFilterPill
import com.example.model.SearchResultsState
import com.example.model.SettingsCategory
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.StreamQualityOption
import com.example.model.SubtitleCustomization
import com.example.model.VaultMediaEntry
import com.example.model.VideoBookmark
import com.example.model.VideoDisplaySettings
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.VideoPicturePreset
import com.example.model.VideoPlaylist
import com.example.model.ViewMode
import com.example.model.WatchStatus
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.player.OnlineSubtitleManager
import com.example.player.OnyxMediaSessionBridge
import com.example.player.PlayerEngineManager
import com.example.update.ENABLE_IN_APP_UPDATER
import com.example.update.UpdateCheckOutcome
import com.example.update.UpdateDownloadState
import com.example.update.UpdateNoticeManager
import com.example.update.UpdateNoticeManifest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import java.io.File
import java.util.Locale
import java.io.FileInputStream
import java.io.FileOutputStream

internal data class CrossUriResumeMatch(
    val positionMs: Long,
    val durationMs: Long,
    val matchedInternalUriString: String?
)

internal fun normalizeMediaFilenameStem(rawName: String): String {
    val trimmed = rawName.trim().substringAfterLast('/').substringAfterLast('\\').trim()
    if (trimmed.isEmpty()) return ""
    return trimmed.substringBeforeLast('.', trimmed).trim().lowercase(Locale.US)
}

internal fun isResumePositionValid(positionMs: Long, durationMs: Long): Boolean {
    if (positionMs <= 2_000L) return false
    if (durationMs > 0L && positionMs >= durationMs - 5_000L) return false
    return true
}

internal fun normalizeSystemBrightnessFraction(rawBrightness: Int, configuredMax: Int = 255): Float {
    val safeRaw = rawBrightness.coerceAtLeast(0)
    val maxScale = when {
        configuredMax > 255 && safeRaw <= configuredMax -> configuredMax.toFloat()
        safeRaw <= 255 -> 255f
        safeRaw <= 1023 -> 1023f
        safeRaw <= 2047 -> 2047f
        safeRaw <= 4095 -> 4095f
        safeRaw <= 8191 -> 8191f
        safeRaw <= 16383 -> 16383f
        else -> 65535f
    }
    return (safeRaw.toFloat() / maxScale).coerceIn(0.1f, 1.0f)
}

internal fun findBestSavedPositionMatch(
    uriString: String,
    displayName: String,
    sizeBytes: Long,
    allVideos: List<VideoItem>,
    savedProgressEntries: List<SavedVideoProgress>,
    progressByUri: (String) -> SavedVideoProgress?,
    externalFallback: ExternalFallbackPosition?,
    resumeMode: ResumeMode
): CrossUriResumeMatch {
    val cleanDisplayName = displayName.trim()
    val targetStem = normalizeMediaFilenameStem(cleanDisplayName)

    // Priority 1: Exact URI match
    val exactSaved = progressByUri(uriString)
    val exactLibrary = allVideos.firstOrNull { !it.isExternalIntent && it.uri.toString() == uriString }
    val exactMatchedInternalUri = exactLibrary?.uri?.toString()
        ?: exactSaved?.uriString?.takeIf { it.isNotBlank() && it == uriString }
    val exactPos = exactSaved?.positionMs ?: exactLibrary?.lastPositionMs ?: 0L
    val exactDur = maxOf(exactSaved?.durationMs ?: 0L, exactLibrary?.durationMs ?: 0L)
    if (exactMatchedInternalUri != null || exactPos > 0L) {
        val validPos = if (resumeMode != ResumeMode.START_FROM_BEGINNING && isResumePositionValid(exactPos, exactDur)) {
            exactPos
        } else {
            0L
        }
        return CrossUriResumeMatch(
            positionMs = validPos,
            durationMs = exactDur,
            matchedInternalUriString = exactMatchedInternalUri
        )
    }

    fun matchesName(candidateDisplayName: String, candidateTitle: String): Boolean {
        if (cleanDisplayName.isEmpty()) return false
        val candDisplay = candidateDisplayName.trim()
        val candTitle = candidateTitle.trim()
        if (candDisplay.isNotEmpty() && candDisplay.equals(cleanDisplayName, ignoreCase = true)) return true
        if (candTitle.isNotEmpty() && candTitle.equals(cleanDisplayName, ignoreCase = true)) return true
        val candDisplayStem = normalizeMediaFilenameStem(candDisplay)
        val candTitleStem = normalizeMediaFilenameStem(candTitle)
        return targetStem.isNotEmpty() && (candDisplayStem == targetStem || candTitleStem == targetStem)
    }

    // Priority 2: Exact Filename + File Size match (when sizeBytes > 0)
    if (sizeBytes > 0L && cleanDisplayName.isNotEmpty()) {
        val matchedLibraryItem = allVideos
            .asSequence()
            .filter { !it.isExternalIntent && it.sizeBytes == sizeBytes && matchesName(it.displayName, it.title) }
            .maxByOrNull { item ->
                val saved = progressByUri(item.uri.toString())
                maxOf(saved?.lastPlayedTimestamp ?: 0L, item.lastPlayedTimestamp)
            }
        val matchedSavedEntry = savedProgressEntries
            .asSequence()
            .filter { it.sizeBytes == sizeBytes && matchesName(it.displayName, it.title) }
            .maxByOrNull { it.lastPlayedTimestamp }

        val internalUri = matchedLibraryItem?.uri?.toString()
            ?: matchedSavedEntry?.uriString?.takeIf { it.isNotBlank() }

        if (internalUri != null) {
            val savedForInternal = progressByUri(internalUri) ?: matchedSavedEntry
            val internalPos = savedForInternal?.positionMs ?: matchedLibraryItem?.lastPositionMs ?: 0L
            val internalDur = maxOf(savedForInternal?.durationMs ?: 0L, matchedLibraryItem?.durationMs ?: 0L)
            val extPos = externalFallback?.positionMs ?: 0L
            val extDur = externalFallback?.durationMs ?: 0L

            val chosenPos = when {
                isResumePositionValid(internalPos, internalDur) -> internalPos
                isResumePositionValid(extPos, extDur) -> extPos
                else -> 0L
            }
            val finalPos = if (resumeMode == ResumeMode.START_FROM_BEGINNING) 0L else chosenPos
            return CrossUriResumeMatch(
                positionMs = finalPos,
                durationMs = maxOf(internalDur, extDur),
                matchedInternalUriString = internalUri
            )
        }

        if (externalFallback != null) {
            val validPos = if (resumeMode != ResumeMode.START_FROM_BEGINNING &&
                isResumePositionValid(externalFallback.positionMs, externalFallback.durationMs)
            ) {
                externalFallback.positionMs
            } else {
                0L
            }
            return CrossUriResumeMatch(
                positionMs = validPos,
                durationMs = externalFallback.durationMs,
                matchedInternalUriString = null
            )
        }
        return CrossUriResumeMatch(0L, 0L, null)
    }

    // Priority 3: Normalized Filename fallback (extension-stripped, case-insensitive) ONLY if sizeBytes <= 0
    if (sizeBytes <= 0L && targetStem.isNotEmpty()) {
        val matchedLibraryItem = allVideos
            .asSequence()
            .filter { !it.isExternalIntent && matchesName(it.displayName, it.title) }
            .maxByOrNull { item ->
                val saved = progressByUri(item.uri.toString())
                maxOf(saved?.lastPlayedTimestamp ?: 0L, item.lastPlayedTimestamp)
            }
        val matchedSavedEntry = savedProgressEntries
            .asSequence()
            .filter { matchesName(it.displayName, it.title) }
            .maxByOrNull { it.lastPlayedTimestamp }

        val internalUri = matchedLibraryItem?.uri?.toString()
            ?: matchedSavedEntry?.uriString?.takeIf { it.isNotBlank() }

        if (internalUri != null) {
            val savedForInternal = progressByUri(internalUri) ?: matchedSavedEntry
            val internalPos = savedForInternal?.positionMs ?: matchedLibraryItem?.lastPositionMs ?: 0L
            val internalDur = maxOf(savedForInternal?.durationMs ?: 0L, matchedLibraryItem?.durationMs ?: 0L)
            val extPos = externalFallback?.positionMs ?: 0L
            val extDur = externalFallback?.durationMs ?: 0L

            val chosenPos = when {
                isResumePositionValid(internalPos, internalDur) -> internalPos
                isResumePositionValid(extPos, extDur) -> extPos
                else -> 0L
            }
            val finalPos = if (resumeMode == ResumeMode.START_FROM_BEGINNING) 0L else chosenPos
            return CrossUriResumeMatch(
                positionMs = finalPos,
                durationMs = maxOf(internalDur, extDur),
                matchedInternalUriString = internalUri
            )
        }

        if (externalFallback != null) {
            val validPos = if (resumeMode != ResumeMode.START_FROM_BEGINNING &&
                isResumePositionValid(externalFallback.positionMs, externalFallback.durationMs)
            ) {
                externalFallback.positionMs
            } else {
                0L
            }
            return CrossUriResumeMatch(
                positionMs = validPos,
                durationMs = externalFallback.durationMs,
                matchedInternalUriString = null
            )
        }
    }

    return CrossUriResumeMatch(0L, 0L, null)
}

suspend fun isVideoUriAccessible(
    context: Context,
    uri: Uri,
    directPath: String = ""
): Boolean = withContext(Dispatchers.IO) {
    try {
        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") {
            return@withContext true
        }
        val cleanDirectPath = directPath.trim()
        if (cleanDirectPath.isNotEmpty()) {
            val directFile = File(cleanDirectPath)
            if (directFile.exists() && directFile.canRead()) {
                return@withContext true
            }
        }
        if (scheme == "file") {
            val path = uri.path ?: return@withContext false
            val file = File(path)
            file.exists() && file.canRead()
        } else {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }
    } catch (_: Exception) {
        false
    }
}

internal data class ResumeChainResult(
    val validVideo: VideoItem?,
    val deadUris: List<String>
)

internal suspend fun resolveFirstAccessibleResumeCandidate(
    candidates: List<VideoItem>,
    isAccessible: suspend (VideoItem) -> Boolean
): ResumeChainResult {
    val deadUris = mutableListOf<String>()
    for (candidate in candidates) {
        if (candidate.isExternalIntent) continue
        if (isAccessible(candidate)) {
            return ResumeChainResult(validVideo = candidate, deadUris = deadUris)
        }
        deadUris.add(candidate.uri.toString())
    }
    return ResumeChainResult(validVideo = null, deadUris = deadUris)
}

internal fun evaluateVideoLibraryPermission(
    sdkInt: Int,
    hasReadMediaVideo: Boolean,
    hasReadMediaVisualUserSelected: Boolean,
    hasReadExternalStorage: Boolean
): Boolean {
    return when {
        sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            hasReadMediaVideo || hasReadMediaVisualUserSelected
        sdkInt >= Build.VERSION_CODES.TIRAMISU ->
            hasReadMediaVideo
        else ->
            hasReadExternalStorage
    }
}

internal fun evaluatePartialVideoAccess(
    sdkInt: Int,
    hasReadMediaVideo: Boolean,
    hasReadMediaVisualUserSelected: Boolean
): Boolean {
    return sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !hasReadMediaVideo &&
        hasReadMediaVisualUserSelected
}

fun hasVideoLibraryPermission(context: Context): Boolean {
    return try {
        val hasReadMediaVideo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        val hasVisualUserSelected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        val hasReadExternal = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        evaluateVideoLibraryPermission(
            sdkInt = Build.VERSION.SDK_INT,
            hasReadMediaVideo = hasReadMediaVideo,
            hasReadMediaVisualUserSelected = hasVisualUserSelected,
            hasReadExternalStorage = hasReadExternal
        )
    } catch (_: Exception) {
        false
    }
}

fun isPartialVideoLibraryAccess(context: Context): Boolean {
    return try {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        val hasReadMediaVideo = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        val hasVisualUserSelected = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        ) == PackageManager.PERMISSION_GRANTED
        evaluatePartialVideoAccess(
            sdkInt = Build.VERSION.SDK_INT,
            hasReadMediaVideo = hasReadMediaVideo,
            hasReadMediaVisualUserSelected = hasVisualUserSelected
        )
    } catch (_: Exception) {
        false
    }
}

class NocturneViewModel @JvmOverloads constructor(
    application: Application,
    val isExternalPlayerOnly: Boolean = false
) : AndroidViewModel(application) {
    val prefs = NocturnePrefs(application)
    val onlineSubtitleManager = OnlineSubtitleManager(application, prefs)
    private val scanner = VideoLibraryScanner(application, prefs)

    val playerEngine: PlayerEngineManager = PlayerEngineManager(
        context = application,
        prefs = prefs,
        onProgressSaved = {
            if (!isExternalPlayerOnly) {
                playerEngine.currentVideo.value?.let { recordContextLastPlayedForVideo(it) }
                if (!_isPlayerFullScreenOpen.value) {
                    refreshSavedMetadataOnItems()
                }
            }
        },
        eagerInitExoPlayer = !isExternalPlayerOnly,
        onMetadataHealed = { healedVideo, resolvedDurationMs, resolvedFps ->
            if (!isExternalPlayerOnly) {
                viewModelScope.launch(Dispatchers.IO) {
                    val path = healedVideo.path
                    if (path.isNotBlank()) {
                        val file = runCatching { File(path) }.getOrNull()
                        val diskSize = file?.takeIf { it.exists() && it.isFile }?.length()
                            ?: healedVideo.sizeBytes
                        val diskModMs = file?.takeIf { it.exists() && it.isFile }?.lastModified()
                            ?: (healedVideo.dateModifiedSec * 1000L)
                        if (diskSize > 0L) {
                            OnyxVideoMetadataCache.ensureLoaded(application)
                            OnyxVideoMetadataCache.put(
                                context = application,
                                path = path,
                                sizeBytes = diskSize,
                                lastModifiedMs = diskModMs,
                                meta = com.example.data.CachedVideoMeta(
                                    durationMs = resolvedDurationMs,
                                    width = healedVideo.width,
                                    height = healedVideo.height,
                                    frameRate = resolvedFps
                                )
                            )
                        }
                    }
                    withContext(Dispatchers.Main.immediate) {
                        val targetUri = healedVideo.uri
                        fun patch(list: List<VideoItem>): List<VideoItem> {
                            var changed = false
                            val next = list.map { item ->
                                if (item.uri == targetUri || (path.isNotBlank() && item.path == path)) {
                                    if (item.durationMs != resolvedDurationMs || item.frameRate != resolvedFps) {
                                        changed = true
                                        item.copy(durationMs = resolvedDurationMs, frameRate = resolvedFps)
                                    } else item
                                } else item
                            }
                            return if (changed) next else list
                        }
                        val n = patch(_normalVideosFlow.value)
                        val h = patch(_hiddenVideosFlow.value)
                        val sr = patch(_supplementRegularVideosFlow.value)
                        val sh = patch(_supplementHiddenVideosFlow.value)
                        val v = patch(_vaultVideos.value)
                        val publicChanged = n !== _normalVideosFlow.value ||
                            h !== _hiddenVideosFlow.value ||
                            sr !== _supplementRegularVideosFlow.value ||
                            sh !== _supplementHiddenVideosFlow.value
                        if (n !== _normalVideosFlow.value) _normalVideosFlow.value = n
                        if (h !== _hiddenVideosFlow.value) _hiddenVideosFlow.value = h
                        if (sr !== _supplementRegularVideosFlow.value) _supplementRegularVideosFlow.value = sr
                        if (sh !== _supplementHiddenVideosFlow.value) _supplementHiddenVideosFlow.value = sh
                        if (v !== _vaultVideos.value) _vaultVideos.value = v
                        if (publicChanged) {
                            refreshSavedMetadataOnItems()
                        }
                    }
                }
            }
        }
    )

    private val _hasStoragePermission = MutableStateFlow(
        if (isExternalPlayerOnly) true else checkVideoPermission(application)
    )
    val hasStoragePermission: StateFlow<Boolean> = _hasStoragePermission.asStateFlow()

    private val _isPartialVideoAccess = MutableStateFlow(
        if (isExternalPlayerOnly) false else isPartialVideoLibraryAccess(application)
    )
    val isPartialVideoAccess: StateFlow<Boolean> = _isPartialVideoAccess.asStateFlow()

    private val _isExternalIntentSession = MutableStateFlow(isExternalPlayerOnly)
    val isExternalIntentSession: StateFlow<Boolean> = _isExternalIntentSession.asStateFlow()

    private val isResolvingResume = AtomicBoolean(false)
    private val isResolvingLibraryTap = AtomicBoolean(false)
    @Volatile
    private var suppressUnwatchedResumeFallback = false

    private val _deviceRefreshRateHz = MutableStateFlow(60f)
    val deviceRefreshRateHz: StateFlow<Float> = _deviceRefreshRateHz.asStateFlow()

    fun updateDeviceRefreshRateHz(refreshRateHz: Float) {
        val clamped = refreshRateHz.coerceIn(60f, 165f)
        if (_deviceRefreshRateHz.value != clamped) {
            _deviceRefreshRateHz.value = clamped
        }
    }

    var hasCheckedPermissions by mutableStateOf(true)
        private set
    var isInitialScanComplete by mutableStateOf(false)
        private set

    private val _hasCheckedPermissions = MutableStateFlow(true)
    val hasCheckedPermissionsFlow: StateFlow<Boolean> = _hasCheckedPermissions.asStateFlow()

    private val _isInitialScanComplete = MutableStateFlow(false)
    val isInitialScanCompleteFlow: StateFlow<Boolean> = _isInitialScanComplete.asStateFlow()

    // Separate source flows merged reactively with _showHiddenFoldersFlow via combine(...)
    private val _normalVideosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _hiddenVideosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _supplementRegularVideosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _supplementHiddenVideosFlow = MutableStateFlow<List<VideoItem>>(emptyList())
    private val _showHiddenFoldersFlow = MutableStateFlow(prefs.globalSettings.showHiddenFolders)
    val showHiddenFolders: StateFlow<Boolean> = _showHiddenFoldersFlow.asStateFlow()

    private data class CombineLibraryInputs(
        val normalVideos: List<VideoItem>,
        val hiddenVideos: List<VideoItem>,
        val supplementRegular: List<VideoItem>,
        val supplementHidden: List<VideoItem>,
        val showHidden: Boolean
    )

    // Merged active raw list kept in sync by the reactive combine pipeline
    private val _rawScannedVideos = MutableStateFlow<List<VideoItem>>(emptyList())

    // Public visible videos (excludes locked Vault items and hidden folders)
    private val _allVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    val allVideos: StateFlow<List<VideoItem>> = _allVideos.asStateFlow()

    // Public visible folders (excludes hidden folders and empty folders after vault filtering)
    private val _folders = MutableStateFlow<List<VideoFolder>>(emptyList())
    val folders: StateFlow<List<VideoFolder>> = _folders.asStateFlow()

    // All discovered folders (for Settings -> List -> Scan -> Folders whitelist toggle)
    private val _allDiscoveredFolders = MutableStateFlow<List<VideoFolder>>(emptyList())
    val allDiscoveredFolders: StateFlow<List<VideoFolder>> = _allDiscoveredFolders.asStateFlow()

    // Private Vault videos (only visible inside the unlocked Private Vault)
    private val _vaultVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    val vaultVideos: StateFlow<List<VideoItem>> = _vaultVideos.asStateFlow()

    private val _selectedFolder = MutableStateFlow<VideoFolder?>(null)
    val selectedFolder: StateFlow<VideoFolder?> = _selectedFolder.asStateFlow()

    private val _isScanning = MutableStateFlow(_hasStoragePermission.value)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val metadataProbeDispatcher = Dispatchers.IO.limitedParallelism(3)

    private var mediaStoreDebounceJob: Job? = null
    private var resumeSignatureCheckJob: Job? = null
    private var vaultRefreshJob: Job? = null
    private var vaultMetadataEnrichJob: Job? = null
    private var emptyFolderExitJob: Job? = null
    private var folderPrewarmJob: Job? = null
    private var hasPrewarmedStartupFolders: Boolean = false
    private var lastSwipeRemovalElapsedMs: Long = 0L
    @Volatile
    private var lastKnownMediaStoreSignature: VideoLibraryScanner.MediaStoreSignature? = null
    @Volatile
    private var isMediaStoreObserverRegistered: Boolean = false
    private val pendingSecondaryRemovalIdentifiers = linkedSetOf<String>()
    private var deferredSecondaryPublicSyncJob: Job? = null
    private val pendingSecondaryHistoryPatches = linkedMapOf<String, SavedVideoProgress>()
    private var deferredSecondaryHistorySyncJob: Job? = null
    private val mediaStoreContentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            onMediaStoreChanged()
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            onMediaStoreChanged()
        }
    }

    private fun registerMediaStoreObserver() {
        if (isExternalPlayerOnly || isMediaStoreObserverRegistered) return
        try {
            getApplication<Application>().contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaStoreContentObserver
            )
            isMediaStoreObserverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterMediaStoreObserver() {
        if (!isMediaStoreObserverRegistered) return
        try {
            getApplication<Application>().contentResolver.unregisterContentObserver(mediaStoreContentObserver)
        } catch (_: Exception) {
        } finally {
            isMediaStoreObserverRegistered = false
        }
    }

    private val _activeTab = MutableStateFlow(BottomTab.HOME)
    val activeTab: StateFlow<BottomTab> = _activeTab.asStateFlow()

    private val _activeSubScreen = MutableStateFlow(LibrarySubScreen.NONE)
    val activeSubScreen: StateFlow<LibrarySubScreen> = _activeSubScreen.asStateFlow()

    private val _snapVaultExitTransition = MutableStateFlow(false)
    val snapVaultExitTransition: StateFlow<Boolean> = _snapVaultExitTransition.asStateFlow()

    fun consumeSnapVaultExitTransition() {
        _snapVaultExitTransition.value = false
    }

    private val _activeSettingsCategory = MutableStateFlow(SettingsCategory.ROOT)
    val activeSettingsCategory: StateFlow<SettingsCategory> = _activeSettingsCategory.asStateFlow()

    private val _navBarSizePreview = MutableStateFlow(NavBarSizePreviewState())
    val navBarSizePreview: StateFlow<NavBarSizePreviewState> = _navBarSizePreview.asStateFlow()

    private val _quickFilter = MutableStateFlow(QuickFilter.ALL_FOLDERS)
    val quickFilter: StateFlow<QuickFilter> = _quickFilter.asStateFlow()

    private val _viewMode = MutableStateFlow(prefs.viewMode)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _layoutMode = MutableStateFlow(prefs.layoutMode)
    val layoutMode: StateFlow<LayoutMode> = _layoutMode.asStateFlow()

    private val _folderViewMode = MutableStateFlow(prefs.folderViewMode)
    val folderViewMode: StateFlow<FolderViewMode> = _folderViewMode.asStateFlow()

    private val _folderLayoutStyles = MutableStateFlow(prefs.folderLayoutStyles)
    val folderLayoutStyles: StateFlow<FolderLayoutStyles> = _folderLayoutStyles.asStateFlow()

    private val _folderSortField = MutableStateFlow(prefs.folderSortField)
    val folderSortField: StateFlow<SortField> = _folderSortField.asStateFlow()

    private val _folderSortOrder = MutableStateFlow(prefs.folderSortOrder)
    val folderSortOrder: StateFlow<SortOrder> = _folderSortOrder.asStateFlow()

    private val _videoSortField = MutableStateFlow(prefs.videoSortField)
    val videoSortField: StateFlow<SortField> = _videoSortField.asStateFlow()

    private val _videoSortOrder = MutableStateFlow(prefs.videoSortOrder)
    val videoSortOrder: StateFlow<SortOrder> = _videoSortOrder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResolutionFilter = MutableStateFlow<String?>(null)
    val searchResolutionFilter: StateFlow<String?> = _searchResolutionFilter.asStateFlow()

    private val _searchQuickFilter = MutableStateFlow<SearchQuickFilterPill?>(null)
    val searchQuickFilter: StateFlow<SearchQuickFilterPill?> = _searchQuickFilter.asStateFlow()

    /**
     * Pre-sorted & grouped History sections computed off the main thread on [Dispatchers.Default]
     * so History tab scrolling and navigation never perform sorting or date bucketing in Compose.
     */
    val historyGroups: StateFlow<HistoryGroupsState> = _allVideos
        .map { videos ->
            val watched = videos
                .filter { it.lastPlayedTimestamp > 0L || it.lastPositionMs > 0L }
                .distinctBy { it.stableItemKey }
                .sortedByDescending { it.lastPlayedTimestamp }
            if (watched.isEmpty()) {
                HistoryGroupsState()
            } else {
                val startOfTodayMs = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val startOfYesterdayMs = startOfTodayMs - 86_400_000L
                val today = ArrayList<VideoItem>()
                val yesterday = ArrayList<VideoItem>()
                val earlier = ArrayList<VideoItem>()
                for (v in watched) {
                    when {
                        v.lastPlayedTimestamp >= startOfTodayMs -> today.add(v)
                        v.lastPlayedTimestamp >= startOfYesterdayMs -> yesterday.add(v)
                        else -> earlier.add(v)
                    }
                }
                HistoryGroupsState(
                    allHistoryVideos = watched,
                    todayVideos = today,
                    yesterdayVideos = yesterday,
                    earlierVideos = earlier
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HistoryGroupsState()
        )

    /**
     * Reactive Search filtering computed off the main thread on [Dispatchers.Default] so typing
     * or scrolling Search results never blocks the 120Hz/144Hz UI thread.
     */
    val searchResults: StateFlow<SearchResultsState> = combine(
        _allVideos,
        _folders,
        _searchQuery,
        _searchQuickFilter
    ) { videos, currentFolders, query, activePill ->
        val filteredFolders = if (query.isBlank()) {
            emptyList()
        } else {
            currentFolders.filter { it.name.contains(query, ignoreCase = true) }
        }
        val filteredVideos = if (query.isBlank() && activePill == null) {
            videos
        } else {
            videos.filter { video ->
                val matchesQuery = query.isBlank() ||
                    video.title.contains(query, ignoreCase = true) ||
                    video.bucketName.contains(query, ignoreCase = true) ||
                    video.extension.contains(query, ignoreCase = true)
                val matchesPill = when (activePill) {
                    null -> true
                    SearchQuickFilterPill.UNWATCHED -> video.watchStatus == WatchStatus.UNWATCHED
                    SearchQuickFilterPill.IN_PROGRESS -> video.watchStatus == WatchStatus.IN_PROGRESS
                    SearchQuickFilterPill.HD_4K_1080P -> video.resolutionBadge == "4K" ||
                        video.resolutionBadge == "2K" ||
                        video.resolutionBadge == "1440p" ||
                        video.resolutionBadge == "1080p"
                    SearchQuickFilterPill.LARGE_OVER_500MB -> video.sizeBytes >= 500L * 1024L * 1024L
                    SearchQuickFilterPill.RECENTLY_ADDED -> video.isNew
                }
                matchesQuery && matchesPill
            }
        }
        SearchResultsState(
            filteredFolders = filteredFolders.distinctBy { it.stableFolderKey },
            filteredVideos = filteredVideos.distinctBy { it.stableItemKey }
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = SearchResultsState()
        )

    private val _isPlayerFullScreenOpen = MutableStateFlow(false)
    val isPlayerFullScreenOpen: StateFlow<Boolean> = _isPlayerFullScreenOpen.asStateFlow()

    /**
     * Activity hook allowing launchVideo/openExternalVideoIntent to apply landscape/portrait
     * orientation synchronously BEFORE Compose mounts NocturnePlayerScreen and its SurfaceView.
     */
    var onRequestPreOrientation: ((Int) -> Unit)? = null

    // In-App Update & Important Announcement state (manual GitHub manifest, zero trackers)
    private val _activeUpdateNotice = MutableStateFlow<UpdateNoticeManifest?>(null)
    val activeUpdateNotice: StateFlow<UpdateNoticeManifest?> = _activeUpdateNotice.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private val _isCheckingForUpdates = MutableStateFlow(false)
    val isCheckingForUpdates: StateFlow<Boolean> = _isCheckingForUpdates.asStateFlow()

    private val _manualUpdateStatusMessage = MutableStateFlow<String?>(null)
    val manualUpdateStatusMessage: StateFlow<String?> = _manualUpdateStatusMessage.asStateFlow()

    private val _autoCheckUpdates = MutableStateFlow(prefs.autoCheckUpdates)
    val autoCheckUpdates: StateFlow<Boolean> = _autoCheckUpdates.asStateFlow()

    private val hasRunStartupUpdateCheckThisSession = AtomicBoolean(false)
    private var updateDownloadJob: Job? = null

    private val _playbackSessionId = MutableStateFlow(0)
    val playbackSessionId: StateFlow<Int> = _playbackSessionId.asStateFlow()

    private val _playerSessionId = MutableStateFlow(0)
    val playerSessionId: StateFlow<Int> = _playerSessionId.asStateFlow()

    private val _activeLaunchId = MutableStateFlow(0L)
    val activeLaunchId: StateFlow<Long> = _activeLaunchId.asStateFlow()

    private val _wasWarmExternalLaunch = MutableStateFlow(false)
    val wasWarmExternalLaunch: StateFlow<Boolean> = _wasWarmExternalLaunch.asStateFlow()

    private val _surfaceGeneration = MutableStateFlow(0)
    val surfaceGeneration: StateFlow<Int> = _surfaceGeneration.asStateFlow()

    fun bumpSurfaceGeneration() {
        _surfaceGeneration.value = _surfaceGeneration.value + 1
    }

    @Volatile
    var suppressNextResumeLibraryScan: Boolean = false

    @Volatile
    private var deferInitialScanForExternalLaunch: Boolean = false

    private var deferInitialScanTimeoutJob: Job? = null
    private var deferredWarmStandbyTeardownJob: Job? = null

    fun deferInitialLibraryScanUntilFirstFrame() {
        suppressNextResumeLibraryScan = true
        deferInitialScanForExternalLaunch = true
        deferInitialScanTimeoutJob?.cancel()
        deferInitialScanTimeoutJob = viewModelScope.launch {
            delay(1_200L)
            deferInitialScanForExternalLaunch = false
            suppressNextResumeLibraryScan = false
        }
    }

    fun markExternalLaunchStarting(isWarmLaunch: Boolean = true): Int {
        suppressNextResumeLibraryScan = true
        deferInitialScanForExternalLaunch = true
        _wasWarmExternalLaunch.value = isWarmLaunch
        _activeLaunchId.value = System.nanoTime()
        _surfaceGeneration.value = _surfaceGeneration.value + 1
        dismissManageStoragePermissionDialog()
        if (_activeSubScreen.value != LibrarySubScreen.NONE) {
            _activeSubScreen.value = LibrarySubScreen.NONE
        }
        // Explicitly bypass & release ANY existing WarmStandby / Recents ExoPlayer + MediaCodec handle
        playerEngine.releaseAndResetForFreshExternalSession()
        val nextSessionId = _playerSessionId.value + 1
        _playerSessionId.value = nextSessionId
        return nextSessionId
    }

    private val _tabScrollToTopTick = MutableStateFlow(BottomTab.HOME to 0)
    val tabScrollToTopTick: StateFlow<Pair<BottomTab, Int>> = _tabScrollToTopTick.asStateFlow()

    data class OnyxScrollAnchor(
        val firstVisibleItemIndex: Int = 0,
        val firstVisibleItemScrollOffset: Int = 0
    )

    private val homeScrollAnchors = HashMap<String, OnyxScrollAnchor>()
    private val folderScrollAnchors = HashMap<String, OnyxScrollAnchor>()

    fun getHomeScrollAnchor(key: String): OnyxScrollAnchor =
        homeScrollAnchors[key] ?: OnyxScrollAnchor()

    fun saveHomeScrollAnchor(key: String, index: Int, offset: Int) {
        if (key.isBlank()) return
        homeScrollAnchors[key] = OnyxScrollAnchor(index.coerceAtLeast(0), offset.coerceAtLeast(0))
    }

    fun getFolderScrollAnchor(folderKey: String): OnyxScrollAnchor =
        folderScrollAnchors[folderKey] ?: OnyxScrollAnchor()

    fun saveFolderScrollAnchor(folderKey: String, index: Int, offset: Int) {
        if (folderKey.isBlank()) return
        folderScrollAnchors[folderKey] = OnyxScrollAnchor(index.coerceAtLeast(0), offset.coerceAtLeast(0))
    }

    fun clearHomeFolderScrollAnchors() {
        homeScrollAnchors.keys.removeAll { !it.startsWith("all_videos_") }
    }

    fun clearVideoScrollAnchors() {
        folderScrollAnchors.clear()
        homeScrollAnchors.keys.removeAll { it.startsWith("all_videos_") }
    }

    // Issue #11: Zero-lag subtitle tag lookup state (O(1) per row/card, zero scroll-time I/O)
    private val _cachedEmbeddedSubtitleTags = MutableStateFlow<Map<String, String>>(emptyMap())
    val cachedEmbeddedSubtitleTags: StateFlow<Map<String, String>> = _cachedEmbeddedSubtitleTags.asStateFlow()

    private val _manualExternalSubtitleTags = MutableStateFlow<Map<String, String>>(emptyMap())
    val manualExternalSubtitleTags: StateFlow<Map<String, String>> = _manualExternalSubtitleTags.asStateFlow()

    private val _folderSidecarSubtitleMaps = MutableStateFlow<Map<String, Map<String, String>>>(emptyMap())
    val folderSidecarSubtitleMaps: StateFlow<Map<String, Map<String, String>>> = _folderSidecarSubtitleMaps.asStateFlow()

    private val indexedSidecarFolders: MutableSet<String> =
        java.util.Collections.synchronizedSet(HashSet<String>())

    fun ensureFolderSidecarsIndexed(videos: List<VideoItem>) {
        if (videos.isEmpty() || !_globalSettings.value.showSubtitleTag) return
        val unindexedParents = LinkedHashSet<String>()
        for (video in videos) {
            val path = video.path
            if (path.isBlank() || path.startsWith("http", ignoreCase = true)) continue
            val slashIdx = path.lastIndexOf('/')
            if (slashIdx <= 0) continue
            val parent = path.substring(0, slashIdx)
            if (indexedSidecarFolders.add(parent)) {
                unindexedParents.add(parent)
            }
        }
        if (unindexedParents.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val updates = HashMap<String, Map<String, String>>(unindexedParents.size)
            for (dirPath in unindexedParents) {
                val map = com.example.player.OnyxSubtitleTagResolver.indexFolderSidecars(dirPath)
                if (map.isNotEmpty()) {
                    updates[dirPath] = map
                }
            }
            if (updates.isNotEmpty()) {
                _folderSidecarSubtitleMaps.value = HashMap(_folderSidecarSubtitleMaps.value).apply {
                    putAll(updates)
                }
            }
        }
    }

    fun resolveSubtitleTagForVideo(video: VideoItem): String? {
        if (!_globalSettings.value.showSubtitleTag) return null
        return com.example.player.OnyxSubtitleTagResolver.resolveSubtitleTag(
            videoUri = video.uriString,
            videoPath = video.path,
            displayName = video.displayName,
            manualExternalTags = _manualExternalSubtitleTags.value,
            folderSidecarMaps = _folderSidecarSubtitleMaps.value,
            cachedEmbeddedTags = _cachedEmbeddedSubtitleTags.value
        )
    }

    // Point 2B: Pre-computed in-memory folder lookup maps for O(1) <1ms folder scoping (zero MediaStore/disk I/O on drawer open)
    @Volatile
    private var folderVideosByBucketId: Map<String, List<VideoItem>> = emptyMap()
    @Volatile
    private var folderVideosByParentPath: Map<String, List<VideoItem>> = emptyMap()
    @Volatile
    private var folderVideosByName: Map<String, List<VideoItem>> = emptyMap()

    private val _isInAppPipActive = MutableStateFlow(false)
    val isInAppPipActive: StateFlow<Boolean> = _isInAppPipActive.asStateFlow()

    private val _isSystemPipMode = MutableStateFlow(false)
    val isSystemPipMode: StateFlow<Boolean> = _isSystemPipMode.asStateFlow()

    private val _isCustomPopupActive = MutableStateFlow(false)
    val isCustomPopupActive: StateFlow<Boolean> = _isCustomPopupActive.asStateFlow()

    private var backgroundPipSettingsParent: SettingsCategory = SettingsCategory.ROOT

    private val _isPipPreferenceEnabled = MutableStateFlow(
        if (prefs.globalSettings.rememberState.pipMode) prefs.savedPipPreferenceEnabled else false
    )
    val isPipPreferenceEnabled: StateFlow<Boolean> = _isPipPreferenceEnabled.asStateFlow()

    private val _isBackgroundPlayEnabled = MutableStateFlow(
        if (prefs.globalSettings.rememberState.backgroundPlay) prefs.backgroundPlayEnabled else false
    )
    val isBackgroundPlayEnabled: StateFlow<Boolean> = _isBackgroundPlayEnabled.asStateFlow()

    private val _isNightModeEnabled = MutableStateFlow(
        if (prefs.globalSettings.rememberState.nightMode) prefs.nightModeEnabled else false
    )
    val isNightModeEnabled: StateFlow<Boolean> = _isNightModeEnabled.asStateFlow()

    private val _doubleTapSkipSec = MutableStateFlow(prefs.doubleTapSkipSeconds)
    val doubleTapSkipSec: StateFlow<Int> = _doubleTapSkipSec.asStateFlow()

    private val _pinnedRibbonItems = MutableStateFlow(loadPinnedQuickActions())
    val pinnedRibbonItems: StateFlow<List<QuickActionItem>> = _pinnedRibbonItems.asStateFlow()

    private val _hudSlotAssignments = MutableStateFlow(prefs.getHudSlotAssignments())
    val hudSlotAssignments: StateFlow<Map<HudSlotPosition, QuickActionItem?>> = _hudSlotAssignments.asStateFlow()

    private val _virtualBrightness = MutableStateFlow(initializeBrightness(application))
    val virtualBrightness: StateFlow<Float> = _virtualBrightness.asStateFlow()

    private val _totalWatchedMinutes = MutableStateFlow((prefs.totalWatchedMs / 60_000L).toInt())
    val totalWatchedMinutes: StateFlow<Int> = _totalWatchedMinutes.asStateFlow()

    private val _totalPlaysCount = MutableStateFlow(prefs.totalPlaysCount)
    val totalPlaysCount: StateFlow<Int> = _totalPlaysCount.asStateFlow()

    private val _lastPlayedVideo = MutableStateFlow<VideoItem?>(null)
    val lastPlayedVideo: StateFlow<VideoItem?> = _lastPlayedVideo.asStateFlow()

    private val _dynamicCinemaColorArgb = MutableStateFlow(prefs.dynamicCinemaLastColor)
    val dynamicCinemaColorArgb: StateFlow<Int> = _dynamicCinemaColorArgb.asStateFlow()
    private var lastExtractedDynamicUri: String? = null

    // Stage 2 StateFlows
    private val _subtitleCustomization = MutableStateFlow(prefs.subtitleCustomization)
    val subtitleCustomization: StateFlow<SubtitleCustomization> = _subtitleCustomization.asStateFlow()

    private val _videoDisplaySettings = MutableStateFlow(prefs.videoDisplaySettings)
    val videoDisplaySettings: StateFlow<VideoDisplaySettings> = _videoDisplaySettings.asStateFlow()

    private val _gestureConfig = MutableStateFlow(prefs.gestureConfig)
    val gestureConfig: StateFlow<GestureCustomizationConfig> = _gestureConfig.asStateFlow()

    private val _currentVideoBookmarks = MutableStateFlow<List<VideoBookmark>>(emptyList())
    val currentVideoBookmarks: StateFlow<List<VideoBookmark>> = _currentVideoBookmarks.asStateFlow()

    // Stage 3 StateFlows: Vault, Multi-Select, Playlists, Streams & Global Settings
    private val _globalSettings = MutableStateFlow(prefs.globalSettings)
    val globalSettings: StateFlow<NocturneGlobalSettings> = _globalSettings.asStateFlow()

    private val _isVaultPinConfigured = MutableStateFlow(prefs.isVaultPinConfigured)
    val isVaultPinConfigured: StateFlow<Boolean> = _isVaultPinConfigured.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _isVaultBiometricEnabled = MutableStateFlow(prefs.vaultBiometricEnabled)
    val isVaultBiometricEnabled: StateFlow<Boolean> = _isVaultBiometricEnabled.asStateFlow()

    private val _isVaultBiometricPromptDismissed = MutableStateFlow(prefs.vaultBiometricPromptDismissed)
    val isVaultBiometricPromptDismissed: StateFlow<Boolean> = _isVaultBiometricPromptDismissed.asStateFlow()

    private val _vaultBiometricNotice = MutableStateFlow<String?>(null)
    val vaultBiometricNotice: StateFlow<String?> = _vaultBiometricNotice.asStateFlow()

    private fun localizedString(@StringRes resId: Int, vararg args: Any): String =
        OnyxLocaleManager.getLocalizedContext(getApplication()).getString(resId, *args)

    private fun localizedPlural(@PluralsRes resId: Int, quantity: Int, vararg args: Any): String =
        OnyxLocaleManager.getLocalizedContext(getApplication()).resources.getQuantityString(resId, quantity, *args)

    private val _isPlayingFromVault = MutableStateFlow(false)
    val isPlayingFromVault: StateFlow<Boolean> = _isPlayingFromVault.asStateFlow()

    private val _lockedVaultUris = MutableStateFlow(prefs.lockedVaultUris)
    val lockedVaultUris: StateFlow<Set<String>> = _lockedVaultUris.asStateFlow()

    private val _vaultLayoutMode = MutableStateFlow(prefs.vaultLayoutMode)
    val vaultLayoutMode: StateFlow<LayoutMode> = _vaultLayoutMode.asStateFlow()

    private val _isVaultGridView = MutableStateFlow(_vaultLayoutMode.value == LayoutMode.GRID)
    val isVaultGridView: StateFlow<Boolean> = _isVaultGridView.asStateFlow()

    private val _selectedVideoUris = MutableStateFlow<Set<String>>(emptySet())
    val selectedVideoUris: StateFlow<Set<String>> = _selectedVideoUris.asStateFlow()

    private val _customPlaylists = MutableStateFlow(prefs.getCustomPlaylists())
    val customPlaylists: StateFlow<List<VideoPlaylist>> = _customPlaylists.asStateFlow()

    private val _folderLastPlayedMap = MutableStateFlow(prefs.getFolderLastPlayedMap())
    val folderLastPlayedMap: StateFlow<Map<String, String>> = _folderLastPlayedMap.asStateFlow()

    private val _playlistLastPlayedMap = MutableStateFlow(prefs.getPlaylistLastPlayedMap())
    val playlistLastPlayedMap: StateFlow<Map<String, String>> = _playlistLastPlayedMap.asStateFlow()

    private val _activePlaylistId = MutableStateFlow<String?>(null)
    val activePlaylistId: StateFlow<String?> = _activePlaylistId.asStateFlow()

    @Volatile
    private var rewatchCheckUri: String? = null

    @Volatile
    private var rewatchHasExplicitWatched: Boolean = false

    private val _favoriteVideoUris = MutableStateFlow(prefs.favoriteVideoUris)
    val favoriteVideoUris: StateFlow<Set<String>> = _favoriteVideoUris.asStateFlow()

    private val _watchLaterVideoUris = MutableStateFlow(prefs.watchLaterVideoUris)
    val watchLaterVideoUris: StateFlow<Set<String>> = _watchLaterVideoUris.asStateFlow()

    private val _pinnedFolders = MutableStateFlow(prefs.pinnedFolders)
    val pinnedFolders: StateFlow<Set<String>> = _pinnedFolders.asStateFlow()

    private val _pinnedVideos = MutableStateFlow(prefs.pinnedVideos)
    val pinnedVideos: StateFlow<Set<String>> = _pinnedVideos.asStateFlow()

    private val _favoriteStreamUris = MutableStateFlow(prefs.favoriteStreamUris)
    val favoriteStreamUris: StateFlow<Set<String>> = _favoriteStreamUris.asStateFlow()

    private val _customStreamEntries = MutableStateFlow(prefs.getCustomStreams())
    val customStreamEntries: StateFlow<List<CustomStreamEntry>> = _customStreamEntries.asStateFlow()

    private val _showManageStoragePermissionDialog = MutableStateFlow(false)
    val showManageStoragePermissionDialog: StateFlow<Boolean> = _showManageStoragePermissionDialog.asStateFlow()

    private val _showVaultAllFilesAccessDialog = MutableStateFlow(false)
    val showVaultAllFilesAccessDialog: StateFlow<Boolean> = _showVaultAllFilesAccessDialog.asStateFlow()

    private val _showHiddenFoldersPermissionDialog = MutableStateFlow(false)
    val showHiddenFoldersPermissionDialog: StateFlow<Boolean> = _showHiddenFoldersPermissionDialog.asStateFlow()

    @Volatile
    private var pendingEnableHiddenFoldersAfterPermission: Boolean = false

    private var hiddenFolderScanJob: Job? = null
    private var hiddenPrefPersistJob: Job? = null
    private var hiddenMetadataEnrichJob: Job? = null
    private var unindexedSupplementScanJob: Job? = null

    private var vaultBackgroundedAtMs: Long = 0L

    // Point 3.1: Defer committing MediaStore scan lists to Compose state while splash animation is active
    // so the Home screen never triggers a heavy layout pass mid-animation on the Main Thread.
    private var isSplashVisible: Boolean = false
    private var pendingSplashScannedVideos: List<VideoItem>? = null

    fun setSplashVisible(visible: Boolean) {
        isSplashVisible = visible
        if (!visible) {
            commitPendingSplashScanIfReady()
        }
    }

    fun onSplashAnimationFinished() {
        isSplashVisible = false
        commitPendingSplashScanIfReady()
    }

    private fun commitPendingSplashScanIfReady() {
        val pending = pendingSplashScannedVideos ?: return
        pendingSplashScannedVideos = null
        _customStreamEntries.value = prefs.getCustomStreams()
        _normalVideosFlow.value = pending
        refreshVaultVideosList(pending)
        val mergedNow = VideoLibraryScanner.mergeAndDeduplicateVideos(
            normalVideos = pending + _supplementRegularVideosFlow.value,
            hiddenVideos = _hiddenVideosFlow.value + _supplementHiddenVideosFlow.value,
            showHiddenFolders = _showHiddenFoldersFlow.value
        )
        commitPublicLibrarySnapshot(computePublicLibrarySnapshot(mergedNow))
        _isScanning.value = false
        if (_hasStoragePermission.value) {
            isInitialScanComplete = true
            _isInitialScanComplete.value = true
        }
        launchUnindexedSupplementScan(normalSnapshot = pending, delayMs = 0L)
        if (_showHiddenFoldersFlow.value) {
            launchHiddenFoldersScan(delayMs = 0L)
        }
    }

    fun dismissManageStoragePermissionDialog() {
        _showManageStoragePermissionDialog.value = false
    }

    fun dismissVaultAllFilesAccessDialog() {
        _showVaultAllFilesAccessDialog.value = false
    }

    fun dismissHiddenFoldersPermissionDialog(clearPending: Boolean = true) {
        _showHiddenFoldersPermissionDialog.value = false
        if (clearPending) {
            pendingEnableHiddenFoldersAfterPermission = false
        }
    }

    fun setShowHiddenFolders(enabled: Boolean) {
        if (!enabled) {
            pendingEnableHiddenFoldersAfterPermission = false
            _showHiddenFoldersPermissionDialog.value = false
            // Cancel any in-flight hidden-folder scan or metadata enrichment immediately
            hiddenFolderScanJob?.cancel()
            hiddenFolderScanJob = null
            hiddenMetadataEnrichJob?.cancel()
            hiddenMetadataEnrichJob = null
            if (_showHiddenFoldersFlow.value) {
                // Optimistic in-memory flip (< 0.01ms on Main) -> Switch animates smoothly with zero root recomposition,
                // and combine() hides dot-folders on the very next frame (0ms lag).
                _showHiddenFoldersFlow.value = false
                hiddenPrefPersistJob?.cancel()
                hiddenPrefPersistJob = viewModelScope.launch(Dispatchers.IO) {
                    prefs.setShowHiddenFoldersPref(false)
                }
            }
            return
        }

        // Android 11+ (API 30+): scanning dot-prefixed hidden folders requires All Files Access
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            pendingEnableHiddenFoldersAfterPermission = true
            _showHiddenFoldersPermissionDialog.value = true
            return
        }

        // Android 7-10: relies on existing READ_EXTERNAL_STORAGE permission
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && !checkVideoPermission(getApplication())) {
            playerEngine.showGlassToast(localizedString(R.string.toast_storage_permission_hidden))
            return
        }

        pendingEnableHiddenFoldersAfterPermission = false
        _showHiddenFoldersPermissionDialog.value = false
        // Optimistic in-memory flip (< 0.01ms on Main) so Switch thumb animates smoothly with zero root recomposition.
        // If _hiddenVideosFlow already holds cached results from this session, combine() reveals them immediately.
        _showHiddenFoldersFlow.value = true
        hiddenPrefPersistJob?.cancel()
        hiddenPrefPersistJob = viewModelScope.launch(Dispatchers.IO) {
            prefs.setShowHiddenFoldersPref(true)
        }
        // Delay heavy filesystem traversal ~190ms so the 180ms OnyxSwitch thumb animation & sheet ripple finish cleanly
        launchHiddenFoldersScan(delayMs = 190L)
        launchUnindexedSupplementScan(normalSnapshot = _normalVideosFlow.value, delayMs = 190L)
    }

    private fun launchUnindexedSupplementScan(
        normalSnapshot: List<VideoItem>,
        delayMs: Long = 0L
    ) {
        if (!scanner.hasDirectFilesystemAccess()) {
            if (_supplementRegularVideosFlow.value.isNotEmpty()) {
                _supplementRegularVideosFlow.value = emptyList()
            }
            if (_supplementHiddenVideosFlow.value.isNotEmpty()) {
                _supplementHiddenVideosFlow.value = emptyList()
            }
            return
        }
        unindexedSupplementScanJob?.cancel()
        unindexedSupplementScanJob = viewModelScope.launch(Dispatchers.IO) {
            if (delayMs > 0L) {
                delay(delayMs)
            }
            ensureActive()
            val settingsSnapshot = _globalSettings.value
            val showHidden = _showHiddenFoldersFlow.value
            val result = scanner.scanUnindexedUserVideos(
                existingVideos = normalSnapshot,
                enabledExts = settingsSnapshot.enabledFileExtensions,
                showHiddenFolders = showHidden,
                newThresholdSec = settingsSnapshot.newTagPeriod.durationSeconds
            )
            ensureActive()
            val nextRegular = mergeScannedVideosPreservingUnchanged(
                _supplementRegularVideosFlow.value,
                result.regularVideos
            )
            if (nextRegular != _supplementRegularVideosFlow.value) {
                _supplementRegularVideosFlow.value = nextRegular
            }
            if (showHidden) {
                val nextHidden = mergeScannedVideosPreservingUnchanged(
                    _supplementHiddenVideosFlow.value,
                    result.hiddenNomediaVideos
                )
                if (nextHidden != _supplementHiddenVideosFlow.value) {
                    _supplementHiddenVideosFlow.value = nextHidden
                }
            }
            if (result.newlyDiscoveredPathsToIndex.isNotEmpty()) {
                scanner.requestMediaStoreIndexingAsync(result.newlyDiscoveredPathsToIndex)
            }
        }
    }

    private fun launchHiddenFoldersScan(delayMs: Long) {
        hiddenFolderScanJob?.cancel()
        hiddenMetadataEnrichJob?.cancel()
        hiddenMetadataEnrichJob = null
        hiddenFolderScanJob = viewModelScope.launch(Dispatchers.IO) {
            ensureActive()
            if (!_showHiddenFoldersFlow.value) return@launch

            // Step 1 (<20ms): If in-memory hidden list is empty, immediately hydrate valid
            // on-disk entries from the persistent JSON cache so hidden folders appear right away.
            if (_hiddenVideosFlow.value.isEmpty()) {
                val settingsSnapshot = _globalSettings.value
                val cachedHidden = scanner.loadCachedHiddenVideos(
                    existingVideos = _normalVideosFlow.value,
                    enabledExts = settingsSnapshot.enabledFileExtensions,
                    newThresholdSec = settingsSnapshot.newTagPeriod.durationSeconds
                )
                ensureActive()
                if (cachedHidden.isNotEmpty() && _showHiddenFoldersFlow.value && _hiddenVideosFlow.value.isEmpty()) {
                    _hiddenVideosFlow.value = cachedHidden
                }
            }

            // Wait for switch animation / sheet ripple to finish before starting filesystem traversal
            if (delayMs > 0L) {
                delay(delayMs)
            }
            ensureActive()
            if (!_showHiddenFoldersFlow.value) return@launch

            val normalSnapshot = _normalVideosFlow.value
            val settingsSnapshot = _globalSettings.value
            val scannedHidden = scanner.scanHiddenDotFoldersProgressive(
                existingVideos = normalSnapshot,
                enabledExts = settingsSnapshot.enabledFileExtensions,
                newThresholdSec = settingsSnapshot.newTagPeriod.durationSeconds,
                onPhase1Complete = { phase1Videos ->
                    ensureActive()
                    if (!_showHiddenFoldersFlow.value || phase1Videos.isEmpty()) {
                        return@scanHiddenDotFoldersProgressive
                    }
                    val current = _hiddenVideosFlow.value
                    if (current.isEmpty()) {
                        _hiddenVideosFlow.value = phase1Videos
                    } else {
                        val (mergedPhase1, changed) = mergeHiddenPhase1PreservingExisting(current, phase1Videos)
                        if (changed) {
                            _hiddenVideosFlow.value = mergedPhase1
                        }
                    }
                }
            )
            ensureActive()
            if (!_showHiddenFoldersFlow.value) return@launch

            val currentBeforeReconcile = _hiddenVideosFlow.value
            val reconciled = reconcileHiddenVideosAuthoritative(currentBeforeReconcile, scannedHidden)
            if (hasHiddenVideoListChanged(currentBeforeReconcile, reconciled)) {
                _hiddenVideosFlow.value = reconciled
            }
            // Persist authoritative reconciled snapshot (including any carried-over durations)
            OnyxHiddenFolderCache.saveEntries(getApplication(), reconciled)
            enrichHiddenFileMetadataInBackground(reconciled)
        }
    }

    private fun mergeHiddenPhase1PreservingExisting(
        existing: List<VideoItem>,
        phase1: List<VideoItem>
    ): Pair<List<VideoItem>, Boolean> {
        val phase1ByPath = HashMap<String, VideoItem>(phase1.size)
        for (item in phase1) {
            phase1ByPath[item.path] = item
        }
        val merged = ArrayList<VideoItem>(existing.size + phase1.size)
        val seenPaths = HashSet<String>(existing.size + phase1.size)
        var changed = false

        for (prev in existing) {
            seenPaths.add(prev.path)
            val fresh = phase1ByPath[prev.path]
            if (fresh != null) {
                val resolved = carryOverHiddenMetadata(prev, fresh)
                if (hasHiddenVideoEntryChanged(prev, resolved)) {
                    changed = true
                    merged.add(resolved)
                } else {
                    merged.add(prev)
                }
            } else {
                // Keep deeper cached entries until Phase 2 finishes its full authoritative pass
                merged.add(prev)
            }
        }

        for (fresh in phase1) {
            if (seenPaths.add(fresh.path)) {
                merged.add(fresh)
                changed = true
            }
        }

        return merged to changed
    }

    private fun reconcileHiddenVideosAuthoritative(
        previous: List<VideoItem>,
        scanned: List<VideoItem>
    ): List<VideoItem> {
        if (previous.isEmpty()) return scanned
        val previousByPath = HashMap<String, VideoItem>(previous.size)
        for (item in previous) {
            previousByPath[item.path] = item
        }
        return scanned.map { fresh ->
            val prev = previousByPath[fresh.path]
            if (prev != null) {
                val resolved = carryOverHiddenMetadata(prev, fresh)
                if (prev == resolved) prev else resolved
            } else {
                fresh
            }
        }
    }

    private fun carryOverHiddenMetadata(previous: VideoItem, fresh: VideoItem): VideoItem {
        val sameFileVersion = previous.sizeBytes == fresh.sizeBytes &&
            previous.dateModifiedSec == fresh.dateModifiedSec
        if (!sameFileVersion) return fresh

        val durationMs = fresh.durationMs.takeIf { it > 0L } ?: previous.durationMs
        val width = fresh.width.takeIf { it > 0 } ?: previous.width
        val height = fresh.height.takeIf { it > 0 } ?: previous.height
        val frameRate = if (fresh.width > 0 && fresh.height > 0) fresh.frameRate else previous.frameRate
        return if (durationMs == fresh.durationMs && width == fresh.width && height == fresh.height && frameRate == fresh.frameRate) {
            fresh
        } else {
            fresh.copy(
                durationMs = durationMs,
                width = width,
                height = height,
                frameRate = frameRate
            )
        }
    }

    private fun hasHiddenVideoEntryChanged(a: VideoItem, b: VideoItem): Boolean {
        return a.uri != b.uri ||
            a.path != b.path ||
            a.sizeBytes != b.sizeBytes ||
            a.dateModifiedSec != b.dateModifiedSec ||
            a.durationMs != b.durationMs ||
            a.width != b.width ||
            a.height != b.height ||
            a.title != b.title ||
            a.bucketId != b.bucketId ||
            a.bucketName != b.bucketName
    }

    private fun hasHiddenVideoListChanged(previous: List<VideoItem>, next: List<VideoItem>): Boolean {
        if (previous.size != next.size) return true
        val prevByPath = HashMap<String, VideoItem>(previous.size)
        for (item in previous) {
            prevByPath[item.path] = item
        }
        for (item in next) {
            val prev = prevByPath[item.path] ?: return true
            if (hasHiddenVideoEntryChanged(prev, item)) return true
        }
        return false
    }

    fun checkUpfrontStoragePermissionsOnStartup() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager() && !prefs.hasShownInitialStorageOnboarding) {
                prefs.hasShownInitialStorageOnboarding = true
                _showManageStoragePermissionDialog.value = true
            }
        }
    }

    init {
        OnyxMediaSessionBridge.setBackgroundPlayEnabled(_isBackgroundPlayEnabled.value)
        OnyxMediaSessionBridge.setAutoBackgroundAudioEnabled(
            _globalSettings.value.backgroundPipBehavior == com.example.model.BackgroundPipBehavior.BACKGROUND_AUDIO
        )
        playerEngine.onEmbeddedSubtitleTagDetected = { videoUri, tag ->
            val current = _cachedEmbeddedSubtitleTags.value
            if (current[videoUri] != tag) {
                _cachedEmbeddedSubtitleTags.value = HashMap(current).apply { put(videoUri, tag) }
            }
        }
        playerEngine.onManualSubtitleTagChanged = { videoUri, tag ->
            val current = _manualExternalSubtitleTags.value
            if (current[videoUri] != tag) {
                _manualExternalSubtitleTags.value = HashMap(current).apply { put(videoUri, tag) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val cachedEmbedded = prefs.getCachedEmbeddedSubtitleTags()
            if (cachedEmbedded.isNotEmpty()) {
                _cachedEmbeddedSubtitleTags.value = cachedEmbedded
            }
            val manualExt = prefs.loadManualExternalSubtitleTags()
            if (manualExt.isNotEmpty()) {
                _manualExternalSubtitleTags.value = manualExt
            }
        }
        if (isExternalPlayerOnly) {
            _isScanning.value = false
            hasCheckedPermissions = true
            _hasCheckedPermissions.value = true
        } else {
            val initialGranted = checkVideoPermission(application)
            _hasStoragePermission.value = initialGranted
            hasCheckedPermissions = true
            _hasCheckedPermissions.value = true
            registerMediaStoreObserver()
            viewModelScope.launch(Dispatchers.IO) {
                if (initialGranted && _showHiddenFoldersFlow.value && _hiddenVideosFlow.value.isEmpty()) {
                    val settingsSnapshot = _globalSettings.value
                    val cachedHidden = scanner.loadCachedHiddenVideos(
                        existingVideos = _normalVideosFlow.value,
                        enabledExts = settingsSnapshot.enabledFileExtensions,
                        newThresholdSec = settingsSnapshot.newTagPeriod.durationSeconds
                    )
                    if (cachedHidden.isNotEmpty() && _showHiddenFoldersFlow.value && _hiddenVideosFlow.value.isEmpty()) {
                        _hiddenVideosFlow.value = cachedHidden
                    }
                }
                cleanupLegacyOnyxRestoreFolders(application)
                OnyxVaultHeaderLock.sweepLeftoverTempFiles(application)
                OnyxVaultHeaderLock.syncRegistry(prefs.getVaultMediaEntries())
                UpdateNoticeManager.cleanupCachedUpdates(application)
            }
            // Instant once-per-cold-session update & notice check in app-root viewModelScope (never cancelled by tab switches)
            viewModelScope.launch(Dispatchers.IO) {
                checkForUpdatesOnStartupIfEligible()
            }
            // Observe active video changes (including Auto-Play Next) to keep per-folder / per-playlist
            // last-played maps updated and cache whether explicitWatched needs clearing on rewatch.
            viewModelScope.launch(Dispatchers.IO) {
                playerEngine.currentVideo.collect { video ->
                    if (video == null) {
                        rewatchCheckUri = null
                        rewatchHasExplicitWatched = false
                        return@collect
                    }
                    val uriStr = video.uri.toString()
                    if (uriStr != rewatchCheckUri) {
                        rewatchCheckUri = uriStr
                        rewatchHasExplicitWatched = prefs.getVideoProgress(uriStr)?.explicitWatched == true
                    }
                    recordContextLastPlayedForVideo(video)
                }
            }
            viewModelScope.launch(Dispatchers.IO) {
                playerEngine.currentPositionMs.collect { posMs ->
                    if (posMs >= 10_000L && rewatchHasExplicitWatched) {
                        val activeVideo = playerEngine.currentVideo.value ?: return@collect
                        if (activeVideo.uri.toString() == rewatchCheckUri) {
                            rewatchHasExplicitWatched = false
                            prefs.clearExplicitWatchedIfSet(activeVideo.uri)
                        }
                    }
                }
            }
            // Dynamic Cinema: strictly low-priority background Dispatchers.IO dominant ambient hue extractor
            // Deferred until AFTER Player.onRenderedFirstFrame whenever playback is actively starting or restoring
            // so MediaMetadataRetriever never competes with Frame 1 hardware MediaCodec acquisition.
            viewModelScope.launch(Dispatchers.IO) {
                yield()
                _lastPlayedVideo.collect { video ->
                    val uriStr = video?.uri?.toString()
                    if (video != null && uriStr != null && uriStr != lastExtractedDynamicUri) {
                        if (deferInitialScanForExternalLaunch || _isPlayerFullScreenOpen.value) {
                            val baselineSignal = playerEngine.firstFrameRenderedSignal.value
                            withTimeoutOrNull(1_200L) {
                                playerEngine.firstFrameRenderedSignal.first { it > baselineSignal }
                                delay(150L)
                            }
                        }
                        lastExtractedDynamicUri = uriStr
                        val extracted = extractDynamicCinemaColor(application, video)
                        if (extracted != null) {
                            prefs.dynamicCinemaLastColor = extracted
                            _dynamicCinemaColorArgb.value = extracted
                        }
                    }
                }
            }
            // Reactive merge pipeline combining normalVideosFlow, hiddenVideosFlow, and showHiddenFoldersFlow.
            // Runs canonical deduplication, grouping, and sorting on Dispatchers.Default so toggling
            // show_hidden_folders never reloads MediaStore, never blocks Main, and never touches Private Vault.
            viewModelScope.launch {
                combine(
                    _normalVideosFlow,
                    _hiddenVideosFlow,
                    _supplementRegularVideosFlow,
                    _supplementHiddenVideosFlow,
                    _showHiddenFoldersFlow
                ) { normalVideos, hiddenVideos, supplementRegular, supplementHidden, showHidden ->
                    CombineLibraryInputs(
                        normalVideos = normalVideos,
                        hiddenVideos = hiddenVideos,
                        supplementRegular = supplementRegular,
                        supplementHidden = supplementHidden,
                        showHidden = showHidden
                    )
                }.collectLatest { inputs ->
                    if (isSplashVisible) return@collectLatest
                    if (inputs.normalVideos.isEmpty() &&
                        inputs.hiddenVideos.isEmpty() &&
                        inputs.supplementRegular.isEmpty() &&
                        inputs.supplementHidden.isEmpty() &&
                        !isInitialScanComplete
                    ) {
                        return@collectLatest
                    }
                    val snapshot = withContext(Dispatchers.Default) {
                        val mergedRaw = VideoLibraryScanner.mergeAndDeduplicateVideos(
                            normalVideos = inputs.normalVideos + inputs.supplementRegular,
                            hiddenVideos = inputs.hiddenVideos + inputs.supplementHidden,
                            showHiddenFolders = inputs.showHidden
                        )
                        computePublicLibrarySnapshot(mergedRaw)
                    }
                    commitPublicLibrarySnapshot(snapshot)
                }
            }
            if (initialGranted) {
                _isScanning.value = true
                viewModelScope.launch {
                    yield()
                    if (deferInitialScanForExternalLaunch || _isExternalIntentSession.value || _isPlayerFullScreenOpen.value) {
                        val baselineSignal = playerEngine.firstFrameRenderedSignal.value
                        withTimeoutOrNull(1_200L) {
                            playerEngine.firstFrameRenderedSignal.first { it > baselineSignal }
                            delay(150L)
                        }
                        deferInitialScanForExternalLaunch = false
                    }
                    refreshLibrary()
                }
            } else {
                _isScanning.value = false
            }
        }
    }

    /**
     * Extracts a cinema-safe dark dominant ambient hue from a tiny 32x32 thumbnail strictly on Dispatchers.IO.
     * Clamps HSV saturation to [0.18f, 0.42f] and value to [0.12f, 0.19f] so white text contrast is always preserved.
     */
    private suspend fun extractDynamicCinemaColor(app: Application, video: VideoItem): Int? {
        return try {
            val sourceBitmap = com.example.data.VideoThumbnailCache.getCached(video)
                ?: com.example.data.VideoThumbnailCache.loadThumbnail(app, video)
            if (sourceBitmap == null || sourceBitmap.isRecycled || sourceBitmap.width <= 0 || sourceBitmap.height <= 0) {
                return null
            }
            val tiny = android.graphics.Bitmap.createScaledBitmap(sourceBitmap, 32, 32, true)
            try {
                val pixelCount = tiny.width * tiny.height
                val pixels = IntArray(pixelCount)
                tiny.getPixels(pixels, 0, tiny.width, 0, 0, tiny.width, tiny.height)

                var weightedR = 0.0
                var weightedG = 0.0
                var weightedB = 0.0
                var totalWeight = 0.0

                var fallbackR = 0L
                var fallbackG = 0L
                var fallbackB = 0L
                var fallbackCount = 0

                val hsv = FloatArray(3)
                for (px in pixels) {
                    val r = android.graphics.Color.red(px)
                    val g = android.graphics.Color.green(px)
                    val b = android.graphics.Color.blue(px)
                    if (r + g + b > 24) {
                        fallbackR += r
                        fallbackG += g
                        fallbackB += b
                        fallbackCount++
                    }
                    android.graphics.Color.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    // Prioritize non-greyscale, non-letterbox, non-blown-out pixels for dominant hue
                    if (sat >= 0.14f && value in 0.10f..0.92f) {
                        val weight = (sat * sat * (0.4f + value)).toDouble()
                        weightedR += r * weight
                        weightedG += g * weight
                        weightedB += b * weight
                        totalWeight += weight
                    }
                }

                val dominantRgb = when {
                    totalWeight > 0.001 -> android.graphics.Color.rgb(
                        (weightedR / totalWeight).toInt().coerceIn(0, 255),
                        (weightedG / totalWeight).toInt().coerceIn(0, 255),
                        (weightedB / totalWeight).toInt().coerceIn(0, 255)
                    )
                    fallbackCount > 0 -> android.graphics.Color.rgb(
                        (fallbackR / fallbackCount).toInt().coerceIn(0, 255),
                        (fallbackG / fallbackCount).toInt().coerceIn(0, 255),
                        (fallbackB / fallbackCount).toInt().coerceIn(0, 255)
                    )
                    else -> return 0xFF1E2126.toInt()
                }

                android.graphics.Color.colorToHSV(dominantRgb, hsv)
                // Strictly clamp saturation & value so top wash stays dark, moody, and refined
                hsv[1] = hsv[1].coerceIn(0.18f, 0.42f)
                hsv[2] = hsv[2].coerceIn(0.12f, 0.19f)
                android.graphics.Color.HSVToColor(0xFF, hsv)
            } finally {
                if (tiny !== sourceBitmap && !tiny.isRecycled) {
                    tiny.recycle()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun checkVideoPermission(app: Application): Boolean {
        return hasVideoLibraryPermission(app)
    }

    fun updateStoragePermission(granted: Boolean) {
        val app = getApplication<Application>()
        val actualGranted = granted || checkVideoPermission(app)
        val prev = _hasStoragePermission.value
        _hasStoragePermission.value = actualGranted
        _isPartialVideoAccess.value = isPartialVideoLibraryAccess(app)
        hasCheckedPermissions = true
        _hasCheckedPermissions.value = true
        if (actualGranted && (!prev || _rawScannedVideos.value.isEmpty() || !isInitialScanComplete)) {
            _isScanning.value = true
            refreshLibrary()
        }
    }

    fun recheckStoragePermission() {
        val app = getApplication<Application>()
        val granted = checkVideoPermission(app)
        val prev = _hasStoragePermission.value
        val prevPartial = _isPartialVideoAccess.value
        val nowPartial = isPartialVideoLibraryAccess(app)
        _hasStoragePermission.value = granted
        _isPartialVideoAccess.value = nowPartial
        hasCheckedPermissions = true
        _hasCheckedPermissions.value = true

        // Never run a heavy MediaStore scan on ON_RESUME while returning straight into VideoPlayerScreen
        // or launching a video externally via ACTION_VIEW.
        if (suppressNextResumeLibraryScan) {
            suppressNextResumeLibraryScan = false
            return
        }
        if (_isPlayerFullScreenOpen.value || _isExternalIntentSession.value) {
            return
        }

        if (pendingEnableHiddenFoldersAfterPermission) {
            pendingEnableHiddenFoldersAfterPermission = false
            val hasAllFilesAccess = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
            if (hasAllFilesAccess) {
                setShowHiddenFolders(true)
                return
            }
        }

        if (granted && (!prev || _normalVideosFlow.value.isEmpty() || !isInitialScanComplete)) {
            _isScanning.value = true
            refreshLibrary()
        } else if (granted && prev && prevPartial != nowPartial) {
            onMediaStoreChanged()
        } else if (granted && prev && isInitialScanComplete) {
            // Lightweight ~2ms MediaStore generation/count + max DATE_MODIFIED check:
            // skips redundant full rescans when nothing changed, auto-syncs when new files appeared.
            checkMediaStoreChangedAndSyncIfNeeded()
        }
    }

    private fun initializeBrightness(app: Application): Float {
        if (prefs.globalSettings.rememberState.screenBrightness) {
            val saved = prefs.virtualBrightness
            if (saved >= -0.5f) return saved.coerceIn(0f, 1.0f)
        }
        return readSystemBrightnessFraction(app)
    }

    private fun readSystemBrightnessFraction(app: Application = getApplication()): Float {
        return try {
            val sys = Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
            val configuredMax = runCatching {
                val resId = app.resources.getIdentifier(
                    "config_screenBrightnessSettingMaximum",
                    "integer",
                    "android"
                )
                if (resId != 0) app.resources.getInteger(resId) else 255
            }.getOrDefault(255)
            normalizeSystemBrightnessFraction(sys, configuredMax)
        } catch (_: Exception) {
            0.55f
        }
    }

    private fun applyViewModelRememberedStatesForSession() {
        val rem = _globalSettings.value.rememberState
        if (rem.backgroundPlay) {
            _isBackgroundPlayEnabled.value = prefs.backgroundPlayEnabled
        } else if (!playerEngine.isMusicOnlyMode.value) {
            _isBackgroundPlayEnabled.value = false
        }
        OnyxMediaSessionBridge.setBackgroundPlayEnabled(_isBackgroundPlayEnabled.value)
        if (rem.nightMode) {
            _isNightModeEnabled.value = prefs.nightModeEnabled
        } else {
            _isNightModeEnabled.value = false
        }
        if (rem.pipMode) {
            _isPipPreferenceEnabled.value = prefs.savedPipPreferenceEnabled
        } else {
            _isPipPreferenceEnabled.value = false
        }
        if (rem.screenBrightness) {
            val saved = prefs.virtualBrightness
            if (saved >= -0.5f) {
                _virtualBrightness.value = saved.coerceIn(0f, 1.0f)
            }
        } else {
            _virtualBrightness.value = readSystemBrightnessFraction()
        }
    }

    private fun loadPinnedQuickActions(): List<QuickActionItem> {
        val activeHudItems = prefs.getHudSlotAssignments().values.filterNotNull().toSet()
        val ids = prefs.pinnedRibbonIds
        val mapped = ids.mapNotNull { id -> QuickActionItem.entries.find { it.id == id } }
        val base = mapped.ifEmpty { QuickActionItem.entries.filter { it.defaultPinned } }
            .filter { it != QuickActionItem.DECODER_BADGE && it !in activeHudItems }
            .distinct()
            .toMutableList()
        QuickActionItem.entries.forEach { tool ->
            if (tool != QuickActionItem.DECODER_BADGE && tool !in activeHudItems && tool !in base) {
                base.add(tool)
            }
        }
        return base
    }

    fun refreshLibrary() {
        if (_normalVideosFlow.value.isEmpty() && !isSplashVisible) {
            _isScanning.value = true
        }
        viewModelScope.launch {
            val granted = checkVideoPermission(getApplication())
            _hasStoragePermission.value = granted
            hasCheckedPermissions = true
            _hasCheckedPermissions.value = true
            val (scannedNormal, freshSignature) = withContext(Dispatchers.IO) {
                val scanned = scanner.scanFullLibrary()
                val sig = scanner.queryMediaStoreSignature()
                scanned to sig
            }
            if (freshSignature != null) {
                lastKnownMediaStoreSignature = freshSignature
            }
            if (isSplashVisible) {
                pendingSplashScannedVideos = scannedNormal
            } else {
                _customStreamEntries.value = prefs.getCustomStreams()
                _normalVideosFlow.value = scannedNormal
                refreshVaultVideosList(scannedNormal)
                val mergedNow = withContext(Dispatchers.Default) {
                    val merged = VideoLibraryScanner.mergeAndDeduplicateVideos(
                        normalVideos = scannedNormal + _supplementRegularVideosFlow.value,
                        hiddenVideos = _hiddenVideosFlow.value + _supplementHiddenVideosFlow.value,
                        showHiddenFolders = _showHiddenFoldersFlow.value
                    )
                    computePublicLibrarySnapshot(merged)
                }
                commitPublicLibrarySnapshot(mergedNow)
                _isScanning.value = false
                if (granted) {
                    isInitialScanComplete = true
                    _isInitialScanComplete.value = true
                }
                launchUnindexedSupplementScan(normalSnapshot = scannedNormal, delayMs = 0L)
                if (_showHiddenFoldersFlow.value) {
                    launchHiddenFoldersScan(delayMs = 0L)
                }
            }
        }
    }

    fun refreshLibraryPullToRefresh() {
        viewModelScope.launch {
            // Keep existing cached folders & videos visible during pull-to-refresh (never clear or set _isScanning)
            _isRefreshing.value = true
            if (_globalSettings.value.appUiTheme == com.example.model.AppUiTheme.AUREOLE) {
                playerEngine.showGlassToast(localizedString(R.string.theme_aureole_toast_scan))
            }
            unindexedSupplementScanJob?.cancel()
            val granted = checkVideoPermission(getApplication())
            _hasStoragePermission.value = granted
            val (scannedNormal, freshSignature) = withContext(Dispatchers.IO) {
                val scanned = scanner.scanFullLibrary()
                val sig = scanner.queryMediaStoreSignature()
                scanned to sig
            }
            if (freshSignature != null) {
                lastKnownMediaStoreSignature = freshSignature
            }
            _customStreamEntries.value = prefs.getCustomStreams()
            val preservedNormal = mergeScannedVideosPreservingUnchanged(_normalVideosFlow.value, scannedNormal)
            _normalVideosFlow.value = preservedNormal
            refreshVaultVideosList(preservedNormal)

            if (scanner.hasDirectFilesystemAccess()) {
                val settingsSnapshot = _globalSettings.value
                val showHidden = _showHiddenFoldersFlow.value
                val supplement = withContext(Dispatchers.IO) {
                    scanner.scanUnindexedUserVideos(
                        existingVideos = preservedNormal,
                        enabledExts = settingsSnapshot.enabledFileExtensions,
                        showHiddenFolders = showHidden,
                        newThresholdSec = settingsSnapshot.newTagPeriod.durationSeconds
                    )
                }
                val nextRegular = mergeScannedVideosPreservingUnchanged(
                    _supplementRegularVideosFlow.value,
                    supplement.regularVideos
                )
                if (nextRegular != _supplementRegularVideosFlow.value) {
                    _supplementRegularVideosFlow.value = nextRegular
                }
                if (showHidden) {
                    val nextHidden = mergeScannedVideosPreservingUnchanged(
                        _supplementHiddenVideosFlow.value,
                        supplement.hiddenNomediaVideos
                    )
                    if (nextHidden != _supplementHiddenVideosFlow.value) {
                        _supplementHiddenVideosFlow.value = nextHidden
                    }
                }
                if (supplement.newlyDiscoveredPathsToIndex.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        scanner.requestMediaStoreIndexingAsync(supplement.newlyDiscoveredPathsToIndex)
                    }
                }
            } else {
                _supplementRegularVideosFlow.value = emptyList()
                _supplementHiddenVideosFlow.value = emptyList()
            }

            val mergedNow = withContext(Dispatchers.Default) {
                val merged = VideoLibraryScanner.mergeAndDeduplicateVideos(
                    normalVideos = preservedNormal + _supplementRegularVideosFlow.value,
                    hiddenVideos = _hiddenVideosFlow.value + _supplementHiddenVideosFlow.value,
                    showHiddenFolders = _showHiddenFoldersFlow.value
                )
                computePublicLibrarySnapshot(merged)
            }
            commitPublicLibrarySnapshot(mergedNow)
            if (granted) {
                isInitialScanComplete = true
                _isInitialScanComplete.value = true
            }
            if (_showHiddenFoldersFlow.value) {
                launchHiddenFoldersScan(delayMs = 0L)
            }
            _isRefreshing.value = false
        }
    }

    private fun enrichHiddenFileMetadataInBackground(scannedHidden: List<VideoItem>) {
        val candidates = scannedHidden.filter {
            it.uri.scheme == "file" &&
                it.path.isNotBlank() &&
                (it.durationMs <= 0L || it.width <= 0 || it.height <= 0)
        }
        if (candidates.isEmpty()) return
        hiddenMetadataEnrichJob?.cancel()
        hiddenMetadataEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            var anyBatchUpdated = false
            try {
                val chunks = candidates.chunked(6)
                for (chunk in chunks) {
                    ensureActive()
                    if (!_showHiddenFoldersFlow.value) break
                    val probedList = coroutineScope {
                        chunk.map { video ->
                            async(metadataProbeDispatcher) {
                                if (!_showHiddenFoldersFlow.value) null
                                else scanner.probeFileVideoMetadata(video)
                            }
                        }.awaitAll()
                    }
                    ensureActive()
                    if (!_showHiddenFoldersFlow.value) break
                    val batch = HashMap<String, VideoItem>(chunk.size)
                    for (enriched in probedList) {
                        if (enriched != null) {
                            batch[enriched.uri.toString()] = enriched
                        }
                    }
                    if (batch.isNotEmpty() && applyEnrichedHiddenMetadataBatch(batch)) {
                        anyBatchUpdated = true
                    }
                }
            } finally {
                if (anyBatchUpdated && _hiddenVideosFlow.value.isNotEmpty()) {
                    OnyxHiddenFolderCache.saveEntries(getApplication(), _hiddenVideosFlow.value)
                }
            }
        }
    }

    private fun applyEnrichedHiddenMetadataBatch(enrichedByUri: Map<String, VideoItem>): Boolean {
        if (enrichedByUri.isEmpty() || !_showHiddenFoldersFlow.value) return false
        var changed = false
        val updatedHidden = _hiddenVideosFlow.value.map { existing ->
            val enriched = enrichedByUri[existing.uri.toString()]
            if (enriched != null &&
                (existing.durationMs != enriched.durationMs ||
                    existing.width != enriched.width ||
                    existing.height != enriched.height)
            ) {
                changed = true
                existing.copy(
                    durationMs = enriched.durationMs.takeIf { it > 0L } ?: existing.durationMs,
                    width = enriched.width.takeIf { it > 0 } ?: existing.width,
                    height = enriched.height.takeIf { it > 0 } ?: existing.height,
                    frameRate = enriched.frameRate
                )
            } else {
                existing
            }
        }
        if (changed) {
            _hiddenVideosFlow.value = updatedHidden
        }
        return changed
    }

    private fun enrichVaultMetadataInBackground(
        vaultItems: List<VideoItem>,
        headerLockedByUri: Map<String, String>
    ) {
        val candidates = vaultItems.filter {
            it.path.isNotBlank() && (it.durationMs <= 0L || it.width <= 0 || it.height <= 0)
        }
        if (candidates.isEmpty()) return
        vaultMetadataEnrichJob?.cancel()
        vaultMetadataEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            val chunks = candidates.chunked(6)
            for (chunk in chunks) {
                ensureActive()
                val probedList = coroutineScope {
                    chunk.map { video ->
                        async(metadataProbeDispatcher) {
                            scanner.probeVaultVideoMetadata(
                                video = video,
                                headerLockedVaultId = headerLockedByUri[video.uri.toString()]
                            )
                        }
                    }.awaitAll()
                }
                ensureActive()
                val batch = HashMap<String, VideoItem>(chunk.size)
                for (enriched in probedList) {
                    if (enriched != null) {
                        batch[enriched.uri.toString()] = enriched
                    }
                }
                if (batch.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        var changed = false
                        val updatedVault = _vaultVideos.value.map { existing ->
                            val enriched = batch[existing.uri.toString()]
                            if (enriched != null &&
                                (existing.durationMs != enriched.durationMs ||
                                    existing.width != enriched.width ||
                                    existing.height != enriched.height)
                            ) {
                                changed = true
                                existing.copy(
                                    durationMs = enriched.durationMs.takeIf { it > 0L } ?: existing.durationMs,
                                    width = enriched.width.takeIf { it > 0 } ?: existing.width,
                                    height = enriched.height.takeIf { it > 0 } ?: existing.height,
                                    frameRate = enriched.frameRate
                                )
                            } else {
                                existing
                            }
                        }
                        if (changed) {
                            _vaultVideos.value = updatedVault
                        }
                    }
                }
            }
        }
    }

    private fun mergeScannedVideosPreservingUnchanged(
        previous: List<VideoItem>,
        scanned: List<VideoItem>
    ): List<VideoItem> {
        if (previous.isEmpty()) return scanned
        val previousByUri = HashMap<String, VideoItem>(previous.size)
        previous.forEach { item -> previousByUri[item.uri.toString()] = item }
        return scanned.map { fresh ->
            val existing = previousByUri[fresh.uri.toString()]
            if (existing != null && existing == fresh) existing else fresh
        }
    }

    private fun checkMediaStoreChangedAndSyncIfNeeded() {
        resumeSignatureCheckJob?.cancel()
        resumeSignatureCheckJob = viewModelScope.launch {
            val granted = checkVideoPermission(getApplication())
            _hasStoragePermission.value = granted
            if (!granted) return@launch
            val currentSig = scanner.queryMediaStoreSignature() ?: run {
                launchUnindexedSupplementScan(_normalVideosFlow.value)
                return@launch
            }
            val previousSig = lastKnownMediaStoreSignature
            if (previousSig != null && currentSig == previousSig) {
                launchUnindexedSupplementScan(_normalVideosFlow.value)
                return@launch
            }
            lastKnownMediaStoreSignature = currentSig
            syncLibraryDiffInBackground()
        }
    }

    private fun syncLibraryDiffInBackground() {
        viewModelScope.launch {
            val granted = checkVideoPermission(getApplication())
            _hasStoragePermission.value = granted
            if (!granted) return@launch
            val (scannedNormal, freshSig) = withContext(Dispatchers.IO) {
                val scanned = scanner.scanFullLibrary()
                val sig = scanner.queryMediaStoreSignature()
                scanned to sig
            }
            if (freshSig != null) {
                lastKnownMediaStoreSignature = freshSig
            }
            val merged = mergeScannedVideosPreservingUnchanged(_normalVideosFlow.value, scannedNormal)
            if (merged != _normalVideosFlow.value) {
                _normalVideosFlow.value = merged
                refreshVaultVideosList(merged)
            }
            launchUnindexedSupplementScan(merged)
        }
    }

    fun onMediaStoreChanged() {
        mediaStoreDebounceJob?.cancel()
        mediaStoreDebounceJob = viewModelScope.launch {
            val sinceSwipeMs = SystemClock.elapsedRealtime() - lastSwipeRemovalElapsedMs
            val waitMs = if (sinceSwipeMs in 0L..440L) (460L - sinceSwipeMs) else 400L
            delay(waitMs)
            val granted = checkVideoPermission(getApplication())
            _hasStoragePermission.value = granted
            if (!granted) return@launch
            val freshSig = scanner.queryMediaStoreSignature()
            val prevSig = lastKnownMediaStoreSignature
            if (freshSig != null && prevSig != null && freshSig == prevSig && _normalVideosFlow.value.isNotEmpty()) {
                return@launch
            }
            val scannedNormal = withContext(Dispatchers.IO) {
                scanner.scanFullLibrary()
            }
            if (freshSig != null) {
                lastKnownMediaStoreSignature = freshSig
            }
            val merged = mergeScannedVideosPreservingUnchanged(_normalVideosFlow.value, scannedNormal)
            if (merged != _normalVideosFlow.value) {
                _normalVideosFlow.value = merged
                refreshVaultVideosList(merged)
            }
            launchUnindexedSupplementScan(merged)
        }
    }

    private fun patchSavedMetadata(videos: List<VideoItem>, thresholdSec: Long): List<VideoItem> {
        val savedProgressMap = prefs.getAllSavedProgressMap()
        val customTitlesMap = prefs.getCustomVideoTitlesSnapshot()
        val hasCustomTitles = customTitlesMap.isNotEmpty()
        return videos.map { video ->
            val uriStr = video.uri.toString()
            val saved = savedProgressMap[uriStr]
            val customTitle = if (hasCustomTitles) {
                customTitlesMap[prefs.customTitleKeyFor(uriStr)] ?: video.title
            } else {
                video.title
            }
            if (saved != null) {
                video.copy(
                    title = customTitle,
                    lastPositionMs = saved.positionMs,
                    durationMs = if (saved.durationMs > 0L) saved.durationMs else video.durationMs,
                    watchCount = saved.watchCount,
                    lastPlayedTimestamp = saved.lastPlayedTimestamp,
                    explicitWatched = saved.explicitWatched,
                    newThresholdSeconds = thresholdSec
                )
            } else {
                video.copy(
                    title = customTitle,
                    lastPositionMs = 0L,
                    watchCount = 0,
                    lastPlayedTimestamp = 0L,
                    explicitWatched = null,
                    newThresholdSeconds = thresholdSec
                )
            }
        }
    }

    private fun refreshSavedMetadataOnItems() {
        val thresholdSec = _globalSettings.value.newTagPeriod.durationSeconds
        val updatedNormal = patchSavedMetadata(_normalVideosFlow.value, thresholdSec)
        val updatedHidden = patchSavedMetadata(_hiddenVideosFlow.value, thresholdSec)
        val updatedSuppReg = patchSavedMetadata(_supplementRegularVideosFlow.value, thresholdSec)
        val updatedSuppHid = patchSavedMetadata(_supplementHiddenVideosFlow.value, thresholdSec)
        _normalVideosFlow.value = updatedNormal
        _hiddenVideosFlow.value = updatedHidden
        _supplementRegularVideosFlow.value = updatedSuppReg
        _supplementHiddenVideosFlow.value = updatedSuppHid
        val mergedRaw = VideoLibraryScanner.mergeAndDeduplicateVideos(
            normalVideos = updatedNormal + updatedSuppReg,
            hiddenVideos = updatedHidden + updatedSuppHid,
            showHiddenFolders = _showHiddenFoldersFlow.value
        )
        applySortingAndGrouping(mergedRaw)
        _totalWatchedMinutes.value = (prefs.totalWatchedMs / 60_000L).toInt()
        _totalPlaysCount.value = prefs.totalPlaysCount
    }

    private suspend fun refreshSavedMetadataOnItemsAsync() {
        val thresholdSec = _globalSettings.value.newTagPeriod.durationSeconds
        val normalSnapshot = _normalVideosFlow.value
        val hiddenSnapshot = _hiddenVideosFlow.value
        val suppRegSnapshot = _supplementRegularVideosFlow.value
        val suppHidSnapshot = _supplementHiddenVideosFlow.value
        val (updatedNormal, updatedHidden, updatedSuppReg, updatedSuppHid) = withContext(Dispatchers.Default) {
            listOf(
                patchSavedMetadata(normalSnapshot, thresholdSec),
                patchSavedMetadata(hiddenSnapshot, thresholdSec),
                patchSavedMetadata(suppRegSnapshot, thresholdSec),
                patchSavedMetadata(suppHidSnapshot, thresholdSec)
            )
        }
        _normalVideosFlow.value = updatedNormal
        _hiddenVideosFlow.value = updatedHidden
        _supplementRegularVideosFlow.value = updatedSuppReg
        _supplementHiddenVideosFlow.value = updatedSuppHid
        val mergedRaw = withContext(Dispatchers.Default) {
            VideoLibraryScanner.mergeAndDeduplicateVideos(
                normalVideos = updatedNormal + updatedSuppReg,
                hiddenVideos = updatedHidden + updatedSuppHid,
                showHiddenFolders = _showHiddenFoldersFlow.value
            )
        }
        applySortingAndGrouping(mergedRaw)
        _totalWatchedMinutes.value = (prefs.totalWatchedMs / 60_000L).toInt()
        _totalPlaysCount.value = prefs.totalPlaysCount
    }

    private data class PublicLibrarySnapshot(
        val mergedRaw: List<VideoItem>,
        val allDiscoveredFolders: List<VideoFolder>,
        val sortedPublicVideos: List<VideoItem>,
        val sortedFolders: List<VideoFolder>,
        val byBucket: Map<String, List<VideoItem>>,
        val byParent: Map<String, List<VideoItem>>,
        val byName: Map<String, List<VideoItem>>,
        val lastPlayedVideo: VideoItem?
    )

    /**
     * Non-blocking instant (<50ms) Private Vault refresh:
     * Runs fast `File.listFiles()` + cached metadata lookup on Dispatchers.IO, emits immediately
     * without clearing existing items, and fills any missing durations in bounded parallel (3 workers).
     */
    private fun refreshVaultVideosList(rawVideos: List<VideoItem>) {
        val vaultSet = _lockedVaultUris.value
        val thresholdSec = _globalSettings.value.newTagPeriod.durationSeconds
        val sortField = _videoSortField.value
        val sortOrder = _videoSortOrder.value

        vaultRefreshJob?.cancel()
        vaultRefreshJob = viewModelScope.launch {
            val fastResult = scanner.scanVaultVideosFast(
                rawVideos = rawVideos,
                lockedVaultUris = vaultSet,
                newThresholdSec = thresholdSec
            )
            val sorted = withContext(Dispatchers.Default) {
                scanner.sortVideos(fastResult.videos, sortField, sortOrder)
                    .distinctBy { it.stableItemKey }
            }
            val merged = mergeScannedVideosPreservingUnchanged(_vaultVideos.value, sorted)
            if (merged != _vaultVideos.value) {
                _vaultVideos.value = merged
            }
            enrichVaultMetadataInBackground(merged, fastResult.headerLockedByUri)
        }
    }

    /**
     * Pure read-only computation of public Folders, All Videos, lookup maps, and Resume target.
     * Safe to run on Dispatchers.Default; NEVER mutates Private Vault state.
     */
    private fun computePublicLibrarySnapshot(rawVideos: List<VideoItem>): PublicLibrarySnapshot {
        val vaultSet = _lockedVaultUris.value
        val vaultEntries = prefs.getVaultMediaEntries()
        val vaultOriginalUris = vaultEntries.map { it.originalUriString }.toSet()
        val vaultOriginalPaths = vaultEntries.mapNotNull { it.originalPath.takeIf { p -> p.isNotBlank() } }.toSet()
        val settings = _globalSettings.value
        val folderSortField = _folderSortField.value
        val folderSortOrder = _folderSortOrder.value
        val videoSortField = _videoSortField.value
        val videoSortOrder = _videoSortOrder.value
        val hiddenBuckets = settings.hiddenFolderBucketIds
        val hiddenPathsNormalized = settings.hiddenFolderPaths
            .map { it.trim().trimEnd('/').lowercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .toSet()
        val thresholdSec = settings.newTagPeriod.durationSeconds
        val normalizedRaw = rawVideos.map {
            if (it.newThresholdSeconds == thresholdSec) it else it.copy(newThresholdSeconds = thresholdSec)
        }

        // Strictly exclude Private Vault items from all public library surfaces
        val nonVaultVideos = normalizedRaw.filterNot { video ->
            val u = video.uri.toString()
            u in vaultSet ||
                video.path in vaultSet ||
                u in vaultOriginalUris ||
                video.path in vaultOriginalPaths ||
                VideoLibraryScanner.hasVaultPathSegment(video.path) ||
                VideoLibraryScanner.hasVaultPathSegment(u)
        }
        val lastUri = prefs.lastPlayedUri
        val highlightLast = settings.highlightLastMediaInFolder
        val allGroupedFolders = scanner.groupIntoFolders(
            videos = nonVaultVideos,
            lastPlayedUri = if (highlightLast) lastUri else null
        ).filter { it.videos.isNotEmpty() }
        val sortedDiscoveredFolders = scanner.sortFolders(allGroupedFolders, folderSortField, folderSortOrder)

        val pinnedFolderIds = _pinnedFolders.value
        val pinnedVideoUris = _pinnedVideos.value
        val enabledExts = settings.enabledFileExtensions
        val disabledDefaultExts = if (enabledExts.isEmpty()) {
            emptySet()
        } else {
            NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS - enabledExts
        }
        val allowExtraSupplementExts = enabledExts.isNotEmpty() &&
            disabledDefaultExts.size < NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS.size
        val publicVideos = nonVaultVideos.filter { video ->
            val parentPath = video.path
                .takeIf { it.isNotBlank() }
                ?.substringBeforeLast('/', missingDelimiterValue = "")
                ?.trim()
                ?.trimEnd('/')
                ?.lowercase(Locale.US)
                ?.takeIf { it.isNotEmpty() }
            val folderHiddenByPath = parentPath != null && parentPath in hiddenPathsNormalized
            val folderAllowed = video.bucketId !in hiddenBuckets && !folderHiddenByPath
            val extAllowed = enabledExts.isEmpty() ||
                video.extension in enabledExts ||
                (allowExtraSupplementExts && video.extension in VideoLibraryScanner.EXTRA_SUPPLEMENT_VIDEO_EXTENSIONS)
            folderAllowed && extAllowed
        }
        val sortedPublic = if (pinnedVideoUris.isEmpty()) {
            scanner.sortVideos(publicVideos, videoSortField, videoSortOrder)
        } else {
            val (pinnedVids, unpinnedVids) = publicVideos.partition { it.uriString in pinnedVideoUris }
            scanner.sortVideos(pinnedVids, videoSortField, videoSortOrder) +
                scanner.sortVideos(unpinnedVids, videoSortField, videoSortOrder)
        }

        val previousFoldersByBucket = _folders.value.associateBy { it.bucketId }
        val publicFolders = scanner.groupIntoFolders(
            videos = sortedPublic,
            lastPlayedUri = if (highlightLast) lastUri else null
        ).filter { it.videos.isNotEmpty() }
        val orderedPublicFolders = if (pinnedFolderIds.isEmpty()) {
            scanner.sortFolders(publicFolders, folderSortField, folderSortOrder)
        } else {
            val (pinnedDirs, unpinnedDirs) = publicFolders.partition { it.bucketId in pinnedFolderIds }
            scanner.sortFolders(pinnedDirs, folderSortField, folderSortOrder) +
                scanner.sortFolders(unpinnedDirs, folderSortField, folderSortOrder)
        }
        val sortedFolders = orderedPublicFolders
            .map { folder ->
                previousFoldersByBucket[folder.bucketId]?.takeIf { it == folder } ?: folder
            }

        val byBucket = HashMap<String, List<VideoItem>>(sortedFolders.size)
        val byParent = HashMap<String, List<VideoItem>>(sortedFolders.size)
        val byName = HashMap<String, List<VideoItem>>(sortedFolders.size)
        sortedFolders.forEach { folder ->
            val folderVideos = folder.videos
            if (folder.bucketId.isNotBlank()) {
                byBucket[folder.bucketId] = folderVideos
            }
            val normalizedFolderPath = folder.path.trim().trimEnd('/').lowercase(Locale.US)
            if (normalizedFolderPath.isNotBlank()) {
                byParent[normalizedFolderPath] = folderVideos
            }
            val firstParent = folderVideos.firstOrNull()?.path
                ?.takeIf { it.isNotBlank() }
                ?.substringBeforeLast('/', missingDelimiterValue = "")
                ?.trim()
                ?.trimEnd('/')
                ?.lowercase(Locale.US)
            if (!firstParent.isNullOrBlank()) {
                byParent[firstParent] = folderVideos
            }
            val normalizedName = folder.name.trim().lowercase(Locale.US)
            if (normalizedName.isNotBlank() && !byName.containsKey(normalizedName)) {
                byName[normalizedName] = folderVideos
            }
        }

        val localPublicCandidates = sortedPublic.filter { video ->
            val u = video.uri.toString()
            !video.isSampleStream &&
                !u.startsWith("http://", ignoreCase = true) &&
                !u.startsWith("https://", ignoreCase = true) &&
                !VideoLibraryScanner.hasVaultPathSegment(u) &&
                u !in vaultSet &&
                u !in vaultOriginalUris
        }
        val preferredLocalUri = prefs.lastPublicLocalVideoUri ?: lastUri
        val foundLast = if (
            preferredLocalUri != null &&
            preferredLocalUri !in vaultSet &&
            preferredLocalUri !in vaultOriginalUris &&
            !preferredLocalUri.startsWith("http", ignoreCase = true) &&
            !VideoLibraryScanner.hasVaultPathSegment(preferredLocalUri)
        ) {
            localPublicCandidates.find { it.uri.toString() == preferredLocalUri }
                ?: localPublicCandidates.filter { it.lastPlayedTimestamp > 0L }.maxByOrNull { it.lastPlayedTimestamp }
        } else {
            localPublicCandidates.filter { it.lastPlayedTimestamp > 0L }.maxByOrNull { it.lastPlayedTimestamp }
        }
        val resolvedLastPlayed = foundLast ?: if (suppressUnwatchedResumeFallback) null else localPublicCandidates.firstOrNull()

        return PublicLibrarySnapshot(
            mergedRaw = normalizedRaw,
            allDiscoveredFolders = sortedDiscoveredFolders,
            sortedPublicVideos = sortedPublic,
            sortedFolders = sortedFolders,
            byBucket = byBucket,
            byParent = byParent,
            byName = byName,
            lastPlayedVideo = resolvedLastPlayed
        )
    }

    private fun commitPublicLibrarySnapshot(snapshot: PublicLibrarySnapshot) {
        if (_rawScannedVideos.value != snapshot.mergedRaw) {
            _rawScannedVideos.value = snapshot.mergedRaw
        }
        if (_allDiscoveredFolders.value != snapshot.allDiscoveredFolders) {
            _allDiscoveredFolders.value = snapshot.allDiscoveredFolders
        }
        if (_allVideos.value != snapshot.sortedPublicVideos) {
            _allVideos.value = snapshot.sortedPublicVideos
        }
        if (_folders.value != snapshot.sortedFolders) {
            _folders.value = snapshot.sortedFolders
        }
        if (_globalSettings.value.showSubtitleTag && snapshot.sortedPublicVideos.isNotEmpty()) {
            ensureFolderSidecarsIndexed(snapshot.sortedPublicVideos)
        }

        if (snapshot.sortedFolders.isNotEmpty() && !hasPrewarmedStartupFolders) {
            hasPrewarmedStartupFolders = true
            val previewVideos = snapshot.sortedFolders
                .take(16)
                .flatMap { it.videos.take(3) }
                .distinctBy { it.uri.toString() }
                .take(40)
            if (previewVideos.isNotEmpty()) {
                viewModelScope.launch(Dispatchers.IO) {
                    com.example.data.OnyxThumbnailLoader.prewarmVisibleFromDisk(
                        context = getApplication(),
                        items = previewVideos
                    )
                }
            }
        }

        folderVideosByBucketId = snapshot.byBucket
        folderVideosByParentPath = snapshot.byParent
        folderVideosByName = snapshot.byName

        if (_isPlayerFullScreenOpen.value && playerEngine.playlistQueue.value.size <= 1) {
            playerEngine.currentVideo.value?.let { activeVid ->
                val scoped = resolveScopedPlaylistForVideo(activeVid, _isPlayingFromVault.value)
                if (scoped.size > 1) {
                    playerEngine.updateScopedQueueIfNeeded(scoped)
                }
            }
        }

        _selectedFolder.value?.let { currentFolder ->
            val updatedFolder = snapshot.sortedFolders.find { it.bucketId == currentFolder.bucketId }
            emptyFolderExitJob?.cancel()
            emptyFolderExitJob = null
            if (updatedFolder != null && updatedFolder.videos.isNotEmpty()) {
                if (_selectedFolder.value != updatedFolder) {
                    _selectedFolder.value = updatedFolder
                }
            } else {
                _selectedFolder.value = null
            }
        }

        if (_lastPlayedVideo.value != snapshot.lastPlayedVideo) {
            _lastPlayedVideo.value = snapshot.lastPlayedVideo
        }
    }

    private fun applySortingAndGrouping(
        rawVideos: List<VideoItem>,
        deferEmptyFolderExit: Boolean = false
    ) {
        refreshVaultVideosList(rawVideos)
        commitPublicLibrarySnapshot(computePublicLibrarySnapshot(rawVideos))
    }

    fun applyViewSortConfig(
        newViewMode: ViewMode,
        newLayoutMode: LayoutMode,
        newSortField: SortField,
        newSortOrder: SortOrder,
        sortFoldersContext: Boolean = (newViewMode != ViewMode.FILES && _selectedFolder.value == null)
    ) {
        _viewMode.value = newViewMode
        _layoutMode.value = newLayoutMode
        prefs.viewMode = newViewMode
        prefs.layoutMode = newLayoutMode

        if (sortFoldersContext) {
            val folderSortChanged = _folderSortField.value != newSortField ||
                _folderSortOrder.value != newSortOrder
            prefs.folderSortField = newSortField
            prefs.folderSortOrder = newSortOrder
            _folderSortField.value = prefs.folderSortField
            _folderSortOrder.value = prefs.folderSortOrder
            if (folderSortChanged) {
                clearHomeFolderScrollAnchors()
            }
        } else {
            val videoSortChanged = _videoSortField.value != newSortField ||
                _videoSortOrder.value != newSortOrder
            prefs.videoSortField = newSortField
            prefs.videoSortOrder = newSortOrder
            _videoSortField.value = prefs.videoSortField
            _videoSortOrder.value = prefs.videoSortOrder
            if (videoSortChanged) {
                clearVideoScrollAnchors()
            }
        }

        if (newViewMode == ViewMode.FILES) {
            _selectedFolder.value = null
        }
        applySortingAndGrouping(_rawScannedVideos.value)
    }

    fun setFolderViewMode(mode: FolderViewMode) {
        _folderViewMode.value = mode
        prefs.folderViewMode = mode
    }

    fun updateFolderLayoutStyles(transform: (FolderLayoutStyles) -> FolderLayoutStyles) {
        val updated = transform(_folderLayoutStyles.value)
        _folderLayoutStyles.value = updated
        prefs.folderLayoutStyles = updated
    }

    fun isVaultContextOpen(): Boolean {
        return _activeSubScreen.value == LibrarySubScreen.PRIVATE_VAULT ||
            (_activeSubScreen.value == LibrarySubScreen.NONE && _activeTab.value == BottomTab.VAULT)
    }

    private fun defaultNonVaultTab(): BottomTab {
        val tabs = _globalSettings.value.bottomNavTabs
        return if (BottomTab.HOME in tabs) {
            BottomTab.HOME
        } else {
            tabs.firstOrNull { it != BottomTab.VAULT } ?: BottomTab.HOME
        }
    }

    fun openNavBarSizeMenu() {
        val current = _globalSettings.value
        _navBarSizePreview.value = NavBarSizePreviewState(
            isOpen = true,
            heightPercent = current.navBarHeightPercent.coerceIn(75, 130),
            maxWidthPercent = current.navBarMaxWidthPercent.coerceIn(65, 100),
            buttonSpacingDp = current.navBarButtonSpacingDp.coerceIn(0, 32)
        )
    }

    fun updateNavBarSizePreview(
        heightPercent: Int? = null,
        maxWidthPercent: Int? = null,
        buttonSpacingDp: Int? = null
    ) {
        val current = _navBarSizePreview.value
        if (!current.isOpen) return
        _navBarSizePreview.value = current.copy(
            heightPercent = (heightPercent ?: current.heightPercent).coerceIn(75, 130),
            maxWidthPercent = (maxWidthPercent ?: current.maxWidthPercent).coerceIn(65, 100),
            buttonSpacingDp = (buttonSpacingDp ?: current.buttonSpacingDp).coerceIn(0, 32)
        )
    }

    fun resetNavBarSizePreview() {
        if (!_navBarSizePreview.value.isOpen) return
        _navBarSizePreview.value = NavBarSizePreviewState(
            isOpen = true,
            heightPercent = 100,
            maxWidthPercent = 100,
            buttonSpacingDp = 8
        )
    }

    fun cancelNavBarSizeMenu() {
        if (_navBarSizePreview.value.isOpen) {
            _navBarSizePreview.value = NavBarSizePreviewState(isOpen = false)
        }
    }

    fun confirmNavBarSizeMenu() {
        val preview = _navBarSizePreview.value
        if (!preview.isOpen) return
        updateGlobalSettings { current ->
            current.copy(
                navBarHeightPercent = preview.heightPercent.coerceIn(75, 130),
                navBarMaxWidthPercent = preview.maxWidthPercent.coerceIn(65, 100),
                navBarButtonSpacingDp = preview.buttonSpacingDp.coerceIn(0, 32)
            )
        }
        _navBarSizePreview.value = NavBarSizePreviewState(isOpen = false)
    }

    fun selectTab(tab: BottomTab) {
        if (tab != BottomTab.SETTINGS) {
            cancelNavBarSizeMenu()
        }
        val shouldLockVault = isVaultContextOpen() && tab != BottomTab.VAULT
        if (tab == BottomTab.VAULT) {
            _isVaultPinConfigured.value = prefs.isVaultPinConfigured
        }
        if (shouldLockVault) {
            _snapVaultExitTransition.value = true
        }
        // Switch destination BEFORE locking Vault so exiting overlay never sees
        // isVaultUnlocked == false while Vault is still the active destination.
        // Point 6: Preserve remembered Home selectedFolder and Settings activeSettingsCategory across tab switches
        _activeTab.value = tab
        _activeSubScreen.value = LibrarySubScreen.NONE
        // Spec 7.3: Switching bottom tabs away from Private Vault locks the Vault immediately
        if (shouldLockVault) {
            clearVaultMediaIfLoaded()
            _isVaultUnlocked.value = false
            _isPlayingFromVault.value = false
        }
        clearMultiSelection()
    }

    /**
     * Point 6: Preserve tab navigation state when switching tabs, and return to root / scroll-to-top
     * when re-tapping the already-active bottom tab.
     */
    fun onBottomTabClicked(tab: BottomTab) {
        if (tab != _activeTab.value) {
            selectTab(tab)
            return
        }
        // Already on this tab: first close any full-screen overlay subScreen (e.g., Vault / Network Stream)
        if (_activeSubScreen.value != LibrarySubScreen.NONE) {
            openSubScreen(LibrarySubScreen.NONE)
            return
        }
        when (tab) {
            BottomTab.HOME -> {
                if (_selectedFolder.value != null) {
                    _selectedFolder.value = null
                    clearMultiSelection()
                } else {
                    bumpTabScrollToTop(BottomTab.HOME)
                }
            }
            BottomTab.SETTINGS -> {
                if (_activeSettingsCategory.value != SettingsCategory.ROOT) {
                    _activeSettingsCategory.value = SettingsCategory.ROOT
                } else {
                    bumpTabScrollToTop(BottomTab.SETTINGS)
                }
            }
            BottomTab.HISTORY -> bumpTabScrollToTop(BottomTab.HISTORY)
            BottomTab.SEARCH -> bumpTabScrollToTop(BottomTab.SEARCH)
            BottomTab.VAULT -> bumpTabScrollToTop(BottomTab.VAULT)
            BottomTab.PLAYLISTS -> bumpTabScrollToTop(BottomTab.PLAYLISTS)
            BottomTab.ALL_VIDEOS -> bumpTabScrollToTop(BottomTab.ALL_VIDEOS)
            BottomTab.FAVORITES -> bumpTabScrollToTop(BottomTab.FAVORITES)
        }
    }

    private fun bumpTabScrollToTop(tab: BottomTab) {
        _tabScrollToTopTick.value = tab to (_tabScrollToTopTick.value.second + 1)
    }

    /**
     * Point 1 & 6: Pops one level up in the Settings sub-page hierarchy:
     * GESTURE_SENSITIVITY -> PLAYER -> ROOT, NAVIGATION_BAR -> UI_THEMES -> ROOT. Returns true if consumed.
     */
    fun peekPreviousSettingsCategory(category: SettingsCategory = _activeSettingsCategory.value): SettingsCategory {
        return when (category) {
            SettingsCategory.GESTURE_SENSITIVITY -> SettingsCategory.PLAYER
            SettingsCategory.BACKGROUND_PIP -> backgroundPipSettingsParent
            SettingsCategory.NAVIGATION_BAR,
            SettingsCategory.VISUAL_STYLING,
            SettingsCategory.APP_FONT,
            SettingsCategory.PERFORMANCE_EFFECTS -> SettingsCategory.UI_THEMES
            SettingsCategory.SUBTITLE_FONT -> SettingsCategory.SUBTITLE
            SettingsCategory.ROOT -> SettingsCategory.ROOT
            else -> SettingsCategory.ROOT
        }
    }

    fun navigateBackSettingsCategory(): Boolean {
        cancelNavBarSizeMenu()
        return when (_activeSettingsCategory.value) {
            SettingsCategory.GESTURE_SENSITIVITY -> {
                _activeSettingsCategory.value = SettingsCategory.PLAYER
                true
            }
            SettingsCategory.BACKGROUND_PIP -> {
                _activeSettingsCategory.value = backgroundPipSettingsParent
                true
            }
            SettingsCategory.NAVIGATION_BAR,
            SettingsCategory.VISUAL_STYLING,
            SettingsCategory.APP_FONT,
            SettingsCategory.PERFORMANCE_EFFECTS -> {
                _activeSettingsCategory.value = SettingsCategory.UI_THEMES
                true
            }
            SettingsCategory.SUBTITLE_FONT -> {
                _activeSettingsCategory.value = SettingsCategory.SUBTITLE
                true
            }
            SettingsCategory.ROOT -> false
            else -> {
                _activeSettingsCategory.value = SettingsCategory.ROOT
                true
            }
        }
    }

    private fun clearVaultMediaIfLoaded() {
        val activeUri = playerEngine.currentVideo.value?.uri?.toString().orEmpty()
        if (OnyxVaultHeaderLock.isVaultPath(activeUri) || activeUri in _lockedVaultUris.value) {
            playerEngine.stopAndClearCurrentVideo()
        }
    }

    fun openSubScreen(subScreen: LibrarySubScreen) {
        if (subScreen != LibrarySubScreen.SETTINGS_SUITE) {
            cancelNavBarSizeMenu()
        }
        val shouldLockVault = isVaultContextOpen() && subScreen != LibrarySubScreen.PRIVATE_VAULT
        if (subScreen == LibrarySubScreen.PRIVATE_VAULT) {
            _isVaultPinConfigured.value = prefs.isVaultPinConfigured
        }
        if (shouldLockVault) {
            _snapVaultExitTransition.value = true
        }
        // Switch destination BEFORE locking Vault so exiting overlay never flashes PIN/biometric prompt.
        _activeSubScreen.value = subScreen
        // Spec 7.3: Exiting Private Vault to any other subScreen locks the Vault immediately
        if (shouldLockVault) {
            clearVaultMediaIfLoaded()
            _isVaultUnlocked.value = false
            _isPlayingFromVault.value = false
        }
    }

    fun onExitVaultScreen() {
        _snapVaultExitTransition.value = true
        clearVaultMediaIfLoaded()
        com.example.data.OnyxThumbnailLoader.clearVaultMemoryCache()
        _activeSubScreen.value = LibrarySubScreen.NONE
        if (_activeTab.value == BottomTab.VAULT) {
            _activeTab.value = defaultNonVaultTab()
        }
        _isVaultUnlocked.value = false
        _isPlayingFromVault.value = false
    }

    /**
     * Point 3: Vault Security Fix — Pressing Back on PIN Screen After 5s Timeout Must Go to Home:
     * Immediately stops and clears any Vault video in ExoPlayer, keeps `isVaultUnlocked = false`,
     * closes the Vault subscreen and player, clears folder selection, and navigates directly to safe root tab.
     */
    fun exitVaultPinLockToHome() {
        if (_isPlayingFromVault.value) {
            playerEngine.stopAndClearCurrentVideo()
            _isPlayingFromVault.value = false
            _isPlayerFullScreenOpen.value = false
        } else {
            val activeUri = playerEngine.currentVideo.value?.uri?.toString().orEmpty()
            if (OnyxVaultHeaderLock.isVaultPath(activeUri) || activeUri in _lockedVaultUris.value) {
                playerEngine.stopAndClearCurrentVideo()
                _isPlayerFullScreenOpen.value = false
            }
        }
        _snapVaultExitTransition.value = true
        com.example.data.OnyxThumbnailLoader.clearVaultMemoryCache()
        _activeSubScreen.value = LibrarySubScreen.NONE
        _selectedFolder.value = null
        _activeTab.value = defaultNonVaultTab()
        _isVaultUnlocked.value = false
        prefs.clearActivePlayerSession()
    }

    fun onAppBackgroundedOrStopped() {
        unregisterMediaStoreObserver()
        val isVaultScreenOpen = isVaultContextOpen()
        if (isVaultScreenOpen || _isPlayingFromVault.value) {
            vaultBackgroundedAtMs = android.os.SystemClock.elapsedRealtime()
            dismissCustomResizablePopup(restoreToFullscreen = false, pauseIfConfigured = false)
            playerEngine.pause()
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
        } else {
            _isVaultUnlocked.value = false
            val allowBgAudio = _globalSettings.value.backgroundPipBehavior ==
                com.example.model.BackgroundPipBehavior.BACKGROUND_AUDIO
            // Release warm-standby decoder only when the user actually backgrounds/leaves Onyx
            // and neither Background Play, Music Mode, System PiP, Custom Popup, nor Auto BG Audio is active.
            if (!_isBackgroundPlayEnabled.value &&
                !allowBgAudio &&
                !playerEngine.isMusicOnlyMode.value &&
                !_isInAppPipActive.value &&
                !_isSystemPipMode.value &&
                !com.example.player.OnyxPipSessionHolder.isPipSessionActive &&
                !_isCustomPopupActive.value &&
                !com.example.player.OnyxFloatingPopupManager.isShowing &&
                !_isPlayerFullScreenOpen.value
            ) {
                playerEngine.stopAndClearAfterExit()
            }
        }
    }

    fun onAppForegrounded() {
        registerMediaStoreObserver()
        val isVaultScreenOpen = isVaultContextOpen()
        if ((isVaultScreenOpen || _isPlayingFromVault.value) && vaultBackgroundedAtMs > 0L) {
            val elapsedMs = android.os.SystemClock.elapsedRealtime() - vaultBackgroundedAtMs
            vaultBackgroundedAtMs = 0L
            if (elapsedMs > 5000L) {
                _isVaultUnlocked.value = false
                playerEngine.pause()
            } else {
                // Keep _isVaultUnlocked.value = true so quick app switches under 5 seconds don't force re-entering PIN
            }
        }
        if (!_isBackgroundPlayEnabled.value &&
            !playerEngine.isMusicOnlyMode.value &&
            !_isCustomPopupActive.value &&
            !com.example.player.OnyxFloatingPopupManager.isShowing
        ) {
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
        }
    }

    @Volatile
    private var lastTrackedPlayerPositionMs: Long = 0L

    /**
     * Persist watch progress & lastPlayedVideo continuously on ON_PAUSE / ON_STOP
     * so History, Floating Resume FAB, and Recents savedInstanceState always hold the exact timestamp.
     */
    fun persistActivePlayerSessionOnBackground(exactPosMs: Long) {
        if (!_isPlayerFullScreenOpen.value) return
        val activeVid = playerEngine.currentVideo.value ?: return
        val safePos = exactPosMs.coerceAtLeast(0L)
        val exo = playerEngine.exoPlayerFlow.value
        val dur = (exo?.duration?.takeIf { it > 0L } ?: playerEngine.durationMs.value)
            .coerceAtLeast(activeVid.durationMs)

        if (activeVid.isExternalIntent || _isExternalIntentSession.value) {
            // Persist matched internal progress + 50-entry external fallback ONLY; never pollute Home/Resume FAB.
            playerEngine.persistProgressSnapshot(activeVid, safePos, dur)
            return
        }

        lastTrackedPlayerPositionMs = safePos
        playerEngine.persistProgressSnapshot(activeVid, safePos, dur)

        val uriStr = activeVid.uri.toString()
        val isVaultVideo = _isPlayingFromVault.value ||
            OnyxVaultHeaderLock.isVaultPath(uriStr) ||
            uriStr in _lockedVaultUris.value
        if (!isVaultVideo) {
            val isLocalPublic = !activeVid.isSampleStream &&
                !uriStr.startsWith("http://", ignoreCase = true) &&
                !uriStr.startsWith("https://", ignoreCase = true) &&
                activeVid.bucketId != "network_stream_transient"
            if (isLocalPublic) {
                suppressUnwatchedResumeFallback = false
                prefs.lastPublicLocalVideoUri = uriStr
                prefs.lastPlayedUri = uriStr
                _lastPlayedVideo.value = activeVid.copy(
                    lastPositionMs = safePos,
                    durationMs = if (dur > 0L) dur else activeVid.durationMs,
                    lastPlayedTimestamp = System.currentTimeMillis()
                )
            }
        }
    }

    fun getLiveExactPlayerPositionMs(): Long {
        val exoPos = playerEngine.exoPlayerFlow.value?.currentPosition?.takeIf { it > 0L }
        return (exoPos ?: lastTrackedPlayerPositionMs.takeIf { it > 0L } ?: playerEngine.currentPositionMs.value)
            .coerceAtLeast(0L)
    }

    fun getPendingActivePlayerSession(): ActivePlayerSessionSnapshot? {
        return prefs.getActivePlayerSession()
    }

    fun getRestorableActivePositionMs(video: VideoItem?, fallbackClockPosMs: Long): Long {
        val savedProgress = video?.let { prefs.getVideoProgress(it.uri.toString())?.positionMs } ?: 0L
        return maxOf(fallbackClockPosMs, lastTrackedPlayerPositionMs, savedProgress, 0L)
    }

    /**
     * Point 5: Restore the previously open fullscreen player strictly from Android's Recents savedInstanceState
     * in PAUSED exact-frame mode. Verifies URI readability; falls back cleanly to Home if unreadable.
     */
    fun restoreActivePlayerFromInstanceState(
        uriString: String,
        title: String,
        positionMs: Long
    ): Boolean {
        if (uriString.isBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        if (!isVideoUriReadable(uri)) return false
        if (OnyxVaultHeaderLock.isVaultPath(uriString) || uriString in _lockedVaultUris.value) return false

        val savedProgress = prefs.getVideoProgress(uriString)
        val exactPosMs = when {
            positionMs > 0L -> positionMs
            savedProgress != null && savedProgress.positionMs > 0L -> savedProgress.positionMs
            else -> 0L
        }
        lastTrackedPlayerPositionMs = exactPosMs

        val existing = _allVideos.value.find { it.uri.toString() == uriString }
        val isHttpStream = uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true)
        val reconstructedVideo = existing?.copy(
            lastPositionMs = exactPosMs,
            durationMs = maxOf(existing.durationMs, savedProgress?.durationMs ?: 0L)
        ) ?: VideoItem(
            id = uriString.hashCode().toLong(),
            uri = uri,
            title = title.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "Video" },
            displayName = title.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "Video" },
            durationMs = savedProgress?.durationMs ?: 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            dateModifiedSec = System.currentTimeMillis() / 1000L,
            width = 1920,
            height = 1080,
            frameRate = 60f,
            bucketId = if (isHttpStream) "network_stream_transient" else "restored_session",
            bucketName = if (isHttpStream) "Network Stream" else "Videos",
            path = if (uri.scheme == "file") uri.path.orEmpty() else "",
            lastPositionMs = exactPosMs,
            isSampleStream = isHttpStream
        )

        _playbackSessionId.value = _playbackSessionId.value + 1
        _activeLaunchId.value = System.nanoTime()
        _isPlayingFromVault.value = false
        _isInAppPipActive.value = false
        applyViewModelRememberedStatesForSession()
        _currentVideoBookmarks.value = prefs.getBookmarks(uriString)
        playerEngine.setMusicOnlyMode(false)
        val scopedQueue = resolveScopedPlaylistForVideo(reconstructedVideo, isFromVault = false)
        playerEngine.preparePausedAtExactFrame(
            video = reconstructedVideo,
            exactPosMs = exactPosMs,
            queue = scopedQueue
        )
        _isPlayerFullScreenOpen.value = true
        return true
    }

    /**
     * Non-blocking process-death restore: mounts the player UI immediately on Frame 1 (so Android 12+
     * dismisses the OS Starting Window without delay), verifies URI readability strictly on Dispatchers.IO,
     * and either prepares paused at exact saved position or cleanly closes back to Home if the URI expired.
     */
    fun restoreActivePlayerFromInstanceStateAsync(
        uriString: String,
        title: String,
        positionMs: Long,
        onUnreadable: () -> Unit = {}
    ): Boolean {
        if (uriString.isBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        if (OnyxVaultHeaderLock.isVaultPath(uriString) || uriString in _lockedVaultUris.value) return false

        val savedProgress = prefs.getVideoProgress(uriString)
        val exactPosMs = when {
            positionMs > 0L -> positionMs
            savedProgress != null && savedProgress.positionMs > 0L -> savedProgress.positionMs
            else -> 0L
        }
        lastTrackedPlayerPositionMs = exactPosMs
        val restoreSessionToken = _playbackSessionId.value + 1
        _playbackSessionId.value = restoreSessionToken
        _activeLaunchId.value = System.nanoTime()
        _isPlayingFromVault.value = false
        _isInAppPipActive.value = false
        applyViewModelRememberedStatesForSession()
        _currentVideoBookmarks.value = prefs.getBookmarks(uriString)
        playerEngine.setMusicOnlyMode(false)
        _isPlayerFullScreenOpen.value = true

        viewModelScope.launch {
            val readable = withContext(Dispatchers.IO) {
                isVideoUriReadable(uri)
            }
            if (_playbackSessionId.value != restoreSessionToken || !_isPlayerFullScreenOpen.value) {
                return@launch
            }
            if (!readable) {
                prefs.clearActivePlayerSession()
                closeFullScreenPlayer()
                onUnreadable()
                return@launch
            }
            val existing = _allVideos.value.find { it.uri.toString() == uriString }
            val isHttpStream = uriString.startsWith("http://", ignoreCase = true) ||
                uriString.startsWith("https://", ignoreCase = true)
            val reconstructedVideo = existing?.copy(
                lastPositionMs = exactPosMs,
                durationMs = maxOf(existing.durationMs, savedProgress?.durationMs ?: 0L)
            ) ?: VideoItem(
                id = uriString.hashCode().toLong(),
                uri = uri,
                title = title.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "Video" },
                displayName = title.ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "Video" },
                durationMs = savedProgress?.durationMs ?: 0L,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                dateModifiedSec = System.currentTimeMillis() / 1000L,
                width = 1920,
                height = 1080,
                frameRate = 60f,
                bucketId = if (isHttpStream) "network_stream_transient" else "restored_session",
                bucketName = if (isHttpStream) "Network Stream" else "Videos",
                path = if (uri.scheme == "file") uri.path.orEmpty() else "",
                lastPositionMs = exactPosMs,
                isSampleStream = isHttpStream
            )
            val scopedQueue = resolveScopedPlaylistForVideo(reconstructedVideo, isFromVault = false)
            playerEngine.preparePausedAtExactFrame(
                video = reconstructedVideo,
                exactPosMs = exactPosMs,
                queue = scopedQueue
            )
        }
        return true
    }

    /**
     * Resolves a readable matched internal MediaStore URI when an external File Manager content:// URI
     * loses its temporary FLAG_GRANT_READ_URI_PERMISSION grant across process death.
     */
    fun findReadableMatchedInternalUri(
        originalUri: Uri,
        displayName: String,
        sizeBytes: Long,
        savedMatchedInternalUriString: String?
    ): Uri? {
        val candidates = buildList {
            if (!savedMatchedInternalUriString.isNullOrBlank()) {
                add(savedMatchedInternalUriString)
            }
            val crossMatch = resolveCrossUriResumeMatch(
                uri = originalUri,
                displayName = displayName,
                sizeBytes = sizeBytes
            )
            if (!crossMatch.matchedInternalUriString.isNullOrBlank()) {
                add(crossMatch.matchedInternalUriString)
            }
        }.distinct()

        for (candidateStr in candidates) {
            val candidateUri = runCatching { Uri.parse(candidateStr) }.getOrNull() ?: continue
            if (candidateUri == originalUri) continue
            if (isVideoUriReadable(candidateUri)) {
                return candidateUri
            }
        }
        return null
    }

    /**
     * Kept for backward compatibility; delegates to [restoreActivePlayerFromInstanceState].
     */
    fun restoreActivePlayerSessionPaused(): Boolean {
        val session = prefs.getActivePlayerSession() ?: return false
        val restored = restoreActivePlayerFromInstanceState(
            uriString = session.uriString,
            title = session.title,
            positionMs = session.positionMs
        )
        if (!restored) {
            prefs.clearActivePlayerSession()
        }
        return restored
    }

    private fun isVideoUriReadable(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") return true
        if (scheme == "file") {
            val path = uri.path ?: return false
            return File(path).exists() && File(path).canRead()
        }
        return try {
            getApplication<Application>().contentResolver
                .openAssetFileDescriptor(uri, "r")
                ?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun openSettingsCategory(category: SettingsCategory) {
        if (category != SettingsCategory.NAVIGATION_BAR) {
            cancelNavBarSizeMenu()
        }
        if (category == SettingsCategory.BACKGROUND_PIP) {
            backgroundPipSettingsParent = if (_activeSettingsCategory.value == SettingsCategory.PLAYER) {
                SettingsCategory.PLAYER
            } else {
                SettingsCategory.ROOT
            }
        }
        _activeSettingsCategory.value = category
        val hasSettingsTab = BottomTab.SETTINGS in _globalSettings.value.bottomNavTabs
        if (hasSettingsTab) {
            if (_activeSubScreen.value == LibrarySubScreen.SETTINGS_SUITE) {
                // Keep staying inside standalone Settings Suite without jarring screen swap mid-edit
                return
            }
            if (_activeTab.value != BottomTab.SETTINGS) {
                val shouldLockVault = isVaultContextOpen()
                if (shouldLockVault) {
                    _snapVaultExitTransition.value = true
                }
                _activeTab.value = BottomTab.SETTINGS
                _activeSubScreen.value = LibrarySubScreen.NONE
                if (shouldLockVault) {
                    clearVaultMediaIfLoaded()
                    _isVaultUnlocked.value = false
                    _isPlayingFromVault.value = false
                }
            }
        } else {
            if (_activeSubScreen.value != LibrarySubScreen.SETTINGS_SUITE) {
                openSubScreen(LibrarySubScreen.SETTINGS_SUITE)
            }
        }
    }

    fun selectQuickFilter(filter: QuickFilter) {
        _quickFilter.value = filter
        when (filter) {
            QuickFilter.ALL_FOLDERS -> {
                _viewMode.value = ViewMode.ALL_FOLDERS
                _selectedFolder.value = null
                openSubScreen(LibrarySubScreen.NONE)
            }
            QuickFilter.ALL_VIDEOS -> {
                _viewMode.value = ViewMode.FILES
                _selectedFolder.value = null
                openSubScreen(LibrarySubScreen.NONE)
            }
            QuickFilter.RECENT_NEW -> {
                _selectedFolder.value = null
                openSubScreen(LibrarySubScreen.NONE)
            }
            QuickFilter.VIDEO_PLAYLISTS -> {
                openSubScreen(LibrarySubScreen.NONE)
            }
            QuickFilter.PRIVACY_VAULT -> {
                openSubScreen(LibrarySubScreen.PRIVATE_VAULT)
            }
            QuickFilter.MUSIC_MODE -> {
                openSubScreen(LibrarySubScreen.MUSIC_MODE_QUEUE)
            }
            QuickFilter.WATCH_HISTORY -> {
                selectTab(BottomTab.HISTORY)
            }
            QuickFilter.URL_STREAM -> {
                openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB)
            }
        }
    }

    fun openFolder(folder: VideoFolder?) {
        emptyFolderExitJob?.cancel()
        emptyFolderExitJob = null
        folderPrewarmJob?.cancel()
        if (folder != null && folder.videos.isNotEmpty() && !isVaultContextOpen()) {
            if (_globalSettings.value.showSubtitleTag) {
                ensureFolderSidecarsIndexed(folder.videos)
            }
            val snapshot = folder.videos.take(12)
            folderPrewarmJob = viewModelScope.launch(Dispatchers.IO) {
                com.example.data.OnyxThumbnailLoader.prewarmFromDiskToRam(
                    context = getApplication(),
                    videos = snapshot
                )
            }
        } else {
            folderPrewarmJob = null
        }
        _selectedFolder.value = folder
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchResolutionFilter(filter: String?) {
        _searchResolutionFilter.value = if (_searchResolutionFilter.value == filter) null else filter
    }

    fun setSearchQuickFilter(pill: SearchQuickFilterPill?) {
        _searchQuickFilter.value = if (_searchQuickFilter.value == pill) null else pill
    }

    private fun isVaultMediaItem(video: VideoItem): Boolean {
        val rawUriStr = video.uri.toString()
        return OnyxVaultHeaderLock.isVaultPath(rawUriStr) ||
            OnyxVaultHeaderLock.isVaultPath(video.path) ||
            rawUriStr in _lockedVaultUris.value
    }

    private fun isVaultVideoItem(video: VideoItem): Boolean {
        return isVaultContextOpen() || isVaultMediaItem(video)
    }

    /**
     * Point 2A & 2B: O(1) strictly folder-scoped / vault-isolated playlist resolver.
     * Uses pre-computed in-memory folder maps — zero MediaStore or disk I/O on click.
     */
    fun resolveScopedPlaylistForVideo(
        video: VideoItem,
        isFromVault: Boolean = isVaultVideoItem(video)
    ): List<VideoItem> {
        if (video.isExternalIntent) {
            return listOf(video)
        }
        if (isFromVault) {
            val vaultList = _vaultVideos.value
            return when {
                vaultList.isEmpty() -> listOf(video)
                vaultList.any { it.uri == video.uri } -> vaultList
                else -> listOf(video) + vaultList
            }
        }

        val uriStr = video.uri.toString()
        val isNetworkStream = video.isSampleStream ||
            uriStr.startsWith("http://", ignoreCase = true) ||
            uriStr.startsWith("https://", ignoreCase = true) ||
            video.bucketId == "network_stream_transient"
        if (isNetworkStream) {
            return listOf(video)
        }

        fun ensurePublicOnly(list: List<VideoItem>): List<VideoItem> {
            val filtered = list.filterNot { isVaultMediaItem(it) }
            return when {
                filtered.isEmpty() -> listOf(video)
                filtered.any { it.uri == video.uri } -> filtered
                else -> listOf(video) + filtered
            }
        }

        // Lookup 1: Pre-indexed by bucketId
        val byBucket = video.bucketId
            .takeIf { it.isNotBlank() && it != "restored_session" }
            ?.let { folderVideosByBucketId[it] }
        if (!byBucket.isNullOrEmpty()) {
            return ensurePublicOnly(byBucket)
        }

        // Lookup 2: Pre-indexed by normalized parent directory path
        val normalizedParent = video.path
            .takeIf { it.isNotBlank() }
            ?.let { File(it).parent?.trim()?.trimEnd('/')?.lowercase(Locale.US) }
        val byParent = normalizedParent?.let { folderVideosByParentPath[it] }
        if (!byParent.isNullOrEmpty()) {
            return ensurePublicOnly(byParent)
        }

        // Lookup 3: Pre-indexed by folder display name
        val normalizedName = video.bucketName.trim().lowercase(Locale.US)
        val byName = normalizedName
            .takeIf { it.isNotBlank() && it != "restored" }
            ?.let { folderVideosByName[it] }
        if (!byName.isNullOrEmpty()) {
            return ensurePublicOnly(byName)
        }

        // Fallback: Check in-memory _allVideos for matching video to discover its bucketId
        val matchedLibraryItem = _allVideos.value.firstOrNull { it.uri == video.uri }
        if (matchedLibraryItem != null) {
            val matchedByBucket = folderVideosByBucketId[matchedLibraryItem.bucketId]
            if (!matchedByBucket.isNullOrEmpty()) {
                return ensurePublicOnly(matchedByBucket)
            }
        }

        return listOf(video)
    }

    fun openVideoInPlayer(
        video: VideoItem,
        queue: List<VideoItem> = _allVideos.value,
        overrideDecoder: DecoderMode? = null,
        startFromBeginning: Boolean = false,
        musicOnly: Boolean = false,
        streamQuality: StreamQualityOption? = null,
        preserveExplicitQueue: Boolean = false,
        isFileVerified: Boolean = false
    ) {
        launchVideo(
            video = video,
            queue = queue,
            overrideDecoder = overrideDecoder,
            startFromBeginning = startFromBeginning,
            musicOnly = musicOnly,
            streamQuality = streamQuality,
            preserveExplicitQueue = preserveExplicitQueue,
            isFileVerified = isFileVerified
        )
    }

    /**
     * Point 4 & Point 2A: Unified playback launcher used by folder video cards, watch history, search,
     * Vault, and the Floating Resume Play Button so ExoPlayer is always prepared with a valid MediaItem,
     * strictly folder-scoped (or vault-isolated) queue, and Remember State settings.
     */
    fun launchVideo(
        video: VideoItem,
        queue: List<VideoItem> = _allVideos.value,
        overrideDecoder: DecoderMode? = null,
        startFromBeginning: Boolean = false,
        musicOnly: Boolean = false,
        streamQuality: StreamQualityOption? = null,
        preserveExplicitQueue: Boolean = false,
        isFileVerified: Boolean = false,
        prepareImmediately: Boolean = false
    ) {
        val rawUriStr = video.uri.toString()
        // Spec 1A: NEVER pass a YouTube, Instagram, or webpage HTML URL directly to MediaItem.fromUri()
        if (streamQuality == null &&
            (rawUriStr.startsWith("http://", ignoreCase = true) || rawUriStr.startsWith("https://", ignoreCase = true)) &&
            !NetworkStreamResolver.isDirectPlayableMediaUrl(rawUriStr)
        ) {
            addAndPlayStreamUrl(
                url = rawUriStr,
                customTitle = video.title,
                overrideDecoder = overrideDecoder
            )
            return
        }

        // Cancel any pending deferred exit teardown immediately so warm ExoPlayer can be reused
        deferredWarmStandbyTeardownJob?.cancel()
        deferredWarmStandbyTeardownJob = null

        // Bump session ID & monotonic launchId immediately so any in-flight teardown is cancelled
        val launchSessionId = _playbackSessionId.value + 1
        _playbackSessionId.value = launchSessionId
        _activeLaunchId.value = System.nanoTime()
        _isExternalIntentSession.value = video.isExternalIntent

        // Spec 7.3: Track if user started playing a video from inside the Private Vault
        val isFromVault = !video.isExternalIntent && isVaultVideoItem(video)

        // If a dedicated System PiP window is active, cleanly close it before switching or restoring.
        if (com.example.player.OnyxPipSessionHolder.isPipSessionActive || _isSystemPipMode.value) {
            val isSameLivePipVideo = !isFromVault &&
                !startFromBeginning &&
                overrideDecoder == null &&
                streamQuality == null &&
                !musicOnly &&
                playerEngine.currentVideo.value?.uri == video.uri &&
                playerEngine.exoPlayerFlow.value != null
            closeDedicatedSystemPipIfActive(pausePlayback = false)
            if (isSameLivePipVideo) {
                _isPlayingFromVault.value = false
                _isInAppPipActive.value = false
                playerEngine.triggerSmoothSwitchAudioFade()
                _isPlayerFullScreenOpen.value = true
                return
            }
        }

        _isPlayingFromVault.value = isFromVault

        // Point 2A: Strictly scope active queue to External Intent (single item), Vault (if Vault),
        // explicit filtered queue (e.g. Search results / Playlists), or current video's folder
        val scopedQueue = when {
            video.isExternalIntent -> listOf(video)
            isFromVault -> {
                if (preserveExplicitQueue && queue.isNotEmpty()) {
                    val vaultOnly = queue.filter { isVaultMediaItem(it) }
                    when {
                        vaultOnly.isEmpty() -> listOf(video)
                        vaultOnly.any { it.uri == video.uri } -> vaultOnly
                        else -> listOf(video) + vaultOnly
                    }
                } else {
                    resolveScopedPlaylistForVideo(video = video, isFromVault = true)
                }
            }
            preserveExplicitQueue && queue.isNotEmpty() -> {
                val publicOnly = queue.filterNot { isVaultMediaItem(it) }
                when {
                    publicOnly.isEmpty() -> listOf(video)
                    publicOnly.any { it.uri == video.uri } -> publicOnly
                    else -> listOf(video) + publicOnly
                }
            }
            else -> resolveScopedPlaylistForVideo(video = video, isFromVault = false)
        }

        // Point 1: Apply ViewModel-owned Remember State toggles on fresh launch
        val wasPlayerClosed = !_isPlayerFullScreenOpen.value
        if (wasPlayerClosed) {
            applyViewModelRememberedStatesForSession()
        }
        if (isFromVault) {
            _isBackgroundPlayEnabled.value = false
            OnyxMediaSessionBridge.setBackgroundPlayEnabled(false)
        }

        val effectiveStartFromBeginning = startFromBeginning ||
            com.example.model.shouldStartRewatchFromBeginning(video)

        // Point 5: Update lastPublicLocalVideoUri & _lastPlayedVideo ONLY when playing a public local video (never external intent)
        val isNetworkStream = video.isSampleStream ||
            streamQuality != null ||
            rawUriStr.startsWith("http://", ignoreCase = true) ||
            rawUriStr.startsWith("https://", ignoreCase = true) ||
            video.bucketId == "network_stream_transient"
        if (!video.isExternalIntent && !isFromVault && !isNetworkStream) {
            if (isFileVerified || video.path.isBlank()) {
                suppressUnwatchedResumeFallback = false
                prefs.lastPublicLocalVideoUri = rawUriStr
                prefs.lastPlayedUri = rawUriStr
                _lastPlayedVideo.value = video
                recordContextLastPlayedForVideo(video)
            } else {
                val pathToVerify = video.path
                viewModelScope.launch {
                    val exists = withContext(Dispatchers.IO) {
                        runCatching { File(pathToVerify).exists() }.getOrDefault(false)
                    }
                    if (exists && _playbackSessionId.value == launchSessionId) {
                        suppressUnwatchedResumeFallback = false
                        prefs.lastPublicLocalVideoUri = rawUriStr
                        prefs.lastPlayedUri = rawUriStr
                        _lastPlayedVideo.value = video
                        recordContextLastPlayedForVideo(video)
                    }
                }
            }
        }

        if (!isNetworkStream) {
            playerEngine.setFallbackStreamQualities(emptyList())
        }

        playerEngine.setMusicOnlyMode(musicOnly)

        // Point 3A: Instant <100ms Warm-Standby Resume if the exact same video is already loaded & paused in ExoPlayer
        val canWarmResume = !effectiveStartFromBeginning &&
            overrideDecoder == null &&
            streamQuality == null &&
            !musicOnly &&
            playerEngine.isWarmReadyFor(video.uri)

        val resumedWarm = if (canWarmResume) {
            playerEngine.resumeFromWarmStandby(scopedQueue)
        } else {
            false
        }

        _currentVideoBookmarks.value = prefs.getBookmarks(video.uri.toString())
        _isInAppPipActive.value = false
        if (musicOnly && !isFromVault) {
            if (!resumedWarm) {
                playerEngine.loadAndPlayVideo(
                    video = video,
                    queue = scopedQueue,
                    overrideDecoder = overrideDecoder,
                    startFromBeginning = effectiveStartFromBeginning,
                    streamQuality = streamQuality,
                    isNewPlayerSession = wasPlayerClosed
                )
            }
            _isBackgroundPlayEnabled.value = true
            OnyxMediaSessionBridge.setBackgroundPlayEnabled(true)
            OnyxMediaSessionBridge.ensureServiceConnected(getApplication())
            if (_globalSettings.value.rememberState.backgroundPlay) {
                prefs.backgroundPlayEnabled = true
            }
            playerEngine.showGlassToast(localizedString(R.string.toast_bg_music_mode_playing, video.title))
        } else {
            com.example.player.resolvePreferredPlayerOrientation(
                defaultOrientation = _globalSettings.value.defaultOrientation,
                width = video.width,
                height = video.height
            )?.let { targetOrientation ->
                onRequestPreOrientation?.invoke(targetOrientation)
            }
            if (!resumedWarm && wasPlayerClosed && !prepareImmediately) {
                // Stage playback metadata and flip _isPlayerFullScreenOpen immediately so Frame 0
                // of the enter transition starts at 120Hz/144Hz before ExoPlayer.prepare() runs.
                playerEngine.stageVideoForStartedPrepare(
                    video = video,
                    queue = scopedQueue,
                    overrideDecoder = overrideDecoder,
                    startFromBeginning = effectiveStartFromBeginning,
                    streamQuality = streamQuality,
                    isNewPlayerSession = true
                )
            } else if (!resumedWarm) {
                playerEngine.loadAndPlayVideo(
                    video = video,
                    queue = scopedQueue,
                    overrideDecoder = overrideDecoder,
                    startFromBeginning = effectiveStartFromBeginning,
                    streamQuality = streamQuality,
                    isNewPlayerSession = wasPlayerClosed
                )
            }
            if (!isFromVault && !video.isExternalIntent) {
                val initialPos = playerEngine.currentPositionMs.value.coerceAtLeast(video.lastPositionMs)
                prefs.saveActivePlayerSession(
                    uriString = rawUriStr,
                    title = video.title,
                    positionMs = initialPos
                )
            }
            _isPlayerFullScreenOpen.value = true
        }
    }

    fun findBestSavedPositionMs(uri: Uri, displayName: String, sizeBytes: Long): Long {
        return resolveCrossUriResumeMatch(uri, displayName, sizeBytes).positionMs
    }

    private fun resolveCrossUriResumeMatch(
        uri: Uri,
        displayName: String,
        sizeBytes: Long
    ): CrossUriResumeMatch {
        val uriString = uri.toString()
        val resumeMode = _globalSettings.value.resumeMode
        val cleanName = displayName.trim()

        // O(1) Fast Path (a): exact URI progress lookup before deserializing full progress history
        val exactSaved = prefs.getVideoProgress(uriString)
        if (exactSaved != null) {
            val exactMatchedInternalUri = exactSaved.uriString.takeIf { it.isNotBlank() && it == uriString }
            val validPos = if (resumeMode != ResumeMode.START_FROM_BEGINNING &&
                isResumePositionValid(exactSaved.positionMs, exactSaved.durationMs)
            ) {
                exactSaved.positionMs
            } else {
                0L
            }
            return CrossUriResumeMatch(
                positionMs = validPos,
                durationMs = exactSaved.durationMs,
                matchedInternalUriString = exactMatchedInternalUri
            )
        }

        // O(1) Fast Path (b): direct external fallback lookup by displayName + sizeBytes
        val externalFallback = if (cleanName.isNotEmpty()) {
            prefs.getExternalFallbackPosition(cleanName, sizeBytes)
        } else {
            null
        }
        val allVideos = _allVideos.value

        // Fast Path (c): if we have an in-memory library match, resolve without parsing prefs.all;
        // otherwise use cached getAllSavedVideoProgressEntries() only when needed to match an internal URI.
        val fastMatchWithoutAllEntries = findBestSavedPositionMatch(
            uriString = uriString,
            displayName = cleanName,
            sizeBytes = sizeBytes,
            allVideos = allVideos,
            savedProgressEntries = emptyList(),
            progressByUri = { key -> prefs.getVideoProgress(key) },
            externalFallback = externalFallback,
            resumeMode = resumeMode
        )
        if (fastMatchWithoutAllEntries.matchedInternalUriString != null) {
            return fastMatchWithoutAllEntries
        }
        if (cleanName.isEmpty()) {
            return fastMatchWithoutAllEntries
        }
        return findBestSavedPositionMatch(
            uriString = uriString,
            displayName = cleanName,
            sizeBytes = sizeBytes,
            allVideos = allVideos,
            savedProgressEntries = prefs.getAllSavedVideoProgressEntries(),
            progressByUri = { key -> prefs.getVideoProgress(key) },
            externalFallback = externalFallback,
            resumeMode = resumeMode
        )
    }

    /**
     * Point 1 & Point 2: Reactive, strictly isolated "Open With Onyx" external ACTION_VIEW launcher
     * with monotonic launchId token and cross-URI (filename + size) resume position matching.
     * Bypasses MediaStore scanning & storage permission requirements, never creates fake folders,
     * and never overwrites lastPlayedVideo / Floating Resume FAB.
     */
    fun openExternalVideoIntent(
        request: ExternalLaunchRequest,
        deferPrepareUntilStarted: Boolean = false
    ) {
        val app = getApplication<Application>()
        val uri = request.uri
        val resolvedName = request.title.ifBlank { localizedString(R.string.external_video_fallback) }
        val cleanTitle = if (request.hasExplicitTitle) {
            resolvedName
        } else {
            resolvedName.substringBeforeLast('.').ifBlank { resolvedName }
        }
        val sizeBytes = request.sizeBytes
        val resumeMatch = resolveCrossUriResumeMatch(
            uri = uri,
            displayName = resolvedName,
            sizeBytes = sizeBytes
        )
        val matchedLibraryVideo = _allVideos.value.firstOrNull { item ->
            !item.isExternalIntent &&
                resumeMatch.matchedInternalUriString != null &&
                item.uri.toString() == resumeMatch.matchedInternalUriString
        } ?: _allVideos.value.firstOrNull { item ->
            !item.isExternalIntent &&
                ((sizeBytes > 0L && item.sizeBytes == sizeBytes &&
                    (item.displayName.equals(resolvedName, ignoreCase = true) ||
                        item.title.equals(cleanTitle, ignoreCase = true))) ||
                    item.uri == uri)
        }
        val knownWidth = matchedLibraryVideo?.width?.takeIf { it > 0 } ?: 0
        val knownHeight = matchedLibraryVideo?.height?.takeIf { it > 0 } ?: 0
        val nowSec = System.currentTimeMillis() / 1000L
        val uriString = uri.toString()
        val isExternalHttp = com.example.ui.player.isHttpStreamUrl(uriString)
        val externalHeaders = com.example.ui.player.buildCustomStreamHeaders(extraHeaders = request.httpHeaders)
        val externalStreamQuality = if (isExternalHttp || externalHeaders.isNotEmpty()) {
            val pathLower = uriString.substringBefore('?').substringBefore('#').lowercase(java.util.Locale.ROOT)
            val isHls = pathLower.endsWith(".m3u8") || uriString.contains(".m3u8", ignoreCase = true)
            val isDash = pathLower.endsWith(".mpd") || uriString.contains(".mpd", ignoreCase = true)
            val effectiveUa = externalHeaders.entries
                .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                ?.value
                ?: NetworkStreamResolver.DEFAULT_STREAM_USER_AGENT
            StreamQualityOption(
                label = when {
                    isHls -> "External HLS Stream"
                    isDash -> "External DASH Stream"
                    else -> "External Stream"
                },
                resolutionHeight = 1080,
                streamUrl = uriString,
                userAgent = effectiveUa,
                isHlsManifest = isHls,
                mimeType = when {
                    isHls -> "application/x-mpegURL"
                    isDash -> "application/dash+xml"
                    else -> "video/*"
                },
                ext = when {
                    isHls -> "m3u8"
                    isDash -> "mpd"
                    else -> ""
                },
                requestHeaders = externalHeaders,
                httpHeaders = externalHeaders,
                originalWebUrl = uriString,
                protocol = when {
                    isHls -> "m3u8"
                    isDash -> "dash"
                    else -> uri.scheme?.lowercase(java.util.Locale.ROOT).orEmpty()
                },
                hasAudio = true
            )
        } else {
            null
        }
        val rawContentMime = runCatching { app.contentResolver.getType(uri) }.getOrNull()
        val localFilePath = if (uri.scheme.equals("file", ignoreCase = true)) uri.path.orEmpty() else ""
        val resolvedMimeType = com.example.ui.player.resolveEffectiveVideoMimeType(
            uri = uri,
            displayName = resolvedName,
            path = localFilePath,
            rawMimeType = rawContentMime
        ) ?: rawContentMime ?: "video/*"
        val externalItem = VideoItem(
            id = uriString.hashCode().toLong(),
            uri = uri,
            title = cleanTitle,
            displayName = resolvedName,
            durationMs = resumeMatch.durationMs,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            dateAddedSec = nowSec,
            dateModifiedSec = nowSec,
            width = knownWidth,
            height = knownHeight,
            frameRate = 60f,
            bucketId = "external_intent_isolated",
            bucketName = "External Video",
            path = localFilePath,
            mimeType = resolvedMimeType,
            lastPositionMs = resumeMatch.positionMs,
            isExternalIntent = true,
            matchedInternalUriString = resumeMatch.matchedInternalUriString
        )
        dismissManageStoragePermissionDialog()
        if (_activeSubScreen.value != LibrarySubScreen.NONE) {
            _activeSubScreen.value = LibrarySubScreen.NONE
        }
        _playbackSessionId.value = _playbackSessionId.value + 1
        val targetSessionId = if (request.sessionId > 0) request.sessionId else (_playerSessionId.value + 1)
        _playerSessionId.value = targetSessionId
        _activeLaunchId.value = request.launchId
        _surfaceGeneration.value = _surfaceGeneration.value + 1
        _wasWarmExternalLaunch.value = request.isWarmLaunch
        _isExternalIntentSession.value = true
        _isPlayingFromVault.value = false
        _isInAppPipActive.value = false
        applyViewModelRememberedStatesForSession()
        playerEngine.setFallbackStreamQualities(emptyList())
        playerEngine.setMusicOnlyMode(false)
        if (deferPrepareUntilStarted) {
            playerEngine.stageFreshExternalSessionForResumedPrepare(
                video = externalItem,
                queue = listOf(externalItem),
                startFromBeginning = false,
                streamQuality = externalStreamQuality
            )
        } else {
            playerEngine.releaseAndResetForFreshExternalSession()
            playerEngine.loadAndPlayVideo(
                video = externalItem,
                queue = listOf(externalItem),
                startFromBeginning = false,
                streamQuality = externalStreamQuality,
                isNewPlayerSession = true
            )
        }
        com.example.player.resolvePreferredPlayerOrientation(
            defaultOrientation = _globalSettings.value.defaultOrientation,
            width = externalItem.width,
            height = externalItem.height
        )?.let { targetOrientation ->
            onRequestPreOrientation?.invoke(targetOrientation)
        }
        _currentVideoBookmarks.value = emptyList()
        _isPlayerFullScreenOpen.value = true
    }

    fun openExternalVideoIntent(uri: Uri) {
        val app = getApplication<Application>()
        val (name, sizeBytes) = resolveExternalIntentMetaSync(app, uri)
        openExternalVideoIntent(
            ExternalLaunchRequest(
                launchId = System.nanoTime(),
                uri = uri,
                title = name,
                sizeBytes = sizeBytes,
                sessionId = _playerSessionId.value + 1,
                isWarmLaunch = false
            )
        )
    }

    fun closeExternalIntentSession() {
        // Persist matched internal progress + 50-entry external fallback, then stop & release external ExoPlayer cleanly
        playerEngine.stopAndReleaseExternalPlayback()
        lastTrackedPlayerPositionMs = 0L
        _isExternalIntentSession.value = false
        _wasWarmExternalLaunch.value = false
        _isPlayingFromVault.value = false
        _isInAppPipActive.value = false
        _isPlayerFullScreenOpen.value = false
    }

    private fun resolveExternalIntentMetaSync(app: Application, uri: Uri): Pair<String, Long> {
        var displayName: String? = null
        var sizeBytes = -1L
        try {
            if (uri.scheme.equals("content", ignoreCase = true)) {
                app.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } else if (uri.scheme.equals("file", ignoreCase = true)) {
                val f = uri.path?.let { File(it) }
                if (f != null) {
                    displayName = f.name.takeIf { it.isNotBlank() }
                    if (f.exists()) sizeBytes = f.length()
                }
            }
        } catch (_: Exception) {
        }
        if (displayName.isNullOrBlank() && uri.scheme.equals("content", ignoreCase = true)) {
            val localFile = com.example.ui.player.tryResolveReadableLocalFile(app, uri)
            if (localFile != null) {
                displayName = localFile.name.takeIf { it.isNotBlank() }
                if (sizeBytes <= 0L) sizeBytes = localFile.length()
            }
        }
        val finalName = displayName ?: runCatching {
            val seg = uri.lastPathSegment?.substringAfterLast('/')
            if (!seg.isNullOrBlank()) Uri.decode(seg).substringAfterLast('/') else null
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "External Video"
        return finalName to sizeBytes
    }

    fun closeFullScreenPlayer() {
        playerEngine.dismissGlassToast()
        val lastVid = playerEngine.currentVideo.value
        if (lastVid?.isExternalIntent == true || _isExternalIntentSession.value) {
            closeExternalIntentSession()
            return
        }
        // Point 2.2 & Point 4: Instant Back Navigation + synchronous in-memory progress save
        // so tapping Floating Resume immediately after Back always resumes from the exact position.
        val closingSessionId = _playbackSessionId.value
        val exo = playerEngine.exoPlayerFlow.value
        val lastPos = (exo?.currentPosition?.takeIf { it >= 0L } ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
        val lastDur = (exo?.duration?.takeIf { it > 0L } ?: playerEngine.durationMs.value).coerceAtLeast(lastVid?.durationMs ?: 0L)
        val canContinueInBackground = !_isPlayingFromVault.value &&
            (_isBackgroundPlayEnabled.value || playerEngine.isMusicOnlyMode.value || _isInAppPipActive.value)
        val shouldStopPlayback = !canContinueInBackground

        // Save progress to SharedPreferences (apply() is instant in-memory) and update _lastPlayedVideo BEFORE exiting
        if (lastVid != null) {
            playerEngine.persistProgressSnapshot(lastVid, lastPos, lastDur)
            val uriStr = lastVid.uri.toString()
            val isLocalPublic = !lastVid.isSampleStream &&
                !lastVid.isExternalIntent &&
                !uriStr.startsWith("http://", ignoreCase = true) &&
                !uriStr.startsWith("https://", ignoreCase = true) &&
                !OnyxVaultHeaderLock.isVaultPath(uriStr) &&
                lastVid.bucketId != "network_stream_transient" &&
                uriStr !in _lockedVaultUris.value
            if (isLocalPublic) {
                suppressUnwatchedResumeFallback = false
                prefs.lastPublicLocalVideoUri = uriStr
                prefs.lastPlayedUri = uriStr
                _lastPlayedVideo.value = lastVid.copy(
                    lastPositionMs = lastPos,
                    durationMs = if (lastDur > 0L) lastDur else lastVid.durationMs,
                    lastPlayedTimestamp = System.currentTimeMillis()
                )
            }
        }

        // Defer ExoPlayer stop/clear past the exit transition (~220ms) so Back returns at 120Hz/144Hz
        // and a quick tap on the Resume FAB cancels teardown and reuses the warm player instantly.
        deferredWarmStandbyTeardownJob?.cancel()
        deferredWarmStandbyTeardownJob = null
        if (shouldStopPlayback) {
            if (exo?.playWhenReady == true) {
                exo.playWhenReady = false
            }
            deferredWarmStandbyTeardownJob = viewModelScope.launch {
                delay(220L)
                if (!_isPlayerFullScreenOpen.value && _playbackSessionId.value == closingSessionId) {
                    playerEngine.pauseForWarmStandby()
                }
            }
        }

        // Clear active session tracking on explicit exit back to Home/Folders
        lastTrackedPlayerPositionMs = 0L
        prefs.clearActivePlayerSession()

        // Frame 0: Immediately exit player UI and restore Vault state without blocking
        _isPlayerFullScreenOpen.value = false
        if (_isPlayingFromVault.value) {
            playerEngine.clearPlaylistQueue()
            _isVaultUnlocked.value = true
            _isPlayingFromVault.value = false
        }

        // Refresh library progress badges asynchronously on Default dispatcher after the return transition settles
        viewModelScope.launch {
            kotlinx.coroutines.delay(180L)
            if (_playbackSessionId.value == closingSessionId) {
                refreshSavedMetadataOnItemsAsync()
            }
        }
    }

    fun setSystemPipMode(active: Boolean) {
        _isSystemPipMode.value = active
        if (!active) {
            com.example.player.OnyxSystemPipController.clearPendingPipEntry()
        }
    }

    fun isBackgroundAudioContinuationAllowed(): Boolean {
        if (_isPlayingFromVault.value) return false
        return _isBackgroundPlayEnabled.value ||
            playerEngine.isMusicOnlyMode.value ||
            _globalSettings.value.backgroundPipBehavior == com.example.model.BackgroundPipBehavior.BACKGROUND_AUDIO
    }

    fun handleSystemPipDismissed() {
        _isSystemPipMode.value = false
        com.example.player.OnyxSystemPipController.clearPendingPipEntry()
        playerEngine.saveCurrentProgressSnapshot()
        if (_isPlayingFromVault.value) {
            playerEngine.pause()
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
            return
        }
        val pauseOnDismiss = _globalSettings.value.pipAutoPauseWhenDismissed
        if (pauseOnDismiss && !_isBackgroundPlayEnabled.value && !playerEngine.isMusicOnlyMode.value) {
            playerEngine.pause()
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
        } else {
            // Smoothly hand off to Background Audio when user turned off "Pause When PiP Dismissed"
            _isBackgroundPlayEnabled.value = true
            OnyxMediaSessionBridge.setBackgroundPlayEnabled(true)
            OnyxMediaSessionBridge.ensureServiceConnected(getApplication())
            playerEngine.triggerSmoothSwitchAudioFade()
        }
    }

    fun enterDedicatedSystemPip(
        activity: android.app.Activity,
        initiatedByUserLeave: Boolean = false
    ): Boolean {
        if (_isPlayingFromVault.value) {
            playerEngine.showGlassToast(localizedString(R.string.toast_pip_disabled_vault), isCritical = true)
            return false
        }
        if (!com.example.player.OnyxSystemPipController.isSystemPipSupported(activity)) {
            return false
        }
        if (playerEngine.exoPlayerFlow.value == null) {
            return false
        }
        playerEngine.saveCurrentProgressSnapshot()
        playerEngine.triggerSmoothSwitchAudioFade()
        com.example.player.OnyxSystemPipController.markPendingPipEntry()
        _isSystemPipMode.value = true
        _isInAppPipActive.value = false

        com.example.player.OnyxPipSessionHolder.beginSession(
            com.example.player.OnyxPipSessionHolder.Session(
                playerEngine = playerEngine,
                isVaultVideo = { _isPlayingFromVault.value },
                onEnteredPip = {
                    _isSystemPipMode.value = true
                },
                onExpandToFullscreen = {
                    expandFromDedicatedSystemPip()
                },
                onPipFailedRestoreFullscreen = {
                    expandFromDedicatedSystemPip()
                },
                onDismissed = {
                    handleSystemPipDismissed()
                },
                onPlayPause = {
                    playerEngine.togglePlayPause()
                },
                onPrevious = {
                    playerEngine.playPrevious()
                },
                onNext = {
                    playerEngine.playNext()
                }
            )
        )

        // Return MainActivity cleanly to Onyx Homepage so it stays right underneath System PiP
        // (and reopening Onyx from the launcher opens Homepage while PiP stays floating).
        _isPlayerFullScreenOpen.value = false

        return try {
            val pipIntent = android.content.Intent(activity, com.example.OnyxPipActivity::class.java).apply {
                addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
            activity.startActivity(pipIntent)
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(0, 0)
            if (initiatedByUserLeave) {
                try {
                    activity.moveTaskToBack(true)
                } catch (_: Exception) {
                }
            }
            true
        } catch (_: Exception) {
            com.example.player.OnyxPipSessionHolder.closeActivePip(suppressDismissCallback = true)
            com.example.player.OnyxSystemPipController.clearPendingPipEntry()
            _isSystemPipMode.value = false
            _isPlayerFullScreenOpen.value = true
            false
        }
    }

    fun expandFromDedicatedSystemPip() {
        _isSystemPipMode.value = false
        _isInAppPipActive.value = false
        com.example.player.OnyxSystemPipController.clearPendingPipEntry()
        if (playerEngine.currentVideo.value != null && !_isPlayingFromVault.value) {
            playerEngine.triggerSmoothSwitchAudioFade()
            _isPlayerFullScreenOpen.value = true
        }
    }

    fun closeDedicatedSystemPipIfActive(pausePlayback: Boolean = false) {
        val wasActive = _isSystemPipMode.value || com.example.player.OnyxPipSessionHolder.isPipSessionActive
        com.example.player.OnyxPipSessionHolder.closeActivePip(suppressDismissCallback = true)
        com.example.player.OnyxSystemPipController.clearPendingPipEntry()
        _isSystemPipMode.value = false
        if (wasActive && pausePlayback) {
            playerEngine.pause()
        }
    }

    fun enterCustomResizablePopup(
        activity: android.app.Activity,
        moveToBack: Boolean = true
    ): Boolean {
        if (_isPlayingFromVault.value) {
            playerEngine.showGlassToast(localizedString(R.string.toast_pip_disabled_vault), isCritical = true)
            return false
        }
        closeDedicatedSystemPipIfActive(pausePlayback = false)
        val player = playerEngine.exoPlayerFlow.value ?: return false
        val appContext = getApplication<Application>()
        if (!com.example.player.OnyxFloatingPopupManager.canDrawOverlays(appContext)) {
            return false
        }
        playerEngine.saveCurrentProgressSnapshot()
        OnyxMediaSessionBridge.setCustomPopupActive(true)
        OnyxMediaSessionBridge.ensureServiceConnected(appContext)
        playerEngine.triggerSmoothSwitchAudioFade()

        val targetActivityClass = if (_isExternalIntentSession.value || isExternalPlayerOnly) {
            com.example.ExternalPlayerActivity::class.java
        } else {
            com.example.MainActivity::class.java
        }

        val shown = com.example.player.OnyxFloatingPopupManager.show(
            context = appContext,
            player = player,
            videoWidth = playerEngine.videoWidth.value,
            videoHeight = playerEngine.videoHeight.value,
            prefs = prefs,
            rememberSizeAndPosition = _globalSettings.value.popupRememberSizeAndPosition,
            callbacks = object : com.example.player.OnyxFloatingPopupManager.Callbacks {
                override fun onExpandToFullscreen() {
                    dismissCustomResizablePopup(restoreToFullscreen = true, pauseIfConfigured = false)
                    try {
                        val reopenIntent = android.content.Intent(appContext, targetActivityClass).apply {
                            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                            putExtra(com.example.OnyxMediaPlaybackService.EXTRA_OPEN_ACTIVE_PLAYER, true)
                        }
                        appContext.startActivity(reopenIntent)
                    } catch (_: Exception) {
                    }
                }

                override fun onSwitchToBackgroundAudio() {
                    switchCustomPopupToBackgroundAudio()
                }

                override fun onClosePopup() {
                    dismissCustomResizablePopup(restoreToFullscreen = false, pauseIfConfigured = true)
                }

                override fun onPlayPause() {
                    playerEngine.togglePlayPause()
                }

                override fun onPrevious() {
                    playerEngine.playPrevious()
                }

                override fun onNext() {
                    playerEngine.playNext()
                }
            }
        )

        if (shown) {
            _isCustomPopupActive.value = true
            _isInAppPipActive.value = false
            if (moveToBack) {
                try {
                    activity.moveTaskToBack(true)
                } catch (_: Exception) {
                }
            }
        } else {
            OnyxMediaSessionBridge.setCustomPopupActive(false)
            _isCustomPopupActive.value = false
            if (!_isBackgroundPlayEnabled.value && !playerEngine.isMusicOnlyMode.value) {
                OnyxMediaSessionBridge.stopSessionService(
                    context = appContext,
                    owner = playerEngine,
                    clearActivePlayer = false
                )
            }
        }
        return shown
    }

    fun switchCustomPopupToBackgroundAudio() {
        com.example.player.OnyxFloatingPopupManager.dismiss()
        OnyxMediaSessionBridge.setCustomPopupActive(false)
        _isCustomPopupActive.value = false
        if (!_isPlayingFromVault.value) {
            _isBackgroundPlayEnabled.value = true
            OnyxMediaSessionBridge.setBackgroundPlayEnabled(true)
            OnyxMediaSessionBridge.ensureServiceConnected(getApplication())
            playerEngine.triggerSmoothSwitchAudioFade()
        }
    }

    fun dismissCustomResizablePopup(
        restoreToFullscreen: Boolean,
        pauseIfConfigured: Boolean = false
    ) {
        val wasShowing = _isCustomPopupActive.value || com.example.player.OnyxFloatingPopupManager.isShowing
        com.example.player.OnyxFloatingPopupManager.dismiss()
        OnyxMediaSessionBridge.setCustomPopupActive(false)
        _isCustomPopupActive.value = false
        if (!wasShowing) return

        playerEngine.saveCurrentProgressSnapshot()
        if (restoreToFullscreen) {
            _isInAppPipActive.value = false
            _isPlayerFullScreenOpen.value = true
            playerEngine.triggerSmoothSwitchAudioFade()
            if (!_isBackgroundPlayEnabled.value && !playerEngine.isMusicOnlyMode.value) {
                OnyxMediaSessionBridge.stopSessionService(
                    context = getApplication(),
                    owner = playerEngine,
                    clearActivePlayer = false
                )
            }
        } else if (pauseIfConfigured) {
            val pauseOnDismiss = _globalSettings.value.pipAutoPauseWhenDismissed
            if (pauseOnDismiss && !_isBackgroundPlayEnabled.value && !playerEngine.isMusicOnlyMode.value) {
                playerEngine.pause()
                OnyxMediaSessionBridge.stopSessionService(
                    context = getApplication(),
                    owner = playerEngine,
                    clearActivePlayer = false
                )
            } else if (!_isPlayingFromVault.value) {
                _isBackgroundPlayEnabled.value = true
                OnyxMediaSessionBridge.setBackgroundPlayEnabled(true)
                OnyxMediaSessionBridge.ensureServiceConnected(getApplication())
                playerEngine.triggerSmoothSwitchAudioFade()
            }
        }
    }

    fun enterInAppPipMode() {
        _isInAppPipActive.value = true
        _isPipPreferenceEnabled.value = true
        if (_globalSettings.value.rememberState.pipMode) {
            prefs.savedPipPreferenceEnabled = true
        }
        _isPlayerFullScreenOpen.value = false
        playerEngine.saveCurrentProgressSnapshot()
        refreshSavedMetadataOnItems()
    }

    fun expandFromInAppPip() {
        _isInAppPipActive.value = false
        _isPlayerFullScreenOpen.value = true
    }

    fun closeInAppPip() {
        _isInAppPipActive.value = false
        _isPipPreferenceEnabled.value = false
        if (_globalSettings.value.rememberState.pipMode) {
            prefs.savedPipPreferenceEnabled = false
        }
        playerEngine.saveCurrentProgressSnapshot()
        playerEngine.pause()
        if (!_isBackgroundPlayEnabled.value && !playerEngine.isMusicOnlyMode.value) {
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
        }
    }

    private fun buildInternalResumeHistoryChain(primaryTarget: VideoItem?): List<VideoItem> {
        val vaultSet = _lockedVaultUris.value
        val historyList = _allVideos.value
            .filter { video ->
                val u = video.uri.toString()
                !video.isExternalIntent &&
                    !video.isSampleStream &&
                    !u.startsWith("http://", ignoreCase = true) &&
                    !u.startsWith("https://", ignoreCase = true) &&
                    !OnyxVaultHeaderLock.isVaultPath(u) &&
                    video.bucketId != "network_stream_transient" &&
                    u !in vaultSet &&
                    (video.lastPlayedTimestamp > 0L || video.lastPositionMs > 0L)
            }
            .sortedByDescending { it.lastPlayedTimestamp }

        val ordered = LinkedHashMap<String, VideoItem>()
        if (primaryTarget != null && !primaryTarget.isExternalIntent) {
            ordered[primaryTarget.uri.toString()] = primaryTarget
        }
        historyList.forEach { item ->
            ordered.putIfAbsent(item.uri.toString(), item)
        }
        return ordered.values.toList()
    }

    private fun pruneDeadVideosFromLibraryAndHistory(
        deadUris: Set<String>,
        promotedLastPlayed: VideoItem?,
        clearResumeFabIfNone: Boolean
    ) {
        if (deadUris.isEmpty()) return
        prefs.removeVideosFromHistoryBatch(deadUris)
        val activeEngineUri = playerEngine.currentVideo.value?.uri?.toString()
        if (activeEngineUri != null && activeEngineUri in deadUris) {
            playerEngine.stopAndClearCurrentVideo()
        }
        if (clearResumeFabIfNone && promotedLastPlayed == null) {
            suppressUnwatchedResumeFallback = true
        }
        val filteredNormal = _normalVideosFlow.value.filterNot { it.uri.toString() in deadUris }
        if (filteredNormal.size != _normalVideosFlow.value.size) {
            _normalVideosFlow.value = filteredNormal
        }
        val filteredHidden = _hiddenVideosFlow.value.filterNot { it.uri.toString() in deadUris }
        if (filteredHidden.size != _hiddenVideosFlow.value.size) {
            _hiddenVideosFlow.value = filteredHidden
        }
        val filteredSuppReg = _supplementRegularVideosFlow.value.filterNot { it.uri.toString() in deadUris }
        if (filteredSuppReg.size != _supplementRegularVideosFlow.value.size) {
            _supplementRegularVideosFlow.value = filteredSuppReg
        }
        val filteredSuppHid = _supplementHiddenVideosFlow.value.filterNot { it.uri.toString() in deadUris }
        if (filteredSuppHid.size != _supplementHiddenVideosFlow.value.size) {
            _supplementHiddenVideosFlow.value = filteredSuppHid
        }
        val filteredRaw = _rawScannedVideos.value.filterNot { it.uri.toString() in deadUris }
        _rawScannedVideos.value = filteredRaw
        applySortingAndGrouping(filteredRaw)
        if (promotedLastPlayed != null) {
            val u = promotedLastPlayed.uri.toString()
            suppressUnwatchedResumeFallback = false
            prefs.lastPublicLocalVideoUri = u
            prefs.lastPlayedUri = u
            _lastPlayedVideo.value = promotedLastPlayed
        } else if (clearResumeFabIfNone) {
            _lastPlayedVideo.value = null
        }
    }

    private fun showShortSystemToast(message: String) {
        try {
            Toast.makeText(getApplication(), message, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
        }
    }

    private fun openVerifiedResumeCandidate(candidate: VideoItem) {
        deferredWarmStandbyTeardownJob?.cancel()
        deferredWarmStandbyTeardownJob = null

        val candidateUriStr = candidate.uri.toString()
        val savedProgress = prefs.getVideoProgress(candidateUriStr)
        val refreshed = (_allVideos.value.find { it.uri == candidate.uri } ?: candidate).let { item ->
            if (savedProgress != null) {
                item.copy(
                    lastPositionMs = savedProgress.positionMs,
                    durationMs = if (savedProgress.durationMs > 0L) savedProgress.durationMs else item.durationMs
                )
            } else {
                item
            }
        }
        val scopedQueue = resolveScopedPlaylistForVideo(refreshed, isFromVault = false)

        // Point 3A: Instant <100ms Warm-Standby Resume (covers Back-to-Home warm standby as well as BG Play / Music / PiP)
        val canSeamlessReattach = playerEngine.isWarmReadyFor(refreshed.uri) ||
            (playerEngine.hasLoadedMediaItem() &&
                playerEngine.currentVideo.value?.uri == refreshed.uri &&
                (_isBackgroundPlayEnabled.value || playerEngine.isMusicOnlyMode.value || _isInAppPipActive.value))

        if (canSeamlessReattach) {
            _playbackSessionId.value = _playbackSessionId.value + 1
            _activeLaunchId.value = System.nanoTime()
            _isExternalIntentSession.value = false
            applyViewModelRememberedStatesForSession()
            playerEngine.setMusicOnlyMode(false)
            _isInAppPipActive.value = false
            _currentVideoBookmarks.value = prefs.getBookmarks(candidateUriStr)
            if (playerEngine.resumeFromWarmStandby(scopedQueue)) {
                com.example.player.resolvePreferredPlayerOrientation(
                    defaultOrientation = _globalSettings.value.defaultOrientation,
                    width = refreshed.width,
                    height = refreshed.height
                )?.let { targetOrientation ->
                    onRequestPreOrientation?.invoke(targetOrientation)
                }
                prefs.saveActivePlayerSession(
                    uriString = candidateUriStr,
                    title = refreshed.title,
                    positionMs = playerEngine.currentPositionMs.value.coerceAtLeast(refreshed.lastPositionMs)
                )
                _isPlayerFullScreenOpen.value = true
                return
            }
        }

        // Point 3B: Keyframe-First Cold Start (strictly folder-scoped queue, immediate prepare on Resume FAB)
        launchVideo(
            video = refreshed,
            queue = scopedQueue,
            isFileVerified = true,
            prepareImmediately = true
        )
    }

    /**
     * Point 2B: Floating Resume FAB with fast (~1-2ms IO) normal path and automatic reverse-chronological
     * WatchHistory chain fallback (2nd last -> 3rd last -> ...) when the last video was deleted or moved.
     */
    fun reopenActivePlayer() {
        val currentEngineItem = playerEngine.currentVideo.value?.takeIf { video ->
            val u = video.uri.toString()
            !video.isExternalIntent &&
                !video.isSampleStream &&
                !u.startsWith("http://", ignoreCase = true) &&
                !u.startsWith("https://", ignoreCase = true) &&
                !OnyxVaultHeaderLock.isVaultPath(u) &&
                video.bucketId != "network_stream_transient" &&
                u !in _lockedVaultUris.value
        }
        val primaryTarget = currentEngineItem ?: _lastPlayedVideo.value ?: return
        val candidateUriStr = primaryTarget.uri.toString()
        if (!_isVaultUnlocked.value && (candidateUriStr in _lockedVaultUris.value || OnyxVaultHeaderLock.isVaultPath(candidateUriStr))) return

        if (!isResolvingResume.compareAndSet(false, true)) return

        // ULTRA-FAST SYNCHRONOUS PATH (<1ms): When a local file path is already known and readable,
        // start playback immediately with zero Dispatchers.IO hop or ContentResolver IPC.
        val directPath = primaryTarget.path.trim()
        val isDirectReadableFile = directPath.isNotEmpty() &&
            runCatching { File(directPath).let { it.exists() && it.canRead() } }.getOrDefault(false)
        if (isDirectReadableFile) {
            try {
                openVerifiedResumeCandidate(primaryTarget)
            } finally {
                isResolvingResume.set(false)
            }
            return
        }

        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                // NORMAL FALLBACK PATH (when direct path is blank or moved/deleted)
                if (isVideoUriAccessible(app, primaryTarget.uri, primaryTarget.path)) {
                    openVerifiedResumeCandidate(primaryTarget)
                    return@launch
                }

                // DELETED-FILE FALLBACK PATH: Show Toast & walk reverse-chronological WatchHistory chain
                showShortSystemToast(localizedString(R.string.toast_file_no_longer_exists))
                val chainCandidates = buildInternalResumeHistoryChain(primaryTarget)
                val result = resolveFirstAccessibleResumeCandidate(chainCandidates) { item ->
                    isVideoUriAccessible(app, item.uri, item.path)
                }

                val deadSet = result.deadUris.toMutableSet().apply { add(candidateUriStr) }
                if (result.validVideo != null) {
                    pruneDeadVideosFromLibraryAndHistory(
                        deadUris = deadSet,
                        promotedLastPlayed = result.validVideo,
                        clearResumeFabIfNone = false
                    )
                    openVerifiedResumeCandidate(result.validVideo)
                } else {
                    pruneDeadVideosFromLibraryAndHistory(
                        deadUris = deadSet,
                        promotedLastPlayed = null,
                        clearResumeFabIfNone = true
                    )
                }
            } finally {
                isResolvingResume.set(false)
            }
        }
    }

    /**
     * Point 2C: Direct tap protection for History, Search, Home & Folder video rows.
     * Skips Vault items (which verify via internal File.exists()) and HTTP streams.
     */
    fun openLibraryVideoSafely(
        video: VideoItem,
        queue: List<VideoItem> = _allVideos.value,
        startFromBeginning: Boolean = false,
        preserveExplicitQueue: Boolean = false,
        playlistContextId: String? = null
    ) {
        val cleanPlaylistId = playlistContextId?.trim()?.takeIf { it.isNotEmpty() }
        _activePlaylistId.value = cleanPlaylistId
        val uriStr = video.uri.toString()
        val isHttpStream = video.isSampleStream ||
            uriStr.startsWith("http://", ignoreCase = true) ||
            uriStr.startsWith("https://", ignoreCase = true) ||
            uriStr.startsWith("rtsp://", ignoreCase = true)
        if (isHttpStream || isVaultVideoItem(video)) {
            openVideoInPlayer(
                video = video,
                queue = queue,
                startFromBeginning = startFromBeginning,
                preserveExplicitQueue = preserveExplicitQueue
            )
            return
        }
        if (!isResolvingLibraryTap.compareAndSet(false, true)) return

        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                if (isVideoUriAccessible(app, video.uri, video.path)) {
                    openVideoInPlayer(
                        video = video,
                        queue = queue,
                        startFromBeginning = startFromBeginning,
                        preserveExplicitQueue = preserveExplicitQueue,
                        isFileVerified = true
                    )
                    return@launch
                }

                showShortSystemToast(localizedString(R.string.toast_file_no_longer_exists))
                val deadSet = linkedSetOf(uriStr)
                val wasLastPlayed = _lastPlayedVideo.value?.uri?.toString() == uriStr ||
                    prefs.lastPublicLocalVideoUri == uriStr ||
                    prefs.lastPlayedUri == uriStr

                var promoted: VideoItem? = null
                if (wasLastPlayed) {
                    val remainingHistory = buildInternalResumeHistoryChain(null)
                        .filterNot { it.uri.toString() == uriStr }
                    val fallback = resolveFirstAccessibleResumeCandidate(remainingHistory) { item ->
                        isVideoUriAccessible(app, item.uri, item.path)
                    }
                    deadSet.addAll(fallback.deadUris)
                    promoted = fallback.validVideo
                }

                pruneDeadVideosFromLibraryAndHistory(
                    deadUris = deadSet,
                    promotedLastPlayed = promoted,
                    clearResumeFabIfNone = wasLastPlayed && promoted == null
                )
            } finally {
                isResolvingLibraryTap.set(false)
            }
        }
    }

    fun handlePickedVideoUri(uri: Uri) {
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") {
            addAndPlayStreamUrl(uri.toString(), "")
            return
        }
        viewModelScope.launch {
            val imported = scanner.importPickedVideo(uri)
            refreshLibrary()
            if (imported != null) {
                openVideoInPlayer(imported, listOf(imported))
            }
        }
    }

    fun addAndPlayStreamUrl(
        url: String,
        customTitle: String,
        overrideDecoder: DecoderMode? = null,
        customHeaders: Map<String, String> = emptyMap()
    ) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) return

        if (NetworkStreamResolver.isUnsupportedWebpageUrl(trimmedUrl)) {
            playerEngine.showGlassToast(
                localizedString(R.string.toast_unsupported_webpage),
                isCritical = true
            )
            return
        }

        val title = customTitle.trim().ifBlank {
            trimmedUrl.substringAfterLast('/').substringBefore('?').replace("%20", " ").ifBlank { "Network Stream" }
        }
        val nowSec = System.currentTimeMillis() / 1000L
        val entry = CustomStreamEntry(
            uriString = trimmedUrl,
            title = title,
            folderName = "Network Stream",
            durationMs = 180_000L,
            width = 1920,
            height = 1080,
            frameRate = 60f,
            sizeBytes = 0L,
            addedSec = nowSec,
            thumbnailUrl = ""
        )
        prefs.addCustomStream(entry)
        _customStreamEntries.value = prefs.getCustomStreams()
        val pathLower = trimmedUrl.substringBefore('?').substringBefore('#').lowercase(java.util.Locale.ROOT)
        val isHls = pathLower.endsWith(".m3u8") ||
            trimmedUrl.contains(".m3u8", ignoreCase = true) ||
            trimmedUrl.contains("/manifest/hls", ignoreCase = true)
        val isDash = pathLower.endsWith(".mpd") ||
            trimmedUrl.contains(".mpd", ignoreCase = true)
        val isWebm = pathLower.endsWith(".webm")
        val ext = when {
            isHls -> "m3u8"
            isDash -> "mpd"
            isWebm -> "webm"
            pathLower.endsWith(".mkv") -> "mkv"
            else -> "mp4"
        }
        val mimeType = when {
            isHls -> "application/x-mpegURL"
            isDash -> "application/dash+xml"
            isWebm -> "video/webm"
            ext == "mkv" -> "video/x-matroska"
            else -> "video/mp4"
        }
        val sanitizedCustomHeaders = com.example.ui.player.buildCustomStreamHeaders(extraHeaders = customHeaders)
        val effectiveUserAgent = sanitizedCustomHeaders.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?: NetworkStreamResolver.DEFAULT_STREAM_USER_AGENT
        val headers = LinkedHashMap<String, String>(sanitizedCustomHeaders).apply {
            if (keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                this["User-Agent"] = effectiveUserAgent
            }
        }
        val directQuality = StreamQualityOption(
            label = if (isHls) "Auto HLS Stream" else "Direct Stream",
            resolutionHeight = 1080,
            streamUrl = trimmedUrl,
            userAgent = effectiveUserAgent,
            isHlsManifest = isHls,
            mimeType = mimeType,
            ext = ext,
            requestHeaders = headers,
            httpHeaders = headers,
            originalWebUrl = trimmedUrl,
            protocol = when {
                isHls -> "m3u8"
                isDash -> "dash"
                else -> "https"
            },
            hasAudio = true
        )
        val item = VideoItem(
            id = System.currentTimeMillis(),
            uri = Uri.parse(trimmedUrl),
            title = title,
            displayName = title,
            durationMs = 180_000L,
            sizeBytes = 0L,
            dateAddedSec = nowSec,
            dateModifiedSec = nowSec,
            width = 1920,
            height = 1080,
            frameRate = 60f,
            bucketId = "network_stream_transient",
            bucketName = "Network Stream",
            path = trimmedUrl,
            isSampleStream = true
        )
        playerEngine.setFallbackStreamQualities(listOf(directQuality))
        playerEngine.applyMaxVideoResolutionHeight(null)
        openVideoInPlayer(
            video = item,
            queue = listOf(item),
            overrideDecoder = overrideDecoder,
            streamQuality = directQuality
        )
    }

    fun toggleFavoriteStream(uriString: String) {
        _favoriteStreamUris.value = prefs.toggleFavoriteStream(uriString)
    }

    fun removeStreamFromHistory(uriString: String) {
        prefs.removeCustomStream(uriString)
        _customStreamEntries.value = prefs.getCustomStreams()
    }

    fun toggleVideoWatchedStatus(video: VideoItem) {
        val currentlyWatched = video.watchStatus == WatchStatus.WATCHED
        prefs.setExplicitWatched(video.uri, !currentlyWatched)
        refreshSavedMetadataOnItems()
    }

    fun renameVideo(
        video: VideoItem,
        newTitle: String,
        onNeedIntentSender: ((IntentSender) -> Unit)? = null
    ) {
        val trimmed = newTitle.trim()
        if (trimmed.isBlank()) return
        val cleanTitle = trimmed.substringBeforeLast('.', trimmed).ifBlank { trimmed }
        val ext = video.extension.ifBlank { "mp4" }
        val newDisplayName = if (trimmed.endsWith(".$ext", ignoreCase = true)) trimmed else "$cleanTitle.$ext"
        val sanitizedDisplayName = newDisplayName.replace('/', '_').replace('\\', '_')
        val oldUriStr = video.uri.toString()
        val oldPath = video.path

        val optimisticNewPath = if (video.uri.scheme == "file" && oldPath.isNotBlank()) {
            val parent = oldPath.substringBeforeLast('/', missingDelimiterValue = "")
            if (parent.isNotBlank()) "$parent/$sanitizedDisplayName" else oldPath
        } else {
            oldPath
        }
        val optimisticNewUri = if (video.uri.scheme == "file" && optimisticNewPath != oldPath) {
            Uri.fromFile(File(optimisticNewPath))
        } else {
            video.uri
        }

        fun applyRenameToList(list: List<VideoItem>, targetUriStr: String, targetTitle: String, targetName: String, targetUri: Uri, targetPath: String): List<VideoItem> {
            var changed = false
            val mapped = list.map { item ->
                if (item.uri.toString() == targetUriStr || (oldPath.isNotBlank() && item.path == oldPath)) {
                    changed = true
                    item.copy(
                        uri = targetUri,
                        title = targetTitle,
                        displayName = targetName,
                        path = targetPath
                    )
                } else {
                    item
                }
            }
            return if (changed) mapped else list
        }

        // 1. Instant 0ms optimistic UI update on Main (zero Binder / disk I/O blocking)
        clearMultiSelection()
        _normalVideosFlow.value = applyRenameToList(_normalVideosFlow.value, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
        _hiddenVideosFlow.value = applyRenameToList(_hiddenVideosFlow.value, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
        _supplementRegularVideosFlow.value = applyRenameToList(_supplementRegularVideosFlow.value, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
        _supplementHiddenVideosFlow.value = applyRenameToList(_supplementHiddenVideosFlow.value, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
        _allVideos.value = applyRenameToList(_allVideos.value, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
        _selectedFolder.value?.let { folder ->
            val updatedFolderVideos = applyRenameToList(folder.videos, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
            if (updatedFolderVideos !== folder.videos) {
                _selectedFolder.value = folder.copy(videos = updatedFolderVideos)
            }
        }
        _vaultVideos.value = applyRenameToList(_vaultVideos.value, oldUriStr, cleanTitle, sanitizedDisplayName, optimisticNewUri, optimisticNewPath)
        if (_lastPlayedVideo.value?.uri?.toString() == oldUriStr) {
            _lastPlayedVideo.value = _lastPlayedVideo.value?.copy(
                uri = optimisticNewUri,
                title = cleanTitle,
                displayName = sanitizedDisplayName,
                path = optimisticNewPath
            )
        }
        val wasPinned = oldUriStr in _pinnedVideos.value || (oldPath.isNotBlank() && oldPath in _pinnedVideos.value)
        if (wasPinned && optimisticNewUri.toString() != oldUriStr) {
            val nextPinned = _pinnedVideos.value.toMutableSet().apply {
                remove(oldUriStr)
                if (oldPath.isNotBlank()) remove(oldPath)
                add(optimisticNewUri.toString())
            }
            _pinnedVideos.value = nextPinned
        }
        playerEngine.showGlassToast(localizedString(R.string.toast_renamed_to, cleanTitle))

        // 2. Perform MediaStore / filesystem rename, prefs migration, and silent MediaScannerConnection on Dispatchers.IO
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setCustomVideoTitle(oldUriStr, cleanTitle)
            var pendingSender: IntentSender? = null
            val pathsToScan = mutableListOf<String>()

            try {
                if (video.uri.scheme == "content") {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, sanitizedDisplayName)
                        put(MediaStore.Video.Media.TITLE, cleanTitle)
                    }
                    app.contentResolver.update(video.uri, values, null, null)
                    if (oldPath.isNotBlank()) {
                        pathsToScan.add(oldPath)
                    }
                } else if (video.uri.scheme == "file" && oldPath.isNotBlank()) {
                    val srcFile = File(oldPath)
                    val parentDir = srcFile.parentFile
                    if (srcFile.exists() && parentDir != null) {
                        val targetFile = File(parentDir, sanitizedDisplayName)
                        if (targetFile.absolutePath != srcFile.absolutePath && !targetFile.exists() && srcFile.renameTo(targetFile)) {
                            val newUri = Uri.fromFile(targetFile)
                            val newUriStr = newUri.toString()
                            prefs.setCustomVideoTitle(newUriStr, cleanTitle)
                            prefs.getVideoProgress(oldUriStr)?.let { prevProg ->
                                prefs.saveVideoProgress(
                                    uri = newUri,
                                    title = cleanTitle,
                                    folderName = video.bucketName,
                                    positionMs = prevProg.positionMs,
                                    durationMs = prevProg.durationMs,
                                    incrementPlayCount = false,
                                    displayName = targetFile.name,
                                    sizeBytes = targetFile.length()
                                )
                            }
                            if (oldUriStr in _favoriteVideoUris.value) {
                                val nextFavs = LinkedHashSet(_favoriteVideoUris.value)
                                nextFavs.remove(oldUriStr)
                                nextFavs.add(newUriStr)
                                prefs.favoriteVideoUris = nextFavs
                                withContext(Dispatchers.Main) {
                                    _favoriteVideoUris.value = nextFavs
                                }
                            }
                            if (wasPinned || oldUriStr in prefs.pinnedVideos) {
                                val nextPinned = prefs.pinnedVideos.toMutableSet().apply {
                                    remove(oldUriStr)
                                    if (oldPath.isNotBlank()) remove(oldPath)
                                    add(newUriStr)
                                }
                                prefs.pinnedVideos = nextPinned
                                withContext(Dispatchers.Main) {
                                    _pinnedVideos.value = nextPinned
                                }
                            }
                            if (prefs.lastPublicLocalVideoUri == oldUriStr) {
                                prefs.lastPublicLocalVideoUri = newUriStr
                            }
                            com.example.data.OnyxThumbnailLoader.evictVideo(video)
                            OnyxVideoMetadataCache.removeForPath(app, oldPath)
                            pathsToScan.add(oldPath)
                            pathsToScan.add(targetFile.absolutePath)
                        } else {
                            // Roll back optimistic file path/URI if target already exists or disk rename failed
                            withContext(Dispatchers.Main) {
                                val newUriStr = optimisticNewUri.toString()
                                _normalVideosFlow.value = applyRenameToList(_normalVideosFlow.value, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                _hiddenVideosFlow.value = applyRenameToList(_hiddenVideosFlow.value, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                _supplementRegularVideosFlow.value = applyRenameToList(_supplementRegularVideosFlow.value, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                _supplementHiddenVideosFlow.value = applyRenameToList(_supplementHiddenVideosFlow.value, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                _allVideos.value = applyRenameToList(_allVideos.value, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                _selectedFolder.value?.let { folder ->
                                    val rolled = applyRenameToList(folder.videos, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                    if (rolled !== folder.videos) {
                                        _selectedFolder.value = folder.copy(videos = rolled)
                                    }
                                }
                                _vaultVideos.value = applyRenameToList(_vaultVideos.value, newUriStr, cleanTitle, video.displayName, video.uri, oldPath)
                                if (wasPinned && newUriStr != oldUriStr) {
                                    val rolledPinned = _pinnedVideos.value.toMutableSet().apply {
                                        remove(newUriStr)
                                        add(oldUriStr)
                                    }
                                    _pinnedVideos.value = rolledPinned
                                }
                            }
                        }
                    }
                }
            } catch (secEx: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && secEx is RecoverableSecurityException) {
                    pendingSender = secEx.userAction.actionIntent.intentSender
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && onNeedIntentSender != null) {
                    try {
                        val pi = MediaStore.createWriteRequest(
                            app.contentResolver,
                            listOf(video.uri)
                        )
                        pendingSender = pi.intentSender
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }

            if (pathsToScan.isNotEmpty()) {
                try {
                    MediaScannerConnection.scanFile(
                        app,
                        pathsToScan.toTypedArray(),
                        null,
                        null
                    )
                } catch (_: Exception) {
                }
            }

            if (pendingSender != null && onNeedIntentSender != null) {
                withContext(Dispatchers.Main) {
                    onNeedIntentSender.invoke(pendingSender)
                }
            }
        }
    }

    fun deleteVideo(
        video: VideoItem,
        onNeedIntentSender: ((IntentSender) -> Unit)? = null
    ) {
        deleteVideos(listOf(video), onNeedIntentSender)
    }

    /**
     * Two-phase zero-jank optimistic removal:
     * Phase 1 (immediate, < 0.2ms on Main): mutates ONLY the active screen's video list so `animateItem()`
     * glides upward at locked 60-144fps with zero background-screen recompositions.
     * Phase 2 (deferred 300ms past the slide-up glide): updates Home folder counts/sizes, secondary lists,
     * lookup maps, and resume fallback without emitting a second update on the active screen.
     */
    private fun optimisticallyRemoveFromPublicLists(
        removedIdentifiers: Set<String>,
        closeIfSelectedFolderEmpty: Boolean = true
    ) {
        if (removedIdentifiers.isEmpty()) return
        lastSwipeRemovalElapsedMs = SystemClock.elapsedRealtime()
        fun isRemoved(video: VideoItem): Boolean {
            return video.uri.toString() in removedIdentifiers ||
                (video.path.isNotBlank() && video.path in removedIdentifiers)
        }

        val activeFolder = _selectedFolder.value
        if (activeFolder != null) {
            emptyFolderExitJob?.cancel()
            emptyFolderExitJob = null
            val remainingInFolder = activeFolder.videos.filterNot(::isRemoved)
            val removedFromActiveFolder = remainingInFolder.size != activeFolder.videos.size
            if (remainingInFolder.isNotEmpty()) {
                if (removedFromActiveFolder) {
                    _selectedFolder.value = activeFolder.copy(videos = remainingInFolder)
                }
            } else if (closeIfSelectedFolderEmpty) {
                _selectedFolder.value = null
            }
            if (!removedFromActiveFolder) {
                val remainingPublic = _allVideos.value.filterNot(::isRemoved)
                if (remainingPublic.size != _allVideos.value.size) {
                    _allVideos.value = remainingPublic
                }
            }
        } else {
            val remainingPublic = _allVideos.value.filterNot(::isRemoved)
            if (remainingPublic.size != _allVideos.value.size) {
                _allVideos.value = remainingPublic
            }
        }

        // Defer secondary Home/History/Search/Resume state updates until the ~280ms slide-up glide finishes
        pendingSecondaryRemovalIdentifiers.addAll(removedIdentifiers)
        deferredSecondaryPublicSyncJob?.cancel()
        deferredSecondaryPublicSyncJob = viewModelScope.launch {
            delay(300L)
            flushDeferredSecondaryPublicRemovals()
        }
    }

    private fun flushDeferredSecondaryPublicRemovals() {
        if (pendingSecondaryRemovalIdentifiers.isEmpty()) return
        val batch = pendingSecondaryRemovalIdentifiers.toSet()
        pendingSecondaryRemovalIdentifiers.clear()
        fun isRemoved(video: VideoItem): Boolean {
            return video.uri.toString() in batch ||
                (video.path.isNotBlank() && video.path in batch)
        }

        val updatedNormal = _normalVideosFlow.value.filterNot(::isRemoved)
        if (updatedNormal.size != _normalVideosFlow.value.size) {
            _normalVideosFlow.value = updatedNormal
        }
        val updatedHidden = _hiddenVideosFlow.value.filterNot(::isRemoved)
        if (updatedHidden.size != _hiddenVideosFlow.value.size) {
            _hiddenVideosFlow.value = updatedHidden
        }
        val updatedSuppReg = _supplementRegularVideosFlow.value.filterNot(::isRemoved)
        if (updatedSuppReg.size != _supplementRegularVideosFlow.value.size) {
            _supplementRegularVideosFlow.value = updatedSuppReg
        }
        val updatedSuppHid = _supplementHiddenVideosFlow.value.filterNot(::isRemoved)
        if (updatedSuppHid.size != _supplementHiddenVideosFlow.value.size) {
            _supplementHiddenVideosFlow.value = updatedSuppHid
        }
        val updatedRaw = _rawScannedVideos.value.filterNot(::isRemoved)
        if (updatedRaw.size != _rawScannedVideos.value.size) {
            _rawScannedVideos.value = updatedRaw
        }
        val remainingPublic = _allVideos.value.filterNot(::isRemoved)
        if (remainingPublic.size != _allVideos.value.size) {
            _allVideos.value = remainingPublic
        }

        val updatedFolders = _folders.value.mapNotNull { folder ->
            val remaining = folder.videos.filterNot(::isRemoved)
            when {
                remaining.isEmpty() -> null
                remaining.size == folder.videos.size -> folder
                else -> folder.copy(videos = remaining)
            }
        }
        if (updatedFolders != _folders.value) {
            _folders.value = updatedFolders
        }

        val updatedDiscovered = _allDiscoveredFolders.value.mapNotNull { folder ->
            val remaining = folder.videos.filterNot(::isRemoved)
            when {
                remaining.isEmpty() -> null
                remaining.size == folder.videos.size -> folder
                else -> folder.copy(videos = remaining)
            }
        }
        if (updatedDiscovered != _allDiscoveredFolders.value) {
            _allDiscoveredFolders.value = updatedDiscovered
        }

        // Keep O(1) folder lookup maps in sync without hitting disk
        val byBucket = HashMap<String, List<VideoItem>>(updatedFolders.size)
        val byParent = HashMap<String, List<VideoItem>>(updatedFolders.size)
        val byName = HashMap<String, List<VideoItem>>(updatedFolders.size)
        updatedFolders.forEach { folder ->
            val folderVideos = folder.videos
            if (folder.bucketId.isNotBlank()) {
                byBucket[folder.bucketId] = folderVideos
            }
            val normalizedFolderPath = folder.path.trim().trimEnd('/').lowercase(Locale.US)
            if (normalizedFolderPath.isNotBlank()) {
                byParent[normalizedFolderPath] = folderVideos
            }
            val normalizedName = folder.name.trim().lowercase(Locale.US)
            if (normalizedName.isNotBlank() && !byName.containsKey(normalizedName)) {
                byName[normalizedName] = folderVideos
            }
        }
        folderVideosByBucketId = byBucket
        folderVideosByParentPath = byParent
        folderVideosByName = byName

        _lastPlayedVideo.value?.let { currentLast ->
            if (isRemoved(currentLast)) {
                val nextLast = remainingPublic
                    .asSequence()
                    .filter { !it.isSampleStream && !OnyxVaultHeaderLock.isVaultPath(it.uri.toString()) }
                    .filter { it.lastPlayedTimestamp > 0L }
                    .maxByOrNull { it.lastPlayedTimestamp }
                _lastPlayedVideo.value = nextLast ?: if (suppressUnwatchedResumeFallback) null else remainingPublic.firstOrNull()
            }
        }
    }

    /**
     * Two-phase zero-jank watch-history patch:
     * Updates ONLY `_allVideos` immediately (feeding HistoryScreen), then patches `_rawScannedVideos`,
     * `_folders`, and `_selectedFolder` 300ms later once the upward glide finishes.
     */
    private fun optimisticallyUpdateVideoHistoryFields(
        uriString: String,
        lastPositionMs: Long,
        watchCount: Int,
        lastPlayedTimestamp: Long,
        explicitWatched: Boolean?
    ) {
        lastSwipeRemovalElapsedMs = SystemClock.elapsedRealtime()
        fun patch(video: VideoItem): VideoItem {
            return if (video.uri.toString() == uriString) {
                video.copy(
                    lastPositionMs = lastPositionMs,
                    watchCount = watchCount,
                    lastPlayedTimestamp = lastPlayedTimestamp,
                    explicitWatched = explicitWatched
                )
            } else {
                video
            }
        }

        _allVideos.value = _allVideos.value.map(::patch)

        pendingSecondaryHistoryPatches[uriString] = SavedVideoProgress(
            uriString = uriString,
            positionMs = lastPositionMs,
            durationMs = 0L,
            watchCount = watchCount,
            lastPlayedTimestamp = lastPlayedTimestamp,
            explicitWatched = explicitWatched
        )
        deferredSecondaryHistorySyncJob?.cancel()
        deferredSecondaryHistorySyncJob = viewModelScope.launch {
            delay(300L)
            flushDeferredSecondaryHistoryPatches()
        }
    }

    private fun flushDeferredSecondaryHistoryPatches() {
        if (pendingSecondaryHistoryPatches.isEmpty()) return
        val patchMap = pendingSecondaryHistoryPatches.toMap()
        pendingSecondaryHistoryPatches.clear()
        fun patch(video: VideoItem): VideoItem {
            val p = patchMap[video.uri.toString()] ?: return video
            return video.copy(
                lastPositionMs = p.positionMs,
                watchCount = p.watchCount,
                lastPlayedTimestamp = p.lastPlayedTimestamp,
                explicitWatched = p.explicitWatched
            )
        }

        _normalVideosFlow.value = _normalVideosFlow.value.map(::patch)
        _hiddenVideosFlow.value = _hiddenVideosFlow.value.map(::patch)
        _supplementRegularVideosFlow.value = _supplementRegularVideosFlow.value.map(::patch)
        _supplementHiddenVideosFlow.value = _supplementHiddenVideosFlow.value.map(::patch)
        _rawScannedVideos.value = _rawScannedVideos.value.map(::patch)
        _folders.value = _folders.value.map { folder ->
            if (folder.videos.any { it.uri.toString() in patchMap }) {
                folder.copy(videos = folder.videos.map(::patch))
            } else {
                folder
            }
        }
        _selectedFolder.value?.let { selected ->
            if (selected.videos.any { it.uri.toString() in patchMap }) {
                _selectedFolder.value = selected.copy(videos = selected.videos.map(::patch))
            }
        }
    }

    /**
     * Point 5B: Single-Confirmation Instant Delete (Zero OS Secondary Popup):
     * Immediately removes the deleted video(s) from _rawScannedVideos, _allVideos, and _folders and clears selection mode (< 1ms on Main),
     * then offloads SharedPreferences updates, thumbnail eviction, and file deletion completely to Dispatchers.IO.
     */
    fun deleteVideos(
        videos: List<VideoItem>,
        onNeedIntentSender: ((IntentSender) -> Unit)? = null
    ) {
        if (videos.isEmpty()) return
        val app = getApplication<Application>()
        val resolver = app.contentResolver

        // 1. Instant optimistic UI dismissal on Main (zero prefs/disk/Binder I/O)
        val deletedUriSet = videos.map { it.uri }.toSet()
        val deletedIdentifiers = buildSet {
            videos.forEach { video ->
                add(video.uri.toString())
                if (video.path.isNotBlank()) add(video.path)
            }
        }
        val activeEngineUri = playerEngine.currentVideo.value?.uri
        if (activeEngineUri != null && activeEngineUri in deletedUriSet) {
            playerEngine.stopAndClearCurrentVideo()
        }
        val emptiedPinnedBuckets = _folders.value
            .filter { folder ->
                folder.bucketId in _pinnedFolders.value &&
                    folder.videos.all { v ->
                        v.uri.toString() in deletedIdentifiers || (v.path.isNotBlank() && v.path in deletedIdentifiers)
                    }
            }
            .mapTo(HashSet()) { it.bucketId }
        if (deletedIdentifiers.any { it in _pinnedVideos.value }) {
            _pinnedVideos.value = _pinnedVideos.value - deletedIdentifiers
        }
        if (emptiedPinnedBuckets.isNotEmpty()) {
            _pinnedFolders.value = _pinnedFolders.value - emptiedPinnedBuckets
        }
        clearMultiSelection()
        optimisticallyRemoveFromPublicLists(deletedIdentifiers, closeIfSelectedFolderEmpty = true)
        playerEngine.showGlassToast(
            if (videos.size == 1) localizedString(R.string.toast_deleted_single, videos.first().title)
            else localizedPlural(R.plurals.toast_deleted_videos, videos.size, videos.size)
        )

        // 2. Offload prefs writes, thumbnail cache eviction, and disk/MediaStore deletion to Dispatchers.IO
        viewModelScope.launch(Dispatchers.IO) {
            val currentPinnedVideos = prefs.pinnedVideos
            if (deletedIdentifiers.any { it in currentPinnedVideos }) {
                prefs.pinnedVideos = currentPinnedVideos - deletedIdentifiers
            }
            if (emptiedPinnedBuckets.isNotEmpty()) {
                val currentPinnedFolders = prefs.pinnedFolders
                if (emptiedPinnedBuckets.any { it in currentPinnedFolders }) {
                    prefs.pinnedFolders = currentPinnedFolders - emptiedPinnedBuckets
                }
            }
            videos.forEach { video ->
                val uriStr = video.uri.toString()
                prefs.markVideoDeleted(uriStr)
                if (video.path.isNotBlank()) {
                    prefs.markVideoDeleted(video.path)
                }
                prefs.removeVideoFromHistory(uriStr)
                com.example.data.OnyxThumbnailLoader.evictVideo(video)
                com.example.data.VideoThumbnailCache.evict(uriStr, video.id)
                if (video.path.isNotBlank()) {
                    OnyxVideoMetadataCache.removeForPath(app, video.path)
                }
            }
            if (prefs.lastPublicLocalVideoUri in deletedIdentifiers) {
                prefs.lastPublicLocalVideoUri = null
            }

            val hasAllFilesAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
            val failedContentUris = mutableListOf<Uri>()
            var firstRecoverableSender: IntentSender? = null
            val scannedPaths = mutableListOf<String>()

            videos.forEach { video ->
                val resolvedPath = video.path.ifBlank {
                    resolveRealPathFromContentUri(app, video.uri).orEmpty()
                }
                var deletedDirectlyFromDisk = false
                if (resolvedPath.isNotBlank()) {
                    try {
                        val file = File(resolvedPath)
                        if (file.exists()) {
                            deletedDirectlyFromDisk = file.delete()
                        }
                        scannedPaths.add(resolvedPath)
                    } catch (_: Exception) {
                    }
                }

                try {
                    if (video.uri.scheme == "content") {
                        val deletedRows = resolver.delete(video.uri, null, null)
                        if (deletedRows == 0 && !deletedDirectlyFromDisk && !hasAllFilesAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            failedContentUris.add(video.uri)
                        }
                    }
                } catch (secEx: SecurityException) {
                    if (!deletedDirectlyFromDisk && !hasAllFilesAccess) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            failedContentUris.add(video.uri)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && secEx is RecoverableSecurityException) {
                            if (firstRecoverableSender == null) {
                                firstRecoverableSender = secEx.userAction.actionIntent.intentSender
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            if (scannedPaths.isNotEmpty()) {
                try {
                    MediaScannerConnection.scanFile(
                        app,
                        scannedPaths.toTypedArray(),
                        null,
                        null
                    )
                } catch (_: Exception) {
                }
            }

            if (!hasAllFilesAccess && (failedContentUris.isNotEmpty() || firstRecoverableSender != null) && onNeedIntentSender != null) {
                withContext(Dispatchers.Main) {
                    if (failedContentUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        try {
                            val pi = MediaStore.createDeleteRequest(resolver, failedContentUris)
                            onNeedIntentSender.invoke(pi.intentSender)
                        } catch (_: Exception) {
                        }
                    } else if (firstRecoverableSender != null) {
                        onNeedIntentSender.invoke(firstRecoverableSender!!)
                    }
                }
            }
        }
    }

    fun removeVideoFromWatchHistory(video: VideoItem) {
        val uriStr = video.uri.toString()
        optimisticallyUpdateVideoHistoryFields(
            uriString = uriStr,
            lastPositionMs = 0L,
            watchCount = 0,
            lastPlayedTimestamp = 0L,
            explicitWatched = null
        )
        playerEngine.showGlassToast(localizedString(R.string.toast_removed_from_history))
        viewModelScope.launch(Dispatchers.IO) {
            prefs.removeVideoFromHistory(uriStr)
        }
    }

    fun removeVideoFromWatchHistoryWithSnapshot(video: VideoItem): SavedVideoProgress? {
        val uriStr = video.uri.toString()
        val snapshot = SavedVideoProgress(
            uriString = uriStr,
            positionMs = video.lastPositionMs,
            durationMs = video.durationMs,
            watchCount = video.watchCount.coerceAtLeast(1),
            lastPlayedTimestamp = video.lastPlayedTimestamp.takeIf { it > 0L } ?: System.currentTimeMillis(),
            explicitWatched = video.explicitWatched,
            displayName = video.displayName,
            title = video.title,
            sizeBytes = video.sizeBytes
        )
        optimisticallyUpdateVideoHistoryFields(
            uriString = uriStr,
            lastPositionMs = 0L,
            watchCount = 0,
            lastPlayedTimestamp = 0L,
            explicitWatched = null
        )
        viewModelScope.launch(Dispatchers.IO) {
            prefs.removeVideoFromHistory(uriStr)
        }
        return snapshot
    }

    fun restoreVideoWatchHistorySnapshot(snapshot: SavedVideoProgress) {
        optimisticallyUpdateVideoHistoryFields(
            uriString = snapshot.uriString,
            lastPositionMs = snapshot.positionMs,
            watchCount = snapshot.watchCount,
            lastPlayedTimestamp = snapshot.lastPlayedTimestamp,
            explicitWatched = snapshot.explicitWatched
        )
        viewModelScope.launch(Dispatchers.IO) {
            prefs.restoreVideoProgressSnapshot(snapshot)
        }
    }

    fun clearWatchHistory() {
        prefs.clearWatchHistory()
        refreshSavedMetadataOnItems()
        playerEngine.showGlassToast(localizedString(R.string.toast_history_cleared))
    }

    fun toggleBackgroundPlay() {
        if (_isPlayingFromVault.value) {
            _isBackgroundPlayEnabled.value = false
            OnyxMediaSessionBridge.setBackgroundPlayEnabled(false)
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
            playerEngine.showGlassToast(localizedString(R.string.toast_bg_play_disabled_vault), isCritical = true)
            return
        }
        val next = !_isBackgroundPlayEnabled.value
        _isBackgroundPlayEnabled.value = next
        OnyxMediaSessionBridge.setBackgroundPlayEnabled(next)
        if (_globalSettings.value.rememberState.backgroundPlay) {
            prefs.backgroundPlayEnabled = next
        }
        if (next && playerEngine.currentVideo.value != null) {
            OnyxMediaSessionBridge.ensureServiceConnected(getApplication())
        } else if (!next && !playerEngine.isMusicOnlyMode.value && !_isCustomPopupActive.value) {
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false,
                keepForegroundSession = playerEngine.hasLoadedMediaItem()
            )
        }
        playerEngine.showGlassToast(
            localizedString(if (next) R.string.toast_bg_audio_on else R.string.toast_bg_audio_off)
        )
    }

    fun reopenActiveBackgroundPlayerIfPresent() {
        if (_isPlayingFromVault.value || _isExternalIntentSession.value) return
        if (playerEngine.currentVideo.value != null) {
            closeDedicatedSystemPipIfActive(pausePlayback = false)
            dismissCustomResizablePopup(restoreToFullscreen = false, pauseIfConfigured = false)
            _isInAppPipActive.value = false
            _isPlayerFullScreenOpen.value = true
        }
    }

    fun toggleNightMode() {
        val next = !_isNightModeEnabled.value
        _isNightModeEnabled.value = next
        if (_globalSettings.value.rememberState.nightMode) {
            prefs.nightModeEnabled = next
        }
        playerEngine.showGlassToast(
            localizedString(if (next) R.string.toast_eyecare_on else R.string.toast_eyecare_off)
        )
    }

    fun setDoubleTapSkipSeconds(seconds: Int) {
        _doubleTapSkipSec.value = seconds
        updateGestureConfig { it.copy(doubleTapSkipSec = seconds) }
        playerEngine.showGlassToast(localizedString(R.string.toast_double_tap_skip, seconds))
    }

    fun setVirtualBrightness(value: Float) {
        val clamped = value.coerceIn(0f, 1.0f)
        _virtualBrightness.value = clamped
        if (_globalSettings.value.rememberState.screenBrightness) {
            prefs.virtualBrightness = clamped
        }
    }

    fun togglePinnedRibbonItem(item: QuickActionItem) {
        val current = _pinnedRibbonItems.value.toMutableList()
        if (current.contains(item)) {
            if (current.size > 1) current.remove(item)
        } else {
            current.add(item)
        }
        _pinnedRibbonItems.value = current
        prefs.pinnedRibbonIds = current.map { it.id }
    }

    fun movePinnedRibbonItem(item: QuickActionItem, direction: Int) {
        val current = _pinnedRibbonItems.value.toMutableList()
        val idx = current.indexOf(item)
        if (idx == -1) return
        val newIdx = (idx + direction).coerceIn(0, current.lastIndex)
        if (newIdx == idx) return
        val removed = current.removeAt(idx)
        current.add(newIdx, removed)
        _pinnedRibbonItems.value = current
        prefs.pinnedRibbonIds = current.map { it.id }
    }

    fun reorderPinnedRibbonItems(fromIndex: Int, toIndex: Int) {
        val current = _pinnedRibbonItems.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        _pinnedRibbonItems.value = current
        prefs.pinnedRibbonIds = current.map { it.id }
    }

    fun swapOrMoveHudSlotToSlot(fromSlot: HudSlotPosition, toSlot: HudSlotPosition) {
        if (fromSlot == toSlot) return
        val currentMap = _hudSlotAssignments.value.toMutableMap()
        val fromItem = currentMap[fromSlot] ?: return
        val toItem = currentMap[toSlot]
        currentMap[toSlot] = fromItem
        currentMap[fromSlot] = toItem
        _hudSlotAssignments.value = currentMap
        prefs.saveHudSlotAssignments(currentMap)
        playerEngine.showGlassToast(localizedString(R.string.toast_placed_on_hud, fromItem.label))
    }

    fun removeHudSlotToRibbon(slot: HudSlotPosition) {
        val currentMap = _hudSlotAssignments.value.toMutableMap()
        val removedItem = currentMap[slot] ?: return
        currentMap[slot] = null
        _hudSlotAssignments.value = currentMap
        prefs.saveHudSlotAssignments(currentMap)

        val currentRibbon = _pinnedRibbonItems.value.toMutableList()
        if (!currentRibbon.contains(removedItem)) {
            currentRibbon.add(0, removedItem)
            _pinnedRibbonItems.value = currentRibbon
            prefs.pinnedRibbonIds = currentRibbon.map { it.id }
        }
        playerEngine.showGlassToast(localizedString(R.string.toast_moved_to_ribbon, removedItem.label))
    }

    fun assignRibbonItemToHudSlot(item: QuickActionItem, targetSlot: HudSlotPosition? = null) {
        val currentMap = _hudSlotAssignments.value.toMutableMap()
        val slotToUse = targetSlot ?: HudSlotPosition.entries.firstOrNull { currentMap[it] == null }
        if (slotToUse == null) {
            playerEngine.showGlassToast(localizedString(R.string.toast_hud_slots_filled))
            return
        }
        val previousItemInSlot = currentMap[slotToUse]
        // If item was already in another HUD slot, clear that slot
        HudSlotPosition.entries.forEach { pos ->
            if (currentMap[pos] == item) {
                currentMap[pos] = null
            }
        }
        currentMap[slotToUse] = item
        _hudSlotAssignments.value = currentMap
        prefs.saveHudSlotAssignments(currentMap)

        val currentRibbon = _pinnedRibbonItems.value.toMutableList()
        currentRibbon.remove(item)
        if (previousItemInSlot != null && !currentRibbon.contains(previousItemInSlot)) {
            currentRibbon.add(0, previousItemInSlot)
        }
        _pinnedRibbonItems.value = currentRibbon
        prefs.pinnedRibbonIds = currentRibbon.map { it.id }
        playerEngine.showGlassToast(localizedString(R.string.toast_placed_on_hud, item.label))
    }

    fun applyHudSlotAssignments(
        newAssignments: Map<HudSlotPosition, QuickActionItem?>,
        newRibbonOrder: List<QuickActionItem>? = null
    ) {
        val previousAssignments = _hudSlotAssignments.value
        _hudSlotAssignments.value = newAssignments
        prefs.saveHudSlotAssignments(newAssignments)

        val activeHudItems = newAssignments.values.filterNotNull().toSet()
        val baseRibbon = (newRibbonOrder ?: _pinnedRibbonItems.value)
            .filter { it != QuickActionItem.DECODER_BADGE && it !in activeHudItems }
            .distinct()
            .toMutableList()
        // Add any item that was removed from the HUD back to the ribbon if not already present
        previousAssignments.values.filterNotNull().forEach { oldHudItem ->
            if (oldHudItem != QuickActionItem.DECODER_BADGE && oldHudItem !in activeHudItems && !baseRibbon.contains(oldHudItem)) {
                baseRibbon.add(oldHudItem)
            }
        }
        // Ensure every remaining non-HUD tool exists cleanly in ribbonOrder
        QuickActionItem.entries.forEach { tool ->
            if (tool != QuickActionItem.DECODER_BADGE && tool !in activeHudItems && !baseRibbon.contains(tool)) {
                baseRibbon.add(tool)
            }
        }
        _pinnedRibbonItems.value = baseRibbon
        prefs.pinnedRibbonIds = baseRibbon.map { it.id }
    }

    fun resetHudSlotsToDefault() {
        val defaultMap = HudSlotPosition.entries.associateWith { it.defaultItem }
        _hudSlotAssignments.value = defaultMap
        prefs.saveHudSlotAssignments(defaultMap)

        val defaultHudSet = defaultMap.values.filterNotNull().toSet()
        val defaultRibbon = QuickActionItem.entries
            .filter { it != QuickActionItem.DECODER_BADGE && it !in defaultHudSet }
        _pinnedRibbonItems.value = defaultRibbon
        prefs.pinnedRibbonIds = defaultRibbon.map { it.id }
    }

    // ========================================================================
    // SPEC 7: PRIVATE FOLDER VAULT ACTIONS (.onyx_vault STORAGE & SMART LOCK)
    // ========================================================================

    fun setupOrUpdateVaultPin(newPin: String, recoveryPhrase: String = "") {
        if (newPin.length != 4) return
        prefs.setVaultPin(newPin, recoveryPhrase)
        _isVaultPinConfigured.value = true
        _isVaultUnlocked.value = true
        _vaultBiometricNotice.value = null
        refreshVaultVideosList(_rawScannedVideos.value)
    }

    fun clearVaultPinAndResetSecurity() {
        prefs.clearVaultPin()
        com.example.security.OnyxVaultBiometricHelper.clearKeystoreGuard()
        _isVaultPinConfigured.value = false
        _isVaultBiometricEnabled.value = false
        _isVaultUnlocked.value = false
        _isPlayingFromVault.value = false
        _vaultBiometricNotice.value = null
    }

    fun attemptUnlockVaultWithPin(pin: String): Boolean {
        val matched = prefs.verifyVaultPin(pin)
        if (matched) {
            vaultBackgroundedAtMs = 0L
            _vaultBiometricNotice.value = null
            _isVaultUnlocked.value = true
            refreshVaultVideosList(_rawScannedVideos.value)
        }
        return matched
    }

    fun attemptUnlockVaultWithRecovery(phrase: String): Boolean {
        val matched = prefs.verifyVaultRecoveryPhrase(phrase)
        if (matched) {
            vaultBackgroundedAtMs = 0L
            _vaultBiometricNotice.value = null
            _isVaultUnlocked.value = true
            refreshVaultVideosList(_rawScannedVideos.value)
        }
        return matched
    }

    fun unlockVaultWithBiometrics(): Boolean {
        if (!_isVaultPinConfigured.value || !_isVaultBiometricEnabled.value) return false
        vaultBackgroundedAtMs = 0L
        _vaultBiometricNotice.value = null
        _isVaultUnlocked.value = true
        refreshVaultVideosList(_rawScannedVideos.value)
        return true
    }

    fun setVaultBiometricEnabled(enabled: Boolean) {
        if (enabled && !_isVaultPinConfigured.value) return
        prefs.vaultBiometricEnabled = enabled
        _isVaultBiometricEnabled.value = enabled
        _vaultBiometricNotice.value = null
        if (enabled) {
            prefs.vaultBiometricPromptDismissed = true
            _isVaultBiometricPromptDismissed.value = true
        } else {
            com.example.security.OnyxVaultBiometricHelper.clearKeystoreGuard()
        }
    }

    fun dismissVaultBiometricOnboardingPrompt() {
        prefs.vaultBiometricPromptDismissed = true
        _isVaultBiometricPromptDismissed.value = true
    }

    fun handleVaultBiometricKeyInvalidated() {
        prefs.vaultBiometricEnabled = false
        _isVaultBiometricEnabled.value = false
        com.example.security.OnyxVaultBiometricHelper.clearKeystoreGuard()
        _vaultBiometricNotice.value = localizedString(R.string.toast_vault_new_biometric)
    }

    fun postVaultBiometricNotice(message: String) {
        _vaultBiometricNotice.value = message
    }

    fun clearVaultBiometricNotice() {
        _vaultBiometricNotice.value = null
    }

    fun lockVaultImmediately() {
        com.example.data.OnyxThumbnailLoader.clearVaultMemoryCache()
        _isVaultUnlocked.value = false
        _isPlayingFromVault.value = false
        val currentPlayingUri = playerEngine.currentVideo.value?.uri?.toString()
        if (currentPlayingUri != null && (currentPlayingUri in _lockedVaultUris.value || OnyxVaultHeaderLock.isVaultPath(currentPlayingUri))) {
            playerEngine.pause()
        }
    }

    fun setVaultLayoutMode(mode: LayoutMode) {
        if (_vaultLayoutMode.value == mode) return
        prefs.vaultLayoutMode = mode
        _vaultLayoutMode.value = mode
        _isVaultGridView.value = mode == LayoutMode.GRID
    }

    fun cycleVaultLayoutMode() {
        val next = when (_vaultLayoutMode.value) {
            LayoutMode.LIST -> LayoutMode.COMPACT_LIST
            LayoutMode.COMPACT_LIST -> LayoutMode.GRID
            LayoutMode.GRID -> LayoutMode.LIST
        }
        setVaultLayoutMode(next)
    }

    fun setVaultGridView(enabled: Boolean) {
        setVaultLayoutMode(if (enabled) LayoutMode.GRID else LayoutMode.LIST)
    }

    fun toggleVaultGridView() {
        cycleVaultLayoutMode()
    }

    fun moveVideosToPrivateVault(
        uris: Collection<String>,
        onNeedIntentSender: ((IntentSender) -> Unit)? = null
    ) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()

        // Android 11+ (API 30+): Instant 0-byte same-volume Vault move + 4 KB header lock
        // requires All Files Access. Never silently start a giant copy or hide items before locking.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            _showVaultAllFilesAccessDialog.value = true
            return
        }

        val uriSet = uris.toSet()
        val matchedVideos = _rawScannedVideos.value.filter { it.uri.toString() in uriSet }.ifEmpty {
            _allVideos.value.filter { it.uri.toString() in uriSet }
        }
        if (matchedVideos.isEmpty()) return
        clearMultiSelection()

        val optimisticIds = buildSet(matchedVideos.size * 2) {
            matchedVideos.forEach { video ->
                add(video.uri.toString())
                if (video.path.isNotBlank()) add(video.path)
            }
        }
        val activeUriNow = playerEngine.currentVideo.value?.uri?.toString()
        if (activeUriNow != null && activeUriNow in optimisticIds && !_isVaultUnlocked.value) {
            playerEngine.stopAndClearCurrentVideo()
        }
        val actionStartMs = SystemClock.elapsedRealtime()
        val selectedFolderBucketBeforeLock = _selectedFolder.value?.bucketId
        // Instant optimistic removal on Main so LazyColumn's animateItem() glides smoothly with zero bounce
        optimisticallyRemoveFromPublicLists(optimisticIds, closeIfSelectedFolderEmpty = true)

        val thresholdSecSnapshot = _globalSettings.value.newTagPeriod.durationSeconds
        val sortFieldSnapshot = _videoSortField.value
        val sortOrderSnapshot = _videoSortOrder.value

        viewModelScope.launch(Dispatchers.IO) {
            val primaryVaultDir = OnyxVaultHeaderLock.ensurePrimaryVaultDir()
            val succeededIdentifiers = mutableListOf<String>()
            val succeededVideos = mutableListOf<VideoItem>()
            val movedOriginalPaths = mutableListOf<String>()
            val newVaultItems = mutableListOf<VideoItem>()
            var failureMessage: String? = null

            matchedVideos.forEach { video ->
                val uriStr = video.uri.toString()
                val originalFilePath = video.path.ifBlank {
                    resolveRealPathFromContentUri(app, video.uri).orEmpty()
                }
                val srcFile = originalFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
                if (srcFile == null || !srcFile.exists() || !srcFile.isFile) {
                    if (failureMessage == null) {
                        failureMessage = localizedString(R.string.toast_vault_locate_failed, video.title)
                    }
                    return@forEach
                }

                val capturedLastModifiedMs = srcFile.lastModified()
                    .takeIf { it > 0L }
                    ?: (video.dateModifiedSec * 1000L)
                val expectedSizeBytes = srcFile.length().takeIf { it > 0L } ?: video.sizeBytes
                val vaultId = UUID.randomUUID().toString()
                val targetOxvFile = File(
                    primaryVaultDir,
                    "$vaultId${OnyxVaultHeaderLock.VAULT_FILE_EXTENSION}"
                )

                var lockedOk = false
                var usedCrossVolumeCopy = false

                // 1. Atomic same-volume move (<0.1s, 0 extra bytes) + 4 KB in-place header lock
                val movedAtomically = try {
                    srcFile.renameTo(targetOxvFile) && targetOxvFile.exists()
                } catch (_: Exception) {
                    false
                }

                if (movedAtomically) {
                    try {
                        OnyxVaultHeaderLock.toggleHeaderLockInPlace(targetOxvFile, vaultId)
                        lockedOk = true
                    } catch (_: Throwable) {
                        // Roll back atomically so no file is ever corrupted or lost
                        try {
                            targetOxvFile.renameTo(srcFile)
                        } catch (_: Throwable) {
                        }
                        if (failureMessage == null) {
                            failureMessage = localizedString(R.string.toast_vault_lock_safe_failed, video.title)
                        }
                    }
                } else {
                    // 2. Cross-volume fallback (only when source is on a removable SD card)
                    val requiredBytes = expectedSizeBytes + (512L * 1024L * 1024L)
                    val availableBytes = try {
                        StatFs(primaryVaultDir.absolutePath).availableBytes
                    } catch (_: Exception) {
                        0L
                    }
                    if (availableBytes < requiredBytes) {
                        if (failureMessage == null) {
                            failureMessage = localizedString(
                                R.string.toast_vault_not_enough_space,
                                video.title,
                                formatFileSize(requiredBytes)
                            )
                        }
                    } else {
                        val tmpFile = File(primaryVaultDir, "$vaultId.tmp")
                        try {
                            var copiedBytes = 0L
                            FileInputStream(srcFile).use { input ->
                                FileOutputStream(tmpFile).use { output ->
                                    val buf = ByteArray(128 * 1024)
                                    while (true) {
                                        yield()
                                        val read = input.read(buf)
                                        if (read <= 0) break
                                        output.write(buf, 0, read)
                                        copiedBytes += read
                                    }
                                    output.flush()
                                    output.fd.sync()
                                }
                            }
                            if (copiedBytes > 0L && tmpFile.renameTo(targetOxvFile) && targetOxvFile.exists()) {
                                try {
                                    OnyxVaultHeaderLock.toggleHeaderLockInPlace(targetOxvFile, vaultId)
                                    lockedOk = true
                                    usedCrossVolumeCopy = true
                                } catch (_: Throwable) {
                                    try {
                                        targetOxvFile.delete()
                                    } catch (_: Throwable) {
                                    }
                                    if (failureMessage == null) {
                                        failureMessage = localizedString(R.string.toast_vault_header_lock_failed, video.title)
                                    }
                                }
                            } else if (failureMessage == null) {
                                failureMessage = localizedString(R.string.toast_vault_copy_failed, video.title)
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            if (failureMessage == null) {
                                failureMessage = localizedString(R.string.toast_vault_move_failed, video.title)
                            }
                        } finally {
                            if (tmpFile.exists()) {
                                try {
                                    tmpFile.delete()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                }

                if (!lockedOk || !targetOxvFile.exists()) {
                    return@forEach
                }

                if (capturedLastModifiedMs > 0L) {
                    try {
                        targetOxvFile.setLastModified(capturedLastModifiedMs)
                    } catch (_: Exception) {
                    }
                }

                // Register header lock in memory immediately before saving metadata & updating UI
                OnyxVaultHeaderLock.registerLockedFile(targetOxvFile.absolutePath, vaultId)

                val entry = VaultMediaEntry(
                    originalUriString = uriStr,
                    originalFileName = video.displayName,
                    originalPath = originalFilePath,
                    originalBucketId = video.bucketId,
                    originalBucketName = video.bucketName,
                    vaultFilePath = targetOxvFile.absolutePath,
                    title = video.title,
                    durationMs = video.durationMs,
                    sizeBytes = expectedSizeBytes,
                    width = video.width,
                    height = video.height,
                    dateAddedSec = video.dateAddedSec,
                    dateModifiedSec = video.dateModifiedSec,
                    originalLastModifiedMs = capturedLastModifiedMs,
                    mimeType = video.mimeType,
                    isHeaderLocked = true,
                    id = vaultId
                )
                prefs.addVaultMediaEntry(entry)

                // Delete original only after cross-volume copy + header lock succeeded
                if (usedCrossVolumeCopy && srcFile.exists()) {
                    try {
                        srcFile.delete()
                    } catch (_: Exception) {
                    }
                }

                // Evict public thumbnails & remove old entry from MediaStore so it vanishes from Gallery & Home
                com.example.data.OnyxThumbnailLoader.evictVideo(video)
                movedOriginalPaths.add(originalFilePath)
                try {
                    if (video.uri.scheme == "content") {
                        app.contentResolver.delete(video.uri, null, null)
                    }
                } catch (_: Exception) {
                }
                try {
                    app.contentResolver.delete(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        "${MediaStore.MediaColumns.DATA}=?",
                        arrayOf(originalFilePath)
                    )
                } catch (_: Exception) {
                }

                succeededIdentifiers.add(uriStr)
                if (originalFilePath.isNotBlank()) {
                    succeededIdentifiers.add(originalFilePath)
                }
                succeededVideos.add(video)

                val playUri = Uri.fromFile(targetOxvFile)
                val uniqueIdentity = entry.vaultFilePath
                var stableHash = -3750763034362895579L
                for (ch in uniqueIdentity) {
                    stableHash = (stableHash xor ch.code.toLong()) * 1099511628211L
                }
                val stableVaultId = (stableHash and Long.MAX_VALUE).coerceAtLeast(1_000_000_000L)
                val effectiveModifiedSec = targetOxvFile.lastModified().takeIf { it > 0L }?.div(1000L)
                    ?: entry.dateModifiedSec.takeIf { it > 0L }
                    ?: entry.dateAddedSec
                val saved = prefs.getVideoProgress(entry.originalUriString)
                    ?: prefs.getVideoProgress(playUri.toString())
                newVaultItems.add(
                    VideoItem(
                        id = stableVaultId,
                        uri = playUri,
                        title = entry.title,
                        displayName = entry.originalFileName,
                        durationMs = entry.durationMs,
                        sizeBytes = entry.sizeBytes,
                        dateAddedSec = entry.dateAddedSec,
                        dateModifiedSec = effectiveModifiedSec,
                        width = entry.width,
                        height = entry.height,
                        frameRate = 60f,
                        bucketId = entry.originalBucketId,
                        bucketName = entry.originalBucketName,
                        path = entry.vaultFilePath,
                        mimeType = entry.mimeType,
                        lastPositionMs = saved?.positionMs ?: 0L,
                        watchCount = saved?.watchCount ?: 0,
                        lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
                        isSampleStream = false,
                        explicitWatched = saved?.explicitWatched,
                        newThresholdSeconds = thresholdSecSnapshot
                    )
                )
            }

            if (movedOriginalPaths.isNotEmpty()) {
                try {
                    MediaScannerConnection.scanFile(
                        app,
                        movedOriginalPaths.toTypedArray(),
                        null,
                        null
                    )
                } catch (_: Exception) {
                }
            }

            val succeededSet = succeededIdentifiers.toSet()
            val updatedLocked = if (succeededIdentifiers.isNotEmpty()) {
                if (prefs.lastPublicLocalVideoUri in succeededSet) {
                    prefs.lastPublicLocalVideoUri = null
                }
                val currentPinnedVideos = prefs.pinnedVideos
                if (succeededSet.any { it in currentPinnedVideos }) {
                    prefs.pinnedVideos = currentPinnedVideos - succeededSet
                }
                prefs.lockVideosInVault(succeededIdentifiers)
            } else {
                _lockedVaultUris.value
            }

            val succeededUriSet = succeededVideos.mapTo(HashSet(succeededVideos.size)) { it.uri.toString() }
            val failedVideos = matchedVideos.filter { it.uri.toString() !in succeededUriSet }

            // Reflect newly vaulted items into _vaultVideos immediately (0ms wait once 1ms renameTo finishes)
            // so opening the Vault right after locking shows them instantaneously.
            if (newVaultItems.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    _lockedVaultUris.value = updatedLocked
                    val combinedVault = (_vaultVideos.value + newVaultItems).distinctBy { it.uri.toString() }
                    _vaultVideos.value = scanner.sortVideos(combinedVault, sortFieldSnapshot, sortOrderSnapshot)
                }
            }

            // Let the active public glide-up settle undisturbed when IO succeeds instantaneously (< 340ms);
            // roll back immediately without waiting if any video failed.
            if (failedVideos.isEmpty()) {
                val elapsedMs = SystemClock.elapsedRealtime() - actionStartMs
                val remainingGlideMs = 340L - elapsedMs
                if (remainingGlideMs > 0L) {
                    delay(remainingGlideMs)
                }
            }

            withContext(Dispatchers.Main) {
                if (succeededVideos.isNotEmpty()) {
                    _normalVideosFlow.value = _normalVideosFlow.value.filterNot { video ->
                        video.uri.toString() in succeededSet ||
                            (video.path.isNotBlank() && video.path in succeededSet)
                    }
                    _hiddenVideosFlow.value = _hiddenVideosFlow.value.filterNot { video ->
                        video.uri.toString() in succeededSet ||
                            (video.path.isNotBlank() && video.path in succeededSet)
                    }
                    _supplementRegularVideosFlow.value = _supplementRegularVideosFlow.value.filterNot { video ->
                        video.uri.toString() in succeededSet ||
                            (video.path.isNotBlank() && video.path in succeededSet)
                    }
                    _supplementHiddenVideosFlow.value = _supplementHiddenVideosFlow.value.filterNot { video ->
                        video.uri.toString() in succeededSet ||
                            (video.path.isNotBlank() && video.path in succeededSet)
                    }
                    _rawScannedVideos.value = _rawScannedVideos.value.filterNot { video ->
                        video.uri.toString() in succeededSet ||
                            (video.path.isNotBlank() && video.path in succeededSet)
                    }
                    _lockedVaultUris.value = updatedLocked
                    if (succeededSet.any { it in _pinnedVideos.value } || succeededUriSet.any { it in _pinnedVideos.value }) {
                        _pinnedVideos.value = _pinnedVideos.value - succeededSet - succeededUriSet
                    }
                }
                if (failedVideos.isNotEmpty()) {
                    failedVideos.forEach { failed ->
                        pendingSecondaryRemovalIdentifiers.remove(failed.uri.toString())
                        if (failed.path.isNotBlank()) {
                            pendingSecondaryRemovalIdentifiers.remove(failed.path)
                        }
                    }
                    val restoredRaw = (_rawScannedVideos.value + failedVideos)
                        .distinctBy { it.uri.toString() }
                    _rawScannedVideos.value = restoredRaw
                    applySortingAndGrouping(restoredRaw)
                    if (selectedFolderBucketBeforeLock != null && _selectedFolder.value == null) {
                        val restoredFolder = _folders.value.firstOrNull { it.bucketId == selectedFolderBucketBeforeLock }
                        if (restoredFolder != null) {
                            _selectedFolder.value = restoredFolder
                        }
                    }
                }
                if (failureMessage != null) {
                    playerEngine.showGlassToast(failureMessage!!, isCritical = true)
                }
            }
        }
    }

    private fun resolveCollisionFreeDestinationFile(targetOriginalPath: String): File {
        val base = File(targetOriginalPath)
        if (!base.exists()) return base
        val parent = base.parentFile
        val name = base.name
        val dotIdx = name.lastIndexOf('.')
        val stem = if (dotIdx > 0) name.substring(0, dotIdx) else name
        val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
        var index = 1
        while (index < 10_000) {
            val candidate = if (parent != null) {
                File(parent, "$stem ($index)$ext")
            } else {
                File("$stem ($index)$ext")
            }
            if (!candidate.exists()) return candidate
            index++
        }
        val fallbackName = "${stem}_${System.currentTimeMillis()}$ext"
        return if (parent != null) File(parent, fallbackName) else File(fallbackName)
    }

    /**
     * Point 3A & Spec 4 — Vault Part B: Restore Videos ONLY to Their Original Folder & Restore Original File Timestamp.
     * Supports both v2 header-locked `.OnyxVault/<uuid>.oxv` files (instant 0-byte unscramble + renameTo)
     * and legacy v1.2.0 `context.filesDir/.onyx_vault/<uuid>.bin` files with 100% backward compatibility.
     */
    fun restoreVideosFromPrivateVault(uris: Collection<String>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        val actionStartMs = SystemClock.elapsedRealtime()
        lastSwipeRemovalElapsedMs = actionStartMs

        val targetKeySet = uris.toSet()
        val matchedVaultVideos = _vaultVideos.value.filter { video ->
            video.uri.toString() in targetKeySet ||
                (video.path.isNotBlank() && video.path in targetKeySet)
        }
        val sortFieldSnapshot = _videoSortField.value
        val sortOrderSnapshot = _videoSortOrder.value

        // Instant optimistic removal on Main so Vault LazyColumn's animateItem() glides smoothly with zero delay
        if (matchedVaultVideos.isNotEmpty()) {
            val matchedUris = matchedVaultVideos.mapTo(HashSet(matchedVaultVideos.size)) { it.uri.toString() }
            _vaultVideos.value = _vaultVideos.value.filterNot { it.uri.toString() in matchedUris }
        }

        viewModelScope.launch(Dispatchers.IO) {
            val allVaultEntries = prefs.getVaultMediaEntries()
            val urisToUnlock = mutableListOf<String>()
            val restoredVaultTargetKeys = mutableSetOf<String>()
            val failedVaultTargetKeys = mutableSetOf<String>()
            val restoredEntriesByPath = mutableMapOf<String, VaultMediaEntry>()
            val restoredPathsToScan = mutableListOf<String>()
            val restoredMimesToScan = mutableListOf<String>()
            var restoredCount = 0
            var failedCount = 0

            uris.forEach { targetUriStr ->
                val matchedEntry = allVaultEntries.find { entry ->
                    entry.originalUriString == targetUriStr ||
                        entry.vaultFilePath == targetUriStr ||
                        (entry.vaultFilePath.isNotBlank() && Uri.fromFile(File(entry.vaultFilePath)).toString() == targetUriStr)
                }
                if (matchedEntry == null) {
                    urisToUnlock.add(targetUriStr)
                    restoredVaultTargetKeys.add(targetUriStr)
                    return@forEach
                }

                val vaultFile = File(matchedEntry.vaultFilePath)
                val targetOriginalPath = matchedEntry.originalPath.takeIf {
                    it.isNotBlank() && !it.contains("/Movies/Onyx", ignoreCase = true) && !it.endsWith("/Onyx/${matchedEntry.originalFileName}", ignoreCase = true)
                } ?: run {
                    val safeFolder = matchedEntry.originalBucketName
                        .takeIf { it.isNotBlank() && !it.equals("Onyx", ignoreCase = true) }
                        ?: "Video"
                    "/storage/emulated/0/$safeFolder/${matchedEntry.originalFileName.ifBlank { "${matchedEntry.title}.mp4" }}"
                }

                val originalLastModMs = matchedEntry.originalLastModifiedMs.takeIf { it > 0L }
                    ?: (matchedEntry.dateModifiedSec.takeIf { it > 0L }?.times(1000L))
                    ?: (matchedEntry.dateAddedSec * 1000L)
                val originalModSec = (originalLastModMs / 1000L).coerceAtLeast(1L)
                val originalAddedSec = matchedEntry.dateAddedSec.takeIf { it > 0L } ?: originalModSec

                var itemRestoredOk = false
                var finalRestoredFile: File? = null

                if (matchedEntry.isHeaderLocked && vaultFile.exists() && OnyxVaultHeaderLock.isVaultPath(vaultFile.absolutePath)) {
                    // v2 header-locked `.oxv`: unscramble in place -> atomic renameTo -> rollback re-scramble on failure
                    val vaultId = matchedEntry.id.ifBlank { vaultFile.nameWithoutExtension }
                    val destOriginalFile = resolveCollisionFreeDestinationFile(targetOriginalPath)
                    var unscrambled = false
                    try {
                        destOriginalFile.parentFile?.mkdirs()
                        OnyxVaultHeaderLock.toggleHeaderLockInPlace(vaultFile, vaultId)
                        unscrambled = true
                        if (vaultFile.renameTo(destOriginalFile) && destOriginalFile.exists()) {
                            itemRestoredOk = true
                            finalRestoredFile = destOriginalFile
                            OnyxVaultHeaderLock.unregisterLockedFile(matchedEntry.vaultFilePath)
                        } else {
                            // Immediately re-scramble so Vault state stays 100% consistent
                            try {
                                OnyxVaultHeaderLock.toggleHeaderLockInPlace(vaultFile, vaultId)
                            } catch (_: Throwable) {
                            }
                            itemRestoredOk = false
                        }
                    } catch (_: Throwable) {
                        if (unscrambled && vaultFile.exists()) {
                            try {
                                OnyxVaultHeaderLock.toggleHeaderLockInPlace(vaultFile, vaultId)
                            } catch (_: Throwable) {
                            }
                        }
                        itemRestoredOk = false
                    }
                } else if (vaultFile.exists() && OnyxVaultHeaderLock.isVaultPath(vaultFile.absolutePath)) {
                    // Legacy v1.2.0 unscrambled `.onyx_vault/*.bin` restore path (100% backward compatible)
                    var restoredDirectly = false
                    val destOriginalFile = resolveCollisionFreeDestinationFile(targetOriginalPath)
                    try {
                        destOriginalFile.parentFile?.mkdirs()
                        if (vaultFile.renameTo(destOriginalFile) && destOriginalFile.exists()) {
                            restoredDirectly = true
                        } else {
                            FileInputStream(vaultFile).use { input ->
                                FileOutputStream(destOriginalFile).use { output ->
                                    input.copyTo(output, bufferSize = 64 * 1024)
                                    output.flush()
                                    restoredDirectly = true
                                }
                            }
                            if (restoredDirectly) {
                                vaultFile.delete()
                            }
                        }
                    } catch (_: Exception) {
                        restoredDirectly = false
                    }

                    if (!restoredDirectly) {
                        try {
                            val relativeFolder = extractRelativeFolderFromPath(
                                originalPath = targetOriginalPath,
                                fallbackBucketName = matchedEntry.originalBucketName
                            )
                            val values = ContentValues().apply {
                                put(MediaStore.Video.Media.DISPLAY_NAME, destOriginalFile.name)
                                put(MediaStore.Video.Media.TITLE, matchedEntry.title)
                                put(MediaStore.Video.Media.MIME_TYPE, matchedEntry.mimeType.ifBlank { "video/mp4" })
                                put(MediaStore.Video.Media.DATE_ADDED, originalAddedSec)
                                put(MediaStore.Video.Media.DATE_MODIFIED, originalModSec)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && relativeFolder.isNotBlank()) {
                                    put(MediaStore.Video.Media.RELATIVE_PATH, relativeFolder)
                                    put(MediaStore.Video.Media.IS_PENDING, 1)
                                }
                            }
                            val resolver = app.contentResolver
                            val insertedUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                            if (insertedUri != null) {
                                resolver.openOutputStream(insertedUri)?.use { out ->
                                    FileInputStream(vaultFile).use { input ->
                                        input.copyTo(out, bufferSize = 64 * 1024)
                                        out.flush()
                                    }
                                }
                                val doneValues = ContentValues().apply {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        put(MediaStore.Video.Media.IS_PENDING, 0)
                                    }
                                    put(MediaStore.Video.Media.DATE_ADDED, originalAddedSec)
                                    put(MediaStore.Video.Media.DATE_MODIFIED, originalModSec)
                                }
                                resolver.update(insertedUri, doneValues, null, null)
                                vaultFile.delete()
                                restoredDirectly = true
                            }
                        } catch (_: Exception) {
                        }
                    }
                    itemRestoredOk = restoredDirectly
                    if (restoredDirectly) {
                        finalRestoredFile = destOriginalFile
                    }
                } else {
                    // Vault file already missing on disk — clean up stale metadata entry
                    itemRestoredOk = true
                }

                if (!itemRestoredOk) {
                    failedCount++
                    failedVaultTargetKeys.add(targetUriStr)
                    if (matchedEntry.vaultFilePath.isNotBlank()) {
                        failedVaultTargetKeys.add(matchedEntry.vaultFilePath)
                        failedVaultTargetKeys.add(Uri.fromFile(File(matchedEntry.vaultFilePath)).toString())
                    }
                    return@forEach
                }

                restoredCount++
                urisToUnlock.add(targetUriStr)
                urisToUnlock.add(matchedEntry.originalUriString)
                if (matchedEntry.originalPath.isNotBlank()) {
                    urisToUnlock.add(matchedEntry.originalPath)
                }
                restoredVaultTargetKeys.add(targetUriStr)
                if (matchedEntry.vaultFilePath.isNotBlank()) {
                    restoredVaultTargetKeys.add(matchedEntry.vaultFilePath)
                    restoredVaultTargetKeys.add(Uri.fromFile(File(matchedEntry.vaultFilePath)).toString())
                }

                // Evict stale Vault/original thumbnail cache entries
                com.example.data.VideoThumbnailCache.evict(targetUriStr)
                if (matchedEntry.vaultFilePath.isNotBlank()) {
                    com.example.data.VideoThumbnailCache.evict(matchedEntry.vaultFilePath)
                    com.example.data.VideoThumbnailCache.evict(
                        Uri.fromFile(File(matchedEntry.vaultFilePath)).toString()
                    )
                }
                if (matchedEntry.originalUriString.isNotBlank()) {
                    com.example.data.VideoThumbnailCache.evict(matchedEntry.originalUriString)
                }
                if (matchedEntry.originalPath.isNotBlank()) {
                    com.example.data.VideoThumbnailCache.evict(matchedEntry.originalPath)
                }

                if (finalRestoredFile != null) {
                    if (finalRestoredFile.exists() && originalLastModMs > 0L) {
                        try {
                            finalRestoredFile.setLastModified(originalLastModMs)
                        } catch (_: Exception) {
                        }
                    }
                    cleanupDuplicateInLegacyOnyxFolders(app, finalRestoredFile.name)
                    restoredEntriesByPath[finalRestoredFile.absolutePath] = matchedEntry
                    restoredPathsToScan.add(finalRestoredFile.absolutePath)
                    restoredMimesToScan.add(matchedEntry.mimeType.ifBlank { "video/mp4" })
                }

                prefs.removeVaultMediaEntry(targetUriStr)
                prefs.removeVaultMediaEntry(matchedEntry.originalUriString)
                if (matchedEntry.vaultFilePath.isNotBlank()) {
                    prefs.removeVaultMediaEntry(matchedEntry.vaultFilePath)
                }
            }

            cleanupLegacyOnyxRestoreFolders(app)

            val updated = if (urisToUnlock.isNotEmpty()) {
                prefs.unlockVideosFromVault(urisToUnlock)
            } else {
                _lockedVaultUris.value
            }

            val thresholdSecSnapshot = _globalSettings.value.newTagPeriod.durationSeconds
            val optimisticRestoredNormal = mutableListOf<VideoItem>()
            val optimisticRestoredHidden = mutableListOf<VideoItem>()
            for ((restoredPath, entry) in restoredEntriesByPath) {
                val restoredFile = File(restoredPath)
                val restoredUri = Uri.fromFile(restoredFile)
                val origModSec = (entry.originalLastModifiedMs.takeIf { it > 0L }?.div(1000L))
                    ?: entry.dateModifiedSec.takeIf { it > 0L }
                    ?: entry.dateAddedSec
                val parentName = restoredFile.parentFile?.name?.takeIf { it.isNotBlank() }
                    ?: entry.originalBucketName.ifBlank { "Video" }
                val bucketId = entry.originalBucketId.ifBlank { parentName.lowercase(Locale.US) }
                val saved = prefs.getVideoProgress(entry.originalUriString)
                    ?: prefs.getVideoProgress(restoredUri.toString())
                val restoredItem = VideoItem(
                    id = -((System.nanoTime() xor restoredPath.hashCode().toLong()) and Long.MAX_VALUE).coerceAtLeast(1L),
                    uri = restoredUri,
                    title = entry.title.ifBlank { restoredFile.nameWithoutExtension },
                    displayName = restoredFile.name.ifBlank { entry.originalFileName },
                    durationMs = entry.durationMs,
                    sizeBytes = try { restoredFile.length().takeIf { it > 0L } } catch (_: Exception) { null } ?: entry.sizeBytes,
                    dateAddedSec = entry.dateAddedSec.takeIf { it > 0L } ?: origModSec,
                    dateModifiedSec = origModSec,
                    width = entry.width,
                    height = entry.height,
                    frameRate = 60f,
                    bucketId = bucketId,
                    bucketName = entry.originalBucketName.ifBlank { parentName },
                    path = restoredPath,
                    mimeType = entry.mimeType.ifBlank { "video/mp4" },
                    lastPositionMs = saved?.positionMs ?: 0L,
                    watchCount = saved?.watchCount ?: 0,
                    lastPlayedTimestamp = saved?.lastPlayedTimestamp ?: 0L,
                    isSampleStream = false,
                    explicitWatched = saved?.explicitWatched,
                    newThresholdSeconds = thresholdSecSnapshot
                )
                if (VideoLibraryScanner.isInsideDotFolderPath(restoredPath)) {
                    optimisticRestoredHidden.add(restoredItem)
                } else {
                    optimisticRestoredNormal.add(restoredItem)
                }
                if (entry.vaultFilePath.isNotBlank()) {
                    OnyxVideoMetadataCache.removeForPath(app, entry.vaultFilePath)
                }
            }

            // Fire-and-forget MediaScannerConnection.scanFile so UI NEVER blocks waiting on Android's MediaScanner;
            // callback restores exact original timestamps and debounced ContentObserver silently reconciles the content:// URI.
            if (restoredPathsToScan.isNotEmpty()) {
                try {
                    MediaScannerConnection.scanFile(
                        app,
                        restoredPathsToScan.toTypedArray(),
                        restoredMimesToScan.toTypedArray()
                    ) { scannedPath, scannedUri ->
                        try {
                            val entry = restoredEntriesByPath[scannedPath]
                            if (entry != null) {
                                val origMs = entry.originalLastModifiedMs.takeIf { it > 0L }
                                    ?: (entry.dateModifiedSec.takeIf { it > 0L }?.times(1000L))
                                    ?: (entry.dateAddedSec * 1000L)
                                if (origMs > 0L) {
                                    File(scannedPath).setLastModified(origMs)
                                }
                                if (scannedUri != null && origMs > 0L) {
                                    val origModSec = (origMs / 1000L).coerceAtLeast(1L)
                                    val origAddedSec = entry.dateAddedSec.takeIf { it > 0L } ?: origModSec
                                    val tsValues = ContentValues().apply {
                                        put(MediaStore.Video.Media.DATE_MODIFIED, origModSec)
                                        put(MediaStore.Video.Media.DATE_ADDED, origAddedSec)
                                    }
                                    app.contentResolver.update(scannedUri, tsValues, null, null)
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }
                } catch (_: Exception) {
                }
            }

            val failedVaultVideos = if (failedVaultTargetKeys.isNotEmpty()) {
                matchedVaultVideos.filter { video ->
                    video.uri.toString() in failedVaultTargetKeys ||
                        (video.path.isNotBlank() && video.path in failedVaultTargetKeys)
                }
            } else {
                emptyList()
            }

            withContext(Dispatchers.Main) {
                if (restoredVaultTargetKeys.isNotEmpty()) {
                    val remainingVault = _vaultVideos.value.filterNot { video ->
                        video.uri.toString() in restoredVaultTargetKeys ||
                            (video.path.isNotBlank() && video.path in restoredVaultTargetKeys)
                    }
                    if (remainingVault.size != _vaultVideos.value.size) {
                        _vaultVideos.value = remainingVault
                    }
                }
                if (failedVaultVideos.isNotEmpty()) {
                    val rolledBack = (_vaultVideos.value + failedVaultVideos).distinctBy { it.uri.toString() }
                    _vaultVideos.value = scanner.sortVideos(rolledBack, sortFieldSnapshot, sortOrderSnapshot)
                }
                _lockedVaultUris.value = updated
                // Immediately reflect restored videos back into Folders / All Videos in 0ms!
                if (optimisticRestoredNormal.isNotEmpty()) {
                    val restoredPathSet = optimisticRestoredNormal.mapTo(HashSet()) { it.path }
                    val base = _normalVideosFlow.value.filterNot { it.path in restoredPathSet }
                    _normalVideosFlow.value = optimisticRestoredNormal + base
                }
                if (optimisticRestoredHidden.isNotEmpty()) {
                    val restoredPathSet = optimisticRestoredHidden.mapTo(HashSet()) { it.path }
                    val base = _hiddenVideosFlow.value.filterNot { it.path in restoredPathSet }
                    _hiddenVideosFlow.value = optimisticRestoredHidden + base
                }
                when {
                    failedCount > 0 && restoredCount == 0 -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                            _showVaultAllFilesAccessDialog.value = true
                        } else {
                            playerEngine.showGlassToast(
                                localizedString(R.string.toast_vault_restore_failed),
                                isCritical = true
                            )
                        }
                    }
                    failedCount > 0 -> {
                        playerEngine.showGlassToast(
                            localizedString(
                                R.string.toast_vault_restore_partial,
                                localizedPlural(R.plurals.video_count, restoredCount, restoredCount),
                                failedCount
                            ),
                            isCritical = true
                        )
                    }
                }
            }
        }
    }

    /**
     * Permanently deletes selected vaulted video files directly from Private Vault storage
     * and cleans up their Vault metadata index, locked URI keys, watch history, and cached thumbnails
     * without requiring restoration first.
     */
    fun deleteVideosFromPrivateVault(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        val deletedUriSet = videos.map { it.uri }.toSet()
        val activeEngineUri = playerEngine.currentVideo.value?.uri
        if (activeEngineUri != null && activeEngineUri in deletedUriSet) {
            playerEngine.stopAndClearCurrentVideo()
        }
        // Instant optimistic dismissal ONLY on Vault UI list (zero main-thread disk I/O)
        val actionStartMs = SystemClock.elapsedRealtime()
        lastSwipeRemovalElapsedMs = actionStartMs
        _vaultVideos.value = _vaultVideos.value.filterNot { it.uri in deletedUriSet }

        viewModelScope.launch(Dispatchers.IO) {
            videos.forEach { video ->
                com.example.data.OnyxThumbnailLoader.evictVideo(video)
            }
            val allVaultEntries = prefs.getVaultMediaEntries()
            val urisToUnlock = mutableListOf<String>()

            videos.forEach { video ->
                val targetUriStr = video.uri.toString()
                urisToUnlock.add(targetUriStr)
                if (video.path.isNotBlank()) {
                    urisToUnlock.add(video.path)
                }

                val matchedEntry = allVaultEntries.find { entry ->
                    entry.originalUriString == targetUriStr ||
                        entry.vaultFilePath == targetUriStr ||
                        (video.path.isNotBlank() && entry.vaultFilePath == video.path) ||
                        (entry.vaultFilePath.isNotBlank() && Uri.fromFile(File(entry.vaultFilePath)).toString() == targetUriStr)
                }

                val candidateVaultPath = matchedEntry?.vaultFilePath?.takeIf { it.isNotBlank() }
                    ?: video.path.takeIf { it.isNotBlank() && OnyxVaultHeaderLock.isVaultPath(it) }
                    ?: video.uri.takeIf { it.scheme == "file" }?.path?.takeIf { OnyxVaultHeaderLock.isVaultPath(it) }

                if (!candidateVaultPath.isNullOrBlank()) {
                    try {
                        val vaultFile = File(candidateVaultPath)
                        if (vaultFile.exists() && OnyxVaultHeaderLock.isVaultPath(vaultFile.absolutePath)) {
                            vaultFile.delete()
                        }
                        OnyxVaultHeaderLock.unregisterLockedFile(candidateVaultPath)
                        OnyxVideoMetadataCache.removeForPath(getApplication(), candidateVaultPath)
                    } catch (_: Exception) {
                    }
                }

                prefs.removeVideoFromHistory(targetUriStr)
                prefs.removeVaultMediaEntry(targetUriStr)
                if (matchedEntry != null) {
                    urisToUnlock.add(matchedEntry.originalUriString)
                    if (matchedEntry.originalPath.isNotBlank()) {
                        urisToUnlock.add(matchedEntry.originalPath)
                    }
                    if (matchedEntry.vaultFilePath.isNotBlank()) {
                        urisToUnlock.add(matchedEntry.vaultFilePath)
                        prefs.removeVaultMediaEntry(matchedEntry.vaultFilePath)
                        OnyxVaultHeaderLock.unregisterLockedFile(matchedEntry.vaultFilePath)
                        com.example.data.OnyxThumbnailLoader.evict(
                            Uri.fromFile(File(matchedEntry.vaultFilePath)).toString()
                        )
                    }
                    if (matchedEntry.originalUriString.isNotBlank()) {
                        prefs.removeVideoFromHistory(matchedEntry.originalUriString)
                        prefs.removeVaultMediaEntry(matchedEntry.originalUriString)
                        com.example.data.OnyxThumbnailLoader.evict(matchedEntry.originalUriString)
                    }
                }
            }

            val updated = prefs.unlockVideosFromVault(urisToUnlock)
            // Defer secondary locked-URI state update past the ~280ms glide; no MediaStore rescan needed for Vault deletion
            val remainingGlideMs = 300L - (SystemClock.elapsedRealtime() - actionStartMs)
            if (remainingGlideMs > 0L) {
                delay(remainingGlideMs)
            }
            withContext(Dispatchers.Main) {
                _lockedVaultUris.value = updated
                playerEngine.showGlassToast(
                    if (videos.size == 1) localizedString(R.string.toast_deleted_single_vault, videos.first().title)
                    else localizedPlural(R.plurals.toast_deleted_videos_vault, videos.size, videos.size)
                )
            }
        }
    }

    private fun resolveRealPathFromContentUri(app: Application, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path
        return try {
            app.contentResolver.query(
                uri,
                arrayOf(MediaStore.Video.Media.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    if (col >= 0) cursor.getString(col) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractRelativeFolderFromPath(originalPath: String, fallbackBucketName: String): String {
        val normalized = originalPath.replace('\\', '/')
        val storagePrefixes = listOf("/storage/emulated/0/", "/sdcard/")
        for (prefix in storagePrefixes) {
            if (normalized.startsWith(prefix, ignoreCase = true)) {
                val relWithFile = normalized.substring(prefix.length)
                val folderPart = relWithFile.substringBeforeLast('/', "").trim('/')
                if (folderPart.isNotBlank() &&
                    !folderPart.equals("Movies/Onyx", ignoreCase = true) &&
                    !folderPart.equals("Onyx", ignoreCase = true)
                ) {
                    return "$folderPart/"
                }
            }
        }
        val cleanBucket = fallbackBucketName.trim('/').takeIf {
            it.isNotBlank() && !it.equals("Onyx", ignoreCase = true) && !it.equals("Internal Storage", ignoreCase = true)
        } ?: "Movies"
        return "$cleanBucket/"
    }

    private fun cleanupDuplicateInLegacyOnyxFolders(app: Application, fileName: String) {
        if (fileName.isBlank()) return
        val legacyDirs = listOf(
            File("/storage/emulated/0/Movies/Onyx"),
            File("/storage/emulated/0/Onyx")
        )
        for (dir in legacyDirs) {
            try {
                val dupFile = File(dir, fileName)
                if (dupFile.exists()) {
                    val path = dupFile.absolutePath
                    dupFile.delete()
                    MediaScannerConnection.scanFile(app, arrayOf(path), null, null)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun cleanupLegacyOnyxRestoreFolders(app: Application) {
        val legacyDirs = listOf(
            File("/storage/emulated/0/Movies/Onyx"),
            File("/storage/emulated/0/Onyx")
        )
        for (dir in legacyDirs) {
            try {
                if (dir.exists() && dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                    val path = dir.absolutePath
                    dir.delete()
                    MediaScannerConnection.scanFile(app, arrayOf(path), null, null)
                }
            } catch (_: Exception) {
            }
        }
    }

    // ========================================================================
    // STAGE 3: MULTI-SELECT BATCH ENGINE
    // ========================================================================

    fun toggleSelectVideo(uriString: String) {
        val current = _selectedVideoUris.value.toMutableSet()
        if (!current.add(uriString)) {
            current.remove(uriString)
        }
        _selectedVideoUris.value = current
    }

    fun selectAllVideosInList(videos: List<VideoItem>) {
        val allUris = videos.map { it.uri.toString() }.toSet()
        if (_selectedVideoUris.value.containsAll(allUris) && allUris.isNotEmpty()) {
            _selectedVideoUris.value = emptySet()
        } else {
            _selectedVideoUris.value = allUris
        }
    }

    fun clearMultiSelection() {
        _selectedVideoUris.value = emptySet()
    }

    fun batchPlaySelected(contextVideos: List<VideoItem> = _allVideos.value) {
        val selectedSet = _selectedVideoUris.value
        val queue = contextVideos.filter { it.uri.toString() in selectedSet }
        clearMultiSelection()
        if (queue.isNotEmpty()) {
            openVideoInPlayer(queue.first(), queue)
        }
    }

    fun batchMoveSelectedToVault() {
        val selected = _selectedVideoUris.value.toList()
        moveVideosToPrivateVault(selected)
    }

    fun batchMarkSelectedWatched(watched: Boolean) {
        val selected = _selectedVideoUris.value
        selected.forEach { uriStr ->
            prefs.setExplicitWatched(Uri.parse(uriStr), watched)
        }
        clearMultiSelection()
        refreshSavedMetadataOnItems()
        playerEngine.showGlassToast(
            localizedString(
                if (watched) R.string.toast_marked_videos_watched else R.string.toast_marked_videos_unwatched,
                localizedPlural(R.plurals.video_count, selected.size, selected.size)
            )
        )
    }

    fun batchToggleFavoriteSelected(markFavorite: Boolean) {
        val selected = _selectedVideoUris.value
        if (selected.isEmpty()) return
        val updated = prefs.favoriteVideoUris.toMutableSet()
        if (markFavorite) {
            updated.addAll(selected)
        } else {
            updated.removeAll(selected)
        }
        prefs.favoriteVideoUris = updated
        _favoriteVideoUris.value = updated
        clearMultiSelection()
        playerEngine.showGlassToast(
            localizedPlural(
                if (markFavorite) R.plurals.toast_added_videos_favorites else R.plurals.toast_removed_videos_favorites,
                selected.size,
                selected.size
            )
        )
    }

    fun togglePinFolders(folderKeys: Collection<String>, showToast: Boolean = true) {
        val cleaned = folderKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) return
        val current = _pinnedFolders.value
        val allPinned = cleaned.all { it in current }
        val next = current.toMutableSet()
        val pinnedNow = if (allPinned) {
            next.removeAll(cleaned.toSet())
            false
        } else {
            next.addAll(cleaned)
            true
        }
        val committed = next.toSet()
        _pinnedFolders.value = committed
        prefs.pinnedFolders = committed
        applySortingAndGrouping(_rawScannedVideos.value)
        if (showToast) {
            playerEngine.showGlassToast(
                localizedString(if (pinnedNow) R.string.toast_pinned_to_top else R.string.toast_unpinned)
            )
        }
    }

    fun togglePinVideos(videoKeys: Collection<String>, showToast: Boolean = true) {
        val cleaned = videoKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) return
        val current = _pinnedVideos.value
        val allPinned = cleaned.all { it in current }
        val next = current.toMutableSet()
        val pinnedNow = if (allPinned) {
            next.removeAll(cleaned.toSet())
            false
        } else {
            next.addAll(cleaned)
            true
        }
        val committed = next.toSet()
        _pinnedVideos.value = committed
        prefs.pinnedVideos = committed
        applySortingAndGrouping(_rawScannedVideos.value)
        if (showToast) {
            playerEngine.showGlassToast(
                localizedString(if (pinnedNow) R.string.toast_pinned_to_top else R.string.toast_unpinned)
            )
        }
    }

    // ========================================================================
    // STAGE 3: VIDEO PLAYLISTS & SMART AUTO-PLAYLISTS
    // ========================================================================

    fun toggleFavoriteVideo(uriString: String) {
        val updated = prefs.toggleFavoriteVideo(uriString)
        _favoriteVideoUris.value = updated
        val isFav = uriString in updated
        playerEngine.showGlassToast(
            localizedString(
                if (isFav) {
                    if (_globalSettings.value.appUiTheme == com.example.model.AppUiTheme.AUREOLE) {
                        R.string.theme_aureole_toast_favorite
                    } else {
                        R.string.toast_added_favorites_star
                    }
                } else {
                    R.string.toast_removed_favorites
                }
            )
        )
    }

    fun toggleWatchLaterVideo(uriString: String) {
        val updated = prefs.toggleWatchLaterVideo(uriString)
        _watchLaterVideoUris.value = updated
        val isAdded = uriString in updated
        playerEngine.showGlassToast(
            localizedString(if (isAdded) R.string.toast_added_watch_later_clock else R.string.toast_removed_watch_later)
        )
    }

    fun createPlaylist(name: String, description: String, initialUris: List<String> = emptyList()) {
        val updated = prefs.createCustomPlaylist(name, description, initialUris)
        _customPlaylists.value = updated
        clearMultiSelection()
        playerEngine.showGlassToast(localizedString(R.string.toast_playlist_created, name))
    }

    fun renamePlaylist(playlistId: String, newName: String, newDescription: String) {
        val updated = prefs.renameCustomPlaylist(playlistId, newName, newDescription)
        _customPlaylists.value = updated
        playerEngine.showGlassToast(localizedString(R.string.toast_playlist_updated))
    }

    fun deletePlaylist(playlistId: String) {
        val updated = prefs.deleteCustomPlaylist(playlistId)
        _customPlaylists.value = updated
        playerEngine.showGlassToast(localizedString(R.string.toast_playlist_deleted))
    }

    fun addVideosToPlaylist(playlistId: String, uris: Collection<String>) {
        if (uris.isEmpty()) return
        val updated = prefs.addVideosToPlaylist(playlistId, uris)
        _customPlaylists.value = updated
        clearMultiSelection()
        val plName = updated.find { it.id == playlistId }?.name ?: localizedString(R.string.batch_playlist)
        playerEngine.showGlassToast(
            localizedString(
                R.string.toast_added_videos_to_playlist,
                localizedPlural(R.plurals.video_count, uris.size, uris.size),
                plName
            )
        )
    }

    fun removeVideoFromPlaylist(playlistId: String, uriString: String) {
        val updated = prefs.removeVideoFromPlaylist(playlistId, uriString)
        _customPlaylists.value = updated
    }

    fun moveVideoInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        val updated = prefs.moveVideoInPlaylist(playlistId, fromIndex, toIndex)
        _customPlaylists.value = updated
    }

    fun setFavoriteVideo(
        uriString: String,
        isFavorite: Boolean,
        insertIndex: Int? = null,
        showToast: Boolean = false
    ) {
        val updated = prefs.setFavoriteVideo(uriString, isFavorite, insertIndex)
        _favoriteVideoUris.value = updated
        if (showToast) {
            playerEngine.showGlassToast(
                localizedString(
                    if (isFavorite) {
                        if (_globalSettings.value.appUiTheme == com.example.model.AppUiTheme.AUREOLE) {
                            R.string.theme_aureole_toast_favorite
                        } else {
                            R.string.toast_added_favorites
                        }
                    } else {
                        R.string.toast_removed_favorites
                    }
                )
            )
        }
    }

    fun toggleVideosInPlaylist(playlistId: String, uris: Collection<String>): Boolean {
        if (uris.isEmpty()) return false
        val (updated, added) = prefs.toggleVideosInPlaylist(playlistId, uris)
        _customPlaylists.value = updated
        return added
    }

    fun restoreVideoToPlaylist(playlistId: String, uriString: String, index: Int) {
        val updated = prefs.insertVideoInPlaylistAt(playlistId, uriString, index)
        _customPlaylists.value = updated
    }

    fun playPlaylistQueue(
        videos: List<VideoItem>,
        shuffle: Boolean = false,
        musicOnly: Boolean = false,
        playlistId: String? = null,
        startIndex: Int = 0
    ) {
        if (videos.isEmpty()) return
        val cleanPlaylistId = playlistId?.trim()?.takeIf { it.isNotEmpty() }
        _activePlaylistId.value = cleanPlaylistId
        val ordered = if (!shuffle && startIndex in videos.indices && startIndex > 0) {
            videos.drop(startIndex) + videos.take(startIndex)
        } else {
            videos
        }
        val finalQueue = if (shuffle) ordered.shuffled() else ordered
        if (shuffle && !playerEngine.isShuffleEnabled.value) {
            playerEngine.toggleShuffle()
        }
        val firstVideo = finalQueue.first()
        openVideoInPlayer(
            video = firstVideo,
            queue = finalQueue,
            startFromBeginning = com.example.model.shouldStartRewatchFromBeginning(firstVideo),
            musicOnly = musicOnly,
            preserveExplicitQueue = true
        )
    }

    private fun recordContextLastPlayedForVideo(video: VideoItem) {
        val uriStr = video.uri.toString().trim()
        if (uriStr.isEmpty()) return
        val isNetworkStream = video.isSampleStream ||
            uriStr.startsWith("http://", ignoreCase = true) ||
            uriStr.startsWith("https://", ignoreCase = true) ||
            uriStr.startsWith("rtsp://", ignoreCase = true) ||
            video.bucketId == "network_stream_transient"
        val isVaultVideo = _isPlayingFromVault.value ||
            video.isExternalIntent ||
            isVaultVideoItem(video) ||
            uriStr.contains(".onyx_vault", ignoreCase = true)
        if (isNetworkStream || isVaultVideo) return

        val bucketId = video.bucketId.trim()
        if (bucketId.isNotEmpty() && bucketId != "restored_session") {
            val prevFolderUri = _folderLastPlayedMap.value[bucketId]
            if (prevFolderUri != uriStr) {
                prefs.recordFolderLastPlayed(bucketId, uriStr)
                _folderLastPlayedMap.value = prefs.getFolderLastPlayedMap()
            }
        }
        val playlistId = _activePlaylistId.value?.trim().orEmpty()
        if (playlistId.isNotEmpty()) {
            val prevPlaylistUri = _playlistLastPlayedMap.value[playlistId]
            if (prevPlaylistUri != uriStr) {
                prefs.recordPlaylistLastPlayed(playlistId, uriStr)
                _playlistLastPlayedMap.value = prefs.getPlaylistLastPlayedMap()
            }
        }
    }

    // ========================================================================
    // STAGE 3: GLOBAL SETTINGS SUITE UPDATERS
    // ========================================================================

    fun setEnableBackdropBlur(enabled: Boolean) {
        updateGlobalSettings { it.copy(enableBackdropBlur = enabled) }
    }

    fun setEnableNavBarAnimations(enabled: Boolean) {
        updateGlobalSettings { it.copy(enableNavBarAnimations = enabled) }
    }

    fun setEnableFolderEffects(enabled: Boolean) {
        updateGlobalSettings { it.copy(enableFolderEffects = enabled) }
    }

    fun applyPerformanceEffectsPreset(preset: com.example.model.PerformanceEffectsPreset) {
        updateGlobalSettings {
            it.copy(
                enableBackdropBlur = preset.enableBackdropBlur,
                enableNavBarAnimations = preset.enableNavBarAnimations,
                enableFolderEffects = preset.enableFolderEffects
            )
        }
    }

    fun setEdgeAlignedLandscapeHud(enabled: Boolean) {
        updateGlobalSettings { current ->
            if (current.edgeAlignedLandscapeHud == enabled) current
            else current.copy(edgeAlignedLandscapeHud = enabled)
        }
    }

    fun hidePlayerToolTile(toolId: String) {
        if (toolId !in com.example.model.PlayerToolTile.ALL_IDS) return
        updateGlobalSettings { current ->
            if (toolId in current.hiddenPlayerToolIds) current
            else current.copy(hiddenPlayerToolIds = current.hiddenPlayerToolIds + toolId)
        }
    }

    fun restorePlayerToolTile(toolId: String) {
        if (toolId !in com.example.model.PlayerToolTile.ALL_IDS) return
        updateGlobalSettings { current ->
            if (toolId !in current.hiddenPlayerToolIds) current
            else current.copy(hiddenPlayerToolIds = current.hiddenPlayerToolIds - toolId)
        }
    }

    fun resetHiddenPlayerToolTiles() {
        updateGlobalSettings { current ->
            if (current.hiddenPlayerToolIds.isEmpty()) current
            else current.copy(hiddenPlayerToolIds = emptySet())
        }
    }

    fun updateGlobalSettings(transform: (NocturneGlobalSettings) -> NocturneGlobalSettings) {
        val prev = _globalSettings.value
        var updated = transform(prev)
        // Keep legacy rememberBrightnessAcrossSessions checkbox strictly synced with RememberStateConfig.screenBrightness
        if (updated.rememberBrightnessAcrossSessions != prev.rememberBrightnessAcrossSessions &&
            updated.rememberState.screenBrightness == prev.rememberState.screenBrightness
        ) {
            updated = updated.copy(
                rememberState = updated.rememberState.copy(
                    screenBrightness = updated.rememberBrightnessAcrossSessions
                )
            )
        } else if (updated.rememberState.screenBrightness != updated.rememberBrightnessAcrossSessions) {
            updated = updated.copy(
                rememberBrightnessAcrossSessions = updated.rememberState.screenBrightness
            )
        }
        val sanitizedBottomTabs = BottomTab.sanitizeTabs(updated.bottomNavTabs.map { it.name })
        if (sanitizedBottomTabs != updated.bottomNavTabs) {
            updated = updated.copy(bottomNavTabs = sanitizedBottomTabs)
        }
        if (updated.showHiddenFolders != _showHiddenFoldersFlow.value) {
            updated = updated.copy(showHiddenFolders = _showHiddenFoldersFlow.value)
        }
        _globalSettings.value = updated
        prefs.globalSettings = updated
        if (_activeTab.value !in sanitizedBottomTabs) {
            // If user removed Settings from bottom dock while editing Settings, promote cleanly to standalone Settings Suite
            if (_activeTab.value == BottomTab.SETTINGS && _activeSubScreen.value == LibrarySubScreen.NONE) {
                _activeSubScreen.value = LibrarySubScreen.SETTINGS_SUITE
            }
            _activeTab.value = if (BottomTab.HOME in sanitizedBottomTabs) {
                BottomTab.HOME
            } else {
                sanitizedBottomTabs.first()
            }
        }
        playerEngine.applyGlobalSettingsToPlayer(updated)
        val allowAutoBg = updated.backgroundPipBehavior ==
            com.example.model.BackgroundPipBehavior.BACKGROUND_AUDIO
        OnyxMediaSessionBridge.setAutoBackgroundAudioEnabled(allowAutoBg)
        if (!allowAutoBg && !OnyxMediaSessionBridge.shouldKeepSessionAliveInForeground()) {
            OnyxMediaSessionBridge.stopSessionService(
                context = getApplication(),
                owner = playerEngine,
                clearActivePlayer = false
            )
        }

        if (prev.rememberState != updated.rememberState) {
            val rem = updated.rememberState
            if (rem.backgroundPlay) {
                prefs.backgroundPlayEnabled = _isBackgroundPlayEnabled.value
            } else {
                prefs.backgroundPlayEnabled = false
            }
            if (rem.nightMode) {
                prefs.nightModeEnabled = _isNightModeEnabled.value
            } else {
                prefs.nightModeEnabled = false
            }
            if (rem.pipMode) {
                prefs.savedPipPreferenceEnabled = _isPipPreferenceEnabled.value
            } else {
                prefs.savedPipPreferenceEnabled = false
            }
            if (rem.screenBrightness) {
                prefs.virtualBrightness = _virtualBrightness.value.coerceIn(0f, 1.0f)
            }
            playerEngine.applyRememberStateConfig(rem)
        }

        if (
            prev.hiddenFolderBucketIds != updated.hiddenFolderBucketIds ||
            prev.hiddenFolderPaths != updated.hiddenFolderPaths ||
            prev.enabledFileExtensions != updated.enabledFileExtensions ||
            prev.newTagPeriod != updated.newTagPeriod ||
            prev.highlightLastMediaInFolder != updated.highlightLastMediaInFolder
        ) {
            val sinceSwipeMs = SystemClock.elapsedRealtime() - lastSwipeRemovalElapsedMs
            if (
                sinceSwipeMs in 0L..420L &&
                prev.enabledFileExtensions == updated.enabledFileExtensions &&
                prev.newTagPeriod == updated.newTagPeriod &&
                prev.highlightLastMediaInFolder == updated.highlightLastMediaInFolder
            ) {
                viewModelScope.launch {
                    delay((400L - sinceSwipeMs).coerceAtLeast(1L))
                    refreshLibrary()
                }
            } else {
                refreshLibrary()
            }
        }
    }

    fun updateRememberState(transform: (RememberStateConfig) -> RememberStateConfig) {
        updateGlobalSettings { current ->
            val prevRem = current.rememberState
            var nextRem = transform(prevRem)
            // Enforce strict 3-way mutual exclusivity across All Videos, Per Folder, and Per Video
            when {
                nextRem.playbackSpeedPerVideo && !prevRem.playbackSpeedPerVideo -> {
                    nextRem = nextRem.copy(
                        playbackSpeedAllVideos = false,
                        playbackSpeedPerFolder = false
                    )
                }
                nextRem.playbackSpeedPerFolder && !prevRem.playbackSpeedPerFolder -> {
                    nextRem = nextRem.copy(
                        playbackSpeedAllVideos = false,
                        playbackSpeedPerVideo = false
                    )
                }
                nextRem.playbackSpeedAllVideos && !prevRem.playbackSpeedAllVideos -> {
                    nextRem = nextRem.copy(
                        playbackSpeedPerFolder = false,
                        playbackSpeedPerVideo = false
                    )
                }
            }
            current.copy(
                rememberState = nextRem,
                rememberBrightnessAcrossSessions = nextRem.screenBrightness
            )
        }
    }

    fun setRememberManualZoomAllVideos(enabled: Boolean) {
        updateGlobalSettings { current ->
            current.copy(
                rememberManualZoomAllVideos = enabled,
                rememberManualZoomPerVideo = if (enabled) false else current.rememberManualZoomPerVideo
            )
        }
    }

    fun setRememberManualZoomPerVideo(enabled: Boolean) {
        updateGlobalSettings { current ->
            current.copy(
                rememberManualZoomPerVideo = enabled,
                rememberManualZoomAllVideos = if (enabled) false else current.rememberManualZoomAllVideos
            )
        }
    }

    fun resolveInitialManualZoomScale(uriString: String?, isVaultVideo: Boolean): Float {
        val settings = _globalSettings.value
        if (settings.rememberManualZoomPerVideo && !isVaultVideo && !uriString.isNullOrBlank()) {
            return prefs.getVideoManualZoomScale(uriString) ?: 1.0f
        }
        if (settings.rememberManualZoomAllVideos) {
            return prefs.globalManualZoomScale
        }
        return 1.0f
    }

    fun saveManualZoomScale(uriString: String?, scale: Float, isVaultVideo: Boolean) {
        // Strict privacy guard: NEVER persist Private Vault filenames, URIs, or per-video zoom scales.
        if (isVaultVideo) return
        val clamped = if (scale.isFinite()) scale.coerceIn(0.25f, 8.0f) else 1.0f
        val settings = _globalSettings.value
        if (settings.rememberManualZoomPerVideo && !uriString.isNullOrBlank()) {
            prefs.setVideoManualZoomScale(uriString, clamped)
        } else if (settings.rememberManualZoomAllVideos) {
            prefs.globalManualZoomScale = clamped
        }
    }

    fun toggleFolderHidden(bucketId: String) {
        val matchingFolder = _allDiscoveredFolders.value.find { it.bucketId == bucketId }
        val normalizedPath = matchingFolder?.path?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        var hidingNow = false
        updateGlobalSettings { current ->
            val nextBuckets = current.hiddenFolderBucketIds.toMutableSet()
            val nextPaths = current.hiddenFolderPaths.toMutableSet()
            val currentlyHidden = bucketId in nextBuckets ||
                (normalizedPath != null && nextPaths.any { it.equals(normalizedPath, ignoreCase = true) })
            if (currentlyHidden) {
                nextBuckets.remove(bucketId)
                if (normalizedPath != null) {
                    nextPaths.removeAll { it.equals(normalizedPath, ignoreCase = true) }
                }
            } else {
                hidingNow = true
                nextBuckets.add(bucketId)
                if (normalizedPath != null) {
                    nextPaths.add(normalizedPath)
                }
            }
            current.copy(
                hiddenFolderBucketIds = nextBuckets,
                hiddenFolderPaths = nextPaths
            )
        }
        if (hidingNow && bucketId in _pinnedFolders.value) {
            val nextPinned = _pinnedFolders.value - bucketId
            _pinnedFolders.value = nextPinned
            prefs.pinnedFolders = nextPinned
        }
    }

    fun hideFolder(folder: VideoFolder) {
        val normalizedPath = folder.path.trim().trimEnd('/').takeIf { it.isNotEmpty() }
        lastSwipeRemovalElapsedMs = SystemClock.elapsedRealtime()
        if (folder.bucketId.isNotBlank() && folder.bucketId in _pinnedFolders.value) {
            val nextPinned = _pinnedFolders.value - folder.bucketId
            _pinnedFolders.value = nextPinned
            prefs.pinnedFolders = nextPinned
        }
        // Instant optimistic removal on Main so Home Folders LazyColumn starts gliding up on frame 0
        val remainingFolders = _folders.value.filterNot { candidate ->
            (folder.bucketId.isNotBlank() && candidate.bucketId == folder.bucketId) ||
                (normalizedPath != null && candidate.path.trim().trimEnd('/').equals(normalizedPath, ignoreCase = true))
        }
        if (remainingFolders.size != _folders.value.size) {
            _folders.value = remainingFolders
        }
        if (_selectedFolder.value?.bucketId == folder.bucketId) {
            _selectedFolder.value = null
        }
        updateGlobalSettings { current ->
            val nextBuckets = current.hiddenFolderBucketIds.toMutableSet().apply {
                if (folder.bucketId.isNotBlank()) add(folder.bucketId)
            }
            val nextPaths = current.hiddenFolderPaths.toMutableSet().apply {
                if (normalizedPath != null) add(normalizedPath)
            }
            current.copy(
                hiddenFolderBucketIds = nextBuckets,
                hiddenFolderPaths = nextPaths
            )
        }
    }

    fun unhideFolder(folder: VideoFolder) {
        unhideFolderByKey(bucketId = folder.bucketId, path = folder.path)
    }

    fun unhideFolderByKey(bucketId: String?, path: String?) {
        val normalizedPath = path?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        updateGlobalSettings { current ->
            val nextBuckets = current.hiddenFolderBucketIds.toMutableSet()
            val nextPaths = current.hiddenFolderPaths.toMutableSet()
            if (!bucketId.isNullOrBlank()) {
                nextBuckets.remove(bucketId)
            }
            if (normalizedPath != null) {
                nextPaths.removeAll { it.equals(normalizedPath, ignoreCase = true) }
                // Also remove any discovered bucket matching that path so it reappears immediately
                _allDiscoveredFolders.value
                    .filter { it.path.trim().trimEnd('/').equals(normalizedPath, ignoreCase = true) }
                    .forEach { nextBuckets.remove(it.bucketId) }
            }
            current.copy(
                hiddenFolderBucketIds = nextBuckets,
                hiddenFolderPaths = nextPaths
            )
        }
    }

    fun unhideAllFolders() {
        updateGlobalSettings { current ->
            current.copy(
                hiddenFolderBucketIds = emptySet(),
                hiddenFolderPaths = emptySet()
            )
        }
    }

    fun toggleFileExtensionEnabled(ext: String) {
        val normalized = ext.lowercase(java.util.Locale.ROOT).removePrefix(".")
        updateGlobalSettings { current ->
            val nextSet = current.enabledFileExtensions.toMutableSet()
            if (nextSet.contains(normalized)) {
                if (nextSet.size > 1) nextSet.remove(normalized)
            } else {
                nextSet.add(normalized)
            }
            current.copy(enabledFileExtensions = nextSet)
        }
    }

    fun toggleAspectRatioEnabled(mode: AspectRatioMode) {
        updateGlobalSettings { current ->
            val normalizedSet = current.enabledAspectRatios.mapNotNull { token ->
                AspectRatioMode.entries.find {
                    it.label.equals(token, ignoreCase = true) ||
                        it.name.equals(token, ignoreCase = true)
                }?.label
            }.toMutableSet()
            if (normalizedSet.contains(mode.label)) {
                // Spec 5: Prevent turning off the last remaining active ratio
                if (normalizedSet.size > 1) {
                    normalizedSet.remove(mode.label)
                }
            } else {
                normalizedSet.add(mode.label)
            }
            current.copy(enabledAspectRatios = normalizedSet)
        }
    }

    fun resetAllSettingsToFactoryDefaults() {
        prefs.resetAllSettingsToFactoryDefaults()
        _viewMode.value = prefs.viewMode
        _layoutMode.value = prefs.layoutMode
        _folderViewMode.value = prefs.folderViewMode
        _folderLayoutStyles.value = prefs.folderLayoutStyles
        _folderSortField.value = prefs.folderSortField
        _folderSortOrder.value = prefs.folderSortOrder
        _videoSortField.value = prefs.videoSortField
        _videoSortOrder.value = prefs.videoSortOrder
        _doubleTapSkipSec.value = prefs.doubleTapSkipSeconds
        _isBackgroundPlayEnabled.value = false
        OnyxMediaSessionBridge.setBackgroundPlayEnabled(false)
        OnyxMediaSessionBridge.setAutoBackgroundAudioEnabled(false)
        OnyxMediaSessionBridge.stopSessionService(
            context = getApplication(),
            owner = playerEngine,
            clearActivePlayer = false
        )
        _isNightModeEnabled.value = false
        _isPipPreferenceEnabled.value = false
        _subtitleCustomization.value = prefs.subtitleCustomization
        _videoDisplaySettings.value = prefs.videoDisplaySettings
        _gestureConfig.value = prefs.gestureConfig
        _globalSettings.value = prefs.globalSettings
        _showHiddenFoldersFlow.value = prefs.globalSettings.showHiddenFolders
        if (!prefs.globalSettings.showHiddenFolders) {
            hiddenFolderScanJob?.cancel()
            hiddenMetadataEnrichJob?.cancel()
        }
        _pinnedRibbonItems.value = loadPinnedQuickActions()
        _hudSlotAssignments.value = prefs.getHudSlotAssignments()
        playerEngine.switchDecoder(DecoderMode.HW_PLUS)
        playerEngine.resetEqualizer()
        refreshLibrary()
        playerEngine.showGlassToast(localizedString(R.string.toast_settings_reset_defaults))
    }

    // ========================================================================
    // EXPORT / IMPORT BACKUP (SETTINGS + WATCH HISTORY)
    // ========================================================================

    fun createBackupExport(): BackupExportResult {
        return NocturneBackupManager.exportBackup(prefs)
    }

    fun parseBackupJson(rawJson: String): Result<ParsedOnyxBackup> {
        return NocturneBackupManager.parseAndValidateBackup(rawJson)
    }

    suspend fun restoreBackupAndRefresh(
        backup: ParsedOnyxBackup,
        includeHistory: Boolean
    ): BackupRestoreResult {
        val result = withContext(Dispatchers.IO) {
            NocturneBackupManager.applyBackup(
                prefs = prefs,
                backup = backup,
                includeHistory = includeHistory
            )
        }
        withContext(Dispatchers.Main) {
            reloadAllStateAfterBackupImport(includeHistory = includeHistory)
        }
        return result
    }

    private fun reloadAllStateAfterBackupImport(includeHistory: Boolean) {
        val refreshedGlobal = prefs.globalSettings
        _globalSettings.value = refreshedGlobal
        _showHiddenFoldersFlow.value = refreshedGlobal.showHiddenFolders
        if (!refreshedGlobal.showHiddenFolders) {
            hiddenFolderScanJob?.cancel()
            hiddenMetadataEnrichJob?.cancel()
        }
        _viewMode.value = prefs.viewMode
        _layoutMode.value = prefs.layoutMode
        _folderViewMode.value = prefs.folderViewMode
        _folderLayoutStyles.value = prefs.folderLayoutStyles
        _folderSortField.value = prefs.folderSortField
        _folderSortOrder.value = prefs.folderSortOrder
        _videoSortField.value = prefs.videoSortField
        _videoSortOrder.value = prefs.videoSortOrder
        _doubleTapSkipSec.value = prefs.doubleTapSkipSeconds
        _folderLastPlayedMap.value = prefs.getFolderLastPlayedMap()
        _playlistLastPlayedMap.value = prefs.getPlaylistLastPlayedMap()
        _subtitleCustomization.value = prefs.subtitleCustomization
        _videoDisplaySettings.value = prefs.videoDisplaySettings
        _gestureConfig.value = prefs.gestureConfig
        _pinnedRibbonItems.value = loadPinnedQuickActions()
        _hudSlotAssignments.value = prefs.getHudSlotAssignments()
        _dynamicCinemaColorArgb.value = prefs.dynamicCinemaLastColor
        _pinnedFolders.value = prefs.pinnedFolders
        _pinnedVideos.value = prefs.pinnedVideos

        val nextBgPlay = if (refreshedGlobal.rememberState.backgroundPlay) {
            prefs.backgroundPlayEnabled
        } else {
            false
        }
        _isBackgroundPlayEnabled.value = nextBgPlay
        OnyxMediaSessionBridge.setBackgroundPlayEnabled(nextBgPlay)
        OnyxMediaSessionBridge.setAutoBackgroundAudioEnabled(
            refreshedGlobal.backgroundPipBehavior == BackgroundPipBehavior.BACKGROUND_AUDIO
        )
        _isNightModeEnabled.value = if (refreshedGlobal.rememberState.nightMode) {
            prefs.nightModeEnabled
        } else {
            false
        }
        _isPipPreferenceEnabled.value = if (refreshedGlobal.rememberState.pipMode) {
            prefs.savedPipPreferenceEnabled
        } else {
            false
        }

        playerEngine.applyGlobalSettingsToPlayer(refreshedGlobal)
        playerEngine.toggleVolumeBoostEnabled(prefs.volumeBoostEnabled)
        playerEngine.toggleSwAudioPreferred(prefs.swAudioPreferred)

        if (includeHistory) {
            _totalWatchedMinutes.value = (prefs.totalWatchedMs / 60_000L).toInt()
            _totalPlaysCount.value = prefs.totalPlaysCount
            _customPlaylists.value = prefs.getCustomPlaylists()
            _favoriteVideoUris.value = prefs.favoriteVideoUris
            _watchLaterVideoUris.value = prefs.watchLaterVideoUris
            _favoriteStreamUris.value = prefs.favoriteStreamUris
            _customStreamEntries.value = prefs.getCustomStreams()
            refreshCurrentBookmarks()
            refreshSavedMetadataOnItems()
        }

        refreshLibrary()
    }

    // ========================================================================
    // STAGE 2 UPDATERS: SUBTITLES, DISPLAY, BOOKMARKS & GESTURE CUSTOMIZATION
    // ========================================================================

    fun updateSubtitleCustomization(transform: (SubtitleCustomization) -> SubtitleCustomization) {
        val prev = _subtitleCustomization.value
        val raw = transform(prev)
        val synced = when {
            raw.subtitleVerticalPosition != prev.subtitleVerticalPosition -> {
                val pos = raw.subtitleVerticalPosition.coerceIn(0f, 1.0f)
                raw.copy(
                    subtitleVerticalPosition = pos,
                    bottomMarginDp = (12f + pos * 300f).coerceIn(8f, 120f)
                )
            }
            raw.bottomMarginDp != prev.bottomMarginDp -> {
                val pos = ((raw.bottomMarginDp - 12f) / 300f).coerceIn(0f, 1.0f)
                raw.copy(subtitleVerticalPosition = pos)
            }
            else -> raw
        }
        _subtitleCustomization.value = synced
        prefs.subtitleCustomization = synced
        if (prev.fontSizeSp != synced.fontSizeSp ||
            prev.subtitleVerticalPosition != synced.subtitleVerticalPosition
        ) {
            playerEngine.updateBitmapSubtitlePresentation(customization = synced)
        }
        if (prev.nativeAssStylingEnabled != synced.nativeAssStylingEnabled) {
            playerEngine.setNativeAssStylingEnabled(synced.nativeAssStylingEnabled)
        }
    }

    fun deleteSavedCustomFont(fileName: String) {
        val cleanName = fileName.trim()
        if (cleanName.isEmpty()) return
        com.example.data.OnyxCustomFontManager.deleteFontFromLibrary(getApplication(), cleanName)
        if (_globalSettings.value.customFontFileName == cleanName) {
            updateGlobalSettings {
                it.copy(
                    appFontPreset = if (it.appFontPreset == com.example.model.AppFontPreset.CUSTOM) {
                        com.example.model.AppFontPreset.DEFAULT
                    } else {
                        it.appFontPreset
                    },
                    customFontFileName = "",
                    customFontDisplayName = ""
                )
            }
        }
        if (_subtitleCustomization.value.customFontFileName == cleanName) {
            updateSubtitleCustomization {
                it.copy(
                    fontPreset = if (it.fontPreset == com.example.model.AppFontPreset.CUSTOM) {
                        com.example.model.AppFontPreset.DEFAULT
                    } else {
                        it.fontPreset
                    },
                    customFontFileName = "",
                    customFontDisplayName = ""
                )
            }
        }
    }

    fun updateVideoDisplaySettings(transform: (VideoDisplaySettings) -> VideoDisplaySettings) {
        val prev = _videoDisplaySettings.value
        val updated = transform(prev)
        _videoDisplaySettings.value = updated
        prefs.videoDisplaySettings = updated
        if (prev.videoDisplayEnabled != updated.videoDisplayEnabled) {
            playerEngine.setVideoTrackEnabled(updated.videoDisplayEnabled)
        }
    }

    fun applyVideoPicturePreset(preset: VideoPicturePreset) {
        updateVideoDisplaySettings { it.withPresetApplied(preset) }
    }

    fun resetVideoColorFilters() {
        updateVideoDisplaySettings { it.withPresetApplied(VideoPicturePreset.ORIGINAL) }
        playerEngine.showGlassToast(localizedString(R.string.toast_display_colors_reset))
    }

    fun updateGestureConfig(transform: (GestureCustomizationConfig) -> GestureCustomizationConfig) {
        val updated = transform(_gestureConfig.value)
        _gestureConfig.value = updated
        _doubleTapSkipSec.value = updated.doubleTapSkipSec
        prefs.gestureConfig = updated
    }

    fun refreshCurrentBookmarks() {
        val uriStr = playerEngine.currentVideo.value?.uri?.toString() ?: return
        _currentVideoBookmarks.value = prefs.getBookmarks(uriStr)
    }

    fun addBookmarkAtCurrentPosition(customLabel: String) {
        val video = playerEngine.currentVideo.value ?: return
        val pos = playerEngine.currentPositionMs.value
        val label = customLabel.trim().ifBlank { "Scene @ ${formatDuration(pos)}" }
        val updated = prefs.addBookmark(video.uri.toString(), pos, label)
        _currentVideoBookmarks.value = updated
        playerEngine.showGlassToast(localizedString(R.string.toast_bookmark_saved, label))
    }

    fun saveCutSnapshotMarker() {
        val video = playerEngine.currentVideo.value ?: return
        val pos = playerEngine.currentPositionMs.value
        val label = "Cut / Snapshot (${playerEngine.videoWidth.value}x${playerEngine.videoHeight.value}) @ ${formatDuration(pos)}"
        val updated = prefs.addBookmark(video.uri.toString(), pos, label)
        _currentVideoBookmarks.value = updated
        playerEngine.showGlassToast(localizedString(R.string.toast_clip_snapshot_logged, formatDuration(pos)))
    }

    fun deleteBookmark(bookmarkId: String) {
        val video = playerEngine.currentVideo.value ?: return
        val updated = prefs.deleteBookmark(video.uri.toString(), bookmarkId)
        _currentVideoBookmarks.value = updated
        playerEngine.showGlassToast(localizedString(R.string.toast_bookmark_removed))
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        prefs.autoCheckUpdates = enabled
        _autoCheckUpdates.value = enabled
    }

    private suspend fun checkForUpdatesOnStartupIfEligible() {
        if (!ENABLE_IN_APP_UPDATER) return
        if (!prefs.autoCheckUpdates) return
        if (!hasRunStartupUpdateCheckThisSession.compareAndSet(false, true)) return

        val result = UpdateNoticeManager.fetchManifest()
        val manifest = result.getOrNull() ?: return
        val outcome = UpdateNoticeManager.evaluateNotice(
            manifest = manifest,
            isManualCheck = false,
            ignoredIds = prefs.ignoredNoticeIds
        )
        if (outcome is UpdateCheckOutcome.ShowNotice) {
            _updateDownloadState.value = UpdateDownloadState.Idle
            _activeUpdateNotice.value = outcome.manifest
        }
    }

    fun checkForUpdatesManually() {
        if (!ENABLE_IN_APP_UPDATER) return
        if (_isCheckingForUpdates.value) return
        _isCheckingForUpdates.value = true
        _manualUpdateStatusMessage.value = localizedString(R.string.update_checking)
        viewModelScope.launch {
            val result = UpdateNoticeManager.fetchManifest()
            _isCheckingForUpdates.value = false
            result.onSuccess { manifest ->
                when (
                    val outcome = UpdateNoticeManager.evaluateNotice(
                        manifest = manifest,
                        isManualCheck = true,
                        ignoredIds = prefs.ignoredNoticeIds
                    )
                ) {
                    is UpdateCheckOutcome.ShowNotice -> {
                        _manualUpdateStatusMessage.value = null
                        _updateDownloadState.value = UpdateDownloadState.Idle
                        _activeUpdateNotice.value = outcome.manifest
                    }
                    UpdateCheckOutcome.UpToDate,
                    UpdateCheckOutcome.Skipped -> {
                        val msg = localizedString(R.string.update_up_to_date)
                        _manualUpdateStatusMessage.value = msg
                        playerEngine.showGlassToast(msg)
                    }
                    is UpdateCheckOutcome.NetworkError -> {
                        val msg = localizedString(R.string.update_network_error)
                        _manualUpdateStatusMessage.value = msg
                        playerEngine.showGlassToast(msg)
                    }
                }
            }.onFailure {
                val msg = localizedString(R.string.update_network_error)
                _manualUpdateStatusMessage.value = msg
                playerEngine.showGlassToast(msg)
            }
        }
    }

    fun ignoreActiveUpdateNotice() {
        val current = _activeUpdateNotice.value
        if (current != null && current.id.isNotBlank()) {
            prefs.addIgnoredNoticeId(current.id)
        }
        cancelUpdateApkDownload()
        _activeUpdateNotice.value = null
    }

    fun dismissActiveUpdateNotice() {
        if (_updateDownloadState.value is UpdateDownloadState.Downloading) return
        _activeUpdateNotice.value = null
        _updateDownloadState.value = UpdateDownloadState.Idle
    }

    fun openActiveNoticeActionUrl() {
        val current = _activeUpdateNotice.value ?: return
        val opened = UpdateNoticeManager.openUrlInBrowser(getApplication(), current.actionUrl)
        if (current.id.isNotBlank()) {
            prefs.addIgnoredNoticeId(current.id)
        }
        _activeUpdateNotice.value = null
        _updateDownloadState.value = UpdateDownloadState.Idle
        if (!opened) {
            playerEngine.showGlassToast(localizedString(R.string.update_open_link_failed))
        }
    }

    fun openUpdateFallbackUrl(url: String) {
        val opened = UpdateNoticeManager.openUrlInBrowser(getApplication(), url)
        if (!opened) {
            playerEngine.showGlassToast(localizedString(R.string.update_open_browser_failed))
        }
    }

    fun startUpdateApkDownload() {
        val manifest = _activeUpdateNotice.value ?: return
        val bestApkUrl = UpdateNoticeManager.selectBestApkUrl(manifest.apkUrls)
        val browserFallbackUrl = manifest.actionUrl.takeIf { it.isNotBlank() } ?: bestApkUrl
        if (bestApkUrl.isNullOrBlank()) {
            _updateDownloadState.value = UpdateDownloadState.Error(
                message = localizedString(R.string.update_no_compatible_apk),
                fallbackUrl = browserFallbackUrl
            )
            return
        }

        updateDownloadJob?.cancel()
        _updateDownloadState.value = UpdateDownloadState.Downloading(0L, -1L)
        updateDownloadJob = viewModelScope.launch {
            try {
                val downloadResult = UpdateNoticeManager.downloadApkWithFallback(
                    context = getApplication(),
                    apkUrls = manifest.apkUrls,
                    onProgress = { downloaded, total ->
                        _updateDownloadState.value = UpdateDownloadState.Downloading(downloaded, total)
                    }
                )
                downloadResult.onSuccess { apkFile ->
                    val canInstall = UpdateNoticeManager.canRequestPackageInstalls(getApplication())
                    if (canInstall) {
                        _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                            apkFile = apkFile,
                            needsInstallPermission = false
                        )
                        val launched = UpdateNoticeManager.launchApkInstaller(getApplication(), apkFile)
                        if (!launched) {
                            _updateDownloadState.value = UpdateDownloadState.Error(
                                message = localizedString(R.string.update_open_installer_failed),
                                fallbackUrl = browserFallbackUrl
                            )
                        }
                    } else {
                        _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                            apkFile = apkFile,
                            needsInstallPermission = true
                        )
                    }
                }.onFailure { err ->
                    _updateDownloadState.value = UpdateDownloadState.Error(
                        message = err.message?.takeIf { it.isNotBlank() }
                            ?: localizedString(R.string.update_download_interrupted),
                        fallbackUrl = browserFallbackUrl
                    )
                }
            } catch (_: CancellationException) {
                UpdateNoticeManager.deletePartialDownload(getApplication())
                _updateDownloadState.value = UpdateDownloadState.Idle
            }
        }
    }

    fun cancelUpdateApkDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        UpdateNoticeManager.deletePartialDownload(getApplication())
        _updateDownloadState.value = UpdateDownloadState.Idle
    }

    fun openInstallPermissionSettings() {
        val opened = UpdateNoticeManager.openUnknownSourcesSettings(getApplication())
        if (!opened) {
            playerEngine.showGlassToast(localizedString(R.string.update_install_unknown_apps))
        }
    }

    fun refreshInstallPermissionState() {
        val current = _updateDownloadState.value as? UpdateDownloadState.ReadyToInstall ?: return
        val canInstall = UpdateNoticeManager.canRequestPackageInstalls(getApplication())
        if (current.needsInstallPermission && canInstall) {
            _updateDownloadState.value = current.copy(needsInstallPermission = false)
        }
    }

    fun installDownloadedUpdateApk() {
        val current = _updateDownloadState.value as? UpdateDownloadState.ReadyToInstall ?: return
        val app = getApplication<Application>()
        if (!UpdateNoticeManager.canRequestPackageInstalls(app)) {
            _updateDownloadState.value = current.copy(needsInstallPermission = true)
            openInstallPermissionSettings()
            return
        }
        val launched = UpdateNoticeManager.launchApkInstaller(app, current.apkFile)
        if (!launched) {
            val fallback = _activeUpdateNotice.value?.let {
                UpdateNoticeManager.selectBestApkUrl(it.apkUrls)
            }
            _updateDownloadState.value = UpdateDownloadState.Error(
                message = localizedString(R.string.update_launch_installer_failed),
                fallbackUrl = fallback
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        updateDownloadJob?.cancel()
        vaultRefreshJob?.cancel()
        vaultMetadataEnrichJob?.cancel()
        resumeSignatureCheckJob?.cancel()
        mediaStoreDebounceJob?.cancel()
        hiddenFolderScanJob?.cancel()
        hiddenMetadataEnrichJob?.cancel()
        closeDedicatedSystemPipIfActive(pausePlayback = true)
        dismissCustomResizablePopup(restoreToFullscreen = false, pauseIfConfigured = false)
        unregisterMediaStoreObserver()
        playerEngine.release()
    }
}
