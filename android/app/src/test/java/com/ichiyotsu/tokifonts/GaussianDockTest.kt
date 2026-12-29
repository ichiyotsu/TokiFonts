package com.ichiyotsu.tokifonts

import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class GaussianDockTest {
    @Test fun fourGaussianPresetsAndSolidFallback() {
        assertEquals(listOf(16f, 32f, 48f, 0f), GlassVisualization.entries.map { it.blurRadiusDp })
        assertEquals(GlassVisualization.P50, GlassVisualization.default)
        assertEquals(1f, GlassVisualization.P100.veilAlpha, 0f)
        assertFalse(GlassVisualization.P100.samplesBlur)
        assertTrue(GlassVisualization.P25.samplesBlur)
    }

    @Test fun neutralRimAndShadowAcrossThemes() {
        assertEquals(.06f, chromeRimAlpha(false), 0f)
        assertEquals(.10f, chromeRimAlpha(true), 0f)
        assertEquals(1.5.dp, chromeShadowDp(false))
        assertEquals(1.dp, chromeShadowDp(true))
    }

    @Test fun accessoryTopPaddingCountsHeaderOnce() {
        assertEquals(128.dp, libraryContentTop(64.dp, 48.dp))
        assertEquals(80.dp, libraryContentTop(64.dp, 0.dp))
    }

    @Test fun measuredProgressiveTailAndOverflowOnlyMotion() {
        assertEquals(120f / 144f, progressiveTopFadeStart(120.dp), .0001f)
        assertEquals(24.dp, ChromeFadeTail)
        assertFalse(shouldMarquee(120, 120, false))
        assertFalse(shouldMarquee(121, 120, true))
        assertTrue(shouldMarquee(121, 120, false))
        assertEquals(1.10f to 1.08f, chromePressTarget(true, true, false))
        assertEquals(1f to 1f, chromePressTarget(true, true, true))
        assertEquals(1f to 1f, chromePressTarget(false, true, false))
    }

    @Test fun compactDockAndSafeBottom() {
        assertEquals(72.dp, BottomBarHeight)
        assertEquals(56.dp, BottomBarItemHeight)
        assertEquals(8.dp, BottomBarInset)
        assertEquals(BottomBarHeight, BottomBarItemHeight + BottomBarInset * 2)
        assertEquals(64.dp, dockItemWidth(400.dp, 3))
        assertEquals(56.dp, dockItemWidth(248.dp, 3))
        assertEquals(22.dp, bottomDockSpacing(0.dp))
        assertEquals(22.dp, bottomDockSpacing(16.dp))
        assertEquals(26.dp, bottomDockSpacing(24.dp))
        assertTrue(isBottomNavDragStart(15f, 8f, 10f))
        assertFalse(isBottomNavDragStart(8f, 15f, 10f))
    }
}
