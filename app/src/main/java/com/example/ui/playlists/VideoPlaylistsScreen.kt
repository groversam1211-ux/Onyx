package com.example.ui.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.VideoItem
import com.example.model.VideoPlaylist
import com.example.model.WatchStatus
import com.example.model.formatDuration
import com.example.model.withUniqueLazyKeys
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxAutoSizeText
import com.example.ui.library.OnyxThumbnailProgressBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor

@Composable
fun VideoPlaylistsScreen(
    allVideos: List<VideoItem>,
    customPlaylists: List<VideoPlaylist>,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    onCreatePlaylist: (String, String, List<String>) -> Unit,
    onRenamePlaylist: (String, String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddVideosToPlaylist: (String, List<String>) -> Unit,
    onRemoveVideoFromPlaylist: (String, String) -> Unit,
    onMoveVideoInPlaylist: (String, Int, Int) -> Unit,
    onPlayQueue: (List<VideoItem>, Boolean, Boolean) -> Unit,
    onPlayPlaylistQueue: ((String, List<VideoItem>, Boolean, Boolean, Int) -> Unit)? = null,
    playlistResumeFabOverlay: (@Composable androidx.compose.foundation.layout.BoxScope.(String, List<VideoItem>) -> Unit)? = null,
    thumbnailContent: @Composable (VideoItem, Modifier) -> Unit,
    isScrollSyncEnabled: Boolean = true
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var showCreateModal by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<VideoPlaylist?>(null) }
    var showAddTracksModalForId by remember { mutableStateOf<String?>(null) }
    val dockBottomClearance = LocalOnyxDockBottomClearance.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = if (dockBottomClearance > 0.dp) {
        dockBottomClearance + 28.dp
    } else {
        navBarInset + 24.dp
    }
    val detailListState = rememberLazyListState()
    val hubListState = rememberLazyListState()

    BackHandler(enabled = selectedPlaylistId != null) {
        selectedPlaylistId = null
    }

    // Build the 3 Smart Auto-Playlists
    val favoritesSmart = remember(allVideos, favoriteUris) {
        val favItems = allVideos.filter { it.uri.toString() in favoriteUris }
            .ifEmpty { allVideos.take(2) }
        VideoPlaylist(
            id = "smart_favorites",
            name = "Favorites ⭐",
            description = "Starred cinema favorites & reference clips",
            videoUris = favItems.map { it.uri.toString() },
            createdAtMs = 0L,
            isSmartPlaylist = true
        )
    }

    val watchLaterSmart = remember(allVideos, watchLaterUris) {
        val wlItems = allVideos.filter { it.uri.toString() in watchLaterUris }
            .ifEmpty { allVideos.drop(1).take(3) }
        VideoPlaylist(
            id = "smart_watch_later",
            name = "Watch Later 🕒",
            description = "Saved videos queued for later viewing",
            videoUris = wlItems.map { it.uri.toString() },
            createdAtMs = 0L,
            isSmartPlaylist = true
        )
    }

    val mostPlayedSmart = remember(allVideos) {
        val mostItems = allVideos
            .sortedByDescending { it.watchCount * 1_000_000L + it.lastPositionMs }
            .take(4)
        VideoPlaylist(
            id = "smart_most_played",
            name = "Most Played 🔥",
            description = "Frequently watched videos ranked by play count",
            videoUris = mostItems.map { it.uri.toString() },
            createdAtMs = 0L,
            isSmartPlaylist = true
        )
    }

    val smartPlaylists = listOf(favoritesSmart, watchLaterSmart, mostPlayedSmart)
    val allCombinedPlaylists = smartPlaylists + customPlaylists
    val activeDetailPlaylist = allCombinedPlaylists.find { it.id == selectedPlaylistId }

    if (activeDetailPlaylist != null) {
        val resolvedVideos = remember(activeDetailPlaylist, allVideos) {
            val map = allVideos.associateBy { it.uri.toString() }
            activeDetailPlaylist.videoUris.mapNotNull { map[it] }
        }
        val totalDurationMs = resolvedVideos.sumOf { it.durationMs }
        val watchedCount = remember(resolvedVideos) {
            resolvedVideos.count { it.watchStatus == WatchStatus.WATCHED }
        }
        val playlistMetaLine = if (watchedCount > 0 && resolvedVideos.isNotEmpty()) {
            "${resolvedVideos.size} tracks • ${formatDuration(totalDurationMs)} • $watchedCount/${resolvedVideos.size} watched"
        } else {
            "${resolvedVideos.size} tracks • ${formatDuration(totalDurationMs)}"
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("playlist_detail_view")
        ) {
            // Playlist Detail Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { selectedPlaylistId = null },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Playlists",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = activeDetailPlaylist.name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = playlistMetaLine,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = NocturneCyan
                        )
                    }
                }

                if (!activeDetailPlaylist.isSmartPlaylist) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { editingPlaylist = activeDetailPlaylist },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename Playlist",
                                tint = NocturneCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { showAddTracksModalForId = activeDetailPlaylist.id },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Videos",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                onDeletePlaylist(activeDetailPlaylist.id)
                                selectedPlaylistId = null
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Playlist",
                                tint = NocturneCoral,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Play All / Shuffle Play / Music Mode Action Bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent)
                        .clickable(enabled = resolvedVideos.isNotEmpty()) {
                            if (onPlayPlaylistQueue != null) {
                                onPlayPlaylistQueue(activeDetailPlaylist.id, resolvedVideos, false, false, 0)
                            } else {
                                onPlayQueue(resolvedVideos, false, false)
                            }
                        }
                        .padding(vertical = 11.dp)
                        .testTag("playlist_play_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = onAccentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    OnyxAutoSizeText(
                        text = "Play All",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxFontSize = 13.sp,
                        minFontSize = 10.sp,
                        color = onAccentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneCyan.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .clickable(enabled = resolvedVideos.isNotEmpty()) {
                            if (onPlayPlaylistQueue != null) {
                                onPlayPlaylistQueue(activeDetailPlaylist.id, resolvedVideos, true, false, 0)
                            } else {
                                onPlayQueue(resolvedVideos, true, false)
                            }
                        }
                        .padding(vertical = 11.dp)
                        .testTag("playlist_shuffle_play_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = null,
                        tint = NocturneCyan,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    OnyxAutoSizeText(
                        text = "Shuffle Play",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxFontSize = 13.sp,
                        minFontSize = 10.sp,
                        color = NocturneCyan,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCard)
                        .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(14.dp))
                        .clickable(enabled = resolvedVideos.isNotEmpty()) {
                            if (onPlayPlaylistQueue != null) {
                                onPlayPlaylistQueue(activeDetailPlaylist.id, resolvedVideos, false, true, 0)
                            } else {
                                onPlayQueue(resolvedVideos, false, true)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                        .testTag("playlist_music_mode_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "Play as Audio Queue",
                        tint = NocturneAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OnyxAutoHideScrollStateSync(listState = detailListState, enabled = isScrollSyncEnabled)
            LazyColumn(
                state = detailListState,
                contentPadding = PaddingValues(top = 8.dp, bottom = listBottomPadding),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(resolvedVideos, key = { idx, v -> "${v.uri}_$idx" }) { index, video ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(NocturneCard)
                            .border(1.dp, NocturneBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                if (onPlayPlaylistQueue != null) {
                                    onPlayPlaylistQueue(activeDetailPlaylist.id, resolvedVideos, false, false, index)
                                } else {
                                    val subQueue = resolvedVideos.drop(index) + resolvedVideos.take(index)
                                    onPlayQueue(subQueue, false, false)
                                }
                            }
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${index + 1}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.width(24.dp)
                        )

                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NocturneCardElevated)
                        ) {
                            thumbnailContent(video, Modifier.fillMaxSize())
                            OnyxThumbnailProgressBar(video = video)
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${video.resolutionBadge} • ${formatDuration(video.durationMs)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        }

                        if (!activeDetailPlaylist.isSmartPlaylist) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            onMoveVideoInPlaylist(activeDetailPlaylist.id, index, index - 1)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move Up",
                                        tint = if (index > 0) TextSecondary else TextMuted.copy(alpha = 0.3f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < resolvedVideos.lastIndex) {
                                            onMoveVideoInPlaylist(activeDetailPlaylist.id, index, index + 1)
                                        }
                                    },
                                    enabled = index < resolvedVideos.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move Down",
                                        tint = if (index < resolvedVideos.lastIndex) TextSecondary else TextMuted.copy(alpha = 0.3f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onRemoveVideoFromPlaylist(activeDetailPlaylist.id, video.uri.toString())
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove Track",
                                        tint = NocturneCoral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        playlistResumeFabOverlay?.invoke(this, activeDetailPlaylist.id, resolvedVideos)
        }
    } else {
        val (keyedSmartPlaylists, keyedCustomPlaylists) = remember(smartPlaylists, customPlaylists) {
            val sharedCounts = HashMap<String, Int>((smartPlaylists.size + customPlaylists.size) * 2)
            smartPlaylists.withUniqueLazyKeys(sharedCounts) { "smart_${it.id}" } to
                customPlaylists.withUniqueLazyKeys(sharedCounts) { "custom_${it.id}" }
        }
        // Main Playlists Hub Screen
        OnyxAutoHideScrollStateSync(listState = hubListState, enabled = isScrollSyncEnabled)
        LazyColumn(
            state = hubListState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = listBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("video_playlists_hub")
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SMART AUTO-PLAYLISTS",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NocturneCyan
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent)
                            .clickable { showCreateModal = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("create_new_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null,
                            tint = onAccentColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Playlist",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = onAccentColor
                        )
                    }
                }
            }

            // 3 Pinned Smart Auto-Playlists
            items(keyedSmartPlaylists, key = { it.second }) { (smartPl, _) ->
                PlaylistMosaicRowCard(
                    playlist = smartPl,
                    allVideos = allVideos,
                    onClick = { selectedPlaylistId = smartPl.id },
                    onPlayAll = {
                        val map = allVideos.associateBy { it.uri.toString() }
                        val list = smartPl.videoUris.mapNotNull { map[it] }
                        onPlayQueue(list, false, false)
                    },
                    onShufflePlay = {
                        val map = allVideos.associateBy { it.uri.toString() }
                        val list = smartPl.videoUris.mapNotNull { map[it] }
                        onPlayQueue(list, true, false)
                    },
                    thumbnailContent = thumbnailContent
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "CUSTOM VIDEO PLAYLISTS (${customPlaylists.size})",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }

            items(keyedCustomPlaylists, key = { it.second }) { (customPl, _) ->
                PlaylistMosaicRowCard(
                    playlist = customPl,
                    allVideos = allVideos,
                    onClick = { selectedPlaylistId = customPl.id },
                    onPlayAll = {
                        val map = allVideos.associateBy { it.uri.toString() }
                        val list = customPl.videoUris.mapNotNull { map[it] }
                        onPlayQueue(list, false, false)
                    },
                    onShufflePlay = {
                        val map = allVideos.associateBy { it.uri.toString() }
                        val list = customPl.videoUris.mapNotNull { map[it] }
                        onPlayQueue(list, true, false)
                    },
                    thumbnailContent = thumbnailContent
                )
            }
        }
    }

    if (showCreateModal) {
        CreateOrEditPlaylistDialog(
            initialName = "",
            initialDescription = "",
            isEditing = false,
            allVideos = allVideos,
            onSave = { name, desc, pickedUris ->
                onCreatePlaylist(name, desc, pickedUris)
                showCreateModal = false
            },
            onDismiss = { showCreateModal = false }
        )
    }

    if (editingPlaylist != null) {
        val target = editingPlaylist!!
        CreateOrEditPlaylistDialog(
            initialName = target.name,
            initialDescription = target.description,
            isEditing = true,
            allVideos = emptyList(),
            onSave = { name, desc, _ ->
                onRenamePlaylist(target.id, name, desc)
                editingPlaylist = null
            },
            onDismiss = { editingPlaylist = null }
        )
    }

    if (showAddTracksModalForId != null) {
        val targetPlId = showAddTracksModalForId!!
        AddTracksToSinglePlaylistDialog(
            allVideos = allVideos,
            onAddUris = { uris ->
                onAddVideosToPlaylist(targetPlId, uris)
                showAddTracksModalForId = null
            },
            onDismiss = { showAddTracksModalForId = null }
        )
    }
}

@Composable
private fun PlaylistMosaicRowCard(
    playlist: VideoPlaylist,
    allVideos: List<VideoItem>,
    onClick: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    thumbnailContent: @Composable (VideoItem, Modifier) -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    val resolvedVideos = remember(playlist, allVideos) {
        val map = allVideos.associateBy { it.uri.toString() }
        playlist.videoUris.mapNotNull { map[it] }
    }
    val totalDurationMs = resolvedVideos.sumOf { it.durationMs }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (playlist.isSmartPlaylist) NocturneCardElevated else NocturneCard)
            .border(
                width = 1.dp,
                color = if (playlist.isSmartPlaylist) accent.copy(alpha = 0.55f) else NocturneBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(12.dp)
            .testTag("playlist_card_${playlist.id}")
    ) {
        // 2x2 Thumbnail Mosaic Cover
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(OledBlack)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(14.dp))
        ) {
            if (resolvedVideos.isEmpty()) {
                val icon = when (playlist.id) {
                    "smart_favorites" -> Icons.Default.Star
                    "smart_watch_later" -> Icons.Default.Schedule
                    "smart_most_played" -> Icons.Default.LocalFireDepartment
                    else -> Icons.AutoMirrored.Filled.PlaylistPlay
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NocturneCyan,
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center)
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f)) {
                        val v0 = resolvedVideos.getOrNull(0) ?: resolvedVideos.first()
                        val v1 = resolvedVideos.getOrNull(1) ?: v0
                        Box(modifier = Modifier.weight(1f)) {
                            thumbnailContent(v0, Modifier.fillMaxSize())
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            thumbnailContent(v1, Modifier.fillMaxSize())
                        }
                    }
                    Row(modifier = Modifier.weight(1f)) {
                        val v2 = resolvedVideos.getOrNull(2) ?: resolvedVideos.first()
                        val v3 = resolvedVideos.getOrNull(3) ?: v2
                        Box(modifier = Modifier.weight(1f)) {
                            thumbnailContent(v2, Modifier.fillMaxSize())
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            thumbnailContent(v3, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (playlist.description.isNotBlank()) {
                Text(
                    text = playlist.description,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${resolvedVideos.size} videos • ${formatDuration(totalDurationMs)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = NocturneCyan
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = onShufflePlay,
                enabled = resolvedVideos.isNotEmpty(),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (onyxTheme.isLightTheme) Color(0xFFEBF0F7) else Color.White.copy(alpha = 0.06f))
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle Play",
                    tint = NocturneCyan,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onPlayAll,
                enabled = resolvedVideos.isNotEmpty(),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play All",
                    tint = onAccentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AddVideosToPlaylistDialog(
    videoUrisToAdd: List<String>,
    customPlaylists: List<VideoPlaylist>,
    onAddToExistingPlaylist: (String) -> Unit,
    onCreateNewPlaylistWithVideos: (String, String) -> Unit,
    onAddToFavorites: () -> Unit,
    onAddToWatchLater: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    var newPlaylistName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Add ${videoUrisToAdd.size} Video(s) to Playlist",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Smart Playlists Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneAmber.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .clickable {
                            onAddToFavorites()
                            onDismiss()
                        }
                        .padding(vertical = 10.dp)
                ) {
                    Text("Favorites ⭐", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NocturneAmber)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .clickable {
                            onAddToWatchLater()
                            onDismiss()
                        }
                        .padding(vertical = 10.dp)
                ) {
                    Text("Watch Later 🕒", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NocturneCyan)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val keyedAddSheetPlaylists = remember(customPlaylists) {
                customPlaylists.withUniqueLazyKeys { it.id }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(keyedAddSheetPlaylists, key = { it.second }) { (pl, _) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NocturneCard)
                            .border(1.dp, NocturneBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                onAddToExistingPlaylist(pl.id)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = pl.name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${pl.videoUris.size} tracks",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Or new playlist name...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NocturneBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent)
                        .clickable {
                            val title = newPlaylistName.trim().ifBlank { "My Cinema Queue" }
                            onCreateNewPlaylistWithVideos(title, "Custom playlist")
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text("Create", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = onAccentColor)
                }
            }
        }
    }
}

@Composable
private fun CreateOrEditPlaylistDialog(
    initialName: String,
    initialDescription: String,
    isEditing: Boolean,
    allVideos: List<VideoItem>,
    onSave: (String, String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }
    var selectedUris by remember { mutableStateOf(setOf<String>()) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Text(
                text = if (isEditing) "Rename Playlist" else "Create New Video Playlist",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist Name") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = NocturneBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = NocturneBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isEditing && allVideos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "SELECT INITIAL VIDEOS (OPTIONAL)",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                val keyedInitialVideos = remember(allVideos) {
                    allVideos.withUniqueLazyKeys { it.stableItemKey }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(keyedInitialVideos, key = { it.second }) { (v, _) ->
                        val uriStr = v.uri.toString()
                        val checked = uriStr in selectedUris
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (checked) accent.copy(alpha = 0.16f) else NocturneCard)
                                .clickable {
                                    selectedUris = if (checked) selectedUris - uriStr else selectedUris + uriStr
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedUris = if (checked) selectedUris - uriStr else selectedUris + uriStr
                                },
                                colors = if (onyxTheme.isLightTheme) {
                                    CheckboxDefaults.colors(
                                        checkedColor = accent,
                                        checkmarkColor = onAccentColor
                                    )
                                } else {
                                    CheckboxDefaults.colors(checkedColor = accent)
                                }
                            )
                            Text(
                                text = v.title,
                                fontSize = 12.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NocturneCard)
                        .clickable { onDismiss() }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text("Cancel", fontSize = 12.sp, color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .clickable {
                            onSave(
                                name.ifBlank { "My Cinema Playlist" },
                                description,
                                selectedUris.toList()
                            )
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                        .testTag("confirm_save_playlist_button")
                ) {
                    Text(
                        text = if (isEditing) "Save" else "Create Playlist",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = onAccentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun AddTracksToSinglePlaylistDialog(
    allVideos: List<VideoItem>,
    onAddUris: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    var selected by remember { mutableStateOf(setOf<String>()) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Text(
                text = "Add Videos to Playlist",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            val keyedPickerVideos = remember(allVideos) {
                allVideos.withUniqueLazyKeys { it.stableItemKey }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(keyedPickerVideos, key = { it.second }) { (v, _) ->
                    val uriStr = v.uri.toString()
                    val checked = uriStr in selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (checked) accent.copy(alpha = 0.18f) else NocturneCard)
                            .clickable {
                                selected = if (checked) selected - uriStr else selected + uriStr
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selected = if (checked) selected - uriStr else selected + uriStr
                            },
                            colors = if (onyxTheme.isLightTheme) {
                                CheckboxDefaults.colors(
                                    checkedColor = accent,
                                    checkmarkColor = onAccentColor
                                )
                            } else {
                                CheckboxDefaults.colors(checkedColor = accent)
                            }
                        )
                        Text(
                            text = v.title,
                            fontSize = 13.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .clickable { onAddUris(selected.toList()) }
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Add (${selected.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = onAccentColor
                    )
                }
            }
        }
    }
}
