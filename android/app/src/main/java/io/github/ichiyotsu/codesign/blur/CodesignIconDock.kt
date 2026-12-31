package io.github.ichiyotsu.codesign.blur

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.flow.collect

/**
 * Codesign implementation of the Canvas Test.11/TokiMusic floating icon-dock
 * contract. This is product-neutral code: no Canvas AGPL application classes
 * or navigation, account, resource, tooltip or morph implementation copied.
 */
data class CodesignDockItem(
    val icon: ImageVector,
    val label: String,
    val onLongClick: (() -> Unit)? = null,
)

internal fun dockSlotAt(x: Float, itemPx: Float, count: Int, rtl: Boolean): Float {
    if (count <= 0) return .5f
    val width = if (itemPx.isFinite()) itemPx.coerceAtLeast(1f) else 1f
    val slot = (if (x.isFinite()) x / width else .5f).coerceIn(.5f, count - .5f)
    return if (rtl) count - slot else slot
}

internal fun dockSelectedSlot(index: Int, count: Int): Float? =
    if (index in 0 until count) index + .5f else null

/**
 * A single glass sibling behind a single translated selection pill. The parent
 * determines adaptive item width and centers the entire dock including any
 * separate independent circular action. Do not supply a broad bottom overlay
 * or apply another glass effect on individual items.
 *
 * The fixed Canvas visual contract is 72dp outer, 8dp padding, 56dp item,
 * 24dp icon, active tint .12 light/.16 dark, inactive icon .72. The optional
 * overlay can show a transient host-owned action label, never a permanent one.
 * Accessibility label/selected semantics and click target remain on each item.
 */
@Composable
fun CodesignIconDock(
    items: List<CodesignDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    glass: Modifier,
    ink: Color,
    dark: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    itemWidth: Dp = 64.dp,
    horizontalInset: Dp = 8.dp,
    verticalInset: Dp = 8.dp,
    height: Dp = 72.dp,
    itemOverlay: @Composable BoxScope.(index: Int, dragging: Boolean) -> Unit = { _, _ -> },
) {
    if (items.isEmpty()) return

    val n = items.size
    val widthPx = with(LocalDensity.current) { itemWidth.toPx() }
    val rowHeight = (height - verticalInset * 2).coerceAtLeast(1.dp)
    val shape = RoundedCornerShape(percent = 50)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val navigate by rememberUpdatedState(onSelect)
    val latestSelected by rememberUpdatedState(selectedIndex)
    val center = remember(n) { Animatable(dockSelectedSlot(selectedIndex, n) ?: .5f) }
    var draggingSlot by remember(n) { mutableStateOf<Float?>(null) }
    var releaseSlot by remember(n) { mutableStateOf<Float?>(null) }
    val dragging = draggingSlot != null

    // Only the route and one gesture own selection. A visible release sample
    // bridges the gap between gesture completion and spring start, including
    // cancellation. A route change cancels the prior settle and retargets
    // from the current animated value, never from an old destination.
    LaunchedEffect(selectedIndex, dragging, reduceMotion, n) {
        if (dragging) return@LaunchedEffect
        val target = dockSelectedSlot(selectedIndex, n)
        val released = releaseSlot
        if (released != null) {
            center.snapTo(released)
            if (releaseSlot == released) releaseSlot = null
        }
        if (target != null) {
            if (reduceMotion) center.snapTo(target)
            else center.animateTo(target, spring(dampingRatio = .85f, stiffness = 438.64908f))
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // A match-parent sibling leaves the normal row responsible for size.
        // The glass includes the shape, rim, and shadow exactly once.
        Box(Modifier.matchParentSize().then(glass))
        Box(
            Modifier.padding(horizontal = horizontalInset, vertical = verticalInset)
                .pointerInput(n, widthPx, rtl) {
                    fun slot(position: Offset) = dockSlotAt(position.x, widthPx, n, rtl)
                    try {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                releaseSlot = null
                                draggingSlot = slot(it)
                            },
                            onDragEnd = {
                                val released = draggingSlot
                                releaseSlot = released
                                draggingSlot = null
                                if (released != null) {
                                    val index = released.toInt().coerceIn(0, n - 1)
                                    if (index != latestSelected) navigate(index)
                                }
                            },
                            onDragCancel = {
                                releaseSlot = draggingSlot
                                draggingSlot = null
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                draggingSlot = slot(change.position)
                            },
                        )
                    } finally {
                        // Resized/detached/restarted pointer input cannot leave
                        // an abandoned preview selected.
                        if (draggingSlot != null) {
                            releaseSlot = draggingSlot
                            draggingSlot = null
                        }
                    }
                },
        ) {
            if (selectedIndex in 0 until n || draggingSlot != null) {
                Box(
                    Modifier.size(itemWidth, rowHeight)
                        .align(Alignment.CenterStart)
                        .graphicsLayer {
                            val slot = draggingSlot ?: releaseSlot ?: center.value
                            translationX = (slot - .5f) * widthPx * if (rtl) -1f else 1f
                        }
                        .background(ink.copy(alpha = if (dark) .16f else .12f), shape),
                )
            }
            Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val interaction = remember(item.label) { MutableInteractionSource() }
                    var held by remember(item.label) { mutableStateOf(false) }
                    var labelVisible by remember(item.label) { mutableStateOf(false) }
                    LaunchedEffect(interaction) {
                        interaction.interactions.collect { press ->
                            when (press) {
                                is PressInteraction.Press -> held = true
                                is PressInteraction.Release, is PressInteraction.Cancel -> {
                                    held = false
                                    labelVisible = false
                                }
                                else -> Unit
                            }
                        }
                    }
                    LaunchedEffect(dragging, selectedIndex) { labelVisible = false }
                    Box(
                        modifier = Modifier.size(itemWidth, rowHeight)
                            .clip(shape)
                            .combinedClickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onLongClick = item.onLongClick ?: { if (held && !dragging) labelVisible = true },
                                onClick = { navigate(index) },
                            )
                            .semantics {
                                contentDescription = item.label
                                this.selected = selected
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = ink.copy(alpha = if (selected) 1f else .72f),
                            modifier = Modifier.size(24.dp),
                        )
                        if (labelVisible && held && !dragging) CodesignDockLabel(item.label, ink, dark)
                        itemOverlay(index, dragging)
                    }
                }
            }
        }
    }
}

/** A non-focusable anchored label; it lives only through the recognised press. */
@Composable
private fun CodesignDockLabel(label: String, ink: Color, dark: Boolean) {
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val safe = with(LocalDensity.current) { 16.dp.roundToPx() }
    val position = remember(gap, safe) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2)
                    .coerceIn(safe, (windowSize.width - popupContentSize.width - safe).coerceAtLeast(safe))
                val above = anchorBounds.top - popupContentSize.height - gap
                val below = anchorBounds.bottom + gap
                val y = (if (above >= safe) above else below)
                    .coerceIn(safe, (windowSize.height - popupContentSize.height - safe).coerceAtLeast(safe))
                return IntOffset(x, y)
            }
        }
    }
    val shape = RoundedCornerShape(50)
    Popup(
        popupPositionProvider = position,
        properties = PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Box(
            Modifier.widthIn(max = minOf(240, (LocalConfiguration.current.screenWidthDp - 32).coerceAtLeast(1)).dp).heightIn(min = 36.dp)
                .background(if (dark) Color(0xFF27272A) else Color(0xFFF7F7F8), shape)
                .border(.5.dp, ink.copy(alpha = if (dark) .10f else .06f), shape)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
        }
    }
}
