package com.example.ui.toolkit

import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomStreamEntry
import com.example.data.NetworkStreamThumbnail
import com.example.model.DecoderMode
import com.example.model.MediaManagerFilter
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.VideoPlaylist
import com.example.model.WatchStatus
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.player.buildCustomStreamHeaders
import com.example.ui.theme.contrastContentColor

// ============================================================================
// NETWORK STREAM MANAGER HUB SCREEN
// ============================================================================

@Composable
fun NetworkStreamHubScreen(
    recentStreams: List<CustomStreamEntry>,
    favoriteStreamUris: Set<String>,
    hwPlusNetworkDefault: Boolean,
    onToggleHwPlusNetworkDefault: (Boolean) -> Unit,
    onPlayStream: (String, String, DecoderMode, Map<String, String>) -> Unit,
    onToggleFavoriteStream: (String) -> Unit,
    onRemoveStream: (String) -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    val clipboardManager = LocalClipboardManager.current
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var showAdvancedHeaders by remember { mutableStateOf(false) }
    var userAgentInput by remember { mutableStateOf("") }
    var refererInput by remember { mutableStateOf("") }
    var selectedDecoder by remember(hwPlusNetworkDefault) {
        mutableStateOf(if (hwPlusNetworkDefault) DecoderMode.HW_PLUS else DecoderMode.SW)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("network_stream_hub_screen")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(NocturneCardElevated)
                    .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "(DIRECT URL • .M3U8 • .MP4 • .MKV • .WEBM)",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = NocturneCyan
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Direct Stream URL") },
                    placeholder = {
                        Text(
                            text = "Paste direct .mp4 / .m3u8 / .mkv / .webm URL",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (urlInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { urlInput = "" },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear URL",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val clipText = clipboardManager.getText()?.text?.trim()
                                    if (!clipText.isNullOrBlank()) {
                                        urlInput = clipText
                                    }
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("paste_stream_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = "Paste URL",
                                    tint = NocturneCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NocturneBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("network_stream_url_field")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Custom Stream Title (Optional)") },
                    placeholder = {
                        Text(
                            text = "Leave blank to auto-detect video title",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = NocturneBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                val configuredHeaderCount = (if (userAgentInput.isNotBlank()) 1 else 0) +
                    (if (refererInput.isNotBlank()) 1 else 0)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NocturneCard)
                        .border(1.dp, NocturneBorder, RoundedCornerShape(12.dp))
                        .clickable { showAdvancedHeaders = !showAdvancedHeaders }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("network_stream_advanced_headers_toggle")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Advanced Headers (Optional)",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        if (configuredHeaderCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.2f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = configuredHeaderCount.toString(),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = accent
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = if (showAdvancedHeaders) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showAdvancedHeaders) "Collapse advanced headers" else "Expand advanced headers",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showAdvancedHeaders,
                    enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        OutlinedTextField(
                            value = userAgentInput,
                            onValueChange = { userAgentInput = it },
                            label = { Text("User-Agent") },
                            placeholder = {
                                Text(
                                    text = "Leave blank to use default browser User-Agent",
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = NocturneBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("network_stream_user_agent_field")
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = refererInput,
                            onValueChange = { refererInput = it },
                            label = { Text("Referer") },
                            placeholder = {
                                Text(
                                    text = "https://example.com/",
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = NocturneBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("network_stream_referer_field")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent)
                        .clickable {
                            if (urlInput.isNotBlank()) {
                                val customHeaders = buildCustomStreamHeaders(
                                    userAgent = userAgentInput,
                                    referer = refererInput
                                )
                                onPlayStream(urlInput, titleInput, selectedDecoder, customHeaders)
                            }
                        }
                        .padding(vertical = 12.dp)
                        .testTag("launch_network_stream_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = onAccentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Play Stream",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = onAccentColor
                    )
                }
            }
        }

        item {
            Text(
                text = "RECENT & FAVORITE NETWORK STREAMS (${recentStreams.size})",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = TextMuted
            )
        }

        if (recentStreams.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NocturneCard)
                        .padding(20.dp)
                ) {
                    Text(
                        text = "No custom network streams saved yet. Launch any YouTube, HLS, or direct video URL above to save it to your history.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(recentStreams, key = { it.uriString }) { entry ->
                val isFav = entry.uriString in favoriteStreamUris
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NocturneCard)
                        .border(
                            width = 1.dp,
                            color = if (isFav) NocturneAmber.copy(alpha = 0.6f) else NocturneBorder,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            onPlayStream(entry.uriString, entry.title, selectedDecoder, emptyMap())
                        }
                        .padding(10.dp)
                        .testTag("recent_stream_card")
                ) {
                    // Left: 84.dp x 48.dp rounded (8.dp) video thumbnail
                    NetworkStreamThumbnail(
                        entry = entry,
                        modifier = Modifier
                            .width(84.dp)
                            .height(48.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Center: Actual video title + URL in muted grey underneath
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.uriString,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Right: Favorite star button (☆ / ★) and Delete (🗑) button
                    IconButton(
                        onClick = { onToggleFavoriteStream(entry.uriString) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite Stream",
                            tint = if (isFav) NocturneAmber else TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { onRemoveStream(entry.uriString) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove Stream",
                            tint = NocturneCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// MEDIA MANAGER (STORAGE ANALYZER) SCREEN
// ============================================================================

@Composable
fun MediaManagerScreen(
    allVideos: List<VideoItem>,
    onPlayVideo: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onMoveToVault: (VideoItem) -> Unit,
    thumbnailContent: @Composable (VideoItem, Modifier) -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack
    var activeFilter by remember { mutableStateOf(MediaManagerFilter.LARGE_VIDEOS) }

    val totalBytes = allVideos.sumOf { it.sizeBytes }.coerceAtLeast(1L)
    val largeVideos = remember(allVideos) {
        allVideos.filter { it.sizeBytes >= 500_000_000L }.sortedByDescending { it.sizeBytes }
    }
    val unwatchedVideos = remember(allVideos) {
        allVideos.filter { it.watchStatus == WatchStatus.UNWATCHED }
    }
    val completedVideos = remember(allVideos) {
        allVideos.filter { it.watchStatus == WatchStatus.WATCHED || it.progressFraction >= 0.95f }
    }
    val duplicateVideos = remember(allVideos) {
        val groupedByDurationSize = allVideos.groupBy { (it.durationMs / 1000L) to (it.sizeBytes / 1024L) }
        groupedByDurationSize.values.filter { it.size > 1 }.flatten()
    }

    val displayedVideos = when (activeFilter) {
        MediaManagerFilter.LARGE_VIDEOS -> largeVideos
        MediaManagerFilter.UNWATCHED_VIDEOS -> unwatchedVideos
        MediaManagerFilter.COMPLETED_VIDEOS -> completedVideos
        MediaManagerFilter.POTENTIAL_DUPLICATES -> duplicateVideos
    }

    val largeFraction = (largeVideos.sumOf { it.sizeBytes }.toFloat() / totalBytes.toFloat()).coerceIn(0.1f, 0.85f)
    val completedFraction = (completedVideos.sumOf { it.sizeBytes }.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 1f - largeFraction)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_manager_screen")
    ) {
        // Visual Storage Breakdown Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(NocturneCardElevated)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "STORAGE ANALYZER BREAKDOWN",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NocturneEmerald
                    )
                    Text(
                        text = formatFileSize(totalBytes),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = TextPrimary
                    )
                }
                Icon(
                    imageVector = Icons.Default.CleaningServices,
                    contentDescription = null,
                    tint = NocturneCyan,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Multi-Segment Storage Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(if (onyxTheme.isLightTheme) Color(0x22111318) else Color.White.copy(alpha = 0.1f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(largeFraction)
                        .background(NocturneCoral)
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(completedFraction.coerceAtLeast(0.08f))
                        .background(NocturneEmerald)
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight((1f - largeFraction - completedFraction).coerceAtLeast(0.1f))
                        .background(NocturneCyan)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "● Large (>500MB): ${largeVideos.size}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = NocturneCoral
                )
                Text(
                    text = "● Completed: ${completedVideos.size}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = NocturneEmerald
                )
                Text(
                    text = "● Duplicates: ${duplicateVideos.size}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = NocturneAmber
                )
            }
        }

        // Filter Tabs
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            MediaManagerFilter.entries.forEach { tab ->
                val active = activeFilter == tab
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) accent else NocturneCard)
                        .border(1.dp, if (active) NocturneCyan else NocturneBorder, CircleShape)
                        .clickable { activeFilter = tab }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("media_manager_tab_${tab.name.lowercase()}")
                ) {
                    Text(
                        text = tab.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (active) onAccentColor else TextPrimary
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(displayedVideos, key = { it.uri.toString() }) { video ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NocturneCard)
                        .border(1.dp, NocturneBorder, RoundedCornerShape(16.dp))
                        .clickable { onPlayVideo(video) }
                        .padding(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NocturneCardElevated)
                    ) {
                        thumbnailContent(video, Modifier.fillMaxSize())
                    }
                    Spacer(modifier = Modifier.width(12.dp))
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
                            text = "${formatFileSize(video.sizeBytes)} • ${formatDuration(video.durationMs)} • ${video.resolutionBadge}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = NocturneCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NocturneCardElevated)
                                    .clickable { onToggleWatched(video) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (video.watchStatus == WatchStatus.WATCHED) "Mark Unwatched" else "Mark Watched",
                                    fontSize = 10.sp,
                                    color = NocturneEmerald
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NocturneCardElevated)
                                    .clickable { onMoveToVault(video) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Move to Vault",
                                    fontSize = 10.sp,
                                    color = NocturneAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// BACKGROUND MUSIC MODE (AUDIO-ONLY QUEUE PLAYER)
// ============================================================================

@Composable
fun BackgroundMusicModeScreen(
    folders: List<VideoFolder>,
    playlists: List<VideoPlaylist>,
    allVideos: List<VideoItem>,
    isBackgroundPlayEnabled: Boolean,
    onToggleBackgroundPlay: () -> Unit,
    onPlayAudioQueue: (List<VideoItem>) -> Unit
) {
    val accent = LocalNocturneAccent.current
    val onyxTheme = LocalOnyxThemeState.current
    val onAccentColor = if (onyxTheme.isLightTheme) contrastContentColor(accent) else OledBlack

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("music_mode_screen")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                NocturneCardElevated,
                                if (onyxTheme.isLightTheme) onyxTheme.glassSurfaceColor else Color(0xFF1A1428)
                            )
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = NocturneCyan,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Background Audio Music Mode",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Stream any folder or playlist as a pure audio queue in the bottom mini-player",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
                com.example.ui.components.OnyxSwitch(
                    checked = isBackgroundPlayEnabled,
                    onCheckedChange = { onToggleBackgroundPlay() }
                )
            }
        }

        item {
            Text(
                text = "PLAY FOLDER AS AUDIO QUEUE",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NocturneCyan
            )
        }

        items(folders, key = { it.bucketId }) { folder ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(NocturneCard)
                    .border(1.dp, NocturneBorder, RoundedCornerShape(16.dp))
                    .clickable { onPlayAudioQueue(folder.videos) }
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = folder.name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${folder.videoCount} audio streams",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Listen",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = onAccentColor
                    )
                }
            }
        }

        if (playlists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "PLAY PLAYLIST AS AUDIO QUEUE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }

            items(playlists, key = { it.id }) { pl ->
                val map = allVideos.associateBy { it.uri.toString() }
                val tracks = pl.videoUris.mapNotNull { map[it] }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NocturneCard)
                        .border(1.dp, NocturneBorder, RoundedCornerShape(16.dp))
                        .clickable(enabled = tracks.isNotEmpty()) { onPlayAudioQueue(tracks) }
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${tracks.size} tracks",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play Audio",
                        tint = NocturneCyan
                    )
                }
            }
        }
    }
}
