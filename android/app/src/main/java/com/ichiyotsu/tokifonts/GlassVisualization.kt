package com.ichiyotsu.tokifonts

/**
 * Codesign exterior chrome, Gaussian Dock, Codesign 2026-12-29.
 * P100 is an opaque surface, never a blur effect.
 */
internal enum class GlassVisualization(val percentage: Int, val blurRadiusDp: Float, val veilAlpha: Float) {
    P25(25, 16f, .2125f),
    P50(50, 32f, .425f),
    P75(75, 48f, .6375f),
    P100(100, 0f, 1f);

    val samplesBlur: Boolean get() = this != P100
    val tintScale: Float get() = percentage / 100f

    companion object {
        val default = P50
        fun fromPercentage(value: Int): GlassVisualization = entries.firstOrNull { it.percentage == value } ?: default
        fun migrateLegacy(enabled: Boolean): GlassVisualization = if (enabled) default else P100
    }
}
