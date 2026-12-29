@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import kotlin.math.abs
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

data class NavEntry(val icon: String, val label: String)

/**
 * 按压缩放：幅度 0.92，动画规格不写死弹簧常数，直接读当前主题的
 * MotionScheme.fastSpatialSpec() —— 切换 expressive/standard 或开减少
 * 动效时，全 App 的按压手感随主题一起变。
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    scale: Float = 0.92f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = LocalReduceMotion.current
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, reduced) {
        held = false
        if (pressed && !reduced) {
            delay(220)
            held = true
        }
    }
    val (targetX, targetY) = chromePressTarget(pressed, held, reduced, scale)
    val sx by animateFloatAsState(targetX,
        animationSpec = if (reduced) snap() else spring(dampingRatio = .98f, stiffness = 438.65f),
        label = "chromePressX")
    val sy by animateFloatAsState(targetY,
        animationSpec = if (reduced) snap() else spring(dampingRatio = .98f, stiffness = 438.65f),
        label = "chromePressY")
    return this.graphicsLayer {
        scaleX = sx.coerceAtMost(1.10f)
        scaleY = sy.coerceAtMost(1.08f)
        clip = true
    }
}

/**
 * 只显示图标的控件，长按弹出功能名称。Material 3 的 [PlainTooltip]：
 * 短按仍走原来的点击，长按才出现名称。名称同时是无障碍朗读文本。
 */
@Composable
fun TokiLongPressLabel(
    label: String,
    modifier: Modifier = Modifier,
    below: Boolean = false,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            if (below) TooltipAnchorPosition.Below else TooltipAnchorPosition.Above,
        ),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        content()
    }
}

/** 底栏仍使用 TokiFonts 的玻璃、图标及独立动作钮；只移植 TokiMusic 的跟手 pill。 */
val BottomBarHeight = 72.dp
internal val BottomBarItemHeight = 56.dp
internal val BottomBarInset = 8.dp
internal fun chromePressTarget(pressed: Boolean, held: Boolean, reduced: Boolean, shortScale: Float = .92f): Pair<Float, Float> =
    when {
        reduced || !pressed -> 1f to 1f
        held -> 1.10f to 1.08f
        else -> shortScale.coerceIn(.9f, 1f) to shortScale.coerceIn(.9f, 1f)
    }
internal fun dockItemWidth(availableWidth: Dp, count: Int): Dp =
    if (count <= 0) 0.dp else minOf(64.dp, (availableWidth - 56.dp - 8.dp - BottomBarInset * 2).coerceAtLeast(0.dp) / count)
internal fun bottomDockSpacing(nav: Dp): Dp = maxOf(nav + 2.dp, 22.dp)

@Composable
fun ExpressiveBottomBar(
    entries: List<NavEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    actionIcon: String,
    actionDescription: String,
    onAction: () -> Unit,
    glass: Modifier,
    barGlass: Modifier,
    solidStroke: Boolean,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    systemBottom: Dp = 0.dp,
) {
    if (entries.isEmpty()) return
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = bottomDockSpacing(systemBottom) - systemBottom)
            .semantics { contentDescription = "主导航" },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(percent = 50)
        val inset = BottomBarInset
        // TokiMusic 0.2.2: 64dp nominal slots, 56dp item, 8dp inset and side gap.
        val itemWidth = dockItemWidth(maxWidth, entries.size).coerceAtLeast(1.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Box(
                if (reduceMotion) Modifier
                else Modifier.animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
            ) {
                Box(
                    Modifier.matchParentSize().tokiChromeShadow(shape).clip(shape).then(barGlass).tokiNeutralRim(shape),
                )
                SlidingNavItems(entries, selected, itemWidth, onSelect, reduceMotion, Modifier.padding(inset))
            }
            TokiSideActionButton(
                icon = actionIcon,
                contentDescription = actionDescription,
                onClick = onAction,
                glass = glass,
                solidFill = solidStroke,
            )
        }
    }
}

internal fun isBottomNavDragStart(horizontal: Float, vertical: Float, touchSlop: Float): Boolean =
    horizontal > touchSlop && horizontal >= vertical

@Composable
private fun SlidingNavItems(
    entries: List<NavEntry>,
    selected: Int,
    itemWidth: Dp,
    onSelect: (Int) -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic by rememberUpdatedState(LocalHapticFeedback.current)
    val commit by rememberUpdatedState(onSelect)
    val currentSelection by rememberUpdatedState(selected)
    val settled = selected.coerceIn(0, entries.lastIndex)
    // Normalized slot coordinates keep the capsule centered when the viewport changes.
    val center = remember { Animatable(settled.toFloat()) }
    val lift = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragSlot by remember { mutableStateOf<Float?>(null) }
    var dragStartedAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(settled, dragging, reduceMotion) {
        if (!dragging) {
            dragSlot?.let { center.snapTo(it) }
            dragSlot = null
            if (reduceMotion) center.snapTo(settled.toFloat())
            else center.animateTo(settled.toFloat(), spring(dampingRatio = .98f, stiffness = 438.65f))
        }
    }
    // Lifting on DOWN flashes the old selection while the user taps a different tab.
    // Only a horizontal drag that exceeds touch slop should lift the indicator.
    LaunchedEffect(dragging, reduceMotion) {
        if (reduceMotion) lift.snapTo(0f)
        else {
            if (!dragging && dragStartedAt != 0L) {
                delay((220L - (android.os.SystemClock.uptimeMillis() - dragStartedAt)).coerceAtLeast(0L))
            }
            lift.animateTo(if (dragging) 1f else 0f, spring(dampingRatio = 1f, stiffness = 631.65f))
        }
    }

    Box(modifier) {
        Box(
            Modifier.testTag("bottom-nav-capsule").pointerInput(entries.size, itemWidth, rtl) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val slotWidth = size.width.toFloat() / entries.size
                    if (slotWidth <= 0f) return@awaitEachGesture
                    var hovered = currentSelection
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (event.changes.any { it.id != down.id && it.pressed }) break
                            if (change.isConsumed) break
                            if (!change.pressed) {
                                if (dragging) {
                                    val slot = bottomNavSlot(change.position.x, slotWidth, entries.size, rtl)
                                    val target = bottomNavIndex(slot, entries.size)
                                    dragSlot = slot
                                    change.consume()
                                    if (target != currentSelection) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        commit(target)
                                    }
                                }
                                break
                            }
                            val dx = abs(change.position.x - down.position.x)
                            val dy = abs(change.position.y - down.position.y)
                            if (!dragging && dy > viewConfiguration.touchSlop && dy > dx) break
                            if (dragging || isBottomNavDragStart(dx, dy, viewConfiguration.touchSlop)) {
                                if (!dragging) dragStartedAt = android.os.SystemClock.uptimeMillis()
                                dragging = true
                                change.consume()
                                val slot = bottomNavSlot(change.position.x, slotWidth, entries.size, rtl)
                                dragSlot = slot
                                val target = bottomNavIndex(slot, entries.size)
                                if (target != hovered) {
                                    hovered = target
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    } finally {
                        dragging = false
                    }
                }
            },
        ) {
            val slot = { dragSlot ?: center.value }
            val liftAmount = { lift.value }
            val pill = tokiPillColor()
            val capsuleShape = RoundedCornerShape(percent = 50)
            val shadow = chromeShadowDp(LocalDarkTheme.current)
            // Indicator is a sibling of the icons: no row clip can cut off the lifted pill.
            Box(Modifier.align(Alignment.CenterStart).size(itemWidth, BottomBarItemHeight).graphicsLayer {
                val stretchX = 1f + .10f * liftAmount().coerceIn(0f, 1f)
                val stretchY = 1f + .08f * liftAmount().coerceIn(0f, 1f)
                translationX = slot() * size.width * if (rtl) -1f else 1f
                scaleX = stretchX
                scaleY = stretchY
                shadowElevation = shadow.toPx() * liftAmount()
                shape = capsuleShape
                clip = false
            }.background(pill, capsuleShape))
            Row(verticalAlignment = Alignment.CenterVertically) {
                entries.forEachIndexed { index, entry ->
                    ExpressiveNavItem(entry, index == selected, itemWidth, iconScale = {
                        1f + .08f * liftAmount().coerceIn(0f, 1f) * (1f - abs(slot() - index)).coerceIn(0f, 1f)
                    }) { onSelect(index) }
                }
            }
        }
    }
}

/**
 * 宽窗口导航：官方 NavigationRail（TokiStudio 同款结构），动作钮放 header。
 * 替换掉之前的自绘侧栏，目的地与动作钮保持不变。
 */
@Composable
fun TokiNavRail(
    entries: List<NavEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    actionIcon: String,
    actionDescription: String,
    onAction: () -> Unit,
    glass: Modifier,
    solidFill: Boolean,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        header = {
            TokiSideActionButton(
                icon = actionIcon,
                contentDescription = actionDescription,
                onClick = onAction,
                glass = glass,
                solidFill = solidFill,
            )
        },
    ) {
        entries.forEachIndexed { index, entry ->
            NavigationRailItem(
                selected = index == selected,
                onClick = { onSelect(index) },
                icon = {
                    Symbol(entry.icon, filled = index == selected, size = 22.dp)
                },
                label = { Text(entry.label) },
            )
        }
    }
}

/**
 * 选中 pill 色（照搬 TokiMusic `ui/theme/TokiMusicColors.kt` 的
 * tokiPillColor）：深色 #54545F / 浅色 #D9D6E2，按 [LocalDarkTheme] 取。
 */
@Composable
private fun tokiPillColor(): Color = MaterialTheme.colorScheme.primaryContainer

/**
 * 导航项：固定 64dp × 56dp 的纯图标盒子，盒子本身就是 pill
 *（对照 TokiMusic FloatingNavBar 的 NavItem）。选中态只看 pill
 * 背景，图标恒 filled、恒 onSurface，两态同款同色。
 */
@Composable
private fun ExpressiveNavItem(
    entry: NavEntry,
    selected: Boolean,
    itemWidth: Dp,
    iconScale: () -> Float,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    TokiLongPressLabel(entry.label) {
        Box(
            Modifier
                .size(width = itemWidth, height = BottomBarItemHeight)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(color = scheme.primary.copy(alpha = 0.28f)),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    },
                )
                .pressScale(interaction)
                .semantics {
                    role = Role.Tab
                    this.selected = selected
                    contentDescription = entry.label
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.graphicsLayer {
                val scale = iconScale()
                scaleX = scale
                scaleY = scale
            }) {
                Symbol(entry.icon, filled = true, size = 24.dp, tint = if (selected) scheme.onPrimaryContainer else scheme.onSurface)
            }
        }
    }
}

/**
 * 底栏旁的独立圆形玻璃按钮：胶囊外右侧、与胶囊间隔 8dp 的一颗独立按钮，
 * 56dp 圆形玻璃，与胶囊条目同高，玻璃与胶囊同一层 tokiGlass。
 * 玻璃关闭时（莫奈悬浮底栏）：不画玻璃也不描边，整个圆填当前底栏边框色
 * （primary），图标改 onPrimary。调用方用 [solidFill] 与底栏的 solidStroke
 * 取同一个状态。
 *（对照 TokiStudio `ui/components/Common.kt` 的 TokiSideActionButton。）
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TokiSideActionButton(
    icon: String,
    contentDescription: String,
    onClick: () -> Unit,
    glass: Modifier,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    solidFill: Boolean = false,
) {
    val accessibilityLabel = contentDescription
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val tooltipState = rememberTooltipState()
    // 布局和命中都锁在 56dp 圆里。模糊和按压缩放不能画出这个圆，
    // 否则动画过程中会盖住旁边的胶囊。可见间距仍由外层 8dp 决定。
    Box(modifier.requiredSize(56.dp).tokiChromeShadow(CircleShape)) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(contentDescription) } },
            state = tooltipState,
            // 已有长按菜单时，菜单自己占用长按，名称提示不再一起弹出——
            // 提示浮在按钮上方，会被随后弹出的菜单盖住。
            enableUserInput = onLongClick == null,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .then(glass)
                    .tokiNeutralRim(CircleShape)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClick()
                        },
                        onLongClick = onLongClick?.let { action ->
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                action()
                            }
                        },
                    )
                    .pressScale(interaction)
                    .semantics {
                        role = Role.Button
                        this.contentDescription = accessibilityLabel
                    },
                contentAlignment = Alignment.Center,
            ) {
                Symbol(
                    icon,
                    filled = true,
                    size = 24.dp,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
