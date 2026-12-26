package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AccentThemeOption
import com.example.model.AppFontPreset
import com.example.model.AudioOutputChannelMode
import com.example.model.BackgroundPipBehavior
import com.example.model.BottomTab
import com.example.model.CenterDoubleTapAction
import com.example.model.CutoutMode
import com.example.model.DefaultOrientationOption
import com.example.model.FolderSwipeAction
import com.example.model.FolderViewMode
import com.example.model.GestureBarSize
import com.example.model.HorizontalScrubSensitivity
import com.example.model.HudAutoHideDelay
import com.example.model.HudGlassStyle
import com.example.model.IndicatorSideLayout
import com.example.model.ListSwipeAction
import com.example.model.LongPressAction
import com.example.model.NavBarScrollSensitivity
import com.example.model.NavigationBarMode
import com.example.model.NewTagPeriod
import com.example.model.OnyxSubtitleStyle
import com.example.model.PipWindowMode
import com.example.model.ResumeMode
import com.example.model.SettingsCategory
import com.example.model.SingleTapAction
import com.example.model.StereoMode
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleColorOption
import com.example.model.WatchStatus
import com.example.ui.settings.SETTINGS_SEARCH_REGISTRY
import com.example.ui.settings.SETTINGS_SEARCH_SUGGESTIONS
import com.example.ui.settings.SETTINGS_SEARCH_SUGGESTION_RES
import com.example.ui.settings.scoreSettingsSearchMatch
import com.example.ui.settings.searchSettingsRegistry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage4LocalizationTest {

    @Test
    fun `settings search preserves English fallback queries in pure JVM mode`() {
        assertTrue(searchSettingsRegistry("zoom").any { it.id == "gest_pinch_zoom" || it.title == "Pinch to Zoom" })
        assertTrue(searchSettingsRegistry("fingerprint").any { it.id == "gen_vault_fingerprint" })
        assertTrue(searchSettingsRegistry("language").any { it.id == "gen_app_language" })
        assertTrue(searchSettingsRegistry("hindi").any { it.id == "gen_app_language" })
        assertTrue(searchSettingsRegistry("deutsch").any { it.id == "gen_app_language" })
        assertTrue(searchSettingsRegistry("pip").isNotEmpty())
    }

    @Test
    fun `dual language search matches both localized Unicode queries and English fallback keywords`() {
        val vaultItem = SETTINGS_SEARCH_REGISTRY.first { it.id == "gen_vault_fingerprint" }

        // Matches simulated Japanese localized title
        val jpScore = scoreSettingsSearchMatch(
            item = vaultItem,
            rawQuery = "指紋ロック",
            localizedTitle = "ボールト指紋ロック解除",
            localizedSubtitle = "Class 3 生体認証でプライベートボールトを解除",
            localizedBreadcrumb = "設定 › 一般とデータ › プライベートボールト",
            activeLocale = Locale.JAPAN
        )
        assertTrue("Expected positive match score for localized Japanese query", jpScore > 0)

        // Still matches English keyword when active UI is localized
        val enFallbackScore = scoreSettingsSearchMatch(
            item = vaultItem,
            rawQuery = "fingerprint",
            localizedTitle = "Tresor-Fingerabdruck-Entsperrung",
            localizedSubtitle = "Class-3-Biometrie verwenden",
            localizedBreadcrumb = "Einstellungen › Tresor",
            activeLocale = Locale.GERMAN
        )
        assertTrue("Expected positive match score for English fallback query", enFallbackScore > 0)

        // Turkish casing check (İ / i)
        val trScore = scoreSettingsSearchMatch(
            item = vaultItem,
            rawQuery = "KİLİDİ",
            localizedTitle = "Kasa Parmak İzi Kilidi",
            localizedSubtitle = "Biyometrik doğrulama",
            localizedBreadcrumb = "Ayarlar › Kasa",
            activeLocale = Locale.forLanguageTag("tr")
        )
        assertTrue("Expected positive match score for Turkish locale casing", trScore > 0)
    }

    @Test
    fun `all settings search registry items and suggestion chips resolve non-blank resource IDs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals(11, SETTINGS_SEARCH_SUGGESTIONS.size)
        assertEquals(SETTINGS_SEARCH_SUGGESTIONS.size, SETTINGS_SEARCH_SUGGESTION_RES.size)
        SETTINGS_SEARCH_SUGGESTION_RES.forEach { resId ->
            assertTrue("Suggestion resource ID must be non-zero", resId != 0)
            assertTrue("Suggestion string must be non-blank", context.getString(resId).isNotBlank())
        }

        SETTINGS_SEARCH_REGISTRY.forEach { item ->
            assertTrue("titleRes missing for ${item.id}", item.titleRes != 0)
            assertTrue("subtitleRes missing for ${item.id}", item.subtitleRes != 0)
            assertTrue("breadcrumbRes missing for ${item.id}", item.breadcrumbRes != 0)
            assertTrue("title blank for ${item.id}", item.localizedTitle(context).isNotBlank())
            assertTrue("subtitle blank for ${item.id}", item.localizedSubtitle(context).isNotBlank())
            assertTrue("breadcrumb blank for ${item.id}", item.localizedBreadcrumb(context).isNotBlank())
        }
    }

    @Test
    fun `user-facing enums expose valid string resource IDs while preserving font proper names`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val properFontPresets = setOf(
            AppFontPreset.ONYX_DUNE,
            AppFontPreset.PLUS_JAKARTA_SANS,
            AppFontPreset.SPACE_GROTESK,
            AppFontPreset.SORA,
            AppFontPreset.JETBRAINS_MONO,
            AppFontPreset.INTER
        )
        AppFontPreset.entries.forEach { preset ->
            if (preset in properFontPresets) {
                assertEquals("${preset.name} labelRes should stay 0", 0, preset.labelRes)
            } else {
                assertTrue("${preset.name} labelRes should be non-zero", preset.labelRes != 0)
                assertTrue(context.getString(preset.labelRes).isNotBlank())
            }
            assertTrue("${preset.name} subtitleRes should be non-zero", preset.subtitleRes != 0)
            assertTrue(context.getString(preset.subtitleRes).isNotBlank())
        }

        SettingsCategory.entries.forEach { cat ->
            assertTrue("${cat.name} titleRes missing", cat.titleRes != 0)
            assertTrue("${cat.name} subtitleRes missing", cat.subtitleRes != 0)
            assertTrue(cat.localizedTitle(context).isNotBlank())
            assertTrue(cat.localizedSubtitle(context).isNotBlank())
        }

        NavigationBarMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        NavBarScrollSensitivity.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        BottomTab.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        ListSwipeAction.entries.forEach {
            assertTrue("${it.name} labelRes missing", it.labelRes != 0)
            assertTrue("${it.name} shortLabelRes missing", it.shortLabelRes != 0)
        }
        FolderSwipeAction.entries.forEach {
            assertTrue("${it.name} labelRes missing", it.labelRes != 0)
            assertTrue("${it.name} shortLabelRes missing", it.shortLabelRes != 0)
        }
        ResumeMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        BackgroundPipBehavior.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        PipWindowMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        AudioOutputChannelMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        OnyxSubtitleStyle.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        AccentThemeOption.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        HudGlassStyle.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        NewTagPeriod.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        DefaultOrientationOption.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        CutoutMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        GestureBarSize.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        CenterDoubleTapAction.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        SingleTapAction.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        LongPressAction.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        IndicatorSideLayout.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        HorizontalScrubSensitivity.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        HudAutoHideDelay.entries.forEach {
            if (it == HudAutoHideDelay.NEVER) {
                assertTrue("${it.name} labelRes missing", it.labelRes != 0)
            } else {
                assertEquals("${it.name} numeric delay labelRes should stay 0", 0, it.labelRes)
            }
        }
        StereoMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        SubtitleColorOption.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        SubtitleBorderStyle.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        WatchStatus.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
        FolderViewMode.entries.forEach { assertTrue("${it.name} labelRes missing", it.labelRes != 0) }
    }

    @Test
    fun `nav bar size summary format strings interpolate positional arguments cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val standard = context.getString(R.string.nav_bar_size_summary_standard, 100, 100)
        val custom = context.getString(R.string.nav_bar_size_summary_custom, 92, 95, 58)

        assertFalse("Standard summary must not contain raw placeholder: $standard", standard.contains("%1\$d"))
        assertFalse("Custom summary must not contain raw placeholder: $custom", custom.contains("%1\$d"))
        assertTrue(standard.contains("100%"))
        assertTrue(custom.contains("92%"))
        assertTrue(custom.contains("95%"))
        assertTrue(custom.contains("58dp"))
    }
}
