package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PlayerStatsSnapshot
import com.example.model.VideoChapter
import com.example.model.formatDuration
import com.example.model.withUniqueLazyKeys
import com.example.player.PlayerEngineManager
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

// ============================================================================
// 1. STATS FOR NERDS / CODEC TELEMETRY FLOATING GLASS CARD (SURFACEVIEW-SAFE)
// ============================================================================

@Composable
fun StatsForNerdsOverlayLeaf(
    playerEngine: PlayerEngineManager,
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val stats by playerEngine.playerStatsSnapshot.collectAsState()
        StatsForNerdsOverlayCard(
            stats = stats,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun StatsForNerdsOverlayCard(
    stats: PlayerStatsSnapshot,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(14.dp)
    val monoTabular = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontFeatureSettings = "tnum"
    )

    val hdrColors = when (stats.dynamicRangeLabel) {
        "Dolby Vision" -> NocturneViolet to NocturneViolet.copy(alpha = 0.24f)
        "HDR10 / PQ" -> NocturneAmber to NocturneAmber.copy(alpha = 0.22f)
        "HLG HDR" -> NocturneEmerald to NocturneEmerald.copy(alpha = 0.22f)
        else -> Color(0xFFB4BAC8) to Color.White.copy(alpha = 0.10f)
    }
    val videoDecIsSw = stats.videoDecoderBadge.startsWith("SW")
    val videoDecColors = if (videoDecIsSw) {
        NocturneAmber to NocturneAmber.copy(alpha = 0.22f)
    } else {
        NocturneEmerald to NocturneEmerald.copy(alpha = 0.22f)
    }
    val audioDecIsSw = stats.audioDecoderBadge.startsWith("SW")
    val audioDecColors = when {
        stats.audioDecoderBadge == "--" -> Color(0xFFB4BAC8) to Color.White.copy(alpha = 0.10f)
        audioDecIsSw -> NocturneCyan to NocturneCyan.copy(alpha = 0.20f)
        else -> NocturneEmerald to NocturneEmerald.copy(alpha = 0.20f)
    }

    val fpsLabel = if (stats.videoFps > 0.1f) {
        if (kotlin.math.abs(stats.videoFps - stats.videoFps.toInt()) < 0.05f) {
            "${stats.videoFps.toInt()} fps"
        } else {
            String.format(Locale.US, "%.2f fps", stats.videoFps)
        }
    } else {
        "-- fps"
    }
    val bufferedSecLabel = String.format(
        Locale.US,
        "%.1fs",
        (stats.bufferedAheadMs.coerceAtLeast(0L) / 1000f)
    )
    val speedLabel = formatSpeedLabel(stats.playbackSpeed)

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .widthIn(min = 244.dp, max = 312.dp)
            .clip(cardShape)
            .background(Color(0xD80A0C12))
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), cardShape)
            .padding(horizontal = 11.dp, vertical = 8.dp)
            .testTag("stats_for_nerds_hud_card")
    ) {
        // Header Row: Title + Dynamic Range & HW/SW pills + tiny close 'X'
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(NocturneCyan)
                )
                Text(
                    text = stringResource(R.string.telemetry_stats_header),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                TelemetryBadgePill(
                    text = stats.dynamicRangeLabel,
                    fgColor = hdrColors.first,
                    bgColor = hdrColors.second
                )
                TelemetryBadgePill(
                    text = stats.videoDecoderBadge,
                    fgColor = videoDecColors.first,
                    bgColor = videoDecColors.second
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onDismiss)
                    .testTag("close_stats_for_nerds_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_close_stats_for_nerds),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Video Stream Line
        TelemetryStatRow(
            label = "VID",
            value = "${stats.videoCodecLabel} • ${stats.videoResolution} • $fpsLabel • ${stats.videoBitrateFormatted}",
            valueColor = TextPrimary,
            monoStyle = monoTabular
        )

        // Video Decoder Engine Line
        val videoDecoderTag = if (videoDecIsSw) "SW" else "HW"
        val videoDecoderDisplay = if (stats.videoDecoderName == "Initializing...") {
            stringResource(R.string.telemetry_initializing)
        } else {
            "${stats.videoDecoderName} ($videoDecoderTag)"
        }
        TelemetryStatRow(
            label = "V-DEC",
            value = videoDecoderDisplay,
            valueColor = videoDecColors.first,
            monoStyle = monoTabular
        )

        // Audio Stream Line
        TelemetryStatRow(
            label = "AUD",
            value = "${stats.audioCodecLabel} • ${stats.audioChannelLayout} • ${stats.audioSampleRateLabel}",
            valueColor = TextPrimary,
            monoStyle = monoTabular
        )

        // Audio Decoder Engine Line
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "A-DEC",
                style = monoTabular,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                modifier = Modifier.width(34.dp)
            )
            TelemetryBadgePill(
                text = stats.audioDecoderBadge,
                fgColor = audioDecColors.first,
                bgColor = audioDecColors.second
            )
            Text(
                text = stats.audioDecoderName,
                style = monoTabular,
                fontSize = 10.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // Playback Health Line
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "HLTH",
                style = monoTabular,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                modifier = Modifier.width(34.dp)
            )
            Text(
                text = stringResource(R.string.telemetry_drops_format, stats.droppedVideoFrames),
                style = monoTabular,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (stats.droppedVideoFrames > 0L) NocturneCoral else NocturneEmerald
            )
            Text(
                text = "•",
                style = monoTabular,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.35f)
            )
            Text(
                text = speedLabel,
                style = monoTabular,
                fontSize = 10.sp,
                color = TextPrimary
            )
            Text(
                text = "•",
                style = monoTabular,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.35f)
            )
            Text(
                text = stringResource(R.string.telemetry_buf_format, bufferedSecLabel),
                style = monoTabular,
                fontSize = 10.sp,
                color = NocturneCyan
            )
        }
    }
}

@Composable
private fun TelemetryBadgePill(
    text: String,
    fgColor: Color,
    bgColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(0.6.dp, fgColor.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = fgColor,
            maxLines = 1
        )
    }
}

@Composable
private fun TelemetryStatRow(
    label: String,
    value: String,
    valueColor: Color,
    monoStyle: TextStyle
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = monoStyle,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            modifier = Modifier.width(34.dp)
        )
        Text(
            text = value,
            style = monoStyle,
            fontSize = 10.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

// ============================================================================
// 2. ACTIVE CHAPTER PILL + PREV/NEXT CHAPTER SKIP BAR (ABOVE SEEKBAR)
// ============================================================================

@Composable
fun ActiveChapterIndicatorBar(
    chapters: List<VideoChapter>,
    currentPositionMs: Long,
    accentColor: Color,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenChaptersDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (chapters.isEmpty()) return
    val activeChapter = resolveActiveChapter(chapters, currentPositionMs) ?: chapters.first()
    val pillShape = CircleShape

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .testTag("active_chapter_bar")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0xB80E1016))
                .border(0.75.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                .clickable(onClick = onPreviousChapter)
                .testTag("prev_chapter_button")
        ) {
            Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = stringResource(R.string.cd_previous_chapter),
                tint = TextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(pillShape)
                .background(Color(0xC20E1016))
                .border(0.75.dp, Color.White.copy(alpha = 0.22f), pillShape)
                .clickable(onClick = onOpenChaptersDrawer)
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("active_chapter_pill")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = stringResource(R.string.chapters_title),
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.chapter_pill_format, activeChapter.index, activeChapter.title),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = stringResource(R.string.cd_open_chapters_drawer),
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(14.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0xB80E1016))
                .border(0.75.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                .clickable(onClick = onNextChapter)
                .testTag("next_chapter_button")
        ) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = stringResource(R.string.cd_next_chapter),
                tint = TextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

fun resolveActiveChapter(chapters: List<VideoChapter>, positionMs: Long): VideoChapter? {
    if (chapters.isEmpty()) return null
    val clampedPos = positionMs.coerceAtLeast(0L)
    var active = chapters.first()
    for (ch in chapters) {
        if (clampedPos >= ch.startMs) {
            active = ch
        } else {
            break
        }
    }
    return active
}

// ============================================================================
// 3. GLASS CHAPTERS RIGHT DRAWER (MATCHES AUDIO & SUBTITLE SIDE DRAWERS)
// ============================================================================

@Composable
fun ChaptersRightDrawer(
    chapters: List<VideoChapter>,
    currentPositionMs: Long,
    accentColor: Color,
    onSelectChapter: (VideoChapter) -> Unit,
    onClose: () -> Unit
) {
    val activeChapter = resolveActiveChapter(chapters, currentPositionMs)
    val listState = rememberLazyListState()

    LaunchedEffect(chapters, activeChapter?.index) {
        val activeIdx = chapters.indexOfFirst { it.index == activeChapter?.index }
        if (activeIdx > 2) {
            runCatching { listState.scrollToItem((activeIdx - 1).coerceAtLeast(0)) }
        }
    }

    PlayerFloatingSideTile(
        title = stringResource(R.string.chapters_title),
        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
        onClose = onClose,
        useLazyContainer = true,
        headerTrailingContent = {
            if (chapters.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${chapters.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        },
        modifier = Modifier.testTag("chapters_right_drawer")
    ) {
        if (chapters.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.chapters_empty_body),
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
        } else {
            val keyedChapters = remember(chapters) {
                chapters.withUniqueLazyKeys { "${it.index}_${it.startMs}" }
            }
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = keyedChapters,
                    key = { it.second }
                ) { (chapter, _) ->
                    val isActive = chapter.index == activeChapter?.index
                    val chapterDurMs = (chapter.endMs - chapter.startMs).coerceAtLeast(0L)
                    val rowShape = RoundedCornerShape(12.dp)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(
                                if (isActive) {
                                    accentColor.copy(alpha = 0.16f)
                                } else {
                                    Color.White.copy(alpha = 0.06f)
                                }
                            )
                            .border(
                                width = if (isActive) 1.dp else 0.6.dp,
                                color = if (isActive) {
                                    accentColor.copy(alpha = 0.62f)
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                },
                                shape = rowShape
                            )
                            .clickable { onSelectChapter(chapter) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("chapter_row_${chapter.index}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isActive) accentColor else Color.White.copy(alpha = 0.10f)
                                )
                        ) {
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_active_chapter),
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = String.format(Locale.US, "%02d", chapter.index),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.80f)
                                )
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = chapter.title,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (isActive) Color.White else Color.White.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = formatDuration(chapter.startMs),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = if (isActive) accentColor else TextSecondary
                                )
                                if (chapterDurMs > 0L) {
                                    Text(
                                        text = "• ${formatDuration(chapterDurMs)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.50f)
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
