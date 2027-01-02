package io.github.ichiyotsu.codesign.blur

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Caller-localized captions, in their actual presentation order. */
data class CodesignRefreshLabels(
    val pull: String,
    val release: String,
    val refreshing: String,
    val complete: String,
) {
    fun asList(): List<String> = listOf(pull, release, refreshing, complete)
}

/** Use measured chrome in this container's coordinates, not a fixed status bar. */
fun codesignRefreshIndicatorTop(
    bodyContentTop: Dp,
    chromeBottom: Dp,
    chromeFadeExtent: Dp = 12.dp,
): Dp = maxOf(0.dp, bodyContentTop, chromeBottom.coerceAtLeast(0.dp) + chromeFadeExtent.coerceAtLeast(0.dp))

internal enum class CodesignRefreshPhase { Idle, Pulling, Threshold, Refreshing, Complete }

internal fun codesignRefreshPhase(
    distance: Float, isRefreshing: Boolean, completing: Boolean,
): CodesignRefreshPhase = when {
    distance <= 0.01f -> CodesignRefreshPhase.Idle
    isRefreshing -> CodesignRefreshPhase.Refreshing
    completing -> CodesignRefreshPhase.Complete
    distance >= 1f -> CodesignRefreshPhase.Threshold
    else -> CodesignRefreshPhase.Pulling
}

internal fun codesignVisibleRefreshCaption(
    phase: CodesignRefreshPhase,
    visualProgress: Float,
    labels: CodesignRefreshLabels,
): String? = when (phase) {
    CodesignRefreshPhase.Idle -> null
    CodesignRefreshPhase.Pulling -> labels.pull.takeIf { visualProgress > 0.6f }
    CodesignRefreshPhase.Threshold -> labels.release
    CodesignRefreshPhase.Refreshing -> labels.refreshing.takeIf { visualProgress >= 0.75f }
    CodesignRefreshPhase.Complete -> labels.complete.takeIf { visualProgress > 0.5f }
}

/** Native AndroidX Compose pull gesture with the Canvas-style status ring.
 *
 * Canvas Test.12 used Miuix's engine; that engine consumes *all* nested scroll
 * during refresh/completion, so an ordinary slow/cancelled request traps the
 * page. Use Material3's native vertical-only pull implementation instead.
 * Material3 returns zero consumed offset and fling while refreshing. The
 * indicator itself has no pointer handler. The caller owns actual operation
 * and its terminal status; keep the floating chrome outside the moving body.
 * No Miuix theme/runtime or AGPL product code is required.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodesignPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    labels: CodesignRefreshLabels,
    bodyContentTop: Dp,
    chromeBottom: Dp,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    chromeFadeExtent: Dp = 12.dp,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Gesture distance is intentionally not restored following navigation or
    // Activity recreation; only the caller's real in-flight flag survives.
    val state = remember { PullToRefreshState() }
    val indicatorTop = codesignRefreshIndicatorTop(bodyContentTop, chromeBottom, chromeFadeExtent)
    var sawRefresh by remember { mutableStateOf(false) }
    var completing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            sawRefresh = true
            completing = false
        } else if (sawRefresh) {
            sawRefresh = false
            completing = true
            delay(250)
            completing = false
        }
    }
    // The separate finite presentation transition prevents a cancelled native
    // settle animation from hiding a real in-flight state or leaving it stuck.
    val busyProgress by animateFloatAsState(
        targetValue = if (isRefreshing) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 220),
        label = "codesignRefreshPresentation",
    )
    val distance = maxOf(state.distanceFraction.takeIf(Float::isFinite) ?: 0f, busyProgress)
        .coerceIn(0f, 1.3f)
    val phase = codesignRefreshPhase(distance, isRefreshing, completing)
    val visualProgress = distance.coerceAtMost(1f)
    val caption = codesignVisibleRefreshCaption(phase, visualProgress, labels)
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(phase) {
        if (phase == CodesignRefreshPhase.Threshold && !isRefreshing) {
            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { if (!isRefreshing) onRefresh() },
        modifier = modifier,
        state = state,
        enabled = !isRefreshing,
        indicator = {
            if (phase != CodesignRefreshPhase.Idle) {
                Column(
                    Modifier.align(Alignment.TopCenter)
                        .offset(y = indicatorTop)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CanvasRefreshRing(phase, visualProgress, color, reduceMotion)
                    // Real positioned text has proper accessibility bounds;
                    // no duplicate invisible semantic proxy is required.
                    caption?.let { visibleText ->
                        Text(
                            visibleText,
                            color = color,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        },
    ) {
        // Move only the scrolling body's layout, never the fixed title/filters.
        Box(Modifier.fillMaxSize().padding(top = 56.dp * distance)) { content() }
    }
}

@Composable
private fun CanvasRefreshRing(
    phase: CodesignRefreshPhase,
    progress: Float,
    color: Color,
    reduceMotion: Boolean,
) {
    val rotation = if (phase == CodesignRefreshPhase.Refreshing && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "codesignRefreshRing")
        transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing)),
            label = "ringOrbit",
        ).value
    } else 0f
    Canvas(Modifier.size(20.dp)) {
        val radius = size.minDimension * 0.44f
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        val ink = color.copy(alpha = (if (phase == CodesignRefreshPhase.Complete) progress else progress.coerceAtLeast(0.15f)) * color.alpha)
        drawCircle(ink, radius = radius, style = stroke)
        when (phase) {
            CodesignRefreshPhase.Refreshing, CodesignRefreshPhase.Threshold -> rotate(rotation) {
                drawCircle(ink, radius = 1.8.dp.toPx(), center = Offset(center.x, center.y - radius * 0.7f))
            }
            CodesignRefreshPhase.Complete -> {
                val a = Offset(center.x - radius * 0.45f, center.y)
                val b = Offset(center.x - radius * 0.1f, center.y + radius * 0.3f)
                val c = Offset(center.x + radius * 0.5f, center.y - radius * 0.35f)
                drawLine(ink, a, b, strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(ink, b, c, strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            else -> Unit
        }
    }
}
