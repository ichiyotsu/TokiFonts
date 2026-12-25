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
class CodesignSettingsScreenshotTest {
    @get:Rule val rule = createComposeRule()
    @Test fun aboutLight() = shot("about-light", false, "about")
    @Test fun aboutDark() = shot("about-dark", true, "about")
    @Test fun designLight() = shot("design-light", false, "design")
    @Test fun designDark() = shot("design-dark", true, "design")
    @Test fun testingSolidDark() = shot("testing-solid-dark", true, "testing", GlassVisualization.P100)
    @Test fun testingDefaultLight() = shot("testing-default-light", false, "testing", GlassVisualization.P50)

    private fun shot(name: String, dark: Boolean, page: String, preset: GlassVisualization = GlassVisualization.P50) {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            persistReduceMotion(true)
            setDynamic(false)
            if (page == "testing") {
                unlockTesting()
                consumeMessage()
            }
            persistGlassVisualization(preset)
            settingsPage = page
        }
        rule.setContent { TokiTheme(dark = dark, dynamic = false, reduceMotion = true) { TokiApp(vm, 2) } }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/codesign-$name.png")
    }
}
