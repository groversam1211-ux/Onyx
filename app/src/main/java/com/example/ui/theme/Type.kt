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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppFontPreset

/**
 * Immutable bundled FontFamily instances (all SIL OFL 1.1 compliant).
 * Used directly by font picker previews and isolated video subtitle rendering
 * so switching the app-wide UI font never alters previews or video subtitles.
 */
val RawOnyxDuneFontFamily: FontFamily = FontFamily(
    Font(R.font.onyx_dune, FontWeight.Normal),
    Font(R.font.onyx_dune, FontWeight.Medium),
    Font(R.font.onyx_dune, FontWeight.SemiBold),
    Font(R.font.onyx_dune, FontWeight.Bold)
)

val RawInterFontFamily: FontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_semibold, FontWeight.Bold)
)

val RawPlusJakartaSansFontFamily: FontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.Bold)
)

val RawSpaceGroteskFontFamily: FontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_semibold, FontWeight.Bold)
)

val RawSoraFontFamily: FontFamily = FontFamily(
    Font(R.font.sora, FontWeight.Normal),
    Font(R.font.sora, FontWeight.Medium),
    Font(R.font.sora_semibold, FontWeight.SemiBold),
    Font(R.font.sora_semibold, FontWeight.Bold)
)

val RawJetBrainsMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_semibold, FontWeight.Bold)
)

fun resolveBuiltInFontFamily(preset: AppFontPreset): FontFamily = when (preset) {
    AppFontPreset.SYSTEM_DEFAULT -> FontFamily.Default
    AppFontPreset.ONYX_DUNE -> RawOnyxDuneFontFamily
    AppFontPreset.INTER -> RawInterFontFamily
    AppFontPreset.PLUS_JAKARTA_SANS -> RawPlusJakartaSansFontFamily
    AppFontPreset.SPACE_GROTESK -> RawSpaceGroteskFontFamily
    AppFontPreset.SORA -> RawSoraFontFamily
    AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
    AppFontPreset.CUSTOM -> FontFamily.Default
}

// Snapshot-backed active font families so every existing UI call site across all screens
// updates live immediately when the user switches fonts in Settings -> UI & Themes -> App Font.
private var activeDisplayFamilyState by mutableStateOf<FontFamily>(FontFamily.Default)
private var activeBodyFamilyState by mutableStateOf<FontFamily>(FontFamily.Default)
private var activeMonoFamilyState by mutableStateOf<FontFamily>(FontFamily.Default)
private var activePresetState by mutableStateOf(AppFontPreset.SYSTEM_DEFAULT)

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
    customFontFamily: FontFamily? = null
) {
    val resolvedPrimary = when (preset) {
        AppFontPreset.CUSTOM -> customFontFamily ?: FontFamily.Default
        else -> resolveBuiltInFontFamily(preset)
    }
    val resolvedMono = when (preset) {
        AppFontPreset.ONYX_DUNE -> RawOnyxDuneFontFamily
        AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
        AppFontPreset.CUSTOM -> customFontFamily ?: RawJetBrainsMonoFontFamily
        AppFontPreset.SYSTEM_DEFAULT -> RawJetBrainsMonoFontFamily
        else -> resolvedPrimary
    }
    if (activePresetState != preset) activePresetState = preset
    if (activeDisplayFamilyState != resolvedPrimary) activeDisplayFamilyState = resolvedPrimary
    if (activeBodyFamilyState != resolvedPrimary) activeBodyFamilyState = resolvedPrimary
    if (activeMonoFamilyState != resolvedMono) activeMonoFamilyState = resolvedMono
}

fun buildAppTypography(
    preset: AppFontPreset,
    primaryFamily: FontFamily,
    monoFamily: FontFamily
): Typography {
    // Give Onyx Dune generous vertical breathing room so ascenders/descenders never clip.
    val isOnyxDune = preset == AppFontPreset.ONYX_DUNE
    val platformStyle = if (isOnyxDune) {
        PlatformTextStyle(includeFontPadding = true)
    } else {
        null
    }
    val lineBoost = if (isOnyxDune) 2 else 0

    return Typography(
        displayLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 36.sp,
            lineHeight = (42 + lineBoost).sp,
            letterSpacing = if (isOnyxDune) 0.2.sp else (-0.5).sp,
            platformStyle = platformStyle
        ),
        headlineLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = (34 + lineBoost).sp,
            letterSpacing = if (isOnyxDune) 0.1.sp else (-0.4).sp,
            platformStyle = platformStyle
        ),
        headlineMedium = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = (28 + lineBoost).sp,
            letterSpacing = if (isOnyxDune) 0.05.sp else (-0.2).sp,
            platformStyle = platformStyle
        ),
        titleLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = (24 + lineBoost).sp,
            platformStyle = platformStyle
        ),
        titleMedium = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = (20 + lineBoost).sp,
            platformStyle = platformStyle
        ),
        bodyLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = (22 + lineBoost).sp,
            platformStyle = platformStyle
        ),
        bodyMedium = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = (18 + lineBoost).sp,
            platformStyle = platformStyle
        ),
        labelLarge = TextStyle(
            fontFamily = primaryFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = (16 + lineBoost).sp,
            letterSpacing = 0.4.sp,
            platformStyle = platformStyle
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = (14 + lineBoost).sp,
            letterSpacing = 0.3.sp,
            platformStyle = platformStyle
        )
    )
}

val Typography: Typography = buildAppTypography(
    preset = AppFontPreset.SYSTEM_DEFAULT,
    primaryFamily = FontFamily.Default,
    monoFamily = RawJetBrainsMonoFontFamily
)
