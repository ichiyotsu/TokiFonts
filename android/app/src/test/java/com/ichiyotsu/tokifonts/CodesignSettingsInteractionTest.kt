package com.ichiyotsu.tokifonts

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CodesignSettingsInteractionTest {
    @get:Rule val rule = createComposeRule()

    @Test fun actualSettingsAboutDesignAndFiveTapTestEntry() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences(FontStore.PREFS, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val vm = FontsViewModel(app).apply {
            prepareForTest()
            persistReduceMotion(true)
        }
        rule.setContent { TokiTheme(dark = false, dynamic = false, reduceMotion = true) { TokiApp(vm, 2) } }
        rule.onNodeWithTag("settings-test-entry").assertDoesNotExist()
        rule.onNodeWithTag("settings-design-entry").performClick()
        rule.onNodeWithTag("appearance-mode").assertExists()
        rule.onNodeWithText("强调色").assertExists()
        rule.onNodeWithText("减少动效").assertExists()
        rule.onNodeWithTag("glass-visualization").assertDoesNotExist()
        rule.onNodeWithContentDescription("返回", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("settings-about-entry").performClick()
        rule.onNodeWithText("版本 ${BuildConfig.VERSION_NAME} · Codesign Beta", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("about-update").assertExists()
        val identity = rule.onNodeWithTag("about-identity")
        repeat(4) { identity.performClick() }
        rule.runOnIdle { assertFalse(vm.hiddenTestMenuUnlocked) }
        identity.performClick()
        rule.runOnIdle {
            assertTrue(vm.hiddenTestMenuUnlocked)
            assertTrue(prefs.getBoolean("hidden_test_menu_unlocked", false))
            assertEquals(GlassVisualization.P50, vm.glassVisualization)
        }
        rule.onNodeWithContentDescription("返回", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("settings-test-entry").performScrollTo().performClick()
        rule.onNodeWithTag("glass-visualization").performClick()
        rule.onNodeWithText("100%").performClick()
        rule.runOnIdle {
            assertEquals(GlassVisualization.P100, vm.glassVisualization)
            assertEquals(100, prefs.getInt("glass_visualization", -1))
            val restored = FontsViewModel(app)
            assertTrue(restored.hiddenTestMenuUnlocked)
            assertEquals(GlassVisualization.P100, restored.glassVisualization)
        }
    }
}
