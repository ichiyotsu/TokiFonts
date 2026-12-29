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

    @Test fun compactDockAndSafeBottom() {
        assertEquals(56.dp, BottomBarHeight)
        assertEquals(22.dp, bottomDockSpacing(0.dp))
        assertEquals(22.dp, bottomDockSpacing(16.dp))
        assertEquals(26.dp, bottomDockSpacing(24.dp))
        assertTrue(isBottomNavDragStart(15f, 8f, 10f))
        assertFalse(isBottomNavDragStart(8f, 15f, 10f))
    }
}
