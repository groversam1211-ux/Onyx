package com.example.ui.player

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.NocturnePrefs
import com.example.model.withUniqueLazyKeys
import com.example.player.OnlineSubtitleDownloadResult
import com.example.player.OnlineSubtitleManager
import com.example.player.OnlineSubtitleOutcome
import com.example.player.OnlineSubtitleResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSubtitleSearchRightDrawer(
    videoTitle: String,
    videoUri: Uri?,
    accentColor: Color,
    prefs: NocturnePrefs,
    onlineSubtitleManager: OnlineSubtitleManager,
    onSubtitleDownloaded: (OnlineSubtitleDownloadResult) -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    val initialQuery = remember(videoTitle) {
        onlineSubtitleManager.cleanFilenameForSearch(videoTitle)
    }

    var searchQuery by remember(videoTitle) { mutableStateOf(initialQuery) }
    var selectedLangCode by remember { mutableStateOf(prefs.openSubtitlesDefaultLanguage) }
    var showLanguagePicker by remember { mutableStateOf(false) }

    var hasApiKey by remember { mutableStateOf(onlineSubtitleManager.hasConfiguredApiKey()) }
    var inlineApiKeyInput by remember { mutableStateOf(prefs.openSubtitlesApiKey) }
    var showApiKeyText by remember { mutableStateOf(false) }

    var isSearching by remember { mutableStateOf(false) }
    var hasSearchedOnce by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<OnlineSubtitleResult>>(emptyList()) }
    var activeHashFound by remember { mutableStateOf(false) }

    var downloadingFileId by remember { mutableStateOf<Int?>(null) }
    var remainingDownloads by remember { mutableIntStateOf(prefs.openSubtitlesRemainingDownloads) }

    fun triggerSearch(
        overrideQuery: String = searchQuery,
        overrideLang: String = selectedLangCode,
        includeMovieHash: Boolean = overrideQuery.trim().equals(initialQuery.trim(), ignoreCase = true)
    ) {
        if (!onlineSubtitleManager.hasConfiguredApiKey()) {
            hasApiKey = false
            return
        }
        hasApiKey = true
        keyboardController?.hide()
        scope.launch {
            isSearching = true
            searchError = null
            when (val outcome = onlineSubtitleManager.searchSubtitles(
                query = overrideQuery,
                languageCode = overrideLang,
                videoUri = videoUri,
                includeMovieHash = includeMovieHash,
                originalFilename = videoTitle
            )) {
                is OnlineSubtitleOutcome.Success -> {
                    results = outcome.data.results
                    activeHashFound = !outcome.data.movieHash.isNullOrEmpty()
                    hasSearchedOnce = true
                }
                is OnlineSubtitleOutcome.Error -> {
                    searchError = outcome.message
                    hasSearchedOnce = true
                }
            }
            isSearching = false
        }
    }

    // Auto-run initial search immediately when an effective API key (custom or built-in) is available
    LaunchedEffect(videoTitle, videoUri) {
        val effectiveKeyAvailable = onlineSubtitleManager.hasConfiguredApiKey()
        hasApiKey = effectiveKeyAvailable
        if (effectiveKeyAvailable) {
            triggerSearch(initialQuery, selectedLangCode, includeMovieHash = true)
        }
    }

    val activeLangOption = remember(selectedLangCode) {
        OnlineSubtitleManager.languageOptionForCode(selectedLangCode)
    }

    PlayerFloatingSideTile(
        title = stringResource(R.string.online_sub_title),
        icon = Icons.Default.CloudDownload,
        onClose = onClose,
        useLazyContainer = true,
        headerTrailingContent = {
            if (remainingDownloads >= 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.online_sub_downloads_left, remainingDownloads, remainingDownloads),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (remainingDownloads > 0) NocturneEmerald else NocturneCoral
                    )
                }
            }
        },
        modifier = Modifier.testTag("online_subtitle_search_drawer")
    ) {
        // 1. Search Bar + Language Selector Chip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.online_sub_search_hint),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                },
                textStyle = TextStyle(
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    color = TextPrimary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { triggerSearch() }
                ),
                trailingIcon = {
                    IconButton(
                        onClick = { triggerSearch() },
                        enabled = !isSearching && hasApiKey,
                        modifier = Modifier.testTag("online_sub_search_go_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search_subtitles),
                            tint = if (hasApiKey) accentColor else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                    focusedContainerColor = Color.White.copy(alpha = 0.08f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                    cursorColor = accentColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("online_sub_search_input")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Language Chip Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable { showLanguagePicker = !showLanguagePicker }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
                    .testTag("online_sub_language_chip")
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = stringResource(R.string.cd_subtitle_language),
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = activeLangOption.displayName,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = TextPrimary
                )
                Icon(
                    imageVector = if (showLanguagePicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = stringResource(R.string.cd_toggle_language_picker),
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(15.dp)
                )
            }

            if (activeHashFound) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NocturneEmerald.copy(alpha = 0.16f))
                        .border(0.6.dp, NocturneEmerald.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.online_sub_hash_ready),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = NocturneEmerald
                    )
                }
            }
        }

        // Expandable Language Quick Picker
        AnimatedVisibility(visible = showLanguagePicker) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                OnlineSubtitleManager.SUPPORTED_LANGUAGES.forEach { option ->
                    val isSelected = option.code.equals(selectedLangCode, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isSelected) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.6.dp,
                                color = if (isSelected) accentColor else Color.White.copy(alpha = 0.18f),
                                shape = CircleShape
                            )
                            .clickable {
                                selectedLangCode = option.code
                                prefs.openSubtitlesDefaultLanguage = option.code
                                showLanguagePicker = false
                                if (hasApiKey) {
                                    triggerSearch(searchQuery, option.code)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("online_sub_lang_${option.shortLabel.lowercase(Locale.ROOT)}")
                    ) {
                        Text(
                            text = option.displayName,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.80f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Inline API Key Setup Prompt (when not configured yet)
        if (!hasApiKey) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .testTag("online_sub_api_key_prompt")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.online_sub_api_key_required),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.online_sub_api_key_help),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = inlineApiKeyInput,
                    onValueChange = { inlineApiKeyInput = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.online_sub_paste_api_key),
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.45f)
                        )
                    },
                    visualTransformation = if (showApiKeyText) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showApiKeyText = !showApiKeyText }) {
                            Icon(
                                imageVector = if (showApiKeyText) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(if (showApiKeyText) R.string.cd_hide_api_key else R.string.cd_show_api_key),
                                tint = Color.White.copy(alpha = 0.70f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                        focusedContainerColor = Color.Black.copy(alpha = 0.25f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.18f),
                        cursorColor = accentColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("online_sub_inline_api_key_input")
                )
                val canSaveKey = inlineApiKeyInput.trim().isNotEmpty()
                val enabledLabelColor = contrastContentColor(accentColor)
                val disabledLabelColor = Color.White.copy(alpha = 0.88f)
                Button(
                    onClick = {
                        val trimmed = inlineApiKeyInput.trim()
                        if (trimmed.isNotEmpty()) {
                            prefs.openSubtitlesApiKey = trimmed
                            hasApiKey = true
                            triggerSearch(searchQuery, selectedLangCode)
                        }
                    },
                    enabled = canSaveKey,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = enabledLabelColor,
                        disabledContainerColor = Color.White.copy(alpha = 0.16f),
                        disabledContentColor = disabledLabelColor
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("online_sub_save_and_search_button")
                ) {
                    Text(
                        text = stringResource(R.string.online_sub_save_and_search),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (canSaveKey) enabledLabelColor else disabledLabelColor
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            return@PlayerFloatingSideTile
        }

        // 3. Error Banner
        if (searchError != null) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NocturneCoral.copy(alpha = 0.15f))
                    .border(0.7.dp, NocturneCoral.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = searchError.orEmpty(),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = Color(0xFFFFD4D0)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.action_retry),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = accentColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { triggerSearch() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    Text(
                        text = stringResource(R.string.online_sub_change_api_key),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { hasApiKey = false }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // 4. Loading / Empty / Results List
        when {
            isSearching -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = accentColor,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(R.string.online_sub_searching),
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            results.isEmpty() && hasSearchedOnce && searchError == null -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.online_sub_empty_results, searchQuery),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            else -> {
                val keyedResults = remember(results) {
                    results.withUniqueLazyKeys { "${it.subtitleId}_${it.fileId}" }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(
                        items = keyedResults,
                        key = { it.second }
                    ) { (item, _) ->
                        val isRowDownloading = downloadingFileId == item.fileId
                        val rowShape = RoundedCornerShape(12.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(
                                    if (item.isHashMatch) {
                                        NocturneEmerald.copy(alpha = 0.12f)
                                    } else {
                                        Color.White.copy(alpha = 0.06f)
                                    }
                                )
                                .border(
                                    width = if (item.isHashMatch) 1.dp else 0.6.dp,
                                    color = if (item.isHashMatch) {
                                        NocturneEmerald.copy(alpha = 0.55f)
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    shape = rowShape
                                )
                                .clickable(enabled = downloadingFileId == null) {
                                    scope.launch {
                                        downloadingFileId = item.fileId
                                        searchError = null
                                        val key = videoUri?.toString()?.takeIf { it.isNotBlank() } ?: videoTitle
                                        when (val dl = onlineSubtitleManager.downloadSubtitle(item, key)) {
                                            is OnlineSubtitleOutcome.Success -> {
                                                dl.data.remaining?.let { remainingDownloads = it }
                                                downloadingFileId = null
                                                onSubtitleDownloaded(dl.data)
                                            }
                                            is OnlineSubtitleOutcome.Error -> {
                                                remainingDownloads = prefs.openSubtitlesRemainingDownloads
                                                searchError = dl.message
                                                downloadingFileId = null
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 11.dp, vertical = 10.dp)
                                .testTag("online_sub_result_${item.fileId}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = item.release.ifBlank { item.fileName },
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (item.isHashMatch) {
                                        OnlineSubBadgePill(
                                            text = stringResource(R.string.online_sub_exact_match),
                                            fg = NocturneEmerald,
                                            bg = NocturneEmerald.copy(alpha = 0.22f)
                                        )
                                    }
                                    OnlineSubBadgePill(
                                        text = item.language.uppercase(Locale.ROOT),
                                        fg = NocturneCyan,
                                        bg = NocturneCyan.copy(alpha = 0.18f)
                                    )
                                    if (item.hearingImpaired) {
                                        OnlineSubBadgePill(
                                            text = "HI",
                                            fg = NocturneAmber,
                                            bg = NocturneAmber.copy(alpha = 0.20f)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.online_sub_dl_count_format, formatCompactCount(item.downloadCount)),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = TextSecondary
                                    )
                                    if (item.rating > 0.0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = NocturneAmber,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.1f", item.rating),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                            ) {
                                if (isRowDownloading) {
                                    CircularProgressIndicator(
                                        color = accentColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = stringResource(R.string.cd_download_subtitle),
                                        tint = accentColor,
                                        modifier = Modifier.size(17.dp)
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
private fun OnlineSubBadgePill(
    text: String,
    fg: Color,
    bg: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .border(0.6.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = fg,
            maxLines = 1
        )
    }
}

private fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1_000f)
        else -> count.toString()
    }
}
