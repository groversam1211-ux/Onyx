package com.example.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.LayoutMode
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.VideoItem
import com.example.model.ViewMode
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MxViewSortDialog(
    initialViewMode: ViewMode,
    initialLayoutMode: LayoutMode,
    initialSortField: SortField,
    initialSortOrder: SortOrder,
    onApply: (ViewMode, LayoutMode, SortField, SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedViewMode by remember { mutableStateOf(initialViewMode) }
    var selectedLayoutMode by remember { mutableStateOf(initialLayoutMode) }
    var selectedSortField by remember { mutableStateOf(initialSortField) }
    var selectedSortOrder by remember { mutableStateOf(initialSortOrder) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(26.dp))
                .padding(22.dp)
                .testTag("mx_view_sort_dialog")
        ) {
            Text(
                text = "View Mode, Layout & Sort",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 1. View Mode: All folders | Files | Folders
            Text(
                text = "VIEW MODE",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ViewMode.entries.forEach { mode ->
                    val active = selectedViewMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) NocturneViolet.copy(alpha = 0.25f) else NocturneCard)
                            .border(
                                width = 1.dp,
                                color = if (active) NocturneViolet else NocturneBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedViewMode = mode }
                            .padding(vertical = 10.dp)
                            .testTag("view_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (active) TextPrimary else TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Layout: List | Grid
            Text(
                text = "LAYOUT",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LayoutMode.entries.forEach { mode ->
                    val active = selectedLayoutMode == mode
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) NocturneCyan.copy(alpha = 0.2f) else NocturneCard)
                            .border(
                                width = 1.dp,
                                color = if (active) NocturneCyan else NocturneBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedLayoutMode = mode }
                            .padding(vertical = 10.dp)
                            .testTag("layout_mode_${mode.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = if (mode == LayoutMode.LIST) {
                                Icons.AutoMirrored.Filled.FormatListBulleted
                            } else {
                                Icons.Default.GridView
                            },
                            contentDescription = mode.label,
                            tint = if (active) NocturneCyan else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = if (active) TextPrimary else TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Sort Grid (8 fields with Icon + Label)
            Text(
                text = "SORT BY",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                maxItemsInEachRow = 4,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SortField.entries.forEach { field ->
                    val active = selectedSortField == field
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) NocturneViolet.copy(alpha = 0.24f) else NocturneCard)
                            .border(
                                width = 1.dp,
                                color = if (active) NocturneViolet else NocturneBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedSortField = field }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("sort_field_${field.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = iconForSortField(field),
                            contentDescription = field.label,
                            tint = if (active) NocturneCyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = field.label,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) TextPrimary else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4. Direction Segmented Toggle: ↑ Oldest / Asc vs ↓ Newest / Desc
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SortOrder.entries.forEach { order ->
                    val active = selectedSortOrder == order
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) NocturneCardElevated else NocturneCard)
                            .border(
                                width = 1.dp,
                                color = if (active) NocturneAmber else NocturneBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedSortOrder = order }
                            .padding(vertical = 10.dp)
                            .testTag("sort_order_${order.name.lowercase()}")
                    ) {
                        Text(
                            text = order.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (active) NocturneAmber else TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = NocturneBorder)
            Spacer(modifier = Modifier.height(12.dp))

            // Cancel and Done buttons
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sort_cancel_button")
                ) {
                    Text("Cancel", color = TextSecondary, fontFamily = SpaceGroteskFontFamily)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onApply(selectedViewMode, selectedLayoutMode, selectedSortField, selectedSortOrder)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NocturneViolet,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("sort_done_button")
                ) {
                    Text(
                        text = "Done",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun UrlStreamDialog(
    onPlayStream: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    var streamUrl by remember {
        mutableStateOf("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4")
    }
    var streamTitle by remember { mutableStateOf("Custom Network Stream (1080p)") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Link, contentDescription = null, tint = NocturneCyan)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Direct URL / HLS Stream",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = streamTitle,
                onValueChange = { streamTitle = it },
                label = { Text("Stream Title") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NocturneViolet,
                    unfocusedBorderColor = NocturneBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = streamUrl,
                onValueChange = { streamUrl = it },
                label = { Text("Video URL (.mp4, .mkv, .m3u8)") },
                singleLine = false,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NocturneCyan,
                    unfocusedBorderColor = NocturneBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("url_stream_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (streamUrl.isNotBlank()) {
                            onPlayStream(streamUrl, streamTitle)
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NocturneViolet),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("play_url_stream_button")
                ) {
                    Text("Play with HW+", fontWeight = FontWeight.Bold, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
fun VideoFileInfoDialog(
    video: VideoItem,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = NocturneCyan)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "File Information",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            DetailLine("Title", video.title)
            DetailLine("Folder", video.bucketName)
            DetailLine("Resolution", "${video.width} × ${video.height} (${video.resolutionBadge})")
            DetailLine("Frame Rate", "${video.frameRate.roundToInt()} fps")
            DetailLine("Duration", formatDuration(video.durationMs))
            DetailLine("Resume Point", formatDuration(video.lastPositionMs))
            DetailLine("Status", video.watchStatus.label)
            DetailLine("Size", formatFileSize(video.sizeBytes))
            DetailLine("MIME Type", video.mimeType)
            DetailLine("Location", video.path)
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextSecondary,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun iconForSortField(field: SortField): ImageVector {
    return when (field) {
        SortField.TITLE -> Icons.Default.SortByAlpha
        SortField.DATE -> Icons.Default.CalendarToday
        SortField.PLAYED_TIME -> Icons.Default.History
        SortField.STATUS -> Icons.Default.CheckCircle
        SortField.LENGTH -> Icons.Default.AccessTime
        SortField.SIZE -> Icons.Default.SdStorage
        SortField.RESOLUTION -> Icons.Default.HighQuality
        SortField.FRAME_RATE -> Icons.Default.Speed
    }
}
