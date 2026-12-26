package com.example.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.locale.OnyxLocaleManager
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoItem
import com.example.model.VideoPlaylist
import com.example.model.WatchStatus
import com.example.model.formatDuration
import com.example.model.withUniqueLazyKeys
import com.example.ui.components.OnyxAutoSizeText
import com.example.ui.components.OnyxMotion
import com.example.ui.components.OnyxOverlayTransition
import com.example.ui.components.OnyxSwipeAction
import com.example.ui.components.OnyxSwipeActionRow
import com.example.ui.components.OnyxSwipeActionTone
import com.example.ui.components.rememberOnyxReducedMotion
import com.example.ui.theme.AureoleKeepsakeNotebookDoodle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.onyxGlassSurface
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.OnyxHairlineDivider
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
private enum class OnyxLibraryTab(@StringRes val labelRes: Int) {
    FAVORITES(R.string.tab_favorites),
    PLAYLISTS(R.string.tab_playlists)
}

@Immutable
private data class ResolvedLibraryPlaylist(
    val playlist: VideoPlaylist,
    val videos: List<VideoItem>,
    val totalDurationMs: Long
)

/**
 * Unified 2-tab Library Hub (`Favorites` and `Playlists`) styled strictly to Onyx's active theme
 * (`Light` / `Dark` / `AMOLED` / active glass surface), with nested 1:1 Predictive Back
 * (`OnyxOverlayTransition`) for Playlist Detail.
 */
@Composable
fun OnyxLibraryScreen(
    allVideos: List<VideoItem>,
    favoriteVideoUris: Set<String>,
    customPlaylists: List<VideoPlaylist>,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem? = null,
    onBackClick: () -> Unit,
    onPlaylistDetailOpenChanged: (Boolean) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onPlayQueue: (List<VideoItem>, Boolean) -> Unit,
    onSetFavorite: (String, Boolean, Int?) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddVideosToPlaylist: (String, Collection<String>) -> Unit,
    onRemoveVideoFromPlaylist: (String, String) -> Unit,
    onRestoreVideoToPlaylist: (String, String, Int) -> Unit,
    onShowUndoSnackbar: (String, () -> Unit) -> Unit,
    onShowInfoSnackbar: (String) -> Unit,
    isBlockedByOverlay: () -> Boolean = { false },
    playlistLastPlayedMap: Map<String, String> = emptyMap(),
    onPlayPlaylistVideo: ((String, VideoItem, List<VideoItem>) -> Unit)? = null,
    onPlayPlaylistQueue: ((String, List<VideoItem>, Boolean) -> Unit)? = null,
    playlistResumeFabOverlay: (@Composable androidx.compose.foundation.layout.BoxScope.(String, List<VideoItem>) -> Unit)? = null
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    val dockBottomClearance = LocalOnyxDockBottomClearance.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { OnyxLibraryTab.entries.size })
    val pagerScope = rememberCoroutineScope()
    val targetPage by remember(pagerState) {
        derivedStateOf { pagerState.targetPage }
    }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<VideoPlaylist?>(null) }
    var playlistToDelete by remember { mutableStateOf<VideoPlaylist?>(null) }

    // Map all currently existing device videos by URI string (skips any deleted files automatically)
    val videoByUri = remember(allVideos) {
        allVideos.associateBy { it.uri.toString() }
    }

    // Preserve exact user ordering of Favorites while skipping videos deleted from device
    val favoriteVideos = remember(favoriteVideoUris, videoByUri) {
        favoriteVideoUris.mapNotNull { uriStr -> videoByUri[uriStr] }
    }

    // Resolve each playlist's existing device videos and total duration
    val resolvedPlaylists = remember(customPlaylists, videoByUri) {
        customPlaylists.map { pl ->
            val resolved = pl.videoUris.mapNotNull { uriStr -> videoByUri[uriStr] }
            ResolvedLibraryPlaylist(
                playlist = pl,
                videos = resolved,
                totalDurationMs = resolved.sumOf { it.durationMs.coerceAtLeast(0L) }
            )
        }
    }

    val activeDetailPlaylist = remember(selectedPlaylistId, resolvedPlaylists) {
        selectedPlaylistId?.let { id -> resolvedPlaylists.firstOrNull { it.playlist.id == id } }
    }

    // Clear stale detail selection if the open playlist was deleted
    LaunchedEffect(selectedPlaylistId, activeDetailPlaylist) {
        if (selectedPlaylistId != null && activeDetailPlaylist == null) {
            selectedPlaylistId = null
        }
    }

    LaunchedEffect(activeDetailPlaylist != null) {
        onPlaylistDetailOpenChanged(activeDetailPlaylist != null)
    }

    OnyxOverlayTransition(
        targetOverlay = activeDetailPlaylist,
        onDismiss = { selectedPlaylistId = null },
        overlayKey = { it.playlist.id },
        isBlockedByOverlay = isBlockedByOverlay,
        modifier = Modifier
            .fillMaxSize()
            .background(onyxTheme.canvasBackgroundBrush)
            .testTag("onyx_library_screen"),
        backgroundContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(onyxTheme.canvasBackgroundBrush)
                    .statusBarsPadding()
            ) {
                OnyxLibraryHubTopBar(
                    pagerState = pagerState,
                    onBackClick = onBackClick,
                    onCreatePlaylistClick = { showCreatePlaylistDialog = true }
                )

                OnyxLibrarySegmentedSwitcher(
                    pagerState = pagerState,
                    targetPage = targetPage,
                    favoritesCount = favoriteVideos.size,
                    playlistsCount = resolvedPlaylists.size,
                    onSelectPage = { pageIndex ->
                        pagerScope.launch {
                            pagerState.animateScrollToPage(
                                page = pageIndex,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 420f
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("onyx_library_pager")
                ) { page ->
                    when (page) {
                        0 -> {
                            OnyxLibraryFavoritesTab(
                                favoriteVideos = favoriteVideos,
                                favoriteVideoUris = favoriteVideoUris,
                                globalSettings = globalSettings,
                                lastPlayedVideo = lastPlayedVideo,
                                bottomClearance = dockBottomClearance + 24.dp,
                                onPlayVideo = { video -> onPlayVideo(video, favoriteVideos) },
                                onPlayAll = { onPlayQueue(favoriteVideos, false) },
                                onShuffle = { onPlayQueue(favoriteVideos, true) },
                                onRemoveFavorite = { video, index ->
                                    val uriStr = video.uri.toString()
                                    onSetFavorite(uriStr, false, null)
                                    onShowUndoSnackbar(
                                        OnyxLocaleManager.getLocalizedContext(context)
                                            .getString(R.string.toast_removed_favorites)
                                    ) {
                                        onSetFavorite(uriStr, true, index)
                                    }
                                },
                                onAddToPlaylist = onAddToPlaylist,
                                onLockInVault = onLockInVault,
                                onToggleWatched = onToggleWatched,
                                onRenameVideo = onRenameVideo,
                                onDeleteVideo = onDeleteVideo,
                                onInspectVideo = onInspectVideo
                            )
                        }

                        else -> {
                            OnyxLibraryPlaylistsTab(
                                playlists = resolvedPlaylists,
                                bottomClearance = dockBottomClearance + 24.dp,
                                onOpenPlaylist = { resolved -> selectedPlaylistId = resolved.playlist.id },
                                onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                onPlayAll = { resolved ->
                                    if (resolved.videos.isNotEmpty()) {
                                        onPlayQueue(resolved.videos, false)
                                    } else {
                                        onShowInfoSnackbar(
                                            OnyxLocaleManager.getLocalizedContext(context)
                                                .getString(R.string.playlist_is_empty_message)
                                        )
                                    }
                                },
                                onShuffle = { resolved ->
                                    if (resolved.videos.isNotEmpty()) {
                                        onPlayQueue(resolved.videos, true)
                                    } else {
                                        onShowInfoSnackbar(
                                            OnyxLocaleManager.getLocalizedContext(context)
                                                .getString(R.string.playlist_is_empty_message)
                                        )
                                    }
                                },
                                onRenamePlaylist = { playlistToRename = it },
                                onDeletePlaylist = { playlistToDelete = it }
                            )
                        }
                    }
                }
            }
        },
        overlayContent = { resolved ->
            OnyxPlaylistDetailOverlay(
                resolvedPlaylist = resolved,
                allVideos = allVideos,
                favoriteVideoUris = favoriteVideoUris,
                globalSettings = globalSettings,
                lastPlayedVideo = lastPlayedVideo,
                bottomClearance = dockBottomClearance + 24.dp,
                onBackClick = { selectedPlaylistId = null },
                onPlayVideo = { video ->
                    if (onPlayPlaylistVideo != null) {
                        onPlayPlaylistVideo(resolved.playlist.id, video, resolved.videos)
                    } else {
                        onPlayVideo(video, resolved.videos)
                    }
                },
                onPlayAll = {
                    if (onPlayPlaylistQueue != null) {
                        onPlayPlaylistQueue(resolved.playlist.id, resolved.videos, false)
                    } else {
                        onPlayQueue(resolved.videos, false)
                    }
                },
                onShuffle = {
                    if (onPlayPlaylistQueue != null) {
                        onPlayPlaylistQueue(resolved.playlist.id, resolved.videos, true)
                    } else {
                        onPlayQueue(resolved.videos, true)
                    }
                },
                resumeFabOverlay = playlistResumeFabOverlay,
                onToggleFavorite = { uriStr ->
                    val wasFav = uriStr in favoriteVideoUris
                    onSetFavorite(uriStr, !wasFav, null)
                    onShowInfoSnackbar(
                        OnyxLocaleManager.getLocalizedContext(context).getString(
                            if (!wasFav) {
                                if (globalSettings.appUiTheme == com.example.model.AppUiTheme.AUREOLE) {
                                    R.string.theme_aureole_toast_favorite
                                } else {
                                    R.string.toast_added_favorites
                                }
                            } else {
                                R.string.toast_removed_favorites
                            }
                        )
                    )
                },
                onAddToOtherPlaylist = onAddToPlaylist,
                onAddVideosToThisPlaylist = { uris ->
                    if (uris.isNotEmpty()) {
                        onAddVideosToPlaylist(resolved.playlist.id, uris)
                        val localizedCtx = OnyxLocaleManager.getLocalizedContext(context)
                        val countLabel = localizedCtx.resources.getQuantityString(R.plurals.video_count, uris.size, uris.size)
                        onShowInfoSnackbar(
                            localizedCtx.getString(R.string.playlist_snackbar_added_count_to, countLabel, resolved.playlist.name)
                        )
                    }
                },
                onRemoveVideoFromThisPlaylist = { video, index ->
                    val uriStr = video.uri.toString()
                    onRemoveVideoFromPlaylist(resolved.playlist.id, uriStr)
                    onShowUndoSnackbar(
                        OnyxLocaleManager.getLocalizedContext(context)
                            .getString(R.string.playlist_snackbar_removed_from, resolved.playlist.name)
                    ) {
                        onRestoreVideoToPlaylist(resolved.playlist.id, uriStr, index)
                    }
                },
                onLockInVault = onLockInVault,
                onToggleWatched = onToggleWatched,
                onRenameVideo = onRenameVideo,
                onDeleteVideo = onDeleteVideo,
                onInspectVideo = onInspectVideo,
                onRenamePlaylist = { playlistToRename = resolved.playlist },
                onDeletePlaylist = { playlistToDelete = resolved.playlist }
            )
        }
    )

    if (showCreatePlaylistDialog) {
        OnyxPlaylistNameDialog(
            title = stringResource(R.string.action_new_playlist),
            initialName = "",
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreatePlaylistDialog = false
                onShowInfoSnackbar(
                    OnyxLocaleManager.getLocalizedContext(context)
                        .getString(R.string.playlist_snackbar_created, name)
                )
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    val renaming = playlistToRename
    if (renaming != null) {
        OnyxPlaylistNameDialog(
            title = stringResource(R.string.playlist_rename_title),
            initialName = renaming.name,
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { newName ->
                onRenamePlaylist(renaming.id, newName)
                playlistToRename = null
                onShowInfoSnackbar(
                    OnyxLocaleManager.getLocalizedContext(context)
                        .getString(R.string.playlist_snackbar_renamed, newName)
                )
            },
            onDismiss = { playlistToRename = null }
        )
    }

    val deleting = playlistToDelete
    if (deleting != null) {
        OnyxDeletePlaylistConfirmDialog(
            playlistName = deleting.name,
            onConfirmDelete = {
                val idToDelete = deleting.id
                val deletedName = deleting.name
                playlistToDelete = null
                if (selectedPlaylistId == idToDelete) {
                    selectedPlaylistId = null
                }
                onDeletePlaylist(idToDelete)
                onShowInfoSnackbar(
                    OnyxLocaleManager.getLocalizedContext(context)
                        .getString(R.string.playlist_snackbar_deleted, deletedName)
                )
            },
            onDismiss = { playlistToDelete = null }
        )
    }
}

@Composable
private fun OnyxLibraryHubTopBar(
    pagerState: PagerState,
    onBackClick: () -> Unit,
    onCreatePlaylistClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(38.dp)
                    .then(
                        if (onyxTheme.isPureGlassActive) {
                            Modifier.onyxGlassSurface(
                                shape = CircleShape,
                                theme = onyxTheme,
                                useLiveBackdropBlur = true,
                                isElevated = true
                            )
                        } else {
                            Modifier
                                .clip(CircleShape)
                                .background(onyxTheme.glassElevatedColor)
                                .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                        }
                    )
                    .testTag("onyx_library_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.screen_title_library),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("onyx_library_title")
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(38.dp)
        ) {
            OnyxLibraryCreatePlaylistButton(
                pagerState = pagerState,
                onCreatePlaylistClick = onCreatePlaylistClick
            )
        }
    }
}

@Composable
private fun OnyxLibraryCreatePlaylistButton(
    pagerState: PagerState,
    onCreatePlaylistClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val progress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
    val eased = FastOutSlowInEasing.transform(progress)
    if (eased <= 0.01f) return

    val fillColor = onyxTheme.glassElevatedColor.copy(alpha = onyxTheme.glassElevatedColor.alpha * eased)
    val borderColor = onyxTheme.dockBorderColor.copy(alpha = onyxTheme.dockBorderColor.alpha * eased)
    val iconTint = TextPrimary.copy(alpha = TextPrimary.alpha * eased)

    IconButton(
        onClick = {
            if (progress > 0.6f) {
                onCreatePlaylistClick()
            }
        },
        enabled = progress > 0.6f,
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                translationX = (1f - eased) * 8.dp.toPx()
            }
            .then(
                if (onyxTheme.isPureGlassActive && eased > 0.6f) {
                    Modifier.onyxGlassSurface(
                        shape = CircleShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = true,
                        isElevated = true
                    )
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(fillColor)
                        .border(onyxTheme.dockBorderWidth, borderColor, CircleShape)
                }
            )
            .testTag("onyx_library_create_playlist_button")
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = stringResource(R.string.action_new_playlist),
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun OnyxLibrarySegmentedSwitcher(
    pagerState: PagerState,
    targetPage: Int,
    favoritesCount: Int,
    playlistsCount: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val outerShape = RoundedCornerShape(999.dp)
    val activePillFill = if (onyxTheme.appThemePalette.isWireframe) {
        onyxTheme.accentColor
    } else {
        onyxTheme.activeTabPillColor
    }
    val activePillBorder = if (onyxTheme.activeTabPillBorderColor != Color.Transparent) {
        onyxTheme.activeTabPillBorderColor
    } else {
        onyxTheme.glassBorderColor
    }

    Box(
        modifier = modifier
            .then(
                if (onyxTheme.isPureGlassActive) {
                    Modifier.onyxGlassSurface(
                        shape = outerShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = true,
                        isElevated = false
                    )
                } else {
                    Modifier
                        .clip(outerShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, outerShape)
                }
            )
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            // Single GPU-driven gliding active pill indicator (0 layout recompositions during scroll/animation)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .graphicsLayer {
                        val scrollProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                            .coerceIn(0f, 1f)
                        translationX = size.width * scrollProgress
                    }
                    .clip(CircleShape)
                    .background(activePillFill)
                    .border(
                        width = 0.9.dp,
                        color = activePillBorder,
                        shape = CircleShape
                    )
            )

            // Foreground 2-tab labels with smooth 200ms tint transitions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                OnyxLibraryTab.entries.forEachIndexed { index, tab ->
                    val selected = targetPage == index
                    val count = if (tab == OnyxLibraryTab.FAVORITES) favoritesCount else playlistsCount
                    val targetLabelColor = if (selected) {
                        if (onyxTheme.appThemePalette.isWireframe) {
                            contrastContentColor(onyxTheme.accentColor)
                        } else {
                            TextPrimary
                        }
                    } else {
                        TextSecondary
                    }
                    val targetIconTint = if (tab == OnyxLibraryTab.FAVORITES && selected && !onyxTheme.appThemePalette.isWireframe) {
                        NocturneCoral
                    } else {
                        targetLabelColor
                    }
                    val targetBadgeFill = if (selected) {
                        targetLabelColor.copy(alpha = 0.14f)
                    } else {
                        onyxTheme.badgeFillColor
                    }

                    val labelColor by animateColorAsState(
                        targetValue = targetLabelColor,
                        animationSpec = tween(durationMillis = 200),
                        label = "LibraryTabLabelColor_$index"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = targetIconTint,
                        animationSpec = tween(durationMillis = 200),
                        label = "LibraryTabIconTint_$index"
                    )
                    val badgeFill by animateColorAsState(
                        targetValue = targetBadgeFill,
                        animationSpec = tween(durationMillis = 200),
                        label = "LibraryTabBadgeFill_$index"
                    )

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectPage(index) }
                            )
                            .padding(horizontal = 12.dp)
                            .testTag(
                                if (tab == OnyxLibraryTab.FAVORITES) "library_tab_favorites"
                                else "library_tab_playlists"
                            )
                    ) {
                        Icon(
                            imageVector = if (tab == OnyxLibraryTab.FAVORITES) {
                                if (selected) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
                            } else {
                                Icons.AutoMirrored.Rounded.PlaylistPlay
                            },
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeFill)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = count.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = labelColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnyxLibraryActionPill(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val fillColor = if (primary) onyxTheme.accentColor else onyxTheme.glassElevatedColor
    val contentColor = if (primary) contrastContentColor(onyxTheme.accentColor) else TextPrimary
    val borderColor = if (primary) Color.Transparent else onyxTheme.dockBorderColor

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(fillColor)
            .border(
                width = if (primary) 0.dp else onyxTheme.dockBorderWidth,
                color = borderColor,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        OnyxAutoSizeText(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            maxFontSize = 13.sp,
            minFontSize = 10.sp,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun OnyxLibraryFavoritesTab(
    favoriteVideos: List<VideoItem>,
    favoriteVideoUris: Set<String>,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem? = null,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onPlayVideo: (VideoItem) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onRemoveFavorite: (VideoItem, Int) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val listState = rememberLazyListState()

    if (favoriteVideos.isEmpty()) {
        OnyxLibraryEmptyState(
            icon = Icons.Rounded.FavoriteBorder,
            title = stringResource(R.string.empty_library_favorites_title),
            subtitle = stringResource(
                if (onyxTheme.isAureoleTheme) R.string.theme_aureole_empty_favorites
                else R.string.empty_library_favorites_body
            ),
            doodleContent = if (onyxTheme.isAureoleTheme) {
                { AureoleKeepsakeNotebookDoodle(isLight = onyxTheme.isLightTheme) }
            } else null,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomClearance)
        )
        return
    }

    var optimisticallyRemovedFavKeys by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(favoriteVideos) {
        if (optimisticallyRemovedFavKeys.isNotEmpty()) {
            val liveKeys = favoriteVideos.mapTo(HashSet(favoriteVideos.size)) { "${it.uri}|${it.path}" }
            val stillPresent = optimisticallyRemovedFavKeys.filterTo(LinkedHashSet()) { it in liveKeys }
            if (stillPresent.size != optimisticallyRemovedFavKeys.size) {
                optimisticallyRemovedFavKeys = stillPresent
            }
        }
    }
    LaunchedEffect(optimisticallyRemovedFavKeys) {
        if (optimisticallyRemovedFavKeys.isNotEmpty()) {
            delay(1500L)
            optimisticallyRemovedFavKeys = emptySet()
        }
    }
    val visibleFavoriteVideos = remember(favoriteVideos, optimisticallyRemovedFavKeys) {
        if (optimisticallyRemovedFavKeys.isEmpty()) {
            favoriteVideos
        } else {
            favoriteVideos.filterNot { "${it.uri}|${it.path}" in optimisticallyRemovedFavKeys }
        }
    }

    val keyedFavorites = remember(visibleFavoriteVideos) {
        visibleFavoriteVideos.withUniqueLazyKeys { "fav_${it.stableItemKey}" }
    }
    val itemReducedMotion = rememberOnyxReducedMotion()
    val itemPlacementSpec = remember(itemReducedMotion) {
        OnyxMotion.itemPlacementSpec(itemReducedMotion)
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomClearance),
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_favorites_list")
    ) {
        item(key = "favorites_action_header", contentType = "favorites_header") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OnyxLibraryActionPill(
                    label = stringResource(R.string.action_play_all),
                    icon = Icons.Default.PlayArrow,
                    primary = true,
                    onClick = onPlayAll,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_favorites_play_all")
                )
                OnyxLibraryActionPill(
                    label = stringResource(R.string.action_shuffle),
                    icon = Icons.Default.Shuffle,
                    primary = false,
                    onClick = onShuffle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_favorites_shuffle")
                )
            }
        }

        itemsIndexed(
            items = keyedFavorites,
            key = { _, (_, uniqueKey) -> uniqueKey },
            contentType = { _, _ -> "favorite_video_row" }
        ) { index, (video, _) ->
            val uriStr = remember(video.uri) { video.uri.toString() }
            val favKey = remember(video.uri, video.path) { "${video.uri}|${video.path}" }
            val unfavoriteLabel = stringResource(R.string.action_unfavorite)
            val removeFavSwipe = remember(video, index, favKey, unfavoriteLabel) {
                OnyxSwipeAction(
                    label = unfavoriteLabel,
                    icon = Icons.Rounded.FavoriteBorder,
                    tone = OnyxSwipeActionTone.DESTRUCTIVE,
                    dismissOnTrigger = true,
                    onTrigger = {
                        optimisticallyRemovedFavKeys = optimisticallyRemovedFavKeys + favKey
                        onRemoveFavorite(video, index)
                    }
                )
            }

            Column(
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    fadeOutSpec = null,
                    placementSpec = itemPlacementSpec
                )
            ) {
                OnyxSwipeActionRow(
                    enabled = globalSettings.listSwipeGesturesEnabled,
                    startAction = null,
                    endAction = removeFavSwipe,
                    pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                ) {
                    OnyxBorderlessVideoRow(
                        video = video,
                        compact = false,
                        globalSettings = globalSettings,
                        isSelected = false,
                        isFavorite = uriStr in favoriteVideoUris,
                        isLastPlayed = globalSettings.highlightLastMediaInFolder &&
                            video.matchesPlaybackTarget(lastPlayedVideo),
                        isSeen = !(globalSettings.highlightLastMediaInFolder &&
                            video.matchesPlaybackTarget(lastPlayedVideo)) && video.isSeenOrWatched(),
                        isMultiSelectMode = false,
                        segment = if (onyxTheme.isMaterialExpressive) {
                            resolveLibraryListSegment(index, keyedFavorites.size)
                        } else {
                            null
                        },
                        onClick = { onPlayVideo(video) },
                        onLongClick = {},
                        onThumbnailClick = { onPlayVideo(video) },
                        onPlay = { onPlayVideo(video) },
                        onToggleFavorite = { onRemoveFavorite(video, index) },
                        onAddToPlaylist = { onAddToPlaylist(uriStr) },
                        onLockInVault = { onLockInVault(uriStr) },
                        onToggleWatched = { onToggleWatched(video) },
                        onRenameVideo = { onRenameVideo(video) },
                        onDeleteVideo = { onDeleteVideo(video) },
                        onInspectVideo = { onInspectVideo(video) }
                    )
                }
                if (!onyxTheme.isMaterialExpressive &&
                    !(globalSettings.highlightLastMediaInFolder && video.matchesPlaybackTarget(lastPlayedVideo))
                ) {
                    HorizontalDivider(
                        color = OnyxHairlineDivider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(start = 124.dp, end = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxLibraryPlaylistsTab(
    playlists: List<ResolvedLibraryPlaylist>,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onOpenPlaylist: (ResolvedLibraryPlaylist) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onPlayAll: (ResolvedLibraryPlaylist) -> Unit,
    onShuffle: (ResolvedLibraryPlaylist) -> Unit,
    onRenamePlaylist: (VideoPlaylist) -> Unit,
    onDeletePlaylist: (VideoPlaylist) -> Unit
) {
    val listState = rememberLazyListState()

    val onyxTheme = LocalOnyxThemeState.current
    if (playlists.isEmpty()) {
        OnyxLibraryEmptyState(
            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
            title = stringResource(R.string.empty_playlists_title),
            subtitle = stringResource(
                if (onyxTheme.isAureoleTheme) R.string.theme_aureole_empty_favorites
                else R.string.empty_playlists_body
            ),
            doodleContent = if (onyxTheme.isAureoleTheme) {
                { AureoleKeepsakeNotebookDoodle(isLight = onyxTheme.isLightTheme) }
            } else null,
            actionLabel = stringResource(R.string.action_new_playlist),
            onActionClick = onCreatePlaylistClick,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomClearance)
        )
        return
    }

    val keyedPlaylists = remember(playlists) {
        playlists.withUniqueLazyKeys { it.playlist.id }
    }
    val itemReducedMotion = rememberOnyxReducedMotion()
    val itemPlacementSpec = remember(itemReducedMotion) {
        OnyxMotion.itemPlacementSpec(itemReducedMotion)
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_playlists_list")
    ) {
        items(
            items = keyedPlaylists,
            key = { it.second },
            contentType = { "playlist_card" }
        ) { (resolved, _) ->
            OnyxPlaylistCard(
                resolved = resolved,
                onClick = { onOpenPlaylist(resolved) },
                onPlayAll = { onPlayAll(resolved) },
                onShuffle = { onShuffle(resolved) },
                onRename = { onRenamePlaylist(resolved.playlist) },
                onDelete = { onDeletePlaylist(resolved.playlist) },
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    fadeOutSpec = null,
                    placementSpec = itemPlacementSpec
                )
            )
        }
    }
}

private val PlaylistCardShape = RoundedCornerShape(18.dp)

@Composable
private fun OnyxPlaylistCard(
    resolved: ResolvedLibraryPlaylist,
    onClick: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    var showMenu by remember { mutableStateOf(false) }
    val isM3E = onyxTheme.isMaterialExpressive
    val cardShape = if (isM3E) RoundedCornerShape(22.dp) else PlaylistCardShape
    val thumbShape = remember(onyxTheme.thumbnailCornerRadius, isM3E) {
        RoundedCornerShape(if (isM3E) 14.dp else onyxTheme.thumbnailCornerRadius)
    }
    val coverVideo = resolved.videos.firstOrNull()
    val videoCountLabel = pluralStringResource(R.plurals.video_count, resolved.videos.size, resolved.videos.size)
    val subtitleText = remember(videoCountLabel, resolved.totalDurationMs) {
        if (resolved.totalDurationMs > 0L) {
            "$videoCountLabel • ${formatDuration(resolved.totalDurationMs)}"
        } else {
            videoCountLabel
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isM3E) {
                    Modifier
                        .clip(cardShape)
                        .background(
                            if (onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.AMOLED) {
                                onyxTheme.m3SurfaceContainerLow
                            } else {
                                onyxTheme.m3SurfaceContainer
                            }
                        )
                } else if (onyxTheme.isPureGlassActive) {
                    Modifier.onyxGlassSurface(
                        shape = cardShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = false,
                        isElevated = false
                    )
                } else {
                    Modifier
                        .clip(cardShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, cardShape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("playlist_card_${resolved.playlist.id}")
    ) {
        // 16:9 preview thumbnail
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(96.dp)
                .height(56.dp)
                .clip(thumbShape)
                .background(if (isM3E) onyxTheme.m3SurfaceContainerHigh else onyxTheme.glassElevatedColor)
                .then(
                    if (isM3E) Modifier else Modifier.border(0.6.dp, onyxTheme.glassBorderColor, thumbShape)
                )
        ) {
            if (coverVideo != null) {
                VideoAsyncThumbnail(
                    video = coverVideo,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = resolved.videos.size.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = resolved.playlist.name,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitleText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("playlist_menu_${resolved.playlist.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.cd_playlist_options),
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                shape = RoundedCornerShape(14.dp),
                containerColor = if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else onyxTheme.glassSurfaceColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor)
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_play_all), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onPlayAll()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_shuffle), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Shuffle, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onShuffle()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_rename), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_delete), color = NocturneCoral, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NocturneCoral, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun OnyxPlaylistDetailOverlay(
    resolvedPlaylist: ResolvedLibraryPlaylist,
    allVideos: List<VideoItem>,
    favoriteVideoUris: Set<String>,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem? = null,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onBackClick: () -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToOtherPlaylist: (String) -> Unit,
    onAddVideosToThisPlaylist: (Collection<String>) -> Unit,
    onRemoveVideoFromThisPlaylist: (VideoItem, Int) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onRenamePlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    resumeFabOverlay: (@Composable androidx.compose.foundation.layout.BoxScope.(String, List<VideoItem>) -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val listState = rememberLazyListState()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAddVideosSheet by remember { mutableStateOf(false) }

    val countLabel = pluralStringResource(R.plurals.video_count, resolvedPlaylist.videos.size, resolvedPlaylist.videos.size)
    val watchedCount = remember(resolvedPlaylist.videos) {
        resolvedPlaylist.videos.count { it.watchStatus == WatchStatus.WATCHED }
    }
    val baseMetaLabel = if (resolvedPlaylist.totalDurationMs > 0L) {
        "$countLabel • ${formatDuration(resolvedPlaylist.totalDurationMs)}"
    } else {
        countLabel
    }
    val metaLabel = if (watchedCount > 0 && resolvedPlaylist.videos.isNotEmpty()) {
        "$baseMetaLabel • ${stringResource(R.string.watched_ratio_format, watchedCount, resolvedPlaylist.videos.size)}"
    } else {
        baseMetaLabel
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(onyxTheme.canvasBackgroundBrush)
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("onyx_playlist_detail_screen")
    ) {
        // Detail Top Bar: Circular Back + Playlist Title/Meta + 3-dot Rename/Delete
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                        .testTag("playlist_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_library),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolvedPlaylist.playlist.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("playlist_detail_title")
                    )
                    Text(
                        text = metaLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box {
                IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                        .testTag("playlist_detail_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_playlist_options),
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else onyxTheme.glassSurfaceColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor)
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_rename_title), color = TextPrimary, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                        },
                        onClick = {
                            showOverflowMenu = false
                            onRenamePlaylist()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_delete_title), color = NocturneCoral, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NocturneCoral, modifier = Modifier.size(17.dp))
                        },
                        onClick = {
                            showOverflowMenu = false
                            onDeletePlaylist()
                        }
                    )
                }
            }
        }

        // Action pills: Play All, Shuffle, + Add Videos
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            if (resolvedPlaylist.videos.isNotEmpty()) {
                OnyxLibraryActionPill(
                    label = stringResource(R.string.action_play_all),
                    icon = Icons.Default.PlayArrow,
                    primary = true,
                    onClick = onPlayAll,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("playlist_detail_play_all")
                )
                OnyxLibraryActionPill(
                    label = stringResource(R.string.action_shuffle),
                    icon = Icons.Default.Shuffle,
                    primary = false,
                    onClick = onShuffle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("playlist_detail_shuffle")
                )
            }
            OnyxLibraryActionPill(
                label = stringResource(R.string.action_add_videos),
                icon = Icons.Default.Add,
                primary = resolvedPlaylist.videos.isEmpty(),
                onClick = { showAddVideosSheet = true },
                modifier = Modifier
                    .then(if (resolvedPlaylist.videos.isEmpty()) Modifier.fillMaxWidth() else Modifier)
                    .testTag("playlist_detail_add_videos")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (resolvedPlaylist.videos.isEmpty()) {
            OnyxLibraryEmptyState(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                title = stringResource(R.string.empty_playlist_title),
                subtitle = stringResource(
                    if (onyxTheme.isAureoleTheme) R.string.theme_aureole_empty_favorites
                    else R.string.empty_playlist_body
                ),
                doodleContent = if (onyxTheme.isAureoleTheme) {
                    { AureoleKeepsakeNotebookDoodle(isLight = onyxTheme.isLightTheme) }
                } else null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomClearance)
            )
        } else {
            var optimisticallyRemovedItemKeys by remember(resolvedPlaylist.playlist.id) {
                mutableStateOf(emptySet<String>())
            }
            LaunchedEffect(resolvedPlaylist.videos) {
                if (optimisticallyRemovedItemKeys.isNotEmpty()) {
                    val liveKeys = resolvedPlaylist.videos.mapTo(HashSet(resolvedPlaylist.videos.size)) {
                        "${it.uri}|${it.path}"
                    }
                    val stillPresent = optimisticallyRemovedItemKeys.filterTo(LinkedHashSet()) { it in liveKeys }
                    if (stillPresent.size != optimisticallyRemovedItemKeys.size) {
                        optimisticallyRemovedItemKeys = stillPresent
                    }
                }
            }
            LaunchedEffect(optimisticallyRemovedItemKeys) {
                if (optimisticallyRemovedItemKeys.isNotEmpty()) {
                    delay(1500L)
                    optimisticallyRemovedItemKeys = emptySet()
                }
            }
            val visiblePlaylistVideos = remember(resolvedPlaylist.videos, optimisticallyRemovedItemKeys) {
                if (optimisticallyRemovedItemKeys.isEmpty()) {
                    resolvedPlaylist.videos
                } else {
                    resolvedPlaylist.videos.filterNot { "${it.uri}|${it.path}" in optimisticallyRemovedItemKeys }
                }
            }
            val keyedPlaylistVideos = remember(visiblePlaylistVideos, resolvedPlaylist.playlist.id) {
                visiblePlaylistVideos.withUniqueLazyKeys { "pl_${resolvedPlaylist.playlist.id}_${it.stableItemKey}" }
            }
            val itemReducedMotion = rememberOnyxReducedMotion()
            val itemPlacementSpec = remember(itemReducedMotion) {
                OnyxMotion.itemPlacementSpec(itemReducedMotion)
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = bottomClearance),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("playlist_detail_video_list")
            ) {
                itemsIndexed(
                    items = keyedPlaylistVideos,
                    key = { _, (_, uniqueKey) -> uniqueKey },
                    contentType = { _, _ -> "playlist_video_row" }
                ) { index, (video, _) ->
                    val uriStr = remember(video.uri) { video.uri.toString() }
                    val itemKey = remember(video.uri, video.path) { "${video.uri}|${video.path}" }
                    val removeLabel = stringResource(R.string.action_remove)
                    val removeSwipe = remember(video, index, resolvedPlaylist.playlist.id, itemKey, removeLabel) {
                        OnyxSwipeAction(
                            label = removeLabel,
                            icon = Icons.Rounded.RemoveCircleOutline,
                            tone = OnyxSwipeActionTone.DESTRUCTIVE,
                            dismissOnTrigger = true,
                            onTrigger = {
                                optimisticallyRemovedItemKeys = optimisticallyRemovedItemKeys + itemKey
                                onRemoveVideoFromThisPlaylist(video, index)
                            }
                        )
                    }

                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = itemPlacementSpec
                        )
                    ) {
                        OnyxSwipeActionRow(
                            enabled = globalSettings.listSwipeGesturesEnabled,
                            startAction = null,
                            endAction = removeSwipe,
                            pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                        ) {
                            OnyxBorderlessVideoRow(
                                video = video,
                                compact = false,
                                globalSettings = globalSettings,
                                isSelected = false,
                                isFavorite = uriStr in favoriteVideoUris,
                                isLastPlayed = globalSettings.highlightLastMediaInFolder &&
                                    video.matchesPlaybackTarget(lastPlayedVideo),
                                isSeen = !(globalSettings.highlightLastMediaInFolder &&
                                    video.matchesPlaybackTarget(lastPlayedVideo)) && video.isSeenOrWatched(),
                                isMultiSelectMode = false,
                                segment = if (onyxTheme.isMaterialExpressive) {
                                    resolveLibraryListSegment(index, keyedPlaylistVideos.size)
                                } else {
                                    null
                                },
                                onClick = { onPlayVideo(video) },
                                onLongClick = {},
                                onThumbnailClick = { onPlayVideo(video) },
                                onPlay = { onPlayVideo(video) },
                                onToggleFavorite = { onToggleFavorite(uriStr) },
                                onAddToPlaylist = { onAddToOtherPlaylist(uriStr) },
                                onLockInVault = { onLockInVault(uriStr) },
                                onToggleWatched = { onToggleWatched(video) },
                                onRenameVideo = { onRenameVideo(video) },
                                onDeleteVideo = { onDeleteVideo(video) },
                                onInspectVideo = { onInspectVideo(video) },
                                removeFromPlaylistLabel = stringResource(R.string.menu_remove_from_playlist),
                                onRemoveFromPlaylist = { onRemoveVideoFromThisPlaylist(video, index) }
                            )
                        }
                        if (!onyxTheme.isMaterialExpressive &&
                            !(globalSettings.highlightLastMediaInFolder && video.matchesPlaybackTarget(lastPlayedVideo))
                        ) {
                            HorizontalDivider(
                                color = OnyxHairlineDivider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 124.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    resumeFabOverlay?.invoke(this, resolvedPlaylist.playlist.id, resolvedPlaylist.videos)
    }

    if (showAddVideosSheet) {
        OnyxAddVideosToPlaylistPickerSheet(
            playlistName = resolvedPlaylist.playlist.name,
            allVideos = allVideos,
            existingUris = resolvedPlaylist.playlist.videoUris.toSet(),
            onConfirmAdd = { selectedUris ->
                showAddVideosSheet = false
                onAddVideosToThisPlaylist(selectedUris)
            },
            onDismiss = { showAddVideosSheet = false }
        )
    }
}

@Composable
private fun OnyxLibraryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    doodleContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 32.dp)
    ) {
        if (doodleContent != null) {
            doodleContent()
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(onyxTheme.glassSurfaceColor)
                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(18.dp))
            OnyxLibraryActionPill(
                label = actionLabel,
                icon = Icons.Default.Add,
                primary = true,
                onClick = onActionClick,
                modifier = Modifier.testTag("library_empty_action_button")
            )
        }
    }
}

/**
 * Unified `Add to Playlist` ModalBottomSheet wired to every video's 3-dot menu and multi-select bar.
 * Lists existing playlists with checkmarks (toggling membership without deleting files) + a
 * `+ New Playlist` row to create & add in one step.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnyxAddToPlaylistBottomSheet(
    videoUrisToAdd: List<String>,
    customPlaylists: List<VideoPlaylist>,
    onTogglePlaylist: (VideoPlaylist) -> Unit,
    onCreatePlaylistWithVideos: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    var isCreatingInline by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    val targetSet = remember(videoUrisToAdd) { videoUrisToAdd.toSet() }
    val headerTitle = if (videoUrisToAdd.size == 1) {
        stringResource(R.string.menu_add_to_playlist)
    } else {
        pluralStringResource(R.plurals.add_n_videos_to_playlist_dialog, videoUrisToAdd.size, videoUrisToAdd.size)
    }

    val dismissSheet: () -> Unit = {
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = onyxTheme.modalSurfaceColor,
        contentColor = TextPrimary,
        scrimColor = Color(0xAA000000),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("add_to_playlist_bottom_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = headerTitle,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary
                )
                IconButton(
                    onClick = dismissSheet,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // + New Playlist row (expands cleanly inline to create & add in one step)
            if (!isCreatingInline) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
                        .clickable { isCreatingInline = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("sheet_new_playlist_row")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.accentColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = onyxTheme.accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.action_new_playlist),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = TextPrimary
                    )
                }
            } else {
                val defaultNewPlaylistName = stringResource(R.string.action_new_playlist)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text(stringResource(R.string.playlist_name_hint), color = TextSecondary, fontSize = 13.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = onyxTheme.accentColor,
                            unfocusedBorderColor = onyxTheme.glassBorderColor,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = onyxTheme.accentColor
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_new_playlist_input")
                    )
                    Button(
                        onClick = {
                            val trimmed = newPlaylistName.trim().ifBlank { defaultNewPlaylistName }
                            onCreatePlaylistWithVideos(trimmed)
                            dismissSheet()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = onyxTheme.accentColor,
                            contentColor = contrastContentColor(onyxTheme.accentColor)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("sheet_create_and_add_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_add),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (customPlaylists.isEmpty()) {
                Text(
                    text = stringResource(R.string.playlist_none_create_inline),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
            } else {
                val keyedSheetPlaylists = remember(customPlaylists) {
                    customPlaylists.withUniqueLazyKeys { it.id }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(keyedSheetPlaylists, key = { it.second }) { (pl, _) ->
                        val isAllPresent = targetSet.isNotEmpty() && targetSet.all { it in pl.videoUris }
                        val countLabel = pluralStringResource(R.plurals.video_count, pl.videoUris.size, pl.videoUris.size)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isAllPresent) onyxTheme.activeTabPillColor else onyxTheme.glassSurfaceColor
                                )
                                .border(
                                    width = onyxTheme.glassBorderWidth,
                                    color = if (isAllPresent) onyxTheme.accentColor.copy(alpha = 0.55f) else onyxTheme.glassBorderColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onTogglePlaylist(pl) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("sheet_playlist_row_${pl.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = if (isAllPresent) onyxTheme.accentColor else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = countLabel,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (isAllPresent) onyxTheme.accentColor else Color.Transparent)
                                    .border(
                                        width = 1.2.dp,
                                        color = if (isAllPresent) onyxTheme.accentColor else onyxTheme.glassBorderColor,
                                        shape = CircleShape
                                    )
                            ) {
                                if (isAllPresent) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = stringResource(R.string.cd_in_playlist),
                                        tint = contrastContentColor(onyxTheme.accentColor),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnyxAddVideosToPlaylistPickerSheet(
    playlistName: String,
    allVideos: List<VideoItem>,
    existingUris: Set<String>,
    onConfirmAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }

    val availableVideos = remember(allVideos, existingUris, searchQuery) {
        val q = searchQuery.trim()
        allVideos.filter { video ->
            val notAlreadyIn = video.uri.toString() !in existingUris
            val matchesQuery = q.isEmpty() ||
                video.title.contains(q, ignoreCase = true) ||
                video.bucketName.contains(q, ignoreCase = true)
            notAlreadyIn && matchesQuery
        }
    }

    val dismissSheet: () -> Unit = {
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = onyxTheme.modalSurfaceColor,
        contentColor = TextPrimary,
        scrimColor = Color(0xAA000000),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("playlist_add_videos_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.action_add_videos),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = playlistName,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 12.5.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = dismissSheet, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = TextSecondary, modifier = Modifier.size(19.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.search_videos_folders_placeholder), color = TextSecondary, fontSize = 13.5.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_clear_search), tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = onyxTheme.accentColor,
                    unfocusedBorderColor = onyxTheme.glassBorderColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = onyxTheme.accentColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_add_videos_search")
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (availableVideos.isEmpty()) {
                Text(
                    text = if (searchQuery.isBlank()) stringResource(R.string.playlist_all_videos_added) else stringResource(R.string.playlist_no_matching_videos),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val keyedAvailableVideos = remember(availableVideos) {
                    availableVideos.withUniqueLazyKeys { "pick_${it.stableItemKey}" }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(
                        items = keyedAvailableVideos,
                        key = { it.second },
                        contentType = { "picker_video_row" }
                    ) { (video, _) ->
                        val uriStr = video.uri.toString()
                        val checked = uriStr in selectedUris
                        val thumbShape = RoundedCornerShape(8.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) onyxTheme.activeTabPillColor else Color.Transparent)
                                .clickable {
                                    selectedUris = if (checked) selectedUris - uriStr else selectedUris + uriStr
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = stringResource(if (checked) R.string.label_selected else R.string.label_not_selected),
                                tint = if (checked) onyxTheme.accentColor else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(68.dp)
                                    .height(40.dp)
                                    .clip(thumbShape)
                                    .background(onyxTheme.glassElevatedColor)
                            ) {
                                VideoAsyncThumbnail(
                                    video = video,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 13.5.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${video.bucketName} • ${video.formattedDuration}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    val chosen = availableVideos
                        .map { it.uri.toString() }
                        .filter { it in selectedUris }
                    onConfirmAdd(chosen)
                },
                enabled = selectedUris.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = onyxTheme.accentColor,
                    contentColor = contrastContentColor(onyxTheme.accentColor),
                    disabledContainerColor = onyxTheme.glassElevatedColor,
                    disabledContentColor = TextSecondary
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("playlist_add_videos_confirm")
            ) {
                Text(
                    text = if (selectedUris.isEmpty()) {
                        stringResource(R.string.playlist_select_videos_to_add)
                    } else {
                        pluralStringResource(R.plurals.add_n_videos_button, selectedUris.size, selectedUris.size)
                    },
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun OnyxPlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    var text by remember(initialName) { mutableStateOf(initialName) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(onyxTheme.modalSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(24.dp))
                .padding(20.dp)
                .testTag("onyx_playlist_name_dialog")
        ) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.playlist_enter_name_hint), color = TextSecondary, fontSize = 14.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = onyxTheme.accentColor,
                    unfocusedBorderColor = onyxTheme.glassBorderColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = onyxTheme.accentColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onyx_playlist_name_input")
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleaned = text.trim()
                        if (cleaned.isNotEmpty()) {
                            onConfirm(cleaned)
                        }
                    },
                    enabled = text.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = onyxTheme.accentColor,
                        contentColor = contrastContentColor(onyxTheme.accentColor)
                    ),
                    shape = CircleShape,
                    modifier = Modifier.testTag("onyx_playlist_name_confirm")
                ) {
                    Text(
                        text = confirmLabel,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxDeletePlaylistConfirmDialog(
    playlistName: String,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(onyxTheme.modalSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(24.dp))
                .padding(20.dp)
                .testTag("onyx_delete_playlist_dialog")
        ) {
            Text(
                text = stringResource(R.string.playlist_delete_confirm_title),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.playlist_delete_confirm_body, playlistName),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 13.5.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NocturneCoral,
                        contentColor = Color.White
                    ),
                    shape = CircleShape,
                    modifier = Modifier.testTag("onyx_delete_playlist_confirm")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}
