package com.example.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import com.example.ui.components.OnyxSwitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.model.AspectRatioMode
import com.example.model.DecoderMode
import com.example.model.VideoBookmark
import com.example.model.VideoDisplaySettings
import com.example.model.VideoItem
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import java.util.Locale
import kotlin.math.roundToInt

private data class PowerGridItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeText: String? = null,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorePowerGridRightDrawer(
    activeDecoder: DecoderMode = DecoderMode.HW_PLUS,
    playbackSpeed: Float = 1.0f,
    aspectRatioMode: AspectRatioMode,
    longPressSpeedMultiplier: Float,
    displaySettings: VideoDisplaySettings,
    bookmarkCount: Int,
    chapterCount: Int = 0,
    isBackgroundPlay: Boolean = false,
    statsForNerdsEnabled: Boolean = false,
    onSelectDecoder: (DecoderMode) -> Unit = {},
    onCycleAspectRatio: () -> Unit,
    onOpenPlaybackSpeed: () -> Unit = {},
    onCycleLongPressSpeed: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSubtitleStyle: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenCustomizeRibbon: () -> Unit = {},
    onOpenDisplaySettings: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenChapters: () -> Unit = {},
    onLockInVault: () -> Unit = {},
    onOpenNetworkStream: () -> Unit,
    onOpenMediaInfo: () -> Unit,
    onShareCurrentVideo: () -> Unit,
    onCutSnapshot: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenControlsGestures: () -> Unit,
    onToggleAbRepeat: () -> Unit = {},
    onOpenAudioBoost: () -> Unit = {},
    onToggleBackgroundPlay: (Boolean) -> Unit = {},
    onToggleVideoDisplay: (Boolean) -> Unit,
    onToggleShortcutsRibbon: (Boolean) -> Unit,
    onToggleStatsForNerds: (Boolean) -> Unit = {},
    onClose: () -> Unit
) {
    val gridTools = remember(aspectRatioMode, playbackSpeed) {
        listOf(
            PowerGridItem(
                id = "aspect_ratio",
                label = "Aspect Ratio",
                icon = Icons.Default.AspectRatio,
                badgeText = aspectRatioMode.badge,
                onClick = onCycleAspectRatio
            ),
            PowerGridItem(
                id = "playback_speed",
                label = "Speed",
                icon = Icons.Default.Speed,
                badgeText = String.format(Locale.US, "%.1fx", playbackSpeed),
                onClick = onOpenPlaybackSpeed
            ),
            PowerGridItem(
                id = "display_settings",
                label = "Display",
                icon = Icons.Default.Tune,
                onClick = onOpenDisplaySettings
            ),
            PowerGridItem(
                id = "playlists",
                label = "Playlists",
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                onClick = onOpenPlaylists
            ),
            PowerGridItem(
                id = "network_stream",
                label = "Stream",
                icon = Icons.Default.Link,
                onClick = onOpenNetworkStream
            ),
            PowerGridItem(
                id = "information",
                label = "File Info",
                icon = Icons.Default.Info,
                onClick = onOpenMediaInfo
            ),
            PowerGridItem(
                id = "share",
                label = "Share",
                icon = Icons.Default.Share,
                onClick = onShareCurrentVideo
            ),
            PowerGridItem(
                id = "equalizer",
                label = "Equalizer",
                icon = Icons.Default.Equalizer,
                onClick = onOpenEqualizer
            ),
            PowerGridItem(
                id = "sleep_timer",
                label = "Sleep Timer",
                icon = Icons.Default.Timer,
                onClick = onOpenSleepTimer
            ),
            PowerGridItem(
                id = "ab_repeat",
                label = "Loop / A-B",
                icon = Icons.Default.Refresh,
                onClick = onToggleAbRepeat
            ),
            PowerGridItem(
                id = "audio_boost",
                label = "Audio Boost",
                icon = Icons.Default.FastForward,
                onClick = onOpenAudioBoost
            ),
            PowerGridItem(
                id = "customize_ribbon",
                label = "Customize",
                icon = Icons.Default.Tune,
                onClick = onOpenCustomizeRibbon
            )
        )
    }

    val actionListItems = remember(bookmarkCount, chapterCount) {
        buildList {
            if (chapterCount > 0) {
                add(
                    PowerGridItem(
                        id = "power_grid_chapters",
                        label = "Chapters ($chapterCount)",
                        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                        onClick = onOpenChapters
                    )
                )
            }
            add(
                PowerGridItem(
                    id = "power_grid_bookmark",
                    label = if (bookmarkCount > 0) "Bookmarks ($bookmarkCount)" else "Bookmarks",
                    icon = Icons.Default.Bookmark,
                    onClick = onOpenBookmarks
                )
            )
            add(
                PowerGridItem(
                    id = "power_grid_controls_gestures",
                    label = "Controls & Gestures",
                    icon = Icons.Default.TouchApp,
                    onClick = onOpenControlsGestures
                )
            )
            add(
                PowerGridItem(
                    id = "power_grid_lock_vault",
                    label = "Lock in Vault",
                    icon = Icons.Default.Lock,
                    onClick = onLockInVault
                )
            )
        }
    }

    val gridRows = remember(gridTools) { gridTools.chunked(4) }

    OnyxPlayerSideDrawer(
        title = "Tools",
        onDismiss = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("more_power_grid_drawer")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            item(key = "tools_top_grid") {
                // 1. 4-COLUMN GRID OF CIRCULAR OUTLINE BUTTONS (full-width balanced columns so labels never truncate)
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    gridRows.forEach { rowTools ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowTools.forEach { tool ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { tool.onClick() }
                                        .padding(vertical = 4.dp)
                                        .testTag("power_grid_${tool.id}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = tool.icon,
                                                contentDescription = tool.label,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        if (tool.badgeText != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(Color.White)
                                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = tool.badgeText,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 7.sp,
                                                    color = Color.Black
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = tool.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(4 - rowTools.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)
            }

            item(key = "tools_toggles_section") {
                // 2. BORDERLESS TOGGLE ROWS FOR BACKGROUND AUDIO PLAY, QUICK SHORTCUTS RIBBON & VIDEO DISPLAY
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "Background Audio Play",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    OnyxSwitch(
                        checked = isBackgroundPlay,
                        onCheckedChange = onToggleBackgroundPlay,
                        modifier = Modifier.testTag("switch_background_audio_play")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "Quick Shortcuts Ribbon",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    OnyxSwitch(
                        checked = displaySettings.showQuickShortcutsRibbon,
                        onCheckedChange = onToggleShortcutsRibbon,
                        modifier = Modifier.testTag("switch_shortcuts_ribbon")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "Video Display",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    OnyxSwitch(
                        checked = displaySettings.videoDisplayEnabled,
                        onCheckedChange = onToggleVideoDisplay,
                        modifier = Modifier.testTag("switch_video_display")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "Stats for Nerds",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    OnyxSwitch(
                        checked = statsForNerdsEnabled,
                        onCheckedChange = onToggleStatsForNerds,
                        modifier = Modifier.testTag("switch_stats_for_nerds")
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.6.dp)
            }

            // 3. CLEAN BORDERLESS ACTION LIST BELOW TOGGLES WITH STABLE KEY = { it.id }
            items(
                items = actionListItems,
                key = { it.id }
            ) { actionItem ->
                PopoverActionRow(
                    icon = actionItem.icon,
                    label = actionItem.label,
                    testTag = actionItem.id,
                    onClick = actionItem.onClick
                )
            }
        }
    }
}

@Composable
private fun PopoverActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun DisplaySettingsRightDrawer(
    settings: VideoDisplaySettings,
    onUpdate: ((VideoDisplaySettings) -> VideoDisplaySettings) -> Unit,
    onResetColors: () -> Unit,
    onClose: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent

    OnyxPlayerSideDrawer(
        title = "Display & Color",
        onDismiss = onClose,
        headerActions = {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable { onResetColors() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("reset_colors_button")
            ) {
                Text(
                    text = "Reset",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 11.sp,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        modifier = Modifier.testTag("display_settings_drawer")
    ) {
        // 1. Video Color Filter Sliders (borderless directly on drawer scrim)
        Text(
            text = "COLOR CALIBRATION",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )

        FilterSliderRow(
            label = "Brightness",
            valueText = String.format(Locale.US, "%+.0f", settings.brightnessOffset),
            value = settings.brightnessOffset,
            range = -50f..50f,
            accentColor = accentColor,
            onValueChange = { v -> onUpdate { it.copy(brightnessOffset = v) } }
        )
        FilterSliderRow(
            label = "Contrast",
            valueText = "${settings.contrastPercent.roundToInt()}%",
            value = settings.contrastPercent,
            range = 50f..150f,
            accentColor = accentColor,
            onValueChange = { v -> onUpdate { it.copy(contrastPercent = v) } }
        )
        FilterSliderRow(
            label = "Saturation",
            valueText = "${settings.saturationPercent.roundToInt()}%",
            value = settings.saturationPercent,
            range = 0f..200f,
            accentColor = accentColor,
            onValueChange = { v -> onUpdate { it.copy(saturationPercent = v) } }
        )
        FilterSliderRow(
            label = "Warmth / Night Tint",
            valueText = "${settings.warmthTint.roundToInt()}%",
            value = settings.warmthTint,
            range = 0f..100f,
            accentColor = accentColor,
            onValueChange = { v -> onUpdate { it.copy(warmthTint = v) } }
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)

        // 2. Video Geometry (Mirror Horizontally + Rotate Canvas 0/90/180/270)
        Text(
            text = "VIDEO GEOMETRY",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Flip,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Mirror Horizontally",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 14.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
            OnyxSwitch(
                checked = settings.mirrorHorizontally,
                onCheckedChange = { m -> onUpdate { it.copy(mirrorHorizontally = m) } }
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.RotateRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.80f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Rotate Video Canvas",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 14.sp,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(0, 90, 180, 270).forEach { deg ->
                val active = settings.canvasRotationDeg == deg
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(
                            if (active) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f)
                        )
                        .border(
                            width = if (active) 1.dp else 0.75.dp,
                            color = if (active) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.15f),
                            shape = CircleShape
                        )
                        .clickable { onUpdate { it.copy(canvasRotationDeg = deg) } }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "${deg}°",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (active) Color.White else Color.White.copy(alpha = 0.82f)
                    )
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)

        // 3. HUD Elements Visibility
        Text(
            text = "HUD TELEMETRY",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Text(
                text = "Show Battery % & Local Clock",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 14.sp,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            OnyxSwitch(
                checked = settings.showBatteryAndClock,
                onCheckedChange = { b -> onUpdate { it.copy(showBatteryAndClock = b) } }
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Text(
                text = "Show Remaining Time on Timeline",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 14.sp,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            OnyxSwitch(
                checked = settings.showRemainingTimeOnTimeline,
                onCheckedChange = { r -> onUpdate { it.copy(showRemainingTimeOnTimeline = r) } }
            )
        }
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.86f)
            )
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.20f)
            )
        )
    }
}

@Composable
fun PlaylistsQueueRightDrawer(
    queue: List<VideoItem>,
    currentVideo: VideoItem?,
    onSelectVideo: (VideoItem) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClose: () -> Unit,
    folderLabel: String = "Playlist"
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    val cleanLabel = folderLabel.ifBlank { "Playlist" }
    val headerTitle = if (cleanLabel.equals("Playlist", ignoreCase = true)) {
        "Playlist"
    } else {
        cleanLabel
    }
    val listState = rememberLazyListState()
    val currentUri = currentVideo?.uri

    LaunchedEffect(Unit) {
        if (currentUri != null && queue.isNotEmpty()) {
            val activeIdx = queue.indexOfFirst { it.uri == currentUri }
            if (activeIdx >= 0) {
                listState.scrollToItem((activeIdx - 1).coerceAtLeast(0))
            }
        }
    }

    OnyxPlayerSideDrawer(
        title = headerTitle,
        onDismiss = onClose,
        useLazyContainer = true,
        headerActions = {
            if (queue.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${queue.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        },
        modifier = Modifier.testTag("playlists_queue_drawer")
    ) {
        if (queue.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Text(
                    text = "No videos in this folder",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.62f)
                )
            }
        } else {
            val lastIndex = queue.lastIndex
            val canRemove = queue.size > 1
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("playlists_queue_lazy_column")
            ) {
                itemsIndexed(
                    items = queue,
                    key = { index, item -> "${item.uri}_$index" },
                    contentType = { _, _ -> "playlist_row" }
                ) { index, item ->
                    PlaylistQueueRowItem(
                        item = item,
                        index = index,
                        lastIndex = lastIndex,
                        isCurrent = item.uri == currentUri,
                        canRemove = canRemove,
                        accentColor = accentColor,
                        onSelectVideo = onSelectVideo,
                        onMoveItem = onMoveItem,
                        onRemoveItem = onRemoveItem
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistQueueRowItem(
    item: VideoItem,
    index: Int,
    lastIndex: Int,
    isCurrent: Boolean,
    canRemove: Boolean,
    accentColor: Color,
    onSelectVideo: (VideoItem) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit
) {
    val metaSubtitle = remember(item.durationMs, item.resolutionBadge) {
        "${formatDuration(item.durationMs)} • ${item.resolutionBadge}"
    }
    val rowShape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(
                if (isCurrent) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f)
            )
            .border(
                width = if (isCurrent) 1.dp else 0.6.dp,
                color = if (isCurrent) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                shape = rowShape
            )
            .clickable { onSelectVideo(item) }
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = null,
            tint = if (isCurrent) accentColor else Color.White.copy(alpha = 0.60f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metaSubtitle,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                color = if (isCurrent) accentColor else Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = { if (index > 0) onMoveItem(index, index - 1) },
            enabled = index > 0,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ArrowUpward,
                contentDescription = "Move Up",
                tint = if (index > 0) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f),
                modifier = Modifier.size(15.dp)
            )
        }
        IconButton(
            onClick = { if (index < lastIndex) onMoveItem(index, index + 1) },
            enabled = index < lastIndex,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ArrowDownward,
                contentDescription = "Move Down",
                tint = if (index < lastIndex) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f),
                modifier = Modifier.size(15.dp)
            )
        }
        if (canRemove) {
            IconButton(
                onClick = { onRemoveItem(index) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Remove from Queue",
                    tint = NocturneCoral.copy(alpha = 0.88f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
fun BookmarksRightDrawer(
    currentPositionMs: Long,
    bookmarks: List<VideoBookmark>,
    onAddBookmark: (String) -> Unit,
    onSeekToBookmark: (Long) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onClose: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    var noteInput by remember { mutableStateOf("") }

    OnyxPlayerSideDrawer(
        title = "Bookmarks",
        onDismiss = onClose,
        headerActions = {
            if (bookmarks.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${bookmarks.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        },
        modifier = Modifier.testTag("bookmarks_right_drawer")
    ) {
        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            placeholder = {
                Text(
                    text = "Optional scene note (e.g. Key Scene)",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 13.sp
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor.copy(alpha = 0.85f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedContainerColor = Color.White.copy(alpha = 0.06f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = accentColor
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onAddBookmark(noteInput)
                noteInput = ""
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = contrastContentColor(accentColor)
            ),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("add_bookmark_button")
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Add at ${formatDuration(currentPositionMs)}",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)

        Text(
            text = "SAVED BOOKMARKS (${bookmarks.size})",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )

        if (bookmarks.isEmpty()) {
            Text(
                text = "No bookmarks saved for this video yet. Tap above to mark the current scene.",
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 12.5.sp,
                color = Color.White.copy(alpha = 0.58f),
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            bookmarks.forEach { bm ->
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.12f), rowShape)
                        .clickable { onSeekToBookmark(bm.positionMs) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f))
                            .border(0.6.dp, accentColor.copy(alpha = 0.50f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = formatDuration(bm.positionMs),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = bm.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDeleteBookmark(bm.id) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Bookmark",
                            tint = NocturneCoral.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaInformationRightDrawer(
    video: VideoItem?,
    videoWidth: Int,
    videoHeight: Int,
    activeDecoder: DecoderMode,
    audioTracks: List<com.example.model.TrackItem>,
    videoDecoderDisplay: String = "--",
    audioDecoderDisplay: String = "--",
    onClose: () -> Unit
) {
    OnyxPlayerSideDrawer(
        title = "Media & Codec Inspector",
        onDismiss = onClose,
        modifier = Modifier.testTag("media_info_right_drawer")
    ) {
        if (video != null) {
            val gcd = gcd(videoWidth.coerceAtLeast(1), videoHeight.coerceAtLeast(1))
            val ratioStr = "${videoWidth / gcd}:${videoHeight / gcd}"
            val primaryAudio = audioTracks.firstOrNull { it.isSelected } ?: audioTracks.firstOrNull()

            InspectorSection(title = "FILE & STORAGE", showTopDivider = false) {
                InspectorRow("Filename", video.displayName)
                InspectorRow("Folder", video.bucketName)
                InspectorRow("Size", "${formatFileSize(video.sizeBytes)} (${video.sizeBytes} bytes)")
                InspectorRow("Full Path", video.path)
            }

            InspectorSection(title = "VIDEO STREAM", showTopDivider = true) {
                InspectorRow("Active Engine", "${activeDecoder.badge} (${activeDecoder.label})")
                InspectorRow("Video Decoder", videoDecoderDisplay.ifBlank { "--" })
                InspectorRow("Resolution", "${videoWidth} × ${videoHeight} (${video.resolutionBadge})")
                InspectorRow("Aspect Ratio", ratioStr)
                InspectorRow("Frame Rate", "${video.frameRate.roundToInt()} fps")
                InspectorRow("Container", video.mimeType)
                InspectorRow("Duration", formatDuration(video.durationMs))
            }

            InspectorSection(title = "AUDIO STREAM", showTopDivider = true) {
                InspectorRow("Track", primaryAudio?.label ?: "Primary Embedded Stereo")
                InspectorRow("Audio Decoder", audioDecoderDisplay.ifBlank { "--" })
                InspectorRow("Codec / Channels", primaryAudio?.codecInfo ?: "AAC • Stereo 2.0 • 48kHz")
            }
        }
    }
}

@Composable
private fun InspectorSection(
    title: String,
    showTopDivider: Boolean,
    content: @Composable () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (showTopDivider) {
            HorizontalDivider(
                color = Color.White.copy(alpha = 0.10f),
                thickness = 0.6.dp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f),
            modifier = Modifier.padding(bottom = 4.dp)
        )
        content()
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.60f),
            modifier = Modifier.width(102.dp)
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.94f),
            modifier = Modifier.weight(1f)
        )
    }
}

private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
