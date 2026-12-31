@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import io.github.ichiyotsu.codesign.blur.CodesignDockItem
import io.github.ichiyotsu.codesign.blur.CodesignIconDock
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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.sp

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
    val s by animateFloatAsState(
        targetValue = if (pressed) scale else 1f,
        animationSpec = if (LocalReduceMotion.current) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = s
        scaleY = s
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

/** Codesign shared icon dock; app-owned independent action retains its existing behaviour. */
val BottomBarHeight = 72.dp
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
        val inset = 8.dp
        // Same 72dp outer / 56dp selected item as Codesign; compact in very narrow split-screen.
        val available = (maxWidth - 64.dp - inset * 2).coerceAtLeast(1.dp)
        val itemWidth = 64.dp.coerceAtMost((available / entries.size).coerceAtLeast(1.dp))
        val dark = LocalDarkTheme.current
        val ink = if (dark) Color(0xFFF3F3F5) else Color(0xFF19191D)
        val items = remember(entries) { entries.map { CodesignDockItem(RoundedIconByName.getValue(it.icon), it.label) } }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            CodesignIconDock(
                items = items,
                selectedIndex = selected,
                onSelect = onSelect,
                glass = Modifier.tokiSolidChromeShadow(shape, solid = solidStroke)
                    .clip(shape).then(barGlass).tokiDirectionalRim(shape),
                ink = ink, dark = dark, reduceMotion = reduceMotion,
                itemWidth = itemWidth, horizontalInset = inset,
                modifier = Modifier.testTag("bottom-nav-capsule"),
            )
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
    Box(modifier.requiredSize(56.dp).tokiSolidChromeShadow(CircleShape, solid = solidFill)) {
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
                    .tokiDirectionalRim(CircleShape)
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
