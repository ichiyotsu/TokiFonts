package com.ichiyotsu.tokifonts

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class HeaderCapsuleTest {
    @get:Rule val rule = createComposeRule()

    @Test fun separateCapsulesMeasureOnceAndOmitEmptySecondary() {
        val title = "Google Sans – a long font family name for a compact window"
        val second = mutableStateOf<String?>(title)
        var measured: Dp = 0.dp
        rule.setContent {
            TokiTheme(dark = false, dynamic = false, reduceMotion = true) {
                OverlayTitleHeader(title = "字体详情", onBack = null,
                    onHeightMeasured = { measured = it }, backdropBlur = false,
                    hazeState = remember { HazeState() }, secondaryTitle = second.value)
            }
        }
        val primary = rule.onNodeWithTag("primary-title-capsule").fetchSemanticsNode().boundsInRoot
        val secondary = rule.onNodeWithTag("secondary-title-capsule").fetchSemanticsNode().boundsInRoot
        assertTrue(secondary.top >= primary.bottom)
        assertTrue(kotlin.math.abs(secondary.left - primary.left) < 1f)
        rule.onNodeWithText(title).assertExists()
        val withSecondary = measured
        rule.runOnIdle { second.value = null }
        rule.onNodeWithTag("secondary-title-capsule").assertDoesNotExist()
        rule.runOnIdle { assertTrue(withSecondary - measured >= 48.dp) }
    }
}
