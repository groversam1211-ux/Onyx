package com.example.ui.library

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.VideoThumbnailCache
import com.example.model.BottomTab
import com.example.model.DecoderMode
import com.example.model.LayoutMode
import com.example.model.LibrarySubScreen
import com.example.model.QuickFilter
import com.example.model.SettingsCategory
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.ViewMode
import com.example.model.WatchStatus
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.NocturneViewModel
import com.example.ui.player.ControlsAndGesturesDialog
import com.example.ui.playlists.AddVideosToPlaylistDialog
import com.example.ui.playlists.VideoPlaylistsScreen
import com.example.ui.settings.NocturneSettingsScreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.toolkit.BackgroundMusicModeScreen
import com.example.ui.toolkit.MediaManagerScreen
import com.example.ui.toolkit.NetworkStreamHubScreen
import com.example.ui.toolkit.ToolkitHubScreen
import com.example.ui.vault.PrivateVaultScreen
import kotlin.math.roundToInt

@Composable
fun NocturneLibraryScreen(
    viewModel: NocturneViewModel
) {
    val allVideos by viewModel.allVideos.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val selectedFolder by viewModel.selectedFolder.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val activeSubScreen by viewModel.activeSubScreen.collectAsState()
    val quickFilter by viewModel.quickFilter.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val layoutMode by viewModel.layoutMode.collectAsState()
    val sortField by viewModel.sortField.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResFilter by viewModel.searchResolutionFilter.collectAsState()
    val totalWatchedMinutes by viewModel.totalWatchedMinutes.collectAsState()
    val totalPlaysCount by viewModel.totalPlaysCount.collectAsState()
    val lastPlayedVideo by viewModel.lastPlayedVideo.collectAsState()
    val gestureConfig by viewModel.gestureConfig.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val selectedVideoUris by viewModel.selectedVideoUris.collectAsState()
    val customPlaylists by viewModel.customPlaylists.collectAsState()
    val favoriteVideoUris by viewModel.favoriteVideoUris.collectAsState()
    val watchLaterVideoUris by viewModel.watchLaterVideoUris.collectAsState()
    val isVaultPinConfigured by viewModel.isVaultPinConfigured.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val vaultVideos by viewModel.vaultVideos.collectAsState()
    val customStreamEntries by viewModel.customStreamEntries.collectAsState()
    val favoriteStreamUris by viewModel.favoriteStreamUris.collectAsState()
    val isBackgroundPlayEnabled by viewModel.isBackgroundPlayEnabled.collectAsState()

    val activeDecoder by viewModel.playerEngine.activeDecoder.collectAsState()
    val isPlaying by viewModel.playerEngine.isPlaying.collectAsState()
    val currentEngineVideo by viewModel.playerEngine.currentVideo.collectAsState()
    val currentEnginePosMs by viewModel.playerEngine.currentPositionMs.collectAsState()
    val toastMessage by viewModel.playerEngine.toastMessage.collectAsState()

    var showSortModal by remember { mutableStateOf(false) }
    var showUrlStreamModal by remember { mutableStateOf(false) }
    var showGesturesHubModal by remember { mutableStateOf(false) }
    var inspectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingPlaylistAddUris by remember { mutableStateOf<List<String>?>(null) }

    val isMultiSelectActive = selectedVideoUris.isNotEmpty()
    val accentColor = LocalNocturneAccent.current

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.handlePickedVideoUri(uri)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handlePickedVideoUri(uri)
        }
    }

    BackHandler(
        enabled = isMultiSelectActive ||
            activeSubScreen != LibrarySubScreen.NONE ||
            selectedFolder != null ||
            activeTab != BottomTab.HOME
    ) {
        when {
            isMultiSelectActive -> viewModel.clearMultiSelection()
            activeSubScreen != LibrarySubScreen.NONE -> viewModel.openSubScreen(LibrarySubScreen.NONE)
            selectedFolder != null -> viewModel.openFolder(null)
            else -> viewModel.selectTab(BottomTab.HOME)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("nocturne_library_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(bottom = if (activeSubScreen == LibrarySubScreen.SETTINGS_SUITE) 0.dp else 136.dp)
        ) {
            // Sub-screens
            when (activeSubScreen) {
                LibrarySubScreen.PRIVATE_VAULT -> {
                    TopLibraryBar(
                        title = "Private Vault",
                        showBackArrow = true,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = { viewModel.openSubScreen(LibrarySubScreen.SEARCH) },
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )
                    PrivateVaultScreen(
                        isPinConfigured = isVaultPinConfigured,
                        isVaultUnlocked = isVaultUnlocked,
                        hasRecoveryPhrase = viewModel.prefs.hasVaultRecoveryPhrase,
                        vaultVideos = vaultVideos,
                        publicVideos = allVideos,
                        onSetupOrChangePin = { pin, recovery ->
                            viewModel.setupOrUpdateVaultPin(pin, recovery)
                        },
                        onVerifyPin = { pin -> viewModel.attemptUnlockVaultWithPin(pin) },
                        onVerifyRecoveryPhrase = { phrase -> viewModel.attemptUnlockVaultWithRecovery(phrase) },
                        onLockVaultImmediately = { viewModel.lockVaultImmediately() },
                        onPlayVaultVideo = { video, queue ->
                            viewModel.openVideoInPlayer(video, queue)
                        },
                        onRestoreVideoToPublic = { video ->
                            viewModel.restoreVideosFromPrivateVault(listOf(video.uri.toString()))
                        },
                        onLockPublicVideosInVault = { uris ->
                            viewModel.moveVideosToPrivateVault(uris)
                        },
                        thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) }
                    )
                }

                LibrarySubScreen.VIDEO_PLAYLISTS -> {
                    TopLibraryBar(
                        title = "Video Playlists",
                        showBackArrow = true,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = { viewModel.openSubScreen(LibrarySubScreen.SEARCH) },
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )
                    VideoPlaylistsScreen(
                        allVideos = allVideos,
                        customPlaylists = customPlaylists,
                        favoriteUris = favoriteVideoUris,
                        watchLaterUris = watchLaterVideoUris,
                        onCreatePlaylist = { name, desc, uris ->
                            viewModel.createPlaylist(name, desc, uris)
                        },
                        onRenamePlaylist = { id, name, desc ->
                            viewModel.renamePlaylist(id, name, desc)
                        },
                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                        onAddVideosToPlaylist = { id, uris ->
                            viewModel.addVideosToPlaylist(id, uris)
                        },
                        onRemoveVideoFromPlaylist = { id, uriStr ->
                            viewModel.removeVideoFromPlaylist(id, uriStr)
                        },
                        onMoveVideoInPlaylist = { id, from, to ->
                            viewModel.moveVideoInPlaylist(id, from, to)
                        },
                        onPlayQueue = { queue, shuffle, musicOnly ->
                            viewModel.playPlaylistQueue(queue, shuffle = shuffle, musicOnly = musicOnly)
                        },
                        thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) }
                    )
                }

                LibrarySubScreen.MEDIA_MANAGER -> {
                    TopLibraryBar(
                        title = "Media Manager",
                        showBackArrow = true,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = { viewModel.openSubScreen(LibrarySubScreen.SEARCH) },
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )
                    MediaManagerScreen(
                        allVideos = allVideos,
                        onPlayVideo = { video -> viewModel.openVideoInPlayer(video, allVideos) },
                        onToggleWatched = { video -> viewModel.toggleVideoWatchedStatus(video) },
                        onMoveToVault = { video ->
                            viewModel.moveVideosToPrivateVault(listOf(video.uri.toString()))
                        },
                        thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) }
                    )
                }

                LibrarySubScreen.NETWORK_STREAM_HUB -> {
                    TopLibraryBar(
                        title = "Network Stream",
                        showBackArrow = true,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = { viewModel.openSubScreen(LibrarySubScreen.SEARCH) },
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )
                    NetworkStreamHubScreen(
                        recentStreams = customStreamEntries,
                        favoriteStreamUris = favoriteStreamUris,
                        hwPlusNetworkDefault = globalSettings.hwPlusNetworkDefault,
                        onToggleHwPlusNetworkDefault = { enabled ->
                            viewModel.updateGlobalSettings { it.copy(hwPlusNetworkDefault = enabled) }
                        },
                        onPlayStream = { url, title, decoder ->
                            viewModel.addAndPlayStreamUrl(url, title, overrideDecoder = decoder)
                        },
                        onToggleFavoriteStream = { uriStr -> viewModel.toggleFavoriteStream(uriStr) },
                        onRemoveStream = { uriStr -> viewModel.removeStreamFromHistory(uriStr) }
                    )
                }

                LibrarySubScreen.MUSIC_MODE_QUEUE -> {
                    TopLibraryBar(
                        title = "Music Mode",
                        showBackArrow = true,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = { viewModel.openSubScreen(LibrarySubScreen.SEARCH) },
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )
                    BackgroundMusicModeScreen(
                        folders = folders,
                        playlists = customPlaylists,
                        allVideos = allVideos,
                        isBackgroundPlayEnabled = isBackgroundPlayEnabled,
                        onToggleBackgroundPlay = { viewModel.toggleBackgroundPlay() },
                        onPlayAudioQueue = { queue ->
                            viewModel.playPlaylistQueue(queue, shuffle = false, musicOnly = true)
                        }
                    )
                }

                LibrarySubScreen.SETTINGS_SUITE -> {
                    NocturneSettingsScreen(
                        viewModel = viewModel,
                        onClose = { viewModel.openSubScreen(LibrarySubScreen.NONE) }
                    )
                }

                LibrarySubScreen.SEARCH -> {
                    TopLibraryBar(
                        title = "Search",
                        showBackArrow = true,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = {},
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )
                    SearchTabContent(
                        allVideos = allVideos,
                        query = searchQuery,
                        resFilter = searchResFilter,
                        selectedVideoUris = selectedVideoUris,
                        selectThumbnailToMultiSelect = globalSettings.selectThumbnailToMultiSelect,
                        favoriteUris = favoriteVideoUris,
                        watchLaterUris = watchLaterVideoUris,
                        onQueryChange = { viewModel.setSearchQuery(it) },
                        onResFilterToggle = { viewModel.setSearchResolutionFilter(it) },
                        onPlayVideo = { video, queue, decoderOverride ->
                            viewModel.openVideoInPlayer(video, queue, decoderOverride)
                        },
                        onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                        onInspectVideo = { inspectedVideo = it },
                        onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                        onToggleFavorite = { viewModel.toggleFavoriteVideo(it) },
                        onToggleWatchLater = { viewModel.toggleWatchLaterVideo(it) },
                        onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                        onLockInVault = { uriStr -> viewModel.moveVideosToPrivateVault(listOf(uriStr)) }
                    )
                }

                LibrarySubScreen.NONE -> {
                    // 1. BITCHORD-STYLE TOP BAR
                    TopLibraryBar(
                        title = when {
                            selectedFolder != null -> selectedFolder!!.name
                            activeTab == BottomTab.HOME -> "Library"
                            activeTab == BottomTab.FOLDERS -> "Folders"
                            activeTab == BottomTab.PLAYLISTS -> "Playlists"
                            activeTab == BottomTab.HISTORY -> "Watch History"
                            else -> "Toolkit & Suite"
                        },
                        showBackArrow = selectedFolder != null,
                        accentColor = accentColor,
                        onBackClick = { viewModel.openFolder(null) },
                        onPickVideoClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onSearchClick = { viewModel.openSubScreen(LibrarySubScreen.SEARCH) },
                        onSortClick = { showSortModal = true },
                        onGesturesHubClick = { showGesturesHubModal = true },
                        onSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) },
                        onRefreshClick = { viewModel.refreshLibrary() }
                    )

                    // 2. TAB CONTENT
                    when (activeTab) {
                        BottomTab.HOME -> {
                            HomeTabContent(
                                allVideos = allVideos,
                                folders = folders,
                                selectedFolder = selectedFolder,
                                quickFilter = quickFilter,
                                viewMode = viewMode,
                                layoutMode = layoutMode,
                                totalWatchedMinutes = totalWatchedMinutes,
                                totalPlaysCount = totalPlaysCount,
                                activeDecoder = activeDecoder,
                                lastPlayedVideo = lastPlayedVideo,
                                selectedVideoUris = selectedVideoUris,
                                selectThumbnailToMultiSelect = globalSettings.selectThumbnailToMultiSelect,
                                scrollToLastMedia = globalSettings.scrollToLastMedia,
                                favoriteUris = favoriteVideoUris,
                                watchLaterUris = watchLaterVideoUris,
                                accentColor = accentColor,
                                onSelectQuickFilter = { filter ->
                                    viewModel.selectQuickFilter(filter)
                                },
                                onOpenFolder = { folder -> viewModel.openFolder(folder) },
                                onPlayVideo = { video, queue, decoderOverride ->
                                    viewModel.openVideoInPlayer(video, queue, decoderOverride)
                                },
                                onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                onInspectVideo = { inspectedVideo = it },
                                onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                onToggleFavorite = { viewModel.toggleFavoriteVideo(it) },
                                onToggleWatchLater = { viewModel.toggleWatchLaterVideo(it) },
                                onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                onLockInVault = { uriStr -> viewModel.moveVideosToPrivateVault(listOf(uriStr)) },
                                onPickVideo = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                        }

                        BottomTab.FOLDERS -> {
                            FoldersTabContent(
                                folders = folders,
                                allVideos = allVideos,
                                selectedFolder = selectedFolder,
                                viewMode = viewMode,
                                layoutMode = layoutMode,
                                selectedVideoUris = selectedVideoUris,
                                selectThumbnailToMultiSelect = globalSettings.selectThumbnailToMultiSelect,
                                scrollToLastMedia = globalSettings.scrollToLastMedia,
                                lastPlayedVideo = lastPlayedVideo,
                                favoriteUris = favoriteVideoUris,
                                watchLaterUris = watchLaterVideoUris,
                                onOpenFolder = { viewModel.openFolder(it) },
                                onPlayVideo = { video, queue, decoderOverride ->
                                    viewModel.openVideoInPlayer(video, queue, decoderOverride)
                                },
                                onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                onInspectVideo = { inspectedVideo = it },
                                onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                onToggleFavorite = { viewModel.toggleFavoriteVideo(it) },
                                onToggleWatchLater = { viewModel.toggleWatchLaterVideo(it) },
                                onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                onLockInVault = { uriStr -> viewModel.moveVideosToPrivateVault(listOf(uriStr)) }
                            )
                        }

                        BottomTab.PLAYLISTS -> {
                            VideoPlaylistsScreen(
                                allVideos = allVideos,
                                customPlaylists = customPlaylists,
                                favoriteUris = favoriteVideoUris,
                                watchLaterUris = watchLaterVideoUris,
                                onCreatePlaylist = { name, desc, uris ->
                                    viewModel.createPlaylist(name, desc, uris)
                                },
                                onRenamePlaylist = { id, name, desc ->
                                    viewModel.renamePlaylist(id, name, desc)
                                },
                                onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                onAddVideosToPlaylist = { id, uris ->
                                    viewModel.addVideosToPlaylist(id, uris)
                                },
                                onRemoveVideoFromPlaylist = { id, uriStr ->
                                    viewModel.removeVideoFromPlaylist(id, uriStr)
                                },
                                onMoveVideoInPlaylist = { id, from, to ->
                                    viewModel.moveVideoInPlaylist(id, from, to)
                                },
                                onPlayQueue = { queue, shuffle, musicOnly ->
                                    viewModel.playPlaylistQueue(queue, shuffle = shuffle, musicOnly = musicOnly)
                                },
                                thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) }
                            )
                        }

                        BottomTab.HISTORY -> {
                            HistoryTabContent(
                                videos = allVideos
                                    .filter { it.lastPlayedTimestamp > 0L || it.lastPositionMs > 0L }
                                    .sortedByDescending { it.lastPlayedTimestamp },
                                selectedVideoUris = selectedVideoUris,
                                selectThumbnailToMultiSelect = globalSettings.selectThumbnailToMultiSelect,
                                favoriteUris = favoriteVideoUris,
                                watchLaterUris = watchLaterVideoUris,
                                onPlayVideo = { video, queue, decoderOverride ->
                                    viewModel.openVideoInPlayer(video, queue, decoderOverride)
                                },
                                onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                onInspectVideo = { inspectedVideo = it },
                                onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                onToggleFavorite = { viewModel.toggleFavoriteVideo(it) },
                                onToggleWatchLater = { viewModel.toggleWatchLaterVideo(it) },
                                onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                onLockInVault = { uriStr -> viewModel.moveVideosToPrivateVault(listOf(uriStr)) },
                                onClearHistory = { viewModel.clearWatchHistory() }
                            )
                        }

                        BottomTab.TOOLKIT -> {
                            ToolkitHubScreen(
                                vaultVideoCount = vaultVideos.size,
                                playlistCount = customPlaylists.size + 3,
                                totalVideosCount = allVideos.size,
                                totalStorageBytes = allVideos.sumOf { it.sizeBytes },
                                onOpenSubScreen = { sub -> viewModel.openSubScreen(sub) },
                                onOpenPlaylistsTab = { viewModel.selectTab(BottomTab.PLAYLISTS) },
                                onOpenExternalFileSAF = {
                                    openDocumentLauncher.launch(arrayOf("video/*"))
                                },
                                onOpenSettingsCategory = { cat ->
                                    viewModel.openSettingsCategory(cat)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. FLOATING MULTI-SELECT BATCH BAR OR RESUME MINI-PLAYER + BOTTOM PILL NAVIGATION BAR
        if (activeSubScreen != LibrarySubScreen.SETTINGS_SUITE) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, OledBlack.copy(alpha = 0.88f), OledBlack)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                AnimatedVisibility(
                    visible = isMultiSelectActive,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    val contextVideos = selectedFolder?.videos ?: allVideos
                    MultiSelectBatchActionBar(
                        selectedCount = selectedVideoUris.size,
                        accentColor = accentColor,
                        onPlaySelected = { viewModel.batchPlaySelected(contextVideos) },
                        onAddToPlaylist = {
                            pendingPlaylistAddUris = selectedVideoUris.toList()
                        },
                        onMoveToVault = { viewModel.batchMoveSelectedToVault() },
                        onMarkWatched = { viewModel.batchMarkSelectedWatched(true) },
                        onSelectAllOrClear = { viewModel.selectAllVideosInList(contextVideos) },
                        onClearSelection = { viewModel.clearMultiSelection() }
                    )
                }

                val miniVideo = currentEngineVideo ?: lastPlayedVideo
                AnimatedVisibility(
                    visible = !isMultiSelectActive &&
                        globalSettings.showFloatingResumeMiniBar &&
                        miniVideo != null,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    if (miniVideo != null) {
                        val livePos = if (currentEngineVideo?.uri == miniVideo.uri) {
                            currentEnginePosMs
                        } else {
                            miniVideo.lastPositionMs
                        }
                        FloatingResumeMiniPlayer(
                            video = miniVideo,
                            positionMs = livePos,
                            isPlaying = isPlaying && currentEngineVideo != null,
                            onClick = { viewModel.reopenActivePlayer() },
                            onPlayPause = {
                                if (currentEngineVideo == null) {
                                    viewModel.openVideoInPlayer(miniVideo, allVideos)
                                } else {
                                    viewModel.playerEngine.togglePlayPause()
                                }
                            },
                            onNext = {
                                if (currentEngineVideo == null) {
                                    viewModel.openVideoInPlayer(miniVideo, allVideos)
                                } else {
                                    viewModel.playerEngine.playNext()
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                BitchordBottomPillBar(
                    activeTab = activeTab,
                    accentColor = accentColor,
                    onSelectTab = { viewModel.selectTab(it) }
                )
            }
        }

        // 4. GLASS TOAST NOTIFICATION ON LIBRARY SCREEN
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(NocturneGlassStrong)
                    .border(1.dp, NocturneCyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = toastMessage ?: "",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
            }
        }

        // 5. LIBRARY DIALOGS
        if (showSortModal) {
            MxViewSortDialog(
                initialViewMode = viewMode,
                initialLayoutMode = layoutMode,
                initialSortField = sortField,
                initialSortOrder = sortOrder,
                onApply = { vm, lm, sf, so ->
                    viewModel.applyViewSortConfig(vm, lm, sf, so)
                },
                onDismiss = { showSortModal = false }
            )
        }

        if (showUrlStreamModal) {
            UrlStreamDialog(
                onPlayStream = { url, title ->
                    viewModel.addAndPlayStreamUrl(url, title)
                },
                onDismiss = { showUrlStreamModal = false }
            )
        }

        if (showGesturesHubModal) {
            ControlsAndGesturesDialog(
                config = gestureConfig,
                onUpdateConfig = { viewModel.updateGestureConfig(it) },
                onDismiss = { showGesturesHubModal = false }
            )
        }

        if (inspectedVideo != null) {
            VideoFileInfoDialog(
                video = inspectedVideo!!,
                onDismiss = { inspectedVideo = null }
            )
        }

        if (pendingPlaylistAddUris != null) {
            val targetUris = pendingPlaylistAddUris!!
            AddVideosToPlaylistDialog(
                videoUrisToAdd = targetUris,
                customPlaylists = customPlaylists,
                onAddToExistingPlaylist = { playlistId ->
                    viewModel.addVideosToPlaylist(playlistId, targetUris)
                    pendingPlaylistAddUris = null
                },
                onCreateNewPlaylistWithVideos = { name, desc ->
                    viewModel.createPlaylist(name, desc, targetUris)
                    pendingPlaylistAddUris = null
                },
                onAddToFavorites = {
                    targetUris.forEach { viewModel.toggleFavoriteVideo(it) }
                    viewModel.clearMultiSelection()
                    pendingPlaylistAddUris = null
                },
                onAddToWatchLater = {
                    targetUris.forEach { viewModel.toggleWatchLaterVideo(it) }
                    viewModel.clearMultiSelection()
                    pendingPlaylistAddUris = null
                },
                onDismiss = { pendingPlaylistAddUris = null }
            )
        }
    }
}

@Composable
private fun MultiSelectBatchActionBar(
    selectedCount: Int,
    accentColor: Color,
    onPlaySelected: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onMoveToVault: () -> Unit,
    onMarkWatched: () -> Unit,
    onSelectAllOrClear: () -> Unit,
    onClearSelection: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF015151E))
            .border(1.dp, accentColor, RoundedCornerShape(22.dp))
            .padding(12.dp)
            .testTag("multi_select_batch_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$selectedCount Selected",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = OledBlack
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Batch Engine",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSelectAllOrClear,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SelectAll,
                        contentDescription = "Select All",
                        tint = NocturneCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear Selection",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            BatchActionChip(
                icon = Icons.Default.PlayArrow,
                label = "Play Selected",
                tint = NocturneEmerald,
                onClick = onPlaySelected,
                testTag = "batch_play_selected"
            )
            BatchActionChip(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                label = "Add to Playlist",
                tint = NocturneCyan,
                onClick = onAddToPlaylist,
                testTag = "batch_add_to_playlist"
            )
            BatchActionChip(
                icon = Icons.Default.Lock,
                label = "Move to Vault",
                tint = NocturneAmber,
                onClick = onMoveToVault,
                testTag = "batch_move_to_vault"
            )
            BatchActionChip(
                icon = Icons.Default.DoneAll,
                label = "Mark Watched",
                tint = accentColor,
                onClick = onMarkWatched,
                testTag = "batch_mark_watched"
            )
        }
    }
}

@Composable
private fun BatchActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.6f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = TextPrimary
        )
    }
}

@Composable
private fun TopLibraryBar(
    title: String,
    showBackArrow: Boolean,
    accentColor: Color,
    onBackClick: () -> Unit,
    onPickVideoClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSortClick: () -> Unit,
    onGesturesHubClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (showBackArrow) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("folder_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Top-right frosted action pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(NocturneCard)
                .border(1.dp, NocturneBorder, CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onPickVideoClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("pick_video_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Pick Video",
                    tint = NocturneCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("top_search_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onSortClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("top_view_sort_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "View & Sort",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onGesturesHubClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("top_gestures_hub_button")
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = "Controls & Gestures Hub",
                    tint = NocturneAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("top_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Global Settings Suite",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onRefreshClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("top_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh Scan",
                    tint = TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    allVideos: List<VideoItem>,
    folders: List<VideoFolder>,
    selectedFolder: VideoFolder?,
    quickFilter: QuickFilter,
    viewMode: ViewMode,
    layoutMode: LayoutMode,
    totalWatchedMinutes: Int,
    totalPlaysCount: Int,
    activeDecoder: DecoderMode,
    lastPlayedVideo: VideoItem?,
    selectedVideoUris: Set<String>,
    selectThumbnailToMultiSelect: Boolean,
    scrollToLastMedia: Boolean,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    accentColor: Color,
    onSelectQuickFilter: (QuickFilter) -> Unit,
    onOpenFolder: (VideoFolder) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>, DecoderMode?) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleWatchLater: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onPickVideo: () -> Unit
) {
    if (selectedFolder != null) {
        VideoCollectionView(
            videos = selectedFolder.videos,
            layoutMode = layoutMode,
            selectedVideoUris = selectedVideoUris,
            selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
            scrollToLastMedia = scrollToLastMedia,
            lastPlayedUri = lastPlayedVideo?.uri?.toString(),
            favoriteUris = favoriteUris,
            watchLaterUris = watchLaterUris,
            onPlayVideo = { v, dec -> onPlayVideo(v, selectedFolder.videos, dec) },
            onToggleSelectVideo = onToggleSelectVideo,
            onInspectVideo = onInspectVideo,
            onToggleWatched = onToggleWatched,
            onToggleFavorite = onToggleFavorite,
            onToggleWatchLater = onToggleWatchLater,
            onAddToPlaylist = onAddToPlaylist,
            onLockInVault = onLockInVault
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            HeroBentoCarousel(
                totalWatchedMinutes = totalWatchedMinutes,
                totalPlaysCount = totalPlaysCount,
                totalVideosIndexed = allVideos.size,
                activeDecoder = activeDecoder,
                lastPlayedVideo = lastPlayedVideo,
                accentColor = accentColor,
                onResumeLastPlayed = { video ->
                    onPlayVideo(video, allVideos, null)
                }
            )
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                QuickFilter.entries.forEach { filter ->
                    val selected = quickFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accentColor else NocturneCard)
                            .border(
                                width = 1.dp,
                                color = if (selected) NocturneCyan else NocturneBorder,
                                shape = CircleShape
                            )
                            .clickable { onSelectQuickFilter(filter) }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .testTag("quick_filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = filter.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = if (selected && accentColor == Color(0xFFFFFFFF)) OledBlack else TextPrimary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneCyan.copy(alpha = 0.6f), CircleShape)
                        .clickable { onPickVideo() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "+ Import Video",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = NocturneCyan
                    )
                }
            }
        }

        when {
            quickFilter == QuickFilter.RECENT_NEW -> {
                val recentList = allVideos.filter { it.isNew }.ifEmpty { allVideos }
                items(recentList, key = { it.uri.toString() }) { video ->
                    val uriStr = video.uri.toString()
                    VideoListItemCard(
                        video = video,
                        isSelected = uriStr in selectedVideoUris,
                        isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                        selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                        isFavorite = uriStr in favoriteUris,
                        isWatchLater = uriStr in watchLaterUris,
                        onPlay = { dec -> onPlayVideo(video, recentList, dec) },
                        onToggleSelect = { onToggleSelectVideo(uriStr) },
                        onInspect = { onInspectVideo(video) },
                        onToggleWatched = { onToggleWatched(video) },
                        onToggleFavorite = { onToggleFavorite(uriStr) },
                        onToggleWatchLater = { onToggleWatchLater(uriStr) },
                        onAddToPlaylist = { onAddToPlaylist(uriStr) },
                        onLockInVault = { onLockInVault(uriStr) }
                    )
                }
            }

            viewMode == ViewMode.FILES || quickFilter == QuickFilter.ALL_VIDEOS -> {
                if (layoutMode == LayoutMode.GRID) {
                    val rows = allVideos.chunked(2)
                    items(rows) { rowPair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            rowPair.forEach { video ->
                                val uriStr = video.uri.toString()
                                Box(modifier = Modifier.weight(1f)) {
                                    VideoGridItemCard(
                                        video = video,
                                        isSelected = uriStr in selectedVideoUris,
                                        isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                                        selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                                        isFavorite = uriStr in favoriteUris,
                                        isWatchLater = uriStr in watchLaterUris,
                                        onPlay = { dec -> onPlayVideo(video, allVideos, dec) },
                                        onToggleSelect = { onToggleSelectVideo(uriStr) },
                                        onInspect = { onInspectVideo(video) },
                                        onToggleWatched = { onToggleWatched(video) },
                                        onToggleFavorite = { onToggleFavorite(uriStr) },
                                        onToggleWatchLater = { onToggleWatchLater(uriStr) },
                                        onAddToPlaylist = { onAddToPlaylist(uriStr) },
                                        onLockInVault = { onLockInVault(uriStr) }
                                    )
                                }
                            }
                            if (rowPair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(allVideos, key = { it.uri.toString() }) { video ->
                        val uriStr = video.uri.toString()
                        VideoListItemCard(
                            video = video,
                            isSelected = uriStr in selectedVideoUris,
                            isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                            selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                            isFavorite = uriStr in favoriteUris,
                            isWatchLater = uriStr in watchLaterUris,
                            onPlay = { dec -> onPlayVideo(video, allVideos, dec) },
                            onToggleSelect = { onToggleSelectVideo(uriStr) },
                            onInspect = { onInspectVideo(video) },
                            onToggleWatched = { onToggleWatched(video) },
                            onToggleFavorite = { onToggleFavorite(uriStr) },
                            onToggleWatchLater = { onToggleWatchLater(uriStr) },
                            onAddToPlaylist = { onAddToPlaylist(uriStr) },
                            onLockInVault = { onLockInVault(uriStr) }
                        )
                    }
                }
            }

            else -> {
                if (layoutMode == LayoutMode.GRID) {
                    val folderRows = folders.chunked(2)
                    items(folderRows) { rowPair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            rowPair.forEach { folder ->
                                Box(modifier = Modifier.weight(1f)) {
                                    FolderGridItemCard(
                                        folder = folder,
                                        accentColor = accentColor,
                                        onClick = { onOpenFolder(folder) }
                                    )
                                }
                            }
                            if (rowPair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(folders, key = { it.bucketId }) { folder ->
                        FolderListItemCard(
                            folder = folder,
                            accentColor = accentColor,
                            onClick = { onOpenFolder(folder) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBentoCarousel(
    totalWatchedMinutes: Int,
    totalPlaysCount: Int,
    totalVideosIndexed: Int,
    activeDecoder: DecoderMode,
    lastPlayedVideo: VideoItem?,
    accentColor: Color,
    onResumeLastPlayed: (VideoItem) -> Unit
) {
    val pageCount = if (lastPlayedVideo != null) 2 else 1
    val pagerState = rememberPagerState(pageCount = { pageCount })

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            if (page == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(174.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF18181F), Color(0xFF0E0E12))
                            )
                        )
                        .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                        .testTag("bento_experience_card")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_wave_bg_1794580235093),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.42f,
                        modifier = Modifier.fillMaxSize()
                    )

                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.your_viewing_experience),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = NocturneCyan
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.28f))
                                    .border(1.dp, accentColor, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${activeDecoder.badge} ENGINE",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = TextPrimary
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = "$totalWatchedMinutes",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 40.sp,
                                    color = TextPrimary
                                )
                                Text(
                                    text = stringResource(R.string.minutes_watched),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                StatMiniColumn(value = "$totalPlaysCount", label = "PLAYS")
                                StatMiniColumn(value = "$totalVideosIndexed", label = "VIDEOS")
                            }
                        }
                    }
                }
            } else if (lastPlayedVideo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(174.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                        .clickable { onResumeLastPlayed(lastPlayedVideo) }
                        .padding(16.dp)
                        .testTag("bento_continue_watching_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.continue_watching),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = NocturneAmber
                            )
                            Text(
                                text = lastPlayedVideo.bucketName,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            VideoAsyncThumbnail(
                                video = lastPlayedVideo,
                                modifier = Modifier
                                    .width(108.dp)
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lastPlayedVideo.title,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accentColor)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Resume at ${formatDuration(lastPlayedVideo.lastPositionMs)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (accentColor == Color(0xFFFFFFFF)) OledBlack else TextPrimary
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(lastPlayedVideo.progressFraction.coerceAtLeast(0.08f))
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(listOf(NocturneAmber, accentColor)))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = TextPrimary
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextSecondary
        )
    }
}

@Composable
private fun FoldersTabContent(
    folders: List<VideoFolder>,
    allVideos: List<VideoItem>,
    selectedFolder: VideoFolder?,
    viewMode: ViewMode,
    layoutMode: LayoutMode,
    selectedVideoUris: Set<String>,
    selectThumbnailToMultiSelect: Boolean,
    scrollToLastMedia: Boolean,
    lastPlayedVideo: VideoItem?,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    onOpenFolder: (VideoFolder) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>, DecoderMode?) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleWatchLater: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit
) {
    val accentColor = LocalNocturneAccent.current

    if (selectedFolder != null) {
        VideoCollectionView(
            videos = selectedFolder.videos,
            layoutMode = layoutMode,
            selectedVideoUris = selectedVideoUris,
            selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
            scrollToLastMedia = scrollToLastMedia,
            lastPlayedUri = lastPlayedVideo?.uri?.toString(),
            favoriteUris = favoriteUris,
            watchLaterUris = watchLaterUris,
            onPlayVideo = { v, dec -> onPlayVideo(v, selectedFolder.videos, dec) },
            onToggleSelectVideo = onToggleSelectVideo,
            onInspectVideo = onInspectVideo,
            onToggleWatched = onToggleWatched,
            onToggleFavorite = onToggleFavorite,
            onToggleWatchLater = onToggleWatchLater,
            onAddToPlaylist = onAddToPlaylist,
            onLockInVault = onLockInVault
        )
    } else if (viewMode == ViewMode.FILES) {
        VideoCollectionView(
            videos = allVideos,
            layoutMode = layoutMode,
            selectedVideoUris = selectedVideoUris,
            selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
            scrollToLastMedia = scrollToLastMedia,
            lastPlayedUri = lastPlayedVideo?.uri?.toString(),
            favoriteUris = favoriteUris,
            watchLaterUris = watchLaterUris,
            onPlayVideo = { v, dec -> onPlayVideo(v, allVideos, dec) },
            onToggleSelectVideo = onToggleSelectVideo,
            onInspectVideo = onInspectVideo,
            onToggleWatched = onToggleWatched,
            onToggleFavorite = onToggleFavorite,
            onToggleWatchLater = onToggleWatchLater,
            onAddToPlaylist = onAddToPlaylist,
            onLockInVault = onLockInVault
        )
    } else {
        if (layoutMode == LayoutMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(folders, key = { it.bucketId }) { folder ->
                    FolderGridItemCard(
                        folder = folder,
                        accentColor = accentColor,
                        onClick = { onOpenFolder(folder) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(folders, key = { it.bucketId }) { folder ->
                    FolderListItemCard(
                        folder = folder,
                        accentColor = accentColor,
                        onClick = { onOpenFolder(folder) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    videos: List<VideoItem>,
    selectedVideoUris: Set<String>,
    selectThumbnailToMultiSelect: Boolean,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    onPlayVideo: (VideoItem, List<VideoItem>, DecoderMode?) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleWatchLater: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (videos.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${videos.size} RECENTLY PLAYED",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = TextMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NocturneCard)
                        .border(1.dp, NocturneBorder, CircleShape)
                        .clickable { onClearHistory() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear History",
                        tint = NocturneCoral,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Clear History",
                        fontSize = 12.sp,
                        color = NocturneCoral,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (videos.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No playback history yet",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(videos, key = { it.uri.toString() }) { video ->
                    val uriStr = video.uri.toString()
                    VideoListItemCard(
                        video = video,
                        isSelected = uriStr in selectedVideoUris,
                        isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                        selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                        isFavorite = uriStr in favoriteUris,
                        isWatchLater = uriStr in watchLaterUris,
                        onPlay = { dec -> onPlayVideo(video, videos, dec) },
                        onToggleSelect = { onToggleSelectVideo(uriStr) },
                        onInspect = { onInspectVideo(video) },
                        onToggleWatched = { onToggleWatched(video) },
                        onToggleFavorite = { onToggleFavorite(uriStr) },
                        onToggleWatchLater = { onToggleWatchLater(uriStr) },
                        onAddToPlaylist = { onAddToPlaylist(uriStr) },
                        onLockInVault = { onLockInVault(uriStr) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTabContent(
    allVideos: List<VideoItem>,
    query: String,
    resFilter: String?,
    selectedVideoUris: Set<String>,
    selectThumbnailToMultiSelect: Boolean,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    onQueryChange: (String) -> Unit,
    onResFilterToggle: (String) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>, DecoderMode?) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleWatchLater: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit
) {
    val accentColor = LocalNocturneAccent.current
    val resChips = listOf("4K UHD", "2K QHD", "1080p", "60fps+")
    val filtered = remember(allVideos, query, resFilter) {
        allVideos.filter { video ->
            val matchesQuery = query.isBlank() ||
                video.title.contains(query, ignoreCase = true) ||
                video.bucketName.contains(query, ignoreCase = true)
            val matchesRes = when (resFilter) {
                "4K UHD" -> video.resolutionBadge == "4K UHD"
                "2K QHD" -> video.resolutionBadge == "2K QHD"
                "1080p" -> video.resolutionBadge == "1080p"
                "60fps+" -> video.frameRate >= 60f
                else -> true
            }
            matchesQuery && matchesRes
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search videos, folders, codecs...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NocturneCyan) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = NocturneBorder,
                focusedContainerColor = NocturneCard,
                unfocusedContainerColor = NocturneCard,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("search_input_field")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            resChips.forEach { chip ->
                val active = resFilter == chip
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) accentColor else NocturneCard)
                        .border(1.dp, if (active) NocturneCyan else NocturneBorder, CircleShape)
                        .clickable { onResFilterToggle(chip) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = chip,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = if (active && accentColor == Color(0xFFFFFFFF)) OledBlack else TextPrimary
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.uri.toString() }) { video ->
                val uriStr = video.uri.toString()
                VideoListItemCard(
                    video = video,
                    isSelected = uriStr in selectedVideoUris,
                    isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                    selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                    isFavorite = uriStr in favoriteUris,
                    isWatchLater = uriStr in watchLaterUris,
                    onPlay = { dec -> onPlayVideo(video, filtered, dec) },
                    onToggleSelect = { onToggleSelectVideo(uriStr) },
                    onInspect = { onInspectVideo(video) },
                    onToggleWatched = { onToggleWatched(video) },
                    onToggleFavorite = { onToggleFavorite(uriStr) },
                    onToggleWatchLater = { onToggleWatchLater(uriStr) },
                    onAddToPlaylist = { onAddToPlaylist(uriStr) },
                    onLockInVault = { onLockInVault(uriStr) }
                )
            }
        }
    }
}

@Composable
private fun VideoCollectionView(
    videos: List<VideoItem>,
    layoutMode: LayoutMode,
    selectedVideoUris: Set<String>,
    selectThumbnailToMultiSelect: Boolean,
    scrollToLastMedia: Boolean,
    lastPlayedUri: String?,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    onPlayVideo: (VideoItem, DecoderMode?) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleWatchLater: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToLastMedia, lastPlayedUri, videos.size) {
        if (scrollToLastMedia && lastPlayedUri != null) {
            val idx = videos.indexOfFirst { it.uri.toString() == lastPlayedUri }
            if (idx > 0) {
                listState.scrollToItem(idx)
            }
        }
    }

    if (layoutMode == LayoutMode.GRID) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.uri.toString() }) { video ->
                val uriStr = video.uri.toString()
                VideoGridItemCard(
                    video = video,
                    isSelected = uriStr in selectedVideoUris,
                    isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                    selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                    isFavorite = uriStr in favoriteUris,
                    isWatchLater = uriStr in watchLaterUris,
                    onPlay = { dec -> onPlayVideo(video, dec) },
                    onToggleSelect = { onToggleSelectVideo(uriStr) },
                    onInspect = { onInspectVideo(video) },
                    onToggleWatched = { onToggleWatched(video) },
                    onToggleFavorite = { onToggleFavorite(uriStr) },
                    onToggleWatchLater = { onToggleWatchLater(uriStr) },
                    onAddToPlaylist = { onAddToPlaylist(uriStr) },
                    onLockInVault = { onLockInVault(uriStr) }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.uri.toString() }) { video ->
                val uriStr = video.uri.toString()
                VideoListItemCard(
                    video = video,
                    isSelected = uriStr in selectedVideoUris,
                    isMultiSelectMode = selectedVideoUris.isNotEmpty(),
                    selectThumbnailToMultiSelect = selectThumbnailToMultiSelect,
                    isFavorite = uriStr in favoriteUris,
                    isWatchLater = uriStr in watchLaterUris,
                    onPlay = { dec -> onPlayVideo(video, dec) },
                    onToggleSelect = { onToggleSelectVideo(uriStr) },
                    onInspect = { onInspectVideo(video) },
                    onToggleWatched = { onToggleWatched(video) },
                    onToggleFavorite = { onToggleFavorite(uriStr) },
                    onToggleWatchLater = { onToggleWatchLater(uriStr) },
                    onAddToPlaylist = { onAddToPlaylist(uriStr) },
                    onLockInVault = { onLockInVault(uriStr) }
                )
            }
        }
    }
}

@Composable
private fun FolderListItemCard(
    folder: VideoFolder,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NocturneCard)
            .border(
                width = 1.dp,
                color = if (folder.containsLastPlayed) accentColor.copy(alpha = 0.7f) else NocturneBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("folder_item_${folder.bucketId}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (folder.containsLastPlayed) accentColor.copy(alpha = 0.22f)
                    else NocturneCardElevated
                )
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = folder.name,
                tint = if (folder.containsLastPlayed) NocturneCyan else accentColor,
                modifier = Modifier.size(28.dp)
            )
            if (folder.hasNewVideos) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(NocturneCoral)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${folder.newVideoCount}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = OledBlack
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = folder.name,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimary
                )
                if (folder.hasNewVideos) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(NocturneCoral.copy(alpha = 0.2f))
                            .border(1.dp, NocturneCoral.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "NEW",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = NocturneCoral
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${folder.videoCount} videos • ${formatFileSize(folder.totalSizeBytes)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }

        if (folder.containsLastPlayed) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "ACTIVE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = NocturneCyan
                )
            }
        }
    }
}

@Composable
private fun FolderGridItemCard(
    folder: VideoFolder,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(NocturneCard)
            .border(
                width = 1.dp,
                color = if (folder.containsLastPlayed) accentColor else NocturneBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NocturneCardElevated)
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = folder.name,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            if (folder.hasNewVideos) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(NocturneCoral)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "NEW ${folder.newVideoCount}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = OledBlack
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = folder.name,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${folder.videoCount} videos • ${formatFileSize(folder.totalSizeBytes)}",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoListItemCard(
    video: VideoItem,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    selectThumbnailToMultiSelect: Boolean,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onPlay: (DecoderMode?) -> Unit,
    onToggleSelect: () -> Unit,
    onInspect: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onLockInVault: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accentColor = LocalNocturneAccent.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) accentColor.copy(alpha = 0.16f) else NocturneCard)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accentColor else NocturneBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(
                onClick = {
                    if (isMultiSelectMode) {
                        onToggleSelect()
                    } else {
                        onPlay(null)
                    }
                },
                onLongClick = { onToggleSelect() }
            )
            .padding(10.dp)
            .testTag("video_list_item_${video.id}")
    ) {
        if (isMultiSelectMode) {
            IconButton(
                onClick = onToggleSelect,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "Select Video",
                    tint = if (isSelected) accentColor else TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Box(
            modifier = Modifier
                .width(124.dp)
                .height(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NocturneCardElevated)
                .clickable(enabled = selectThumbnailToMultiSelect) {
                    onToggleSelect()
                }
        ) {
            VideoAsyncThumbnail(
                video = video,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(OledBlack.copy(alpha = 0.78f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = video.resolutionBadge,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = NocturneCyan
                )
            }

            if (isFavorite) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Favorite",
                    tint = NocturneAmber,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(14.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(OledBlack.copy(alpha = 0.82f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = formatDuration(video.durationMs),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = TextPrimary
                )
            }

            if (video.progressFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(video.progressFraction)
                            .background(accentColor)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (video.isNew) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(NocturneCoral)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "NEW",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = OledBlack
                        )
                    }
                }
                Text(
                    text = video.title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${video.bucketName} • ${formatFileSize(video.sizeBytes)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
                if (video.watchStatus == WatchStatus.WATCHED) {
                    Text(
                        text = "• Watched",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = NocturneEmerald
                    )
                }
            }
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("video_more_menu_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Video Options",
                    tint = TextSecondary
                )
            }
            VideoContextDropdown(
                expanded = menuExpanded,
                video = video,
                isFavorite = isFavorite,
                isWatchLater = isWatchLater,
                onDismiss = { menuExpanded = false },
                onPlayWithDecoder = { dec -> onPlay(dec) },
                onToggleSelect = onToggleSelect,
                onToggleFavorite = onToggleFavorite,
                onToggleWatchLater = onToggleWatchLater,
                onAddToPlaylist = onAddToPlaylist,
                onLockInVault = onLockInVault,
                onInspect = onInspect,
                onToggleWatched = onToggleWatched
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoGridItemCard(
    video: VideoItem,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    selectThumbnailToMultiSelect: Boolean,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onPlay: (DecoderMode?) -> Unit,
    onToggleSelect: () -> Unit,
    onInspect: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onLockInVault: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accentColor = LocalNocturneAccent.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) accentColor.copy(alpha = 0.16f) else NocturneCard)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accentColor else NocturneBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(
                onClick = {
                    if (isMultiSelectMode) {
                        onToggleSelect()
                    } else {
                        onPlay(null)
                    }
                },
                onLongClick = { onToggleSelect() }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(NocturneCardElevated)
                .clickable(enabled = selectThumbnailToMultiSelect) {
                    onToggleSelect()
                }
        ) {
            VideoAsyncThumbnail(
                video = video,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(OledBlack.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = video.resolutionBadge,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = NocturneCyan
                )
            }
            if (isMultiSelectMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (isSelected) accentColor else TextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(OledBlack.copy(alpha = 0.82f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = formatDuration(video.durationMs),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = TextPrimary
                )
            }
            if (video.progressFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(video.progressFraction)
                            .background(accentColor)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${video.frameRate.roundToInt()}fps • ${formatFileSize(video.sizeBytes)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                VideoContextDropdown(
                    expanded = menuExpanded,
                    video = video,
                    isFavorite = isFavorite,
                    isWatchLater = isWatchLater,
                    onDismiss = { menuExpanded = false },
                    onPlayWithDecoder = { dec -> onPlay(dec) },
                    onToggleSelect = onToggleSelect,
                    onToggleFavorite = onToggleFavorite,
                    onToggleWatchLater = onToggleWatchLater,
                    onAddToPlaylist = onAddToPlaylist,
                    onLockInVault = onLockInVault,
                    onInspect = onInspect,
                    onToggleWatched = onToggleWatched
                )
            }
        }
    }
}

@Composable
private fun VideoContextDropdown(
    expanded: Boolean,
    video: VideoItem,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    onDismiss: () -> Unit,
    onPlayWithDecoder: (DecoderMode) -> Unit,
    onToggleSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onLockInVault: () -> Unit,
    onInspect: () -> Unit,
    onToggleWatched: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(NocturneCardElevated)
    ) {
        DropdownMenuItem(
            text = { Text("Play with HW+ (Default)", color = TextPrimary) },
            onClick = {
                onDismiss()
                onPlayWithDecoder(DecoderMode.HW_PLUS)
            }
        )
        DropdownMenuItem(
            text = { Text("Play with HW", color = TextPrimary) },
            onClick = {
                onDismiss()
                onPlayWithDecoder(DecoderMode.HW)
            }
        )
        DropdownMenuItem(
            text = { Text("Play with SW", color = TextPrimary) },
            onClick = {
                onDismiss()
                onPlayWithDecoder(DecoderMode.SW)
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (isFavorite) "Remove from Favorites ⭐" else "Add to Favorites ⭐",
                    color = NocturneAmber
                )
            },
            onClick = {
                onDismiss()
                onToggleFavorite()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (isWatchLater) "Remove from Watch Later 🕒" else "Add to Watch Later 🕒",
                    color = NocturneCyan
                )
            },
            onClick = {
                onDismiss()
                onToggleWatchLater()
            }
        )
        DropdownMenuItem(
            text = { Text("Add to Playlist...", color = NocturneCyan) },
            onClick = {
                onDismiss()
                onAddToPlaylist()
            }
        )
        DropdownMenuItem(
            text = { Text("Lock in Private Vault", color = NocturneAmber) },
            onClick = {
                onDismiss()
                onLockInVault()
            }
        )
        DropdownMenuItem(
            text = { Text("Multi-Select Batch", color = TextPrimary) },
            onClick = {
                onDismiss()
                onToggleSelect()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (video.watchStatus == WatchStatus.WATCHED) "Mark Unwatched" else "Mark Watched",
                    color = NocturneEmerald
                )
            },
            onClick = {
                onDismiss()
                onToggleWatched()
            }
        )
        DropdownMenuItem(
            text = { Text("File Info", color = TextSecondary) },
            onClick = {
                onDismiss()
                onInspect()
            }
        )
    }
}

@Composable
private fun VideoAsyncThumbnail(
    video: VideoItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(video.uri) {
        mutableStateOf<Bitmap?>(VideoThumbnailCache.getCached(video.uri.toString()))
    }

    LaunchedEffect(video.uri) {
        if (bitmap == null) {
            bitmap = VideoThumbnailCache.loadThumbnail(context, video)
        }
    }

    Box(modifier = modifier) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun FloatingResumeMiniPlayer(
    video: VideoItem,
    positionMs: Long,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF16161C))
            .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("floating_resume_mini_player")
    ) {
        VideoAsyncThumbnail(
            video = video,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Resume • ${formatDuration(positionMs)} / ${formatDuration(video.durationMs)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = NocturneCyan
            )
        }

        IconButton(
            onClick = onPlayPause,
            modifier = Modifier
                .size(40.dp)
                .testTag("mini_player_play_pause")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Resume",
                tint = TextPrimary
            )
        }

        IconButton(
            onClick = onNext,
            modifier = Modifier
                .size(40.dp)
                .testTag("mini_player_next")
        ) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Skip Next",
                tint = TextSecondary
            )
        }
    }
}

@Composable
private fun BitchordBottomPillBar(
    activeTab: BottomTab,
    accentColor: Color,
    onSelectTab: (BottomTab) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(CircleShape)
            .background(NocturneGlassStrong)
            .border(1.dp, NocturneBorderHighlight, CircleShape)
            .padding(horizontal = 6.dp)
            .testTag("bottom_pill_nav_bar")
    ) {
        BottomTab.entries.forEach { tab ->
            val selected = activeTab == tab
            val icon = when (tab) {
                BottomTab.HOME -> Icons.Default.Home
                BottomTab.FOLDERS -> Icons.Default.Folder
                BottomTab.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
                BottomTab.HISTORY -> Icons.Default.History
                BottomTab.TOOLKIT -> Icons.Default.Build
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) accentColor.copy(alpha = 0.28f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("bottom_tab_${tab.name.lowercase()}")
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (selected) NocturneCyan else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                if (selected) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = tab.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}
