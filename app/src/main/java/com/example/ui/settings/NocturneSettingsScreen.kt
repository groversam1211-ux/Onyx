package com.example.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.OnyxAutoSizeText
import com.example.ui.components.OnyxOverlayTransition
import com.example.ui.components.OnyxStyledSubtitleCue
import com.example.ui.components.OnyxSwitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.biometric.AuthenticationResult
import androidx.biometric.BiometricPrompt
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.security.OnyxVaultBiometricHelper
import com.example.security.VaultBiometricStatus
import com.example.security.VaultCryptoPrepResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.locale.OnyxAppLanguage
import com.example.locale.OnyxLocaleManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import com.example.update.ENABLE_IN_APP_UPDATER
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AppFontPreset
import com.example.model.AppUiTheme
import com.example.model.AspectRatioMode
import com.example.model.AudioOutputChannelMode
import com.example.model.CutoutMode
import com.example.model.DefaultOrientationOption
import com.example.model.FolderSwipeAction
import com.example.model.GestureBarSize
import com.example.model.GestureCustomizationConfig
import com.example.model.HudGlassStyle
import com.example.model.ListRowDensity
import com.example.model.ListSwipeAction
import com.example.model.NavigationBarMode
import com.example.model.NewTagPeriod
import com.example.model.NocturneGlobalSettings
import com.example.model.OnyxMediaLanguages
import com.example.model.OnyxSubtitleStyle
import com.example.model.PerformanceEffectsPreset
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.model.RememberStateConfig
import com.example.model.ResumeMode
import com.example.model.SettingsCategory
import com.example.model.SubtitleBorderStyle
import com.example.model.ThumbnailCornerStyle
import com.example.model.VideoFolder
import com.example.model.withUniqueLazyKeys
import com.example.data.NocturneBackupManager
import com.example.data.NocturnePrefs
import com.example.data.ParsedOnyxBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.DateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.sin
import com.example.BuildConfig
import com.example.diagnostics.OnyxCrashLogger
import com.example.ui.NocturneViewModel
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.theme.contrastContentColor
import com.example.ui.player.ControlsAndGesturesDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.buildPureGlassDiagonalRimBrush
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.onyxGlassSurface
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.rememberOnyxReducedMotion
import com.example.ui.theme.AureoleHeaderPetals
import com.example.ui.theme.AureoleMimicCornerPeek
import com.example.ui.theme.AureoleShootingStarOverlay
import com.example.ui.theme.StrahlButterflyGlint
import com.example.ui.theme.drawEraSliderThumbAndTrack
import com.example.ui.theme.resolveAppThemePalette
import com.example.ui.theme.resolveAureoleExtraColors
import com.example.ui.theme.resolveMaterialTonalTokens
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun settingsBottomContentPadding(): Dp {
    val dockClearance = LocalOnyxDockBottomClearance.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return if (dockClearance > 0.dp) {
        dockClearance + 28.dp
    } else {
        navBarInset + 24.dp
    }
}

@Composable
fun NocturneSettingsScreen(
    viewModel: NocturneViewModel,
    onClose: () -> Unit,
    isEmbeddedTab: Boolean = false,
    saveableStateHolder: SaveableStateHolder = rememberSaveableStateHolder(),
    onOpenNetworkStream: () -> Unit = {},
    onOpenExternalFilePicker: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    isSearchOpen: Boolean = false,
    onDismissSearch: () -> Unit = {},
    pendingSearchSelection: SettingsSearchResultSelection? = null,
    onSearchSelectionConsumed: (Int) -> Unit = {},
    isBlockedByOverlay: () -> Boolean = { false },
    embeddedRootHeader: (@Composable () -> Unit)? = null,
    rootFabOverlay: (@Composable BoxScope.() -> Unit)? = null
) {
    val activeCategory by viewModel.activeSettingsCategory.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val navBarSizePreview by viewModel.navBarSizePreview.collectAsState()
    val displaySettings by viewModel.videoDisplaySettings.collectAsState()
    val gestureConfig by viewModel.gestureConfig.collectAsState()
    val subtitleCustomization by viewModel.subtitleCustomization.collectAsState()
    val allDiscoveredFolders by viewModel.allDiscoveredFolders.collectAsState()
    val swAudioPreferred by viewModel.playerEngine.swAudioPreferred.collectAsState()
    val volumeBoostEnabled by viewModel.playerEngine.isVolumeBoostEnabled.collectAsState()
    val isVaultPinConfigured by viewModel.isVaultPinConfigured.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val isVaultBiometricEnabled by viewModel.isVaultBiometricEnabled.collectAsState()

    val settingsContext = LocalContext.current
    val settingsLifecycleOwner = LocalLifecycleOwner.current
    var vaultBiometricStatus by remember {
        mutableStateOf(OnyxVaultBiometricHelper.checkBiometricStatus(settingsContext))
    }
    var showVerifyVaultPinForBiometric by remember { mutableStateOf(false) }
    var verifyVaultPinInput by remember { mutableStateOf("") }
    var verifyVaultPinError by remember { mutableStateOf<String?>(null) }
    var showAppLanguagePicker by remember { mutableStateOf(false) }
    val currentAppLanguage = remember(settingsContext) {
        OnyxLocaleManager.getSelectedLanguage(settingsContext)
    }
    val localizedSettingsCtx = remember(settingsContext) {
        OnyxLocaleManager.getLocalizedContext(settingsContext)
    }

    DisposableEffect(settingsLifecycleOwner, settingsContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vaultBiometricStatus = OnyxVaultBiometricHelper.checkBiometricStatus(settingsContext)
            }
        }
        settingsLifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            settingsLifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentViewModel by rememberUpdatedState(viewModel)
    val settingsBiometricLauncher = rememberAuthenticationLauncher(
        resultCallback = { result ->
            when (result) {
                is AuthenticationResult.Success -> {
                    currentViewModel.clearVaultBiometricNotice()
                    currentViewModel.setVaultBiometricEnabled(true)
                }
                is AuthenticationResult.CustomFallbackSelected -> Unit
                is AuthenticationResult.Error -> {
                    if (
                        result.errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                        result.errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                    ) {
                        Toast.makeText(
                            settingsContext,
                            localizedSettingsCtx.getString(R.string.vault_biometric_too_many_attempts_later),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    )

    val launchSettingsBiometricEnroll: () -> Unit = {
        val bioTitle = localizedSettingsCtx.getString(R.string.vault_biometric_enable_title)
        val bioSubtitle = localizedSettingsCtx.getString(R.string.vault_biometric_enable_subtitle)
        val bioCancel = localizedSettingsCtx.getString(R.string.action_cancel)
        when (val prep = OnyxVaultBiometricHelper.prepareStrongCryptoObject()) {
            is VaultCryptoPrepResult.Ready -> {
                settingsBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = bioTitle,
                        subtitle = bioSubtitle,
                        fallbackText = bioCancel,
                        cryptoObject = prep.cryptoObject
                    )
                )
            }
            VaultCryptoPrepResult.EnrollmentChanged -> {
                val retry = OnyxVaultBiometricHelper.prepareStrongCryptoObject()
                val crypto = (retry as? VaultCryptoPrepResult.Ready)?.cryptoObject
                settingsBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = bioTitle,
                        subtitle = bioSubtitle,
                        fallbackText = bioCancel,
                        cryptoObject = crypto
                    )
                )
            }
            VaultCryptoPrepResult.FallbackWithoutCrypto -> {
                settingsBiometricLauncher.launch(
                    OnyxVaultBiometricHelper.buildVaultBiometricRequest(
                        title = bioTitle,
                        subtitle = bioSubtitle,
                        fallbackText = bioCancel,
                        cryptoObject = null
                    )
                )
            }
        }
    }

    var showGesturesModal by remember { mutableStateOf(false) }
    var showListSwipeGesturesModal by remember { mutableStateOf(false) }
    var showFolderScanDialog by remember { mutableStateOf(false) }
    var swipeActionPickerDirection by remember { mutableStateOf<String?>(null) }
    var folderSwipeActionPickerDirection by remember { mutableStateOf<String?>(null) }
    var showExtensionsDialog by remember { mutableStateOf(false) }
    var showAspectRatiosDialog by remember { mutableStateOf(false) }
    var showRememberStateDialog by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showFactoryResetConfirm by remember { mutableStateOf(false) }
    var showPreferredAudioLangDialog by remember { mutableStateOf(false) }
    var showPreferredSubtitleLangDialog by remember { mutableStateOf(false) }
    var pendingParsedBackup by remember { mutableStateOf<ParsedOnyxBackup?>(null) }
    var backupStatusFeedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var highlightedSettingId by remember { mutableStateOf<String?>(null) }
    var highlightScrollToken by remember { mutableIntStateOf(0) }
    var snapNextSettingsTransition by remember { mutableStateOf(false) }
    var pendingSearchDialog by remember { mutableStateOf<SettingsSearchDialog?>(null) }
    var pendingSearchDialogToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(snapNextSettingsTransition) {
        if (snapNextSettingsTransition) {
            withFrameNanos { }
            snapNextSettingsTransition = false
        }
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            pendingSearchDialog = null
        }
    }

    LaunchedEffect(pendingSearchSelection?.token) {
        val selection = pendingSearchSelection ?: return@LaunchedEffect
        snapNextSettingsTransition = true
        viewModel.openSettingsCategory(selection.category)
        highlightedSettingId = selection.id
        highlightScrollToken += 1
        if (selection.dialog != null) {
            pendingSearchDialog = selection.dialog
            pendingSearchDialogToken += 1
        }
        onSearchSelectionConsumed(selection.token)
    }

    LaunchedEffect(pendingSearchDialog, pendingSearchDialogToken) {
        val dialog = pendingSearchDialog ?: return@LaunchedEffect
        delay(165L)
        pendingSearchDialog = null
        when (dialog) {
            SettingsSearchDialog.CONTROLS_GESTURES_HUB -> showGesturesModal = true
            SettingsSearchDialog.LIST_SWIPE_GESTURES -> showListSwipeGesturesModal = true
            SettingsSearchDialog.FOLDER_WHITELIST -> showFolderScanDialog = true
            SettingsSearchDialog.FILE_EXTENSIONS -> showExtensionsDialog = true
            SettingsSearchDialog.ASPECT_RATIOS -> showAspectRatiosDialog = true
            SettingsSearchDialog.REMEMBER_STATE -> showRememberStateDialog = true
            SettingsSearchDialog.PREFERRED_AUDIO_LANG -> showPreferredAudioLangDialog = true
            SettingsSearchDialog.PREFERRED_SUBTITLE_LANG -> showPreferredSubtitleLangDialog = true
        }
    }

    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        if (highlightedSettingId != null) {
            delay(1250L)
            highlightedSettingId = null
        }
    }

    val context = LocalContext.current
    val localizedContext = remember(context) {
        OnyxLocaleManager.getLocalizedContext(context)
    }
    val coroutineScope = rememberCoroutineScope()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isBackupBusy = true
        coroutineScope.launch {
            val exportResult = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = viewModel.createBackupExport()
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException(localizedContext.getString(R.string.backup_open_write_failed))
                    stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(payload.json)
                    }
                    payload
                }
            }
            isBackupBusy = false
            exportResult.onSuccess { exported ->
                val msg = localizedContext.getString(R.string.backup_exported_counts, exported.settingsCount, exported.historyCount)
                backupStatusFeedback = msg to false
                Toast.makeText(localizedContext, localizedContext.getString(R.string.backup_exported_ok), Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                val msg = err.message ?: localizedContext.getString(R.string.backup_export_failed)
                backupStatusFeedback = msg to true
                Toast.makeText(localizedContext, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isBackupBusy = true
        coroutineScope.launch {
            val parsedResult = withContext(Dispatchers.IO) {
                runCatching {
                    val rawJson = context.contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var totalRead = 0
                        while (true) {
                            val count = input.read(buf)
                            if (count <= 0) break
                            totalRead += count
                            if (totalRead > NocturneBackupManager.MAX_BACKUP_BYTES) {
                                throw IllegalArgumentException(localizedContext.getString(R.string.backup_file_too_large))
                            }
                            out.write(buf, 0, count)
                        }
                        out.toString(Charsets.UTF_8.name())
                    } ?: throw IllegalStateException(localizedContext.getString(R.string.backup_read_failed))
                    viewModel.parseBackupJson(rawJson).getOrThrow()
                }
            }
            isBackupBusy = false
            parsedResult.onSuccess { parsed ->
                pendingParsedBackup = parsed
            }.onFailure { err ->
                val msg = err.message ?: localizedContext.getString(R.string.backup_invalid_file)
                backupStatusFeedback = msg to true
                Toast.makeText(localizedContext, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.accentColor

    val level1Category: SettingsCategory? = when (activeCategory) {
        SettingsCategory.ROOT -> null
        SettingsCategory.NAVIGATION_BAR,
        SettingsCategory.VISUAL_STYLING,
        SettingsCategory.APP_FONT,
        SettingsCategory.PERFORMANCE_EFFECTS -> SettingsCategory.UI_THEMES
        SettingsCategory.SUBTITLE_FONT -> SettingsCategory.SUBTITLE
        SettingsCategory.GESTURE_SENSITIVITY -> SettingsCategory.PLAYER
        else -> activeCategory
    }
    val level2Category: SettingsCategory? = when (activeCategory) {
        SettingsCategory.NAVIGATION_BAR,
        SettingsCategory.VISUAL_STYLING,
        SettingsCategory.APP_FONT,
        SettingsCategory.PERFORMANCE_EFFECTS,
        SettingsCategory.SUBTITLE_FONT,
        SettingsCategory.GESTURE_SENSITIVITY -> activeCategory
        else -> null
    }

    val renderSubPageTopBar: @Composable (SettingsCategory) -> Unit = { category ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            IconButton(
                onClick = {
                    if (!viewModel.navigateBackSettingsCategory()) {
                        onClose()
                    }
                },
                modifier = Modifier
                    .size(if (onyxTheme.isMaterialExpressive) 42.dp else 38.dp)
                    .clip(CircleShape)
                    .background(
                        if (onyxTheme.isMaterialExpressive) {
                            onyxTheme.m3SecondaryContainer
                        } else {
                            onyxTheme.glassElevatedColor
                        }
                    )
                    .then(
                        if (onyxTheme.isMaterialExpressive) {
                            Modifier
                        } else {
                            Modifier.border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                        }
                    )
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSecondaryContainer else TextPrimary,
                    modifier = Modifier.size(if (onyxTheme.isMaterialExpressive) 20.dp else 18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.localizedTitle(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (onyxTheme.isMaterialExpressive) 24.sp else 22.sp,
                    color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else TextPrimary
                )
                val resolvedSubtitle = if (
                    category == SettingsCategory.NAVIGATION_BAR &&
                    globalSettings.navBarMode == NavigationBarMode.HIDDEN
                ) {
                    "Customize top menu shortcuts"
                } else {
                    category.localizedSubtitle()
                }
                Text(
                    text = resolvedSubtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurfaceVariant else TextSecondary
                )
            }

            // Point 1: Top-right "Reset" button on Gesture Sensitivity sub-page
            if (category == SettingsCategory.GESTURE_SENSITIVITY) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (onyxTheme.isMaterialExpressive) onyxTheme.m3SecondaryContainer
                            else onyxTheme.glassSurfaceColor
                        )
                        .then(
                            if (onyxTheme.isMaterialExpressive) Modifier
                            else Modifier.border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                        )
                        .clickable {
                            viewModel.updateGestureConfig {
                                it.copy(
                                    horizontalSeekSensitivity = 1.0f,
                                    volumeSwipeSensitivity = 1.0f,
                                    brightnessSwipeSensitivity = 1.0f,
                                    doubleTapSkipSec = 10,
                                    longPressSpeedMultiplier = 2.0f,
                                    pinchZoomSensitivity = 1.0f,
                                    menuDismissSensitivity = 1.0f,
                                    edgeSwipeDeadZoneDp = 28
                                )
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("gesture_sensitivity_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = stringResource(R.string.gs_reset_cd),
                        tint = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSecondaryContainer else TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_reset),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSecondaryContainer else TextPrimary
                    )
                }
            }
        }
    }

    val renderCategoryHeader: @Composable (SettingsCategory) -> Unit = { category ->
        if (isEmbeddedTab && category == SettingsCategory.ROOT) {
            val settingsReducedMotion = rememberOnyxReducedMotion()
            Box(modifier = Modifier.fillMaxWidth()) {
                if (onyxTheme.isAureoleTheme) {
                    AureoleShootingStarOverlay(
                        isDark = !onyxTheme.isLightTheme,
                        enableMotion = !settingsReducedMotion && onyxTheme.enableFolderEffects,
                        modifier = Modifier.matchParentSize()
                    )
                    AureoleHeaderPetals(
                        isLight = onyxTheme.isLightTheme,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 44.dp)
                    )
                }
                embeddedRootHeader?.invoke()
            }
        } else {
            renderSubPageTopBar(category)
        }
    }

    val renderCategoryBody: @Composable (SettingsCategory, Boolean) -> Unit = { targetCategory, isPreview ->
        val bodyContent: @Composable () -> Unit = {
            when (targetCategory) {
                SettingsCategory.ROOT -> {
                    SettingsRootOverview(
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.ROOT,
                        onSelectCategory = { viewModel.openSettingsCategory(it) }
                    )
                }

                SettingsCategory.UI_THEMES -> {
                    UiAndThemesSettingsSubScreen(
                        settings = globalSettings,
                        accentColor = accentColor,
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.UI_THEMES,
                        highlightedSettingId = highlightedSettingId,
                        highlightScrollToken = highlightScrollToken,
                        onUpdate = { viewModel.updateGlobalSettings(it) },
                        onOpenNavigationBar = {
                            viewModel.openSettingsCategory(SettingsCategory.NAVIGATION_BAR)
                        },
                        onOpenVisualStyling = {
                            viewModel.openSettingsCategory(SettingsCategory.VISUAL_STYLING)
                        },
                        onOpenAppFont = {
                            viewModel.openSettingsCategory(SettingsCategory.APP_FONT)
                        },
                        onOpenPerformanceEffects = {
                            viewModel.openSettingsCategory(SettingsCategory.PERFORMANCE_EFFECTS)
                        },
                        onShowToast = { message ->
                            viewModel.playerEngine.showGlassToast(message)
                        }
                    )
                }

                SettingsCategory.NAVIGATION_BAR -> {
                    NavigationBarSettingsSubScreen(
                        settings = globalSettings,
                        accentColor = accentColor,
                        barSizePreview = navBarSizePreview,
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.NAVIGATION_BAR,
                        onUpdateSettings = { updater ->
                            viewModel.updateGlobalSettings(updater)
                        },
                        onOpenBarSizeMenu = { viewModel.openNavBarSizeMenu() },
                        onUpdateBarSizePreview = { height, width, spacing ->
                            viewModel.updateNavBarSizePreview(
                                heightPercent = height,
                                maxWidthPercent = width,
                                buttonSpacingDp = spacing
                            )
                        },
                        onResetBarSizePreview = { viewModel.resetNavBarSizePreview() },
                        onCancelBarSizeMenu = { viewModel.cancelNavBarSizeMenu() },
                        onConfirmBarSizeMenu = { viewModel.confirmNavBarSizeMenu() }
                    )
                }

                SettingsCategory.VISUAL_STYLING -> {
                    VisualStylingSettingsSubScreen(
                        settings = globalSettings,
                        accentColor = accentColor,
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.VISUAL_STYLING,
                        highlightedSettingId = highlightedSettingId,
                        highlightScrollToken = highlightScrollToken,
                        onUpdate = { viewModel.updateGlobalSettings(it) }
                    )
                }

                SettingsCategory.APP_FONT -> {
                    AppFontSettingsSubScreen(
                        settings = globalSettings,
                        accentColor = accentColor,
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.APP_FONT,
                        onUpdate = { viewModel.updateGlobalSettings(it) },
                        onDeleteCustomFont = { viewModel.deleteSavedCustomFont(it) }
                    )
                }

                SettingsCategory.PERFORMANCE_EFFECTS -> {
                    PerformanceEffectsSettingsSubScreen(
                        settings = globalSettings,
                        accentColor = accentColor,
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.PERFORMANCE_EFFECTS,
                        highlightedSettingId = highlightedSettingId,
                        onApplyPreset = { viewModel.applyPerformanceEffectsPreset(it) },
                        onSetBackdropBlur = { viewModel.setEnableBackdropBlur(it) },
                        onSetNavBarAnimations = { viewModel.setEnableNavBarAnimations(it) },
                        onSetFolderEffects = { viewModel.setEnableFolderEffects(it) }
                    )
                }

            SettingsCategory.LIST -> {
                val hiddenFoldersTotalCount = remember(
                    allDiscoveredFolders,
                    globalSettings.hiddenFolderBucketIds,
                    globalSettings.hiddenFolderPaths
                ) {
                    buildHiddenFolderDisplayEntries(
                        context = localizedContext,
                        discoveredFolders = allDiscoveredFolders,
                        hiddenBucketIds = globalSettings.hiddenFolderBucketIds,
                        hiddenFolderPaths = globalSettings.hiddenFolderPaths
                    ).size
                }
                val showHiddenFolders by viewModel.showHiddenFolders.collectAsState()
                ListSettingsSubScreen(
                    settings = globalSettings,
                    showHiddenFolders = showHiddenFolders,
                    discoveredFoldersCount = allDiscoveredFolders.size,
                    hiddenFoldersCount = hiddenFoldersTotalCount,
                    accentColor = accentColor,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.LIST,
                    highlightedSettingId = highlightedSettingId,
                    highlightScrollToken = highlightScrollToken,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onToggleShowHiddenFolders = { enabled -> viewModel.setShowHiddenFolders(enabled) },
                    onOpenFolderWhitelist = { showFolderScanDialog = true },
                    onOpenFileExtensions = { showExtensionsDialog = true }
                )
            }

            SettingsCategory.PLAYER -> {
                PlayerSettingsSubScreen(
                    settings = globalSettings,
                    gestureConfig = gestureConfig,
                    showBatteryAndClock = displaySettings.showBatteryAndClock,
                    doubleTapBackToExit = gestureConfig.doubleTapBackToExit,
                    accentColor = accentColor,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.PLAYER,
                    highlightedSettingId = highlightedSettingId,
                    highlightScrollToken = highlightScrollToken,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onToggleBatteryClock = { checked ->
                        viewModel.updateVideoDisplaySettings { it.copy(showBatteryAndClock = checked) }
                    },
                    onToggleDoubleTapBack = { checked ->
                        viewModel.updateGestureConfig { it.copy(doubleTapBackToExit = checked) }
                    },
                    onUpdateGestureConfig = { viewModel.updateGestureConfig(it) },
                    onOpenAspectRatiosDialog = { showAspectRatiosDialog = true },
                    onOpenRememberStateDialog = { showRememberStateDialog = true },
                    onOpenGestureSensitivity = {
                        viewModel.openSettingsCategory(SettingsCategory.GESTURE_SENSITIVITY)
                    },
                    onOpenGesturesHub = { showGesturesModal = true },
                    onOpenListSwipeGestures = { showListSwipeGesturesModal = true }
                )
            }

            SettingsCategory.BACKGROUND_PIP -> {
                BackgroundPipSettingsSubScreen(
                    settings = globalSettings,
                    accentColor = accentColor,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.BACKGROUND_PIP,
                    highlightedSettingId = highlightedSettingId,
                    highlightScrollToken = highlightScrollToken,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onResetPopupBounds = {
                        viewModel.prefs.clearSavedPopupWindowBounds()
                        viewModel.playerEngine.showGlassToast(context.getString(R.string.pip_reset_bounds_toast))
                    }
                )
            }

            SettingsCategory.GESTURE_SENSITIVITY -> {
                GestureSensitivitySubScreen(
                    config = gestureConfig,
                    accentColor = accentColor,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.GESTURE_SENSITIVITY,
                    onUpdateConfig = { viewModel.updateGestureConfig(it) }
                )
            }

            SettingsCategory.AUDIO -> {
                AudioSettingsSubScreen(
                    settings = globalSettings,
                    volumeBoostEnabled = volumeBoostEnabled,
                    swAudioPreferred = swAudioPreferred,
                    accentColor = accentColor,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.AUDIO,
                    highlightedSettingId = highlightedSettingId,
                    highlightScrollToken = highlightScrollToken,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onToggleBoostLimit = { viewModel.playerEngine.toggleVolumeBoostEnabled(it) },
                    onToggleSwAudioDefault = { viewModel.playerEngine.toggleSwAudioPreferred(it) },
                    onOpenPreferredAudioLanguage = { showPreferredAudioLangDialog = true }
                )
            }

            SettingsCategory.SUBTITLE -> {
                SubtitleSettingsSubScreen(
                    settings = globalSettings,
                    subtitleCustomization = subtitleCustomization,
                    accentColor = accentColor,
                    prefs = viewModel.prefs,
                    onlineSubtitleManager = viewModel.onlineSubtitleManager,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.SUBTITLE,
                    highlightedSettingId = highlightedSettingId,
                    highlightScrollToken = highlightScrollToken,
                    onUpdateGlobal = { viewModel.updateGlobalSettings(it) },
                    onUpdateSub = { viewModel.updateSubtitleCustomization(it) },
                    onOpenSubtitleFont = {
                        viewModel.openSettingsCategory(SettingsCategory.SUBTITLE_FONT)
                    },
                    onOpenPreferredSubtitleLanguage = { showPreferredSubtitleLangDialog = true }
                )
            }

            SettingsCategory.SUBTITLE_FONT -> {
                SubtitleFontSettingsSubScreen(
                    subtitleCustomization = subtitleCustomization,
                    accentColor = accentColor,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.SUBTITLE_FONT,
                    onUpdateSub = { viewModel.updateSubtitleCustomization(it) },
                    onDeleteCustomFont = { viewModel.deleteSavedCustomFont(it) }
                )
            }

            SettingsCategory.GENERAL -> {
                GeneralSettingsSubScreen(
                    settings = globalSettings,
                    accentColor = accentColor,
                    isBackupBusy = isBackupBusy,
                    backupStatusFeedback = backupStatusFeedback,
                    isSyncEnabled = !isPreview && activeCategory == SettingsCategory.GENERAL,
                    highlightedSettingId = highlightedSettingId,
                    highlightScrollToken = highlightScrollToken,
                    isVaultPinConfigured = isVaultPinConfigured,
                    isVaultBiometricEnabled = isVaultBiometricEnabled,
                    vaultBiometricStatus = vaultBiometricStatus,
                    currentAppLanguage = currentAppLanguage,
                    onOpenAppLanguagePicker = { showAppLanguagePicker = true },
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onOpenVault = onOpenVault,
                    onToggleVaultBiometric = { enabled ->
                        if (!enabled) {
                            viewModel.setVaultBiometricEnabled(false)
                        } else if (isVaultPinConfigured && vaultBiometricStatus == VaultBiometricStatus.READY) {
                            if (isVaultUnlocked) {
                                launchSettingsBiometricEnroll()
                            } else {
                                verifyVaultPinInput = ""
                                verifyVaultPinError = null
                                showVerifyVaultPinForBiometric = true
                            }
                        }
                    },
                    onOpenNetworkStream = onOpenNetworkStream,
                    onOpenExternalFilePicker = onOpenExternalFilePicker,
                    onRequestExportBackup = {
                        exportBackupLauncher.launch(NocturneBackupManager.defaultBackupFileName())
                    },
                    onRequestImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onRequestClearHistory = { showClearHistoryConfirm = true },
                    onRequestFactoryReset = { showFactoryResetConfirm = true }
                )
            }

                SettingsCategory.ABOUT -> {
                    val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsState()
                    val isCheckingForUpdates by viewModel.isCheckingForUpdates.collectAsState()
                    val manualUpdateStatusMessage by viewModel.manualUpdateStatusMessage.collectAsState()
                    AboutSettingsSubScreen(
                        isSyncEnabled = !isPreview && activeCategory == SettingsCategory.ABOUT,
                        highlightedSettingId = highlightedSettingId,
                        highlightScrollToken = highlightScrollToken,
                        autoCheckUpdates = autoCheckUpdates,
                        isCheckingForUpdates = isCheckingForUpdates,
                        manualUpdateStatusMessage = manualUpdateStatusMessage,
                        onCheckForUpdates = { viewModel.checkForUpdatesManually() },
                        onToggleAutoCheckUpdates = { viewModel.setAutoCheckUpdates(it) }
                    )
                }
                }
        }
        val scopePrefix = if (isEmbeddedTab) "tab" else "suite"
        if (isPreview) {
            bodyContent()
        } else {
            saveableStateHolder.SaveableStateProvider(
                key = "settings_${scopePrefix}_category_${targetCategory.name}"
            ) {
                bodyContent()
            }
        }
    }

    val renderCategoryLayer: @Composable (SettingsCategory) -> Unit = { category ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(onyxTheme.canvasBackgroundBrush)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                renderCategoryHeader(category)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    renderCategoryBody(category, false)
                }
            }
            if (category == SettingsCategory.ROOT) {
                rootFabOverlay?.invoke(this)
            }
        }
    }

    // Unified single-Animatable overlay transition: Settings Main stays mounted live underneath
    // (preserving scroll state & Search FAB 🔍) while Level-1 & Level-2 sub-screens crossfade in place.
    OnyxOverlayTransition(
        targetOverlay = level1Category,
        onDismiss = {
            if (!viewModel.navigateBackSettingsCategory()) {
                onClose()
            }
        },
        backEnabled = !isSearchOpen && level2Category == null,
        snapTransition = snapNextSettingsTransition,
        isBlockedByOverlay = isBlockedByOverlay,
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_suite_screen"),
        backgroundContent = {
            renderCategoryLayer(SettingsCategory.ROOT)
        },
        overlayContent = { activeLevel1 ->
            OnyxOverlayTransition(
                targetOverlay = level2Category.takeIf { activeLevel1 == level1Category },
                onDismiss = {
                    if (!viewModel.navigateBackSettingsCategory()) {
                        onClose()
                    }
                },
                backEnabled = !isSearchOpen && !navBarSizePreview.isOpen,
                snapTransition = snapNextSettingsTransition,
                isBlockedByOverlay = isBlockedByOverlay,
                modifier = Modifier.fillMaxSize(),
                backgroundContent = {
                    renderCategoryLayer(activeLevel1)
                },
                overlayContent = { activeLevel2 ->
                    renderCategoryLayer(activeLevel2)
                }
            )
        }
    )

    if (showGesturesModal) {
        ControlsAndGesturesDialog(
            config = gestureConfig,
            onUpdateConfig = { viewModel.updateGestureConfig(it) },
            onDismiss = { showGesturesModal = false }
        )
    }

    if (showListSwipeGesturesModal) {
        ListSwipeGesturesEditorDialog(
            settings = globalSettings,
            discoveredFolders = allDiscoveredFolders,
            accentColor = accentColor,
            onUpdate = { viewModel.updateGlobalSettings(it) },
            onOpenSwipeRightPicker = { swipeActionPickerDirection = "right" },
            onOpenSwipeLeftPicker = { swipeActionPickerDirection = "left" },
            onOpenFolderSwipeRightPicker = { folderSwipeActionPickerDirection = "right" },
            onOpenFolderSwipeLeftPicker = { folderSwipeActionPickerDirection = "left" },
            onUnhideFolder = { bucketId, path ->
                viewModel.unhideFolderByKey(bucketId = bucketId, path = path)
            },
            onUnhideAll = { viewModel.unhideAllFolders() },
            onDismiss = { showListSwipeGesturesModal = false }
        )
    }

    if (showFolderScanDialog) {
        FolderWhitelistDialog(
            folders = allDiscoveredFolders,
            hiddenBucketIds = globalSettings.hiddenFolderBucketIds,
            hiddenFolderPaths = globalSettings.hiddenFolderPaths,
            onToggleFolder = { viewModel.toggleFolderHidden(it) },
            onDismiss = { showFolderScanDialog = false }
        )
    }

    swipeActionPickerDirection?.let { direction ->
        val isRight = direction == "right"
        ListSwipeActionPickerDialog(
            title = if (isRight) "Swipe Right (Videos)" else "Swipe Left (Videos)",
            subtitle = if (isRight) {
                "Choose the action triggered when swiping right on a video row"
            } else {
                "Choose the action triggered when swiping left on a video row"
            },
            selectedAction = if (isRight) {
                globalSettings.videoSwipeRightAction
            } else {
                globalSettings.videoSwipeLeftAction
            },
            accentColor = accentColor,
            onSelect = { chosen ->
                viewModel.updateGlobalSettings { current ->
                    if (isRight) {
                        current.copy(videoSwipeRightAction = chosen)
                    } else {
                        current.copy(videoSwipeLeftAction = chosen)
                    }
                }
                swipeActionPickerDirection = null
            },
            onDismiss = { swipeActionPickerDirection = null }
        )
    }

    folderSwipeActionPickerDirection?.let { direction ->
        val isRight = direction == "right"
        FolderSwipeActionPickerDialog(
            title = if (isRight) "Swipe Right (Home Folders)" else "Swipe Left (Home Folders)",
            subtitle = if (isRight) {
                "Choose the safe action triggered when swiping right on a Home folder"
            } else {
                "Choose the safe action triggered when swiping left on a Home folder"
            },
            selectedAction = if (isRight) {
                globalSettings.folderSwipeRightAction
            } else {
                globalSettings.folderSwipeLeftAction
            },
            accentColor = accentColor,
            onSelect = { chosen ->
                viewModel.updateGlobalSettings { current ->
                    if (isRight) {
                        current.copy(folderSwipeRightAction = chosen)
                    } else {
                        current.copy(folderSwipeLeftAction = chosen)
                    }
                }
                folderSwipeActionPickerDirection = null
            },
            onDismiss = { folderSwipeActionPickerDirection = null }
        )
    }

    if (showExtensionsDialog) {
        FileExtensionsDialog(
            enabledExtensions = globalSettings.enabledFileExtensions,
            onToggleExtension = { viewModel.toggleFileExtensionEnabled(it) },
            onDismiss = { showExtensionsDialog = false }
        )
    }

    if (showAspectRatiosDialog) {
        AspectRatiosSelectionDialog(
            enabledAspectRatios = globalSettings.enabledAspectRatios,
            onToggleAspectRatio = { mode -> viewModel.toggleAspectRatioEnabled(mode) },
            onDismiss = { showAspectRatiosDialog = false }
        )
    }

    if (showRememberStateDialog) {
        RememberStateSelectionDialog(
            config = globalSettings.rememberState,
            rememberManualZoomAllVideos = globalSettings.rememberManualZoomAllVideos,
            rememberManualZoomPerVideo = globalSettings.rememberManualZoomPerVideo,
            highlightedSettingId = highlightedSettingId,
            onUpdateConfig = { transform -> viewModel.updateRememberState(transform) },
            onSetRememberManualZoomAllVideos = { viewModel.setRememberManualZoomAllVideos(it) },
            onSetRememberManualZoomPerVideo = { viewModel.setRememberManualZoomPerVideo(it) },
            onDismiss = { showRememberStateDialog = false }
        )
    }

    if (showClearHistoryConfirm) {
        OnyxSettingsModalDialog(
            title = stringResource(R.string.gen_clear_history_dialog_title),
            subtitle = stringResource(R.string.gen_clear_history_dialog_sub),
            icon = Icons.Default.DeleteOutline,
            iconTint = NocturneCoral,
            onDismiss = { showClearHistoryConfirm = false },
            dialogTestTag = "clear_history_confirm_dialog",
            footerContent = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
                TextButton(
                    onClick = {
                        viewModel.clearWatchHistory()
                        showClearHistoryConfirm = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_all),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NocturneCoral
                    )
                }
            }
        ) {
            Text(
                text = stringResource(R.string.gen_clear_history_dialog_body),
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showAppLanguagePicker) {
        val dialogOnyxTheme = LocalOnyxThemeState.current
        OnyxSettingsModalDialog(
            title = stringResource(R.string.app_language_picker_title),
            subtitle = stringResource(R.string.app_language_picker_subtitle),
            icon = Icons.Rounded.Translate,
            iconTint = accentColor,
            onDismiss = { showAppLanguagePicker = false },
            dialogTestTag = "app_language_picker_dialog",
            footerContent = {
                TextButton(onClick = { showAppLanguagePicker = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
            }
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .testTag("app_language_picker_list")
            ) {
                items(OnyxAppLanguage.entries, key = { it.name }) { lang ->
                    val isSelected = lang == currentAppLanguage
                    val primaryLabel = if (lang == OnyxAppLanguage.SYSTEM) {
                        stringResource(R.string.app_language_system_default)
                    } else {
                        lang.nativeName
                    }
                    val secondaryLabel = if (lang == OnyxAppLanguage.SYSTEM) {
                        stringResource(R.string.app_language_system_default_desc)
                    } else {
                        lang.englishName
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) {
                                    if (dialogOnyxTheme.isMaterialExpressive) {
                                        dialogOnyxTheme.m3SecondaryContainer
                                    } else {
                                        accentColor.copy(alpha = 0.14f)
                                    }
                                } else {
                                    NocturneCardElevated
                                }
                            )
                            .then(
                                if (isSelected && !dialogOnyxTheme.isMaterialExpressive) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                showAppLanguagePicker = false
                                OnyxLocaleManager.applyLanguage(settingsContext, lang)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("app_language_option_${lang.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = primaryLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = if (isSelected && dialogOnyxTheme.isMaterialExpressive) {
                                    dialogOnyxTheme.m3OnSecondaryContainer
                                } else {
                                    TextPrimary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = secondaryLabel,
                                fontSize = 11.5.sp,
                                color = if (isSelected && dialogOnyxTheme.isMaterialExpressive) {
                                    dialogOnyxTheme.m3OnSecondaryContainer.copy(alpha = 0.78f)
                                } else {
                                    TextSecondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = primaryLabel,
                                tint = if (dialogOnyxTheme.isMaterialExpressive) {
                                    dialogOnyxTheme.m3OnSecondaryContainer
                                } else {
                                    accentColor
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVerifyVaultPinForBiometric) {
        OnyxSettingsModalDialog(
            title = stringResource(R.string.gen_verify_vault_pin_title),
            subtitle = stringResource(R.string.gen_verify_vault_pin_subtitle),
            icon = Icons.Default.Lock,
            iconTint = accentColor,
            onDismiss = {
                showVerifyVaultPinForBiometric = false
                verifyVaultPinInput = ""
                verifyVaultPinError = null
            },
            dialogTestTag = "verify_vault_pin_biometric_dialog",
            footerContent = {
                TextButton(
                    onClick = {
                        showVerifyVaultPinForBiometric = false
                        verifyVaultPinInput = ""
                        verifyVaultPinError = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
                TextButton(
                    onClick = {
                        if (viewModel.prefs.verifyVaultPin(verifyVaultPinInput)) {
                            showVerifyVaultPinForBiometric = false
                            verifyVaultPinInput = ""
                            verifyVaultPinError = null
                            launchSettingsBiometricEnroll()
                        } else {
                            verifyVaultPinError = "Incorrect 4-digit Vault PIN"
                        }
                    },
                    enabled = verifyVaultPinInput.length == 4
                ) {
                    Text(
                        text = stringResource(R.string.action_continue),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (verifyVaultPinInput.length == 4) accentColor else TextMuted
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = verifyVaultPinInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(4)
                    verifyVaultPinInput = filtered
                    verifyVaultPinError = null
                },
                label = { Text(stringResource(R.string.gen_verify_vault_pin_hint)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (verifyVaultPinInput.length == 4) {
                            if (viewModel.prefs.verifyVaultPin(verifyVaultPinInput)) {
                                showVerifyVaultPinForBiometric = false
                                verifyVaultPinInput = ""
                                verifyVaultPinError = null
                                launchSettingsBiometricEnroll()
                            } else {
                                verifyVaultPinError = "Incorrect 4-digit Vault PIN"
                            }
                        }
                    }
                ),
                isError = verifyVaultPinError != null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = NocturneBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = accentColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_vault_pin_biometric_input")
            )
            if (verifyVaultPinError != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = verifyVaultPinError!!,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = NocturneCoral
                )
            }
        }
    }

    if (showFactoryResetConfirm) {
        OnyxSettingsModalDialog(
            title = stringResource(R.string.gen_factory_reset_dialog_title),
            subtitle = stringResource(R.string.gen_factory_reset_dialog_sub),
            icon = Icons.Default.RestartAlt,
            iconTint = NocturneCoral,
            onDismiss = { showFactoryResetConfirm = false },
            dialogTestTag = "factory_reset_confirm_dialog",
            footerContent = {
                TextButton(onClick = { showFactoryResetConfirm = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
                TextButton(
                    onClick = {
                        viewModel.resetAllSettingsToFactoryDefaults()
                        showFactoryResetConfirm = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_reset_defaults),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NocturneCoral
                    )
                }
            }
        ) {
            Text(
                text = stringResource(R.string.gen_factory_reset_dialog_body),
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showPreferredAudioLangDialog) {
        OnyxLanguagePickerDialog(
            title = stringResource(R.string.audio_preferred_lang_title),
            selectedCode = globalSettings.preferredAudioLanguage,
            includeOffOption = false,
            accentColor = accentColor,
            onSelectCode = { code ->
                viewModel.updateGlobalSettings { it.copy(preferredAudioLanguage = code) }
                showPreferredAudioLangDialog = false
            },
            onDismiss = { showPreferredAudioLangDialog = false }
        )
    }

    if (showPreferredSubtitleLangDialog) {
        OnyxLanguagePickerDialog(
            title = stringResource(R.string.sub_preferred_lang_title),
            selectedCode = globalSettings.preferredSubtitleLanguage,
            includeOffOption = true,
            accentColor = accentColor,
            onSelectCode = { code ->
                viewModel.updateGlobalSettings { it.copy(preferredSubtitleLanguage = code) }
                showPreferredSubtitleLangDialog = false
            },
            onDismiss = { showPreferredSubtitleLangDialog = false }
        )
    }

    pendingParsedBackup?.let { parsed ->
        OnyxBackupImportConfirmDialog(
            backup = parsed,
            accentColor = accentColor,
            onImportAll = {
                pendingParsedBackup = null
                isBackupBusy = true
                coroutineScope.launch {
                    val result = runCatching {
                        viewModel.restoreBackupAndRefresh(backup = parsed, includeHistory = true)
                    }
                    isBackupBusy = false
                    result.onSuccess { restored ->
                        val msg = localizedContext.getString(R.string.backup_restored_both, restored.restoredSettingsCount, restored.restoredHistoryCount)
                        backupStatusFeedback = msg to false
                        Toast.makeText(localizedContext, msg, Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        val msg = err.message ?: localizedContext.getString(R.string.backup_restore_failed)
                        backupStatusFeedback = msg to true
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onImportSettingsOnly = {
                pendingParsedBackup = null
                isBackupBusy = true
                coroutineScope.launch {
                    val result = runCatching {
                        viewModel.restoreBackupAndRefresh(backup = parsed, includeHistory = false)
                    }
                    isBackupBusy = false
                    result.onSuccess { restored ->
                        val msg = localizedContext.getString(R.string.backup_restored_settings_only, restored.restoredSettingsCount)
                        backupStatusFeedback = msg to false
                        Toast.makeText(localizedContext, msg, Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        val msg = err.message ?: localizedContext.getString(R.string.backup_restore_settings_failed)
                        backupStatusFeedback = msg to true
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { pendingParsedBackup = null }
        )
    }
}

private fun m3eSettingsCardSurface(onyxTheme: OnyxThemeState): Color = when {
    onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
    onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> onyxTheme.m3SurfaceContainerLow
    else -> onyxTheme.m3SurfaceContainer
}

private fun m3eSettingsUnselectedChipBg(onyxTheme: OnyxThemeState): Color = when {
    onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerHigh
    else -> onyxTheme.m3SurfaceContainerHighest
}

private fun resolveM3CategoryBadgeColors(
    category: SettingsCategory,
    onyxTheme: OnyxThemeState
): Pair<Color, Color> {
    val isLight = onyxTheme.isLightTheme
    // Harmonized pastel luminance/saturation tier across all 8 root categories (zero neon glare).
    return when (category) {
        SettingsCategory.UI_THEMES -> {
            val baseBg = if (isLight) Color(0xFFD5E3FF) else Color(0xFF1F3864)
            val baseFg = if (isLight) Color(0xFF1A3A70) else Color(0xFFBBD2FF)
            lerp(baseBg, onyxTheme.m3PrimaryContainer, 0.28f) to lerp(baseFg, onyxTheme.m3OnPrimaryContainer, 0.22f)
        }
        SettingsCategory.LIST ->
            if (isLight) Color(0xFFDCE4F5) to Color(0xFF283B60) else Color(0xFF26334D) to Color(0xFFC5D5F5)
        SettingsCategory.PLAYER ->
            if (isLight) Color(0xFFF6D6EA) to Color(0xFF5D2148) else Color(0xFF542241) to Color(0xFFF7C9E6)
        SettingsCategory.BACKGROUND_PIP ->
            if (isLight) Color(0xFFCDEEF0) to Color(0xFF004F55) else Color(0xFF124A50) to Color(0xFFA7ECF2)
        SettingsCategory.AUDIO ->
            if (isLight) Color(0xFFCFF3DC) to Color(0xFF0D522D) else Color(0xFF15492B) to Color(0xFFA8F0C4)
        SettingsCategory.SUBTITLE ->
            if (isLight) Color(0xFFFFE7C2) to Color(0xFF5D3A00) else Color(0xFF523400) to Color(0xFFFFDCA3)
        SettingsCategory.GENERAL ->
            if (isLight) Color(0xFFE6DDFF) to Color(0xFF391E73) else Color(0xFF3C2566) to Color(0xFFE6DDFF)
        SettingsCategory.ABOUT ->
            if (isLight) Color(0xFFFFD8DE) to Color(0xFF6B1427) else Color(0xFF5B1F2D) to Color(0xFFFFCFD7)
        else -> onyxTheme.m3SecondaryContainer to onyxTheme.m3OnSecondaryContainer
    }
}

private fun resolveM3NavTileBadgeColors(
    testTag: String,
    onyxTheme: OnyxThemeState
): Pair<Color, Color> {
    val isLight = onyxTheme.isLightTheme
    val blue = if (isLight) Color(0xFFD5E3FF) to Color(0xFF1A3A70) else Color(0xFF1F3864) to Color(0xFFBBD2FF)
    val lavender = if (isLight) Color(0xFFE6DDFF) to Color(0xFF391E73) else Color(0xFF3C2566) to Color(0xFFE6DDFF)
    val mint = if (isLight) Color(0xFFCFF3DC) to Color(0xFF0D522D) else Color(0xFF15492B) to Color(0xFFA8F0C4)
    val peach = if (isLight) Color(0xFFFFE4C4) to Color(0xFF5F3506) else Color(0xFF52300E) to Color(0xFFFFD8AB)
    val rose = if (isLight) Color(0xFFFFD8DE) to Color(0xFF6B1427) else Color(0xFF5B1F2D) to Color(0xFFFFCFD7)
    val teal = if (isLight) Color(0xFFCDEEF0) to Color(0xFF004F55) else Color(0xFF124A50) to Color(0xFFA7ECF2)
    return when (testTag) {
        "setting_navigation_bar_button" -> blue
        "setting_visual_styling_button" -> lavender
        "setting_app_font_button" -> teal
        "setting_performance_effects_button" -> peach
        else -> {
            val palette = arrayOf(blue, lavender, mint, peach, rose, teal)
            val idx = ((testTag.hashCode() % palette.size) + palette.size) % palette.size
            palette[idx]
        }
    }
}

@Composable
private fun SettingsRootOverview(
    isSyncEnabled: Boolean = true,
    onSelectCategory: (SettingsCategory) -> Unit
) {
    // Clean Main Settings Screen: ONLY shows the vertical list of Settings Category Folders
    val onyxTheme = LocalOnyxThemeState.current
    val iconTint = TextPrimary
    val categories = remember(iconTint) {
        listOf(
            Triple(SettingsCategory.UI_THEMES, Icons.Default.Palette, iconTint),
            Triple(SettingsCategory.LIST, Icons.Default.ViewList, iconTint),
            Triple(SettingsCategory.PLAYER, Icons.Default.PlayCircleOutline, iconTint),
            Triple(SettingsCategory.BACKGROUND_PIP, Icons.Default.PictureInPictureAlt, iconTint),
            Triple(SettingsCategory.AUDIO, Icons.AutoMirrored.Filled.VolumeUp, iconTint),
            Triple(SettingsCategory.SUBTITLE, Icons.Default.Subtitles, iconTint),
            Triple(SettingsCategory.GENERAL, Icons.Default.Build, iconTint),
            Triple(SettingsCategory.ABOUT, Icons.Default.Info, iconTint)
        )
    }

    val rootListState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = rootListState, enabled = isSyncEnabled)

    LazyColumn(
        state = rootListState,
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 8.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(if (onyxTheme.isMaterialExpressive) 3.dp else 12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = categories,
            key = { _, item -> item.first.name },
            contentType = { _, _ -> "settings_category_card" }
        ) { index, (category, icon, tint) ->
            val onCategoryClick = remember(category, onSelectCategory) {
                { onSelectCategory(category) }
            }
            val segment = when {
                categories.size == 1 -> null
                index == 0 -> SettingsCardSegment.TOP
                index == categories.lastIndex -> SettingsCardSegment.BOTTOM
                else -> SettingsCardSegment.MIDDLE
            }
            SettingsCategoryCard(
                category = category,
                icon = icon,
                tint = tint,
                segment = segment,
                onClick = onCategoryClick
            )
        }
    }
}

private val SettingsCategoryCardShape = RoundedCornerShape(20.dp)
private val SettingsCategoryIconShape = RoundedCornerShape(14.dp)

@Composable
private fun SettingsCategoryCard(
    category: SettingsCategory,
    icon: ImageVector,
    tint: Color,
    segment: SettingsCardSegment? = null,
    onClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (onyxTheme.isMaterialExpressive) {
        val m3Shape = remember(segment) {
            when (segment) {
                SettingsCardSegment.TOP -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                SettingsCardSegment.MIDDLE -> RoundedCornerShape(6.dp)
                SettingsCardSegment.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                null -> RoundedCornerShape(24.dp)
            }
        }
        val (badgeBg, badgeTint) = resolveM3CategoryBadgeColors(category, onyxTheme)
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.985f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 550f),
            label = "m3e_cat_press_scale"
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(m3Shape)
                .background(m3eSettingsCardSurface(onyxTheme))
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 15.dp)
                .testTag("settings_category_${category.name.lowercase(java.util.Locale.ROOT)}")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = category.localizedTitle(),
                    tint = badgeTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.localizedTitle(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = onyxTheme.m3OnSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = category.localizedSubtitle(),
                    fontSize = 12.sp,
                    color = onyxTheme.m3OnSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.72f)
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onyxGlassSurface(
                shape = SettingsCategoryCardShape,
                theme = onyxTheme,
                useLiveBackdropBlur = false
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("settings_category_${category.name.lowercase(java.util.Locale.ROOT)}")
    ) {
        val aureoleCatTint = if (onyxTheme.isAureoleTheme) {
            resolveAureoleExtraColors(onyxTheme.isLightTheme).folderTintFor(category.ordinal)
        } else {
            null
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .clip(SettingsCategoryIconShape)
                .background(
                    if (aureoleCatTint != null) {
                        aureoleCatTint.copy(alpha = if (onyxTheme.isLightTheme) 0.24f else 0.18f)
                    } else {
                        onyxTheme.glassElevatedColor
                    }
                )
                .border(
                    onyxTheme.glassBorderWidth,
                    if (aureoleCatTint != null) {
                        aureoleCatTint.copy(alpha = if (onyxTheme.isLightTheme) 0.56f else 0.42f)
                    } else {
                        onyxTheme.glassBorderColor
                    },
                    SettingsCategoryIconShape
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = category.localizedTitle(),
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.localizedTitle(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = category.localizedSubtitle(),
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextMuted
        )
    }
}

// ============================================================================
// 0. SETTINGS -> UI & THEMES (DEDICATED FIRST CATEGORY)
// ============================================================================
@Composable
internal fun UiAndThemesSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onOpenNavigationBar: () -> Unit,
    onOpenVisualStyling: () -> Unit,
    onOpenAppFont: () -> Unit,
    onOpenPerformanceEffects: () -> Unit,
    onShowToast: ((String) -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val listState = rememberLazyListState()
    val appThemeRows = remember { AppUiTheme.entries.chunked(2) }
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val afterThemeRows = 2 + appThemeRows.size
        val targetIndex = when (highlightedSettingId) {
            "ui_theme_mode" -> 0
            "ui_app_theme" -> 1
            "ui_navigation_bar" -> afterThemeRows
            "ui_visual_styling" -> afterThemeRows + 1
            "ui_app_font" -> afterThemeRows + 2
            "ui_performance_effects" -> afterThemeRows + 3
            "ui_thumbnail_corner", "ui_list_density" -> afterThemeRows + 4
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
            .fillMaxSize()
            .testTag("ui_themes_sub_screen")
    ) {
        // 1. THEME MODE
        item {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
            SettingsSectionCard(
                title = stringResource(R.string.settings_header_theme_mode),
                isHighlighted = highlightedSettingId == "ui_theme_mode"
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(if (onyxTheme.isMaterialExpressive) 20.dp else 14.dp))
                        .background(
                            if (onyxTheme.isMaterialExpressive) m3eSettingsUnselectedChipBg(onyxTheme)
                            else onyxTheme.glassElevatedColor
                        )
                        .then(
                            if (onyxTheme.isMaterialExpressive) Modifier
                            else Modifier.border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
                        )
                        .padding(4.dp)
                ) {
                    AppBaseThemeMode.entries.forEach { mode ->
                        val selected = onyxTheme.baseThemeMode == mode
                        val isM3e = onyxTheme.isMaterialExpressive
                        val modeChipShape = RoundedCornerShape(if (isM3e) 16.dp else 10.dp)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clip(modeChipShape)
                                .background(
                                    when {
                                        isM3e && selected -> onyxTheme.m3SecondaryContainer
                                        isM3e -> Color.Transparent
                                        selected -> OnyxActivePill
                                        else -> Color.Transparent
                                    }
                                )
                                .then(
                                    if (isM3e) Modifier
                                    else Modifier.border(
                                        width = if (selected) 1.2.dp else 0.dp,
                                        color = if (selected) accentColor else Color.Transparent,
                                        shape = modeChipShape
                                    )
                                )
                                .clickable { onUpdate { it.copy(baseThemeMode = mode) } }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("base_theme_mode_${mode.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (mode) {
                                                AppBaseThemeMode.AMOLED -> Color(0xFF000000)
                                                AppBaseThemeMode.DARK -> Color(0xFF1C2029)
                                                AppBaseThemeMode.LIGHT -> Color(0xFFF4F5F7)
                                            }
                                        )
                                        .border(0.8.dp, TextSecondary.copy(alpha = 0.6f), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = mode.localizedLabel(),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (selected) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // 2. APP THEME (lazy per-row grid inside seamless card segments)
        item(key = "app_theme_header") {
            SettingsSectionCardHeader(
                title = stringResource(R.string.settings_header_app_theme),
                isHighlighted = highlightedSettingId == "ui_app_theme"
            )
        }
        itemsIndexed(
            items = appThemeRows,
            key = { rowIndex, _ -> "app_theme_row_$rowIndex" }
        ) { rowIndex, rowItems ->
            val isLastRow = rowIndex == appThemeRows.lastIndex
            SettingsSectionCardSegmentBox(
                segment = if (isLastRow) SettingsCardSegment.BOTTOM else SettingsCardSegment.MIDDLE,
                isHighlighted = highlightedSettingId == "ui_app_theme",
                contentBottomPadding = if (isLastRow) 14.dp else 10.dp,
                outerBottomSpacing = if (isLastRow) 16.dp else 0.dp
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { theme ->
                        val selected = settings.appUiTheme == theme
                        AppUiThemePreviewCard(
                            theme = theme,
                            baseThemeMode = onyxTheme.baseThemeMode,
                            selected = selected,
                            dynamicCinemaAmbientColor = onyxTheme.dynamicCinemaAmbientColor,
                            onShowToast = onShowToast,
                            onClick = {
                                // Never override baseThemeMode — keep active AMOLED / Dark / Light mode intact
                                onUpdate { it.copy(appUiTheme = theme) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_ui_theme_${theme.name.lowercase(java.util.Locale.ROOT)}")
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 3. NAVIGATION BAR (DIRECTLY BELOW APP THEMES)
        item {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
            val navBaseCtx = LocalContext.current
            val navCtx = remember(navBaseCtx) { OnyxLocaleManager.getLocalizedContext(navBaseCtx) }
            val activeTabLabels = if (settings.navBarMode == NavigationBarMode.HIDDEN) {
                val menuItems = settings.bottomNavTabs.filter { it != com.example.model.BottomTab.HOME }
                stringResource(
                    R.string.settings_nav_bar_hidden_summary,
                    menuItems.joinToString(", ") { it.localizedLabel(navCtx) }
                )
            } else {
                stringResource(
                    R.string.settings_nav_bar_active_summary,
                    settings.navBarMode.localizedLabel(),
                    settings.bottomNavTabs.size,
                    settings.bottomNavTabs.joinToString(", ") { it.localizedLabel(navCtx) }
                )
            }
            UiThemesNavigationTile(
                title = stringResource(R.string.settings_cat_nav_bar_title),
                subtitle = activeTabLabels,
                icon = Icons.Rounded.Tune,
                iconContentDescription = stringResource(R.string.settings_cat_nav_bar_title),
                accentColor = accentColor,
                isHighlighted = highlightedSettingId == "ui_navigation_bar",
                testTag = "setting_navigation_bar_button",
                onClick = onOpenNavigationBar
            )
            }
        }

        // 4. VISUAL STYLING SUB-SCREEN ENTRY
        item {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
            UiThemesNavigationTile(
                title = stringResource(R.string.settings_cat_visual_styling_title),
                subtitle = stringResource(R.string.settings_visual_styling_short_sub),
                icon = Icons.Default.Palette,
                iconContentDescription = stringResource(R.string.settings_cat_visual_styling_title),
                accentColor = accentColor,
                isHighlighted = highlightedSettingId == "ui_visual_styling",
                testTag = "setting_visual_styling_button",
                onClick = onOpenVisualStyling
            )
            }
        }

        // 4b. APP FONT & TYPOGRAPHY SUB-SCREEN ENTRY
        item {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
            val activeFontSubtitle = if (settings.appFontPreset == com.example.model.AppFontPreset.CUSTOM &&
                settings.customFontDisplayName.isNotBlank()
            ) {
                stringResource(R.string.settings_custom_named_format, settings.customFontDisplayName)
            } else {
                settings.appFontPreset.localizedLabel()
            }
            UiThemesNavigationTile(
                title = stringResource(R.string.settings_cat_app_font_title),
                subtitle = activeFontSubtitle,
                icon = Icons.Rounded.FontDownload,
                iconContentDescription = stringResource(R.string.settings_cat_app_font_title),
                accentColor = accentColor,
                isHighlighted = highlightedSettingId == "ui_app_font",
                testTag = "setting_app_font_button",
                onClick = onOpenAppFont
            )
            }
        }

        // 4c. PERFORMANCE & EFFECTS SUB-SCREEN ENTRY
        item {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
            val performanceSubtitle = PerformanceEffectsPreset.localizedSummarySubtitle(
                enableBackdropBlur = settings.enableBackdropBlur,
                enableNavBarAnimations = settings.enableNavBarAnimations,
                enableFolderEffects = settings.enableFolderEffects
            )
            UiThemesNavigationTile(
                title = stringResource(R.string.settings_cat_perf_effects_title),
                subtitle = performanceSubtitle,
                icon = Icons.Default.Speed,
                iconContentDescription = stringResource(R.string.settings_cat_perf_effects_title),
                accentColor = accentColor,
                isHighlighted = highlightedSettingId == "ui_performance_effects",
                testTag = "setting_performance_effects_button",
                onClick = onOpenPerformanceEffects
            )
            }
        }

        // 5. THUMBNAIL FRAMING & LIST DENSITY
        item {
            SettingsSectionCard(
                title = stringResource(R.string.settings_header_thumb_density),
                isHighlighted = highlightedSettingId == "ui_thumbnail_corner" || highlightedSettingId == "ui_list_density"
            ) {
                Text(
                    text = stringResource(R.string.settings_thumb_corner_radius),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    ThumbnailCornerStyle.entries.forEach { corner ->
                        val selected = settings.thumbnailCornerStyle == corner
                        val isM3e = onyxTheme.isMaterialExpressive
                        val cornerTitle = corner.localizedLabel().substringBeforeLast(" ")
                        val cornerValue = "${corner.cornerDp}dp"
                        val chipShape = RoundedCornerShape(if (isM3e) (if (selected) 20.dp else 14.dp) else 12.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clip(chipShape)
                                .background(
                                    when {
                                        isM3e && selected -> onyxTheme.m3SecondaryContainer
                                        isM3e -> m3eSettingsUnselectedChipBg(onyxTheme)
                                        selected -> OnyxActivePill
                                        else -> NocturneCardElevated
                                    }
                                )
                                .then(
                                    if (isM3e) Modifier
                                    else Modifier.border(
                                        width = 1.dp,
                                        color = if (selected) accentColor else NocturneBorder,
                                        shape = chipShape
                                    )
                                )
                                .clickable { onUpdate { it.copy(thumbnailCornerStyle = corner) } }
                                .padding(vertical = 9.dp, horizontal = 6.dp)
                                .testTag("thumbnail_corner_${corner.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = cornerTitle,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    color = when {
                                        isM3e && selected -> onyxTheme.m3OnSecondaryContainer
                                        isM3e -> onyxTheme.m3OnSurfaceVariant
                                        selected -> TextPrimary
                                        else -> TextSecondary
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                                Text(
                                    text = cornerValue,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    color = when {
                                        isM3e && selected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.85f)
                                        isM3e -> onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.78f)
                                        selected -> accentColor
                                        else -> TextSecondary.copy(alpha = 0.85f)
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.settings_list_row_density),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    ListRowDensity.entries.forEach { density ->
                        val selected = settings.listRowDensity == density
                        val isM3e = onyxTheme.isMaterialExpressive
                        val chipShape = RoundedCornerShape(if (isM3e) (if (selected) 20.dp else 14.dp) else 12.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clip(chipShape)
                                .background(
                                    when {
                                        isM3e && selected -> onyxTheme.m3SecondaryContainer
                                        isM3e -> m3eSettingsUnselectedChipBg(onyxTheme)
                                        selected -> OnyxActivePill
                                        else -> NocturneCardElevated
                                    }
                                )
                                .then(
                                    if (isM3e) Modifier
                                    else Modifier.border(
                                        width = 1.dp,
                                        color = if (selected) accentColor else NocturneBorder,
                                        shape = chipShape
                                    )
                                )
                                .clickable { onUpdate { it.copy(listRowDensity = density) } }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("list_density_${density.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Text(
                                text = density.localizedLabel().substringBefore(" ("),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = when {
                                    isM3e && selected -> onyxTheme.m3OnSecondaryContainer
                                    isM3e -> onyxTheme.m3OnSurfaceVariant
                                    selected -> TextPrimary
                                    else -> TextSecondary
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UiThemesNavigationTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContentDescription: String,
    accentColor: Color,
    isHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (onyxTheme.isMaterialExpressive) {
        val m3Shape = RoundedCornerShape(24.dp)
        val (badgeBg, badgeTint) = resolveM3NavTileBadgeColors(testTag, onyxTheme)
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.985f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 550f),
            label = "m3e_nav_tile_press_scale"
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(m3Shape)
                .background(m3eSettingsCardSurface(onyxTheme))
                .settingsHighlightPulse(
                    isHighlighted = isHighlighted,
                    accentColor = onyxTheme.m3Primary,
                    shape = m3Shape
                )
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag(testTag)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = iconContentDescription,
                    tint = badgeTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = onyxTheme.m3OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(onyxTheme.m3SurfaceContainerHigh)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = subtitle,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = onyxTheme.m3OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
        return
    }
    val cardShape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(
                if (onyxTheme.isPureGlassActive) {
                    Modifier.onyxGlassSurface(
                        shape = cardShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = false,
                        isElevated = false
                    )
                } else {
                    Modifier
                        .clip(cardShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .then(
                            if (onyxTheme.appThemePalette.isWireframe || onyxTheme.isLightTheme) {
                                Modifier.border(0.7.dp, onyxTheme.glassBorderColor.copy(alpha = 0.55f), cardShape)
                            } else {
                                Modifier
                            }
                        )
                }
            )
            .settingsHighlightPulse(
                isHighlighted = isHighlighted,
                accentColor = accentColor,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(OnyxActivePill)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = iconContentDescription,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun PerformanceEffectsSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    onApplyPreset: (PerformanceEffectsPreset) -> Unit,
    onSetBackdropBlur: (Boolean) -> Unit,
    onSetNavBarAnimations: (Boolean) -> Unit,
    onSetFolderEffects: (Boolean) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val listState = rememberLazyListState()
    val activePreset = remember(
        settings.enableBackdropBlur,
        settings.enableNavBarAnimations,
        settings.enableFolderEffects
    ) {
        PerformanceEffectsPreset.resolve(
            enableBackdropBlur = settings.enableBackdropBlur,
            enableNavBarAnimations = settings.enableNavBarAnimations,
            enableFolderEffects = settings.enableFolderEffects
        )
    }
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("performance_effects_sub_screen")
    ) {
        item {
            SettingsSectionCard(
                title = stringResource(R.string.settings_header_preset),
                isHighlighted = highlightedSettingId == "ui_performance_effects"
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(if (onyxTheme.isMaterialExpressive) 20.dp else 14.dp))
                        .background(
                            if (onyxTheme.isMaterialExpressive) m3eSettingsUnselectedChipBg(onyxTheme)
                            else onyxTheme.glassElevatedColor
                        )
                        .then(
                            if (onyxTheme.isMaterialExpressive) Modifier
                            else Modifier.border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
                        )
                        .padding(4.dp)
                ) {
                    PerformanceEffectsPreset.entries.forEach { preset ->
                        val selected = activePreset == preset
                        val isM3e = onyxTheme.isMaterialExpressive
                        val presetShape = RoundedCornerShape(if (isM3e) 16.dp else 10.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clip(presetShape)
                                .background(
                                    when {
                                        isM3e && selected -> onyxTheme.m3SecondaryContainer
                                        isM3e -> Color.Transparent
                                        selected -> OnyxActivePill
                                        else -> Color.Transparent
                                    }
                                )
                                .then(
                                    if (isM3e) Modifier
                                    else Modifier.border(
                                        width = if (selected) 1.2.dp else 0.dp,
                                        color = if (selected) accentColor else Color.Transparent,
                                        shape = presetShape
                                    )
                                )
                                .clickable { onApplyPreset(preset) }
                                .padding(vertical = 10.dp, horizontal = 8.dp)
                                .testTag("perf_preset_${preset.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Text(
                                text = preset.localizedLabel(),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = when {
                                    isM3e && selected -> onyxTheme.m3OnSecondaryContainer
                                    isM3e -> onyxTheme.m3OnSurfaceVariant
                                    selected -> TextPrimary
                                    else -> TextSecondary
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSegmentedRowsSection(
                title = stringResource(R.string.settings_header_effects_anims),
                rows = listOf(
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.settings_perf_blur_title),
                            subtitle = stringResource(R.string.settings_perf_blur_desc),
                            checked = settings.enableBackdropBlur,
                            accentColor = accentColor,
                            onCheckedChange = onSetBackdropBlur,
                            testTag = "perf_toggle_backdrop_blur"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.settings_perf_nav_anim_title),
                            subtitle = stringResource(R.string.settings_perf_nav_anim_desc),
                            checked = settings.enableNavBarAnimations,
                            accentColor = accentColor,
                            onCheckedChange = onSetNavBarAnimations,
                            testTag = "perf_toggle_nav_bar_animations"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.settings_perf_folder_fx_title),
                            subtitle = stringResource(R.string.settings_perf_folder_fx_desc),
                            checked = settings.enableFolderEffects,
                            accentColor = accentColor,
                            onCheckedChange = onSetFolderEffects,
                            testTag = "perf_toggle_folder_effects"
                        )
                    }
                )
            )
        }
    }
}

@Composable
private fun AppUiThemePreviewCard(
    theme: AppUiTheme,
    baseThemeMode: AppBaseThemeMode,
    selected: Boolean,
    dynamicCinemaAmbientColor: Color,
    onShowToast: ((String) -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val previewContext = LocalContext.current
    val previewM3Tokens = remember(previewContext, baseThemeMode, onyxTheme.accentOption, theme) {
        if (theme == AppUiTheme.MATERIAL_EXPRESSIVE) {
            resolveMaterialTonalTokens(previewContext, baseThemeMode, onyxTheme.accentOption)
        } else {
            null
        }
    }
    val previewPalette = remember(baseThemeMode, theme, dynamicCinemaAmbientColor, previewM3Tokens) {
        resolveAppThemePalette(
            mode = baseThemeMode,
            theme = theme,
            dynamicCinemaTopColor = dynamicCinemaAmbientColor,
            materialTonalTokens = previewM3Tokens
        )
    }
    val previewBrush = remember(previewPalette) {
        Brush.verticalGradient(*previewPalette.canvasStops.toTypedArray())
    }
    val isPreviewLight = previewPalette.isLightPalette
    val previewInk = if (isPreviewLight) Color(0xFF111318) else Color.White

    val lastCardIsLight = remember { mutableStateOf(onyxTheme.isLightTheme) }
    val cardPolarityChanged = lastCardIsLight.value != onyxTheme.isLightTheme
    SideEffect {
        lastCardIsLight.value = onyxTheme.isLightTheme
    }
    val cardColorAnimSpec = if (cardPolarityChanged) {
        androidx.compose.animation.core.snap<Color>()
    } else {
        tween<Color>(durationMillis = 240, easing = FastOutSlowInEasing)
    }
    val targetCardBackground = when {
        selected && onyxTheme.appThemePalette.isWireframe ->
            if (onyxTheme.isLightTheme) Color(0x0D111318) else Color(0x0DFFFFFF)
        selected -> OnyxActivePill
        onyxTheme.appThemePalette.isWireframe ->
            if (onyxTheme.isLightTheme) Color.White.copy(alpha = 0f) else Color(0x05FFFFFF)
        else -> onyxTheme.glassElevatedColor
    }
    val cardBackground by animateColorAsState(
        targetValue = targetCardBackground,
        animationSpec = cardColorAnimSpec,
        label = "appUiThemePreviewCardBg"
    )
    val targetSelectedBorderColor = if (onyxTheme.isLightTheme) onyxTheme.accentColor else Color.White
    val selectedBorderColor by animateColorAsState(
        targetValue = targetSelectedBorderColor,
        animationSpec = cardColorAnimSpec,
        label = "appUiThemePreviewCardSelectedBorder"
    )
    val previewBoxBorderColor = when {
        isPreviewLight && previewPalette.isWireframe -> Color(0x55111318)
        isPreviewLight && previewPalette.isGlassTheme -> Color(0x381B2433)
        isPreviewLight -> previewPalette.surfaceBorder
        previewPalette.isWireframe -> Color(0x45FFFFFF)
        previewPalette.isGlassTheme -> Color.White.copy(alpha = 0.24f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val previewGlassRimBrush = remember(previewPalette, isPreviewLight, baseThemeMode) {
        if (!previewPalette.isGlassTheme) {
            null
        } else if (isPreviewLight) {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.94f),
                0.50f to Color(0xFF1B2433).copy(alpha = 0.16f),
                1.00f to Color(0xFF1B2433).copy(alpha = 0.24f)
            )
        } else if (baseThemeMode == AppBaseThemeMode.AMOLED) {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.34f),
                0.50f to Color.White.copy(alpha = 0.06f),
                1.00f to Color.White.copy(alpha = 0.16f)
            )
        } else {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.38f),
                0.50f to Color.White.copy(alpha = 0.08f),
                1.00f to Color.White.copy(alpha = 0.18f)
            )
        }
    }

    val isAureoleCard = theme == AppUiTheme.AUREOLE
    val secretScope = rememberCoroutineScope()
    val secretWiggleOffset = remember { Animatable(0f) }
    var secretTapCount by remember { mutableIntStateOf(0) }
    var secretLastTapMs by remember { mutableLongStateOf(0L) }
    var secretLineIndex by remember { mutableIntStateOf(0) }
    var showMimicCornerPeek by remember { mutableStateOf(false) }

    LaunchedEffect(showMimicCornerPeek) {
        if (showMimicCornerPeek) {
            delay(1800L)
            showMimicCornerPeek = false
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationX = if (isAureoleCard) secretWiggleOffset.value else 0f
            }
            .clip(RoundedCornerShape(14.dp))
            .background(cardBackground)
            .border(
                width = if (selected) 1.4.dp else 0.8.dp,
                color = if (selected) selectedBorderColor else onyxTheme.glassBorderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable {
                onClick()
                if (isAureoleCard) {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - secretLastTapMs <= 1400L) {
                        secretTapCount += 1
                    } else {
                        secretTapCount = 1
                    }
                    secretLastTapMs = now
                    if (secretTapCount >= 3) {
                        secretTapCount = 0
                        val msgRes = if (secretLineIndex % 2 == 0) {
                            R.string.theme_aureole_secret_1
                        } else {
                            R.string.theme_aureole_secret_2
                        }
                        secretLineIndex += 1
                        val msg = previewContext.getString(msgRes)
                        onShowToast?.invoke(msg)
                        showMimicCornerPeek = true
                        if (onyxTheme.enableFolderEffects) {
                            secretScope.launch {
                                listOf(-10f, 10f, -7f, 7f, -3f, 3f, 0f).forEach { target ->
                                    secretWiggleOffset.animateTo(
                                        targetValue = target,
                                        animationSpec = tween(durationMillis = 48, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            .padding(10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        // Miniature live mode-aware UI preview box showing exact canvas gradient, 2 miniature list rows, and floating dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(previewBrush)
                .then(
                    if (previewGlassRimBrush != null) {
                        Modifier.border(0.85.dp, previewGlassRimBrush, RoundedCornerShape(10.dp))
                    } else {
                        Modifier.border(0.7.dp, previewBoxBorderColor, RoundedCornerShape(10.dp))
                    }
                )
        ) {
            if (theme == AppUiTheme.PURE_GLASS) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val blobAlpha = if (isPreviewLight) 0.24f else 0.30f
                            val center1 = Offset(size.width * 0.20f, size.height * 0.30f)
                            val radius1 = size.maxDimension * 0.62f
                            val brush1 = Brush.radialGradient(
                                colors = listOf(Color(0xFF38BDF8).copy(alpha = blobAlpha), Color.Transparent),
                                center = center1,
                                radius = radius1
                            )
                            val center2 = Offset(size.width * 0.82f, size.height * 0.72f)
                            val radius2 = size.maxDimension * 0.58f
                            val brush2 = Brush.radialGradient(
                                colors = listOf(Color(0xFFA78BFA).copy(alpha = blobAlpha * 0.85f), Color.Transparent),
                                center = center2,
                                radius = radius2
                            )
                            onDrawBehind {
                                drawCircle(brush = brush1, radius = radius1, center = center1)
                                drawCircle(brush = brush2, radius = radius2, center = center2)
                            }
                        }
                )
            }
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            ) {
            // Miniature Header Row
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(previewInk.copy(alpha = if (isPreviewLight) 0.80f else 0.88f))
                )
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(previewPalette.surfaceElevated)
                        .then(
                            if (previewGlassRimBrush != null) {
                                Modifier.border(
                                    width = 0.7.dp,
                                    brush = previewGlassRimBrush,
                                    shape = CircleShape
                                )
                            } else {
                                Modifier.border(
                                    width = (previewPalette.dockBorderWidthDp * 0.65f).dp,
                                    color = previewPalette.dockBorderColor,
                                    shape = CircleShape
                                )
                            }
                        )
                )
            }

            // 2 Miniature List-Row Bars with exact theme card fill & border
            if (theme == AppUiTheme.MATERIAL_EXPRESSIVE && previewM3Tokens != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val topShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
                    val bottomShape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    repeat(2) { rowIdx ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(13.dp)
                                .clip(if (rowIdx == 0) topShape else bottomShape)
                                .background(
                                    if (baseThemeMode == AppBaseThemeMode.AMOLED) {
                                        previewM3Tokens.m3SurfaceContainerLow
                                    } else {
                                        previewM3Tokens.m3SurfaceContainer
                                    }
                                )
                                .padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (rowIdx == 0) {
                                            previewM3Tokens.m3PrimaryContainer
                                        } else {
                                            previewM3Tokens.m3TertiaryContainer
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(4.5.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (rowIdx == 0) 34.dp else 26.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(previewM3Tokens.m3OnSurface.copy(alpha = 0.80f))
                            )
                        }
                    }
                }
            } else {
            Column(verticalArrangement = Arrangement.spacedBy(3.5.dp)) {
                repeat(2) { rowIdx ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(previewPalette.surfaceCard)
                            .then(
                                if (previewGlassRimBrush != null) {
                                    Modifier.border(
                                        width = 0.7.dp,
                                        brush = previewGlassRimBrush,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                } else {
                                    Modifier.border(
                                        width = (previewPalette.borderWidthDp * 0.65f).dp,
                                        color = previewPalette.surfaceBorder,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                }
                            )
                            .padding(horizontal = 3.5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(11.dp)
                                .height(6.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (theme == AppUiTheme.AUREOLE) {
                                        if (rowIdx == 0) {
                                            if (isPreviewLight) Color(0xFF79B4D2) else Color(0xFF8EC5E2)
                                        } else {
                                            if (isPreviewLight) Color(0xFFC49A45) else Color(0xFFDDB668)
                                        }
                                    } else {
                                        previewInk.copy(
                                            alpha = when {
                                                isPreviewLight && rowIdx == 0 -> 0.16f
                                                isPreviewLight -> 0.11f
                                                rowIdx == 0 -> 0.22f
                                                else -> 0.15f
                                            }
                                        )
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .width(if (rowIdx == 0) 34.dp else 26.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(previewInk.copy(alpha = if (isPreviewLight) 0.62f else 0.72f))
                        )
                    }
                }
            }
            }

            // Miniature Floating Bottom Navigation Dock Pill
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(10.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(previewPalette.surfaceElevated)
                    .then(
                        if (previewGlassRimBrush != null) {
                            Modifier.border(
                                width = 0.7.dp,
                                brush = previewGlassRimBrush,
                                shape = CircleShape
                            )
                        } else {
                            Modifier.border(
                                width = (previewPalette.dockBorderWidthDp * 0.65f).dp,
                                color = previewPalette.dockBorderColor,
                                shape = CircleShape
                            )
                        }
                    )
                    .padding(horizontal = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(15.dp)
                        .height(5.5.dp)
                        .clip(CircleShape)
                        .background(previewPalette.dockActivePill)
                        .then(
                            if (previewPalette.dockActivePillBorder.alpha > 0f) {
                                Modifier.border(0.8.dp, previewPalette.dockActivePillBorder, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                )
                repeat(3) { dotIdx ->
                    Box(
                        modifier = Modifier
                            .size(3.5.dp)
                            .clip(CircleShape)
                            .background(
                                if (theme == AppUiTheme.AUREOLE && dotIdx == 2) {
                                    if (isPreviewLight) Color(0xFFB83B48) else Color(0xFFD45B66)
                                } else {
                                    previewPalette.secondaryText.copy(alpha = 0.7f)
                                }
                            )
                    )
                }
            }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = theme.localizedLabel(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                color = if (selected) TextPrimary else TextPrimary.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.label_selected),
                    tint = selectedBorderColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        }

        if (isAureoleCard) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showMimicCornerPeek,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(260)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
            ) {
                AureoleMimicCornerPeek(isLight = isPreviewLight)
            }
        }
    }
}

@Composable
private fun PlayerControlsThemePreviewCard(
    style: PlayerControlsTheme,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
    // Dark/AMOLED cinema preview box uses cinemaSafeAccent; Light Mode uses frosted light preview surface + dark obsidian/accent glyphs
    val previewAccent = onyxTheme.cinemaSafeAccent
    val lightPreviewBg = lerp(Color(0xFFE6EAF2), onyxTheme.appThemePalette.themeAmbientTint, 0.25f)
    val lightPreviewFg = if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
        Color(0xFF14171F)
    } else {
        onyxTheme.accentColor
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (onyxTheme.isMaterialExpressive) 18.dp else 14.dp))
            .background(
                when {
                    onyxTheme.isMaterialExpressive && selected -> onyxTheme.m3SecondaryContainer
                    onyxTheme.isMaterialExpressive -> m3eSettingsUnselectedChipBg(onyxTheme)
                    selected -> OnyxActivePill
                    else -> onyxTheme.glassElevatedColor
                }
            )
            .then(
                if (onyxTheme.isMaterialExpressive) Modifier
                else Modifier.border(
                    width = if (selected) 1.4.dp else 0.8.dp,
                    color = if (selected) accentColor else onyxTheme.glassBorderColor,
                    shape = RoundedCornerShape(14.dp)
                )
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isLight) lightPreviewBg else Color(0xFF0A0A0D))
                .border(
                    width = if (isLight) 1.dp else 0.6.dp,
                    color = if (isLight) Color(0x1C111318) else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp)
                )
        ) {
            val m3Preview = remember(previewAccent, onyxTheme.m3Primary) {
                com.example.ui.player.resolveM3eCinemaTokens(previewAccent, onyxTheme.m3Primary)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .padding(horizontal = 10.dp)
            ) {
                val cx = size.width * 0.42f
                val cy = size.height / 2f
                val meterX = size.width * 0.86f
                if (isLight) {
                    val obsidian = Color(0xFF14171F)
                    val softSlate = Color(0xFFC4CBD8)
                    val mutedSlate = Color(0xFFAAB2C2)
                    when (style) {
                        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
                            drawCircle(softSlate, radius = 8.dp.toPx(), center = Offset(cx - 24.dp.toPx(), cy))
                            drawCircle(obsidian, radius = 12.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(softSlate, radius = 8.dp.toPx(), center = Offset(cx + 24.dp.toPx(), cy))
                            drawRoundRect(
                                color = softSlate,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = obsidian,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 1.dp.toPx()),
                                size = Size(6.dp.toPx(), 12.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
                            val r = 5.dp.toPx()
                            drawRoundRect(
                                color = Color(0xFFCFD6E3),
                                topLeft = Offset(cx - 31.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(14.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(cx - 11.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(22.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(r)
                            )
                            drawRoundRect(
                                color = obsidian,
                                topLeft = Offset(cx - 11.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(22.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(r),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color(0xFFCFD6E3),
                                topLeft = Offset(cx + 17.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(14.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color(0xFFCFD6E3),
                                topLeft = Offset(meterX - 5.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(10.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawRoundRect(
                                color = lightPreviewFg,
                                topLeft = Offset(meterX - 5.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(10.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
                            val stroke = Stroke(width = 1.3.dp.toPx())
                            drawCircle(obsidian.copy(alpha = 0.75f), radius = 7.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy), style = stroke)
                            drawCircle(lightPreviewFg, radius = 11.dp.toPx(), center = Offset(cx, cy), style = stroke)
                            drawCircle(obsidian.copy(alpha = 0.75f), radius = 7.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy), style = stroke)
                            drawLine(
                                color = mutedSlate,
                                start = Offset(meterX, cy - 11.dp.toPx()),
                                end = Offset(meterX, cy + 11.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = lightPreviewFg,
                                start = Offset(meterX, cy - 1.dp.toPx()),
                                end = Offset(meterX, cy + 11.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        PlayerControlsTheme.CINEMA_DOCK -> {
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color(0x1F111318),
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawCircle(mutedSlate, radius = 4.dp.toPx(), center = Offset(cx - 18.dp.toPx(), cy))
                            drawCircle(obsidian, radius = 7.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(mutedSlate, radius = 4.dp.toPx(), center = Offset(cx + 18.dp.toPx(), cy))
                            for (i in 0..4) {
                                val ty = cy - 9.dp.toPx() + i * 4.5.dp.toPx()
                                drawLine(
                                    color = if (i >= 2) lightPreviewFg else mutedSlate,
                                    start = Offset(meterX - 4.dp.toPx(), ty),
                                    end = Offset(meterX + 4.dp.toPx(), ty),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                        }
                        PlayerControlsTheme.SEGMENTED_PILL -> {
                            drawRoundRect(
                                color = softSlate,
                                topLeft = Offset(cx - 33.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(13.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(7.dp.toPx())
                            )
                            drawRoundRect(
                                color = obsidian,
                                topLeft = Offset(cx - 16.dp.toPx(), cy - 9.dp.toPx()),
                                size = Size(32.dp.toPx(), 18.dp.toPx()),
                                cornerRadius = CornerRadius(9.dp.toPx())
                            )
                            drawRoundRect(
                                color = softSlate,
                                topLeft = Offset(cx + 20.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(13.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(7.dp.toPx())
                            )
                            drawCircle(lightPreviewFg, radius = 3.5.dp.toPx(), center = Offset(meterX, cy - 8.dp.toPx()))
                            drawRoundRect(
                                color = obsidian,
                                topLeft = Offset(meterX - 2.5.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(5.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(2.5.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.TACTILE_MATTE -> {
                            val matteFill = Color(0xFFDDE3EE)
                            val graphite = Color(0xFF3A4050)
                            drawCircle(matteFill, radius = 12.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(graphite, radius = 12.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.5.dp.toPx()))
                            drawCircle(obsidian, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
                            drawCircle(matteFill, radius = 7.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy))
                            drawCircle(graphite, radius = 7.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy), style = Stroke(width = 1.1.dp.toPx()))
                            drawCircle(matteFill, radius = 7.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy))
                            drawCircle(graphite, radius = 7.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy), style = Stroke(width = 1.1.dp.toPx()))
                            drawLine(
                                color = graphite,
                                start = Offset(meterX, cy - 11.dp.toPx()),
                                end = Offset(meterX, cy + 11.dp.toPx()),
                                strokeWidth = 3.dp.toPx()
                            )
                            drawRoundRect(
                                color = lightPreviewFg,
                                topLeft = Offset(meterX - 5.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(10.dp.toPx(), 4.dp.toPx()),
                                cornerRadius = CornerRadius(1.5.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
                            drawCircle(lightPreviewFg.copy(alpha = 0.22f), radius = 15.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(lightPreviewFg, radius = 11.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(lightPreviewFg.copy(alpha = 0.28f), radius = 7.5.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy))
                            drawCircle(lightPreviewFg.copy(alpha = 0.28f), radius = 7.5.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy))
                            drawRoundRect(
                                color = lightPreviewFg.copy(alpha = 0.24f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = lightPreviewFg,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(6.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.PURE_GLASS -> {
                            val glassRim = Brush.linearGradient(
                                0.00f to Color.White.copy(alpha = 0.94f),
                                0.50f to Color(0xFF1B2433).copy(alpha = 0.16f),
                                1.00f to Color(0xFF1B2433).copy(alpha = 0.28f)
                            )
                            val discFill = Brush.linearGradient(
                                0.00f to Color.White.copy(alpha = 0.80f),
                                1.00f to Color(0xFFDCE3EE).copy(alpha = 0.55f)
                            )
                            listOf(cx - 24.dp.toPx() to 8.dp.toPx(), cx to 12.dp.toPx(), cx + 24.dp.toPx() to 8.dp.toPx()).forEach { (x, r) ->
                                drawCircle(brush = discFill, radius = r, center = Offset(x, cy))
                                drawCircle(brush = glassRim, radius = r, center = Offset(x, cy), style = Stroke(width = 1.1.dp.toPx()))
                            }
                            drawArc(
                                color = Color.White.copy(alpha = 0.85f),
                                startAngle = 212f,
                                sweepAngle = 116f,
                                useCenter = false,
                                topLeft = Offset(cx - 9.8.dp.toPx(), cy - 9.8.dp.toPx()),
                                size = Size(19.6.dp.toPx(), 19.6.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.62f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                brush = glassRim,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                            drawRoundRect(
                                color = obsidian.copy(alpha = 0.82f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 1.dp.toPx()),
                                size = Size(6.dp.toPx(), 12.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
                            // True M3E borderless preview: connected center group + solo circle & tinted active squircle
                            val soloFill = Color(0xFF1F2126).copy(alpha = 0.86f)
                            val outerR = CornerRadius(7.5.dp.toPx())
                            val innerR = CornerRadius(2.8.dp.toPx())
                            val sideW = 14.dp.toPx()
                            val sideH = 15.dp.toPx()
                            val heroW = 18.5.dp.toPx()
                            val heroH = 18.5.dp.toPx()
                            val gap = 2.dp.toPx()
                            val prevPath = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        left = cx - heroW / 2f - gap - sideW,
                                        top = cy - sideH / 2f,
                                        right = cx - heroW / 2f - gap,
                                        bottom = cy + sideH / 2f,
                                        topLeftCornerRadius = outerR,
                                        bottomLeftCornerRadius = outerR,
                                        topRightCornerRadius = innerR,
                                        bottomRightCornerRadius = innerR
                                    )
                                )
                            }
                            val nextPath = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        left = cx + heroW / 2f + gap,
                                        top = cy - sideH / 2f,
                                        right = cx + heroW / 2f + gap + sideW,
                                        bottom = cy + sideH / 2f,
                                        topLeftCornerRadius = innerR,
                                        bottomLeftCornerRadius = innerR,
                                        topRightCornerRadius = outerR,
                                        bottomRightCornerRadius = outerR
                                    )
                                )
                            }
                            drawPath(prevPath, color = soloFill)
                            drawRoundRect(
                                color = m3Preview.primary,
                                topLeft = Offset(cx - heroW / 2f, cy - heroH / 2f),
                                size = Size(heroW, heroH),
                                cornerRadius = CornerRadius(5.5.dp.toPx())
                            )
                            drawRoundRect(
                                color = m3Preview.onPrimary,
                                topLeft = Offset(cx - 2.7.dp.toPx(), cy - 2.7.dp.toPx()),
                                size = Size(5.4.dp.toPx(), 5.4.dp.toPx()),
                                cornerRadius = CornerRadius(1.5.dp.toPx())
                            )
                            drawPath(nextPath, color = soloFill)
                            // Solo borderless circle + active tinted squircle
                            drawCircle(
                                color = soloFill,
                                radius = 6.2.dp.toPx(),
                                center = Offset(meterX - 8.5.dp.toPx(), cy)
                            )
                            drawRoundRect(
                                color = m3Preview.primaryContainer,
                                topLeft = Offset(meterX + 1.5.dp.toPx(), cy - 6.2.dp.toPx()),
                                size = Size(12.4.dp.toPx(), 12.4.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawCircle(
                                color = m3Preview.onPrimaryContainer,
                                radius = 2.dp.toPx(),
                                center = Offset(meterX + 7.7.dp.toPx(), cy)
                            )
                        }
                        PlayerControlsTheme.ENDE -> {
                            val endeCapsule = Color(0xFF171C28).copy(alpha = 0.84f)
                            val endeGold = Color(0xFFDDB668)
                            val endeFrost = Color(0xFF8EC5E2)
                            val endeCream = Color(0xFFEFECE4)
                            val endeRuby = Color(0xFFD45B66)
                            drawRoundRect(
                                color = endeCapsule,
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx())
                            )
                            drawRoundRect(
                                color = endeGold.copy(alpha = 0.72f),
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawCircle(endeGold.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(endeCream, radius = 7.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(endeFrost.copy(alpha = 0.90f), radius = 4.2.dp.toPx(), center = Offset(cx - 19.dp.toPx(), cy))
                            drawCircle(endeCream.copy(alpha = 0.78f), radius = 4.2.dp.toPx(), center = Offset(cx + 19.dp.toPx(), cy))
                            drawCircle(endeRuby, radius = 2.dp.toPx(), center = Offset(meterX, cy - 8.5.dp.toPx()))
                            drawRoundRect(
                                color = endeCapsule,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 4.dp.toPx()),
                                size = Size(6.dp.toPx(), 15.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = endeGold,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy + 2.dp.toPx()),
                                size = Size(6.dp.toPx(), 9.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                    }
                } else {
                    when (style) {
                        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
                            drawCircle(Color(0xFF1E1E24), radius = 8.dp.toPx(), center = Offset(cx - 24.dp.toPx(), cy))
                            drawCircle(Color.White, radius = 12.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(Color(0xFF1E1E24), radius = 8.dp.toPx(), center = Offset(cx + 24.dp.toPx(), cy))
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.22f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 1.dp.toPx()),
                                size = Size(6.dp.toPx(), 12.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
                            val r = 5.dp.toPx()
                            drawRoundRect(
                                color = Color(0xFF23252E),
                                topLeft = Offset(cx - 31.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(14.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.9f),
                                topLeft = Offset(cx - 11.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(22.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(r)
                            )
                            drawRoundRect(
                                color = Color(0xFF23252E),
                                topLeft = Offset(cx + 17.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(14.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color(0xFF23252E),
                                topLeft = Offset(meterX - 5.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(10.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawRoundRect(
                                color = previewAccent.copy(alpha = 0.85f),
                                topLeft = Offset(meterX - 5.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(10.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
                            val stroke = Stroke(width = 1.3.dp.toPx())
                            drawCircle(Color.White.copy(alpha = 0.65f), radius = 7.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy), style = stroke)
                            drawCircle(previewAccent, radius = 11.dp.toPx(), center = Offset(cx, cy), style = stroke)
                            drawCircle(Color.White.copy(alpha = 0.65f), radius = 7.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy), style = stroke)
                            drawLine(
                                color = Color.White.copy(alpha = 0.25f),
                                start = Offset(meterX, cy - 11.dp.toPx()),
                                end = Offset(meterX, cy + 11.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = previewAccent,
                                start = Offset(meterX, cy - 1.dp.toPx()),
                                end = Offset(meterX, cy + 11.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        PlayerControlsTheme.CINEMA_DOCK -> {
                            drawRoundRect(
                                color = Color(0xFF1A1B22),
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx())
                            )
                            drawRoundRect(
                                color = previewAccent.copy(alpha = 0.45f),
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawCircle(Color.White.copy(alpha = 0.7f), radius = 4.dp.toPx(), center = Offset(cx - 18.dp.toPx(), cy))
                            drawCircle(Color.White, radius = 7.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(Color.White.copy(alpha = 0.7f), radius = 4.dp.toPx(), center = Offset(cx + 18.dp.toPx(), cy))
                            for (i in 0..4) {
                                val ty = cy - 9.dp.toPx() + i * 4.5.dp.toPx()
                                drawLine(
                                    color = if (i >= 2) previewAccent else Color.White.copy(alpha = 0.3f),
                                    start = Offset(meterX - 4.dp.toPx(), ty),
                                    end = Offset(meterX + 4.dp.toPx(), ty),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                        }
                        PlayerControlsTheme.SEGMENTED_PILL -> {
                            drawRoundRect(
                                color = Color(0xFF22242C),
                                topLeft = Offset(cx - 33.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(13.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(7.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(cx - 16.dp.toPx(), cy - 9.dp.toPx()),
                                size = Size(32.dp.toPx(), 18.dp.toPx()),
                                cornerRadius = CornerRadius(9.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color(0xFF22242C),
                                topLeft = Offset(cx + 20.dp.toPx(), cy - 7.dp.toPx()),
                                size = Size(13.dp.toPx(), 14.dp.toPx()),
                                cornerRadius = CornerRadius(7.dp.toPx())
                            )
                            drawCircle(previewAccent, radius = 3.5.dp.toPx(), center = Offset(meterX, cy - 8.dp.toPx()))
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(meterX - 2.5.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(5.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(2.5.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.TACTILE_MATTE -> {
                            drawCircle(Color(0xFF0B0B0E), radius = 12.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(Color(0xFF2C2E38), radius = 12.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.5.dp.toPx()))
                            drawCircle(previewAccent.copy(alpha = 0.85f), radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 0.9.dp.toPx()))
                            drawCircle(Color(0xFF0B0B0E), radius = 7.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy))
                            drawCircle(Color(0xFF2C2E38), radius = 7.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy), style = Stroke(width = 1.dp.toPx()))
                            drawCircle(Color(0xFF0B0B0E), radius = 7.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy))
                            drawCircle(Color(0xFF2C2E38), radius = 7.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy), style = Stroke(width = 1.dp.toPx()))
                            drawLine(
                                color = Color(0xFF2C2E38),
                                start = Offset(meterX, cy - 11.dp.toPx()),
                                end = Offset(meterX, cy + 11.dp.toPx()),
                                strokeWidth = 3.dp.toPx()
                            )
                            drawRoundRect(
                                color = previewAccent,
                                topLeft = Offset(meterX - 5.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(10.dp.toPx(), 4.dp.toPx()),
                                cornerRadius = CornerRadius(1.5.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
                            drawCircle(previewAccent.copy(alpha = 0.25f), radius = 15.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(previewAccent, radius = 11.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(previewAccent.copy(alpha = 0.28f), radius = 7.5.dp.toPx(), center = Offset(cx - 23.dp.toPx(), cy))
                            drawCircle(previewAccent.copy(alpha = 0.28f), radius = 7.5.dp.toPx(), center = Offset(cx + 23.dp.toPx(), cy))
                            drawRoundRect(
                                color = previewAccent.copy(alpha = 0.25f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = previewAccent,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 2.dp.toPx()),
                                size = Size(6.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.PURE_GLASS -> {
                            val glassRim = Brush.linearGradient(
                                0.00f to Color.White.copy(alpha = 0.56f),
                                0.50f to Color.White.copy(alpha = 0.14f),
                                1.00f to Color.White.copy(alpha = 0.30f)
                            )
                            val discFill = Brush.linearGradient(
                                0.00f to Color.White.copy(alpha = 0.18f),
                                0.50f to Color.White.copy(alpha = 0.06f),
                                1.00f to Color.White.copy(alpha = 0.10f)
                            )
                            listOf(cx - 24.dp.toPx() to 8.dp.toPx(), cx to 12.dp.toPx(), cx + 24.dp.toPx() to 8.dp.toPx()).forEach { (x, r) ->
                                drawCircle(color = Color.Black.copy(alpha = 0.28f), radius = r, center = Offset(x, cy))
                                drawCircle(brush = discFill, radius = r, center = Offset(x, cy))
                                val arcInset = r * 0.20f
                                drawArc(
                                    color = Color.White.copy(alpha = 0.32f),
                                    startAngle = 212f,
                                    sweepAngle = 116f,
                                    useCenter = false,
                                    topLeft = Offset(x - r + arcInset, cy - r + arcInset),
                                    size = Size((r - arcInset) * 2f, (r - arcInset) * 2f),
                                    style = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawCircle(brush = glassRim, radius = r, center = Offset(x, cy), style = Stroke(width = 1.05.dp.toPx()))
                            }
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.34f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.14f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                brush = glassRim,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 11.dp.toPx()),
                                size = Size(6.dp.toPx(), 22.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                                style = Stroke(width = 0.85.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.88f),
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 1.dp.toPx()),
                                size = Size(6.dp.toPx(), 12.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
                            // True M3E borderless dark preview: connected center group + solo circle & tinted active squircle
                            val soloFill = Color(0xFF1F2126).copy(alpha = 0.86f)
                            val outerR = CornerRadius(7.5.dp.toPx())
                            val innerR = CornerRadius(2.8.dp.toPx())
                            val sideW = 14.dp.toPx()
                            val sideH = 15.dp.toPx()
                            val heroW = 18.5.dp.toPx()
                            val heroH = 18.5.dp.toPx()
                            val gap = 2.dp.toPx()
                            val prevPath = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        left = cx - heroW / 2f - gap - sideW,
                                        top = cy - sideH / 2f,
                                        right = cx - heroW / 2f - gap,
                                        bottom = cy + sideH / 2f,
                                        topLeftCornerRadius = outerR,
                                        bottomLeftCornerRadius = outerR,
                                        topRightCornerRadius = innerR,
                                        bottomRightCornerRadius = innerR
                                    )
                                )
                            }
                            val nextPath = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        left = cx + heroW / 2f + gap,
                                        top = cy - sideH / 2f,
                                        right = cx + heroW / 2f + gap + sideW,
                                        bottom = cy + sideH / 2f,
                                        topLeftCornerRadius = innerR,
                                        bottomLeftCornerRadius = innerR,
                                        topRightCornerRadius = outerR,
                                        bottomRightCornerRadius = outerR
                                    )
                                )
                            }
                            drawPath(prevPath, color = soloFill)
                            drawRoundRect(
                                color = m3Preview.primary,
                                topLeft = Offset(cx - heroW / 2f, cy - heroH / 2f),
                                size = Size(heroW, heroH),
                                cornerRadius = CornerRadius(5.5.dp.toPx())
                            )
                            drawRoundRect(
                                color = m3Preview.onPrimary,
                                topLeft = Offset(cx - 2.7.dp.toPx(), cy - 2.7.dp.toPx()),
                                size = Size(5.4.dp.toPx(), 5.4.dp.toPx()),
                                cornerRadius = CornerRadius(1.5.dp.toPx())
                            )
                            drawPath(nextPath, color = soloFill)
                            // Solo borderless circle + active tinted squircle
                            drawCircle(
                                color = soloFill,
                                radius = 6.2.dp.toPx(),
                                center = Offset(meterX - 8.5.dp.toPx(), cy)
                            )
                            drawRoundRect(
                                color = m3Preview.primaryContainer,
                                topLeft = Offset(meterX + 1.5.dp.toPx(), cy - 6.2.dp.toPx()),
                                size = Size(12.4.dp.toPx(), 12.4.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            drawCircle(
                                color = m3Preview.onPrimaryContainer,
                                radius = 2.dp.toPx(),
                                center = Offset(meterX + 7.7.dp.toPx(), cy)
                            )
                        }
                        PlayerControlsTheme.ENDE -> {
                            val endeCapsule = Color(0xFF171C28).copy(alpha = 0.72f)
                            val endeGold = Color(0xFFDDB668)
                            val endeFrost = Color(0xFF8EC5E2)
                            val endeCream = Color(0xFFEFECE4)
                            val endeRuby = Color(0xFFD45B66)
                            drawRoundRect(
                                color = endeCapsule,
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx())
                            )
                            drawRoundRect(
                                color = endeGold.copy(alpha = 0.42f),
                                topLeft = Offset(cx - 34.dp.toPx(), cy - 12.dp.toPx()),
                                size = Size(68.dp.toPx(), 24.dp.toPx()),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawCircle(endeGold.copy(alpha = 0.22f), radius = 11.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(endeCream, radius = 7.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(endeFrost.copy(alpha = 0.90f), radius = 4.2.dp.toPx(), center = Offset(cx - 19.dp.toPx(), cy))
                            drawCircle(endeCream.copy(alpha = 0.78f), radius = 4.2.dp.toPx(), center = Offset(cx + 19.dp.toPx(), cy))
                            drawCircle(endeRuby, radius = 2.dp.toPx(), center = Offset(meterX, cy - 8.5.dp.toPx()))
                            drawRoundRect(
                                color = endeCapsule,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy - 4.dp.toPx()),
                                size = Size(6.dp.toPx(), 15.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            drawRoundRect(
                                color = endeGold,
                                topLeft = Offset(meterX - 3.dp.toPx(), cy + 2.dp.toPx()),
                                size = Size(6.dp.toPx(), 9.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = style.localizedLabel(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun PlayerSliderThemePreviewCard(
    style: PlayerSliderTheme,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
    // Dark/AMOLED uses cinemaSafeAccent on #0A0A0D; Light Mode uses frosted light preview + crisp dark/accent foreground
    val lightPreviewBg = lerp(Color(0xFFE6EAF2), onyxTheme.appThemePalette.themeAmbientTint, 0.25f)
    val lightPreviewFg = if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
        Color(0xFF14171F)
    } else {
        onyxTheme.accentColor
    }
    val previewAccent = if (isLight) lightPreviewFg else onyxTheme.cinemaSafeAccent
    val thumbColor = if (isLight) lightPreviewFg else Color.White
    val endDotColor = if (isLight) Color(0xFF8D96A8) else Color.White.copy(alpha = 0.5f)
    val ringCutoutColor = if (isLight) lightPreviewBg else Color(0xFF0A0A0D)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (onyxTheme.isMaterialExpressive) 18.dp else 14.dp))
            .background(
                when {
                    onyxTheme.isMaterialExpressive && selected -> onyxTheme.m3SecondaryContainer
                    onyxTheme.isMaterialExpressive -> m3eSettingsUnselectedChipBg(onyxTheme)
                    selected -> OnyxActivePill
                    else -> onyxTheme.glassElevatedColor
                }
            )
            .then(
                if (onyxTheme.isMaterialExpressive) Modifier
                else Modifier.border(
                    width = if (selected) 1.4.dp else 0.8.dp,
                    color = if (selected) accentColor else onyxTheme.glassBorderColor,
                    shape = RoundedCornerShape(14.dp)
                )
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isLight) lightPreviewBg else Color(0xFF0A0A0D))
                .border(
                    width = if (isLight) 1.dp else 0.6.dp,
                    color = if (isLight) Color(0x1C111318) else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 10.dp)
        ) {
            val m3SliderPreview = remember(previewAccent, onyxTheme.m3Primary) {
                com.example.ui.player.resolveM3eCinemaTokens(previewAccent, onyxTheme.m3Primary)
            }
            val m3WavePreviewPath = remember { Path() }
            val m3WavePreviewScratch = remember { FloatArray(8) }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                val centerY = size.height / 2f
                val thumbX = size.width * 0.58f
                val unplayedColor = if (isLight) Color(0xFFC2C9D6) else Color.White.copy(alpha = 0.24f)

                when (style) {
                    PlayerSliderTheme.DEFAULT -> {
                        val trackH = 5.dp.toPx()
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(size.width, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = previewAccent,
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = endDotColor,
                            radius = 1.8.dp.toPx(),
                            center = Offset(size.width - 2.dp.toPx(), centerY)
                        )
                        val tw = 4.dp.toPx()
                        val th = 15.dp.toPx()
                        drawRoundRect(
                            color = thumbColor,
                            topLeft = Offset(thumbX - tw / 2f, centerY - th / 2f),
                            size = Size(tw, th),
                            cornerRadius = CornerRadius(tw / 2f)
                        )
                    }

                    PlayerSliderTheme.WAVY -> {
                        val amp = 3.dp.toPx()
                        val waveLen = 20.dp.toPx()
                        val path = Path().apply {
                            moveTo(0f, centerY)
                            var x = 0f
                            while (x <= thumbX) {
                                val y = centerY + amp * sin((2f * PI.toFloat() * x) / waveLen)
                                lineTo(x, y)
                                x += 2f
                            }
                        }
                        drawPath(
                            path = path,
                            color = previewAccent,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(size.width, centerY),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = thumbColor,
                            radius = 5.5.dp.toPx(),
                            center = Offset(thumbX, centerY)
                        )
                    }

                    PlayerSliderTheme.SLIM -> {
                        val trackH = 6.5.dp.toPx()
                        drawLine(
                            color = unplayedColor,
                            start = Offset(0f, centerY),
                            end = Offset(size.width, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = previewAccent,
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                    }

                    PlayerSliderTheme.SQUIGGLY -> {
                        val amp = 3.6.dp.toPx()
                        val waveLen = 12.dp.toPx()
                        val path = Path().apply {
                            moveTo(0f, centerY)
                            var x = 0f
                            while (x <= thumbX) {
                                val y = centerY + amp * sin((2f * PI.toFloat() * x) / waveLen)
                                lineTo(x, y)
                                x += 1.5f
                            }
                        }
                        drawPath(
                            path = path,
                            color = previewAccent,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(size.width, centerY),
                            strokeWidth = 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val tw = 3.5.dp.toPx()
                        val th = 15.dp.toPx()
                        drawRoundRect(
                            color = thumbColor,
                            topLeft = Offset(thumbX - tw / 2f, centerY - th / 2f),
                            size = Size(tw, th),
                            cornerRadius = CornerRadius(tw / 2f)
                        )
                    }

                    PlayerSliderTheme.PRECISION_RING -> {
                        val ringRadius = 5.5.dp.toPx()
                        drawLine(
                            color = previewAccent,
                            start = Offset(0f, centerY),
                            end = Offset((thumbX - ringRadius).coerceAtLeast(0f), centerY),
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = unplayedColor,
                            start = Offset((thumbX + ringRadius).coerceAtMost(size.width), centerY),
                            end = Offset(size.width, centerY),
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = ringCutoutColor,
                            radius = ringRadius,
                            center = Offset(thumbX, centerY)
                        )
                        drawCircle(
                            color = thumbColor,
                            radius = ringRadius,
                            center = Offset(thumbX, centerY),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }

                    PlayerSliderTheme.SEGMENTED -> {
                        val segW = 12.dp.toPx()
                        val gap = 2.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            val endX = (x + segW).coerceAtMost(size.width)
                            val segColor = if (endX <= thumbX) previewAccent else unplayedColor
                            drawLine(
                                color = segColor,
                                start = Offset(x, centerY),
                                end = Offset(endX, centerY),
                                strokeWidth = 4.5.dp.toPx(),
                                cap = StrokeCap.Butt
                            )
                            x += segW + gap
                        }
                        val sq = 10.dp.toPx()
                        drawRoundRect(
                            color = thumbColor,
                            topLeft = Offset(thumbX - sq / 2f, centerY - sq / 2f),
                            size = Size(sq, sq),
                            cornerRadius = CornerRadius(3.dp.toPx())
                        )
                    }

                    PlayerSliderTheme.LASER_FILAMENT -> {
                        drawLine(
                            color = previewAccent.copy(alpha = 0.24f),
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = 7.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(size.width, centerY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = previewAccent,
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val gw = 13.dp.toPx()
                        val gh = 5.dp.toPx()
                        drawRoundRect(
                            color = thumbColor,
                            topLeft = Offset(thumbX - gw / 2f, centerY - gh / 2f),
                            size = Size(gw, gh),
                            cornerRadius = CornerRadius(gh / 2f)
                        )
                    }

                    PlayerSliderTheme.LIQUID_CAPSULE -> {
                        val barH = 9.dp.toPx()
                        val topY = centerY - barH / 2f
                        val r = CornerRadius(barH / 2f, barH / 2f)
                        val fillW = thumbX.coerceAtLeast(barH)
                        // Recessed smoked frosted-glass track + top inner shadow
                        drawRoundRect(
                            color = if (isLight) Color(0x281B2433) else Color.Black.copy(alpha = 0.36f),
                            topLeft = Offset(0f, topY),
                            size = Size(size.width, barH),
                            cornerRadius = r
                        )
                        drawRoundRect(
                            color = if (isLight) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(0f, topY),
                            size = Size(size.width, barH),
                            cornerRadius = r
                        )
                        // Soft luminous outer bloom halo on active segment (dark mode)
                        if (!isLight) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.12f),
                                topLeft = Offset(-2.dp.toPx(), topY - 3.dp.toPx()),
                                size = Size(fillW + 4.dp.toPx(), barH + 6.dp.toPx()),
                                cornerRadius = CornerRadius((barH + 6.dp.toPx()) / 2f)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(-1.dp.toPx(), topY - 1.4.dp.toPx()),
                                size = Size(fillW + 2.dp.toPx(), barH + 2.8.dp.toPx()),
                                cornerRadius = CornerRadius((barH + 2.8.dp.toPx()) / 2f)
                            )
                        }
                        // Dimensional liquid-glass active fill
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0.00f to if (isLight) lightPreviewFg.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.95f),
                                0.48f to if (isLight) lightPreviewFg else Color(0xFFF2F6FF).copy(alpha = 0.84f),
                                1.00f to if (isLight) lightPreviewFg.copy(alpha = 0.78f) else Color(0xFFD8E5F8).copy(alpha = 0.70f),
                                startY = topY,
                                endY = topY + barH
                            ),
                            topLeft = Offset(0f, topY),
                            size = Size(fillW, barH),
                            cornerRadius = r
                        )
                        // Top specular liquid reflection streak
                        drawRoundRect(
                            color = Color.White.copy(alpha = if (isLight) 0.44f else 0.90f),
                            topLeft = Offset(barH * 0.30f, topY + 1.15.dp.toPx()),
                            size = Size((fillW - barH * 0.6f).coerceAtLeast(0f), 1.4.dp.toPx()),
                            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        )
                        // Soft leading-edge specular flare
                        if (!isLight) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to Color.White.copy(alpha = 0.68f),
                                    0.55f to Color.White.copy(alpha = 0.20f),
                                    1.00f to Color.Transparent,
                                    center = Offset(fillW, centerY),
                                    radius = barH * 0.95f
                                ),
                                radius = barH * 0.95f,
                                center = Offset(fillW, centerY)
                            )
                        }
                        // Crisp 0.85.dp specular outer glass rim
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                0.00f to Color.White.copy(alpha = if (isLight) 0.80f else 0.42f),
                                0.50f to (if (isLight) Color(0xFF1B2433) else Color.White).copy(alpha = 0.20f),
                                1.00f to (if (isLight) Color(0xFF1B2433) else Color.White).copy(alpha = 0.28f),
                                startY = topY,
                                endY = topY + barH
                            ),
                            topLeft = Offset(0f, topY),
                            size = Size(size.width, barH),
                            cornerRadius = r,
                            style = Stroke(width = 0.85.dp.toPx())
                        )
                    }

                    PlayerSliderTheme.MATERIAL_EXPRESSIVE -> {
                        val trackH = 3.6.dp.toPx()
                        val gapPx = 5.5.dp.toPx()
                        val handleW = 4.dp.toPx()
                        val handleH = 16.dp.toPx()
                        val waveEnd = (thumbX - gapPx).coerceAtLeast(0f)
                        val waveColor = m3SliderPreview.primary
                        if (waveEnd > 1f) {
                            val amp = 2.6.dp.toPx()
                            val waveLen = 19.dp.toPx()
                            val hasSegment = com.example.ui.player.buildM3eCubicWavePath(
                                path = m3WavePreviewPath,
                                scratch = m3WavePreviewScratch,
                                startX = 0f,
                                endX = waveEnd,
                                centerY = centerY,
                                wavelengthPx = waveLen,
                                amplitudePx = amp,
                                phaseCycles = 0.25f
                            )
                            if (hasSegment) {
                                drawPath(
                                    path = m3WavePreviewPath,
                                    color = waveColor,
                                    style = Stroke(
                                        width = trackH,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                        val rightStart = (thumbX + gapPx).coerceAtMost(size.width)
                        if (rightStart < size.width) {
                            drawLine(
                                color = unplayedColor,
                                start = Offset(rightStart, centerY),
                                end = Offset(size.width, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = if (isLight) Color(0xFF7B8599) else Color.White.copy(alpha = 0.55f),
                                radius = trackH * 0.52f,
                                center = Offset(size.width - trackH * 0.5f, centerY)
                            )
                        }
                        drawRoundRect(
                            color = waveColor,
                            topLeft = Offset(thumbX - handleW / 2f, centerY - handleH / 2f),
                            size = Size(handleW, handleH),
                            cornerRadius = CornerRadius(handleW / 2f, handleW / 2f)
                        )
                    }

                    PlayerSliderTheme.ERA -> {
                        drawEraSliderThumbAndTrack(
                            progress = 0.58f,
                            bufferedFraction = 0.78f,
                            isDragging = false,
                            isLight = isLight,
                            trackHeightPx = 3.6.dp.toPx(),
                            thumbCenterY = centerY,
                            startX = 0f,
                            endX = size.width
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = style.localizedLabel(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// ============================================================================
// A. SETTINGS -> LIST
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListSettingsSubScreen(
    settings: NocturneGlobalSettings,
    showHiddenFolders: Boolean = settings.showHiddenFolders,
    discoveredFoldersCount: Int,
    hiddenFoldersCount: Int,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onToggleShowHiddenFolders: (Boolean) -> Unit,
    onOpenFolderWhitelist: () -> Unit,
    onOpenFileExtensions: () -> Unit
) {
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val targetIndex = when (highlightedSettingId) {
            "list_last_media", "list_scroll_last", "list_select_thumbnail", "list_floating_resume", "list_smart_context_resume", "list_subtitle_tag" -> 0
            "list_new_period" -> 1
            "list_scan_folders", "list_scan_extensions", "list_show_hidden_folders" -> 2
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSegmentedRowsSection(
                title = stringResource(R.string.list_header_media_multiselect),
                rows = listOf(
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.list_last_media_title),
                            subtitle = stringResource(R.string.list_last_media_desc),
                            checked = settings.highlightLastMediaInFolder,
                            accentColor = accentColor,
                            isHighlighted = highlightedSettingId == "list_last_media",
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(highlightLastMediaInFolder = checked) }
                            },
                            testTag = "setting_highlight_last_media"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.list_scroll_last_title),
                            subtitle = stringResource(R.string.list_scroll_last_desc),
                            checked = settings.scrollToLastMedia,
                            accentColor = accentColor,
                            isHighlighted = highlightedSettingId == "list_scroll_last",
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(scrollToLastMedia = checked) }
                            },
                            testTag = "setting_scroll_to_last_media"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.list_select_thumb_title),
                            subtitle = stringResource(R.string.list_select_thumb_desc),
                            checked = settings.selectThumbnailToMultiSelect,
                            accentColor = accentColor,
                            isHighlighted = highlightedSettingId == "list_select_thumbnail",
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(selectThumbnailToMultiSelect = checked) }
                            },
                            testTag = "setting_select_thumbnail"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.list_floating_resume_title),
                            subtitle = stringResource(R.string.list_floating_resume_desc),
                            checked = settings.showFloatingResumeMiniBar,
                            accentColor = accentColor,
                            isHighlighted = highlightedSettingId == "list_floating_resume",
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(showFloatingResumeMiniBar = checked) }
                            },
                            testTag = "setting_floating_resume_minibar"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.list_smart_resume_title),
                            subtitle = stringResource(R.string.list_smart_resume_desc),
                            checked = settings.smartContextResume,
                            accentColor = accentColor,
                            isHighlighted = highlightedSettingId == "list_smart_context_resume",
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(smartContextResume = checked) }
                            },
                            testTag = "setting_smart_context_resume"
                        )
                    },
                    {
                        SettingsCheckboxRow(
                            title = stringResource(R.string.list_subtitle_tag_title),
                            subtitle = stringResource(R.string.list_subtitle_tag_desc),
                            checked = settings.showSubtitleTag,
                            accentColor = accentColor,
                            isHighlighted = highlightedSettingId == "list_subtitle_tag",
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(showSubtitleTag = checked) }
                            },
                            testTag = "setting_show_subtitle_tag"
                        )
                    }
                ),
                useDividersInClassic = false
            )
        }

        item {
            val onyxTheme = LocalOnyxThemeState.current
            val isLight = onyxTheme.isLightTheme
            val lightSelectedBg = if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) Color(0xFF14171F) else accentColor
            SettingsSectionCard(
                title = stringResource(R.string.list_header_new_period),
                isHighlighted = highlightedSettingId == "list_new_period"
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NewTagPeriod.entries.chunked(3).forEach { rowPeriods ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowPeriods.forEach { period ->
                                val selected = settings.newTagPeriod == period
                                val isM3e = onyxTheme.isMaterialExpressive
                                val chipShape = if (isM3e) RoundedCornerShape(if (selected) 20.dp else 14.dp) else CircleShape
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(chipShape)
                                        .background(
                                            when {
                                                isM3e && selected -> onyxTheme.m3SecondaryContainer
                                                isM3e -> m3eSettingsUnselectedChipBg(onyxTheme)
                                                isLight -> if (selected) lightSelectedBg else Color(0xFFEBF0F7)
                                                else -> if (selected) accentColor.copy(alpha = 0.25f) else NocturneCardElevated
                                            }
                                        )
                                        .then(
                                            if (isM3e) Modifier
                                            else Modifier.border(
                                                1.dp,
                                                if (isLight) {
                                                    if (selected) lightSelectedBg else Color(0x1A111318)
                                                } else {
                                                    if (selected) accentColor else NocturneBorder
                                                },
                                                CircleShape
                                            )
                                        )
                                        .clickable { onUpdate { it.copy(newTagPeriod = period) } }
                                        .padding(horizontal = 8.dp, vertical = 9.dp)
                                        .testTag("setting_new_period_${period.name.lowercase(java.util.Locale.ROOT)}")
                                ) {
                                    Text(
                                        text = period.localizedLabel(),
                                        fontFamily = if (isM3e) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = when {
                                            isM3e && selected -> onyxTheme.m3OnSecondaryContainer
                                            isM3e -> onyxTheme.m3OnSurfaceVariant
                                            isLight -> if (selected) contrastContentColor(lightSelectedBg) else Color(0xFF14171F)
                                            else -> if (selected) accentColor else TextSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.list_header_scanner_folders)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "list_scan_folders",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenFolderWhitelist() }
                        .padding(14.dp)
                        .testTag("setting_scan_folders_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.view_mode_folders),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_folders_discovered_hidden_summary, discoveredFoldersCount, hiddenFoldersCount),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Default.Folder, contentDescription = null, tint = accentColor)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "list_scan_extensions",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenFileExtensions() }
                        .padding(14.dp)
                        .testTag("setting_scan_extensions_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_file_extensions_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_extensions_enabled_summary, settings.enabledFileExtensions.size),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }

                Spacer(modifier = Modifier.height(10.dp))

                SettingsCheckboxRow(
                    title = stringResource(R.string.sort_show_hidden_folders),
                    subtitle = stringResource(R.string.list_show_hidden_folders_desc),
                    checked = showHiddenFolders,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "list_show_hidden_folders",
                    onCheckedChange = onToggleShowHiddenFolders,
                    testTag = "setting_show_hidden_folders"
                )
            }
        }
    }
}

// ============================================================================
// B. SETTINGS -> PLAYER
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSettingsSubScreen(
    settings: NocturneGlobalSettings,
    gestureConfig: GestureCustomizationConfig,
    showBatteryAndClock: Boolean,
    doubleTapBackToExit: Boolean,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onToggleBatteryClock: (Boolean) -> Unit,
    onToggleDoubleTapBack: (Boolean) -> Unit,
    onUpdateGestureConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onOpenAspectRatiosDialog: () -> Unit,
    onOpenRememberStateDialog: () -> Unit,
    onOpenGestureSensitivity: () -> Unit,
    onOpenGesturesHub: () -> Unit,
    onOpenListSwipeGestures: () -> Unit
) {
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val targetIndex = when {
            highlightedSettingId == "player_orientation" ||
                highlightedSettingId == "player_cutout" ||
                highlightedSettingId == "player_hide_status_bar" -> 0
            highlightedSettingId in setOf(
                "player_lock_button",
                "player_edge_aligned_landscape_hud",
                "player_remember_brightness",
                "player_double_tap_back",
                "player_show_chapters",
                "player_gesture_bar_size",
                "player_gesture_sensitivity",
                "player_gestures_hub",
                "player_list_swipe_gestures",
                "player_hidden_folders"
            ) -> 1
            highlightedSettingId == "player_resume_mode" -> 2
            highlightedSettingId == "player_aspect_ratios" ||
                highlightedSettingId == "player_remember_state" ||
                highlightedSettingId?.startsWith("remember_state_") == true -> 3
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(
                title = stringResource(R.string.player_header_screen_orient),
                isHighlighted = highlightedSettingId == "player_orientation" || highlightedSettingId == "player_cutout"
            ) {
                Text(
                    text = stringResource(R.string.search_item_player_orientation_title),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                DefaultOrientationOption.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(defaultOrientation = option) } }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.defaultOrientation == option,
                            onClick = { onUpdate { it.copy(defaultOrientation = option) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Text(text = option.localizedLabel(), fontSize = 13.sp, color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.search_item_player_cutout_title),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                val onyxTheme = LocalOnyxThemeState.current
                val isLight = onyxTheme.isLightTheme
                val lightSelectedBg = if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) Color(0xFF14171F) else accentColor
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CutoutMode.entries.forEach { mode ->
                        val selected = settings.cutoutMode == mode
                        val isM3e = onyxTheme.isMaterialExpressive
                        val chipShape = if (isM3e) RoundedCornerShape(if (selected) 20.dp else 14.dp) else CircleShape
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(chipShape)
                                .background(
                                    when {
                                        isM3e && selected -> onyxTheme.m3SecondaryContainer
                                        isM3e -> m3eSettingsUnselectedChipBg(onyxTheme)
                                        isLight -> if (selected) lightSelectedBg else Color(0xFFEBF0F7)
                                        else -> if (selected) accentColor.copy(alpha = 0.25f) else NocturneCardElevated
                                    }
                                )
                                .then(
                                    if (isM3e) Modifier
                                    else Modifier.border(
                                        1.dp,
                                        if (isLight) {
                                            if (selected) lightSelectedBg else Color(0x1A111318)
                                        } else {
                                            if (selected) accentColor else NocturneBorder
                                        },
                                        CircleShape
                                    )
                                )
                                .clickable { onUpdate { it.copy(cutoutMode = mode) } }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = mode.localizedLabel(),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isM3e && selected -> onyxTheme.m3OnSecondaryContainer
                                    isM3e -> onyxTheme.m3OnSurfaceVariant
                                    isLight -> if (selected) contrastContentColor(lightSelectedBg) else Color(0xFF14171F)
                                    else -> if (selected) accentColor else TextSecondary
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                SettingsCheckboxRow(
                    title = stringResource(R.string.player_hide_status_bar_title),
                    subtitle = stringResource(R.string.player_hide_status_bar_desc),
                    checked = settings.hideStatusBarInPlayerControls,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_hide_status_bar",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(hideStatusBarInPlayerControls = checked) }
                    },
                    testTag = "setting_hide_status_bar_in_player"
                )
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.player_header_hud_gestures)) {
                SettingsCheckboxRow(
                    title = stringResource(R.string.player_show_lock_btn_title),
                    subtitle = stringResource(R.string.player_show_lock_btn_desc),
                    checked = settings.showScreenLockButton,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_lock_button",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(showScreenLockButton = checked) }
                    },
                    testTag = "setting_show_lock_button"
                )
                SettingsCheckboxRow(
                    title = stringResource(R.string.player_edge_hud_title),
                    subtitle = stringResource(R.string.player_edge_hud_desc),
                    checked = settings.edgeAlignedLandscapeHud,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_edge_aligned_landscape_hud",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(edgeAlignedLandscapeHud = checked) }
                    },
                    testTag = "setting_edge_aligned_landscape_hud"
                )
                SettingsCheckboxRow(
                    title = stringResource(R.string.player_double_tap_back_title),
                    subtitle = stringResource(R.string.player_double_tap_back_desc),
                    checked = doubleTapBackToExit,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_double_tap_back",
                    onCheckedChange = onToggleDoubleTapBack,
                    testTag = "setting_double_tap_back"
                )
                SettingsCheckboxRow(
                    title = stringResource(R.string.player_show_chapters_title),
                    subtitle = stringResource(R.string.player_show_chapters_desc),
                    checked = settings.showChaptersOnPlayer,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_show_chapters",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(showChaptersOnPlayer = checked) }
                    },
                    testTag = "setting_show_chapters_on_player"
                )

                Spacer(modifier = Modifier.height(10.dp))

                val barSizeOnyxTheme = LocalOnyxThemeState.current
                val barSizeIsLight = barSizeOnyxTheme.isLightTheme
                val barSizeSelectedBg = if (barSizeIsLight && barSizeOnyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
                    Color(0xFF14171F)
                } else {
                    accentColor
                }
                val barSizeSelectedFg = contrastContentColor(barSizeSelectedBg)
                val barSizeContainerBg = if (barSizeIsLight) Color(0xFFEBF0F7) else NocturneCardElevated
                val barSizeContainerBorder = if (barSizeIsLight) Color(0x1A111318) else NocturneBorder

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "player_gesture_bar_size",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(vertical = 4.dp)
                        .testTag("setting_gesture_bar_size")
                ) {
                    Text(
                        text = stringResource(R.string.player_gesture_bar_size_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.player_gesture_bar_size_desc),
                        fontSize = 11.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                    )
                    val isM3eBarSize = barSizeOnyxTheme.isMaterialExpressive
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(if (isM3eBarSize) 20.dp else 12.dp))
                            .background(if (isM3eBarSize) m3eSettingsUnselectedChipBg(barSizeOnyxTheme) else barSizeContainerBg)
                            .then(
                                if (isM3eBarSize) Modifier
                                else Modifier.border(1.dp, barSizeContainerBorder, RoundedCornerShape(12.dp))
                            )
                            .padding(4.dp)
                    ) {
                        GestureBarSize.entries.forEach { sizeOption ->
                            val selected = gestureConfig.gestureBarSize == sizeOption
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(if (isM3eBarSize) 16.dp else 9.dp))
                                    .background(
                                        when {
                                            isM3eBarSize && selected -> barSizeOnyxTheme.m3SecondaryContainer
                                            selected -> barSizeSelectedBg
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        onUpdateGestureConfig { it.copy(gestureBarSize = sizeOption) }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                    .testTag("setting_gesture_bar_size_${sizeOption.name.lowercase(java.util.Locale.ROOT)}")
                            ) {
                                OnyxAutoSizeText(
                                    text = sizeOption.localizedLabel(),
                                    maxFontSize = 12.sp,
                                    minFontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isM3eBarSize && selected -> barSizeOnyxTheme.m3OnSecondaryContainer
                                        isM3eBarSize -> barSizeOnyxTheme.m3OnSurfaceVariant
                                        selected -> barSizeSelectedFg
                                        else -> TextSecondary
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                PlayerNavigationHubTile(
                    title = stringResource(R.string.settings_cat_gesture_sens_title),
                    subtitle = stringResource(R.string.player_gesture_sens_short_sub),
                    icon = Icons.Rounded.Tune,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_gesture_sensitivity",
                    testTag = "setting_open_gesture_sensitivity_button",
                    onClick = onOpenGestureSensitivity
                )

                Spacer(modifier = Modifier.height(10.dp))

                PlayerNavigationHubTile(
                    title = stringResource(R.string.gesture_hub_title),
                    subtitle = stringResource(R.string.player_gestures_hub_short_sub),
                    icon = Icons.Rounded.TouchApp,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_gestures_hub",
                    testTag = "setting_open_gestures_hub_button",
                    onClick = onOpenGesturesHub
                )

                Spacer(modifier = Modifier.height(10.dp))

                val listSwipeSubtitle = if (!settings.listSwipeGesturesEnabled) {
                    "Off"
                } else {
                    stringResource(R.string.settings_swipe_summary_format, settings.videoSwipeRightAction.localizedShortLabel(), settings.videoSwipeLeftAction.localizedShortLabel(), settings.folderSwipeRightAction.localizedShortLabel(), settings.folderSwipeLeftAction.localizedShortLabel())
                }
                PlayerNavigationHubTile(
                    title = stringResource(R.string.player_list_swipe_title),
                    subtitle = listSwipeSubtitle,
                    icon = Icons.Default.SwapHoriz,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "player_list_swipe_gestures" ||
                        highlightedSettingId == "player_hidden_folders",
                    testTag = "setting_open_list_swipe_gestures_button",
                    onClick = onOpenListSwipeGestures
                )
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.player_header_resume_mode),
                isHighlighted = highlightedSettingId == "player_resume_mode"
            ) {
                ResumeMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdate { it.copy(resumeMode = mode) } }
                            .padding(vertical = 6.dp)
                            .testTag("setting_resume_mode_${mode.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        RadioButton(
                            selected = settings.resumeMode == mode,
                            onClick = { onUpdate { it.copy(resumeMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Column {
                            Text(
                                text = mode.localizedLabel(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = mode.localizedDescription(),
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            val summaryRatioOrder = listOf(
                AspectRatioMode.FIT to "Fit (Default)",
                AspectRatioMode.STRETCH to "Fill / Stretch",
                AspectRatioMode.FILL_CROP to "Zoom",
                AspectRatioMode.RATIO_16_9 to "16:9",
                AspectRatioMode.RATIO_4_3 to "4:3",
                AspectRatioMode.RATIO_21_9 to "21:9",
                AspectRatioMode.RATIO_18_9 to "18:9",
                AspectRatioMode.RATIO_1_1 to "1:1",
                AspectRatioMode.ORIGINAL_100 to "100%"
            )
            val enabledSummaryText = summaryRatioOrder
                .filter { (mode, _) ->
                    mode.label in settings.enabledAspectRatios || mode.name in settings.enabledAspectRatios
                }
                .joinToString(", ") { it.second }
                .ifBlank { "Fit (Default)" }

            SettingsSectionCard(title = stringResource(R.string.player_header_aspect_state)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "player_aspect_ratios",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenAspectRatiosDialog() }
                        .padding(14.dp)
                        .testTag("setting_player_aspect_ratios_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_aspect_ratios_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = enabledSummaryText,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "player_remember_state" ||
                                highlightedSettingId?.startsWith("remember_state_") == true,
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenRememberStateDialog() }
                        .padding(14.dp)
                        .testTag("setting_player_remember_state_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_remember_state_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.player_remember_state_subtitle),
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }
    }
}

// ============================================================================
// B2. SETTINGS -> BACKGROUND & PiP
// ============================================================================
@Composable
private fun BackgroundPipSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onResetPopupBounds: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val onyxTheme = LocalOnyxThemeState.current
    val isSystemPipSupported = remember(context) {
        com.example.player.OnyxSystemPipController.isSystemPipSupported(context)
    }
    var hasOverlayPermission by remember {
        mutableStateOf(com.example.player.OnyxFloatingPopupManager.canDrawOverlays(context))
    }
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val targetIndex = when (highlightedSettingId) {
            "pip_auto_switch" -> 0
            "pip_engine", "pip_overlay_permission" -> 1
            "pip_smooth_switch", "pip_pause_dismiss", "pip_remember_bounds", "pip_reset_bounds" -> 2
            "pip_privacy_vault" -> 3
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    // Live refresh overlay permission status when returning from Android System Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = com.example.player.OnyxFloatingPopupManager.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("background_pip_settings_screen")
    ) {
        item {
            SettingsSectionCard(
                title = stringResource(R.string.pip_header_auto_switch),
                isHighlighted = highlightedSettingId == "pip_auto_switch"
            ) {
                com.example.model.BackgroundPipBehavior.entries.forEach { behavior ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdate { it.copy(backgroundPipBehavior = behavior) } }
                            .padding(vertical = 6.dp)
                            .testTag("setting_bg_pip_behavior_${behavior.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        RadioButton(
                            selected = settings.backgroundPipBehavior == behavior,
                            onClick = { onUpdate { it.copy(backgroundPipBehavior = behavior) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = behavior.localizedLabel(),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = behavior.localizedDescription(),
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.pip_header_engine),
                isHighlighted = highlightedSettingId == "pip_engine" || highlightedSettingId == "pip_overlay_permission"
            ) {
                com.example.model.PipWindowMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdate { it.copy(pipWindowMode = mode) } }
                            .padding(vertical = 6.dp)
                            .testTag("setting_pip_window_mode_${mode.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        RadioButton(
                            selected = settings.pipWindowMode == mode,
                            onClick = { onUpdate { it.copy(pipWindowMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = mode.localizedLabel(),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TextPrimary
                                )
                                if (mode == com.example.model.PipWindowMode.SYSTEM_PIP && !isSystemPipSupported) {
                                    Text(
                                        text = stringResource(R.string.label_unavailable),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NocturneAmber
                                    )
                                }
                            }
                            Text(
                                text = mode.localizedDescription(),
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Live Overlay Permission Banner for Custom Resizable Popup (SYSTEM_ALERT_WINDOW)
                val showOverlayPermissionBanner =
                    settings.pipWindowMode == com.example.model.PipWindowMode.CUSTOM_RESIZABLE_POPUP &&
                        !hasOverlayPermission
                AnimatedVisibility(
                    visible = showOverlayPermissionBanner,
                    enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                    exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val statusTint = if (hasOverlayPermission) Color(0xFF4ADE80) else NocturneAmber
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(NocturneCardElevated)
                                .border(
                                    width = 1.dp,
                                    color = statusTint.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    com.example.player.OnyxFloatingPopupManager.openOverlayPermissionSettings(context)
                                }
                                .padding(12.dp)
                                .testTag("setting_overlay_permission_card")
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = if (hasOverlayPermission) {
                                        "Display Over Other Apps: Granted"
                                    } else {
                                        "Display Over Other Apps: Required for Custom Popup"
                                    },
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = statusTint
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (hasOverlayPermission) {
                                        "Custom Resizable Popup can float freely over Home & other apps."
                                    } else {
                                        "Tap to grant overlay access. Auto-PiP falls back to System PiP until granted."
                                    },
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = if (hasOverlayPermission) "Manage" else "Grant",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (hasOverlayPermission) TextPrimary else Color.Black,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (hasOverlayPermission) onyxTheme.glassSurfaceColor else statusTint)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.pip_header_smooth_controls)
            ) {
                SettingsCheckboxRow(
                    title = stringResource(R.string.pip_smooth_fade_title),
                    subtitle = stringResource(R.string.pip_smooth_fade_desc),
                    checked = settings.smoothSwitchAudioFade,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "pip_smooth_switch",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(smoothSwitchAudioFade = checked) }
                    },
                    testTag = "setting_smooth_switch_audio_fade"
                )

                SettingsCheckboxRow(
                    title = stringResource(R.string.pip_pause_dismiss_title),
                    subtitle = stringResource(R.string.pip_pause_dismiss_desc),
                    checked = settings.pipAutoPauseWhenDismissed,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "pip_pause_dismiss",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(pipAutoPauseWhenDismissed = checked) }
                    },
                    testTag = "setting_pip_pause_on_dismiss"
                )

                SettingsCheckboxRow(
                    title = stringResource(R.string.pip_remember_bounds_title),
                    subtitle = stringResource(R.string.pip_remember_bounds_desc),
                    checked = settings.popupRememberSizeAndPosition,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "pip_remember_bounds",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(popupRememberSizeAndPosition = checked) }
                    },
                    testTag = "setting_popup_remember_bounds"
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "pip_reset_bounds",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onResetPopupBounds() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("setting_reset_popup_bounds_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pip_reset_bounds_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.pip_reset_bounds_desc),
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = stringResource(R.string.pip_reset_bounds_btn),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.pip_header_privacy),
                isHighlighted = highlightedSettingId == "pip_privacy_vault"
            ) {
                Text(
                    text = stringResource(R.string.pip_privacy_body),
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

// ============================================================================
// C. SETTINGS -> DECODER
// ============================================================================
@Composable
private fun DecoderSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = stringResource(R.string.decoder_header_pipeline)) {
                SettingsCheckboxRow(
                    title = stringResource(R.string.decoder_hw_plus_local_title),
                    subtitle = stringResource(R.string.decoder_hw_plus_local_desc),
                    checked = settings.hwPlusLocalDefault,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(hwPlusLocalDefault = checked) }
                    },
                    testTag = "setting_hw_plus_local"
                )
                SettingsCheckboxRow(
                    title = stringResource(R.string.decoder_hw_plus_net_title),
                    subtitle = stringResource(R.string.decoder_hw_plus_net_desc),
                    checked = settings.hwPlusNetworkDefault,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(hwPlusNetworkDefault = checked) }
                    },
                    testTag = "setting_hw_plus_network"
                )
                SettingsCheckboxRow(
                    title = stringResource(R.string.decoder_correct_aspect_title),
                    subtitle = stringResource(R.string.decoder_correct_aspect_desc),
                    checked = settings.correctAspectRatio,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(correctAspectRatio = checked) }
                    },
                    testTag = "setting_correct_aspect_ratio"
                )
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.decoder_header_calibrate)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.decoder_av_calibration_title),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "%+.2fs", settings.calibratePlaybackPositionSec),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = NocturneCyan
                    )
                }
                Slider(
                    value = settings.calibratePlaybackPositionSec,
                    onValueChange = { sec ->
                        val rounded = (sec * 20f).roundToInt() / 20f
                        onUpdate { it.copy(calibratePlaybackPositionSec = rounded) }
                    },
                    valueRange = -0.50f..0.50f,
                    colors = SliderDefaults.colors(
                        thumbColor = NocturneCyan,
                        activeTrackColor = accentColor
                    )
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("-0.50s", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextMuted)
                    Text(
                        text = stringResource(R.string.decoder_reset_zero),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = accentColor,
                        modifier = Modifier.clickable {
                            onUpdate { it.copy(calibratePlaybackPositionSec = 0f) }
                        }
                    )
                    Text("+0.50s", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextMuted)
                }
            }
        }
    }
}

// ============================================================================
// D. SETTINGS -> AUDIO
// ============================================================================
@Composable
private fun AudioSettingsSubScreen(
    settings: NocturneGlobalSettings,
    volumeBoostEnabled: Boolean,
    swAudioPreferred: Boolean,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onToggleBoostLimit: (Boolean) -> Unit,
    onToggleSwAudioDefault: (Boolean) -> Unit,
    onOpenPreferredAudioLanguage: () -> Unit
) {
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val targetIndex = when (highlightedSettingId) {
            "audio_preferred_language" -> 0
            "audio_volume_boost" -> 1
            "audio_output_channels" -> 2
            "audio_focus_loss", "audio_headphone_disconnect" -> 3
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(
                title = stringResource(R.string.audio_header_preferred_lang),
                isHighlighted = highlightedSettingId == "audio_preferred_language"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .clickable { onOpenPreferredAudioLanguage() }
                        .padding(14.dp)
                        .testTag("setting_preferred_audio_language")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = stringResource(R.string.audio_preferred_lang_title),
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audio_preferred_lang_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = OnyxMediaLanguages.resolveAudioDisplayLabel(settings.preferredAudioLanguage),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = accentColor
                            )
                            Text(
                                text = stringResource(R.string.audio_preferred_lang_desc),
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.audio_header_boost_decoding)) {
                SettingsCheckboxRow(
                    title = stringResource(R.string.audio_volume_boost_limit_title),
                    subtitle = "",
                    checked = volumeBoostEnabled,
                    accentColor = NocturneAmber,
                    isHighlighted = highlightedSettingId == "audio_volume_boost",
                    onCheckedChange = onToggleBoostLimit,
                    testTag = "setting_volume_boost_limit"
                )
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.audio_header_output_channels),
                isHighlighted = highlightedSettingId == "audio_output_channels"
            ) {
                AudioOutputChannelMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(audioOutputChannelMode = mode) } }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.audioOutputChannelMode == mode,
                            onClick = { onUpdate { it.copy(audioOutputChannelMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Text(text = mode.localizedLabel(), fontSize = 14.sp, color = TextPrimary)
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.audio_header_focus_headphones)) {
                SettingsCheckboxRow(
                    title = stringResource(R.string.audio_focus_loss_title),
                    subtitle = stringResource(R.string.audio_focus_loss_desc),
                    checked = settings.pauseOnAudioFocusLoss,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "audio_focus_loss",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(pauseOnAudioFocusLoss = checked) }
                    },
                    testTag = "setting_pause_audio_focus"
                )
                SettingsCheckboxRow(
                    title = stringResource(R.string.audio_headphone_disc_title),
                    subtitle = stringResource(R.string.audio_headphone_disc_desc),
                    checked = settings.autoPauseOnHeadphoneDisconnect,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "audio_headphone_disconnect",
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(autoPauseOnHeadphoneDisconnect = checked) }
                    },
                    testTag = "setting_pause_headphone_disconnect"
                )
            }
        }
    }
}

// ============================================================================
// E. SETTINGS -> SUBTITLE
// ============================================================================
@Composable
private fun SubtitleSettingsSubScreen(
    settings: NocturneGlobalSettings,
    subtitleCustomization: com.example.model.SubtitleCustomization,
    accentColor: Color,
    prefs: com.example.data.NocturnePrefs,
    onlineSubtitleManager: com.example.player.OnlineSubtitleManager,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdateGlobal: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onUpdateSub: ((com.example.model.SubtitleCustomization) -> com.example.model.SubtitleCustomization) -> Unit,
    onOpenSubtitleFont: () -> Unit,
    onOpenPreferredSubtitleLanguage: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val swatches = remember {
        listOf(
            0xFFFFFFFFL to "Pure White",
            0xFFFFD60AL to "Cinema Yellow",
            0xFF00E5FFL to "Cyan",
            0xFF00E676L to "Soft Green"
        )
    }
    val listState = rememberLazyListState()
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val targetIndex = when (highlightedSettingId) {
            "sub_style_presets", "sub_font_family", "sub_font_size",
            "sub_text_color", "sub_bg_opacity", "sub_bottom_margin" -> 1
            "sub_preferred_language", "sub_native_ass", "sub_autoload_srt" -> 2
            "sub_opensubtitles" -> 3
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val sliderColors = SliderDefaults.colors(
        thumbColor = accentColor,
        activeTrackColor = accentColor,
        inactiveTrackColor = onyxTheme.primaryTextColor.copy(alpha = if (onyxTheme.isLightTheme) 0.16f else 0.22f),
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent
    )

    val activeFontSubtitle = if (subtitleCustomization.fontPreset == com.example.model.AppFontPreset.CUSTOM &&
        subtitleCustomization.customFontDisplayName.isNotBlank()
    ) {
        stringResource(R.string.settings_custom_named_format, subtitleCustomization.customFontDisplayName)
    } else {
        subtitleCustomization.fontPreset.localizedLabel()
    }

    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("subtitle_settings_sub_screen")
    ) {
        // 1. Atmospheric Mini Cinema Frame Live Preview Card
        item(key = "subtitle_unified_live_preview") {
            Column(modifier = Modifier.fillMaxWidth()) {
                OnyxMiniCinemaSubtitlePreview(
                    subtitleCustomization = subtitleCustomization,
                    badgeLabel = "${subtitleCustomization.style.localizedLabel()} • $activeFontSubtitle",
                    accentColor = accentColor,
                    testTag = "subtitle_unified_preview_card"
                )
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = if (subtitleCustomization.nativeAssStylingEnabled) {
                        "Applies to SRT & VTT • Disable Native ASS below to style ASS/SSA"
                    } else {
                        "Applies to SRT, VTT & ASS/SSA • Image-based PGS/VobSub cannot be restyled"
                    },
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // 2. Single Compact APPEARANCE Card
        item(key = "subtitle_appearance_card") {
            SettingsSectionCard(
                title = stringResource(R.string.sub_header_appearance),
                isHighlighted = highlightedSettingId in setOf(
                    "sub_style_presets",
                    "sub_font_family",
                    "sub_font_size",
                    "sub_text_color",
                    "sub_bg_opacity",
                    "sub_bottom_margin"
                )
            ) {
                // 2a. Subtitle Style Horizontal Strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.sub_style_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = subtitleCustomization.style.localizedLabel(),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitle_style_horizontal_strip")
                ) {
                    items(
                        items = OnyxSubtitleStyle.entries,
                        key = { it.name }
                    ) { style ->
                        SubtitleStylePreviewCard(
                            style = style,
                            subtitleCustomization = subtitleCustomization,
                            selected = subtitleCustomization.style == style,
                            onClick = {
                                onUpdateSub { current ->
                                    val nextOpacity = if (
                                        style != OnyxSubtitleStyle.PURE_FLOATING &&
                                        current.backgroundOpacity <= 0.01f
                                    ) {
                                        0.55f
                                    } else {
                                        current.backgroundOpacity
                                    }
                                    current.copy(
                                        style = style,
                                        backgroundOpacity = nextOpacity
                                    )
                                }
                            },
                            modifier = Modifier
                                .width(128.dp)
                                .testTag("subtitle_style_${style.name.lowercase(java.util.Locale.ROOT)}")
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = onyxTheme.hairlineDividerColor,
                    modifier = Modifier.padding(vertical = 14.dp)
                )

                // 2b. Subtitle Font Navigation Row -> Dedicated Sub-Screen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenSubtitleFont() }
                        .padding(vertical = 4.dp)
                        .testTag("setting_subtitle_font_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FontDownload,
                            contentDescription = stringResource(R.string.settings_cat_subtitle_font_title),
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_cat_subtitle_font_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = activeFontSubtitle,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = onyxTheme.hairlineDividerColor,
                    modifier = Modifier.padding(vertical = 14.dp)
                )

                // 2c. Text Color Swatches (single scrollable row)
                Text(
                    text = stringResource(R.string.subtitle_text_color),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("subtitle_color_swatch_row")
                ) {
                    swatches.forEach { (hex, name) ->
                        val selected = subtitleCustomization.textColorHex == hex
                        val swatchColor = Color(hex)
                        val dotBorderColor = if (hex == 0xFFFFFFFFL) {
                            onyxTheme.primaryTextColor.copy(alpha = 0.25f)
                        } else if (onyxTheme.isLightTheme) {
                            onyxTheme.primaryTextColor.copy(alpha = 0.18f)
                        } else {
                            Color.White.copy(alpha = 0.24f)
                        }
                        val isM3eSwatch = onyxTheme.isMaterialExpressive
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isM3eSwatch && selected -> onyxTheme.m3SecondaryContainer
                                        isM3eSwatch -> m3eSettingsUnselectedChipBg(onyxTheme)
                                        selected -> OnyxActivePill
                                        else -> NocturneCardElevated
                                    }
                                )
                                .then(
                                    if (isM3eSwatch) Modifier
                                    else Modifier.border(
                                        width = 1.dp,
                                        color = if (selected) accentColor else NocturneBorder,
                                        shape = CircleShape
                                    )
                                )
                                .clickable { onUpdateSub { it.copy(textColorHex = hex) } }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, dotBorderColor, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = name,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    isM3eSwatch && selected -> onyxTheme.m3OnSecondaryContainer
                                    isM3eSwatch -> onyxTheme.m3OnSurfaceVariant
                                    selected -> TextPrimary
                                    else -> TextSecondary
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = onyxTheme.hairlineDividerColor,
                    modifier = Modifier.padding(vertical = 14.dp)
                )

                // 2d. High-Contrast Sliders (Font Size, Background Opacity, Bottom Margin)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_font_size),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "${subtitleCustomization.fontSizeSp.roundToInt()} sp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = accentColor
                    )
                }
                Slider(
                    value = subtitleCustomization.fontSizeSp,
                    onValueChange = { sz -> onUpdateSub { it.copy(fontSizeSp = sz) } },
                    valueRange = 14f..42f,
                    colors = sliderColors,
                    modifier = Modifier.testTag("subtitle_font_size_slider")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_bg_opacity),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "${(subtitleCustomization.backgroundOpacity * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = accentColor
                    )
                }
                Slider(
                    value = subtitleCustomization.backgroundOpacity.coerceIn(0f, 1.0f),
                    onValueChange = { op -> onUpdateSub { it.copy(backgroundOpacity = op.coerceIn(0f, 1.0f)) } },
                    valueRange = 0f..1.0f,
                    colors = sliderColors,
                    modifier = Modifier.testTag("subtitle_bg_opacity_slider")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.sub_bottom_margin),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "${subtitleCustomization.bottomMarginDp.roundToInt()} dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = accentColor
                    )
                }
                Slider(
                    value = subtitleCustomization.bottomMarginDp,
                    onValueChange = { dpVal -> onUpdateSub { it.copy(bottomMarginDp = dpVal) } },
                    valueRange = 8f..120f,
                    colors = sliderColors,
                    modifier = Modifier.testTag("subtitle_bottom_margin_slider")
                )
            }
        }

        // 3. Single Merged PLAYBACK & AUTOMATION Card (flat rows, hairline dividers)
        item(key = "subtitle_playback_automation_card") {
            SettingsSectionCard(
                title = stringResource(R.string.sub_header_playback_auto),
                isHighlighted = highlightedSettingId in setOf(
                    "sub_preferred_language",
                    "sub_native_ass",
                    "sub_autoload_srt"
                )
            ) {
                // Row 1: Preferred Subtitle Language
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "sub_preferred_language",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onOpenPreferredSubtitleLanguage() }
                        .padding(vertical = 8.dp)
                        .testTag("setting_preferred_subtitle_language")
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = stringResource(R.string.sub_preferred_lang_title),
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sub_preferred_lang_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = OnyxMediaLanguages.resolveSubtitleDisplayLabel(settings.preferredSubtitleLanguage),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = onyxTheme.hairlineDividerColor,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // Row 2: Native ASS/SSA Styling
                SettingsCheckboxRow(
                    title = stringResource(R.string.sub_native_ass_title),
                    subtitle = stringResource(R.string.sub_native_ass_desc),
                    checked = subtitleCustomization.nativeAssStylingEnabled,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "sub_native_ass",
                    onCheckedChange = { checked ->
                        onUpdateSub { it.copy(nativeAssStylingEnabled = checked) }
                    },
                    testTag = "setting_native_ass_styling"
                )

                HorizontalDivider(
                    thickness = 1.dp,
                    color = onyxTheme.hairlineDividerColor,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // Row 3: Auto-Load Matching .srt
                SettingsCheckboxRow(
                    title = stringResource(R.string.sub_autoload_srt_title),
                    subtitle = stringResource(R.string.sub_autoload_srt_desc),
                    checked = settings.autoLoadMatchingSrt,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "sub_autoload_srt",
                    onCheckedChange = { checked ->
                        onUpdateGlobal { it.copy(autoLoadMatchingSrt = checked) }
                    },
                    testTag = "setting_autoload_matching_srt"
                )
            }
        }

        // 4. Flattened ONLINE SUBTITLES (OPENSUBTITLES) Card
        item(key = "subtitle_opensubtitles_card") {
            SettingsSectionCard(
                title = stringResource(R.string.sub_header_online),
                isHighlighted = highlightedSettingId == "sub_opensubtitles"
            ) {
                OnlineSubtitlesSettingsContent(
                    prefs = prefs,
                    onlineSubtitleManager = onlineSubtitleManager,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun SubtitleStylePreviewCard(
    style: OnyxSubtitleStyle,
    subtitleCustomization: com.example.model.SubtitleCustomization,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val cardShape = RoundedCornerShape(14.dp)
    val previewShape = RoundedCornerShape(10.dp)
    val previewCustomization = remember(
        style,
        subtitleCustomization.textColorHex,
        subtitleCustomization.fontPreset,
        subtitleCustomization.customFontFileName
    ) {
        subtitleCustomization.copy(style = style)
    }
    val cardBg = if (selected) {
        accentColorOrNeutral(onyxTheme, selected = true)
    } else {
        onyxTheme.glassElevatedColor
    }
    val borderColor = if (selected) onyxTheme.accentColor else onyxTheme.glassBorderColor.copy(alpha = 0.55f)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(cardBg)
            .border(
                width = if (selected) 1.4.dp else 0.75.dp,
                color = borderColor,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(7.dp)
    ) {
        val canvasBg = if (onyxTheme.isLightTheme) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        } else {
            lerp(onyxTheme.glassElevatedColor, Color.White, 0.04f)
        }
        val canvasBorderColor = if (onyxTheme.isLightTheme) {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(previewShape)
                .background(canvasBg)
                .border(1.dp, canvasBorderColor, previewShape)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            SubtitleStyleSchematicCue(
                style = style,
                customization = previewCustomization,
                accentColor = onyxTheme.accentColor
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        ) {
            Text(
                text = style.localizedLabel(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Spacer(modifier = Modifier.width(3.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.accentColor)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.label_selected),
                        tint = contrastContentColor(onyxTheme.accentColor),
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}

private fun accentColorOrNeutral(onyxTheme: com.example.ui.theme.OnyxThemeState, selected: Boolean): Color {
    return if (!selected) {
        onyxTheme.glassElevatedColor
    } else if (onyxTheme.isLightTheme) {
        onyxTheme.accentColor.copy(alpha = 0.11f)
    } else {
        onyxTheme.accentColor.copy(alpha = 0.16f)
    }
}

/**
 * Clean theme-native schematic mini-preview for the 7 Subtitle Style carousel cards.
 * Eliminates heavy black slabs on Light themes while keeping Dark Box unmistakably dark
 * to match its literal name.
 */
@Composable
private fun SubtitleStyleSchematicCue(
    style: OnyxSubtitleStyle,
    customization: com.example.model.SubtitleCustomization,
    accentColor: Color
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isLight = onyxTheme.isLightTheme

    val sampleFontFamily = remember(customization.fontPreset, customization.customFontFileName) {
        when (customization.fontPreset) {
            AppFontPreset.CUSTOM ->
                com.example.data.OnyxCustomFontManager.loadCachedCustomFont(
                    context = context,
                    fileName = customization.customFontFileName
                ) ?: com.example.ui.theme.RawRobotoFontFamily
            else -> com.example.ui.theme.resolveBuiltInFontFamily(customization.fontPreset)
        }
    }
    val platformStyle = if (customization.fontPreset == AppFontPreset.ONYX_DUNE) {
        androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = true)
    } else {
        null
    }
    val baseSampleStyle = androidx.compose.ui.text.TextStyle(
        fontFamily = sampleFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        platformStyle = platformStyle
    )

    when (style) {
        OnyxSubtitleStyle.ONYX_PILL -> {
            val pillShape = RoundedCornerShape(999.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(pillShape)
                    .background(if (isLight) surfaceColor else Color.White.copy(alpha = 0.14f))
                    .border(
                        width = 0.85.dp,
                        color = if (isLight) onSurface.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.22f),
                        shape = pillShape
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle,
                    color = onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        OnyxSubtitleStyle.OBSIDIAN_GLASS -> {
            val glassShape = RoundedCornerShape(10.dp)
            val innerShape = RoundedCornerShape(8.5.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(glassShape)
                    .background(
                        if (isLight) {
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.72f),
                                    surfaceColor.copy(alpha = 0.38f)
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.18f),
                                    Color.White.copy(alpha = 0.06f)
                                )
                            )
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (isLight) onSurface.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.38f),
                        shape = glassShape
                    )
                    .padding(1.5.dp)
                    .border(
                        width = 0.55.dp,
                        color = if (isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.18f),
                        shape = innerShape
                    )
                    .padding(horizontal = 9.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle,
                    color = onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        OnyxSubtitleStyle.MINIMALIST_BAR -> {
            val stripShape = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .clip(stripShape)
                    .background(if (isLight) surfaceColor.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle,
                    color = onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 7.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
                )
            }
        }

        OnyxSubtitleStyle.CINEMA_BRACKETS -> {
            val bracketColor = onSurface.copy(alpha = 0.78f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .drawBehind {
                        val arm = 5.5.dp.toPx()
                        val sw = 1.3.dp.toPx()
                        val inset = sw / 2f
                        val w = size.width
                        val h = size.height
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Offset(inset + arm, inset), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Offset(inset, inset + arm), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(w - inset, inset), androidx.compose.ui.geometry.Offset(w - inset - arm, inset), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(w - inset, inset), androidx.compose.ui.geometry.Offset(w - inset, inset + arm), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(inset, h - inset), androidx.compose.ui.geometry.Offset(inset + arm, h - inset), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(inset, h - inset), androidx.compose.ui.geometry.Offset(inset, h - inset - arm), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(w - inset, h - inset), androidx.compose.ui.geometry.Offset(w - inset - arm, h - inset), sw)
                        drawLine(bracketColor, androidx.compose.ui.geometry.Offset(w - inset, h - inset), androidx.compose.ui.geometry.Offset(w - inset, h - inset - arm), sw)
                    }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle,
                    color = onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        OnyxSubtitleStyle.SOFT_CINEMA_RIBBON -> {
            val bandTint = if (isLight) onSurface.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.16f)
            val ruleTint = if (isLight) onSurface.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.42f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.18f to bandTint,
                            0.82f to bandTint,
                            1.00f to Color.Transparent
                        )
                    )
                    .drawBehind {
                        val rw = 0.85.dp.toPx()
                        val ruleBrush = Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.20f to ruleTint,
                            0.80f to ruleTint,
                            1.00f to Color.Transparent
                        )
                        drawLine(ruleBrush, androidx.compose.ui.geometry.Offset(0f, rw / 2f), androidx.compose.ui.geometry.Offset(size.width, rw / 2f), rw)
                        drawLine(ruleBrush, androidx.compose.ui.geometry.Offset(0f, size.height - rw / 2f), androidx.compose.ui.geometry.Offset(size.width, size.height - rw / 2f), rw)
                    }
                    .padding(horizontal = 13.dp, vertical = 4.5.dp)
            ) {
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle,
                    color = onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        OnyxSubtitleStyle.CHAMFERED_PLATE -> {
            val boxShape = RoundedCornerShape(5.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(boxShape)
                    .background(Color(0xFF1D2028))
                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), boxShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        OnyxSubtitleStyle.PURE_FLOATING -> {
            val outlineColor = if (isLight) surfaceColor else Color(0xCC000000)
            Box(contentAlignment = Alignment.Center) {
                // Crisp subtle stroke halo framing containerless text
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle.copy(
                        fontWeight = FontWeight.SemiBold,
                        drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.6f,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    ),
                    color = outlineColor,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Onyx Sub",
                    style = baseSampleStyle.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = onSurface.copy(alpha = if (isLight) 0.22f else 0.72f),
                            offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                            blurRadius = 3.5f
                        )
                    ),
                    color = if (isLight) onSurface else Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// ============================================================================
// F. SETTINGS -> GENERAL & DEVELOPMENT
// ============================================================================
@Composable
private fun GeneralSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isBackupBusy: Boolean,
    backupStatusFeedback: Pair<String, Boolean>?,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    isVaultPinConfigured: Boolean = false,
    isVaultBiometricEnabled: Boolean = false,
    vaultBiometricStatus: VaultBiometricStatus = VaultBiometricStatus.UNAVAILABLE,
    currentAppLanguage: OnyxAppLanguage = OnyxAppLanguage.SYSTEM,
    onOpenAppLanguagePicker: () -> Unit = {},
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onOpenVault: () -> Unit = {},
    onToggleVaultBiometric: (Boolean) -> Unit = {},
    onOpenNetworkStream: () -> Unit = {},
    onOpenExternalFilePicker: () -> Unit = {},
    onRequestExportBackup: () -> Unit,
    onRequestImportBackup: () -> Unit,
    onRequestClearHistory: () -> Unit,
    onRequestFactoryReset: () -> Unit
) {
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val targetIndex = when (highlightedSettingId) {
            "gen_app_language" -> 0
            "gen_startup_animation" -> 1
            "gen_vault_fingerprint" -> 2
            "gen_network_stream", "gen_external_picker" -> 3
            "gen_telemetry_hud" -> 4
            "gen_export_backup", "gen_import_backup", "gen_clear_history", "gen_factory_reset" -> 5
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(
                title = stringResource(R.string.settings_section_language),
                isHighlighted = highlightedSettingId == "gen_app_language"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_app_language",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenAppLanguagePicker() }
                        .padding(14.dp)
                        .testTag("setting_app_language_row")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = accentColor
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_app_language_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = if (currentAppLanguage == OnyxAppLanguage.SYSTEM) {
                                    stringResource(R.string.app_language_system_default)
                                } else {
                                    currentAppLanguage.nativeName
                                },
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.gen_header_startup)) {
                SettingsCheckboxRow(
                    title = stringResource(R.string.gen_startup_anim_title),
                    subtitle = stringResource(R.string.gen_startup_anim_desc),
                    checked = settings.showStartupAnimation,
                    accentColor = accentColor,
                    isHighlighted = highlightedSettingId == "gen_startup_animation",
                    onCheckedChange = { enabled ->
                        onUpdate { it.copy(showStartupAnimation = enabled) }
                    },
                    testTag = "setting_startup_animation_toggle"
                )
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.gen_header_private_vault),
                isHighlighted = highlightedSettingId == "gen_vault_fingerprint"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .clickable { onOpenVault() }
                        .padding(14.dp)
                        .testTag("setting_open_private_vault_row")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = accentColor
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.gen_open_private_vault),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isVaultPinConfigured) {
                                    stringResource(R.string.gen_open_vault_configured_desc)
                                } else {
                                    stringResource(R.string.gen_open_vault_setup_desc)
                                },
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }

                if (vaultBiometricStatus != VaultBiometricStatus.UNAVAILABLE) {
                    val canToggle = isVaultBiometricEnabled || (
                        isVaultPinConfigured && vaultBiometricStatus == VaultBiometricStatus.READY
                    )
                    val subtitleText = when {
                        !isVaultPinConfigured -> stringResource(R.string.gen_fp_need_pin_first)
                        vaultBiometricStatus == VaultBiometricStatus.NONE_ENROLLED && !isVaultBiometricEnabled ->
                            stringResource(R.string.gen_fp_enroll_first)
                        else -> stringResource(R.string.gen_fp_class3_pin_fallback)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(NocturneCardElevated)
                            .settingsHighlightPulse(
                                isHighlighted = highlightedSettingId == "gen_vault_fingerprint",
                                accentColor = accentColor,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = canToggle) {
                                onToggleVaultBiometric(!isVaultBiometricEnabled)
                            }
                            .padding(14.dp)
                            .testTag("setting_vault_fingerprint_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = if (canToggle && isVaultBiometricEnabled) accentColor else TextSecondary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.vault_fingerprint_title),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (canToggle) TextPrimary else TextMuted
                                )
                                Text(
                                    text = subtitleText,
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OnyxSwitch(
                            checked = isVaultBiometricEnabled,
                            enabled = canToggle,
                            onCheckedChange = onToggleVaultBiometric
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.gen_header_tools_sources)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_network_stream",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenNetworkStream() }
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.gen_network_stream_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.gen_network_stream_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_external_picker",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onOpenExternalFilePicker() }
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.gen_external_picker_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.gen_external_picker_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }

        item {
            SettingsSectionCard(
                title = stringResource(R.string.gen_header_diagnostics),
                isHighlighted = highlightedSettingId == "gen_telemetry_hud"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .then(
                            if (settings.liveDecoderDebugOverlay) {
                                Modifier.border(0.8.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            onUpdate { it.copy(liveDecoderDebugOverlay = !it.liveDecoderDebugOverlay) }
                        }
                        .padding(14.dp)
                        .testTag("setting_live_decoder_debug_overlay")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = if (settings.liveDecoderDebugOverlay) TextPrimary else TextSecondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.gen_telemetry_hud_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.gen_telemetry_hud_desc),
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    OnyxSwitch(
                        checked = settings.liveDecoderDebugOverlay,
                        onCheckedChange = { checked ->
                            onUpdate { it.copy(liveDecoderDebugOverlay = checked) }
                        }
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.gen_header_data_reset)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_export_backup",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = !isBackupBusy) { onRequestExportBackup() }
                        .padding(14.dp)
                        .testTag("setting_export_backup_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = stringResource(R.string.gen_export_backup_btn),
                            tint = accentColor
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.gen_export_backup_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.gen_export_backup_desc),
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_import_backup",
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = !isBackupBusy) { onRequestImportBackup() }
                        .padding(14.dp)
                        .testTag("setting_import_backup_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = stringResource(R.string.gen_import_backup_btn),
                            tint = NocturneEmerald
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.gen_import_backup_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.gen_import_backup_desc),
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }

                if (backupStatusFeedback != null) {
                    val (statusMsg, isError) = backupStatusFeedback
                    val statusTint = if (isError) NocturneCoral else NocturneEmerald
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusTint.copy(alpha = 0.12f))
                            .border(0.8.dp, statusTint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("backup_status_banner")
                    ) {
                        Text(
                            text = statusMsg,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = statusTint
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = NocturneBorder.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(0.8.dp, NocturneCoral.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_clear_history",
                            accentColor = NocturneCoral,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onRequestClearHistory() }
                        .padding(14.dp)
                        .testTag("setting_clear_watch_history_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = NocturneCoral)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.gen_clear_history_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = NocturneCoral
                        )
                        Text(
                            text = stringResource(R.string.gen_clear_history_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(0.8.dp, NocturneAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .settingsHighlightPulse(
                            isHighlighted = highlightedSettingId == "gen_factory_reset",
                            accentColor = NocturneAmber,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onRequestFactoryReset() }
                        .padding(14.dp)
                        .testTag("setting_factory_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = NocturneAmber)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.gen_factory_reset_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = NocturneAmber
                        )
                        Text(
                            text = stringResource(R.string.gen_factory_reset_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualStylingSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val listState = rememberLazyListState()
    val glassStyleRows = remember { HudGlassStyle.entries.chunked(2) }
    val playerControlRows = remember { PlayerControlsTheme.entries.chunked(2) }
    val playerSliderRows = remember { PlayerSliderTheme.entries.chunked(2) }
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val controlsStart = 1 + 1 + glassStyleRows.size + 1
        val sliderStart = controlsStart + 1 + playerControlRows.size
        val targetIndex = when (highlightedSettingId) {
            "visual_accent_palette" -> 0
            "visual_glass_style", "visual_border_glow" -> 1
            "visual_player_controls" -> controlsStart
            "visual_timeline_slider" -> sliderStart
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
            .fillMaxSize()
            .testTag("visual_styling_sub_screen")
    ) {
        // 1. CURATED ACCENT PALETTE
        item {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
            SettingsSectionCard(
                title = stringResource(R.string.settings_header_accent_palette),
                isHighlighted = highlightedSettingId == "visual_accent_palette"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AccentThemeOption.entries.forEach { option ->
                        val selected = settings.accentTheme == option
                        val swatchColor = Color(option.hexColor)
                        val isM3eAccent = onyxTheme.isMaterialExpressive
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isM3eAccent && selected -> onyxTheme.m3SecondaryContainer
                                        isM3eAccent -> m3eSettingsUnselectedChipBg(onyxTheme)
                                        selected -> OnyxActivePill
                                        else -> NocturneCardElevated
                                    }
                                )
                                .then(
                                    if (isM3eAccent) Modifier
                                    else Modifier.border(
                                        width = if (selected) 1.5.dp else 0.8.dp,
                                        color = if (selected) accentColor else NocturneBorder,
                                        shape = CircleShape
                                    )
                                )
                                .clickable { onUpdate { it.copy(accentTheme = option) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("accent_swatch_${option.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(0.6.dp, TextSecondary.copy(alpha = 0.45f), CircleShape)
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = option.localizedLabel(),
                                        tint = contrastContentColor(swatchColor),
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option.localizedLabel(),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = when {
                                    isM3eAccent && selected -> onyxTheme.m3OnSecondaryContainer
                                    isM3eAccent -> onyxTheme.m3OnSurfaceVariant
                                    else -> TextPrimary
                                }
                            )
                        }
                    }
                }
            }
            }
        }

        // 2. GLASS SURFACE STYLE & BORDER GLOW (lazy per-row inside seamless card segments)
        item(key = "glass_style_header") {
            val isGlassHighlighted = highlightedSettingId == "visual_glass_style" || highlightedSettingId == "visual_border_glow"
            SettingsSectionCardHeader(
                title = stringResource(R.string.settings_header_glass_glow),
                isHighlighted = isGlassHighlighted,
                bottomPadding = 8.dp
            ) {
                Text(
                    text = stringResource(R.string.settings_glass_surface_style),
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
        itemsIndexed(
            items = glassStyleRows,
            key = { rowIndex, _ -> "glass_style_row_$rowIndex" }
        ) { rowIndex, rowStyles ->
            val isGlassHighlighted = highlightedSettingId == "visual_glass_style" || highlightedSettingId == "visual_border_glow"
            val isLastRow = rowIndex == glassStyleRows.lastIndex
            SettingsSectionCardSegmentBox(
                segment = SettingsCardSegment.MIDDLE,
                isHighlighted = isGlassHighlighted,
                contentBottomPadding = if (isLastRow) 14.dp else 8.dp
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowStyles.forEach { style ->
                        val selected = settings.hudGlassStyle == style
                        val isM3e = onyxTheme.isMaterialExpressive
                        val chipShape = RoundedCornerShape(if (isM3e) 16.dp else 12.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(chipShape)
                                .background(
                                    when {
                                        isM3e && selected -> onyxTheme.m3SecondaryContainer
                                        isM3e -> m3eSettingsUnselectedChipBg(onyxTheme)
                                        selected -> OnyxActivePill
                                        else -> NocturneCardElevated
                                    }
                                )
                                .then(
                                    if (isM3e) {
                                        Modifier
                                    } else {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = when {
                                                selected -> accentColor
                                                style == HudGlassStyle.STRAHL_GLASS -> if (onyxTheme.isLightTheme) Color(0xFFDFD4BE) else Color(0x5CDDB668)
                                                else -> NocturneBorder
                                            },
                                            shape = chipShape
                                        )
                                    }
                                )
                                .clickable { onUpdate { it.copy(hudGlassStyle = style) } }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("glass_style_${style.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            if (style == HudGlassStyle.STRAHL_GLASS) {
                                StrahlButterflyGlint(
                                    isLight = onyxTheme.isLightTheme,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 0.dp, end = 0.dp)
                                )
                            }
                            Text(
                                text = style.localizedLabel(),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = when {
                                    isM3e && selected -> onyxTheme.m3OnSecondaryContainer
                                    isM3e -> onyxTheme.m3OnSurfaceVariant
                                    selected -> TextPrimary
                                    else -> TextSecondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (rowStyles.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item(key = "glass_border_glow_footer") {
            val isGlassHighlighted = highlightedSettingId == "visual_glass_style" || highlightedSettingId == "visual_border_glow"
            SettingsSectionCardSegmentBox(
                segment = SettingsCardSegment.BOTTOM,
                isHighlighted = isGlassHighlighted,
                contentBottomPadding = 14.dp,
                outerBottomSpacing = 16.dp
            ) {
                val safeGlow = settings.glassBorderGlowIntensity.coerceIn(0f, 1f)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.settings_glass_border_glow),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "${(safeGlow * 100f).roundToInt()}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = accentColor
                        )
                    }
                    Slider(
                        value = safeGlow,
                        onValueChange = { glow ->
                            onUpdate { it.copy(glassBorderGlowIntensity = glow.coerceIn(0f, 1f)) }
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = TextPrimary,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.testTag("slider_glass_border_glow")
                    )
                }
            }
        }

        // 3. PLAYER CONTROLS THEME (lazy per-row inside seamless card segments)
        item(key = "player_controls_header") {
            SettingsSectionCardHeader(
                title = stringResource(R.string.settings_header_player_controls_theme),
                isHighlighted = highlightedSettingId == "visual_player_controls"
            )
        }
        itemsIndexed(
            items = playerControlRows,
            key = { rowIndex, _ -> "player_controls_row_$rowIndex" }
        ) { rowIndex, rowItems ->
            val isLastRow = rowIndex == playerControlRows.lastIndex
            SettingsSectionCardSegmentBox(
                segment = if (isLastRow) SettingsCardSegment.BOTTOM else SettingsCardSegment.MIDDLE,
                isHighlighted = highlightedSettingId == "visual_player_controls",
                contentBottomPadding = if (isLastRow) 14.dp else 10.dp,
                outerBottomSpacing = if (isLastRow) 16.dp else 0.dp
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { style ->
                        val selected = settings.playerControlsTheme == style
                        PlayerControlsThemePreviewCard(
                            style = style,
                            selected = selected,
                            accentColor = accentColor,
                            onClick = { onUpdate { it.copy(playerControlsTheme = style) } },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_controls_theme_${style.name.lowercase(java.util.Locale.ROOT)}")
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 4. PLAYER TIMELINE SLIDER (lazy per-row inside seamless card segments)
        item(key = "player_slider_header") {
            SettingsSectionCardHeader(
                title = stringResource(R.string.settings_header_player_slider_theme),
                isHighlighted = highlightedSettingId == "visual_timeline_slider"
            )
        }
        itemsIndexed(
            items = playerSliderRows,
            key = { rowIndex, _ -> "player_slider_row_$rowIndex" }
        ) { rowIndex, rowItems ->
            val isLastRow = rowIndex == playerSliderRows.lastIndex
            SettingsSectionCardSegmentBox(
                segment = if (isLastRow) SettingsCardSegment.BOTTOM else SettingsCardSegment.MIDDLE,
                isHighlighted = highlightedSettingId == "visual_timeline_slider",
                contentBottomPadding = if (isLastRow) 14.dp else 10.dp,
                outerBottomSpacing = 0.dp
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { sliderStyle ->
                        val selected = settings.playerSliderTheme == sliderStyle
                        PlayerSliderThemePreviewCard(
                            style = sliderStyle,
                            selected = selected,
                            accentColor = accentColor,
                            onClick = { onUpdate { it.copy(playerSliderTheme = sliderStyle) } },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_slider_theme_${sliderStyle.name.lowercase(java.util.Locale.ROOT)}")
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSettingsSubScreen(
    isSyncEnabled: Boolean = true,
    highlightedSettingId: String? = null,
    highlightScrollToken: Int = 0,
    autoCheckUpdates: Boolean = true,
    isCheckingForUpdates: Boolean = false,
    manualUpdateStatusMessage: String? = null,
    onCheckForUpdates: () -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.accentColor
    var crashLogSnapshot by remember { mutableStateOf<com.example.diagnostics.CrashLogSnapshot?>(null) }
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            OnyxCrashLogger.readCrashLog(context)
        }
        crashLogSnapshot = loaded
    }
    var isDiagnosticsExpanded by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)

    LaunchedEffect(highlightedSettingId, highlightScrollToken) {
        val updatesOffset = if (ENABLE_IN_APP_UPDATER) 1 else 0
        val targetIndex = when (highlightedSettingId) {
            "about_version" -> 0
            "about_updates" -> if (ENABLE_IN_APP_UPDATER) 1 else 0
            "about_engine" -> 1 + updatesOffset
            "about_licenses" -> 2 + updatesOffset
            "about_diagnostics" -> 3 + updatesOffset
            else -> null
        }
        if (targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
            if (highlightedSettingId == "about_diagnostics") {
                isDiagnosticsExpanded = true
            }
        }
    }

    val formattedVersion = remember {
        val raw = BuildConfig.VERSION_NAME.trim()
        if (raw.count { it == '.' } == 1) "$raw.0" else raw.ifBlank { "1.0.0" }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_settings_screen")
    ) {
        // 1. BRAND HEADER CARD
        item(contentType = "about_brand_header_card") {
            val versionCopyText =
                stringResource(R.string.about_version_full_format, formattedVersion, BuildConfig.VERSION_CODE, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .settingsHighlightPulse(
                        isHighlighted = highlightedSettingId == "about_version",
                        accentColor = accentColor,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Onyx Version Info", versionCopyText))
                        Toast.makeText(context, context.getString(R.string.about_version_info_copied), Toast.LENGTH_SHORT).show()
                    }
                    .padding(18.dp)
                    .testTag("about_brand_header_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.28f),
                                        onyxTheme.glassElevatedColor
                                    )
                                )
                            )
                            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.about_app_title),
                            tint = accentColor,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_app_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.about_version_build_format, formattedVersion, BuildConfig.VERSION_CODE),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.about_tagline),
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_android_api_format, Build.VERSION.RELEASE, Build.VERSION.SDK_INT),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }
        }

        // 1B. UPDATES & NOTICES CARD (Manually controlled GitHub manifest, disabled when kill-switch is false)
        if (ENABLE_IN_APP_UPDATER) {
            item(contentType = "about_updates_card") {
                SettingsSectionCard(
                    title = stringResource(R.string.about_header_updates),
                    isHighlighted = highlightedSettingId == "about_updates"
                ) {
                    val checkSubtitle = when {
                        isCheckingForUpdates -> "Checking for updates…"
                        !manualUpdateStatusMessage.isNullOrBlank() -> manualUpdateStatusMessage
                        else -> stringResource(R.string.about_installed_check_format, formattedVersion)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(onyxTheme.glassElevatedColor)
                            .clickable(enabled = !isCheckingForUpdates) { onCheckForUpdates() }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("about_check_for_updates_row")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(OnyxActivePill)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = stringResource(R.string.about_check_updates_title),
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.about_check_updates_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = checkSubtitle,
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = if (!isCheckingForUpdates && manualUpdateStatusMessage == "You're up to date!") {
                                    accentColor
                                } else {
                                    TextSecondary
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isCheckingForUpdates) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = onyxTheme.glassBorderColor.copy(alpha = 0.45f), thickness = 0.6.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleAutoCheckUpdates(!autoCheckUpdates) }
                            .padding(vertical = 4.dp)
                            .testTag("about_auto_check_updates_row")
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.about_auto_check_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.about_auto_check_desc),
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary
                            )
                        }
                        OnyxSwitch(
                            checked = autoCheckUpdates,
                            onCheckedChange = onToggleAutoCheckUpdates
                        )
                    }
                }
            }
        }

        // 2. ENGINE & ARCHITECTURE CARD
        item(contentType = "about_engine_architecture_card") {
            SettingsSectionCard(
                title = stringResource(R.string.about_header_engine),
                isHighlighted = highlightedSettingId == "about_engine"
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AboutKeyValueRow(
                        label = stringResource(R.string.about_playback_core_label),
                        value = "AndroidX Media3 + NextLib (FFmpeg)"
                    )
                    HorizontalDivider(color = onyxTheme.glassBorderColor.copy(alpha = 0.45f), thickness = 0.6.dp)
                    AboutKeyValueRow(
                        label = stringResource(R.string.about_video_pipeline_label),
                        value = "Media3 Hardware Video • NextLib FFmpeg Audio"
                    )
                    HorizontalDivider(color = onyxTheme.glassBorderColor.copy(alpha = 0.45f), thickness = 0.6.dp)
                    AboutKeyValueRow(
                        label = stringResource(R.string.hud_tile_subtitles),
                        value = "SRT • ASS/SSA • Embedded & OpenSubtitles"
                    )
                }
            }
        }

        // 3. OPEN SOURCE & INFO CARD
        item(contentType = "about_open_source_card") {
            SettingsSectionCard(
                title = stringResource(R.string.about_header_open_source),
                isHighlighted = highlightedSettingId == "about_licenses"
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.glassElevatedColor)
                        .clickable { showLicensesDialog = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("about_open_source_credits_row")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(OnyxActivePill)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = stringResource(R.string.about_licenses_title),
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_licenses_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.about_licenses_short_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.glassElevatedColor)
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/groversam1211-ux/Onyx")
                                    )
                                )
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("about_project_license_row")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(OnyxActivePill)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = stringResource(R.string.about_project_license_title),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_project_license_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.about_project_license_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 4. DIAGNOSTICS & CRASH LOG (COLLAPSED BY DEFAULT)
        item(contentType = "about_diagnostics_card") {
            val snapshot = crashLogSnapshot
            val diagnosticsSubtitle = if (snapshot == null) {
                "No crashes recorded"
            } else {
                stringResource(R.string.about_last_crash_format, snapshot.lastModifiedFormatted)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .settingsHighlightPulse(
                        isHighlighted = highlightedSettingId == "about_diagnostics",
                        accentColor = accentColor,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(14.dp)
                    .testTag("about_diagnostics_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { isDiagnosticsExpanded = !isDiagnosticsExpanded }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("about_diagnostics_expand_row")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(onyxTheme.glassElevatedColor)
                            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(10.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = stringResource(R.string.about_diagnostics_title),
                            tint = if (snapshot != null) NocturneAmber else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_diagnostics_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = diagnosticsSubtitle,
                            fontFamily = if (snapshot != null) JetBrainsMonoFontFamily else SpaceGroteskFontFamily,
                            fontSize = 11.5.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = if (isDiagnosticsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isDiagnosticsExpanded) "Collapse diagnostics" else "Expand diagnostics",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = isDiagnosticsExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        if (snapshot == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(onyxTheme.glassElevatedColor)
                                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("about_crash_log_empty_row")
                            ) {
                                Text(
                                    text = stringResource(R.string.about_no_crashes_device),
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        } else {
                            val copyBg = onyxTheme.accentColor
                            val copyFg = contrastContentColor(copyBg)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(onyxTheme.glassElevatedColor)
                                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                                    .testTag("about_crash_log_card")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .background(copyBg)
                                            .clickable {
                                                try {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(
                                                        ClipData.newPlainText("Onyx Crash Log", snapshot.content)
                                                    )
                                                    Toast.makeText(context, context.getString(R.string.about_crash_log_copied), Toast.LENGTH_SHORT).show()
                                                } catch (_: Exception) {
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 9.dp)
                                            .testTag("about_copy_crash_log_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            tint = copyFg,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.about_copy_log_btn),
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = copyFg
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(onyxTheme.glassSurfaceColor)
                                            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(50))
                                            .clickable {
                                                OnyxCrashLogger.clearCrashLog(context)
                                                crashLogSnapshot = null
                                            }
                                            .padding(horizontal = 16.dp, vertical = 9.dp)
                                            .testTag("about_clear_crash_log_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_clear),
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = TextPrimary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(onyxTheme.backgroundCanvasColor)
                                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(10.dp))
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                        .testTag("about_crash_log_preview")
                                ) {
                                    Text(
                                        text = snapshot.content,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.5.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (onyxTheme.isAureoleTheme) {
            item(key = "aureole_about_footnote") {
                Text(
                    text = stringResource(R.string.theme_aureole_about_footnote),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp)
                )
            }
        }
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(
            accentColor = accentColor,
            onDismiss = { showLicensesDialog = false }
        )
    }
}

@Composable
private fun AboutKeyValueRow(
    label: String,
    value: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = TextPrimary
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            color = TextSecondary
        )
    }
}

@Composable
private fun OpenSourceLicensesDialog(
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    var showNativeNotices by remember { mutableStateOf(false) }
    var isLoadingNotices by remember { mutableStateOf(false) }
    var loadedNoticeFiles by remember { mutableStateOf<List<Pair<String, String>>?>(null) }

    LaunchedEffect(showNativeNotices) {
        if (showNativeNotices && loadedNoticeFiles == null) {
            isLoadingNotices = true
            val notices = withContext(Dispatchers.IO) {
                runCatching {
                    val names = context.assets.list("native-dependencies")
                        ?.sorted()
                        .orEmpty()
                    names.mapNotNull { fileName ->
                        runCatching {
                            val body = context.assets
                                .open("native-dependencies/$fileName")
                                .bufferedReader()
                                .use { it.readText() }
                                .trim()
                            if (body.isNotEmpty()) fileName to body else null
                        }.getOrNull()
                    }
                }.getOrDefault(emptyList())
            }
            loadedNoticeFiles = notices
            isLoadingNotices = false
        }
    }

    val credits = remember {
        listOf(
            Triple(
                "AndroidX Media3 / ExoPlayer",
                "Apache License 2.0",
                "Core adaptive media playback, extraction, and hardware video decoding"
            ),
            Triple(
                "NextLib (nextlib-media3ext)",
                "GNU General Public License v3.0 (GPL-3.0)",
                "Media3 software decoder extensions and native JNI FFmpeg bridge"
            ),
            Triple(
                "FFmpeg",
                "GNU Lesser General Public License v3.0 or later (LGPL-3.0-or-later)",
                "Extended software audio/video decoding, resampling, and scaling via NextLib"
            ),
            Triple(
                "libass",
                "ISC License",
                "Portable native ASS/SSA subtitle renderer with anime typesetting, positioning, karaoke, and font shaping"
            ),
            Triple(
                "ass-media (io.github.peerless2012:ass-media)",
                "MIT License",
                "AndroidX Media3 integration and Matroska embedded font bridge for libass"
            ),
            Triple(
                "NextLib & Bundled Text Shaping Stack",
                "FTL • LGPL-2.1 • MIT • zlib",
                "FreeType, FriBidi, HarfBuzz, Fontconfig, Expat, and libunibreak native libraries"
            ),
            Triple(
                "dav1d",
                "BSD 2-Clause License",
                "AV1 software video decoding bundled via NextLib / FFmpeg"
            ),
            Triple(
                "mbedTLS",
                "Apache License 2.0",
                "TLS cryptographic support bundled via NextLib / FFmpeg"
            ),
            Triple(
                "Jetpack Compose & Material 3",
                "Apache License 2.0",
                "Declarative native Android UI toolkit, animations, and adaptive theming"
            ),
            Triple(
                "Kotlin, Coroutines & AndroidX Jetpack",
                "Apache License 2.0",
                "Kotlin standard library, asynchronous coroutines, Lifecycle, Activity, Core KTX, and Guava support"
            ),
            Triple(
                "Haze Glass Backdrop",
                "Apache License 2.0",
                "Real-time frosted glass blur surfaces for floating controls and dock"
            ),
            Triple(
                "Inter, Onyx Dune, Plus Jakarta Sans, Space Grotesk, Sora & JetBrains Mono",
                "SIL OFL 1.1",
                "Bundled local UI, display, subtitle, and monospace typefaces"
            ),
            Triple(
                "OpenSubtitles REST API",
                "OpenSubtitles API Terms",
                "Online subtitle search, language matching, and download integration"
            )
        )
    }

    OnyxSettingsModalDialog(
        title = if (showNativeNotices) "Native Dependency Notices" else "Open-Source Licenses",
        subtitle = if (showNativeNotices) "Bundled native dependency notices" else "Third-party libraries & attributions",
        icon = Icons.Default.Info,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "open_source_licenses_dialog",
        footerContent = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = { showNativeNotices = !showNativeNotices },
                    modifier = Modifier.testTag("about_licenses_native_notices_button")
                ) {
                    Text(
                        text = if (showNativeNotices) {
                            stringResource(R.string.licenses_tab_credits)
                        } else {
                            stringResource(R.string.licenses_tab_native_notices)
                        },
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("about_licenses_close_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = accentColor
                    )
                }
            }
        }
    ) {
        if (showNativeNotices) {
            val notices = loadedNoticeFiles
            when {
                isLoadingNotices || notices == null -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                notices.isEmpty() -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.licenses_no_native_files),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.licenses_no_native_files_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp,
                            color = TextSecondary
                        )
                    }
                }
                else -> {
                    val keyedNotices = remember(notices) {
                        notices.withUniqueLazyKeys { it.first }
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        items(
                            items = keyedNotices,
                            key = { it.second }
                        ) { (notice, _) ->
                            val (fileName, noticeText) = notice
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = fileName,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = accentColor
                                )
                                Text(
                                    text = noticeText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                credits.forEach { (name, license, summary) ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = license,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = accentColor
                        )
                        Text(
                            text = summary,
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    isHighlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (onyxTheme.isMaterialExpressive) {
        val m3Shape = RoundedCornerShape(24.dp)
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 0.2.sp,
                color = onyxTheme.m3Primary,
                modifier = Modifier.padding(
                    start = 8.dp,
                    bottom = if (subtitle.isNullOrBlank()) 8.dp else 2.dp
                )
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = onyxTheme.m3OnSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(m3Shape)
                    .background(m3eSettingsCardSurface(onyxTheme))
                    .settingsHighlightPulse(
                        isHighlighted = isHighlighted,
                        accentColor = onyxTheme.m3Primary,
                        shape = m3Shape
                    )
                    .padding(16.dp)
            ) {
                content()
            }
        }
        return
    }
    val containerShape = RoundedCornerShape(18.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            color = onyxTheme.accentColor,
            modifier = Modifier.padding(
                start = 4.dp,
                bottom = if (subtitle.isNullOrBlank()) 8.dp else 2.dp
            )
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
        }
        val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
        val pureGlassRimBrush = remember(
            isPureGlassTheme,
            onyxTheme.isLightTheme,
            onyxTheme.borderGlowIntensity,
            onyxTheme.accentColor
        ) {
            if (isPureGlassTheme) {
                buildPureGlassDiagonalRimBrush(
                    isLight = onyxTheme.isLightTheme,
                    glow = onyxTheme.borderGlowIntensity,
                    accent = onyxTheme.accentColor
                )
            } else {
                null
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(containerShape)
                .background(onyxTheme.glassSurfaceColor)
                .then(
                    when {
                        pureGlassRimBrush != null ->
                            Modifier.border(
                                width = (1.05f + onyxTheme.borderGlowIntensity * 0.25f).dp,
                                brush = pureGlassRimBrush,
                                shape = containerShape
                            )
                        onyxTheme.appThemePalette.isWireframe || onyxTheme.isLightTheme ->
                            Modifier.border(0.7.dp, onyxTheme.glassBorderColor.copy(alpha = 0.55f), containerShape)
                        else -> Modifier
                    }
                )
                .settingsHighlightPulse(
                    isHighlighted = isHighlighted,
                    accentColor = onyxTheme.accentColor,
                    shape = containerShape
                )
                .padding(14.dp)
        ) {
            content()
        }
    }
}

private enum class SettingsCardSegment { TOP, MIDDLE, BOTTOM }

@Composable
private fun SettingsSegmentedRowsSection(
    title: String,
    rows: List<@Composable () -> Unit>,
    subtitle: String? = null,
    isHighlighted: Boolean = false,
    useDividersInClassic: Boolean = true
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (!onyxTheme.isMaterialExpressive) {
        SettingsSectionCard(
            title = title,
            subtitle = subtitle,
            isHighlighted = isHighlighted
        ) {
            rows.forEachIndexed { idx, rowContent ->
                rowContent()
                if (useDividersInClassic && idx < rows.lastIndex) {
                    HorizontalDivider(
                        color = onyxTheme.hairlineDividerColor,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = 0.2.sp,
            color = onyxTheme.m3Primary,
            modifier = Modifier.padding(
                start = 8.dp,
                bottom = if (subtitle.isNullOrBlank()) 8.dp else 2.dp
            )
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = onyxTheme.m3OnSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            rows.forEachIndexed { idx, rowContent ->
                val segShape = when {
                    rows.size == 1 -> RoundedCornerShape(24.dp)
                    idx == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    idx == rows.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    else -> RoundedCornerShape(6.dp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(segShape)
                        .background(m3eSettingsCardSurface(onyxTheme))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    rowContent()
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCardHeader(
    title: String,
    subtitle: String? = null,
    isHighlighted: Boolean = false,
    bottomPadding: Dp = 0.dp,
    headerContent: (@Composable () -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = if (onyxTheme.isMaterialExpressive) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
            fontWeight = if (onyxTheme.isMaterialExpressive) FontWeight.SemiBold else FontWeight.Bold,
            fontSize = if (onyxTheme.isMaterialExpressive) 13.sp else 11.sp,
            letterSpacing = if (onyxTheme.isMaterialExpressive) 0.2.sp else 0.8.sp,
            color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor,
            modifier = Modifier.padding(
                start = if (onyxTheme.isMaterialExpressive) 8.dp else 4.dp,
                bottom = if (subtitle.isNullOrBlank()) 8.dp else 2.dp
            )
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                modifier = Modifier.padding(start = if (onyxTheme.isMaterialExpressive) 8.dp else 4.dp, bottom = 8.dp)
            )
        }
        SettingsSectionCardSegmentBox(
            segment = SettingsCardSegment.TOP,
            isHighlighted = isHighlighted,
            contentBottomPadding = bottomPadding
        ) {
            headerContent?.invoke()
        }
    }
}

@Composable
private fun SettingsSectionCardSegmentBox(
    segment: SettingsCardSegment,
    isHighlighted: Boolean = false,
    contentBottomPadding: Dp = 0.dp,
    outerBottomSpacing: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (onyxTheme.isMaterialExpressive) {
        val m3Shape = remember(segment) {
            when (segment) {
                SettingsCardSegment.TOP -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                SettingsCardSegment.MIDDLE -> RoundedCornerShape(6.dp)
                SettingsCardSegment.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            }
        }
        val bgTint by animateColorAsState(
            targetValue = if (isHighlighted) onyxTheme.m3Primary.copy(alpha = 0.14f) else Color.Transparent,
            animationSpec = tween(durationMillis = 320),
            label = "m3e_segment_highlight_bg"
        )
        val effectiveGap = if (outerBottomSpacing > 0.dp) {
            outerBottomSpacing
        } else if (segment != SettingsCardSegment.BOTTOM) {
            3.dp
        } else {
            0.dp
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = effectiveGap)
                .clip(m3Shape)
                .background(m3eSettingsCardSurface(onyxTheme))
                .background(bgTint)
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = if (segment == SettingsCardSegment.TOP) 14.dp else 10.dp,
                    bottom = if (contentBottomPadding > 0.dp) contentBottomPadding else 10.dp
                )
        ) {
            content()
        }
        return
    }
    val shape = remember(segment) {
        when (segment) {
            SettingsCardSegment.TOP -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            SettingsCardSegment.MIDDLE -> RoundedCornerShape(0.dp)
            SettingsCardSegment.BOTTOM -> RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
        }
    }
    val bgTint by animateColorAsState(
        targetValue = if (isHighlighted) onyxTheme.accentColor.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(durationMillis = 320),
        label = "settings_segment_highlight_bg"
    )
    val highlightBorderColor by animateColorAsState(
        targetValue = if (isHighlighted) onyxTheme.accentColor.copy(alpha = 0.85f) else Color.Transparent,
        animationSpec = tween(durationMillis = 320),
        label = "settings_segment_highlight_border"
    )
    val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
    val pureGlassRimBrush = remember(
        isPureGlassTheme,
        onyxTheme.isLightTheme,
        onyxTheme.borderGlowIntensity,
        onyxTheme.accentColor
    ) {
        if (isPureGlassTheme) {
            buildPureGlassDiagonalRimBrush(
                isLight = onyxTheme.isLightTheme,
                glow = onyxTheme.borderGlowIntensity,
                accent = onyxTheme.accentColor
            )
        } else {
            null
        }
    }
    val showBaseBorder = isPureGlassTheme || onyxTheme.appThemePalette.isWireframe || onyxTheme.isLightTheme
    val baseBorderColor = onyxTheme.glassBorderColor.copy(alpha = 0.55f)
    val baseBorderWidthDp = if (isPureGlassTheme) (1.05f + onyxTheme.borderGlowIntensity * 0.25f).dp else 0.7.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = outerBottomSpacing)
            .clip(shape)
            .background(onyxTheme.glassSurfaceColor)
            .background(bgTint)
            .drawWithCache {
                val radiusPx = 18.dp.toPx()
                val baseStrokePx = baseBorderWidthDp.toPx()
                val highlightStrokePx = 1.5.dp.toPx()
                val buildSegmentPath: (Float) -> Path = { inset ->
                    Path().apply {
                        val w = size.width
                        val h = size.height
                        val r = (radiusPx - inset).coerceAtLeast(0f)
                        when (segment) {
                            SettingsCardSegment.TOP -> {
                                moveTo(inset, h)
                                lineTo(inset, inset + r)
                                quadraticTo(inset, inset, inset + r, inset)
                                lineTo(w - inset - r, inset)
                                quadraticTo(w - inset, inset, w - inset, inset + r)
                                lineTo(w - inset, h)
                            }
                            SettingsCardSegment.MIDDLE -> {
                                moveTo(inset, 0f)
                                lineTo(inset, h)
                                moveTo(w - inset, 0f)
                                lineTo(w - inset, h)
                            }
                            SettingsCardSegment.BOTTOM -> {
                                moveTo(inset, 0f)
                                lineTo(inset, h - inset - r)
                                quadraticTo(inset, h - inset, inset + r, h - inset)
                                lineTo(w - inset - r, h - inset)
                                quadraticTo(w - inset, h - inset, w - inset, h - inset - r)
                                lineTo(w - inset, 0f)
                            }
                        }
                    }
                }
                val basePath = if (showBaseBorder) buildSegmentPath(baseStrokePx / 2f) else null
                val highlightPath = if (highlightBorderColor.alpha > 0.01f) buildSegmentPath(highlightStrokePx / 2f) else null
                onDrawBehind {
                    if (basePath != null) {
                        if (pureGlassRimBrush != null) {
                            drawPath(basePath, brush = pureGlassRimBrush, style = Stroke(width = baseStrokePx))
                        } else {
                            drawPath(basePath, baseBorderColor, style = Stroke(width = baseStrokePx))
                        }
                    }
                    if (highlightPath != null) {
                        drawPath(highlightPath, highlightBorderColor, style = Stroke(width = highlightStrokePx))
                    }
                }
            }
            .padding(
                start = 14.dp,
                end = 14.dp,
                top = if (segment == SettingsCardSegment.TOP) 14.dp else 0.dp,
                bottom = contentBottomPadding
            )
    ) {
        content()
    }
}

@Composable
private fun SettingsCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    isHighlighted: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .settingsHighlightPulse(
                isHighlighted = isHighlighted,
                accentColor = accentColor,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(
                horizontal = if (isHighlighted) 8.dp else 0.dp,
                vertical = 8.dp
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextPrimary
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }
        OnyxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
internal fun FolderWhitelistDialog(
    folders: List<VideoFolder>,
    hiddenBucketIds: Set<String>,
    hiddenFolderPaths: Set<String> = emptySet(),
    onToggleFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val normalizedHiddenPaths = remember(hiddenFolderPaths) {
        hiddenFolderPaths.map { it.trim().trimEnd('/').lowercase(java.util.Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
    }
    OnyxSettingsModalDialog(
        title = stringResource(R.string.view_mode_folders),
        subtitle = stringResource(R.string.dialog_folders_subtitle),
        icon = Icons.Default.Folder,
        iconTint = onyxTheme.accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "folder_whitelist_dialog",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonTestTag = "folder_whitelist_done_button",
        doneButtonColor = onyxTheme.accentColor,
        maxHeightCap = 640.dp
    ) {
        if (folders.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            ) {
                Text(
                    text = stringResource(R.string.dialog_folders_empty),
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
        } else {
            val keyedWhitelistFolders = remember(folders) {
                folders.withUniqueLazyKeys { it.stableFolderKey }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("folder_whitelist_lazy_list")
            ) {
                items(
                    items = keyedWhitelistFolders,
                    key = { it.second },
                    contentType = { "folder_whitelist_row" }
                ) { (folder, _) ->
                    val folderNormPath = folder.path.trim().trimEnd('/').lowercase(java.util.Locale.ROOT)
                    val isVisible = folder.bucketId !in hiddenBucketIds &&
                        (folderNormPath.isEmpty() || folderNormPath !in normalizedHiddenPaths)
                    val countLabel = pluralStringResource(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
                    val readablePath = formatReadableStoragePath(folder.path)
                    val subtitleText = if (readablePath.isNotEmpty()) {
                        "$countLabel • $readablePath"
                    } else {
                        countLabel
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                            .clickable { onToggleFolder(folder.bucketId) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("folder_whitelist_row_${folder.bucketId}")
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = folder.name,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitleText,
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OnyxSwitch(
                            checked = isVisible,
                            onCheckedChange = { onToggleFolder(folder.bucketId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FileExtensionsDialog(
    enabledExtensions: Set<String>,
    onToggleExtension: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val allExts = NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS.sorted()
    OnyxSettingsModalDialog(
        title = stringResource(R.string.dialog_file_extensions_title),
        subtitle = stringResource(R.string.dialog_file_extensions_subtitle),
        icon = Icons.Default.ViewList,
        iconTint = onyxTheme.accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "file_extensions_dialog",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonTestTag = "file_extensions_done_button",
        doneButtonColor = onyxTheme.accentColor,
        maxHeightCap = 640.dp
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            allExts.forEach { ext ->
                val checked = ext in enabledExtensions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                        .clickable { onToggleExtension(ext) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("setting_extension_${ext.lowercase(Locale.US)}")
                ) {
                    Text(
                        text = ".${ext.uppercase(Locale.US)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                    OnyxSwitch(
                        checked = checked,
                        onCheckedChange = { onToggleExtension(ext) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AspectRatiosSelectionDialog(
    enabledAspectRatios: Set<String>,
    onToggleAspectRatio: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit
) {
    val aspectRatioRows = listOf(
        AspectRatioMode.FIT to "Fit (Default)",
        AspectRatioMode.STRETCH to "Fill / Stretch",
        AspectRatioMode.FILL_CROP to "Zoom / Crop",
        AspectRatioMode.RATIO_16_9 to "16:9 Widescreen",
        AspectRatioMode.RATIO_4_3 to "4:3 Standard",
        AspectRatioMode.RATIO_21_9 to "21:9 Cinema",
        AspectRatioMode.RATIO_18_9 to "18:9 FullVision",
        AspectRatioMode.RATIO_1_1 to "1:1 Square",
        AspectRatioMode.ORIGINAL_100 to "100% Original"
    )
    val onyxTheme = LocalOnyxThemeState.current
    OnyxSettingsModalDialog(
        title = stringResource(R.string.player_aspect_ratios_title),
        subtitle = stringResource(R.string.player_aspect_ratios_subtitle),
        icon = Icons.Default.PlayCircleOutline,
        iconTint = onyxTheme.accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "aspect_ratios_dialog",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonTestTag = "aspect_ratios_done_button",
        doneButtonColor = onyxTheme.accentColor,
        maxHeightCap = 640.dp
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            aspectRatioRows.forEach { (mode, displayTitle) ->
                val checked = mode.label in enabledAspectRatios || mode.name in enabledAspectRatios
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                        .clickable { onToggleAspectRatio(mode) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("setting_aspect_ratio_${mode.name.lowercase(java.util.Locale.ROOT)}")
                ) {
                    Text(
                        text = displayTitle,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = TextPrimary
                    )
                    OnyxSwitch(
                        checked = checked,
                        onCheckedChange = { onToggleAspectRatio(mode) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

private data class RememberStateToggleRow(
    val key: String,
    val label: String,
    val checked: Boolean,
    val onToggle: (RememberStateConfig, Boolean) -> RememberStateConfig
)

private data class RememberStateSectionGroup(
    val title: String,
    val helperNote: String? = null,
    val rows: List<RememberStateToggleRow>
)

@Composable
private fun RememberStateSelectionDialog(
    config: RememberStateConfig,
    rememberManualZoomAllVideos: Boolean,
    rememberManualZoomPerVideo: Boolean,
    highlightedSettingId: String? = null,
    onUpdateConfig: ((RememberStateConfig) -> RememberStateConfig) -> Unit,
    onSetRememberManualZoomAllVideos: (Boolean) -> Unit,
    onSetRememberManualZoomPerVideo: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sections = listOf(
        RememberStateSectionGroup(
            title = stringResource(R.string.rem_header_playback_speed),
            helperNote = "Only one speed mode can be active at a time",
            rows = listOf(
                RememberStateToggleRow(
                    key = "playback_speed_all_videos",
                    label = stringResource(R.string.rem_speed_all_videos),
                    checked = config.playbackSpeedAllVideos,
                    onToggle = { cur, enabled ->
                        cur.copy(
                            playbackSpeedAllVideos = enabled,
                            playbackSpeedPerFolder = if (enabled) false else cur.playbackSpeedPerFolder,
                            playbackSpeedPerVideo = if (enabled) false else cur.playbackSpeedPerVideo
                        )
                    }
                ),
                RememberStateToggleRow(
                    key = "playback_speed_per_folder",
                    label = stringResource(R.string.rem_speed_per_folder),
                    checked = config.playbackSpeedPerFolder,
                    onToggle = { cur, enabled ->
                        cur.copy(
                            playbackSpeedPerFolder = enabled,
                            playbackSpeedAllVideos = if (enabled) false else cur.playbackSpeedAllVideos,
                            playbackSpeedPerVideo = if (enabled) false else cur.playbackSpeedPerVideo
                        )
                    }
                ),
                RememberStateToggleRow(
                    key = "playback_speed_per_video",
                    label = stringResource(R.string.rem_speed_per_video),
                    checked = config.playbackSpeedPerVideo,
                    onToggle = { cur, enabled ->
                        cur.copy(
                            playbackSpeedPerVideo = enabled,
                            playbackSpeedAllVideos = if (enabled) false else cur.playbackSpeedAllVideos,
                            playbackSpeedPerFolder = if (enabled) false else cur.playbackSpeedPerFolder
                        )
                    }
                )
            )
        ),
        RememberStateSectionGroup(
            title = stringResource(R.string.rem_header_manual_zoom),
            helperNote = "Only one zoom mode can be active at a time",
            rows = listOf(
                RememberStateToggleRow(
                    key = "manual_zoom_all_videos",
                    label = stringResource(R.string.rem_zoom_all_videos),
                    checked = rememberManualZoomAllVideos,
                    onToggle = { cur, enabled ->
                        onSetRememberManualZoomAllVideos(enabled)
                        cur
                    }
                ),
                RememberStateToggleRow(
                    key = "manual_zoom_per_video",
                    label = stringResource(R.string.rem_zoom_per_video),
                    checked = rememberManualZoomPerVideo,
                    onToggle = { cur, enabled ->
                        onSetRememberManualZoomPerVideo(enabled)
                        cur
                    }
                )
            )
        ),
        RememberStateSectionGroup(
            title = stringResource(R.string.rem_header_display),
            rows = listOf(
                RememberStateToggleRow(
                    key = "aspect_ratio",
                    label = stringResource(R.string.tool_aspect_ratio),
                    checked = config.aspectRatio,
                    onToggle = { cur, enabled -> cur.copy(aspectRatio = enabled) }
                ),
                RememberStateToggleRow(
                    key = "screen_brightness",
                    label = stringResource(R.string.rem_screen_brightness),
                    checked = config.screenBrightness,
                    onToggle = { cur, enabled -> cur.copy(screenBrightness = enabled) }
                ),
                RememberStateToggleRow(
                    key = "night_mode",
                    label = stringResource(R.string.rem_night_mode),
                    checked = config.nightMode,
                    onToggle = { cur, enabled -> cur.copy(nightMode = enabled) }
                )
            )
        ),
        RememberStateSectionGroup(
            title = stringResource(R.string.rem_header_audio),
            rows = listOf(
                RememberStateToggleRow(
                    key = "audio_track",
                    label = stringResource(R.string.rem_audio_track),
                    checked = config.audioTrack,
                    onToggle = { cur, enabled -> cur.copy(audioTrack = enabled) }
                ),
                RememberStateToggleRow(
                    key = "equalizer",
                    label = stringResource(R.string.ribbon_equalizer),
                    checked = config.equalizer,
                    onToggle = { cur, enabled -> cur.copy(equalizer = enabled) }
                ),
                RememberStateToggleRow(
                    key = "mute",
                    label = stringResource(R.string.ribbon_mute),
                    checked = config.mute,
                    onToggle = { cur, enabled -> cur.copy(mute = enabled) }
                )
            )
        ),
        RememberStateSectionGroup(
            title = stringResource(R.string.rem_header_playback_queue),
            rows = listOf(
                RememberStateToggleRow(
                    key = "loop_mode",
                    label = stringResource(R.string.rem_loop_mode),
                    checked = config.loopMode,
                    onToggle = { cur, enabled -> cur.copy(loopMode = enabled) }
                ),
                RememberStateToggleRow(
                    key = "shuffle",
                    label = stringResource(R.string.action_shuffle),
                    checked = config.shuffle,
                    onToggle = { cur, enabled -> cur.copy(shuffle = enabled) }
                ),
                RememberStateToggleRow(
                    key = "ab_repeat",
                    label = stringResource(R.string.cd_ab_repeat),
                    checked = config.abRepeat,
                    onToggle = { cur, enabled -> cur.copy(abRepeat = enabled) }
                )
            )
        ),
        RememberStateSectionGroup(
            title = stringResource(R.string.rem_header_multitasking),
            rows = listOf(
                RememberStateToggleRow(
                    key = "background_play",
                    label = stringResource(R.string.rem_bg_play),
                    checked = config.backgroundPlay,
                    onToggle = { cur, enabled -> cur.copy(backgroundPlay = enabled) }
                ),
                RememberStateToggleRow(
                    key = "pip_mode",
                    label = stringResource(R.string.rem_pip_mode),
                    checked = config.pipMode,
                    onToggle = { cur, enabled -> cur.copy(pipMode = enabled) }
                )
            )
        )
    )

    val onyxTheme = LocalOnyxThemeState.current
    OnyxSettingsModalDialog(
        title = stringResource(R.string.player_remember_state_title),
        subtitle = stringResource(R.string.player_remember_state_subtitle),
        icon = Icons.Default.Build,
        iconTint = onyxTheme.accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "remember_state_dialog",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonTestTag = "remember_state_done_button",
        doneButtonColor = onyxTheme.accentColor
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            sections.forEach { section ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                    ) {
                        Text(
                            text = section.title,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = TextSecondary
                        )
                        if (section.helperNote != null) {
                            Text(
                                text = section.helperNote,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    section.rows.forEach { row ->
                        val isRowHighlighted = highlightedSettingId == "remember_state_${row.key}"
                        val applyToggle: (Boolean) -> Unit = { enabled ->
                            when (row.key) {
                                "manual_zoom_all_videos" -> onSetRememberManualZoomAllVideos(enabled)
                                "manual_zoom_per_video" -> onSetRememberManualZoomPerVideo(enabled)
                                else -> onUpdateConfig { current -> row.onToggle(current, enabled) }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                                .settingsHighlightPulse(
                                    isHighlighted = isRowHighlighted,
                                    accentColor = onyxTheme.accentColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { applyToggle(!row.checked) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("setting_remember_state_${row.key}")
                        ) {
                            Text(
                                text = row.label,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = TextPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            OnyxSwitch(
                                checked = row.checked,
                                onCheckedChange = applyToggle
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

private data class LanguagePickerEntry(
    val code: String,
    val title: String,
    val subtitle: String,
    val badge: String
)

@Composable
private fun OnyxLanguagePickerDialog(
    title: String,
    selectedCode: String,
    includeOffOption: Boolean,
    accentColor: Color,
    onSelectCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val pickerContext = LocalContext.current
    val localizedPickerCtx = remember(pickerContext) { OnyxLocaleManager.getLocalizedContext(pickerContext) }
    var query by remember { mutableStateOf("") }
    val normalizedSelected = selectedCode.trim().lowercase(Locale.US)
    val deviceLangLabel = remember { OnyxMediaLanguages.deviceLanguageDisplayName() }

    val allEntries = remember(includeOffOption, deviceLangLabel, localizedPickerCtx) {
        buildList {
            add(
                LanguagePickerEntry(
                    code = OnyxMediaLanguages.CODE_AUTO,
                    title = localizedPickerCtx.getString(R.string.lang_file_default_auto),
                    subtitle = localizedPickerCtx.getString(R.string.lang_file_default_auto_desc),
                    badge = localizedPickerCtx.getString(R.string.settings_badge_auto)
                )
            )
            if (includeOffOption) {
                add(
                    LanguagePickerEntry(
                        code = OnyxMediaLanguages.CODE_OFF,
                        title = localizedPickerCtx.getString(R.string.lang_off_disabled_default),
                        subtitle = localizedPickerCtx.getString(R.string.lang_off_disabled_desc),
                        badge = localizedPickerCtx.getString(R.string.settings_badge_off)
                    )
                )
            }
            add(
                LanguagePickerEntry(
                    code = OnyxMediaLanguages.CODE_SYSTEM,
                    title = localizedPickerCtx.getString(R.string.lang_device_language),
                    subtitle = localizedPickerCtx.getString(R.string.lang_follow_system_locale, deviceLangLabel),
                    badge = localizedPickerCtx.getString(R.string.settings_badge_sys)
                )
            )
            OnyxMediaLanguages.CURATED_LANGUAGES.forEach { lang ->
                add(
                    LanguagePickerEntry(
                        code = lang.code,
                        title = lang.displayName,
                        subtitle = lang.nativeName,
                        badge = lang.code.uppercase(Locale.US)
                    )
                )
            }
        }
    }

    val filteredEntries = remember(query, allEntries) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) {
            allEntries
        } else {
            allEntries.filter { entry ->
                entry.title.lowercase(Locale.US).contains(q) ||
                    entry.subtitle.lowercase(Locale.US).contains(q) ||
                    entry.code.lowercase(Locale.US).contains(q) ||
                    entry.badge.lowercase(Locale.US).contains(q)
            }
        }
    }

    OnyxSettingsModalDialog(
        title = title,
        subtitle = stringResource(R.string.lang_picker_subtitle),
        icon = Icons.Default.Language,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "language_picker_dialog",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonColor = accentColor,
        maxHeightCap = 640.dp
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.lang_picker_search_hint),
                        fontFamily = InterFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.cd_search_languages),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = onyxTheme.glassBorderColor,
                    focusedContainerColor = onyxTheme.glassSurfaceColor,
                    unfocusedContainerColor = onyxTheme.glassSurfaceColor,
                    cursorColor = accentColor
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("language_picker_search_input")
            )

            val keyedFilteredLanguages = remember(filteredEntries) {
                filteredEntries.withUniqueLazyKeys { it.code.ifEmpty { "auto_default" } }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                if (keyedFilteredLanguages.isEmpty()) {
                    item(key = "language_picker_empty", contentType = "language_picker_empty") {
                        Text(
                            text = stringResource(R.string.lang_picker_empty),
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 18.dp, horizontal = 8.dp)
                        )
                    }
                } else {
                    items(
                        items = keyedFilteredLanguages,
                        key = { it.second },
                        contentType = { "language_picker_row" }
                    ) { (entry, _) ->
                        val isSelected = normalizedSelected == entry.code
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .onyxModalRowSurface(
                                    selected = isSelected,
                                    accentColor = accentColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectCode(entry.code) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("language_option_${entry.code.ifEmpty { "auto" }}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.subtitle.isNotBlank() && entry.subtitle != entry.title) {
                                    Text(
                                        text = entry.subtitle,
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(onyxTheme.glassElevatedColor)
                                    .border(0.6.dp, onyxTheme.glassBorderColor, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = entry.badge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = if (isSelected) accentColor else TextSecondary
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = stringResource(R.string.label_selected),
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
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
private fun OnyxBackupImportConfirmDialog(
    backup: ParsedOnyxBackup,
    accentColor: Color,
    onImportAll: () -> Unit,
    onImportSettingsOnly: () -> Unit,
    onDismiss: () -> Unit
) {
    val exportedDateLabel = remember(backup.exportedAtMs) {
        if (backup.exportedAtMs > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(backup.exportedAtMs))
        } else {
            "Unknown date"
        }
    }

    OnyxSettingsModalDialog(
        title = stringResource(R.string.backup_import_modal_title),
        subtitle = stringResource(R.string.backup_import_schema_date, backup.schemaVersion, exportedDateLabel),
        icon = Icons.Default.Download,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "backup_import_confirm_dialog",
        doneButtonText = stringResource(R.string.action_cancel),
        doneButtonColor = TextSecondary
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.backup_import_settings_line, backup.settingsCount),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.backup_import_history_line, backup.historyCount),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = TextPrimary
                )
            }

            Text(
                text = stringResource(R.string.backup_import_privacy_note),
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = TextSecondary
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor)
                        .clickable { onImportAll() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("backup_import_all_button")
                ) {
                    Text(
                        text = stringResource(R.string.backup_import_both_btn),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = contrastContentColor(accentColor)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                        .clickable { onImportSettingsOnly() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("backup_import_settings_only_button")
                ) {
                    Text(
                        text = stringResource(R.string.backup_import_settings_only_btn),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = TextPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

// ============================================================================
// UNIFIED PLAYER NAVIGATION HUB TILE + HIGHLIGHT PULSE + SETTINGS SEARCH ENGINE
// ============================================================================

@Composable
private fun Modifier.settingsHighlightPulse(
    isHighlighted: Boolean,
    accentColor: Color,
    shape: Shape = RoundedCornerShape(14.dp)
): Modifier {
    val bgTint by animateColorAsState(
        targetValue = if (isHighlighted) accentColor.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(durationMillis = 320),
        label = "settings_highlight_bg"
    )
    val borderTint by animateColorAsState(
        targetValue = if (isHighlighted) accentColor.copy(alpha = 0.85f) else Color.Transparent,
        animationSpec = tween(durationMillis = 320),
        label = "settings_highlight_border"
    )
    return this
        .background(bgTint, shape)
        .then(
            if (borderTint.alpha > 0.01f) {
                Modifier.border(1.5.dp, borderTint, shape)
            } else {
                Modifier
            }
        )
}

@Composable
private fun PlayerNavigationHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tileShape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(tileShape)
            .background(NocturneCardElevated)
            .settingsHighlightPulse(
                isHighlighted = isHighlighted,
                accentColor = accentColor,
                shape = tileShape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = accentColor
        )
    }
}

enum class SettingsSearchAction {
    NAVIGATE,
    OPEN_VAULT
}

private data class HiddenFolderDisplayEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val bucketId: String?,
    val path: String?
)

private fun buildHiddenFolderDisplayEntries(
    context: android.content.Context,
    discoveredFolders: List<VideoFolder>,
    hiddenBucketIds: Set<String>,
    hiddenFolderPaths: Set<String>
): List<HiddenFolderDisplayEntry> {
    val entries = mutableListOf<HiddenFolderDisplayEntry>()
    val matchedBuckets = mutableSetOf<String>()
    val matchedNormalizedPaths = mutableSetOf<String>()
    val normalizedHiddenPaths = hiddenFolderPaths
        .map { it.trim().trimEnd('/').lowercase(java.util.Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()
    val internalStorageLabel = context.getString(R.string.storage_internal_storage)

    discoveredFolders.forEach { folder ->
        val normPath = folder.path.trim().trimEnd('/').lowercase(java.util.Locale.ROOT)
        val isHidden = folder.bucketId in hiddenBucketIds ||
            (normPath.isNotEmpty() && normPath in normalizedHiddenPaths)
        if (isHidden) {
            matchedBuckets.add(folder.bucketId)
            if (normPath.isNotEmpty()) matchedNormalizedPaths.add(normPath)
            val countLabel = context.resources.getQuantityString(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
            val readablePath = formatReadableStoragePath(folder.path, internalStorageLabel)
            val subtitle = if (readablePath.isNotEmpty()) {
                "$countLabel • $readablePath"
            } else {
                countLabel
            }
            entries.add(
                HiddenFolderDisplayEntry(
                    key = "folder_${folder.bucketId}_${normPath}",
                    title = folder.name.ifBlank { context.getString(R.string.label_folder_fallback) },
                    subtitle = subtitle,
                    bucketId = folder.bucketId,
                    path = folder.path.takeIf { it.isNotBlank() }
                )
            )
        }
    }

    hiddenFolderPaths.forEach { rawPath ->
        val trimmed = rawPath.trim().trimEnd('/')
        val norm = trimmed.lowercase(java.util.Locale.ROOT)
        if (trimmed.isNotEmpty() && norm !in matchedNormalizedPaths) {
            matchedNormalizedPaths.add(norm)
            val leafName = trimmed.substringAfterLast('/').ifBlank { trimmed }
            entries.add(
                HiddenFolderDisplayEntry(
                    key = "path_$norm",
                    title = leafName,
                    subtitle = formatReadableStoragePath(trimmed, internalStorageLabel),
                    bucketId = null,
                    path = trimmed
                )
            )
        }
    }

    hiddenBucketIds.forEach { bucketId ->
        if (bucketId.isNotBlank() && bucketId !in matchedBuckets) {
            entries.add(
                HiddenFolderDisplayEntry(
                    key = "bucket_$bucketId",
                    title = context.getString(R.string.label_hidden_folder),
                    subtitle = context.getString(R.string.label_bucket_id_format, bucketId),
                    bucketId = bucketId,
                    path = null
                )
            )
        }
    }

    return entries.sortedBy { it.title.lowercase(java.util.Locale.getDefault()) }
}

@Composable
private fun ListSwipeActionPickerDialog(
    title: String,
    subtitle: String,
    selectedAction: ListSwipeAction,
    accentColor: Color,
    onSelect: (ListSwipeAction) -> Unit,
    onDismiss: () -> Unit
) {
    OnyxSettingsModalDialog(
        title = title,
        subtitle = subtitle,
        icon = Icons.Default.SwapHoriz,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "list_swipe_action_picker_dialog",
        doneButtonText = stringResource(R.string.action_cancel),
        doneButtonColor = TextSecondary
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            ListSwipeAction.entries.forEach { action ->
                val isSelected = action == selectedAction
                val icon = when (action) {
                    ListSwipeAction.MOVE_TO_VAULT -> Icons.Default.Lock
                    ListSwipeAction.DELETE -> Icons.Default.DeleteOutline
                    ListSwipeAction.SHARE -> Icons.Default.Share
                    ListSwipeAction.RENAME -> Icons.Default.Edit
                    ListSwipeAction.INFO -> Icons.Default.Info
                    ListSwipeAction.OFF -> Icons.Default.Block
                }
                val iconTint = when {
                    action == ListSwipeAction.DELETE -> NocturneCoral
                    isSelected -> accentColor
                    else -> TextSecondary
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .onyxModalRowSurface(
                            selected = isSelected,
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(action) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("list_swipe_option_${action.name.lowercase(java.util.Locale.ROOT)}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = action.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.5.sp,
                            color = TextPrimary
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.label_selected),
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun FolderSwipeActionPickerDialog(
    title: String,
    subtitle: String,
    selectedAction: FolderSwipeAction,
    accentColor: Color,
    onSelect: (FolderSwipeAction) -> Unit,
    onDismiss: () -> Unit
) {
    OnyxSettingsModalDialog(
        title = title,
        subtitle = subtitle,
        icon = Icons.Default.Folder,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "folder_swipe_action_picker_dialog",
        doneButtonText = stringResource(R.string.action_cancel),
        doneButtonColor = TextSecondary
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            FolderSwipeAction.entries.forEach { action ->
                val isSelected = action == selectedAction
                val icon = when (action) {
                    FolderSwipeAction.PLAY -> Icons.Default.PlayArrow
                    FolderSwipeAction.HIDE -> Icons.Default.VisibilityOff
                    FolderSwipeAction.MARK_WATCHED -> Icons.Default.DoneAll
                    FolderSwipeAction.INFO -> Icons.Default.Info
                    FolderSwipeAction.OFF -> Icons.Default.Block
                }
                val iconTint = if (isSelected) accentColor else TextSecondary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .onyxModalRowSurface(
                            selected = isSelected,
                            accentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(action) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("folder_swipe_option_${action.name.lowercase(java.util.Locale.ROOT)}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = action.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.5.sp,
                            color = TextPrimary
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.label_selected),
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
internal fun ListSwipeGesturesEditorDialog(
    settings: NocturneGlobalSettings,
    discoveredFolders: List<VideoFolder>,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onOpenSwipeRightPicker: () -> Unit,
    onOpenSwipeLeftPicker: () -> Unit,
    onOpenFolderSwipeRightPicker: () -> Unit,
    onOpenFolderSwipeLeftPicker: () -> Unit,
    onUnhideFolder: (bucketId: String?, path: String?) -> Unit,
    onUnhideAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val swipesEnabled = settings.listSwipeGesturesEnabled
    val dialogBaseContext = LocalContext.current
    val localizedDialogContext = remember(dialogBaseContext) {
        OnyxLocaleManager.getLocalizedContext(dialogBaseContext)
    }
    val hiddenEntries = remember(
        localizedDialogContext,
        discoveredFolders,
        settings.hiddenFolderBucketIds,
        settings.hiddenFolderPaths
    ) {
        buildHiddenFolderDisplayEntries(
            context = localizedDialogContext,
            discoveredFolders = discoveredFolders,
            hiddenBucketIds = settings.hiddenFolderBucketIds,
            hiddenFolderPaths = settings.hiddenFolderPaths
        )
    }

    OnyxSettingsModalDialog(
        title = stringResource(R.string.player_list_swipe_title),
        subtitle = stringResource(R.string.player_list_swipe_subtitle),
        icon = Icons.Default.SwapHoriz,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "list_swipe_gestures_editor_dialog",
        closeButtonTestTag = "list_swipe_editor_close_button",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonTestTag = "list_swipe_editor_done_button",
        doneButtonColor = accentColor
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Master Switch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxModalRowSurface(shape = RoundedCornerShape(16.dp))
                    .clickable {
                        onUpdate { it.copy(listSwipeGesturesEnabled = !it.listSwipeGesturesEnabled) }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("setting_list_swipe_enabled_row")
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.swipe_enable_master_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.swipe_enable_master_desc),
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                }
                OnyxSwitch(
                    checked = swipesEnabled,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(listSwipeGesturesEnabled = checked) }
                    },
                    modifier = Modifier.testTag("setting_list_swipe_enabled_switch")
                )
            }

            // 2. Video Swipe Actions (dimmed & disabled when master switch is OFF)
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (swipesEnabled) 1f else 0.45f)
            ) {
                Text(
                    text = stringResource(R.string.swipe_header_video_actions),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                        .clickable(enabled = swipesEnabled) { onOpenSwipeRightPicker() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("setting_list_swipe_right_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.swipe_right_label),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = if (swipesEnabled) TextPrimary else TextSecondary
                        )
                        Text(
                            text = settings.videoSwipeRightAction.localizedLabel(),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = if (swipesEnabled) accentColor else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                        .clickable(enabled = swipesEnabled) { onOpenSwipeLeftPicker() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("setting_list_swipe_left_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.swipe_left_label),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = if (swipesEnabled) TextPrimary else TextSecondary
                        )
                        Text(
                            text = settings.videoSwipeLeftAction.localizedLabel(),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = if (swipesEnabled) accentColor else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }

            // 3. Per-Screen Toggles (dimmed & disabled when master switch is OFF)
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (swipesEnabled) 1f else 0.45f)
            ) {
                Text(
                    text = stringResource(R.string.swipe_header_per_screen),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onyxModalRowSurface(shape = RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SwipeScopeToggleRow(
                            title = stringResource(R.string.swipe_home_folders_title),
                            subtitle = stringResource(R.string.settings_folder_swipe_summary_format, settings.folderSwipeRightAction.localizedShortLabel(), settings.folderSwipeLeftAction.localizedShortLabel()),
                            checked = settings.swipeHomeFoldersEnabled,
                            enabled = swipesEnabled,
                            onCheckedChange = { checked ->
                                onUpdate { it.copy(swipeHomeFoldersEnabled = checked) }
                            },
                            testTag = "setting_swipe_home_folders_toggle"
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = swipesEnabled && settings.swipeHomeFoldersEnabled,
                            enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                            exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 2.dp)
                            ) {
                                FolderSwipeDirectionPill(
                                    directionLabel = "SWIPE RIGHT",
                                    actionLabel = settings.folderSwipeRightAction.localizedLabel(),
                                    accentColor = accentColor,
                                    onClick = onOpenFolderSwipeRightPicker,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setting_folder_swipe_right_button")
                                )
                                FolderSwipeDirectionPill(
                                    directionLabel = "SWIPE LEFT",
                                    actionLabel = settings.folderSwipeLeftAction.localizedLabel(),
                                    accentColor = accentColor,
                                    onClick = onOpenFolderSwipeLeftPicker,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setting_folder_swipe_left_button")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = onyxTheme.hairlineDividerColor, thickness = 0.5.dp)
                    SwipeScopeToggleRow(
                        title = stringResource(R.string.tab_history),
                        subtitle = stringResource(R.string.swipe_history_desc),
                        checked = settings.swipeHistoryEnabled,
                        enabled = swipesEnabled,
                        onCheckedChange = { checked ->
                            onUpdate { it.copy(swipeHistoryEnabled = checked) }
                        },
                        testTag = "setting_swipe_history_toggle"
                    )
                    HorizontalDivider(color = onyxTheme.hairlineDividerColor, thickness = 0.5.dp)
                    SwipeScopeToggleRow(
                        title = stringResource(R.string.tab_vault),
                        subtitle = stringResource(R.string.swipe_vault_desc),
                        checked = settings.swipeVaultEnabled,
                        enabled = swipesEnabled,
                        onCheckedChange = { checked ->
                            onUpdate { it.copy(swipeVaultEnabled = checked) }
                        },
                        testTag = "setting_swipe_vault_toggle"
                    )
                }
            }

            // 4. Hidden Folders Manager (ALWAYS enabled & full contrast, even when swipes are OFF)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.swipe_header_hidden_folders),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.sp,
                        color = TextSecondary
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (hiddenEntries.isNotEmpty()) {
                                    accentColor.copy(alpha = 0.16f)
                                } else {
                                    onyxTheme.glassElevatedColor
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_hidden_count_badge, hiddenEntries.size),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = if (hiddenEntries.isNotEmpty()) accentColor else TextSecondary
                        )
                    }
                }
                if (hiddenEntries.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.action_unhide_all),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = accentColor,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onUnhideAll() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("unhide_all_folders_button")
                    )
                }
            }

            if (hiddenEntries.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("hidden_folders_empty_state")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.swipe_hidden_folders_empty),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hidden_folders_list")
                ) {
                    hiddenEntries.forEach { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onyxModalRowSurface(shape = RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("hidden_folder_row_${entry.key}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Text(
                                    text = entry.title,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.subtitle,
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.14f else 0.18f))
                                    .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                                    .clickable { onUnhideFolder(entry.bucketId, entry.path) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("unhide_folder_button_${entry.key}")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_unhide),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (onyxTheme.isLightTheme) TextPrimary else accentColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun FolderSwipeDirectionPill(
    directionLabel: String,
    actionLabel: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .onyxModalRowSurface(shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = directionLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.7.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = actionLabel,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SwipeScopeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (enabled) TextPrimary else TextSecondary
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OnyxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

enum class SettingsSearchDialog {
    CONTROLS_GESTURES_HUB,
    LIST_SWIPE_GESTURES,
    FOLDER_WHITELIST,
    FILE_EXTENSIONS,
    ASPECT_RATIOS,
    REMEMBER_STATE,
    PREFERRED_AUDIO_LANG,
    PREFERRED_SUBTITLE_LANG
}

data class SettingsSearchItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val breadcrumb: String,
    val category: SettingsCategory,
    val keywords: List<String> = emptyList(),
    val dialog: SettingsSearchDialog? = null,
    val action: SettingsSearchAction = SettingsSearchAction.NAVIGATE,
    val isToggle: Boolean = false,
    @androidx.annotation.StringRes val titleRes: Int = 0,
    @androidx.annotation.StringRes val subtitleRes: Int = 0,
    @androidx.annotation.StringRes val breadcrumbRes: Int = 0
) {
    fun localizedTitle(context: android.content.Context): String =
        if (titleRes != 0) context.getString(titleRes) else title

    fun localizedSubtitle(context: android.content.Context): String =
        if (subtitleRes != 0) context.getString(subtitleRes) else subtitle

    fun localizedBreadcrumb(context: android.content.Context): String =
        if (breadcrumbRes != 0) context.getString(breadcrumbRes) else breadcrumb

    @Composable
    fun localizedTitle(): String =
        if (titleRes != 0) stringResource(titleRes) else title

    @Composable
    fun localizedSubtitle(): String =
        if (subtitleRes != 0) stringResource(subtitleRes) else subtitle

    @Composable
    fun localizedBreadcrumb(): String =
        if (breadcrumbRes != 0) stringResource(breadcrumbRes) else breadcrumb
}

data class SettingsSearchResultSelection(
    val id: String,
    val category: SettingsCategory,
    val dialog: SettingsSearchDialog? = null,
    val token: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnyxSettingsSearchOverlay(
    isVisible: Boolean,
    viewModel: NocturneViewModel,
    onDismiss: () -> Unit,
    onSelectItem: (SettingsSearchItem) -> Unit
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing))
    ) {
        val context = LocalContext.current
        val globalSettings by viewModel.globalSettings.collectAsState()
        val localizedContext = remember(context) {
            OnyxLocaleManager.getLocalizedContext(context)
        }
        val prefs = remember(context) { NocturnePrefs(context.applicationContext) }
        val gestureConfig by viewModel.gestureConfig.collectAsState()
        val subtitleCustomization by viewModel.subtitleCustomization.collectAsState()
        val volumeBoostEnabled by viewModel.playerEngine.isVolumeBoostEnabled.collectAsState()
        val showHiddenFolders by viewModel.showHiddenFolders.collectAsState()
        val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsState()
        val onyxTheme = LocalOnyxThemeState.current
        val accentColor = onyxTheme.accentColor
        val isLight = onyxTheme.isLightTheme
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val focusRequester = remember { FocusRequester() }
        var query by remember { mutableStateOf("") }
        var recentSearches by remember { mutableStateOf(prefs.getRecentSettingsSearches()) }
        var hasDismissedOrSelected by remember { mutableStateOf(false) }
        val recordRecentSearch: (String) -> Unit = { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                recentSearches = prefs.addRecentSettingsSearch(trimmed)
            }
        }

        val results = remember(query, localizedContext) {
            searchSettingsRegistry(
                rawQuery = query,
                context = localizedContext
            )
        }

        LaunchedEffect(isVisible) {
            if (isVisible) {
                hasDismissedOrSelected = false
                query = ""
                recentSearches = prefs.getRecentSettingsSearches()
                delay(60L)
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
            }
        }

        BackHandler(enabled = isVisible) {
            if (!hasDismissedOrSelected) {
                hasDismissedOrSelected = true
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
                onDismiss()
            }
        }

        val composeNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val effectiveBottomInset = maxOf(composeNavBottom, maxOf(imeBottom, 28.dp))
        val finalBottomClearance = effectiveBottomInset + 36.dp
        val overlayInteractionSource = remember { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(onyxTheme.canvasBackgroundBrush)
                .testTag("settings_search_overlay")
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = overlayInteractionSource,
                        indication = null,
                        onClick = {}
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
            // Top Search Bar Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = {
                        if (!hasDismissedOrSelected) {
                            hasDismissedOrSelected = true
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                        .testTag("settings_search_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_search_close_cd),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .onyxGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.settings_search_placeholder),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 15.sp,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val handleKeyboardSubmit = {
                            if (query.trim().isNotBlank()) {
                                recordRecentSearch(query)
                            }
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = TextPrimary
                            ),
                            cursorBrush = SolidColor(accentColor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { handleKeyboardSubmit() },
                                onDone = { handleKeyboardSubmit() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("settings_search_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("settings_search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.settings_search_clear_cd),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = onyxTheme.glassBorderColor.copy(alpha = 0.45f),
                thickness = 0.6.dp
            )

            when {
                query.isBlank() -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 18.dp,
                            end = 16.dp,
                            bottom = finalBottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (recentSearches.isNotEmpty()) {
                            item(key = "settings_recent_searches") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_search_recent_header),
                                            fontFamily = if (onyxTheme.isMaterialExpressive) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                                            fontWeight = if (onyxTheme.isMaterialExpressive) FontWeight.SemiBold else FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else accentColor
                                        )
                                        Text(
                                            text = stringResource(R.string.action_clear),
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = TextSecondary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    prefs.clearRecentSettingsSearches()
                                                    recentSearches = emptyList()
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                .testTag("settings_recent_searches_clear")
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        recentSearches.forEach { recent ->
                                            val chipBg = if (onyxTheme.isMaterialExpressive) {
                                                m3eSettingsUnselectedChipBg(onyxTheme)
                                            } else if (isLight) Color(0xFFEBF0F7) else NocturneCardElevated
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(chipBg)
                                                    .then(
                                                        if (onyxTheme.isMaterialExpressive) Modifier
                                                        else Modifier.border(0.9.dp, onyxTheme.glassBorderColor, CircleShape)
                                                    )
                                                    .clickable {
                                                        query = recent
                                                        recordRecentSearch(recent)
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                                                    .testTag("settings_recent_chip_${recent.lowercase(java.util.Locale.ROOT).replace(" ", "_")}")
                                            ) {
                                                Text(
                                                    text = recent,
                                                    fontFamily = SpaceGroteskFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                    color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurface else TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "settings_quick_searches") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_search_quick_header),
                                    fontFamily = if (onyxTheme.isMaterialExpressive) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                                    fontWeight = if (onyxTheme.isMaterialExpressive) FontWeight.SemiBold else FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else accentColor
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SETTINGS_SEARCH_SUGGESTION_RES.forEachIndexed { idx, chipRes ->
                                        val chip = stringResource(chipRes)
                                        val englishKey = SETTINGS_SEARCH_SUGGESTIONS.getOrElse(idx) { chip }
                                        val chipBg = if (onyxTheme.isMaterialExpressive) {
                                            m3eSettingsUnselectedChipBg(onyxTheme)
                                        } else if (isLight) Color(0xFFEBF0F7) else NocturneCardElevated
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(chipBg)
                                                .then(
                                                    if (onyxTheme.isMaterialExpressive) Modifier
                                                    else Modifier.border(0.9.dp, onyxTheme.glassBorderColor, CircleShape)
                                                )
                                                .clickable {
                                                    query = chip
                                                    recordRecentSearch(chip)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                                .testTag("settings_search_chip_${englishKey.lowercase(Locale.ROOT).replace(" ", "_")}")
                                        ) {
                                            OnyxAutoSizeText(
                                                text = chip,
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                maxFontSize = 12.5.sp,
                                                minFontSize = 10.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurface else TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                results.isEmpty() -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(
                                start = 32.dp,
                                top = 32.dp,
                                end = 32.dp,
                                bottom = 32.dp + effectiveBottomInset
                            )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_search_no_results_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.settings_search_no_results_desc),
                                fontSize = 12.5.sp,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (onyxTheme.isMaterialExpressive) onyxTheme.m3SecondaryContainer
                                        else accentColor.copy(alpha = 0.16f)
                                    )
                                    .then(
                                        if (onyxTheme.isMaterialExpressive) Modifier
                                        else Modifier.border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                                    )
                                    .clickable { query = "" }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_clear_search),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSecondaryContainer else accentColor
                                )
                            }
                        }
                    }
                }

                else -> {
                    val keyedSearchResults = remember(results) {
                        results.withUniqueLazyKeys { it.id }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 14.dp,
                            end = 16.dp,
                            bottom = finalBottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("settings_search_results_list")
                    ) {
                        item(key = "settings_search_count", contentType = "settings_search_count") {
                            Text(
                                text = androidx.compose.ui.res.pluralStringResource(
                                    R.plurals.settings_search_results_count,
                                    results.size,
                                    results.size
                                ),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TextMuted,
                                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(
                            items = keyedSearchResults,
                            key = { it.second },
                            contentType = { "settings_search_result_row" }
                        ) { (item, _) ->
                            val toggleBinding = if (item.isToggle) {
                                resolveSettingsSearchToggleBinding(
                                    itemId = item.id,
                                    viewModel = viewModel,
                                    globalSettings = globalSettings,
                                    gestureConfig = gestureConfig,
                                    subtitleCustomization = subtitleCustomization,
                                    volumeBoostEnabled = volumeBoostEnabled,
                                    showHiddenFolders = showHiddenFolders,
                                    autoCheckUpdates = autoCheckUpdates
                                )
                            } else {
                                null
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onyxGlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        theme = onyxTheme,
                                        useLiveBackdropBlur = false
                                    )
                                    .clickable {
                                        if (toggleBinding != null) {
                                            recordRecentSearch(query)
                                            toggleBinding.onToggle(!toggleBinding.checked)
                                        } else if (!hasDismissedOrSelected) {
                                            hasDismissedOrSelected = true
                                            recordRecentSearch(query)
                                            keyboardController?.hide()
                                            focusManager.clearFocus(force = true)
                                            onSelectItem(item)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_search_result_${item.id}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = item.localizedTitle(),
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.localizedBreadcrumb(),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else accentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.localizedSubtitle(),
                                        fontSize = 11.5.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                if (toggleBinding != null) {
                                    OnyxSwitch(
                                        checked = toggleBinding.checked,
                                        onCheckedChange = { enabled ->
                                            recordRecentSearch(query)
                                            toggleBinding.onToggle(enabled)
                                        },
                                        modifier = Modifier.testTag("settings_search_toggle_${item.id}")
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(20.dp)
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

