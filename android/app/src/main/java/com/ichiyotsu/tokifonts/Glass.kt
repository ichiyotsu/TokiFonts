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
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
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

/** Place before the clip so the monochrome solid capsule retains its unobtrusive edge. */
@Composable
fun Modifier.tokiSolidChromeShadow(shape: Shape, solid: Boolean = !LocalBackdropBlur.current): Modifier =
    if (!solid) this else {
        val darkness = if (LocalDarkTheme.current) .75f else 1f
        shadow(
            elevation = (3f * darkness).dp, shape = shape, clip = false,
            ambientColor = Color.Black.copy(alpha = .10f * darkness),
            spotColor = Color.Black.copy(alpha = .16f * darkness),
        )
    }

/** Top title, back button, filter chips and floating panel use one material recipe. */
@Composable
fun TokiScrollChipBackdrop(
    shape: Shape,
    backdropBlur: Boolean = LocalBackdropBlur.current,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
) {
    val scheme = MaterialTheme.colorScheme
    val preset = LocalGlassVisualization.current
    val frosted = backdropBlur && preset.samplesBlur && TokiBlurCapability.canSampleInWindow && hazeState != null
    Box(
        modifier
            .tokiSolidChromeShadow(shape, solid = !frosted)
            .clip(shape)
            .then(
                if (frosted && hazeState != null)
                    Modifier.tokiContentGlass(hazeState)
                        .background(scheme.surfaceContainer.copy(alpha = preset.veilAlpha))
                        .tokiDirectionalRim(shape)
                else Modifier.background(scheme.surfaceContainer).tokiDirectionalRim(shape),
            ),
    )
}

/** One directional 0.5dp rim; the underlying shadow is outside the clip. */
@Composable
fun Modifier.tokiDirectionalRim(shape: Shape): Modifier {
    val dark = LocalDarkTheme.current
    val top = Color.White.copy(alpha = if (dark) .24f else .7f)
    val bottom = Color.Black.copy(alpha = if (dark) .20f else .08f)
    return border(.5.dp, Brush.verticalGradient(listOf(top, Color.Transparent, bottom)), shape)
}

/** Gaussian source effect faded with a smooth mask; no lens distortion.
 * Uses Haze 2.0.1 real source blur rather than blurring foreground text.
 * For solid/unsupported material, only a matching surface gradient remains.
 */
@Composable
fun TokiProgressiveChrome(state: HazeState, backdropBlur: Boolean, top: Boolean, modifier: Modifier = Modifier) {
    val preset = LocalGlassVisualization.current
    val surface = MaterialTheme.colorScheme.surface
    val active = backdropBlur && preset.samplesBlur && TokiBlurCapability.canSampleInWindow
    val stops = if (top) arrayOf(0f to 1f, .35f to 1f, .65f to .65f, .85f to .15f, 1f to 0f)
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
