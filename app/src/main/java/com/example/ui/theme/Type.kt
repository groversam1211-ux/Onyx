package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.locale.ScriptProfile
import com.example.model.AppFontPreset
import java.util.Locale

/**
 * Immutable bundled FontFamily instances mapped strictly 1:1 to their native static weights:
 * - Roboto: Apache License 2.0 (standard normal-width Android Roboto for Slot #1 Default)
 * - Onyx Dune, Plus Jakarta Sans, Space Grotesk, Sora, JetBrains Mono, Inter: SIL OFL 1.1
 * Zero artificial thickening, faux-bolding, or upward weight shifting.
 */
val RawRobotoFontFamily: FontFamily = FontFamily(
    Font(R.font.roboto, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_semibold, FontWeight.SemiBold),
    Font(R.font.roboto_bold, FontWeight.Bold)
)

val RawOnyxDuneFontFamily: FontFamily = FontFamily(
    Font(R.font.onyx_dune, FontWeight.Normal),
    Font(R.font.onyx_dune, FontWeight.Medium),
    Font(R.font.onyx_dune, FontWeight.SemiBold),
    Font(R.font.onyx_dune, FontWeight.Bold)
)

val RawPlusJakartaSansFontFamily: FontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

val RawSpaceGroteskFontFamily: FontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold)
)

val RawSoraFontFamily: FontFamily = FontFamily(
    Font(R.font.sora, FontWeight.Normal),
    Font(R.font.sora_medium, FontWeight.Medium),
    Font(R.font.sora_semibold, FontWeight.SemiBold),
    Font(R.font.sora_bold, FontWeight.Bold)
)

val RawJetBrainsMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

val RawInterFontFamily: FontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

fun resolveBuiltInFontFamily(preset: AppFontPreset): FontFamily = when (preset) {
    AppFontPreset.DEFAULT -> RawRobotoFontFamily
    AppFontPreset.DEVICE_FONT -> FontFamily.Default
    AppFontPreset.ONYX_DUNE -> RawOnyxDuneFontFamily
    AppFontPreset.PLUS_JAKARTA_SANS -> RawPlusJakartaSansFontFamily
    AppFontPreset.SPACE_GROTESK -> RawSpaceGroteskFontFamily
    AppFontPreset.SORA -> RawSoraFontFamily
    AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
    AppFontPreset.INTER -> RawInterFontFamily
    AppFontPreset.CUSTOM -> RawRobotoFontFamily
}

fun resolveScriptSafePrimaryFont(
    preset: AppFontPreset,
    customFontFamily: FontFamily?,
    scriptProfile: ScriptProfile
): FontFamily {
    if (preset == AppFontPreset.CUSTOM && customFontFamily != null) {
        return customFontFamily
    }
    return when (scriptProfile) {
        ScriptProfile.LATIN -> resolveBuiltInFontFamily(preset)
        ScriptProfile.DEVANAGARI,
        ScriptProfile.CJK_HANGUL -> FontFamily.Default
        ScriptProfile.CYRILLIC,
        ScriptProfile.EXTENDED_DIACRITIC_LATIN -> when (preset) {
            AppFontPreset.ONYX_DUNE,
            AppFontPreset.SORA,
            AppFontPreset.PLUS_JAKARTA_SANS,
            AppFontPreset.SPACE_GROTESK -> FontFamily.Default
            else -> resolveBuiltInFontFamily(preset)
        }
    }
}

fun resolveScriptSafeMonoFont(
    preset: AppFontPreset,
    customFontFamily: FontFamily?,
    primaryFamily: FontFamily,
    scriptProfile: ScriptProfile
): FontFamily {
    if (preset == AppFontPreset.CUSTOM && customFontFamily != null) {
        return customFontFamily
    }
    return when (scriptProfile) {
        ScriptProfile.DEVANAGARI,
        ScriptProfile.CJK_HANGUL -> FontFamily.Default
        ScriptProfile.CYRILLIC,
        ScriptProfile.EXTENDED_DIACRITIC_LATIN -> when (preset) {
            AppFontPreset.ONYX_DUNE -> FontFamily.Default
            AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
            AppFontPreset.DEVICE_FONT -> FontFamily.Default
            else -> primaryFamily
        }
        ScriptProfile.LATIN -> when (preset) {
            AppFontPreset.ONYX_DUNE -> RawOnyxDuneFontFamily
            AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
            AppFontPreset.CUSTOM -> customFontFamily ?: RawRobotoFontFamily
            AppFontPreset.DEVICE_FONT -> FontFamily.Default
            else -> primaryFamily
        }
    }
}

// Snapshot-backed active font families so every existing UI call site across all screens
// updates live immediately when the user switches fonts in Settings -> UI & Themes -> App Font.
private var activeDisplayFamilyState by mutableStateOf<FontFamily>(RawRobotoFontFamily)
private var activeBodyFamilyState by mutableStateOf<FontFamily>(RawRobotoFontFamily)
private var activeMonoFamilyState by mutableStateOf<FontFamily>(RawRobotoFontFamily)
private var activePresetState by mutableStateOf(AppFontPreset.DEFAULT)

val SpaceGroteskFontFamily: FontFamily
    get() = activeDisplayFamilyState

val InterFontFamily: FontFamily
    get() = activeBodyFamilyState

val JetBrainsMonoFontFamily: FontFamily
    get() = activeMonoFamilyState

val ActiveAppFontPreset: AppFontPreset
    get() = activePresetState

fun updateActiveAppFont(
    preset: AppFontPreset,
    customFontFamily: FontFamily? = null,
    scriptProfile: ScriptProfile = ScriptProfile.LATIN
) {
    val resolvedPrimary = resolveScriptSafePrimaryFont(preset, customFontFamily, scriptProfile)
    val resolvedMono = resolveScriptSafeMonoFont(preset, customFontFamily, resolvedPrimary, scriptProfile)
    if (activePresetState != preset) activePresetState = preset
    if (activeDisplayFamilyState != resolvedPrimary) activeDisplayFamilyState = resolvedPrimary
    if (activeBodyFamilyState != resolvedPrimary) activeBodyFamilyState = resolvedPrimary
    if (activeMonoFamilyState != resolvedMono) activeMonoFamilyState = resolvedMono
}

fun buildAppTypography(
    preset: AppFontPreset,
    primaryFamily: FontFamily,
    monoFamily: FontFamily,
    displayFamily: FontFamily = primaryFamily,
    scriptProfile: ScriptProfile = ScriptProfile.LATIN,
    languageTag: String = ""
): Typography {
    // Give Onyx Dune generous vertical breathing room so ascenders/descenders never clip.
    val isOnyxDune = preset == AppFontPreset.ONYX_DUNE
    val needsTallDiacriticRoom =
        scriptProfile == ScriptProfile.DEVANAGARI ||
            scriptProfile == ScriptProfile.EXTENDED_DIACRITIC_LATIN
    val isCjkHangul = scriptProfile == ScriptProfile.CJK_HANGUL
    val zeroLetterSpacing = needsTallDiacriticRoom || isCjkHangul
    val platformStyle = if (isOnyxDune || needsTallDiacriticRoom || isCjkHangul) {
        PlatformTextStyle(includeFontPadding = true)
    } else {
        null
    }
    val baseLang = languageTag.substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)
    val usePhraseBreak = isCjkHangul && (baseLang == "ja" || baseLang == "ko")
    val bodyLineBreak = if (usePhraseBreak) {
        LineBreak(
            strategy = LineBreak.Strategy.Simple,
            strictness = LineBreak.Strictness.Normal,
            wordBreak = LineBreak.WordBreak.Phrase
        )
    } else {
        LineBreak.Unspecified
    }
    val baseLineBoost = if (isOnyxDune) 2 else 0
    val labelBodyBoost = baseLineBoost + if (needsTallDiacriticRoom) 2 else 0
    val titleHeadlineBoost = baseLineBoost + if (needsTallDiacriticRoom) 3 else 0

    // Standard Material 3 baseline weights applied identically across every font preset
    // so every typeface renders at its true, unmodified upstream weight and contrast.
    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 36.sp,
            lineHeight = (42 + titleHeadlineBoost).sp,
            letterSpacing = when {
                zeroLetterSpacing -> 0.sp
                isOnyxDune -> 0.2.sp
                else -> (-0.25).sp
            },
            platformStyle = platformStyle
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 32.sp,
            lineHeight = (38 + titleHeadlineBoost).sp,
            letterSpacing = when {
                zeroLetterSpacing -> 0.sp
                isOnyxDune -> 0.15.sp
                else -> 0.sp
            },
            platformStyle = platformStyle
        ),
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 28.sp,
            lineHeight = (34 + titleHeadlineBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 28.sp,
            lineHeight = (34 + titleHeadlineBoost).sp,
            letterSpacing = when {
                zeroLetterSpacing -> 0.sp
                isOnyxDune -> 0.1.sp
                else -> 0.sp
            },
            platformStyle = platformStyle
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 22.sp,
            lineHeight = (28 + titleHeadlineBoost).sp,
            letterSpacing = when {
                zeroLetterSpacing -> 0.sp
                isOnyxDune -> 0.05.sp
                else -> 0.sp
            },
            platformStyle = platformStyle
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 20.sp,
            lineHeight = (26 + titleHeadlineBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 18.sp,
            lineHeight = (24 + titleHeadlineBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle
        ),
        titleMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = (20 + titleHeadlineBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle
        ),
        titleSmall = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = (19 + titleHeadlineBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        ),
        bodyLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = (22 + labelBodyBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        ),
        bodyMedium = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = (18 + labelBodyBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        ),
        bodySmall = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = (16 + labelBodyBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else TextUnit.Unspecified,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        ),
        labelLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = (16 + labelBodyBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else 0.1.sp,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        ),
        labelMedium = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = (16 + labelBodyBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else 0.25.sp,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = (14 + labelBodyBoost).sp,
            letterSpacing = if (zeroLetterSpacing) 0.sp else 0.25.sp,
            platformStyle = platformStyle,
            lineBreak = bodyLineBreak
        )
    )
}

val Typography: Typography = buildAppTypography(
    preset = AppFontPreset.DEFAULT,
    primaryFamily = RawRobotoFontFamily,
    monoFamily = RawRobotoFontFamily,
    displayFamily = RawRobotoFontFamily
)
