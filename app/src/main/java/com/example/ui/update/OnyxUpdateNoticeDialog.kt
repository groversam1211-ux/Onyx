package com.example.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.AppBaseThemeMode
import java.util.Locale
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import com.example.update.UpdateDownloadState
import com.example.update.UpdateNoticeManifest
import com.example.update.UpdateNoticeManager
import com.example.update.UpdateNoticeType
import kotlin.math.roundToInt

@Composable
fun OnyxUpdateNoticeDialog(
    manifest: UpdateNoticeManifest,
    downloadState: UpdateDownloadState,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenActionUrl: () -> Unit,
    onOpenFallbackUrl: (String) -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onInstallNow: () -> Unit,
    onRefreshInstallPermission: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.accentColor
    val isLight = onyxTheme.isLightTheme
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val isDownloading = downloadState is UpdateDownloadState.Downloading

    // Refresh install-unknown-apps permission immediately when returning from Android Settings
    DisposableEffect(lifecycleOwner, downloadState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && downloadState is UpdateDownloadState.ReadyToInstall) {
                onRefreshInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val dialogShape = RoundedCornerShape(26.dp)
    val containerColor = when {
        isLight -> onyxTheme.modalSurfaceColor
        isAmoled -> Color(0xF80B0C10)
        else -> onyxTheme.modalSurfaceColor
    }
    val borderColor = when {
        isLight -> onyxTheme.glassBorderColor
        isAmoled -> Color.White.copy(alpha = 0.18f)
        else -> onyxTheme.glassBorderColor
    }
    val subtleSurfaceBg = when {
        isLight -> onyxTheme.glassElevatedColor
        isAmoled -> Color(0xFF13151C)
        else -> onyxTheme.glassElevatedColor
    }
    val installedVersionLabel = "v${UpdateNoticeManager.currentInstalledVersionName().removePrefix("v")}"
    val latestVersionLabel = "v${manifest.latestVersionName.removePrefix("v").ifBlank { manifest.latestVersionCode.toString() }}"

    Dialog(
        onDismissRequest = {
            if (!isDownloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .widthIn(max = 420.dp)
                .clip(dialogShape)
                .background(containerColor)
                .background(
                    Brush.verticalGradient(
                        0.0f to accentColor.copy(alpha = if (isLight) 0.08f else 0.11f),
                        0.32f to Color.Transparent,
                        1.0f to Color.Transparent
                    )
                )
                .border(
                    width = if (isAmoled) 1.dp else onyxTheme.glassBorderWidth.coerceAtLeast(0.85.dp),
                    color = borderColor,
                    shape = dialogShape
                )
                .testTag("onyx_update_notice_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp)
            ) {
                // 1. HEADER PILL: Version transition pill for UPDATE, themed badge pill for ANNOUNCEMENT
                if (manifest.type == UpdateNoticeType.UPDATE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(subtleSurfaceBg)
                            .border(
                                width = 0.85.dp,
                                color = accentColor.copy(alpha = if (isLight) 0.30f else 0.36f),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("update_version_transition_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = installedVersionLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.cd_update_version_to),
                            tint = TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accentColor.copy(alpha = if (isLight) 0.18f else 0.22f))
                                .padding(horizontal = 7.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = latestVersionLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = accentColor
                            )
                        }
                    }
                } else {
                    val badgeText = manifest.badge.ifBlank { stringResource(R.string.update_badge_important) }
                    val activeLocale = LocalConfiguration.current.locales.let {
                        if (it.isEmpty) Locale.getDefault() else it[0]
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accentColor.copy(alpha = if (isLight) 0.14f else 0.18f))
                            .border(
                                width = 0.85.dp,
                                color = accentColor.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 11.dp, vertical = 5.5.dp)
                            .testTag("announcement_badge_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = badgeText.uppercase(activeLocale),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp,
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. TITLE
                val resolvedTitle = manifest.title.ifBlank {
                    if (manifest.type == UpdateNoticeType.UPDATE) {
                        stringResource(R.string.update_notice_default_title)
                    } else {
                        stringResource(R.string.update_announcement_default_title)
                    }
                }
                Text(
                    text = resolvedTitle,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    color = TextPrimary
                )

                // 3. SCROLLABLE BODY (Message + Changelog)
                if (manifest.message.isNotBlank() || manifest.changelog.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (manifest.message.isNotBlank()) {
                            Text(
                                text = manifest.message,
                                fontFamily = InterFontFamily,
                                fontSize = 13.5.sp,
                                lineHeight = 19.5.sp,
                                color = TextSecondary
                            )
                        }

                        if (manifest.changelog.isNotEmpty()) {
                            if (manifest.message.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(subtleSurfaceBg)
                                    .border(0.75.dp, borderColor, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (manifest.type == UpdateNoticeType.UPDATE) {
                                        stringResource(R.string.update_section_whats_new)
                                    } else {
                                        stringResource(R.string.update_section_details)
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.sp,
                                    color = TextMuted
                                )
                                manifest.changelog.forEach { bullet ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(accentColor)
                                        )
                                        Text(
                                            text = bullet,
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 4. DYNAMIC FOOTER: Idle Buttons / Inline Download Progress / Ready-to-Install / Error
                when (downloadState) {
                    is UpdateDownloadState.Idle -> {
                        UpdateNoticeIdleActions(
                            manifest = manifest,
                            subtleSurfaceBg = subtleSurfaceBg,
                            borderColor = borderColor,
                            accentColor = accentColor,
                            onIgnore = onIgnore,
                            onStartDownload = onStartDownload,
                            onOpenActionUrl = onOpenActionUrl
                        )
                    }

                    is UpdateDownloadState.Downloading -> {
                        val hasKnownTotal = downloadState.totalBytes > 0L
                        val progress = if (hasKnownTotal) {
                            (downloadState.bytesDownloaded.toFloat() / downloadState.totalBytes.toFloat())
                                .coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        val percentText = if (progress != null) "${(progress * 100f).roundToInt()}%" else "…"
                        val sizeText = if (hasKnownTotal) {
                            "${UpdateNoticeManager.formatDownloadBytes(downloadState.bytesDownloaded)} / ${
                                UpdateNoticeManager.formatDownloadBytes(downloadState.totalBytes)
                            }"
                        } else {
                            stringResource(
                                R.string.update_downloaded_bytes_format,
                                UpdateNoticeManager.formatDownloadBytes(downloadState.bytesDownloaded)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(subtleSurfaceBg)
                                .border(0.75.dp, borderColor, RoundedCornerShape(16.dp))
                                .padding(14.dp)
                                .testTag("update_download_progress_panel")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.update_downloading),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = TextPrimary
                                )
                                Text(
                                    text = percentText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = accentColor
                                )
                            }
                            Spacer(modifier = Modifier.height(9.dp))
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = accentColor,
                                    trackColor = accentColor.copy(alpha = 0.16f),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = accentColor,
                                    trackColor = accentColor.copy(alpha = 0.16f),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = sizeText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = TextSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onCancelDownload() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("update_download_cancel_button")
                                )
                            }
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        val needsPerm = downloadState.needsInstallPermission &&
                            !UpdateNoticeManager.canRequestPackageInstalls(context)

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_ready_to_install_panel")
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(subtleSurfaceBg)
                                    .border(0.8.dp, accentColor.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (needsPerm) Icons.Default.Settings else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp)
                                )
                                Text(
                                    text = if (needsPerm) {
                                        stringResource(R.string.update_allow_install_hint)
                                    } else {
                                        stringResource(R.string.update_ready_to_install_desc, latestVersionLabel)
                                    },
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.5.sp,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (needsPerm) {
                                    SecondaryDialogGlassButton(
                                        label = stringResource(R.string.action_open_settings),
                                        surfaceBg = subtleSurfaceBg,
                                        borderColor = borderColor,
                                        onClick = onOpenInstallPermissionSettings,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("update_open_install_settings_button")
                                    )
                                } else {
                                    SecondaryDialogGlassButton(
                                        label = stringResource(R.string.action_later),
                                        surfaceBg = subtleSurfaceBg,
                                        borderColor = borderColor,
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("update_install_later_button")
                                    )
                                }
                                Button(
                                    onClick = onInstallNow,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = contrastContentColor(accentColor)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("update_install_now_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_install_now),
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_download_error_panel")
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x24FF5252))
                                    .border(0.8.dp, Color(0x66FF5252), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFFF6B6B),
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(17.dp)
                                )
                                Text(
                                    text = downloadState.message,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SecondaryDialogGlassButton(
                                    label = stringResource(R.string.action_close),
                                    surfaceBg = subtleSurfaceBg,
                                    borderColor = borderColor,
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("update_error_close_button")
                                )
                                Button(
                                    onClick = onStartDownload,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = contrastContentColor(accentColor)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("update_error_retry_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_retry),
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            val fallbackUrl = downloadState.fallbackUrl
                            if (!fallbackUrl.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenFallbackUrl(fallbackUrl) }
                                        .padding(vertical = 6.dp)
                                        .testTag("update_error_open_browser_link")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_open_in_browser),
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = accentColor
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

@Composable
private fun UpdateNoticeIdleActions(
    manifest: UpdateNoticeManifest,
    subtleSurfaceBg: Color,
    borderColor: Color,
    accentColor: Color,
    onIgnore: () -> Unit,
    onStartDownload: () -> Unit,
    onOpenActionUrl: () -> Unit
) {
    when (manifest.type) {
        UpdateNoticeType.UPDATE -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SecondaryDialogGlassButton(
                    label = stringResource(R.string.action_ignore),
                    surfaceBg = subtleSurfaceBg,
                    borderColor = borderColor,
                    onClick = onIgnore,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("update_dialog_ignore_button")
                )
                Button(
                    onClick = onStartDownload,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = contrastContentColor(accentColor)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("update_dialog_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_download),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        UpdateNoticeType.ANNOUNCEMENT -> {
            if (manifest.actionUrl.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SecondaryDialogGlassButton(
                        label = stringResource(R.string.action_ignore),
                        surfaceBg = subtleSurfaceBg,
                        borderColor = borderColor,
                        onClick = onIgnore,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("announcement_dialog_ignore_button")
                    )
                    Button(
                        onClick = onOpenActionUrl,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = contrastContentColor(accentColor)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("announcement_dialog_action_button")
                    ) {
                        Text(
                            text = manifest.actionText.ifBlank { stringResource(R.string.action_open) },
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            } else {
                Button(
                    onClick = onIgnore,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = contrastContentColor(accentColor)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("announcement_dialog_got_it_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_got_it),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryDialogGlassButton(
    label: String,
    surfaceBg: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceBg)
            .border(0.9.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
