package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class DropdownEntryPointTest {
    @get:Rule val rule = createComposeRule()

    @Test fun generalThemeChoiceChangesActualPreference() {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            persistTheme(0)
        }
        rule.setContent {
            TokiTheme(dark = false, dynamic = false, seedIndex = vm.seedIndex, reduceMotion = true) {
                SettingsGeneralScreen(vm, PaddingValues(12.dp))
            }
        }
        rule.onNodeWithText("跟随系统").performClick()
        rule.waitForIdle()
        rule.onNode(hasText("跟随系统") and isSelected()).assertExists()
        rule.onNodeWithText("深色").performClick()
        rule.waitForIdle()
        assertEquals(2, vm.themeMode)
        rule.onNodeWithText("深色").assertExists()
        rule.onNodeWithText("浅色").assertDoesNotExist()
    }

    @Test fun visualizationChoiceUpdatesActualPreset() {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            persistGlassVisualization(GlassVisualization.P50)
        }
        rule.setContent {
            TokiTheme(dark = true, dynamic = false, seedIndex = vm.seedIndex, reduceMotion = true) {
                SettingsTestingScreen(vm, PaddingValues(12.dp))
            }
        }
        rule.onNodeWithText("50%").performClick()
        rule.waitForIdle()
        rule.onNode(hasText("50%") and isSelected()).assertExists()
        rule.onNodeWithText("100%").performClick()
        rule.waitForIdle()
        assertEquals(GlassVisualization.P100, vm.glassVisualization)
        rule.onNodeWithText("25%").assertDoesNotExist()
    }
}
