package com.ichiyotsu.tokifonts

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exercise real Compose destinations and preferences on the minimum API and newer platform. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 33, 36], qualifiers = "w412dp-h915dp-xxhdpi")
class CodesignApiCompatibilityTest {
    @get:Rule val rule = createComposeRule()

    @Test fun settingsAndHiddenVisualizationUseActualRoutes() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences(FontStore.PREFS, android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val vm = FontsViewModel(app).apply { prepareForTest(); persistReduceMotion(true) }
        assertFalse(vm.testingUnlocked)
        assertEquals(GlassVisualization.P50, vm.glassVisualization)
        rule.setContent {
            TokiTheme(dark = false, dynamic = false, reduceMotion = true) { TokiApp(vm) }
        }
        rule.onNodeWithContentDescription("设置", useUnmergedTree = true).performClick()
        rule.onNodeWithText("通用", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("测试", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("关于").performClick()
        repeat(4) { rule.onNodeWithTag("about-version-card").performClick() }
        rule.runOnIdle { assertFalse(vm.testingUnlocked) }
        rule.onNodeWithTag("about-version-card").performClick()
        rule.runOnIdle {
            assertTrue(vm.testingUnlocked)
            assertEquals("about", vm.settingsPage)
            assertEquals(GlassVisualization.P50, vm.glassVisualization)
            vm.settingsPage = "main"
        }
        rule.onNodeWithText("测试").performClick()
        rule.onNodeWithText("玻璃可视化", useUnmergedTree = true).assertExists()
        rule.runOnIdle { assertEquals("testing", vm.settingsPage) }
    }
}
