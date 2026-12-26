package com.example.ui.vault

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import com.example.ui.components.rememberOnyxLazyGridState
import com.example.ui.components.rememberOnyxLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.biometric.AuthenticationResult
import androidx.biometric.BiometricPrompt
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.security.OnyxVaultBiometricHelper
import com.example.security.VaultBiometricStatus
import com.example.security.VaultCryptoPrepResult
import com.example.ui.components.OnyxSwitch
import com.example.ui.theme.AureoleMimicChestDoodle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.OnyxThumbnailLoader
import com.example.locale.OnyxLocaleManager
import com.example.model.LayoutMode
import com.example.model.VideoItem
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.model.withUniqueLazyKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import com.example.ui.components.OnyxAnimatedBadgeCheckbox
import com.example.ui.components.OnyxAnimatedInlineCheckbox
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxMotion
import com.example.ui.components.OnyxSwipeAction
import com.example.ui.components.OnyxSwipeActionRow
import com.example.ui.components.OnyxSwipeActionTone
import com.example.ui.components.OnyxSwipeFadeInSpec
import com.example.ui.components.OnyxSwipeFadeOutSpec
import com.example.ui.components.drawInsetRoundedSelectionBackdrop
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.rememberOnyxReducedMotion
import com.example.ui.components.rememberSelectionModeProgress
import com.example.ui.components.rememberSelectionProgress
import com.example.ui.components.rememberUnselectedDimAlpha
import com.example.ui.components.OnyxSwipePlacementSpec
import com.example.ui.library.OnyxSelectionSelectAllToggleButton
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import com.example.ui.theme.onyxGlassSurface

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrivateVaultScreen(
    isPinConfigured: Boolean,
    isVaultUnlocked: Boolean,
    hasRecoveryPhrase: Boolean,
    vaultVideos: List<VideoItem>,
    publicVideos: List<VideoItem>,
    onBackClick: () -> Unit = {},
    onSetupOrChangePin: (String, String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onVerifyRecoveryPhrase: (String) -> Boolean,
    onLockVaultImmediately: () -> Unit,
    onPlayVaultVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRestoreVideoToPublic: (VideoItem) -> Unit,
    onRestoreVideosToPublic: (List<VideoItem>) -> Unit = { list -> list.forEach(onRestoreVideoToPublic) },
    onDeleteVaultVideos: (List<VideoItem>) -> Unit = {},
    onLockPublicVideosInVault: (List<String>) -> Unit,
    listSwipeGesturesEnabled: Boolean = true,
    isGridView: Boolean = false,
    onToggleGridView: () -> Unit = {},
    layoutMode: LayoutMode = if (isGridView) LayoutMode.GRID else LayoutMode.LIST,
    onCycleLayoutMode: () -> Unit = onToggleGridView,
    thumbnailContent: @Composable (VideoItem, Modifier) -> Unit,
    isScrollSyncEnabled: Boolean = true,
    isBiometricEnabled: Boolean = false,
    isBiometricPromptDismissed: Boolean = false,
    biometricNotice: String? = null,
    onUnlockWithBiometrics: () -> Unit = {},
    onSetBiometricEnabled: (Boolean) -> Unit = {},
    onDismissBiometricPrompt: () -> Unit = {},
    onBiometricKeyInvalidated: () -> Unit = {},
    onPostBiometricNotice: (String) -> Unit = {},
    onClearBiometricNotice: () -> Unit = {},
    isVaultDestinationActive: Boolean = true
) {
    val context = LocalContext.current
    val localizedContext = remember(context) { OnyxLocaleManager.getLocalizedContext(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor
    val haptic = LocalHapticFeedback.current
    var showChangePinFlow by remember { mutableStateOf(false) }
    var showVaultSecurityDialog by remember { mutableStateOf(false) }
    var showBiometricOnboardingDialog by remember { mutableStateOf(false) }
    var wasShowingPinPad by remember { mutableStateOf(!isVaultUnlocked) }
    SideEffect {
        if (isVaultDestinationActive) {
            wasShowingPinPad = !isVaultUnlocked
        }
    }
    var securityDialogFeedback by remember { mutableStateOf<String?>(null) }
    var onboardingFeedback by remember { mutableStateOf<String?>(null) }
    var pendingBiometricOnboarding by rememberSaveable { mutableStateOf(false) }
    var wasUnlockedPreviously by rememberSaveable { mutableStateOf(isVaultUnlocked) }
    var biometricStatus by remember { mutableStateOf(OnyxVaultBiometricHelper.checkBiometricStatus(context)) }
    var showAddVideosDialog by remember { mutableStateOf(false) }
    var selectedVaultUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var vaultVideosToDelete by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var optimisticallyRemovedKeys by remember { mutableStateOf(emptySet<String>()) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricStatus = OnyxVaultBiometricHelper.checkBiometricStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentIsBiometricEnabled by rememberUpdatedState(isBiometricEnabled)
    val currentIsBiometricPromptDismissed by rememberUpdatedState(isBiometricPromptDismissed)
    val currentOnSetBiometricEnabled by rememberUpdatedState(onSetBiometricEnabled)
    val currentOnClearBiometricNotice by rememberUpdatedState(onClearBiometricNotice)

    // Single Compose biometric launcher for enabling fingerprint from onboarding or Vault Security sheet.
    val enableBiometricLauncher = rememberAuthenticationLauncher(
        resultCallback = { result ->
            when (result) {
                is AuthenticationResult.Success -> {
                    securityDialogFeedback = null
                    onboardingFeedback = null
                    showBiometricOnboardingDialog = false
                    pendingBiometricOnboarding = false
                    currentOnClearBiometricNotice()
                    currentOnSetBiometricEnabled(true)
                }
                is AuthenticationResult.CustomFallbackSelected -> {
                    // Stay disabled on explicit fallback/cancel.
                }
                is AuthenticationResult.Error -> {
                    if (
                        result.errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                        result.errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                    ) {
                        val msg = localizedContext.getString(R.string.vault_biometric_too_many_attempts_later)
                        if (showVaultSecurityDialog) {
                            securityDialogFeedback = msg
                        } else if (showBiometricOnboardingDialog) {
                            onboardingFeedback = msg
                        }
                    }
                }
            }
        }
    )

    val launchEnableBiometricScan: () -> Unit = {
        securityDialogFeedback = null
        onboardingFeedback = null
        val enableTitle = localizedContext.getString(R.string.vault_biometric_enable_title)
        val enableSubtitle = localizedContext.getString(R.string.vault_biometric_enable_subtitle)
        val cancelLabel = localizedContext.getString(R.string.action_cancel)
        when (val prep = OnyxVaultBiometricHelper.prepareStrongCryptoObject()) {
            is VaultCryptoPrepResult.Ready -> {
                enableBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = enableTitle,
                        subtitle = enableSubtitle,
                        fallbackText = cancelLabel,
                        cryptoObject = prep.cryptoObject
                    )
                )
            }
            VaultCryptoPrepResult.EnrollmentChanged -> {
                // Retry fresh key after invalidation so first-time enrollment proceeds seamlessly.
                val retry = OnyxVaultBiometricHelper.prepareStrongCryptoObject()
                val crypto = (retry as? VaultCryptoPrepResult.Ready)?.cryptoObject
                enableBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = enableTitle,
                        subtitle = enableSubtitle,
                        fallbackText = cancelLabel,
                        cryptoObject = crypto
                    )
                )
            }
            VaultCryptoPrepResult.FallbackWithoutCrypto -> {
                enableBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = enableTitle,
                        subtitle = enableSubtitle,
                        fallbackText = cancelLabel,
                        cryptoObject = null
                    )
                )
            }
        }
    }

    LaunchedEffect(isVaultUnlocked, showChangePinFlow, isBiometricEnabled, isBiometricPromptDismissed, biometricStatus) {
        val justUnlocked = !wasUnlockedPreviously && isVaultUnlocked
        wasUnlockedPreviously = isVaultUnlocked
        if (justUnlocked && !currentIsBiometricEnabled && !currentIsBiometricPromptDismissed && biometricStatus == VaultBiometricStatus.READY) {
            pendingBiometricOnboarding = true
        }
        if (
            pendingBiometricOnboarding &&
            isVaultUnlocked &&
            !showChangePinFlow &&
            !isBiometricEnabled &&
            !isBiometricPromptDismissed &&
            biometricStatus == VaultBiometricStatus.READY
        ) {
            showBiometricOnboardingDialog = true
        }
    }

    val isVaultSelectionActive = selectedVaultUris.isNotEmpty() && isVaultUnlocked && !showChangePinFlow

    LaunchedEffect(vaultVideos) {
        if (optimisticallyRemovedKeys.isNotEmpty()) {
            val liveKeys = vaultVideos.mapTo(HashSet(vaultVideos.size)) {
                "${it.path.ifBlank { it.uri.toString() }}|${it.uri}"
            }
            val stillPresent = optimisticallyRemovedKeys.filterTo(LinkedHashSet()) { it in liveKeys }
            if (stillPresent.size != optimisticallyRemovedKeys.size) {
                optimisticallyRemovedKeys = stillPresent
            }
        }
    }

    LaunchedEffect(optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isNotEmpty()) {
            delay(1500L)
            optimisticallyRemovedKeys = emptySet()
        }
    }

    val visibleVaultVideos = remember(vaultVideos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) {
            vaultVideos
        } else {
            vaultVideos.filterNot {
                "${it.path.ifBlank { it.uri.toString() }}|${it.uri}" in optimisticallyRemovedKeys
            }
        }
    }

    LaunchedEffect(vaultVideos, isVaultUnlocked, showChangePinFlow) {
        if (!isVaultUnlocked || showChangePinFlow || vaultVideos.isEmpty()) {
            selectedVaultUris = emptySet()
        } else {
            val validUris = vaultVideos.map { it.uri.toString() }.toSet()
            val pruned = selectedVaultUris.filterTo(mutableSetOf()) { it in validUris }
            if (pruned.size != selectedVaultUris.size) {
                selectedVaultUris = pruned
            }
        }
    }

    BackHandler(enabled = isVaultSelectionActive) {
        selectedVaultUris = emptySet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("private_vault_screen")
    ) {
        // Clean Top Header Bar (`← Vault` on left, minimal optional + and Key/PIN icon buttons on right)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("vault_header_bar")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = {
                        selectedVaultUris = emptySet()
                        onBackClick()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                        .testTag("library_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.vault_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = TextPrimary
                )
            }

            if (isPinConfigured && isVaultUnlocked && !showChangePinFlow) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.glassSurfaceColor)
                            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                            .clickable(onClick = onCycleLayoutMode)
                            .testTag("vault_view_toggle_button")
                    ) {
                        Icon(
                            imageVector = when (layoutMode) {
                                LayoutMode.LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
                                LayoutMode.COMPACT_LIST -> Icons.Default.ViewHeadline
                                LayoutMode.GRID -> Icons.Default.GridView
                            },
                            contentDescription = stringResource(
                                when (layoutMode) {
                                    LayoutMode.LIST -> R.string.layout_desc_clean_list
                                    LayoutMode.COMPACT_LIST -> R.string.layout_desc_compact_list
                                    LayoutMode.GRID -> R.string.layout_desc_cinema_grid
                                }
                            ),
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (vaultVideos.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(onyxTheme.glassSurfaceColor)
                                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                                .clickable { showAddVideosDialog = true }
                                .testTag("vault_add_videos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.vault_cd_add_videos),
                                tint = TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.glassSurfaceColor)
                            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                            .clickable {
                                securityDialogFeedback = null
                                biometricStatus = OnyxVaultBiometricHelper.checkBiometricStatus(context)
                                showVaultSecurityDialog = true
                            }
                            .testTag("vault_change_pin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = stringResource(R.string.vault_security_title),
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (!isPinConfigured || showChangePinFlow) {
                val isInitialSetup = !isPinConfigured
                VaultPinSetupView(
                    isChangingExisting = showChangePinFlow,
                    onSavePin = { pin, recovery ->
                        onSetupOrChangePin(pin, recovery)
                        showChangePinFlow = false
                        if (isInitialSetup && !isBiometricEnabled && !isBiometricPromptDismissed && biometricStatus == VaultBiometricStatus.READY) {
                            pendingBiometricOnboarding = true
                        }
                    },
                    onCancel = if (showChangePinFlow) {
                        { showChangePinFlow = false }
                    } else null,
                    onBackExit = onBackClick,
                    enableInternalBackHandler = showChangePinFlow
                )
            } else if (!isVaultUnlocked) {
                if (isVaultDestinationActive || wasShowingPinPad) {
                    VaultPinPadLockView(
                        hasRecoveryPhrase = hasRecoveryPhrase,
                        onVerifyPin = onVerifyPin,
                        onVerifyRecoveryPhrase = onVerifyRecoveryPhrase,
                        onBackClick = onBackClick,
                        enableInternalBackHandler = false,
                        isBiometricEnabled = isBiometricEnabled,
                        biometricNotice = biometricNotice,
                        onUnlockWithBiometrics = onUnlockWithBiometrics,
                        onBiometricKeyInvalidated = onBiometricKeyInvalidated,
                        onPostBiometricNotice = onPostBiometricNotice,
                        onClearBiometricNotice = onClearBiometricNotice,
                        isVaultDestinationActive = isVaultDestinationActive,
                        isVaultUnlocked = isVaultUnlocked
                    )
                } else {
                    // Exiting an unlocked Vault: never swap in PIN pad or flash biometric sheet.
                    Spacer(modifier = Modifier.fillMaxSize())
                }
            } else {
                // Unlocked Private Vault Content: ONLY clean centered empty state OR clean borderless list
                if (visibleVaultVideos.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (onyxTheme.isAureoleTheme) {
                                AureoleMimicChestDoodle(isLight = onyxTheme.isLightTheme)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = accent.copy(alpha = 0.75f),
                                    modifier = Modifier.size(56.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.vault_empty_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    if (onyxTheme.isAureoleTheme) R.string.theme_aureole_empty_vault
                                    else R.string.vault_empty_body
                                ),
                                fontSize = 13.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(onyxTheme.glassSurfaceColor)
                                    .border(onyxTheme.glassBorderWidth, accent, CircleShape)
                                    .clickable { showAddVideosDialog = true }
                                    .padding(horizontal = 22.dp, vertical = 11.dp)
                                    .testTag("vault_select_videos_empty_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_select_videos_cta),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                } else {
                    val thumbShape = remember(onyxTheme.thumbnailCornerRadius) {
                        RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
                    }
                    val badgeShape4Dp = remember { RoundedCornerShape(4.dp) }
                    val thumbH = onyxTheme.rowThumbnailHeight
                    val thumbW = (thumbH.value * 16f / 9f).dp
                    val selectedVaultItems = remember(vaultVideos, selectedVaultUris) {
                        vaultVideos.filter { it.uri.toString() in selectedVaultUris }
                    }
                    val allVaultSelected = vaultVideos.isNotEmpty() &&
                        selectedVaultUris.size == vaultVideos.size &&
                        vaultVideos.all { it.uri.toString() in selectedVaultUris }

                    val dockBottomClearance = LocalOnyxDockBottomClearance.current
                    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val listBaseBottomPadding = if (dockBottomClearance > 0.dp) {
                        dockBottomClearance + 28.dp
                    } else {
                        navBarInset + 32.dp
                    }
                    val listBottomPadding = if (isVaultSelectionActive) {
                        listBaseBottomPadding + 124.dp
                    } else {
                        listBaseBottomPadding
                    }

                    val vaultContext = LocalContext.current
                    val latestVaultVideos by rememberUpdatedState(visibleVaultVideos)
                    val keyedVaultVideos = remember(visibleVaultVideos) {
                        visibleVaultVideos.withUniqueLazyKeys { it.stableItemKey }
                    }

                    if (layoutMode == LayoutMode.GRID) {
                        val vaultGridState = rememberOnyxLazyGridState(prefetchLineCount = 2)
                        LaunchedEffect(vaultGridState) {
                            snapshotFlow {
                                if (vaultGridState.isScrollInProgress) {
                                    null
                                } else {
                                    vaultGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                                }
                            }
                                .distinctUntilChanged()
                                .collectLatest { lastVisibleIdx ->
                                    if (lastVisibleIdx == null) return@collectLatest
                                    delay(70L)
                                    if (vaultGridState.isScrollInProgress) return@collectLatest
                                    val currentList = latestVaultVideos
                                    if (lastVisibleIdx >= 0 && lastVisibleIdx + 1 < currentList.size) {
                                        val endIdx = (lastVisibleIdx + 4).coerceAtMost(currentList.lastIndex)
                                        val targets = currentList.subList(lastVisibleIdx + 1, endIdx + 1).toList()
                                        withContext(Dispatchers.IO) {
                                            targets.forEach { target ->
                                                if (OnyxThumbnailLoader.getFromMemory(target, isVault = true) == null) {
                                                    OnyxThumbnailLoader.loadThumbnail(
                                                        context = vaultContext,
                                                        video = target,
                                                        isVault = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                        }
                        OnyxAutoHideScrollStateSync(gridState = vaultGridState, enabled = isScrollSyncEnabled)
                        val itemReducedMotion = rememberOnyxReducedMotion()
                        val itemPlacementSpec = remember(itemReducedMotion) {
                            OnyxMotion.itemPlacementSpec(itemReducedMotion)
                        }
                        LazyVerticalGrid(
                            state = vaultGridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = listBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("vault_videos_grid")
                        ) {
                            items(
                                items = keyedVaultVideos,
                                key = { it.second },
                                contentType = { "vault_video_grid_card" }
                            ) { (video, _) ->
                                val uriStr = video.uriString
                                val itemKey = video.stableItemKey
                                val isSelected = uriStr in selectedVaultUris
                                val durationLabel = video.formattedDuration
                                val metaLabel = video.vaultMetaLine
                                val toggleSelection: () -> Unit = remember(uriStr, isSelected) {
                                    {
                                        selectedVaultUris = if (isSelected) {
                                            selectedVaultUris - uriStr
                                        } else {
                                            selectedVaultUris + uriStr
                                        }
                                    }
                                }
                                var showCardMenu by remember(itemKey) { mutableStateOf(false) }

                                val selectionProgressState = rememberSelectionProgress(isSelected)
                                val dimAlphaState = rememberUnselectedDimAlpha(isVaultSelectionActive, isSelected)
                                val modeProgressState = rememberSelectionModeProgress(isVaultSelectionActive)
                                val isLightTheme = onyxTheme.isLightTheme
                                val cardInteractionSource = remember(itemKey) { MutableInteractionSource() }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = null,
                                            fadeOutSpec = null,
                                            placementSpec = itemPlacementSpec
                                        )
                                        .drawBehind {
                                            drawInsetRoundedSelectionBackdrop(
                                                progress = selectionProgressState.value,
                                                isLightTheme = isLightTheme,
                                                horizontalInset = 0.dp,
                                                verticalInset = 0.dp,
                                                cornerRadius = onyxTheme.thumbnailCornerRadius + 2.dp
                                            )
                                        }
                                        .graphicsLayer {
                                            alpha = dimAlphaState.value
                                            val p = selectionProgressState.value
                                            val s = 1f + (OnyxMotion.SelectedCardInsetScale - 1f) * p
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .combinedClickable(
                                            interactionSource = cardInteractionSource,
                                            indication = null,
                                            onClick = {
                                                if (isVaultSelectionActive) {
                                                    haptic.performSelectionToggleHaptic()
                                                    toggleSelection()
                                                } else {
                                                    onPlayVaultVideo(video, visibleVaultVideos)
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                toggleSelection()
                                            }
                                        )
                                        .testTag("vault_grid_item_${video.id}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(thumbShape)
                                            .background(Color(0xFF141416))
                                            .border(
                                                width = 0.6.dp,
                                                color = Color.White.copy(alpha = 0.10f),
                                                shape = thumbShape
                                            )
                                    ) {
                                        thumbnailContent(
                                            video,
                                            Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    val s = 1f + (OnyxMotion.SelectedThumbZoomScale - 1f) * selectionProgressState.value
                                                    scaleX = s
                                                    scaleY = s
                                                }
                                        )
                                        OnyxAnimatedBadgeCheckbox(
                                            visible = isVaultSelectionActive,
                                            isSelected = isSelected,
                                            contentDescription = stringResource(R.string.vault_cd_select_video),
                                            accentColor = accent,
                                            compact = true,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                        )
                                        if (durationLabel.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                                    .clip(badgeShape4Dp)
                                                    .background(OledBlack.copy(alpha = 0.82f))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = durationLabel,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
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
                                            if (metaLabel.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = metaLabel,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 10.5.sp,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier.graphicsLayer {
                                                alpha = 1f - modeProgressState.value.coerceIn(0f, 1f)
                                            }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.TopEnd,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable(enabled = !isVaultSelectionActive) { showCardMenu = true }
                                                    .padding(4.dp)
                                                    .testTag("vault_grid_more_${video.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = if (isVaultSelectionActive) null else stringResource(R.string.vault_cd_video_actions),
                                                    tint = TextSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                    expanded = showCardMenu,
                                                    onDismissRequest = { showCardMenu = false },
                                                    shape = RoundedCornerShape(14.dp),
                                                    containerColor = if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else onyxTheme.glassSurfaceColor,
                                                    tonalElevation = 0.dp,
                                                    shadowElevation = 0.dp,
                                                    border = BorderStroke(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor)
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.action_play), color = TextPrimary, fontSize = 13.sp) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.PlayArrow,
                                                                contentDescription = null,
                                                                tint = TextPrimary,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showCardMenu = false
                                                            onPlayVaultVideo(video, visibleVaultVideos)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.vault_restore_to_public), color = TextPrimary, fontSize = 13.sp) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.LockOpen,
                                                                contentDescription = null,
                                                                tint = TextPrimary,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showCardMenu = false
                                                            optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                                            onRestoreVideoToPublic(video)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.action_delete), color = NocturneCoral, fontSize = 13.sp) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.DeleteOutline,
                                                                contentDescription = null,
                                                                tint = NocturneCoral,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showCardMenu = false
                                                            vaultVideosToDelete = listOf(video)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                        val vaultListState = rememberOnyxLazyListState(prefetchItemCount = 4)
                        LaunchedEffect(vaultListState) {
                            snapshotFlow {
                                if (vaultListState.isScrollInProgress) {
                                    null
                                } else {
                                    vaultListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                                }
                            }
                                .distinctUntilChanged()
                                .collectLatest { lastVisibleIdx ->
                                    if (lastVisibleIdx == null) return@collectLatest
                                    delay(70L)
                                    if (vaultListState.isScrollInProgress) return@collectLatest
                                    val currentList = latestVaultVideos
                                    if (lastVisibleIdx >= 0 && lastVisibleIdx + 1 < currentList.size) {
                                        val endIdx = (lastVisibleIdx + 4).coerceAtMost(currentList.lastIndex)
                                        val targets = currentList.subList(lastVisibleIdx + 1, endIdx + 1).toList()
                                        withContext(Dispatchers.IO) {
                                            targets.forEach { target ->
                                                if (OnyxThumbnailLoader.getFromMemory(target, isVault = true) == null) {
                                                    OnyxThumbnailLoader.loadThumbnail(
                                                        context = vaultContext,
                                                        video = target,
                                                        isVault = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                        }

                        val isCompactList = layoutMode == LayoutMode.COMPACT_LIST
                        val compactThumbH = (onyxTheme.rowThumbnailHeight * 0.85f).coerceAtLeast(42.dp)
                        val compactThumbW = (onyxTheme.rowVideoThumbWidth * 0.85f).coerceAtLeast(72.dp)
                        val compactVerticalPad = (onyxTheme.rowVerticalPadding * 0.7f).coerceAtLeast(4.dp)
                        OnyxAutoHideScrollStateSync(listState = vaultListState, enabled = isScrollSyncEnabled)
                        val itemReducedMotion = rememberOnyxReducedMotion()
                        val itemPlacementSpec = remember(itemReducedMotion) {
                            OnyxMotion.itemPlacementSpec(itemReducedMotion)
                        }
                        LazyColumn(
                            state = vaultListState,
                            contentPadding = PaddingValues(bottom = listBottomPadding),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(if (isCompactList) "vault_videos_compact_list" else "vault_videos_list")
                        ) {
                        items(
                            items = keyedVaultVideos,
                            key = { it.second },
                            contentType = { if (isCompactList) "vault_video_compact_row" else "vault_video_row" }
                        ) { (video, _) ->
                            val uriStr = video.uriString
                            val itemKey = video.stableItemKey
                            val isSelected = uriStr in selectedVaultUris
                            val durationLabel = video.formattedDuration
                            val metaLabel = video.vaultMetaLine
                            val toggleSelection: () -> Unit = remember(uriStr, isSelected) {
                                {
                                    selectedVaultUris = if (isSelected) {
                                        selectedVaultUris - uriStr
                                    } else {
                                        selectedVaultUris + uriStr
                                    }
                                }
                            }
                            val restoreActionLabel = stringResource(R.string.action_restore)
                            val deleteActionLabel = stringResource(R.string.action_delete)
                            val restoreSwipeAction = remember(video, itemKey, onRestoreVideoToPublic, restoreActionLabel) {
                                OnyxSwipeAction(
                                    label = restoreActionLabel,
                                    icon = Icons.Default.LockOpen,
                                    tone = OnyxSwipeActionTone.ACCENT,
                                    dismissOnTrigger = true,
                                    onTrigger = {
                                        optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                        onRestoreVideoToPublic(video)
                                    }
                                )
                            }
                            val deleteSwipeAction = remember(video, deleteActionLabel) {
                                OnyxSwipeAction(
                                    label = deleteActionLabel,
                                    icon = Icons.Default.DeleteOutline,
                                    tone = OnyxSwipeActionTone.DESTRUCTIVE,
                                    onTrigger = { vaultVideosToDelete = listOf(video) }
                                )
                            }
                            val rowThumbH = if (isCompactList) compactThumbH else thumbH
                            val rowThumbW = if (isCompactList) compactThumbW else thumbW
                            val rowVerticalPad = if (isCompactList) compactVerticalPad else onyxTheme.rowVerticalPadding
                            var showRowMenu by remember(itemKey) { mutableStateOf(false) }

                            Column(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                    placementSpec = itemPlacementSpec
                                )
                            ) {
                                OnyxSwipeActionRow(
                                    enabled = listSwipeGesturesEnabled && !isVaultSelectionActive,
                                    startAction = restoreSwipeAction,
                                    endAction = deleteSwipeAction
                                ) {
                                    val selectionProgressState = rememberSelectionProgress(isSelected)
                                    val dimAlphaState = rememberUnselectedDimAlpha(isVaultSelectionActive, isSelected)
                                    val modeProgressState = rememberSelectionModeProgress(isVaultSelectionActive)
                                    val isLightTheme = onyxTheme.isLightTheme
                                    val rowInteractionSource = remember(itemKey) { MutableInteractionSource() }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { alpha = dimAlphaState.value }
                                            .drawBehind {
                                                drawInsetRoundedSelectionBackdrop(
                                                    progress = selectionProgressState.value,
                                                    isLightTheme = isLightTheme
                                                )
                                            }
                                            .combinedClickable(
                                                interactionSource = rowInteractionSource,
                                                indication = null,
                                                onClick = {
                                                    if (isVaultSelectionActive) {
                                                        haptic.performSelectionToggleHaptic()
                                                        toggleSelection()
                                                    } else {
                                                        onPlayVaultVideo(video, visibleVaultVideos)
                                                    }
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    toggleSelection()
                                                }
                                            )
                                            .padding(horizontal = 16.dp, vertical = rowVerticalPad)
                                            .testTag(
                                                if (isCompactList) "vault_compact_item_${video.id}"
                                                else "vault_video_item_${video.id}"
                                            )
                                    ) {
                                        OnyxAnimatedInlineCheckbox(
                                            visible = isVaultSelectionActive,
                                            isSelected = isSelected,
                                            contentDescription = stringResource(R.string.vault_cd_select_video),
                                            checkedTint = accent,
                                            uncheckedTint = TextSecondary
                                        )

                                        Box(
                                            modifier = Modifier
                                                .width(rowThumbW)
                                                .height(rowThumbH)
                                                .clip(thumbShape)
                                                .background(Color(0xFF141416))
                                                .border(
                                                    width = 0.6.dp,
                                                    color = Color.White.copy(alpha = 0.10f),
                                                    shape = thumbShape
                                                )
                                        ) {
                                            thumbnailContent(
                                                video,
                                                Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        val s = 1f + (OnyxMotion.SelectedThumbZoomScale - 1f) * selectionProgressState.value
                                                        scaleX = s
                                                        scaleY = s
                                                    }
                                            )
                                            if (durationLabel.isNotEmpty()) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(4.dp)
                                                        .clip(badgeShape4Dp)
                                                        .background(OledBlack.copy(alpha = 0.82f))
                                                        .padding(
                                                            horizontal = if (isCompactList) 4.dp else 5.dp,
                                                            vertical = 1.dp
                                                        )
                                                ) {
                                                    Text(
                                                        text = durationLabel,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 9.sp,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(14.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = video.title,
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = if (isCompactList) FontWeight.Normal else FontWeight.SemiBold,
                                                fontSize = if (isCompactList) 14.sp else 15.sp,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = metaLabel,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 11.sp,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (isCompactList) {
                                            Box(
                                                modifier = Modifier.graphicsLayer {
                                                    alpha = 1f - modeProgressState.value.coerceIn(0f, 1f)
                                                }
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .clickable(enabled = !isVaultSelectionActive) { showRowMenu = true }
                                                        .padding(6.dp)
                                                        .testTag("vault_compact_more_${video.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MoreVert,
                                                        contentDescription = if (isVaultSelectionActive) null else stringResource(R.string.vault_cd_video_actions),
                                                        tint = TextSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = showRowMenu,
                                                    onDismissRequest = { showRowMenu = false },
                                                    shape = RoundedCornerShape(14.dp),
                                                    containerColor = if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else onyxTheme.glassSurfaceColor,
                                                    tonalElevation = 0.dp,
                                                    shadowElevation = 0.dp,
                                                    border = BorderStroke(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor)
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.action_play), color = TextPrimary, fontSize = 13.sp) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.PlayArrow,
                                                                contentDescription = null,
                                                                tint = TextPrimary,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showRowMenu = false
                                                            onPlayVaultVideo(video, visibleVaultVideos)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.vault_restore_to_public), color = TextPrimary, fontSize = 13.sp) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.LockOpen,
                                                                contentDescription = null,
                                                                tint = TextPrimary,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showRowMenu = false
                                                            optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                                            onRestoreVideoToPublic(video)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.action_delete), color = NocturneCoral, fontSize = 13.sp) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.DeleteOutline,
                                                                contentDescription = null,
                                                                tint = NocturneCoral,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = {
                                                            showRowMenu = false
                                                            vaultVideosToDelete = listOf(video)
                                                        }
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.width(8.dp))

                                            Box(
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        alpha = 1f - modeProgressState.value.coerceIn(0f, 1f)
                                                    }
                                                    .clip(CircleShape)
                                                    .background(onyxTheme.glassSurfaceColor)
                                                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                                                    .clickable(enabled = !isVaultSelectionActive) { onRestoreVideoToPublic(video) }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                                    .testTag("vault_restore_video_${video.id}")
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.LockOpen,
                                                        contentDescription = if (isVaultSelectionActive) null else stringResource(R.string.action_restore),
                                                        tint = TextPrimary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = stringResource(R.string.action_restore),
                                                        fontFamily = SpaceGroteskFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 11.sp,
                                                        color = TextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    color = onyxTheme.hairlineDividerColor,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 16.dp + rowThumbW + 14.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                    }

                    // Floating Vault Multi-Select Batch Action Bar positioned cleanly ABOVE the floating bottom nav pill
                    val selectionBarBottomPadding = if (dockBottomClearance > 0.dp) {
                        dockBottomClearance + 4.dp
                    } else {
                        navBarInset + 12.dp
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = selectionBarBottomPadding)
                    ) {
                        val reducedMotion = rememberOnyxReducedMotion()
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isVaultSelectionActive,
                            enter = OnyxMotion.selectionBarEnter(reducedMotion),
                            exit = OnyxMotion.selectionBarExit(reducedMotion)
                        ) {
                            VaultMultiSelectBatchBar(
                                selectedCount = selectedVaultUris.size,
                                allSelected = allVaultSelected,
                                accentColor = accent,
                                onRestoreSelected = {
                                    if (selectedVaultItems.isNotEmpty()) {
                                        onRestoreVideosToPublic(selectedVaultItems)
                                        selectedVaultUris = emptySet()
                                    }
                                },
                                onDeleteSelected = {
                                    if (selectedVaultItems.isNotEmpty()) {
                                        vaultVideosToDelete = selectedVaultItems
                                    }
                                },
                                onToggleSelectAll = {
                                    selectedVaultUris = if (allVaultSelected) {
                                        emptySet()
                                    } else {
                                        vaultVideos.map { it.uri.toString() }.toSet()
                                    }
                                },
                                onClearSelection = { selectedVaultUris = emptySet() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (vaultVideosToDelete.isNotEmpty()) {
        val targets = vaultVideosToDelete
        DeleteVaultVideosConfirmDialog(
            videos = targets,
            onConfirmDelete = {
                val targetKeys = targets.map {
                    "${it.path.ifBlank { it.uri.toString() }}|${it.uri}"
                }
                optimisticallyRemovedKeys = optimisticallyRemovedKeys + targetKeys
                onDeleteVaultVideos(targets)
                selectedVaultUris = emptySet()
                vaultVideosToDelete = emptyList()
            },
            onDismiss = { vaultVideosToDelete = emptyList() }
        )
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

    if (showVaultSecurityDialog && isPinConfigured && isVaultUnlocked) {
        VaultSecurityDialog(
            biometricStatus = biometricStatus,
            isBiometricEnabled = isBiometricEnabled,
            feedbackText = securityDialogFeedback,
            onToggleBiometric = { enabled ->
                if (enabled) {
                    launchEnableBiometricScan()
                } else {
                    securityDialogFeedback = null
                    onSetBiometricEnabled(false)
                }
            },
            onChangePin = {
                showVaultSecurityDialog = false
                showChangePinFlow = true
            },
            onDismiss = {
                securityDialogFeedback = null
                showVaultSecurityDialog = false
            }
        )
    }

    if (
        showBiometricOnboardingDialog &&
        isPinConfigured &&
        isVaultUnlocked &&
        !showChangePinFlow &&
        !isBiometricEnabled &&
        !isBiometricPromptDismissed &&
        biometricStatus == VaultBiometricStatus.READY
    ) {
        VaultBiometricOnboardingDialog(
            feedbackText = onboardingFeedback,
            onEnable = launchEnableBiometricScan,
            onNotNow = {
                onboardingFeedback = null
                pendingBiometricOnboarding = false
                showBiometricOnboardingDialog = false
                onDismissBiometricPrompt()
            }
        )
    }
}

@Composable
private fun VaultMultiSelectBatchBar(
    selectedCount: Int,
    allSelected: Boolean,
    accentColor: Color,
    onRestoreSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onyxGlassSurface(
                shape = RoundedCornerShape(22.dp),
                theme = onyxTheme,
                useLiveBackdropBlur = false,
                isModal = true
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("vault_multi_select_batch_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(OnyxActivePill)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.selected_count_format, selectedCount),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TextPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OnyxSelectionSelectAllToggleButton(
                    allSelected = allSelected,
                    accentColor = accentColor,
                    selectContentDescription = stringResource(R.string.cd_select_all),
                    deselectContentDescription = stringResource(R.string.cd_deselect_all),
                    animationLabel = "VaultSelectAllMorph",
                    testTag = "vault_batch_select_all_button",
                    onClick = onToggleSelectAll
                )

                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("vault_batch_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_selection),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(OnyxActivePill)
                    .clickable(onClick = onRestoreSelected)
                    .padding(vertical = 10.dp, horizontal = 8.dp)
                    .testTag("vault_batch_restore_button")
            ) {
                Icon(
                    imageVector = Icons.Default.LockOpen,
                    contentDescription = stringResource(R.string.vault_cd_restore_selected),
                    tint = TextPrimary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_restore),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
            }

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(OnyxActivePill)
                    .clickable(onClick = onDeleteSelected)
                    .padding(vertical = 10.dp, horizontal = 8.dp)
                    .testTag("vault_batch_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.vault_cd_delete_selected),
                    tint = NocturneCoral,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_delete),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = NocturneCoral
                )
            }
        }
    }
}

@Composable
private fun DeleteVaultVideosConfirmDialog(
    videos: List<VideoItem>,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    if (videos.isEmpty()) return
    val onyxTheme = LocalOnyxThemeState.current
    val isSingle = videos.size == 1
    val dialogTitle = pluralStringResource(R.plurals.vault_delete_videos_dialog_title, videos.size, videos.size)
    val namesPreview = if (isSingle) {
        "\"${videos.first().displayName.ifBlank { videos.first().title }}\""
    } else {
        val firstThree = videos.take(3).joinToString(", ") { "\"${it.title}\"" }
        if (videos.size > 3) stringResource(R.string.names_and_more_format, firstThree, videos.size - 3) else firstThree
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .onyxGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    theme = onyxTheme,
                    useLiveBackdropBlur = false,
                    isModal = true
                )
                .padding(20.dp)
                .testTag("delete_vault_videos_confirm_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NocturneCoral)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = dialogTitle,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.vault_delete_confirm_body, namesPreview),
                fontSize = 14.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onConfirmDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (onyxTheme.isLightTheme) Color(0xFFDC2626) else Color(0xFF4A1820),
                        contentColor = if (onyxTheme.isLightTheme) Color.White else NocturneCoral
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_vault_videos_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontWeight = FontWeight.Bold,
                        color = if (onyxTheme.isLightTheme) Color.White else NocturneCoral
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultSecurityDialog(
    biometricStatus: VaultBiometricStatus,
    isBiometricEnabled: Boolean,
    feedbackText: String?,
    onToggleBiometric: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor
    val canToggleBiometric = biometricStatus == VaultBiometricStatus.READY || isBiometricEnabled

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .onyxGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    theme = onyxTheme,
                    useLiveBackdropBlur = false,
                    isModal = true
                )
                .padding(22.dp)
                .testTag("vault_security_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.vault_security_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (biometricStatus != VaultBiometricStatus.UNAVAILABLE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(16.dp))
                        .clickable(enabled = canToggleBiometric) {
                            onToggleBiometric(!isBiometricEnabled)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("vault_security_biometric_row")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = if (canToggleBiometric && isBiometricEnabled) accent else TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.vault_fingerprint_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (canToggleBiometric) TextPrimary else TextMuted
                            )
                            Text(
                                text = stringResource(
                                    if (biometricStatus == VaultBiometricStatus.NONE_ENROLLED && !isBiometricEnabled) {
                                        R.string.vault_fingerprint_enroll_first
                                    } else {
                                        R.string.vault_fingerprint_class3_desc
                                    }
                                ),
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OnyxSwitch(
                        checked = isBiometricEnabled,
                        enabled = canToggleBiometric,
                        onCheckedChange = onToggleBiometric
                    )
                }

                if (feedbackText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = feedbackText,
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(onyxTheme.glassSurfaceColor)
                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(16.dp))
                    .clickable(onClick = onChangePin)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("vault_security_change_pin_row")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.vault_change_pin_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.vault_change_pin_desc),
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_done), color = accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun VaultBiometricOnboardingDialog(
    feedbackText: String?,
    onEnable: () -> Unit,
    onNotNow: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor

    Dialog(onDismissRequest = onNotNow) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .onyxGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    theme = onyxTheme,
                    useLiveBackdropBlur = false,
                    isModal = true
                )
                .padding(24.dp)
                .testTag("vault_biometric_onboarding_dialog")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.35f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.vault_enable_fingerprint_prompt_title),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.vault_enable_fingerprint_prompt_body),
                fontSize = 13.5.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (feedbackText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = feedbackText,
                    fontSize = 12.sp,
                    color = accent,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onNotNow,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_biometric_onboarding_not_now")
                ) {
                    Text(stringResource(R.string.action_not_now), color = TextSecondary, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onEnable,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = contrastContentColor(accent)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_biometric_onboarding_enable")
                ) {
                    Text(stringResource(R.string.action_enable), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VaultPinSetupView(
    isChangingExisting: Boolean,
    onSavePin: (String, String) -> Unit,
    onCancel: (() -> Unit)?,
    onBackExit: () -> Unit = {},
    enableInternalBackHandler: Boolean = true
) {
    BackHandler(enabled = enableInternalBackHandler) {
        if (onCancel != null) {
            onCancel()
        } else {
            onBackExit()
        }
    }
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val accent = onyxTheme.accentColor
    val dockBottomClearance = LocalOnyxDockBottomClearance.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pinBottomClearance = if (dockBottomClearance > 0.dp) {
        dockBottomClearance + 16.dp
    } else {
        navBarInset + 20.dp
    }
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
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = pinBottomClearance)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .onyxGlassSurface(
                    shape = CircleShape,
                    theme = onyxTheme,
                    useLiveBackdropBlur = false,
                    isElevated = true
                )
                .border(
                    width = 1.4.dp,
                    color = accent.copy(alpha = if (onyxTheme.isLightTheme) 0.55f else 0.72f),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val pinMismatchError = stringResource(R.string.vault_pin_mismatch_error)
        Text(
            text = stringResource(
                when {
                    isChangingExisting && step == 1 -> R.string.vault_pin_create_new_title
                    step == 1 -> R.string.vault_pin_setup_title
                    else -> R.string.vault_pin_confirm_title
                }
            ),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(
                if (step == 1) R.string.vault_pin_enter_setup_desc
                else R.string.vault_pin_reenter_desc
            ),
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
                                errorMessage = pinMismatchError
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
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .onyxGlassSurface(
                        shape = CircleShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .clickable { onCancel() }
                    .padding(horizontal = 20.dp, vertical = 9.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun VaultPinPadLockView(
    hasRecoveryPhrase: Boolean,
    onVerifyPin: (String) -> Boolean,
    onVerifyRecoveryPhrase: (String) -> Boolean,
    onBackClick: () -> Unit = {},
    showTopBackArrow: Boolean = false,
    enableInternalBackHandler: Boolean = true,
    isBiometricEnabled: Boolean = false,
    biometricNotice: String? = null,
    onUnlockWithBiometrics: () -> Unit = {},
    onBiometricKeyInvalidated: () -> Unit = {},
    onPostBiometricNotice: (String) -> Unit = {},
    onClearBiometricNotice: () -> Unit = {},
    isVaultDestinationActive: Boolean = true,
    isVaultUnlocked: Boolean = false
) {
    // Point 3: High-priority BackHandler when hosted standalone; when hosted in PrivateVaultScreen,
    // outer OnyxPredictiveBackContainer handles 1:1 finger-tracked Predictive Back to Home.
    BackHandler(enabled = enableInternalBackHandler) {
        onBackClick()
    }
    val context = LocalContext.current
    val localizedContext = remember(context) { OnyxLocaleManager.getLocalizedContext(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val accent = onyxTheme.accentColor
    val dockBottomClearance = LocalOnyxDockBottomClearance.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pinBottomClearance = if (showTopBackArrow) {
        24.dp
    } else if (dockBottomClearance > 0.dp) {
        dockBottomClearance + 16.dp
    } else {
        navBarInset + 20.dp
    }
    var enteredPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var biometricStatus by remember { mutableStateOf(OnyxVaultBiometricHelper.checkBiometricStatus(context)) }
    var isResumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var hasAutoPromptedThisLock by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    biometricStatus = OnyxVaultBiometricHelper.checkBiometricStatus(context)
                    isResumed = true
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    isResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentOnUnlockWithBiometrics by rememberUpdatedState(onUnlockWithBiometrics)
    val currentOnPostBiometricNotice by rememberUpdatedState(onPostBiometricNotice)
    val currentOnClearBiometricNotice by rememberUpdatedState(onClearBiometricNotice)
    val currentOnBiometricKeyInvalidated by rememberUpdatedState(onBiometricKeyInvalidated)

    val unlockBiometricLauncher = rememberAuthenticationLauncher(
        resultCallback = { result ->
            when (result) {
                is AuthenticationResult.Success -> {
                    currentOnClearBiometricNotice()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnUnlockWithBiometrics()
                }
                is AuthenticationResult.CustomFallbackSelected -> {
                    // User tapped "Use Vault PIN" — stay quietly on keypad.
                }
                is AuthenticationResult.Error -> {
                    when (result.errorCode) {
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                            currentOnPostBiometricNotice(localizedContext.getString(R.string.vault_biometric_too_many_attempts_pin))
                        }
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED -> {
                            // Silently remain on PIN keypad.
                        }
                        else -> Unit
                    }
                }
            }
        }
    )

    val launchBiometricUnlock: () -> Unit = {
        val unlockTitle = localizedContext.getString(R.string.vault_biometric_unlock_title)
        val unlockSubtitle = localizedContext.getString(R.string.vault_biometric_unlock_subtitle)
        val fallbackPinLabel = localizedContext.getString(R.string.vault_biometric_fallback_pin)
        when (val prep = OnyxVaultBiometricHelper.prepareStrongCryptoObject()) {
            is VaultCryptoPrepResult.Ready -> {
                unlockBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = unlockTitle,
                        subtitle = unlockSubtitle,
                        fallbackText = fallbackPinLabel,
                        cryptoObject = prep.cryptoObject
                    )
                )
            }
            VaultCryptoPrepResult.EnrollmentChanged -> {
                currentOnBiometricKeyInvalidated()
            }
            VaultCryptoPrepResult.FallbackWithoutCrypto -> {
                unlockBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = unlockTitle,
                        subtitle = unlockSubtitle,
                        fallbackText = fallbackPinLabel,
                        cryptoObject = null
                    )
                )
            }
        }
    }

    val showBiometricButton = isBiometricEnabled && biometricStatus == VaultBiometricStatus.READY

    val currentIsVaultDestinationActive by rememberUpdatedState(isVaultDestinationActive)
    val currentIsVaultUnlocked by rememberUpdatedState(isVaultUnlocked)
    val currentIsBiometricEnabled by rememberUpdatedState(isBiometricEnabled)
    val currentBiometricStatus by rememberUpdatedState(biometricStatus)

    LaunchedEffect(isVaultDestinationActive, isVaultUnlocked, isBiometricEnabled, biometricStatus, isResumed) {
        if (
            !isVaultDestinationActive ||
            isVaultUnlocked ||
            !isBiometricEnabled ||
            biometricStatus != VaultBiometricStatus.READY ||
            !isResumed ||
            hasAutoPromptedThisLock
        ) {
            return@LaunchedEffect
        }
        // Short settle guard so exiting tab/subscreen transitions cancel cleanly before launching sheet.
        delay(80L)
        if (
            !currentIsVaultDestinationActive ||
            currentIsVaultUnlocked ||
            !currentIsBiometricEnabled ||
            currentBiometricStatus != VaultBiometricStatus.READY ||
            !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            return@LaunchedEffect
        }
        hasAutoPromptedThisLock = true
        launchBiometricUnlock()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (showTopBackArrow) {
                    Modifier
                        .background(onyxTheme.canvasBackgroundBrush)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                } else {
                    // Seamless transparent body inside PrivateVaultScreen so parent canvas flows with zero seam
                    Modifier
                }
            )
    ) {
        if (showTopBackArrow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                        .testTag("vault_pin_lock_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_home),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.vault_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = TextPrimary
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = if (showTopBackArrow) 72.dp else 8.dp,
                    bottom = pinBottomClearance
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .onyxGlassSurface(
                        shape = CircleShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = false,
                        isElevated = true
                    )
                    .border(
                        width = 1.4.dp,
                        color = accent.copy(alpha = if (onyxTheme.isLightTheme) 0.55f else 0.72f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.vault_folder_title),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.vault_pin_unlock_desc),
                fontSize = 13.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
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
            } else if (!biometricNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, accent.copy(alpha = 0.4f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("vault_biometric_notice")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = biometricNotice,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val incorrectPinError = stringResource(R.string.vault_pin_incorrect_error)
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
                                errorText = incorrectPinError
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
                },
                showBiometricButton = showBiometricButton,
                onBiometricClick = launchBiometricUnlock
            )

            if (hasRecoveryPhrase) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .onyxGlassSurface(
                            shape = CircleShape,
                            theme = onyxTheme,
                            useLiveBackdropBlur = false
                        )
                        .clickable { showRecoveryDialog = true }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vault_unlock_with_recovery),
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showRecoveryDialog) {
        val recoveryMismatchError = stringResource(R.string.vault_recovery_mismatch_error)
        Dialog(onDismissRequest = { showRecoveryDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false,
                        isModal = true
                    )
                    .padding(22.dp)
            ) {
                Text(
                    text = stringResource(R.string.vault_recovery_passcode_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = recoveryInput,
                    onValueChange = { recoveryInput = it },
                    placeholder = { Text(stringResource(R.string.vault_recovery_phrase_hint), color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = onyxTheme.glassBorderColor,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val unlockFg = contrastContentColor(accent)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent)
                            .clickable {
                                if (onVerifyRecoveryPhrase(recoveryInput)) {
                                    showRecoveryDialog = false
                                } else {
                                    errorText = recoveryMismatchError
                                    showRecoveryDialog = false
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) {
                        Text(stringResource(R.string.vault_unlock_action), fontWeight = FontWeight.Bold, color = unlockFg, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDotsRow(enteredLength: Int, hasError: Boolean) {
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until 4) {
            val filled = i < enteredLength
            val dotColor = when {
                hasError -> NocturneCoral
                filled -> accent
                else -> onyxTheme.glassSurfaceColor
            }
            val dotBorderColor = when {
                hasError -> NocturneCoral
                filled -> accent
                else -> onyxTheme.glassBorderColor
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(
                        width = if (filled || hasError) 1.5.dp else onyxTheme.glassBorderWidth.coerceAtLeast(1.1.dp),
                        color = dotBorderColor,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun GlassNumericPinPad(
    onDigitClick: (String) -> Unit,
    onBackspace: () -> Unit,
    showBiometricButton: Boolean = false,
    onBiometricClick: () -> Unit = {}
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor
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
                            if (showBiometricButton) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .onyxGlassSurface(
                                            shape = CircleShape,
                                            theme = onyxTheme,
                                            useLiveBackdropBlur = false,
                                            isElevated = false
                                        )
                                        .clickable { onBiometricClick() }
                                        .testTag("pin_pad_biometric")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fingerprint,
                                        contentDescription = stringResource(R.string.vault_cd_unlock_fingerprint),
                                        tint = accent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(68.dp))
                            }
                        }
                        "DEL" -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(68.dp)
                                    .onyxGlassSurface(
                                        shape = CircleShape,
                                        theme = onyxTheme,
                                        useLiveBackdropBlur = false,
                                        isElevated = false
                                    )
                                    .clickable { onBackspace() }
                                    .testTag("pin_pad_backspace")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = stringResource(R.string.cd_backspace),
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
                                    .onyxGlassSurface(
                                        shape = CircleShape,
                                        theme = onyxTheme,
                                        useLiveBackdropBlur = false,
                                        isElevated = true
                                    )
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
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor
    var selectedUris by remember { mutableStateOf(setOf<String>()) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .onyxGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    theme = onyxTheme,
                    useLiveBackdropBlur = false,
                    isModal = true
                )
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.vault_move_videos_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val keyedPublicVideos = remember(publicVideos) {
                publicVideos.withUniqueLazyKeys { it.stableItemKey }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = keyedPublicVideos,
                    key = { it.second },
                    contentType = { "vault_picker_video_row" }
                ) { (video, _) ->
                    val uriStr = video.uriString
                    val checked = uriStr in selectedUris
                    val subtitle = remember(video.bucketName, video.formattedDuration) {
                        "${video.bucketName} • ${video.formattedDuration}"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) accent.copy(alpha = 0.18f) else onyxTheme.glassSurfaceColor)
                            .border(
                                width = onyxTheme.glassBorderWidth,
                                color = if (checked) accent.copy(alpha = 0.45f) else onyxTheme.glassBorderColor,
                                shape = RoundedCornerShape(12.dp)
                            )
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
                                text = subtitle,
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
                val activeFg = contrastContentColor(accent)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selectedUris.isNotEmpty()) accent else onyxTheme.glassSurfaceColor)
                        .clickable(enabled = selectedUris.isNotEmpty()) {
                            onConfirmLock(selectedUris.toList())
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (selectedUris.isNotEmpty()) activeFg else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = pluralStringResource(R.plurals.vault_lock_n_videos, selectedUris.size, selectedUris.size),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (selectedUris.isNotEmpty()) activeFg else TextMuted
                        )
                    }
                }
            }
        }
    }
}
