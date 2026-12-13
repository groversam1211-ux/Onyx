package com.example.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoItem
import com.example.model.VideoPlaylist
import com.example.model.formatDuration
import com.example.ui.components.OnyxOverlayTransition
import com.example.ui.components.OnyxSwipeAction
import com.example.ui.components.OnyxSwipeActionRow
import com.example.ui.components.OnyxSwipeActionTone
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor

private enum class OnyxLibraryHubTab(val label: String) {
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists")
}

@Immutable
private data class OnyxPlaylistCardModel(
    val playlist: VideoPlaylist,
    val resolvedVideos: List<VideoItem>,
    val previewVideo: VideoItem?,
    val totalDurationMs: Long
)

@Composable
internal fun OnyxLibraryHubScreen(
    allVideos: List<VideoItem>,
    favoriteVideoUrisOrdered: List<String>,
    favoriteVideoUris: Set<String>,
    customPlaylists: List<VideoPlaylist>,
    globalSettings: NocturneGlobalSettings,
    openedPlaylistId: String?,
    onOpenedPlaylistIdChange: (String?) -> Unit,
    onBackClick: () -> Unit,
    onPlayQueue: (List<VideoItem>, Boolean) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onSetFavorite: (uriString: String, isFavorite: Boolean, insertIndex: Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onCreatePlaylist: (name: String, initialUris: List<String>) -> Unit,
    onRenamePlaylist: (playlistId: String, newName: String) -> Unit,
    onDeletePlaylist: (playlistId: String) -> Unit,
    onAddVideosToPlaylist: (playlistId: String, uris: Collection<String>) -> Unit,
    onRemoveVideoFromPlaylist: (playlistId: String, uriString: String) -> Unit,
    onRestoreVideoToPlaylist: (playlistId: String, uriString: String, index: Int) -> Unit,
    onShowUndoSnackbar: (String, () -> Unit) -> Unit,
    isBlockedByOverlay: () -> Boolean = { false }
) {
    val onyxTheme = LocalOnyxThemeState.current
    var activeTabName by rememberSaveable { mutableStateOf(OnyxLibraryHubTab.FAVORITES.name) }
    val activeTab = remember(activeTabName) {
        OnyxLibraryHubTab.entries.firstOrNull { it.name == activeTabName } ?: OnyxLibraryHubTab.FAVORITES
    }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<VideoPlaylist?>(null) }
    var playlistToDelete by remember { mutableStateOf<VideoPlaylist?>(null) }
    var playlistForAddVideos by remember { mutableStateOf<VideoPlaylist?>(null) }

    val videoByUri = remember(allVideos) {
        allVideos.associateBy { it.uri.toString() }
    }

    val favoriteVideos = remember(favoriteVideoUrisOrdered, videoByUri) {
        favoriteVideoUrisOrdered.mapNotNull { uri -> videoByUri[uri] }
    }

    val playlistCards = remember(customPlaylists, videoByUri) {
        customPlaylists.map { playlist ->
            val resolved = playlist.videoUris.mapNotNull { uri -> videoByUri[uri] }
            OnyxPlaylistCardModel(
                playlist = playlist,
                resolvedVideos = resolved,
                previewVideo = resolved.firstOrNull(),
                totalDurationMs = resolved.sumOf { it.durationMs.coerceAtLeast(0L) }
            )
        }
    }

    val openedPlaylistModel = remember(openedPlaylistId, playlistCards) {
        openedPlaylistId?.let { id -> playlistCards.firstOrNull { it.playlist.id == id } }
    }

    // If the currently opened playlist was deleted, return cleanly to Library root
    LaunchedEffect(openedPlaylistId, openedPlaylistModel) {
        if (openedPlaylistId != null && openedPlaylistModel == null) {
            onOpenedPlaylistIdChange(null)
        }
    }

    val bottomContentPadding = homeMeasuredBottomContentPadding(isSelectionBarActive = false)

    OnyxOverlayTransition(
        targetOverlay = openedPlaylistModel,
        onDismiss = { onOpenedPlaylistIdChange(null) },
        overlayKey = { it.playlist.id },
        backEnabled = true,
        isBlockedByOverlay = {
            isBlockedByOverlay() ||
                showCreatePlaylistDialog ||
                playlistToRename != null ||
                playlistToDelete != null ||
                playlistForAddVideos != null
        },
        modifier = Modifier.fillMaxSize(),
        backgroundContent = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(onyxTheme.canvasBackgroundBrush)
            ) {
                // Top Bar: Back + "Library" + contextual "+" on Playlists tab
                OnyxLibraryHubTopBar(
                    showCreateButton = activeTab == OnyxLibraryHubTab.PLAYLISTS,
                    onBackClick = onBackClick,
                    onCreatePlaylistClick = { showCreatePlaylistDialog = true }
                )

                // 2-Pill Segmented Switcher: Favorites · Playlists
                OnyxLibrarySegmentedSwitcher(
                    activeTab = activeTab,
                    favoritesCount = favoriteVideos.size,
                    playlistsCount = playlistCards.size,
                    onSelectTab = { selected -> activeTabName = selected.name },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                when (activeTab) {
                    OnyxLibraryHubTab.FAVORITES -> {
                        OnyxLibraryFavoritesTab(
                            favoriteVideos = favoriteVideos,
                            favoriteVideoUris = favoriteVideoUris,
                            globalSettings = globalSettings,
                            bottomContentPadding = bottomContentPadding,
                            onPlayAll = { queue -> onPlayQueue(queue, false) },
                            onShuffle = { queue -> onPlayQueue(queue, true) },
                            onPlayVideo = onPlayVideo,
                            onRemoveFavoriteWithUndo = { video, previousIndex ->
                                val uriStr = video.uri.toString()
                                onSetFavorite(uriStr, false, 0)
                                onShowUndoSnackbar("Removed from Favorites") {
                                    onSetFavorite(uriStr, true, previousIndex)
                                }
                            },
                            onToggleFavorite = onToggleFavorite,
                            onAddToPlaylist = onAddToPlaylist,
                            onLockInVault = onLockInVault,
                            onToggleWatched = onToggleWatched,
                            onRenameVideo = onRenameVideo,
                            onDeleteVideo = onDeleteVideo,
                            onInspectVideo = onInspectVideo
                        )
                    }

                    OnyxLibraryHubTab.PLAYLISTS -> {
                        OnyxLibraryPlaylistsTab(
                            playlists = playlistCards,
                            bottomContentPadding = bottomContentPadding,
                            onOpenPlaylist = { model -> onOpenedPlaylistIdChange(model.playlist.id) },
                            onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                            onPlayAll = { model ->
                                if (model.resolvedVideos.isNotEmpty()) {
                                    onPlayQueue(model.resolvedVideos, false)
                                }
                            },
                            onShuffle = { model ->
                                if (model.resolvedVideos.isNotEmpty()) {
                                    onPlayQueue(model.resolvedVideos, true)
                                }
                            },
                            onRenamePlaylist = { model -> playlistToRename = model.playlist },
                            onDeletePlaylist = { model -> playlistToDelete = model.playlist }
                        )
                    }
                }
            }
        },
        overlayContent = { detailModel ->
            OnyxPlaylistDetailOverlay(
                model = detailModel,
                favoriteVideoUris = favoriteVideoUris,
                globalSettings = globalSettings,
                bottomContentPadding = bottomContentPadding,
                onBackClick = { onOpenedPlaylistIdChange(null) },
                onAddVideosClick = { playlistForAddVideos = detailModel.playlist },
                onRenamePlaylistClick = { playlistToRename = detailModel.playlist },
                onDeletePlaylistClick = { playlistToDelete = detailModel.playlist },
                onPlayAll = { queue -> onPlayQueue(queue, false) },
                onShuffle = { queue -> onPlayQueue(queue, true) },
                onPlayVideo = onPlayVideo,
                onRemoveVideoWithUndo = { video, previousIndex ->
                    val uriStr = video.uri.toString()
                    val playlistId = detailModel.playlist.id
                    onRemoveVideoFromPlaylist(playlistId, uriStr)
                    onShowUndoSnackbar("Removed from ${detailModel.playlist.name}") {
                        onRestoreVideoToPlaylist(playlistId, uriStr, previousIndex)
                    }
                },
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onLockInVault = onLockInVault,
                onToggleWatched = onToggleWatched,
                onRenameVideo = onRenameVideo,
                onDeleteVideo = onDeleteVideo,
                onInspectVideo = onInspectVideo
            )
        }
    )

    if (showCreatePlaylistDialog) {
        OnyxPlaylistNameDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            initialName = "",
            onConfirm = { name ->
                onCreatePlaylist(name, emptyList())
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    playlistToRename?.let { target ->
        OnyxPlaylistNameDialog(
            title = "Rename Playlist",
            confirmLabel = "Save",
            initialName = target.name,
            onConfirm = { newName ->
                onRenamePlaylist(target.id, newName)
                playlistToRename = null
            },
            onDismiss = { playlistToRename = null }
        )
    }

    playlistToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            containerColor = onyxTheme.modalSurfaceColor,
            title = {
                Text(
                    text = "Delete \"${target.name}\"?",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "This removes the playlist only. Your video files on device will not be deleted.",
                    fontSize = 13.5.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val deletedId = target.id
                        playlistToDelete = null
                        if (openedPlaylistId == deletedId) {
                            onOpenedPlaylistIdChange(null)
                        }
                        onDeletePlaylist(deletedId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NocturneCoral,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    playlistForAddVideos?.let { targetPlaylist ->
        val latestPlaylist = customPlaylists.firstOrNull { it.id == targetPlaylist.id } ?: targetPlaylist
        OnyxAddVideosToPlaylistSheet(
            playlist = latestPlaylist,
            allVideos = allVideos,
            onConfirmAdd = { selectedUris ->
                if (selectedUris.isNotEmpty()) {
                    onAddVideosToPlaylist(latestPlaylist.id, selectedUris)
                }
                playlistForAddVideos = null
            },
            onDismiss = { playlistForAddVideos = null }
        )
    }
}

@Composable
private fun OnyxLibraryHubTopBar(
    showCreateButton: Boolean,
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
            .testTag("library_hub_top_bar")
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
                    .testTag("library_hub_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Library",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("library_hub_title")
            )
        }

        if (showCreateButton) {
            Spacer(modifier = Modifier.width(12.dp))
            IconButton(
                onClick = onCreatePlaylistClick,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(onyxTheme.glassElevatedColor)
                    .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                    .testTag("library_create_playlist_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Create Playlist",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun OnyxLibrarySegmentedSwitcher(
    activeTab: OnyxLibraryHubTab,
    favoritesCount: Int,
    playlistsCount: Int,
    onSelectTab: (OnyxLibraryHubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val containerShape = remember { RoundedCornerShape(16.dp) }
    val pillShape = remember { RoundedCornerShape(12.dp) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(onyxTheme.glassElevatedColor)
            .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, containerShape)
            .padding(4.dp)
            .testTag("library_segmented_switcher")
    ) {
        OnyxLibraryHubTab.entries.forEach { tab ->
            val isSelected = tab == activeTab
            val count = if (tab == OnyxLibraryHubTab.FAVORITES) favoritesCount else playlistsCount
            val icon = if (tab == OnyxLibraryHubTab.FAVORITES) {
                if (isSelected) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
            } else {
                Icons.AutoMirrored.Filled.PlaylistPlay
            }
            val selectedContentColor = contrastContentColor(onyxTheme.accentColor)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(pillShape)
                    .background(
                        if (isSelected) onyxTheme.accentColor else Color.Transparent
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 10.dp)
                    .testTag("library_tab_${tab.name.lowercase()}")
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) selectedContentColor else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tab.label,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = if (isSelected) selectedContentColor else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = count.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = if (isSelected) {
                        selectedContentColor.copy(alpha = 0.85f)
                    } else {
                        TextMuted
                    }
                )
            }
        }
    }
}

@Composable
private fun OnyxQueueActionPillsRow(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val pillShape = remember { RoundedCornerShape(14.dp) }
    val primaryContent = contrastContentColor(onyxTheme.accentColor)

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(pillShape)
                .background(onyxTheme.accentColor)
                .clickable(onClick = onPlayAll)
                .testTag("library_play_all_button")
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = primaryContent,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Play All",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = primaryContent
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(pillShape)
                .background(onyxTheme.glassElevatedColor)
                .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, pillShape)
                .clickable(onClick = onShuffle)
                .testTag("library_shuffle_button")
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Shuffle",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun OnyxLibraryFavoritesTab(
    favoriteVideos: List<VideoItem>,
    favoriteVideoUris: Set<String>,
    globalSettings: NocturneGlobalSettings,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onPlayAll: (List<VideoItem>) -> Unit,
    onShuffle: (List<VideoItem>) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRemoveFavoriteWithUndo: (VideoItem, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit
) {
    val listState = rememberLazyListState()
    var optimisticallyRemovedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(favoriteVideos) {
        if (optimisticallyRemovedKeys.isNotEmpty()) {
            val presentUris = favoriteVideos.mapTo(HashSet(favoriteVideos.size)) { it.uri.toString() }
            val stillPresent = optimisticallyRemovedKeys.filterTo(HashSet()) { it in presentUris }
            if (stillPresent.size != optimisticallyRemovedKeys.size) {
                optimisticallyRemovedKeys = stillPresent
            }
        }
    }

    val visibleVideos = remember(favoriteVideos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) favoriteVideos
        else favoriteVideos.filterNot { it.uri.toString() in optimisticallyRemovedKeys }
    }

    if (visibleVideos.isEmpty()) {
        OnyxLibraryEmptyState(
            icon = Icons.Rounded.FavoriteBorder,
            title = "No Favorites Yet",
            subtitle = "Tap the 3-dot menu on any video and choose Favorite to pin it here.",
            actionLabel = null,
            onActionClick = null
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OnyxQueueActionPillsRow(
            onPlayAll = { onPlayAll(visibleVideos) },
            onShuffle = { onShuffle(visibleVideos) }
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
            modifier = Modifier
                .fillMaxSize()
                .testTag("library_favorites_list")
        ) {
            items(
                items = visibleVideos,
                key = { it.uri.toString() },
                contentType = { "favorite_video_row" }
            ) { video ->
                val uriStr = video.uri.toString()
                val unfavoriteSwipeAction = remember(video, favoriteVideos) {
                    OnyxSwipeAction(
                        label = "Unfavorite",
                        icon = Icons.Rounded.FavoriteBorder,
                        tone = OnyxSwipeActionTone.DESTRUCTIVE,
                        dismissOnTrigger = true,
                        onTrigger = {
                            val previousIndex = favoriteVideos.indexOfFirst { it.uri.toString() == uriStr }
                                .coerceAtLeast(0)
                            optimisticallyRemovedKeys = optimisticallyRemovedKeys + uriStr
                            onRemoveFavoriteWithUndo(video, previousIndex)
                        }
                    )
                }

                OnyxSwipeActionRow(
                    enabled = globalSettings.listSwipeGesturesEnabled,
                    startAction = null,
                    endAction = unfavoriteSwipeAction,
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = OnyxRowPlacementSpec
                    )
                ) {
                    OnyxBorderlessVideoRow(
                        video = video,
                        compact = false,
                        globalSettings = globalSettings,
                        isSelected = false,
                        isFavorite = uriStr in favoriteVideoUris,
                        isMultiSelectMode = false,
                        onClick = { onPlayVideo(video, visibleVideos) },
                        onLongClick = { onInspectVideo(video) },
                        onThumbnailClick = { onPlayVideo(video, visibleVideos) },
                        onPlay = { onPlayVideo(video, visibleVideos) },
                        onToggleFavorite = {
                            val previousIndex = favoriteVideos.indexOfFirst { it.uri.toString() == uriStr }
                                .coerceAtLeast(0)
                            optimisticallyRemovedKeys = optimisticallyRemovedKeys + uriStr
                            onRemoveFavoriteWithUndo(video, previousIndex)
                        },
                        onAddToPlaylist = { onAddToPlaylist(uriStr) },
                        onLockInVault = { onLockInVault(uriStr) },
                        onToggleWatched = { onToggleWatched(video) },
                        onRenameVideo = { onRenameVideo(video) },
                        onDeleteVideo = { onDeleteVideo(video) },
                        onInspectVideo = { onInspectVideo(video) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxLibraryPlaylistsTab(
    playlists: List<OnyxPlaylistCardModel>,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onOpenPlaylist: (OnyxPlaylistCardModel) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onPlayAll: (OnyxPlaylistCardModel) -> Unit,
    onShuffle: (OnyxPlaylistCardModel) -> Unit,
    onRenamePlaylist: (OnyxPlaylistCardModel) -> Unit,
    onDeletePlaylist: (OnyxPlaylistCardModel) -> Unit
) {
    val listState = rememberLazyListState()

    if (playlists.isEmpty()) {
        OnyxLibraryEmptyState(
            icon = Icons.AutoMirrored.Filled.PlaylistPlay,
            title = "No Playlists Yet",
            subtitle = "Create custom playlists to organize your videos and play or shuffle them anytime.",
            actionLabel = "New Playlist",
            onActionClick = onCreatePlaylistClick
        )
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_playlists_list")
    ) {
        items(
            items = playlists,
            key = { it.playlist.id },
            contentType = { "playlist_card" }
        ) { model ->
            OnyxPlaylistCard(
                model = model,
                onClick = { onOpenPlaylist(model) },
                onPlayAll = { onPlayAll(model) },
                onShuffle = { onShuffle(model) },
                onRename = { onRenamePlaylist(model) },
                onDelete = { onDeletePlaylist(model) },
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    fadeOutSpec = null,
                    placementSpec = OnyxRowPlacementSpec
                )
            )
        }
    }
}

@Composable
private fun OnyxPlaylistCard(
    model: OnyxPlaylistCardModel,
    onClick: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    var showMenu by remember { mutableStateOf(false) }
    val cardShape = remember { RoundedCornerShape(16.dp) }
    val thumbShape = remember(onyxTheme.thumbnailCornerRadius) {
        RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
    }

    val count = model.resolvedVideos.size
    val subtitleText = remember(count, model.totalDurationMs) {
        if (count == 0) {
            "Empty playlist"
        } else {
            val countLabel = if (count == 1) "1 video" else "$count videos"
            if (model.totalDurationMs > 0L) {
                "$countLabel • ${formatDuration(model.totalDurationMs)}"
            } else {
                countLabel
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(onyxTheme.glassElevatedColor)
            .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, cardShape)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
            .testTag("playlist_card_${model.playlist.id}")
    ) {
        // Rounded preview thumbnail or clean playlist icon placeholder
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(96.dp)
                .height(58.dp)
                .clip(thumbShape)
                .background(onyxTheme.badgeFillColor)
                .border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, thumbShape)
        ) {
            if (model.previewVideo != null) {
                VideoAsyncThumbnail(
                    video = model.previewVideo,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = model.playlist.name,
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
                fontSize = 12.5.sp,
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
                    .testTag("playlist_more_${model.playlist.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Playlist Options",
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = onyxTheme.modalSurfaceColor
            ) {
                if (count > 0) {
                    DropdownMenuItem(
                        text = { Text("Play All", color = TextPrimary, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            onPlayAll()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Shuffle", color = TextPrimary, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            onShuffle()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Rename", color = TextPrimary, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        showMenu = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = NocturneCoral, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = NocturneCoral,
                            modifier = Modifier.size(18.dp)
                        )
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
    model: OnyxPlaylistCardModel,
    favoriteVideoUris: Set<String>,
    globalSettings: NocturneGlobalSettings,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onBackClick: () -> Unit,
    onAddVideosClick: () -> Unit,
    onRenamePlaylistClick: () -> Unit,
    onDeletePlaylistClick: () -> Unit,
    onPlayAll: (List<VideoItem>) -> Unit,
    onShuffle: (List<VideoItem>) -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRemoveVideoWithUndo: (VideoItem, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val listState = rememberLazyListState()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var optimisticallyRemovedKeys by remember(model.playlist.id) { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(model.playlist.videoUris) {
        if (optimisticallyRemovedKeys.isNotEmpty()) {
            val presentUris = model.playlist.videoUris.toHashSet()
            val stillPresent = optimisticallyRemovedKeys.filterTo(HashSet()) { it in presentUris }
            if (stillPresent.size != optimisticallyRemovedKeys.size) {
                optimisticallyRemovedKeys = stillPresent
            }
        }
    }

    val visibleVideos = remember(model.resolvedVideos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) model.resolvedVideos
        else model.resolvedVideos.filterNot { it.uri.toString() in optimisticallyRemovedKeys }
    }

    val count = visibleVideos.size
    val totalDurationMs = remember(visibleVideos) {
        visibleVideos.sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val metaLine = remember(count, totalDurationMs) {
        if (count == 0) {
            "Empty playlist"
        } else {
            val countLabel = if (count == 1) "1 video" else "$count videos"
            if (totalDurationMs > 0L) "$countLabel • ${formatDuration(totalDurationMs)}" else countLabel
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(onyxTheme.canvasBackgroundBrush)
            .testTag("playlist_detail_screen")
    ) {
        // Detail Top Bar: Back + Playlist Name + "+ Add Videos" + 3-dot Rename/Delete
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.playlist.name,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaLine,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onAddVideosClick,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(onyxTheme.glassElevatedColor)
                    .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                    .testTag("playlist_detail_add_videos_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = "Add Videos",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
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
                        contentDescription = "Playlist Options",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                    containerColor = onyxTheme.modalSurfaceColor
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = TextPrimary, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showOverflowMenu = false
                            onRenamePlaylistClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = NocturneCoral, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = NocturneCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showOverflowMenu = false
                            onDeletePlaylistClick()
                        }
                    )
                }
            }
        }

        if (visibleVideos.isEmpty()) {
            OnyxLibraryEmptyState(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                title = "Playlist is Empty",
                subtitle = "Add videos from your device library to start building this queue.",
                actionLabel = "Add Videos",
                onActionClick = onAddVideosClick
            )
            return@Column
        }

        OnyxQueueActionPillsRow(
            onPlayAll = { onPlayAll(visibleVideos) },
            onShuffle = { onShuffle(visibleVideos) }
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
            modifier = Modifier
                .fillMaxSize()
                .testTag("playlist_detail_videos_list")
        ) {
            items(
                items = visibleVideos,
                key = { it.uri.toString() },
                contentType = { "playlist_detail_video_row" }
            ) { video ->
                val uriStr = video.uri.toString()
                val removeSwipeAction = remember(video, model.playlist.videoUris) {
                    OnyxSwipeAction(
                        label = "Remove",
                        icon = Icons.Rounded.RemoveCircleOutline,
                        tone = OnyxSwipeActionTone.DESTRUCTIVE,
                        dismissOnTrigger = true,
                        onTrigger = {
                            val previousIndex = model.playlist.videoUris.indexOf(uriStr).coerceAtLeast(0)
                            optimisticallyRemovedKeys = optimisticallyRemovedKeys + uriStr
                            onRemoveVideoWithUndo(video, previousIndex)
                        }
                    )
                }

                OnyxSwipeActionRow(
                    enabled = globalSettings.listSwipeGesturesEnabled,
                    startAction = null,
                    endAction = removeSwipeAction,
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = OnyxRowPlacementSpec
                    )
                ) {
                    OnyxBorderlessVideoRow(
                        video = video,
                        compact = false,
                        globalSettings = globalSettings,
                        isSelected = false,
                        isFavorite = uriStr in favoriteVideoUris,
                        isMultiSelectMode = false,
                        onClick = { onPlayVideo(video, visibleVideos) },
                        onLongClick = { onInspectVideo(video) },
                        onThumbnailClick = { onPlayVideo(video, visibleVideos) },
                        onPlay = { onPlayVideo(video, visibleVideos) },
                        onToggleFavorite = { onToggleFavorite(uriStr) },
                        onAddToPlaylist = { onAddToPlaylist(uriStr) },
                        onLockInVault = { onLockInVault(uriStr) },
                        onToggleWatched = { onToggleWatched(video) },
                        onRenameVideo = { onRenameVideo(video) },
                        onDeleteVideo = { onDeleteVideo(video) },
                        onInspectVideo = { onInspectVideo(video) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxLibraryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String?,
    onActionClick: (() -> Unit)?
) {
    val onyxTheme = LocalOnyxThemeState.current
    val primaryContent = contrastContentColor(onyxTheme.accentColor)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(onyxTheme.glassElevatedColor)
                    .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(28.dp)
                )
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
                fontSize = 13.5.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.accentColor)
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = 18.dp, vertical = 11.dp)
                        .testTag("library_empty_action_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = primaryContent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = actionLabel,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = primaryContent
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxPlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    val primaryContent = contrastContentColor(onyxTheme.accentColor)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = onyxTheme.modalSurfaceColor,
        title = {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text("Playlist name", color = TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = onyxTheme.accentColor,
                    unfocusedBorderColor = onyxTheme.dockBorderColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = onyxTheme.accentColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = nameInput.trim()
                    if (trimmed.isNotEmpty()) onConfirm(trimmed)
                },
                enabled = nameInput.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = onyxTheme.accentColor,
                    contentColor = primaryContent
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnyxAddToPlaylistBottomSheet(
    targetUris: List<String>,
    playlists: List<VideoPlaylist>,
    onTogglePlaylist: (playlistId: String) -> Unit,
    onCreateAndAddPlaylist: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isCreatingInline by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    val primaryContent = contrastContentColor(onyxTheme.accentColor)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = onyxTheme.modalSurfaceColor,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("add_to_playlist_bottom_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add to Playlist",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = if (targetUris.size == 1) "1 video selected" else "${targetUris.size} videos selected",
                        fontSize = 12.5.sp,
                        color = TextSecondary
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("add_to_playlist_done_button")
                ) {
                    Text(
                        text = "Done",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = onyxTheme.accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // "+ New Playlist" quick create & add row
            if (!isCreatingInline) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, RoundedCornerShape(14.dp))
                        .clickable { isCreatingInline = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("add_to_playlist_new_row")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.accentColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = onyxTheme.accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "+ New Playlist",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = TextPrimary
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("Enter playlist name", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = onyxTheme.accentColor,
                            unfocusedBorderColor = onyxTheme.dockBorderColor,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = onyxTheme.accentColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inline_new_playlist_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = {
                                newPlaylistName = ""
                                isCreatingInline = false
                            }
                        ) {
                            Text("Cancel", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                val trimmed = newPlaylistName.trim()
                                if (trimmed.isNotEmpty()) {
                                    onCreateAndAddPlaylist(trimmed)
                                    newPlaylistName = ""
                                    isCreatingInline = false
                                }
                            },
                            enabled = newPlaylistName.trim().isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = onyxTheme.accentColor,
                                contentColor = primaryContent
                            ),
                            modifier = Modifier.testTag("inline_create_and_add_button")
                        ) {
                            Text("Create & Add", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (playlists.isEmpty()) {
                Text(
                    text = "No playlists yet. Create one above to add this video immediately.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 14.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(
                        items = playlists,
                        key = { it.id },
                        contentType = { "add_to_playlist_row" }
                    ) { playlist ->
                        val existingSet = remember(playlist.videoUris) { playlist.videoUris.toSet() }
                        val allContained = targetUris.isNotEmpty() && targetUris.all { it in existingSet }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (allContained) onyxTheme.activeTabPillColor else Color.Transparent
                                )
                                .clickable { onTogglePlaylist(playlist.id) }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("add_to_playlist_item_${playlist.id}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(onyxTheme.badgeFillColor)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = if (allContained) onyxTheme.accentColor else TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (playlist.videoUris.size == 1) "1 video" else "${playlist.videoUris.size} videos",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }

                            if (allContained) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "In Playlist",
                                    tint = onyxTheme.accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .border(1.5.dp, TextMuted.copy(alpha = 0.65f), CircleShape)
                                )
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
private fun OnyxAddVideosToPlaylistSheet(
    playlist: VideoPlaylist,
    allVideos: List<VideoItem>,
    onConfirmAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedUris by remember(playlist.id) { mutableStateOf<Set<String>>(emptySet()) }
    val existingUris = remember(playlist.videoUris) { playlist.videoUris.toSet() }
    val primaryContent = contrastContentColor(onyxTheme.accentColor)

    val filteredVideos = remember(allVideos, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            allVideos
        } else {
            allVideos.filter { video ->
                video.title.contains(q, ignoreCase = true) ||
                    video.bucketName.contains(q, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = onyxTheme.modalSurfaceColor,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("add_videos_to_playlist_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add Videos",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = playlist.name,
                        fontSize = 12.5.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { onConfirmAdd(selectedUris.toList()) },
                    enabled = selectedUris.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = onyxTheme.accentColor,
                        contentColor = primaryContent
                    ),
                    modifier = Modifier.testTag("confirm_add_videos_button")
                ) {
                    Text(
                        text = if (selectedUris.isEmpty()) "Add" else "Add (${selectedUris.size})",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search device videos...", color = TextMuted, fontSize = 13.5.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Search",
                                tint = TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = onyxTheme.accentColor,
                    unfocusedBorderColor = onyxTheme.dockBorderColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = onyxTheme.accentColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_videos_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = onyxTheme.dockBorderColor.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(6.dp))

            if (filteredVideos.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "No device videos found." else "No matching videos.",
                        fontSize = 13.5.sp,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    items(
                        items = filteredVideos,
                        key = { it.uri.toString() },
                        contentType = { "add_video_picker_row" }
                    ) { video ->
                        val uriStr = video.uri.toString()
                        val alreadyInPlaylist = uriStr in existingUris
                        val isSelected = uriStr in selectedUris

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) onyxTheme.activeTabPillColor else Color.Transparent
                                )
                                .clickable(enabled = !alreadyInPlaylist) {
                                    selectedUris = if (isSelected) {
                                        selectedUris - uriStr
                                    } else {
                                        selectedUris + uriStr
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .testTag("picker_video_${video.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(onyxTheme.badgeFillColor)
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
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                    color = if (alreadyInPlaylist) TextMuted else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${video.formattedDuration} • ${video.bucketName}",
                                    fontSize = 11.5.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (alreadyInPlaylist) {
                                Text(
                                    text = "Added",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextMuted,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            } else if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = onyxTheme.accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .border(1.5.dp, TextMuted.copy(alpha = 0.65f), CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
