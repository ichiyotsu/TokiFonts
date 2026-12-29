package com.ichiyotsu.tokifonts

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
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
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun library() = shot("library", false, 0)
    @Test fun libraryDark() = shot("library-dark", true, 0)
    @Test fun install() = shot("install", false, 1)
    @Test fun installDark() = shot("install-dark", true, 1)
    @Test fun settings() = shot("settings", false, 2)
    @Test fun settingsDark() = shot("settings-dark", true, 2)

    @Test fun detailShowsBundledFont() {
        val vm = ready(false)
        vm.openFamilyId = "google-sans"
        show(vm, 0)
        rule.onRoot().captureRoboImage("build/shots/detail.png")
    }

    @Test fun detailDark() {
        val vm = ready(true)
        vm.openFamilyId = "google-sans"
        show(vm, 0)
        rule.onRoot().captureRoboImage("build/shots/detail-dark.png")
    }

    @Test fun libraryLightGaussian25() = presetShot(false, GlassVisualization.P25)
    @Test fun libraryDarkGaussian25() = presetShot(true, GlassVisualization.P25)
    @Test fun libraryLightGaussian75() = presetShot(false, GlassVisualization.P75)
    @Test fun libraryDarkGaussian75() = presetShot(true, GlassVisualization.P75)
    @Test fun libraryLightSolid() = presetShot(false, GlassVisualization.P100)
    @Test fun libraryDarkSolid() = presetShot(true, GlassVisualization.P100)

    private fun presetShot(dark: Boolean, preset: GlassVisualization) {
        val vm = ready(dark)
        vm.persistGlassVisualization(preset)
        show(vm, 0)
        rule.onRoot().captureRoboImage("build/shots/library-${if (dark) "dark" else "light"}-${preset.percentage}.png")
    }

    private fun ready(dark: Boolean): FontsViewModel {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication())
        vm.prepareForTest()
        vm.dynamicColor = false
        vm.persistTheme(if (dark) 2 else 1)
        vm.persistGlassVisualization(GlassVisualization.P50)
        return vm
    }

    private fun show(vm: FontsViewModel, tab: Int) {
        // 毛玻璃 tint 的深浅读主题提供的 LocalDarkTheme，与这里的 dark 是同一个值。
        rule.setContent {
            TokiTheme(dark = vm.themeMode == 2, dynamic = false, seedIndex = vm.seedIndex, reduceMotion = vm.reduceMotion) {
                TokiApp(vm, tab)
            }
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
    }

    private fun shot(name: String, dark: Boolean, tab: Int) {
        show(ready(dark), tab)
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }
}
