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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
    const val noise = .02f
    fun tints(dark: Boolean, strength: Float): List<HazeColorEffect> = if (dark) {
        listOf(HazeColorEffect.tint(Color.White.copy(alpha = .30f * strength)))
    } else {
        listOf(
            HazeColorEffect.tint(Color(0xFF2A2622).copy(alpha = .16f * strength)),
            HazeColorEffect.tint(Color.White.copy(alpha = .46f * strength)),
        )
    }
    fun fallback(dark: Boolean, strength: Float): Color =
        if (dark) Color.Black.copy(alpha = maxOf(.12f, .45f * strength))
        else Color.White.copy(alpha = maxOf(.18f, .72f * strength))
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
                        .border(1.dp, scheme.outlineVariant.copy(alpha = .45f), shape)
                else Modifier.background(scheme.surfaceContainer),
            ),
    )
}
