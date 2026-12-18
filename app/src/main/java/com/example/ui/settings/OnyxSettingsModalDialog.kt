package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.onyxGlassSurface

/**
 * Shared theme-aware modal shell for all Settings popup dialogs.
 * Inherits the active Base Theme Mode (AMOLED / Dark / Light), App UI Theme,
 * Glass Surface style, Border Glow, and Accent Color from [LocalOnyxThemeState].
 */
@Composable
fun OnyxSettingsModalDialog(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    onDismiss: () -> Unit,
    dialogTestTag: String? = null,
    closeButtonTestTag: String? = null,
    doneButtonText: String = "Done",
    doneButtonTestTag: String? = null,
    doneButtonColor: Color? = null,
    headerTrailingContent: (@Composable RowScope.() -> Unit)? = null,
    footerContent: (@Composable RowScope.() -> Unit)? = null,
    maxWidth: Dp = 500.dp,
    maxHeightCap: Dp = 700.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val resolvedAccent = iconTint ?: onyxTheme.accentColor
    val backdropScrim = if (onyxTheme.isLightTheme) {
        Color.Black.copy(alpha = 0.48f)
    } else {
        Color.Black.copy(alpha = 0.74f)
    }
    val modalShape = RoundedCornerShape(26.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(backdropScrim)
        ) {
            // Backdrop tap-to-dismiss sibling layer behind the modal card so TalkBack and
            // semantics trees do not merge the modal contents into the scrim clickable.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .widthIn(max = maxWidth)
            ) {
                val maxDialogHeight = (maxHeight * 0.88f).coerceAtMost(maxHeightCap)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxDialogHeight)
                        .onyxGlassSurface(
                            shape = modalShape,
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                        // Consume any unconsumed pointer events inside the modal card on Main pass
                        // so taps on non-clickable surface areas never leak to the backdrop scrim,
                        // without adding a clickable semantic node that interferes with child tags.
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    event.changes.forEach { change ->
                                        if (!change.isConsumed) {
                                            change.consume()
                                        }
                                    }
                                    if (event.changes.all { !it.pressed }) break
                                }
                            }
                        }
                        .then(if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier)
                ) {
                    // Unified Modal Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, start = 18.dp, end = 8.dp, bottom = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (icon != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            resolvedAccent.copy(
                                                alpha = if (onyxTheme.isLightTheme) 0.14f else 0.18f
                                            )
                                        )
                                        .border(
                                            width = 0.8.dp,
                                            color = resolvedAccent.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(11.dp)
                                        )
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = resolvedAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = onyxTheme.primaryTextColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = subtitle,
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = onyxTheme.secondaryTextColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            headerTrailingContent?.invoke(this)
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.then(
                                    if (closeButtonTestTag != null) {
                                        Modifier.testTag(closeButtonTestTag)
                                    } else {
                                        Modifier
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = onyxTheme.secondaryTextColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Dialog Body Slot
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(horizontal = 18.dp),
                        content = content
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Unified Pinned Footer
                    HorizontalDivider(
                        color = onyxTheme.hairlineDividerColor,
                        thickness = 1.dp
                    )
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        if (footerContent != null) {
                            footerContent()
                        } else {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.then(
                                    if (doneButtonTestTag != null) {
                                        Modifier.testTag(doneButtonTestTag)
                                    } else {
                                        Modifier
                                    }
                                )
                            ) {
                                Text(
                                    text = doneButtonText,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = doneButtonColor ?: onyxTheme.accentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Consistent theme-aware surface container modifier for rows and cards inside Settings dialogs.
 */
@Composable
fun Modifier.onyxModalRowSurface(
    selected: Boolean = false,
    accentColor: Color = LocalOnyxThemeState.current.accentColor,
    shape: Shape = RoundedCornerShape(14.dp)
): Modifier {
    val onyxTheme = LocalOnyxThemeState.current
    val fill = if (selected) {
        accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.14f else 0.18f)
    } else {
        onyxTheme.glassSurfaceColor
    }
    val borderWidth = if (selected) 1.dp else onyxTheme.glassBorderWidth.coerceAtMost(0.9.dp)
    val borderColor = if (selected) {
        accentColor.copy(alpha = 0.65f)
    } else {
        onyxTheme.glassBorderColor
    }
    return this
        .clip(shape)
        .background(fill)
        .border(borderWidth, borderColor, shape)
}

/**
 * Formats an absolute primary external storage path into a clean relative folder path
 * (e.g. "/storage/emulated/0/Pictures/Screenshots" -> "Pictures/Screenshots").
 */
internal fun formatReadableStoragePath(rawPath: String): String {
    val trimmed = rawPath.trim().trimEnd('/', '\\')
    if (trimmed.isEmpty()) return ""
    val normalizedSlashes = trimmed.replace('\\', '/')
    val primaryPrefix = "/storage/emulated/0"
    if (normalizedSlashes.equals(primaryPrefix, ignoreCase = true)) {
        return "Internal Storage"
    }
    if (normalizedSlashes.startsWith("$primaryPrefix/", ignoreCase = true)) {
        return normalizedSlashes.substring(primaryPrefix.length + 1).ifBlank { "Internal Storage" }
    }
    return normalizedSlashes
}
