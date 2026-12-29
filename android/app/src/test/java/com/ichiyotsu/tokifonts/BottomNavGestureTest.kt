package com.ichiyotsu.tokifonts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class BottomNavGestureTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tapAndDragUseTheSameNavigationCallbackOnce() {
        val chosen = mutableListOf<Int>()
        var actions = 0
        rule.setContent {
            var selected by remember { mutableIntStateOf(0) }
            TokiTheme(dark = false, dynamic = false) {
                ExpressiveBottomBar(
                    entries = listOf(NavEntry("search", "字体"), NavEntry("menu_book", "安装"), NavEntry("palette", "我的")),
                    selected = selected, onSelect = { chosen += it; selected = it },
                    actionIcon = "search", actionDescription = "搜索", onAction = { actions++ },
                    glass = Modifier, barGlass = Modifier, solidStroke = false,
                )
            }
        }
        // Icon-only dock keeps real destination labels for TalkBack, not rendered text.
        listOf("字体", "安装", "我的").forEach { label ->
            rule.onNodeWithContentDescription(label).assertExists()
            rule.onNodeWithText(label).assertDoesNotExist()
        }
        val nav = rule.onNodeWithTag("bottom-nav-capsule", useUnmergedTree = true)
        nav.performTouchInput {
            click(Offset(width * 5f / 6f, center.y))
            swipe(Offset(width * 5f / 6f, center.y), Offset(width / 6f, center.y), durationMillis = 250)
        }
        rule.runOnIdle { assertEquals(listOf(2, 0), chosen); assertEquals(0, actions) }
    }

    @Test fun existingSearchActionShowsFilenameSuggestionFromBundledCatalog() {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            persistReduceMotion(true)
        }
        rule.setContent { TokiTheme(dark = false, dynamic = false, reduceMotion = true) { TokiApp(vm) } }
        rule.onNodeWithContentDescription("搜索", useUnmergedTree = true).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("GoogleSans-Reg")
        rule.onNodeWithText("3001 GoogleSans-Regular.ttf").assertExists()
        rule.onNodeWithText("3001 GoogleSans-Regular.ttf").performClick()
        rule.runOnIdle {
            assertEquals("3001 GoogleSans-Regular.ttf", vm.librarySearchQuery)
            assertEquals("google-sans", vm.librarySearchFamilyId)
        }
    }

    @Test fun oflFilenameSearchDoesNotDownloadUntilOpeningTheFont() {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            setGroup("ofl")
            persistReduceMotion(true)
        }
        rule.setContent { TokiTheme(dark = false, dynamic = false, reduceMotion = true) { TokiApp(vm) } }
        rule.onNodeWithContentDescription("搜索", useUnmergedTree = true).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("mashanzheng-reg")
        rule.onNodeWithText("MaShanZheng-Regular.ttf").performClick()
        rule.onNodeWithTag("bundled-font-specimen", useUnmergedTree = true).assertExists()
        rule.runOnIdle {
            assertEquals("ofl-mashanzheng", vm.librarySearchFamilyId)
            assertEquals(FaceStatus.Absent, vm.status("ofl-mashanzheng"))
        }
    }

    @Test fun systemTypefaceIsTheThemeDefaultForBodyAndTitles() {
        lateinit var typography: androidx.compose.material3.Typography
        rule.setContent {
            TokiTheme(dark = false, dynamic = false) {
                typography = androidx.compose.material3.MaterialTheme.typography
            }
        }
        rule.runOnIdle {
            val system = androidx.compose.ui.text.font.FontFamily.Default
            assertEquals(system, typography.bodyMedium.fontFamily)
            assertEquals(system, typography.headlineLarge.fontFamily)
        }
    }

    @Test fun listAndGridControlsAreLabeledAndSwitchViews() {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            persistReduceMotion(true)
        }
        rule.setContent { TokiTheme(dark = false, dynamic = false, reduceMotion = true) { TokiApp(vm) } }
        rule.onNodeWithContentDescription("网格视图").performClick()
        rule.runOnIdle { assertEquals(1, vm.libraryViewMode) }
        rule.onNodeWithContentDescription("列表视图").performClick()
        rule.runOnIdle { assertEquals(0, vm.libraryViewMode) }
    }

    @Test fun swipingTheLibraryViewSelectorSwitchesBothWays() {
        val vm = FontsViewModel(RuntimeEnvironment.getApplication()).apply {
            prepareForTest()
            persistReduceMotion(true)
            libraryViewMode = 0
        }
        rule.setContent { TokiTheme(dark = false, dynamic = false, reduceMotion = true) { TokiApp(vm) } }
        val selector = rule.onNodeWithTag("library-view-selector", useUnmergedTree = true)
        selector.performTouchInput {
            swipe(Offset(width / 6f, center.y), Offset(width * 5f / 6f, center.y), durationMillis = 250)
        }
        rule.runOnIdle { assertEquals(1, vm.libraryViewMode) }
        selector.performTouchInput {
            swipe(Offset(width * 5f / 6f, center.y), Offset(width / 6f, center.y), durationMillis = 250)
        }
        rule.runOnIdle { assertEquals(0, vm.libraryViewMode) }
    }

    @Test fun tapJitterAndVerticalMovementDoNotStartLiftButHorizontalDragDoes() {
        assertEquals(false, isBottomNavDragStart(0f, 0f, 8f))
        assertEquals(false, isBottomNavDragStart(8f, 0f, 8f))
        assertEquals(false, isBottomNavDragStart(9f, 11f, 8f))
        assertEquals(true, isBottomNavDragStart(9f, 3f, 8f))
    }

    @Test fun slotsStayCenteredAndClampInBothDirections() {
        assertEquals(0f, bottomNavSlot(32f, 64f, 3, false), .001f)
        assertEquals(1f, bottomNavSlot(96f, 64f, 3, false), .001f)
        assertEquals(1.5f, bottomNavSlot(128f, 64f, 3, false), .001f)
        assertEquals(2, bottomNavIndex(bottomNavSlot(128f, 64f, 3, false), 3))
        assertEquals(2f, bottomNavSlot(255f, 64f, 3, false), .001f)
        assertEquals(2f, bottomNavSlot(-9f, 64f, 3, true), .001f)
        assertEquals(0f, bottomNavSlot(160f, 64f, 3, true), .001f)
    }
}
