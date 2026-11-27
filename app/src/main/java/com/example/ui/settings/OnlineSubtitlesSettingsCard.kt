package com.example.ui.settings

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NocturnePrefs
import com.example.player.OnlineSubtitleManager
import com.example.player.OnlineSubtitleOutcome
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSubtitlesSettingsContent(
    prefs: NocturnePrefs,
    onlineSubtitleManager: OnlineSubtitleManager,
    accentColor: Color
) {
    val onyxTheme = LocalOnyxThemeState.current
    val scope = rememberCoroutineScope()

    val primaryTextColor = if (onyxTheme.isLightTheme) Color(0xFF14171F) else TextPrimary
    val secondaryTextColor = if (onyxTheme.isLightTheme) Color(0xFF525A69) else TextSecondary
    val fieldBgColor = if (onyxTheme.isLightTheme) Color(0xFFF3F6FA) else NocturneCardElevated
    val fieldBorderColor = if (onyxTheme.isLightTheme) Color(0x26111318) else NocturneBorder

    var apiKey by remember { mutableStateOf(prefs.openSubtitlesApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var apiKeySavedNotice by remember { mutableStateOf(false) }

    var defaultLangCode by remember { mutableStateOf(prefs.openSubtitlesDefaultLanguage) }
    var showLangSelector by remember { mutableStateOf(false) }

    var isLoggedIn by remember { mutableStateOf(onlineSubtitleManager.isLoggedIn()) }
    var username by remember { mutableStateOf(prefs.openSubtitlesUsername) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var allowedDownloads by remember { mutableIntStateOf(prefs.openSubtitlesAllowedDownloads) }
    var remainingDownloads by remember { mutableIntStateOf(prefs.openSubtitlesRemainingDownloads) }
    var userLevel by remember { mutableStateOf(prefs.openSubtitlesUserLevel) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authStatusMessage by remember { mutableStateOf<String?>(null) }
    var authIsError by remember { mutableStateOf(false) }

    var isAccountExpanded by remember { mutableStateOf(false) }
    var isAdvancedExpanded by remember { mutableStateOf(false) }

    val selectedLangOption = remember(defaultLangCode) {
        OnlineSubtitleManager.languageOptionForCode(defaultLangCode)
    }
    val hasBuiltInKey = remember { onlineSubtitleManager.hasBuiltInApiKey() }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_online_subtitles_card")
    ) {
        // 1. Default Online Subtitle Language Selector (always visible at top)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(fieldBgColor)
                    .border(0.8.dp, fieldBorderColor, RoundedCornerShape(12.dp))
                    .clickable { showLangSelector = !showLangSelector }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_os_default_language_row")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Default Online Subtitle Language",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = primaryTextColor
                        )
                        val langLabel = if (selectedLangOption.code.isEmpty()) {
                            selectedLangOption.displayName
                        } else {
                            "${selectedLangOption.displayName} (${selectedLangOption.code})"
                        }
                        Text(
                            text = langLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = accentColor
                        )
                    }
                }
                Icon(
                    imageVector = if (showLangSelector) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Choose Language",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = showLangSelector) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnlineSubtitleManager.SUPPORTED_LANGUAGES.forEach { option ->
                        val isSelected = option.code.equals(defaultLangCode, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        if (onyxTheme.isLightTheme) accentColor else accentColor.copy(alpha = 0.24f)
                                    } else {
                                        fieldBgColor
                                    }
                                )
                                .border(
                                    width = if (isSelected) 1.dp else 0.7.dp,
                                    color = if (isSelected) accentColor else fieldBorderColor,
                                    shape = CircleShape
                                )
                                .clickable {
                                    defaultLangCode = option.code
                                    prefs.openSubtitlesDefaultLanguage = option.code
                                    showLangSelector = false
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("settings_os_lang_${option.shortLabel.lowercase(Locale.ROOT)}")
                        ) {
                            val chipLabel = if (option.code.isEmpty()) {
                                option.displayName
                            } else {
                                "${option.displayName} (${option.shortLabel.lowercase(Locale.ROOT)})"
                            }
                            Text(
                                text = chipLabel,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (isSelected && onyxTheme.isLightTheme) {
                                    contrastContentColor(accentColor)
                                } else {
                                    primaryTextColor
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. OpenSubtitles Account (Optional) — collapsed by default
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(fieldBgColor)
                    .border(0.8.dp, fieldBorderColor, RoundedCornerShape(12.dp))
                    .clickable { isAccountExpanded = !isAccountExpanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_os_account_expand_row")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isLoggedIn) Icons.Default.CheckCircle else Icons.Default.Person,
                        contentDescription = null,
                        tint = if (isLoggedIn) NocturneEmerald else accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "OpenSubtitles Account (Optional)",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = primaryTextColor
                        )
                        val accountSummary = if (isLoggedIn) {
                            "Signed in as ${username.ifBlank { prefs.openSubtitlesUsername }}"
                        } else {
                            "Not signed in • Free account increases limit to 20/day"
                        }
                        Text(
                            text = accountSummary,
                            fontSize = 11.sp,
                            color = if (isLoggedIn) NocturneEmerald else secondaryTextColor
                        )
                    }
                }
                Icon(
                    imageVector = if (isAccountExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isAccountExpanded) "Collapse Account" else "Expand Account",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isAccountExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                ) {
                    if (isLoggedIn) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NocturneEmerald.copy(alpha = if (onyxTheme.isLightTheme) 0.10f else 0.14f))
                                .border(0.8.dp, NocturneEmerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_os_signed_in_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Signed In",
                                    tint = NocturneEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Signed in as ${username.ifBlank { prefs.openSubtitlesUsername }}",
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = primaryTextColor
                                    )
                                    val quotaLine = buildString {
                                        if (userLevel.isNotBlank()) {
                                            append(userLevel)
                                            append(" • ")
                                        }
                                        if (allowedDownloads > 0) {
                                            append("$allowedDownloads/day quota")
                                        } else {
                                            append("Account active")
                                        }
                                        if (remainingDownloads >= 0) {
                                            append(" ($remainingDownloads left)")
                                        }
                                    }
                                    Text(
                                        text = quotaLine,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = secondaryTextColor
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    onlineSubtitleManager.signOut()
                                    isLoggedIn = false
                                    password = ""
                                    allowedDownloads = -1
                                    remainingDownloads = -1
                                    userLevel = ""
                                    authStatusMessage = "Signed out of OpenSubtitles."
                                    authIsError = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("settings_os_sign_out_button")
                            ) {
                                Text(
                                    text = "Sign Out",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = NocturneCoral
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "OpenSubtitles Username",
                                    fontSize = 13.sp,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            textStyle = TextStyle(
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 13.sp,
                                color = primaryTextColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = fieldBorderColor,
                                focusedContainerColor = fieldBgColor,
                                unfocusedContainerColor = fieldBgColor,
                                cursorColor = accentColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_os_username_field")
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "Password",
                                    fontSize = 13.sp,
                                    color = secondaryTextColor.copy(alpha = 0.7f)
                                )
                            },
                            visualTransformation = if (showPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showPassword) "Hide Password" else "Show Password",
                                        tint = secondaryTextColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            textStyle = TextStyle(
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 13.sp,
                                color = primaryTextColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = fieldBorderColor,
                                focusedContainerColor = fieldBgColor,
                                unfocusedContainerColor = fieldBgColor,
                                cursorColor = accentColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_os_password_field")
                        )

                        Button(
                            onClick = {
                                prefs.openSubtitlesApiKey = apiKey.trim()
                                scope.launch {
                                    isSigningIn = true
                                    authStatusMessage = null
                                    authIsError = false
                                    when (val res = onlineSubtitleManager.login(
                                        username = username,
                                        password = password,
                                        explicitApiKey = apiKey.trim().ifEmpty { null }
                                    )) {
                                        is OnlineSubtitleOutcome.Success -> {
                                            isLoggedIn = true
                                            password = ""
                                            allowedDownloads = res.data.allowedDownloads
                                            userLevel = res.data.userLevel
                                            authStatusMessage = "Signed in (${res.data.allowedDownloads} downloads/day)."
                                            authIsError = false
                                        }
                                        is OnlineSubtitleOutcome.Error -> {
                                            authStatusMessage = res.message
                                            authIsError = true
                                        }
                                    }
                                    isSigningIn = false
                                }
                            },
                            enabled = !isSigningIn && username.trim().isNotEmpty() && password.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = contrastContentColor(accentColor)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_os_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    color = contrastContentColor(accentColor),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Signing In...",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            } else {
                                Text(
                                    text = "Sign In to OpenSubtitles",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    if (!authStatusMessage.isNullOrBlank()) {
                        Text(
                            text = authStatusMessage.orEmpty(),
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = if (authIsError) NocturneCoral else NocturneEmerald
                        )
                    }
                }
            }
        }

        // 3. Advanced (Custom OpenSubtitles API Key Override) — collapsed by default
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(fieldBgColor)
                    .border(0.8.dp, fieldBorderColor, RoundedCornerShape(12.dp))
                    .clickable { isAdvancedExpanded = !isAdvancedExpanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_os_advanced_expand_row")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Advanced",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = primaryTextColor
                        )
                        val advancedSummary = when {
                            apiKey.trim().isNotEmpty() -> "Custom API key active • Override configured"
                            hasBuiltInKey -> "Built-in key active • Custom API key override"
                            else -> "Custom API key override"
                        }
                        Text(
                            text = advancedSummary,
                            fontSize = 11.sp,
                            color = secondaryTextColor
                        )
                    }
                }
                Icon(
                    imageVector = if (isAdvancedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isAdvancedExpanded) "Collapse Advanced" else "Expand Advanced",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isAdvancedExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Custom OpenSubtitles API Key",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = primaryTextColor
                        )
                        if (apiKeySavedNotice) {
                            Text(
                                text = "Saved",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = NocturneEmerald
                            )
                        } else if (hasBuiltInKey && apiKey.trim().isEmpty()) {
                            Text(
                                text = "Built-in Active",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = NocturneEmerald
                            )
                        }
                    }

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { newVal ->
                            apiKey = newVal
                            prefs.openSubtitlesApiKey = newVal
                            apiKeySavedNotice = newVal.trim().isNotEmpty()
                        },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (hasBuiltInKey) {
                                    "Optional — leave blank to use built-in key"
                                } else {
                                    "Enter your OpenSubtitles API Key"
                                },
                                fontSize = 13.sp,
                                color = secondaryTextColor.copy(alpha = 0.7f)
                            )
                        },
                        visualTransformation = if (showApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showApiKey = !showApiKey },
                                modifier = Modifier.testTag("toggle_os_api_key_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showApiKey) "Hide API Key" else "Show API Key",
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            color = primaryTextColor
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = fieldBorderColor,
                            focusedContainerColor = fieldBgColor,
                            unfocusedContainerColor = fieldBgColor,
                            cursorColor = accentColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_os_api_key_field")
                    )

                    Text(
                        text = if (hasBuiltInKey) {
                            "Built-in OpenSubtitles key is active. Optionally enter your own key from opensubtitles.com -> API Consumers to override it."
                        } else {
                            "Free key from opensubtitles.com -> API Consumers; enable Anonymous Downloads for 5/day without login."
                        },
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = secondaryTextColor
                    )
                }
            }
        }
    }
}
