package com.ichiyotsu.tokifonts

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeFeatureFlags
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalBackdropBlur = compositionLocalOf { true }
internal val LocalGlassVisualization = compositionLocalOf { GlassVisualization.default }

/** Background recording belongs to the scrolling content, not to the floating surfaces. */
@OptIn(ExperimentalHazeApi::class)
object TokiBlurCapability {
    init { HazeFeatureFlags.isPlatformBackdropEnabled = true }
    val canSampleInWindow: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

object TokiGlassParams {
    const val noise = 0f
    fun tints(dark: Boolean, strength: Float): List<HazeColorEffect> = if (dark) {
        listOf(HazeColorEffect.tint(Color.White.copy(alpha = .30f * strength)))
    } else {
        listOf(
            HazeColorEffect.tint(Color(0xFF2A2622).copy(alpha = .16f * strength)),
            HazeColorEffect.tint(Color.White.copy(alpha = .46f * strength)),
        )
    }
    fun fallback(dark: Boolean, strength: Float): Color =
        if (dark) Color(0xFF222227) else Color(0xFFF5F5F7)
}

internal fun tokiBlurStyle(dark: Boolean, preset: GlassVisualization = GlassVisualization.default): HazeBlurStyle =
    HazeBlurStyle {
        blurEnabled(preset.samplesBlur)
        blurRadius(preset.blurRadiusDp.dp)
        noiseFactor(TokiGlassParams.noise)
        backgroundColor(Color.Transparent)
        colorEffects(TokiGlassParams.tints(dark, preset.tintScale))
        fallbackColorEffect(HazeColorEffect.tint(TokiGlassParams.fallback(dark, preset.tintScale)))
    }

@Composable
fun Modifier.tokiGlass(state: HazeState): Modifier {
    val preset = LocalGlassVisualization.current
    if (!preset.samplesBlur || !TokiBlurCapability.canSampleInWindow) return this
    return hazeBlur(
        input = HazeInput.Backdrop(state),
        style = tokiBlurStyle(LocalDarkTheme.current, preset),
        performanceMode = HazePerformanceMode.Quality,
    )
}

/** Sources avoids dark edges when a floating capsule is resized or moved. */
@Composable
fun Modifier.tokiContentGlass(state: HazeState): Modifier {
    val preset = LocalGlassVisualization.current
    if (!preset.samplesBlur || !TokiBlurCapability.canSampleInWindow) return this
    return hazeBlur(
        input = HazeInput.Sources(state),
        style = tokiBlurStyle(LocalDarkTheme.current, preset),
        performanceMode = HazePerformanceMode.Quality,
    )
}

@Composable
fun tokiChrome(state: HazeState, backdropBlur: Boolean): Modifier = tokiContentChrome(state, backdropBlur)

@Composable
fun tokiContentChrome(state: HazeState, backdropBlur: Boolean): Modifier {
    val palette = MaterialTheme.colorScheme
    val preset = LocalGlassVisualization.current
    return if (backdropBlur && preset.samplesBlur && TokiBlurCapability.canSampleInWindow) {
        Modifier.tokiContentGlass(state).background(palette.surfaceContainer.copy(alpha = preset.veilAlpha))
    } else {
        Modifier.background(palette.surfaceContainer)
    }
}

/** Shared quiet chrome; no double shadows, bright edge or lens highlight. */
internal fun chromeRimAlpha(dark: Boolean) = if (dark) .10f else .06f
internal fun chromeShadowDp(dark: Boolean) = if (dark) 1.dp else 1.5.dp

@Composable
fun Modifier.tokiChromeShadow(shape: Shape): Modifier =
    shadow(
        elevation = chromeShadowDp(LocalDarkTheme.current), shape = shape, clip = false,
        ambientColor = Color.Black.copy(alpha = .08f),
        spotColor = Color.Black.copy(alpha = .10f),
    )

/** Compatibility entry point for existing chrome callers. */
@Composable
fun Modifier.tokiSolidChromeShadow(shape: Shape, solid: Boolean = !LocalBackdropBlur.current): Modifier =
    if (solid) tokiChromeShadow(shape) else this

/** Top title, back button, filter chips and floating panel use one material recipe. */
@Composable
fun TokiScrollChipBackdrop(
    shape: Shape,
    backdropBlur: Boolean = LocalBackdropBlur.current,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
    drawShadow: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val preset = LocalGlassVisualization.current
    val frosted = backdropBlur && preset.samplesBlur && TokiBlurCapability.canSampleInWindow && hazeState != null
    Box(
        modifier
            .then(if (drawShadow) Modifier.tokiChromeShadow(shape) else Modifier)
            .clip(shape)
            .then(
                if (frosted && hazeState != null)
                    Modifier.tokiContentGlass(hazeState)
                        .background(scheme.surfaceContainer.copy(alpha = preset.veilAlpha))
                        .tokiNeutralRim(shape)
                else Modifier.background(scheme.surfaceContainer).tokiNeutralRim(shape),
            ),
    )
}

/** Single neutral rim, no gradient, refraction or specular edge. */
@Composable
fun Modifier.tokiNeutralRim(shape: Shape): Modifier =
    border(.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = chromeRimAlpha(LocalDarkTheme.current)), shape)

/** Gaussian source effect faded with a smooth mask; no lens distortion.
 * Uses Haze 2.0.1 real source blur rather than blurring foreground text.
 * For solid/unsupported material, only a matching surface gradient remains.
 */
internal val ChromeFadeTail = 24.dp
internal fun progressiveTopFadeStart(opaqueHeight: Dp): Float =
    (opaqueHeight.value.coerceAtLeast(0f) / (opaqueHeight.value.coerceAtLeast(0f) + ChromeFadeTail.value)).coerceIn(0f, 1f)

@Composable
fun TokiProgressiveChrome(
    state: HazeState, backdropBlur: Boolean, top: Boolean,
    modifier: Modifier = Modifier, opaqueTopHeight: Dp = 0.dp,
) {
    val preset = LocalGlassVisualization.current
    val surface = MaterialTheme.colorScheme.surface
    val active = backdropBlur && preset.samplesBlur && TokiBlurCapability.canSampleInWindow
    val start = progressiveTopFadeStart(opaqueTopHeight)
    val stops = if (top) arrayOf(0f to 1f, start to 1f,
        (start + (1f - start) * .25f) to .84375f,
        (start + (1f - start) * .5f) to .5f,
        (start + (1f - start) * .75f) to .15625f, 1f to 0f)
       else arrayOf(0f to 0f, .15f to .15f, .35f to .65f, .65f to 1f, 1f to 1f)
    val colors = stops.map { (position, alpha) -> position to Color.Black.copy(alpha = alpha) }.toTypedArray()
    val effect = if (active) Modifier.hazeBlur(
        input = HazeInput.Sources(state),
        style = HazeBlurStyle {
            blurEnabled(true)
            blurRadius(preset.blurRadiusDp.dp)
            mask(Brush.verticalGradient(*colors))
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(surface))
        },
        performanceMode = HazePerformanceMode.Balanced,
    ) else Modifier.background(Brush.verticalGradient(*stops.map { (position, alpha) -> position to surface.copy(alpha = alpha) }.toTypedArray()))
    Box(modifier.then(effect))
}
