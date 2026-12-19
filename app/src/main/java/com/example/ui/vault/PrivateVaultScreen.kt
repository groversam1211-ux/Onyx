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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.OnyxThumbnailLoader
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
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.rememberOnyxReducedMotion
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
    isScrollSyncEnabled: Boolean = true
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.accentColor
    val haptic = LocalHapticFeedback.current
    var showChangePinFlow by remember { mutableStateOf(false) }
    var showAddVideosDialog by remember { mutableStateOf(false) }
    var selectedVaultUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var vaultVideosToDelete by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var optimisticallyRemovedKeys by remember { mutableStateOf(emptySet<String>()) }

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
                        contentDescription = "Back",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Vault",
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
                            contentDescription = when (layoutMode) {
                                LayoutMode.LIST -> "Clean List view. Tap to switch layout."
                                LayoutMode.COMPACT_LIST -> "Compact List view. Tap to switch layout."
                                LayoutMode.GRID -> "Cinema Grid view. Tap to switch layout."
                            },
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
                                contentDescription = "Add Videos to Vault",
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
                            .clickable { showChangePinFlow = true }
                            .testTag("vault_change_pin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Change PIN",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (!isPinConfigured || showChangePinFlow) {
                VaultPinSetupView(
                    isChangingExisting = showChangePinFlow,
                    onSavePin = { pin, recovery ->
                        onSetupOrChangePin(pin, recovery)
                        showChangePinFlow = false
                    },
                    onCancel = if (showChangePinFlow) {
                        { showChangePinFlow = false }
                    } else null,
                    onBackExit = onBackClick,
                    enableInternalBackHandler = showChangePinFlow
                )
            } else if (!isVaultUnlocked) {
                VaultPinPadLockView(
                    hasRecoveryPhrase = hasRecoveryPhrase,
                    onVerifyPin = onVerifyPin,
                    onVerifyRecoveryPhrase = onVerifyRecoveryPhrase,
                    onBackClick = onBackClick,
                    enableInternalBackHandler = false
                )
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
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = accent.copy(alpha = 0.75f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Your Private Vault is Empty",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Videos moved here are hidden from Home, Folders, Search, and History whenever the Vault is locked.",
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
                                    text = "+ Select Videos to Hide",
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

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = OnyxSwipeFadeInSpec,
                                            fadeOutSpec = OnyxSwipeFadeOutSpec,
                                            placementSpec = OnyxSwipePlacementSpec
                                        )
                                        .graphicsLayer { alpha = dimAlphaState.value }
                                        .combinedClickable(
                                            onClick = {
                                                if (isVaultSelectionActive) {
                                                    haptic.performSelectionToggleHaptic()
                                                    toggleSelection()
                                                } else {
                                                    onPlayVaultVideo(video, vaultVideos)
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
                                            .drawWithCache {
                                                val cornerPx = onyxTheme.thumbnailCornerRadius.toPx()
                                                val stroke = Stroke(width = 1.6.dp.toPx())
                                                val borderPath = Path().apply {
                                                    addRoundRect(
                                                        RoundRect(
                                                            left = 0f,
                                                            top = 0f,
                                                            right = size.width,
                                                            bottom = size.height,
                                                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                                                        )
                                                    )
                                                }
                                                onDrawWithContent {
                                                    drawContent()
                                                    val p = selectionProgressState.value
                                                    if (p > 0.001f) {
                                                        drawPath(borderPath, color = accent.copy(alpha = p), style = stroke)
                                                    }
                                                }
                                            }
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
                                            contentDescription = "Select Vault Video",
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

                                        if (!isVaultSelectionActive) {
                                            Box {
                                                Box(
                                                    contentAlignment = Alignment.TopEnd,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(CircleShape)
                                                        .clickable { showCardMenu = true }
                                                        .padding(4.dp)
                                                        .testTag("vault_grid_more_${video.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MoreVert,
                                                        contentDescription = "Vault Video Actions",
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
                                                        text = { Text("Play", color = TextPrimary, fontSize = 13.sp) },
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
                                                            onPlayVaultVideo(video, vaultVideos)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Restore to Public", color = TextPrimary, fontSize = 13.sp) },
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
                                                        text = { Text("Delete", color = NocturneCoral, fontSize = 13.sp) },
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
                            val restoreSwipeAction = remember(video, itemKey, onRestoreVideoToPublic) {
                                OnyxSwipeAction(
                                    label = "Restore",
                                    icon = Icons.Default.LockOpen,
                                    tone = OnyxSwipeActionTone.ACCENT,
                                    dismissOnTrigger = true,
                                    onTrigger = {
                                        optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                        onRestoreVideoToPublic(video)
                                    }
                                )
                            }
                            val deleteSwipeAction = remember(video) {
                                OnyxSwipeAction(
                                    label = "Delete",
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
                                    fadeInSpec = OnyxSwipeFadeInSpec,
                                    fadeOutSpec = OnyxSwipeFadeOutSpec,
                                    placementSpec = OnyxSwipePlacementSpec
                                )
                            ) {
                                OnyxSwipeActionRow(
                                    enabled = listSwipeGesturesEnabled && !isVaultSelectionActive,
                                    startAction = restoreSwipeAction,
                                    endAction = deleteSwipeAction
                                ) {
                                    val selectionProgressState = rememberSelectionProgress(isSelected)
                                    val dimAlphaState = rememberUnselectedDimAlpha(isVaultSelectionActive, isSelected)
                                    val selectedHighlightColor = onyxTheme.activeTabPillColor

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { alpha = dimAlphaState.value }
                                            .drawBehind {
                                                val p = selectionProgressState.value
                                                if (p > 0.001f) {
                                                    drawRect(color = selectedHighlightColor.copy(alpha = p))
                                                    val inset = 0.6.dp.toPx()
                                                    drawRect(
                                                        color = accent.copy(alpha = p * 0.72f),
                                                        topLeft = Offset(inset, inset),
                                                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                                                        style = Stroke(width = 1.2.dp.toPx())
                                                    )
                                                }
                                            }
                                            .combinedClickable(
                                                onClick = {
                                                    if (isVaultSelectionActive) {
                                                        haptic.performSelectionToggleHaptic()
                                                        toggleSelection()
                                                    } else {
                                                        onPlayVaultVideo(video, vaultVideos)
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
                                            contentDescription = "Select Vault Video",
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
                                                .drawWithCache {
                                                    val cornerPx = onyxTheme.thumbnailCornerRadius.toPx()
                                                    val stroke = Stroke(width = 1.5.dp.toPx())
                                                    val borderPath = Path().apply {
                                                        addRoundRect(
                                                            RoundRect(
                                                                left = 0f,
                                                                top = 0f,
                                                                right = size.width,
                                                                bottom = size.height,
                                                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                                                            )
                                                        )
                                                    }
                                                    onDrawWithContent {
                                                        drawContent()
                                                        val p = selectionProgressState.value
                                                        if (p > 0.001f) {
                                                            drawPath(borderPath, color = accent.copy(alpha = p), style = stroke)
                                                        }
                                                    }
                                                }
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

                                        if (!isVaultSelectionActive) {
                                            if (isCompactList) {
                                                Box {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .clip(CircleShape)
                                                            .clickable { showRowMenu = true }
                                                            .padding(6.dp)
                                                            .testTag("vault_compact_more_${video.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.MoreVert,
                                                            contentDescription = "Vault Video Actions",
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
                                                            text = { Text("Play", color = TextPrimary, fontSize = 13.sp) },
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
                                                                onPlayVaultVideo(video, vaultVideos)
                                                            }
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("Restore to Public", color = TextPrimary, fontSize = 13.sp) },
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
                                                            text = { Text("Delete", color = NocturneCoral, fontSize = 13.sp) },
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
                                                        .clip(CircleShape)
                                                        .background(onyxTheme.glassSurfaceColor)
                                                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                                                        .clickable { onRestoreVideoToPublic(video) }
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .testTag("vault_restore_video_${video.id}")
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Default.LockOpen,
                                                            contentDescription = "Restore",
                                                            tint = TextPrimary,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Restore",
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
                    text = "$selectedCount Selected",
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
                    selectContentDescription = "Select all",
                    deselectContentDescription = "Deselect all",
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
                        contentDescription = "Clear Selection",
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
                    contentDescription = "Restore Selected",
                    tint = TextPrimary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Restore",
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
                    contentDescription = "Delete Selected",
                    tint = NocturneCoral,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Delete",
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
    val dialogTitle = if (isSingle) "Delete Vault Video?" else "Delete ${videos.size} Vault Videos?"
    val namesPreview = if (isSingle) {
        "\"${videos.first().displayName.ifBlank { videos.first().title }}\""
    } else {
        val firstThree = videos.take(3).joinToString(", ") { "\"${it.title}\"" }
        if (videos.size > 3) "$firstThree and ${videos.size - 3} more" else firstThree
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
                text = "$namesPreview will be permanently deleted from Private Vault storage. This cannot be undone.",
                fontSize = 14.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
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
                        text = "Delete",
                        fontWeight = FontWeight.Bold,
                        color = if (onyxTheme.isLightTheme) Color.White else NocturneCoral
                    )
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
                "Re-enter your 4-digit PIN to confirm"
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
                    text = "Cancel",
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
    enableInternalBackHandler: Boolean = true
) {
    // Point 3: High-priority BackHandler when hosted standalone; when hosted in PrivateVaultScreen,
    // outer OnyxPredictiveBackContainer handles 1:1 finger-tracked Predictive Back to Home.
    BackHandler(enabled = enableInternalBackHandler) {
        onBackClick()
    }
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
                        contentDescription = "Back to Home",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Vault",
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
                        text = "Unlock with Recovery Passcode",
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showRecoveryDialog) {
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
                    placeholder = { Text("Enter recovery phrase...", color = TextSecondary) },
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
                                    errorText = "Recovery phrase did not match"
                                    showRecoveryDialog = false
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) {
                        Text("Unlock Vault", fontWeight = FontWeight.Bold, color = unlockFg, fontSize = 13.sp)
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
    onBackspace: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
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
                    val uriStr = remember(video.uri) { video.uri.toString() }
                    val checked = uriStr in selectedUris
                    val subtitle = remember(video.bucketName, video.durationMs) {
                        "${video.bucketName} • ${formatDuration(video.durationMs)}"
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
                            text = "Lock ${selectedUris.size} Video(s)",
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
