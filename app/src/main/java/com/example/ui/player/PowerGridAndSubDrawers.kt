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
import androidx.compose.foundation.layout.navigationBarsPadding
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
    val isActive: Boolean = false,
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
    isEqActive: Boolean = false,
    isSleepTimerActive: Boolean = false,
    isAbRepeatActive: Boolean = false,
    isAudioBoostActive: Boolean = false,
    isDisplayFilterActive: Boolean = false,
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
    val gridTools = remember(
        aspectRatioMode,
        playbackSpeed,
        isEqActive,
        isSleepTimerActive,
        isAbRepeatActive,
        isAudioBoostActive,
        isDisplayFilterActive
    ) {
        listOf(
            PowerGridItem(
                id = "aspect_ratio",
                label = "Aspect Ratio",
                icon = Icons.Default.AspectRatio,
                badgeText = aspectRatioMode.badge,
                isActive = aspectRatioMode != AspectRatioMode.FIT,
                onClick = onCycleAspectRatio
            ),
            PowerGridItem(
                id = "playback_speed",
                label = "Speed",
                icon = Icons.Default.Speed,
                badgeText = formatSpeedLabel(playbackSpeed),
                isActive = kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f,
                onClick = onOpenPlaybackSpeed
            ),
            PowerGridItem(
                id = "display_settings",
                label = "Display",
                icon = Icons.Default.Tune,
                isActive = isDisplayFilterActive,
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
                label = "Network Stream",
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
                isActive = isEqActive,
                onClick = onOpenEqualizer
            ),
            PowerGridItem(
                id = "sleep_timer",
                label = "Sleep Timer",
                icon = Icons.Default.Timer,
                isActive = isSleepTimerActive,
                onClick = onOpenSleepTimer
            ),
            PowerGridItem(
                id = "ab_repeat",
                label = "Loop / A-B",
                icon = Icons.Default.Refresh,
                isActive = isAbRepeatActive,
                onClick = onToggleAbRepeat
            ),
            PowerGridItem(
                id = "audio_boost",
                label = "Audio Boost",
                icon = AudioBoostIcon,
                isActive = isAudioBoostActive,
                onClick = onOpenAudioBoost
            ),
            PowerGridItem(
                id = "customize_ribbon",
                label = "Customize HUD",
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

    PlayerFloatingSideTile(
        title = "Tools",
        icon = Icons.Default.Tune,
        onClose = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("more_power_grid_drawer")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding()
        ) {
            item(key = "tools_top_grid") {
                val isPortraitBottomSheet = LocalIsPortraitPlayerBottomSheet.current
                val m3GridTheme = LocalOnyxThemeState.current
                val isM3eGrid = m3GridTheme.isMaterialExpressive ||
                    m3GridTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.MATERIAL_EXPRESSIVE
                val m3Grid = remember(m3GridTheme.cinemaSafeAccent, m3GridTheme.m3Primary, isM3eGrid) {
                    if (isM3eGrid) resolveM3eCinemaTokens(m3GridTheme.cinemaSafeAccent, m3GridTheme.m3Primary) else null
                }
                if (isPortraitBottomSheet || isM3eGrid) {
                    // Full-width 4-column equal-weight shortcut grid (prevents ellipsis and bottom clipping)
                    val rows = remember(gridTools) { gridTools.chunked(4) }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(if (isPortraitBottomSheet) 10.dp else 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rows.forEach { rowTools ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowTools.forEach { tool ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { tool.onClick() }
                                            .padding(
                                                vertical = if (isPortraitBottomSheet) 4.dp else 2.dp,
                                                horizontal = 2.dp
                                            )
                                            .testTag("power_grid_${tool.id}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(if (isPortraitBottomSheet) 50.dp else 48.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(if (isM3eGrid) RoundedCornerShape(18.dp) else CircleShape)
                                                    .then(
                                                        if (m3Grid != null) {
                                                            Modifier.background(
                                                                if (tool.isActive) m3Grid.primaryContainer
                                                                else m3Grid.surfaceContainerHigh
                                                            )
                                                        } else {
                                                            Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                                        }
                                                    )
                                            ) {
                                                Icon(
                                                    imageVector = tool.icon,
                                                    contentDescription = tool.label,
                                                    tint = when {
                                                        m3Grid != null && tool.isActive -> m3Grid.onPrimaryContainer
                                                        m3Grid != null -> m3Grid.onSurface
                                                        else -> Color.White
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            if (tool.badgeText != null) {
                                                val badgeShape = if (isM3eGrid) RoundedCornerShape(50) else RoundedCornerShape(6.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .then(
                                                            if (m3Grid != null) {
                                                                Modifier.border(2.dp, m3Grid.surfaceContainerLow, badgeShape)
                                                            } else Modifier
                                                        )
                                                        .clip(badgeShape)
                                                        .background(m3Grid?.primary ?: Color.White)
                                                        .padding(
                                                            horizontal = if (isM3eGrid) 5.dp else 4.dp,
                                                            vertical = if (isM3eGrid) 1.5.dp else 1.dp
                                                        )
                                                ) {
                                                    Text(
                                                        text = tool.badgeText,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = if (isM3eGrid) 7.5.sp else 7.sp,
                                                        color = m3Grid?.onPrimary ?: Color.Black,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(if (isPortraitBottomSheet) 5.dp else 3.dp))
                                        Text(
                                            text = tool.label,
                                            fontSize = if (isM3eGrid && isPortraitBottomSheet) 11.5.sp else 11.sp,
                                            lineHeight = if (isM3eGrid && isPortraitBottomSheet) 14.sp else 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = m3Grid?.onSurface ?: Color.White,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            softWrap = true,
                                            overflow = if (isM3eGrid) TextOverflow.Visible else TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                repeat(4 - rowTools.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    // 1. 4-COLUMN GRID OF CIRCULAR OUTLINE BUTTONS (non-M3E landscape unchanged)
                    FlowRow(
                        maxItemsInEachRow = 4,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        gridTools.forEach { tool ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(14.dp))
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
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.White)
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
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
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(
                    color = if (m3Grid != null) m3Grid.hudHairline else Color.White.copy(alpha = 0.14f),
                    thickness = 0.6.dp
                )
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
                OnyxSwitch(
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
                OnyxSwitch(
                    checked = settings.showBatteryAndClock,
                    onCheckedChange = { b -> onUpdate { it.copy(showBatteryAndClock = b) } }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Show Remaining Time on Timeline", fontSize = 13.sp, color = TextPrimary)
                OnyxSwitch(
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
    onClose: () -> Unit,
    folderLabel: String = "Playlist"
) {
    val cleanLabel = folderLabel.ifBlank { "Playlist" }
    val headerTitle = if (cleanLabel.equals("Playlist", ignoreCase = true)) {
        "Playlist (${queue.size})"
    } else {
        "$cleanLabel (${queue.size})"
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

    PlayerFloatingSideTile(
        title = headerTitle,
        icon = Icons.AutoMirrored.Filled.QueueMusic,
        onClose = onClose,
        useLazyContainer = true,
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
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
        } else {
            val lastIndex = queue.lastIndex
            val canRemove = queue.size > 1
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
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
    onSelectVideo: (VideoItem) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit
) {
    val metaSubtitle = remember(item.durationMs, item.resolutionBadge) {
        "${formatDuration(item.durationMs)} • ${item.resolutionBadge}"
    }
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
                text = metaSubtitle,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextSecondary,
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
                tint = if (index > 0) TextSecondary else TextMuted.copy(alpha = 0.3f),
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
                tint = if (index < lastIndex) TextSecondary else TextMuted.copy(alpha = 0.3f),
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
                    tint = NocturneCoral,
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
    videoDecoderDisplay: String = "--",
    audioDecoderDisplay: String = "--",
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
                InspectorRow("Video Decoder", videoDecoderDisplay.ifBlank { "--" })
                InspectorRow("Resolution", "${videoWidth} × ${videoHeight} (${video.resolutionBadge})")
                InspectorRow("Aspect Ratio", ratioStr)
                InspectorRow("Frame Rate", "${video.frameRate.roundToInt()} fps")
                InspectorRow("Container", video.mimeType)
                InspectorRow("Duration", formatDuration(video.durationMs))
            }

            InspectorCard("AUDIO STREAM") {
                InspectorRow("Track", primaryAudio?.label ?: "Primary Embedded Stereo")
                InspectorRow("Audio Decoder", audioDecoderDisplay.ifBlank { "--" })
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
                OnyxSwitch(checked = enabled, onCheckedChange = onToggleEnabled)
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
