package io.github.ichiyotsu.codesign.blur

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodesignPullToRefreshTest {
    @Test fun primaryTitleClearsTheFullGradient() {
        assertEquals(100.dp, codesignRefreshIndicatorTop(96.dp, 88.dp))
    }

    @Test fun measuredFiltersAndLargerFontKeepIndicatorBelowChrome() {
        assertEquals(170.dp, codesignRefreshIndicatorTop(170.dp, 144.dp))
        assertEquals(220.dp, codesignRefreshIndicatorTop(170.dp, 208.dp))
    }

    @Test fun zeroInsetAndNoGradientDoNotAddInventedSpace() {
        assertEquals(0.dp, codesignRefreshIndicatorTop(0.dp, 0.dp, 0.dp))
        assertEquals(10.dp, codesignRefreshIndicatorTop(10.dp, 0.dp, 0.dp))
        assertEquals(0.dp, codesignRefreshIndicatorTop((-5).dp, (-1).dp, (-2).dp))
    }

    @Test fun labelsFollowActualPullReleaseBusyCompletionOrder() {
        assertEquals(
            listOf("Pull", "Release", "Working", "Complete"),
            CodesignRefreshLabels("Pull", "Release", "Working", "Complete").asList(),
        )
    }

    @Test fun accessibleCaptionFollowsActualVisibleNativePhase() {
        val labels = CodesignRefreshLabels("Pull", "Release", "Working", "Complete")
        assertNull(codesignVisibleRefreshCaption(CodesignRefreshPhase.Idle, 0f, labels))
        assertNull(codesignVisibleRefreshCaption(CodesignRefreshPhase.Pulling, 0.4f, labels))
        assertEquals("Pull", codesignVisibleRefreshCaption(CodesignRefreshPhase.Pulling, 0.8f, labels))
        assertEquals("Release", codesignVisibleRefreshCaption(CodesignRefreshPhase.Threshold, 1f, labels))
        assertNull(codesignVisibleRefreshCaption(CodesignRefreshPhase.Refreshing, 0.4f, labels))
        assertEquals("Working", codesignVisibleRefreshCaption(CodesignRefreshPhase.Refreshing, 1f, labels))
        assertEquals("Complete", codesignVisibleRefreshCaption(CodesignRefreshPhase.Complete, 0.8f, labels))
        assertNull(codesignVisibleRefreshCaption(CodesignRefreshPhase.Complete, 0.2f, labels))
    }
    @Test fun releasedAndInterruptedPresentationReturnsIdle() {
        assertEquals(CodesignRefreshPhase.Threshold, codesignRefreshPhase(1f, false, false))
        assertEquals(CodesignRefreshPhase.Refreshing, codesignRefreshPhase(1f, true, false))
        assertEquals(CodesignRefreshPhase.Complete, codesignRefreshPhase(0.8f, false, true))
        assertEquals(CodesignRefreshPhase.Idle, codesignRefreshPhase(0f, false, true))
        assertEquals(CodesignRefreshPhase.Idle, codesignRefreshPhase(0f, false, false))
        assertEquals(CodesignRefreshPhase.Pulling, codesignRefreshPhase(0.5f, false, false))
    }
}
