package com.example.ui.vault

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.DecoderMode
import com.example.model.VideoItem
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PrivateVaultScreen(
    isPinConfigured: Boolean,
    isVaultUnlocked: Boolean,
    hasRecoveryPhrase: Boolean,
    vaultVideos: List<VideoItem>,
    publicVideos: List<VideoItem>,
    onSetupOrChangePin: (String, String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onVerifyRecoveryPhrase: (String) -> Boolean,
    onLockVaultImmediately: () -> Unit,
    onPlayVaultVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRestoreVideoToPublic: (VideoItem) -> Unit,
    onLockPublicVideosInVault: (List<String>) -> Unit,
    thumbnailContent: @Composable (VideoItem, Modifier) -> Unit
) {
    val accent = LocalNocturneAccent.current
    var showChangePinFlow by remember { mutableStateOf(false) }
    var showAddVideosDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("private_vault_screen")
    ) {
        if (!isPinConfigured || showChangePinFlow) {
            VaultPinSetupView(
                isChangingExisting = showChangePinFlow,
                onSavePin = { pin, recovery ->
                    onSetupOrChangePin(pin, recovery)
                    showChangePinFlow = false
                },
                onCancel = if (showChangePinFlow) {
                    { showChangePinFlow = false }
                } else null
            )
        } else if (!isVaultUnlocked) {
            VaultPinPadLockView(
                hasRecoveryPhrase = hasRecoveryPhrase,
                onVerifyPin = onVerifyPin,
                onVerifyRecoveryPhrase = onVerifyRecoveryPhrase
            )
        } else {
            // Unlocked Private Vault Content
            Column(modifier = Modifier.fillMaxSize()) {
                // Vault Security Banner & Actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = NocturneEmerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Private Vault Unlocked",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "${vaultVideos.size} hidden video(s) • SHA-256 PIN Protected",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NocturneCard)
                                .border(1.dp, NocturneBorder, CircleShape)
                                .clickable { showChangePinFlow = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("vault_change_pin_button")
                        ) {
                            Text(
                                text = "Change PIN",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = NocturneCyan
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NocturneCoral.copy(alpha = 0.2f))
                                .border(1.dp, NocturneCoral, CircleShape)
                                .clickable { onLockVaultImmediately() }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("vault_lock_now_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = NocturneCoral,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Lock Vault",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = NocturneCoral
                                )
                            }
                        }
                    }
                }

                // Add Videos to Vault Button Bar
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "HIDDEN VAULT MEDIA",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TextMuted
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent)
                            .clickable { showAddVideosDialog = true }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("vault_add_videos_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = OledBlack,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Hide Videos from Library",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = OledBlack
                        )
                    }
                }

                if (vaultVideos.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = accent.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Your Private Vault is Empty",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Videos moved here are completely hidden from Home, Folders, Search, History, and the Mini-Player whenever the Vault is locked.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NocturneCardElevated)
                                    .border(1.dp, NocturneCyan, CircleShape)
                                    .clickable { showAddVideosDialog = true }
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "+ Select Videos to Hide",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = NocturneCyan
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(vaultVideos, key = { it.uri.toString() }) { video ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(NocturneCard)
                                    .border(1.dp, NocturneBorder, RoundedCornerShape(18.dp))
                                    .clickable { onPlayVaultVideo(video, vaultVideos) }
                                    .padding(10.dp)
                                    .testTag("vault_video_item_${video.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(116.dp)
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(NocturneCardElevated)
                                ) {
                                    thumbnailContent(video, Modifier.fillMaxSize())
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(OledBlack.copy(alpha = 0.8f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "${DecoderMode.HW_PLUS.badge} • ${video.resolutionBadge}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.sp,
                                            color = NocturneCyan
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(OledBlack.copy(alpha = 0.82f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = formatDuration(video.durationMs),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 9.sp,
                                            color = TextPrimary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.title,
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${video.bucketName} • ${formatFileSize(video.sizeBytes)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.22f))
                                                .border(1.dp, accent, CircleShape)
                                                .clickable { onPlayVaultVideo(video, vaultVideos) }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = null,
                                                    tint = TextPrimary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = "Play HW+",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    color = TextPrimary
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(NocturneCardElevated)
                                                .border(1.dp, NocturneEmerald.copy(alpha = 0.7f), CircleShape)
                                                .clickable { onRestoreVideoToPublic(video) }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                                .testTag("vault_restore_video_${video.id}")
                                        ) {
                                            Text(
                                                text = "Unlock / Restore",
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp,
                                                color = NocturneEmerald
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
    }

    if (showAddVideosDialog) {
        SelectVideosForVaultDialog(
            publicVideos = publicVideos,
            onConfirmLock = { uris ->
                onLockPublicVideosInVault(uris)
                showAddVideosDialog = false
            },
            onDismiss = { showAddVideosDialog = false }
        )
    }
}

@Composable
private fun VaultPinSetupView(
    isChangingExisting: Boolean,
    onSavePin: (String, String) -> Unit,
    onCancel: (() -> Unit)?
) {
    val haptic = LocalHapticFeedback.current
    val accent = LocalNocturneAccent.current
    var step by remember { mutableStateOf(1) } // 1 = Enter 4-digit PIN, 2 = Confirm 4-digit PIN
    var firstPin by remember { mutableStateOf("") }
    var secondPin by remember { mutableStateOf("") }
    var recoveryPhrase by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val activePin = if (step == 1) firstPin else secondPin

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.2f))
                .border(1.5.dp, accent, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = NocturneCyan,
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = when {
                isChangingExisting && step == 1 -> "Create New 4-Digit Vault PIN"
                step == 1 -> "Set Up Private Folder Vault"
                else -> "Confirm Your 4-Digit PIN"
            },
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (step == 1) {
                "Enter a 4-digit PIN to encrypt access to your Private Folder"
            } else {
                "Re-enter your 4-digit PIN and optional recovery phrase"
            },
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // 4 Masked Dots
        PinDotsRow(enteredLength = activePin.length, hasError = errorMessage != null)

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage!!,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = NocturneCoral
            )
        }

        if (step == 2) {
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = recoveryPhrase,
                onValueChange = { recoveryPhrase = it },
                label = { Text("Optional Recovery Passcode / Phrase") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = NocturneBorder,
                    focusedContainerColor = NocturneCard,
                    unfocusedContainerColor = NocturneCard,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 320.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        GlassNumericPinPad(
            onDigitClick = { digit ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                errorMessage = null
                if (step == 1) {
                    if (firstPin.length < 4) {
                        firstPin += digit
                        if (firstPin.length == 4) {
                            step = 2
                        }
                    }
                } else {
                    if (secondPin.length < 4) {
                        secondPin += digit
                        if (secondPin.length == 4) {
                            if (secondPin == firstPin) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSavePin(firstPin, recoveryPhrase)
                            } else {
                                errorMessage = "PINs did not match. Try again."
                                firstPin = ""
                                secondPin = ""
                                step = 1
                            }
                        }
                    }
                }
            },
            onBackspace = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (step == 1 && firstPin.isNotEmpty()) {
                    firstPin = firstPin.dropLast(1)
                } else if (step == 2 && secondPin.isNotEmpty()) {
                    secondPin = secondPin.dropLast(1)
                } else if (step == 2 && secondPin.isEmpty()) {
                    step = 1
                    firstPin = ""
                }
            }
        )

        if (onCancel != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(NocturneCard)
                    .border(1.dp, NocturneBorder, CircleShape)
                    .clickable { onCancel() }
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text("Cancel", fontSize = 13.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun VaultPinPadLockView(
    hasRecoveryPhrase: Boolean,
    onVerifyPin: (String) -> Boolean,
    onVerifyRecoveryPhrase: (String) -> Boolean
) {
    val haptic = LocalHapticFeedback.current
    val accent = LocalNocturneAccent.current
    var enteredPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(NocturneCardElevated)
                .border(1.5.dp, accent, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = NocturneAmber,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Private Folder Vault",
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Enter your 4-digit PIN for instant auto-unlock",
            fontSize = 13.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(22.dp))

        PinDotsRow(enteredLength = enteredPin.length, hasError = errorText != null)

        if (errorText != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = errorText!!,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = NocturneCoral
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        GlassNumericPinPad(
            onDigitClick = { digit ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                errorText = null
                if (enteredPin.length < 4) {
                    val next = enteredPin + digit
                    enteredPin = next
                    if (next.length == 4) {
                        val unlocked = onVerifyPin(next)
                        if (unlocked) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            errorText = "Incorrect 4-digit PIN"
                            enteredPin = ""
                        }
                    }
                }
            },
            onBackspace = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (enteredPin.isNotEmpty()) {
                    enteredPin = enteredPin.dropLast(1)
                }
            }
        )

        if (hasRecoveryPhrase) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(NocturneCard)
                    .border(1.dp, NocturneBorder, CircleShape)
                    .clickable { showRecoveryDialog = true }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = NocturneCyan,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Unlock with Recovery Passcode",
                    fontSize = 12.sp,
                    color = NocturneCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showRecoveryDialog) {
        Dialog(onDismissRequest = { showRecoveryDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(NocturneGlassStrong)
                    .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                    .padding(22.dp)
            ) {
                Text(
                    text = "Vault Recovery Passcode",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = recoveryInput,
                    onValueChange = { recoveryInput = it },
                    placeholder = { Text("Enter recovery phrase...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NocturneCyan,
                        unfocusedBorderColor = NocturneBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NocturneCyan)
                            .clickable {
                                if (onVerifyRecoveryPhrase(recoveryInput)) {
                                    showRecoveryDialog = false
                                } else {
                                    errorText = "Recovery phrase did not match"
                                    showRecoveryDialog = false
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) {
                        Text("Unlock Vault", fontWeight = FontWeight.Bold, color = OledBlack, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDotsRow(enteredLength: Int, hasError: Boolean) {
    val accent = LocalNocturneAccent.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until 4) {
            val filled = i < enteredLength
            val dotColor = when {
                hasError -> NocturneCoral
                filled -> NocturneCyan
                else -> Color.White.copy(alpha = 0.14f)
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(
                        width = 1.5.dp,
                        color = if (filled) accent else NocturneBorderHighlight,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun GlassNumericPinPad(
    onDigitClick: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "DEL")
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    when (key) {
                        "" -> {
                            Spacer(modifier = Modifier.size(68.dp))
                        }
                        "DEL" -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(NocturneCard)
                                    .border(1.dp, NocturneBorder, CircleShape)
                                    .clickable { onBackspace() }
                                    .testTag("pin_pad_backspace")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Backspace",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        else -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(NocturneCardElevated)
                                    .border(1.dp, NocturneBorderHighlight, CircleShape)
                                    .clickable { onDigitClick(key) }
                                    .testTag("pin_pad_digit_$key")
                            ) {
                                Text(
                                    text = key,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectVideosForVaultDialog(
    publicVideos: List<VideoItem>,
    onConfirmLock: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalNocturneAccent.current
    var selectedUris by remember { mutableStateOf(setOf<String>()) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Move Videos to Private Vault",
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(publicVideos, key = { it.uri.toString() }) { video ->
                    val uriStr = video.uri.toString()
                    val checked = uriStr in selectedUris
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) accent.copy(alpha = 0.18f) else NocturneCard)
                            .clickable {
                                selectedUris = if (checked) selectedUris - uriStr else selectedUris + uriStr
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selectedUris = if (checked) selectedUris - uriStr else selectedUris + uriStr
                            },
                            colors = CheckboxDefaults.colors(checkedColor = accent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${video.bucketName} • ${formatDuration(video.durationMs)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = TextSecondary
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
                        .background(if (selectedUris.isNotEmpty()) accent else NocturneCard)
                        .clickable(enabled = selectedUris.isNotEmpty()) {
                            onConfirmLock(selectedUris.toList())
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = OledBlack,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Lock ${selectedUris.size} Video(s)",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (selectedUris.isNotEmpty()) OledBlack else TextMuted
                        )
                    }
                }
            }
        }
    }
}
