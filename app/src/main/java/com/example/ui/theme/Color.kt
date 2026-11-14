package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// True OLED Black constant (used for pure black video surfaces and high-contrast dark badges)
val OledBlack = Color(0xFF000000)

// Dynamic 3-Mode Theme Palette Accessors (AMOLED / Dark / Light)
val OnyxCanvasBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.backgroundCanvasColor

val OnyxCapsuleSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassSurfaceColor

val OnyxBottomBarSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassSurfaceColor

val OnyxActivePill: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.activeTabPillColor

val OnyxBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassBorderColor

val OnyxFabSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassSurfaceColor

val OnyxFabBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassBorderColor

val OnyxHairlineDivider: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.hairlineDividerColor

val NocturneSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.backgroundCanvasColor

val NocturneCard: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassSurfaceColor

val NocturneCardElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassElevatedColor

val NocturneGlassSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassSurfaceColor

val NocturneGlassStrong: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassSurfaceColor

val NocturneBorder: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassBorderColor

val NocturneBorderHighlight: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.glassBorderColor

// Status & Accent Tones
val NocturneViolet = Color(0xFF2C2C30)
val NocturneIndigo = Color(0xFF3A3A40)

val NocturneCyan: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.primaryTextColor

val NocturneAmber = Color(0xFFD97706)
val NocturneCoral = Color(0xFFE5484D)
val NocturneEmerald = Color(0xFF10B981)

val TextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.primaryTextColor

val TextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.secondaryTextColor

val TextMuted: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalOnyxThemeState.current.mutedTextColor
