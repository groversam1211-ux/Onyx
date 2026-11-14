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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.model.EqBand
import com.example.model.EqPreset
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
    onLockInVault: () -> Unit = {},
    onOpenNetworkStream: () -> Unit,
    onOpenMediaInfo: () -> Unit,
    onShareCurrentVideo: () -> Unit,
    onCutSnapshot: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenControlsGestures: () -> Unit,
    onToggleVideoDisplay: (Boolean) -> Unit,
    onToggleShortcutsRibbon: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val gridTools = listOf(
        PowerGridItem(
            id = "aspect_ratio",
            label = "Aspect Ratio",
            icon = Icons.Default.AspectRatio,
            badgeText = aspectRatioMode.badge,
            onClick = onCycleAspectRatio
        ),
        PowerGridItem(
            id = "playback_speed",
            label = "Playback Speed",
            icon = Icons.Default.Speed,
            badgeText = String.format(Locale.US, "%.1fx", playbackSpeed),
            onClick = onOpenPlaybackSpeed
        ),
        PowerGridItem(
            id = "equalizer",
            label = "Equalizer & Boost",
            icon = Icons.Default.Equalizer,
            onClick = onOpenEqualizer
        ),
        PowerGridItem(
            id = "subtitle_style",
            label = "Subtitle Style",
            icon = Icons.Default.Subtitles,
            onClick = onOpenSubtitleStyle
        ),
        PowerGridItem(
            id = "sleep_timer",
            label = "Sleep Timer",
            icon = Icons.Default.Timer,
            onClick = onOpenSleepTimer
        ),
        PowerGridItem(
            id = "customize_ribbon",
            label = "Customize HUD",
            icon = Icons.Default.Tune,
            onClick = onOpenCustomizeRibbon
        )
    )

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = 42.dp, end = 14.dp, bottom = 14.dp)
            .width(280.dp)
            .fillMaxHeight(0.75f)
            .clip(RoundedCornerShape(20.dp))
            .background(onyxTheme.glassSurfaceColor)
            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("more_power_grid_drawer")
    ) {
        // 1. COMPACT HEADER: Title "Player Tools" + small HW / HW+ / SW selector pill + Close (✕)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Player Tools",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = TextPrimary
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF202026))
                        .border(0.6.dp, Color(0xFF34343E), CircleShape)
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                ) {
                    DecoderMode.entries.forEach { mode ->
                        val selected = activeDecoder == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) Color.White else Color.Transparent)
                                .clickable { onSelectDecoder(mode) }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("popover_decoder_${mode.name}")
                        ) {
                            Text(
                                text = mode.badge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (selected) Color.Black else Color(0xFF9898A0)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF222228))
                        .testTag("close_right_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = Color(0xFF24242C), thickness = 0.6.dp)
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 2. ORGANIZED 3-COLUMN COMPACT GRID (40dp circles + 11sp labels)
            FlowRow(
                maxItemsInEachRow = 3,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                gridTools.forEach { tool ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(78.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { tool.onClick() }
                            .padding(vertical = 4.dp)
                            .testTag("power_grid_${tool.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF202027))
                                    .border(0.8.dp, Color(0xFF32323C), CircleShape)
                            ) {
                                Icon(
                                    imageVector = tool.icon,
                                    contentDescription = tool.label,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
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

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tool.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFD0D0D8),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF24242C), thickness = 0.6.dp)

            // 3. CLEAN ACTION LIST BELOW DIVIDER (Compact 42dp rows)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PopoverActionRow(
                    icon = Icons.Default.Info,
                    label = "Video Information / Codec Details",
                    testTag = "power_grid_information",
                    onClick = onOpenMediaInfo
                )
                PopoverActionRow(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    label = "Add to Playlist",
                    testTag = "power_grid_playlists",
                    onClick = onOpenPlaylists
                )
                PopoverActionRow(
                    icon = Icons.Default.Lock,
                    label = "Lock in Vault",
                    testTag = "power_grid_lock_vault",
                    onClick = onLockInVault
                )
                PopoverActionRow(
                    icon = Icons.Default.Link,
                    label = "Open Network Stream",
                    testTag = "power_grid_network_stream",
                    onClick = onOpenNetworkStream
                )
                PopoverActionRow(
                    icon = Icons.Default.Tune,
                    label = "Display & Color Filter",
                    testTag = "power_grid_display_settings",
                    onClick = onOpenDisplaySettings
                )
                PopoverActionRow(
                    icon = Icons.Default.Bookmark,
                    label = if (bookmarkCount > 0) "Bookmarks ($bookmarkCount)" else "Bookmarks",
                    testTag = "power_grid_bookmark",
                    onClick = onOpenBookmarks
                )
                PopoverActionRow(
                    icon = Icons.Default.TouchApp,
                    label = "Controls & Gestures",
                    testTag = "power_grid_controls_gestures",
                    onClick = onOpenControlsGestures
                )
            }

            HorizontalDivider(color = Color(0xFF24242C), thickness = 0.6.dp)

            // Compact switches for Video Display & Quick Shortcuts Ribbon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1A20))
                    .padding(horizontal = 10.dp)
            ) {
                Text(
                    text = "Video Display",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = TextPrimary
                )
                Switch(
                    checked = displaySettings.videoDisplayEnabled,
                    onCheckedChange = onToggleVideoDisplay,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White),
                    modifier = Modifier.testTag("switch_video_display")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1A20))
                    .padding(horizontal = 10.dp)
            ) {
                Text(
                    text = "Quick Ribbon",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = TextPrimary
                )
                Switch(
                    checked = displaySettings.showQuickShortcutsRibbon,
                    onCheckedChange = onToggleShortcutsRibbon,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White),
                    modifier = Modifier.testTag("switch_shortcuts_ribbon")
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
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1B1B21))
            .border(0.6.dp, Color(0xFF282830), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color(0xFFD8D8E0),
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0xFF787882),
            modifier = Modifier.size(16.dp)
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
    RightFrostedGlassDrawerContainer(
        title = "Display & Color Filter",
        icon = Icons.Default.Tune,
        onClose = onClose,
        modifier = Modifier.testTag("display_settings_drawer")
    ) {
        // 1. Video Color Filter Sliders
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "COLOR CALIBRATION",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = TextMuted
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(NocturneCardElevated)
                    .border(1.dp, NocturneBorder, CircleShape)
                    .clickable { onResetColors() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("reset_colors_button")
            ) {
                Text("Reset Colors", fontSize = 11.sp, color = NocturneCyan, fontWeight = FontWeight.SemiBold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            FilterSliderRow(
                label = "Brightness",
                valueText = String.format(Locale.US, "%+.0f", settings.brightnessOffset),
                value = settings.brightnessOffset,
                range = -50f..50f,
                onValueChange = { v -> onUpdate { it.copy(brightnessOffset = v) } }
            )
            FilterSliderRow(
                label = "Contrast",
                valueText = "${settings.contrastPercent.roundToInt()}%",
                value = settings.contrastPercent,
                range = 50f..150f,
                onValueChange = { v -> onUpdate { it.copy(contrastPercent = v) } }
            )
            FilterSliderRow(
                label = "Saturation",
                valueText = "${settings.saturationPercent.roundToInt()}%",
                value = settings.saturationPercent,
                range = 0f..200f,
                onValueChange = { v -> onUpdate { it.copy(saturationPercent = v) } }
            )
            FilterSliderRow(
                label = "Warmth / Night Tint",
                valueText = "${settings.warmthTint.roundToInt()}%",
                value = settings.warmthTint,
                range = 0f..100f,
                onValueChange = { v -> onUpdate { it.copy(warmthTint = v) } }
            )
        }

        // 2. Video Geometry (Mirror Horizontally + Rotate Canvas 0/90/180/270)
        Text(
            text = "VIDEO GEOMETRY",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextMuted
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Flip, contentDescription = null, tint = NocturneCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mirror Horizontally", fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }
                Switch(
                    checked = settings.mirrorHorizontally,
                    onCheckedChange = { m -> onUpdate { it.copy(mirrorHorizontally = m) } }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.RotateRight, contentDescription = null, tint = NocturneViolet, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rotate Video Canvas", fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(0, 90, 180, 270).forEach { deg ->
                    val active = settings.canvasRotationDeg == deg
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) NocturneViolet else NocturneCardElevated)
                            .border(1.dp, if (active) NocturneCyan else NocturneBorder, RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(canvasRotationDeg = deg) } }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "${deg}°",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 3. HUD Elements Visibility
        Text(
            text = "HUD TELEMETRY VISIBILITY",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextMuted
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Show Battery % & Local Clock", fontSize = 13.sp, color = TextPrimary)
                Switch(
                    checked = settings.showBatteryAndClock,
                    onCheckedChange = { b -> onUpdate { it.copy(showBatteryAndClock = b) } }
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Show Remaining Time on Timeline", fontSize = 13.sp, color = TextPrimary)
                Switch(
                    checked = settings.showRemainingTimeOnTimeline,
                    onCheckedChange = { r -> onUpdate { it.copy(showRemainingTimeOnTimeline = r) } }
                )
            }
        }
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(label, fontSize = 12.sp, color = TextSecondary)
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = NocturneCyan
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NocturneCyan,
                activeTrackColor = NocturneViolet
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
    onClose: () -> Unit
) {
    RightFrostedGlassDrawerContainer(
        title = "Queue & Playlist (${queue.size})",
        icon = Icons.AutoMirrored.Filled.QueueMusic,
        onClose = onClose,
        modifier = Modifier.testTag("playlists_queue_drawer")
    ) {
        queue.forEachIndexed { index, item ->
            val isCurrent = item.uri == currentVideo?.uri
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent) NocturneViolet.copy(alpha = 0.25f) else NocturneCard)
                    .border(
                        width = 1.dp,
                        color = if (isCurrent) NocturneCyan else NocturneBorder,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelectVideo(item) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = if (isCurrent) NocturneCyan else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatDuration(item.durationMs)} • ${item.resolutionBadge}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = TextSecondary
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
                        tint = if (index > 0) TextSecondary else TextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(
                    onClick = { if (index < queue.lastIndex) onMoveItem(index, index + 1) },
                    enabled = index < queue.lastIndex,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Move Down",
                        tint = if (index < queue.lastIndex) TextSecondary else TextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (queue.size > 1) {
                    IconButton(
                        onClick = { onRemoveItem(index) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove from Queue",
                            tint = NocturneCoral,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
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
    var noteInput by remember { mutableStateOf("") }

    RightFrostedGlassDrawerContainer(
        title = "Timestamp Bookmarks",
        icon = Icons.Default.Bookmark,
        onClose = onClose,
        modifier = Modifier.testTag("bookmarks_right_drawer")
    ) {
        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            placeholder = { Text("Optional scene note (e.g. Key Scene)") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NocturneCyan,
                unfocusedBorderColor = NocturneBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onAddBookmark(noteInput)
                noteInput = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = NocturneViolet),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_bookmark_button")
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Add Bookmark at ${formatDuration(currentPositionMs)}",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "SAVED BOOKMARKS (${bookmarks.size})",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextMuted
        )

        if (bookmarks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NocturneCard)
                    .padding(16.dp)
            ) {
                Text(
                    text = "No bookmarks saved for this video yet. Tap above to mark the current scene.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        } else {
            bookmarks.forEach { bm ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NocturneCard)
                        .border(1.dp, NocturneBorder, RoundedCornerShape(12.dp))
                        .clickable { onSeekToBookmark(bm.positionMs) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NocturneViolet.copy(alpha = 0.25f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = formatDuration(bm.positionMs),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = NocturneCyan
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = bm.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDeleteBookmark(bm.id) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Bookmark",
                            tint = NocturneCoral,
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
    audioTracks: List< com.example.model.TrackItem>,
    onClose: () -> Unit
) {
    RightFrostedGlassDrawerContainer(
        title = "Media & Codec Inspector",
        icon = Icons.Default.Info,
        onClose = onClose,
        modifier = Modifier.testTag("media_info_right_drawer")
    ) {
        if (video != null) {
            val gcd = gcd(videoWidth.coerceAtLeast(1), videoHeight.coerceAtLeast(1))
            val ratioStr = "${videoWidth / gcd}:${videoHeight / gcd}"
            val primaryAudio = audioTracks.firstOrNull { it.isSelected } ?: audioTracks.firstOrNull()

            InspectorCard("FILE & STORAGE") {
                InspectorRow("Filename", video.displayName)
                InspectorRow("Folder", video.bucketName)
                InspectorRow("Size", "${formatFileSize(video.sizeBytes)} (${video.sizeBytes} bytes)")
                InspectorRow("Full Path", video.path)
            }

            InspectorCard("VIDEO STREAM") {
                InspectorRow("Active Engine", "${activeDecoder.badge} (${activeDecoder.label})")
                InspectorRow("Resolution", "${videoWidth} × ${videoHeight} (${video.resolutionBadge})")
                InspectorRow("Aspect Ratio", ratioStr)
                InspectorRow("Frame Rate", "${video.frameRate.roundToInt()} fps")
                InspectorRow("Container", video.mimeType)
                InspectorRow("Duration", formatDuration(video.durationMs))
            }

            InspectorCard("AUDIO STREAM") {
                InspectorRow("Track", primaryAudio?.label ?: "Primary Embedded Stereo")
                InspectorRow("Codec / Channels", primaryAudio?.codecInfo ?: "AAC • Stereo 2.0 • 48kHz")
            }
        }
    }
}

@Composable
private fun InspectorCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NocturneCard)
            .border(1.dp, NocturneBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = NocturneCyan
        )
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun InspectorRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(label, fontSize = 11.sp, color = TextSecondary, modifier = Modifier.width(96.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ProEqualizerRightDrawer(
    enabled: Boolean,
    activePreset: EqPreset,
    bands: List<EqBand>,
    bassBoostStrength: Int,
    virtualVolume: Float,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onLoudnessBoostChange: (Float) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    RightFrostedGlassDrawerContainer(
        title = "5-Band Graphic EQ",
        icon = Icons.Default.Equalizer,
        onClose = onClose,
        modifier = Modifier.testTag("pro_equalizer_drawer")
    ) {
        // Master Enable Switch + Reset
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Enable Equalizer",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onReset, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset EQ", tint = TextSecondary)
                }
                Switch(checked = enabled, onCheckedChange = onToggleEnabled)
            }
        }

        // Horizontal Preset Chips: Flat, Cinema, Voice / Documentary, Bass Heavy, Treble Crisp, Custom
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            EqPreset.entries.forEach { preset ->
                val selected = activePreset == preset
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) NocturneViolet else NocturneCard)
                        .border(1.dp, if (selected) NocturneCyan else NocturneBorder, CircleShape)
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("eq_preset_${preset.name.lowercase()}")
                ) {
                    Text(
                        text = preset.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TextPrimary
                    )
                }
            }
        }

        // 5 Frequency Band Sliders (-15dB to +15dB)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            bands.forEach { band ->
                val dbVal = band.currentLevelMb / 100f
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = band.freqLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%+.1f dB", dbVal),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (enabled) NocturneCyan else TextMuted
                        )
                    }
                    Slider(
                        value = band.currentLevelMb.toFloat(),
                        onValueChange = { onBandChange(band.index, it.roundToInt()) },
                        valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                        enabled = enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = NocturneCyan,
                            activeTrackColor = NocturneViolet
                        )
                    )
                }
            }
        }

        // Bass Boost (0% to 100%) & Loudness Boost (100% to 200%)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Bass Boost", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                Text(
                    text = "${bassBoostStrength / 10}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = NocturneAmber
                )
            }
            Slider(
                value = bassBoostStrength.toFloat(),
                onValueChange = { onBassBoostChange(it.roundToInt()) },
                valueRange = 0f..1000f,
                enabled = enabled,
                colors = SliderDefaults.colors(thumbColor = NocturneAmber, activeTrackColor = NocturneAmber)
            )

            val boostPct = (virtualVolume * 100f).roundToInt().coerceIn(100, 200)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Loudness Boost (100%–200%)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                Text(
                    text = "$boostPct%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = NocturneCoral
                )
            }
            Slider(
                value = virtualVolume.coerceIn(1.0f, 2.0f),
                onValueChange = { onLoudnessBoostChange(it) },
                valueRange = 1.0f..2.0f,
                colors = SliderDefaults.colors(thumbColor = NocturneCoral, activeTrackColor = NocturneCoral)
            )
        }
    }
}

private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
