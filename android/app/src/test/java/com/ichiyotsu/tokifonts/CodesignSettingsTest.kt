package com.ichiyotsu.tokifonts

import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class CodesignSettingsTest {
    @Test fun unlockNeedsExactlyFiveConsecutiveTaps() {
        val tap = HiddenTestUnlock()
        for (t in 0..3) assertFalse(tap.tap(100L * t))
        assertTrue(tap.tap(400L))
        assertFalse(tap.tap(500L))
    }

    @Test fun longGapTotalWindowAndTimeRegressionResetSequence() {
        val tap = HiddenTestUnlock()
        assertFalse(tap.tap(0))
        assertFalse(tap.tap(100))
        assertFalse(tap.tap(851))
        assertFalse(tap.tap(900))
        assertFalse(tap.tap(1000))
        assertFalse(tap.tap(1100))
        assertTrue(tap.tap(1200))
        val slow = HiddenTestUnlock()
        for (t in listOf(0L, 740L, 1480L, 2220L, 2960L)) assertFalse(slow.tap(t))
        val reversed = HiddenTestUnlock()
        assertFalse(reversed.tap(1000))
        assertFalse(reversed.tap(1100))
        assertFalse(reversed.tap(50))
        for (t in listOf(150L, 250L, 350L)) assertFalse(reversed.tap(t))
        assertTrue(reversed.tap(450L))
    }

    @Test fun pageNeutralColorsAndDefaultVisualizationMatchCodesign() {
        assertEquals(Color.Black, pageColor(true))
        assertEquals(Color.White, pageColor(false))
        assertEquals(GlassVisualization.P50, GlassVisualization.default)
        assertEquals(1f, GlassVisualization.P100.veilAlpha)
        assertFalse(GlassVisualization.P100.samplesBlur)
    }

    @Test fun validatedHexAccentOnly() {
        assertEquals(0xFF123ABC.toInt(), parseDesignAccentHex("#123aBc"))
        assertEquals("#123ABC", designAccentHex(0xFF123ABC.toInt()))
        assertNull(parseDesignAccentHex("#12"))
        assertNull(parseDesignAccentHex("123XYZ"))
        assertNull(parseDesignAccentHex("FF123ABC"))
    }
}
