package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppBaseThemeMode
import com.example.model.HudGlassStyle
import com.example.model.SettingsCategory
import com.example.ui.NocturneViewModel
import com.example.ui.settings.NocturneSettingsScreen
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxHazeState
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.onyxGlassSurface
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiThemesScrollCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun scrollUiAndThemesAcrossAll7GlassStylesAndGlowBoundsWithoutCrash() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = NocturneViewModel(app)
        viewModel.openSettingsCategory(SettingsCategory.UI_THEMES)

        try {
            composeRule.setContent {
                val settings by viewModel.globalSettings.collectAsState()
                MyApplicationTheme(globalSettings = settings) {
                    val onyxTheme = LocalOnyxThemeState.current
                    val isBackdropGlass = onyxTheme.glassStyle.isBackdropGlass
                    val hazeState = remember { HazeState() }
                    CompositionLocalProvider(
                        LocalOnyxHazeState provides hazeState,
                        LocalOnyxDockBottomClearance provides if (isBackdropGlass) 94.dp else 0.dp
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (isBackdropGlass) Modifier.hazeSource(state = hazeState) else Modifier)
                            ) {
                                CompositionLocalProvider(LocalOnyxHazeState provides null) {
                                    NocturneSettingsScreen(
                                        viewModel = viewModel,
                                        onClose = {},
                                        isEmbeddedTab = true,
                                        onOpenNetworkStream = {},
                                        onOpenExternalFilePicker = {},
                                        onOpenVault = {}
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .height(70.dp)
                                    .onyxGlassSurface(
                                        shape = RoundedCornerShape(35.dp),
                                        theme = onyxTheme,
                                        useLiveBackdropBlur = true,
                                        isDock = true
                                    )
                            )
                        }
                    }
                }
            }

            composeRule.waitForIdle()

            // Scroll past APP THEME (7 STYLES) into ACCENT COLOR & GLASS SURFACE STYLE & BORDER GLOW
            composeRule.onNodeWithTag("ui_themes_sub_screen")
                .performScrollToNode(hasTestTag("slider_glass_border_glow"))
            composeRule.waitForIdle()

            // Select every single one of the 7 Glass Surface Styles
            HudGlassStyle.entries.forEach { style ->
                val chipTag = "glass_style_${style.name.lowercase()}"
                composeRule.onNodeWithTag("ui_themes_sub_screen")
                    .performScrollToNode(hasTestTag(chipTag))
                composeRule.onNodeWithTag(chipTag).performClick()
                composeRule.waitForIdle()
                assertEquals(style, viewModel.globalSettings.value.hudGlassStyle)
            }

            // Exercise 0% and 100% glow across AMOLED, DARK, and LIGHT with all 4 backdrop glass styles
            listOf(
                HudGlassStyle.SIMPLE_LIQUID_GLASS,
                HudGlassStyle.SUSPENDED_LIQUID_GLASS,
                HudGlassStyle.CRYSTAL_CLEAR_GLASS,
                HudGlassStyle.OBSIDIAN_ACRYLIC
            ).forEach { style ->
                AppBaseThemeMode.entries.forEach { mode ->
                    listOf(0f, 0.5f, 1f).forEach { glow ->
                        viewModel.updateGlobalSettings {
                            it.copy(
                                hudGlassStyle = style,
                                baseThemeMode = mode,
                                glassBorderGlowIntensity = glow
                            )
                        }
                        composeRule.waitForIdle()
                    }
                }
            }

            // Scroll all the way to the very bottom of UI & Themes
            composeRule.onNodeWithTag("ui_themes_sub_screen")
                .performScrollToNode(hasTestTag("list_density_compact"))
            composeRule.waitForIdle()
        } finally {
            viewModel.playerEngine.release()
        }
    }

    @Test
    fun removeSettingsFromBottomNavWhileInNavigationBarSettingsDoesNotCrash() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = NocturneViewModel(app)
        try {
            viewModel.selectTab(com.example.model.BottomTab.SETTINGS)
            viewModel.openSettingsCategory(SettingsCategory.NAVIGATION_BAR)

            composeRule.setContent {
                val settings by viewModel.globalSettings.collectAsState()
                MyApplicationTheme(globalSettings = settings) {
                    com.example.ui.library.NocturneLibraryScreen(viewModel = viewModel)
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_remove_settings"))
            composeRule.onNodeWithTag("nav_bar_remove_settings", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()

            assertEquals(
                com.example.model.LibrarySubScreen.SETTINGS_SUITE,
                viewModel.activeSubScreen.value
            )
            assertEquals(
                false,
                com.example.model.BottomTab.SETTINGS in viewModel.globalSettings.value.bottomNavTabs
            )
        } finally {
            viewModel.playerEngine.release()
        }
    }

    @Test
    fun verifyVayu90HzSystemCapInAdaptiveDisplayMode() {
        val vayu30 = DisplayModeCandidate(modeId = 10, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 30f)
        val vayu60 = DisplayModeCandidate(modeId = 11, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 60f)
        val vayu90 = DisplayModeCandidate(modeId = 12, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 90f)
        val vayu120 = DisplayModeCandidate(modeId = 13, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f)
        val selection = selectAdaptivePeakDisplayMode(
            currentMode = vayu90,
            supportedModes = listOf(vayu30, vayu60, vayu90, vayu120),
            isPowerSaveMode = false,
            systemRefreshRateCapHz = 90f
        )
        assertEquals(12, selection.preferredDisplayModeId)
        assertEquals(90f, selection.preferredRefreshRate, 0.01f)
        assertEquals(90f, selection.detectedRefreshRateHz, 0.01f)
    }
}
