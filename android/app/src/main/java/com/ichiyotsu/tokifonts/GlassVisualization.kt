package com.ichiyotsu.tokifonts

/**
 * Codesign exterior chrome, derived from the TokiMusic 0.2.2 Android release.
 * P100 is an opaque surface, never a blur effect.
 */
internal enum class GlassVisualization(val percentage: Int, val blurRadiusDp: Float, val veilAlpha: Float) {
    P25(25, 8f, .2125f),
    P50(50, 16f, .425f),
    P75(75, 24f, .6375f),
    P100(100, 0f, 1f);

    val samplesBlur: Boolean get() = this != P100
    val tintScale: Float get() = percentage / 100f

    companion object {
        val default = P50
        fun fromPercentage(value: Int): GlassVisualization = entries.firstOrNull { it.percentage == value } ?: default
        fun migrateLegacy(enabled: Boolean): GlassVisualization = if (enabled) default else P100
    }
}
