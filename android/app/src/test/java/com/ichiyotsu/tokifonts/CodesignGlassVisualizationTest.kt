package com.ichiyotsu.tokifonts

import org.junit.Assert.*
import org.junit.Test

class CodesignGlassVisualizationTest {
    @Test fun tokensMatchPublishedMusicDesign() {
        assertEquals(listOf(25, 50, 75, 100), GlassVisualization.entries.map { it.percentage })
        assertEquals(listOf(8f, 16f, 24f, 0f), GlassVisualization.entries.map { it.blurRadiusDp })
        assertEquals(listOf(.2125f, .425f, .6375f, 1f), GlassVisualization.entries.map { it.veilAlpha })
        assertEquals(GlassVisualization.P50, GlassVisualization.default)
        assertEquals(listOf(true, true, true, false), GlassVisualization.entries.map { it.samplesBlur })
    }

    @Test fun legacySwitchMigratesWithoutLosingPreference() {
        assertEquals(GlassVisualization.P50, GlassVisualization.migrateLegacy(true))
        assertEquals(GlassVisualization.P100, GlassVisualization.migrateLegacy(false))
        assertEquals(GlassVisualization.P50, GlassVisualization.fromPercentage(-1))
        for (preset in GlassVisualization.entries) {
            assertEquals(preset, GlassVisualization.fromPercentage(preset.percentage))
        }
    }
}
