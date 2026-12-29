package com.ichiyotsu.tokifonts

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState

/**
 * 全 App 唯一的顶栏（主页面、字体详情、教程列表与详情共用）：
 * 标题只用一个文字角色（headlineMedium、粗体），返回键是 56dp 圆 chip。
 * 返回键与标题默认就带同一块磨砂（或实色退路），不随滚动出现或消失；
 * 两者间距固定 12dp。能采样时色块只做与底栏相同的磨砂，标题直接放在
 * 磨砂上，不再叠实色。不能采样时是不透明表面加与实心底栏同粗的描边。
 * 字始终用 onSurface。
 *（对照 TokiStudio `ui/components/Common.kt` 的 OverlayTitleHeader，同一 commit 的 TokiUI 仓库；
 * 返回图标用本 App 的 Symbol 字体字形，与底栏图标同一套。）
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverlayTitleHeader(
    title: String,
    onBack: (() -> Unit)?,
    onHeightMeasured: (Dp) -> Unit,
    backdropBlur: Boolean,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    /**
     * 字体列表页的菜单键：有它时顶栏左端显示三条线（开左边栏）而不是返回键；
     * 与 onBack 二选一，详情页、教程页仍用返回键。
     */
    onMenuClick: (() -> Unit)? = null,
    /**
     * 顶栏右端的动作位：与标题组分开、单独贴右（对照 TokiMusic 顶栏头像的
     * SpaceBetween 双组结构），字体列表页放一键下载的头像式独立圆钮，其他页不传。
     */
    trailing: (@Composable () -> Unit)? = null,
    titleBadge: (@Composable () -> Unit)? = null,
    secondaryTitle: String? = null,
) {
    val density = LocalDensity.current
    val content = MaterialTheme.colorScheme.onSurface
    val titleShape = RoundedCornerShape(percent = 50)
    // Measure the entire header once, including both independent capsule rows and
    // the system inset, so scroll content always starts below visible chrome.
    Column(
        modifier.fillMaxWidth()
            .onSizeChanged { onHeightMeasured(with(density) { it.height.toDp() }) }
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.Start,
    ) {
      Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // 左组贴左：菜单/返回 chip 与标题胶囊固定 12dp 间距，标题在组内截断
        // （对照 TokiMusic OverlayTitleHeader 的双组结构）。
        Row(
            Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                TokiScrollBackChip(
                    backdropBlur = backdropBlur,
                    hazeState = hazeState,
                    onClick = onBack,
                )
                if (title.isNotBlank()) Spacer(Modifier.width(TokiSpacing.md))
            } else if (onMenuClick != null) {
                TokiCircleIconChip(
                    icon = "menu",
                    label = "菜单",
                    backdropBlur = backdropBlur,
                    hazeState = hazeState,
                    onClick = onMenuClick,
                )
                Spacer(Modifier.width(TokiSpacing.md))
            }
            if (title.isNotBlank()) Box(
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 56.dp)
                    .testTag("primary-title-capsule")
                    .tokiChromeShadow(titleShape)
                    .clip(titleShape),
                contentAlignment = Alignment.CenterStart,
            ) {
                TokiScrollChipBackdrop(
                    shape = titleShape,
                    backdropBlur = backdropBlur,
                    hazeState = hazeState,
                    modifier = Modifier.matchParentSize(),
                    drawShadow = false,
                )
                Row(
                    Modifier.padding(horizontal = TokiSpacing.titleGlyphInset),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        title, modifier = Modifier.weight(1f, fill = false),
                        fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold,
                        color = content, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    titleBadge?.invoke()
                }
            }
        }
        if (trailing != null) {
            // 右组贴右：与左组至少隔 12dp，其余空间全归两组之间，
            // trailing 单独一个落在右端（TokiMusic 头像的落位方式）。
            Box(Modifier.padding(start = TokiSpacing.md)) {
                trailing()
            }
        }
      }
      if (!secondaryTitle.isNullOrBlank()) {
        Box(
            Modifier.padding(top = 4.dp, bottom = 4.dp)
                .heightIn(min = 48.dp)
                .testTag("secondary-title-capsule")
                .tokiChromeShadow(titleShape).clip(titleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            TokiScrollChipBackdrop(
                shape = titleShape,
                backdropBlur = backdropBlur,
                hazeState = hazeState,
                modifier = Modifier.matchParentSize(),
                drawShadow = false,
            )
            OverflowSubtitle(secondaryTitle, Modifier.padding(horizontal = TokiSpacing.titleGlyphInset))
        }
      }
    }
}

internal fun shouldMarquee(textWidthPx: Int, availableWidthPx: Int, reduced: Boolean): Boolean =
    !reduced && availableWidthPx > 0 && textWidthPx > availableWidthPx

/** Only overflow scrolls; the mask belongs to the text layer, never the capsule. */
@Composable
private fun OverflowSubtitle(text: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
    val measurer = rememberTextMeasurer()
    val reduced = LocalReduceMotion.current
    val textWidth = measurer.measure(text, style = style, softWrap = false, maxLines = 1).size.width
    var width by remember { mutableIntStateOf(0) }
    val overflowing = width > 0 && textWidth > width
    val marquee = shouldMarquee(textWidth, width, reduced)
    val faded = if (overflowing && !reduced) Modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val edge = (12.dp.toPx() / size.width.coerceAtLeast(1f)).coerceAtMost(.25f)
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, edge to Color.Black,
                    (1f - edge) to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn,
            )
        } else Modifier
    Text(
        text, modifier = modifier.onSizeChanged { width = it.width }.then(faded)
            .then(if (marquee) Modifier.basicMarquee(iterations = Int.MAX_VALUE,
                initialDelayMillis = 1500, repeatDelayMillis = 1800, velocity = 20.dp)
                else Modifier),
        style = style, color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1, softWrap = false,
        overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

/**
 * 顶栏的 56dp 圆形玻璃图标键（返回、菜单共用同一套）：
 * 默认就带磨砂（与标题同一套），不随滚动变化；长按弹出名称。
 * （一键下载不在此列——它用下面的 48dp 头像式独立圆钮。）
 */
@Composable
fun TokiCircleIconChip(
    icon: String,
    label: String,
    backdropBlur: Boolean,
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val content = MaterialTheme.colorScheme.onSurface
    // 顶栏按钮的长按标签一律出在按钮下方（用户要求），不挡顶栏也不出屏幕。
    TokiLongPressLabel(label, modifier, below = true) {
        Box(
            Modifier
                .size(56.dp)
                .tokiChromeShadow(CircleShape)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    enabled = enabled,
                ) { onClick() }
                .pressScale(interaction)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            TokiScrollChipBackdrop(
                shape = CircleShape,
                backdropBlur = backdropBlur,
                hazeState = hazeState,
                modifier = Modifier.matchParentSize(),
                    drawShadow = false,
            )
            Symbol(icon, filled = true, size = 24.dp, tint = if (enabled) content else content.copy(alpha = .38f))
        }
    }
}

/**
 * 顶栏右端的头像式独立圆钮（对照 TokiMusic 顶栏头像：48dp 圆、单独贴右、
 * 不与标题 chip 成组）：尺寸与落位照头像——48dp 圆 + 图标键形态；本 App 没有
 * 头像图，圆的实体沿用顶栏同一套磨砂 disc，图标 24dp 与 chip 键一致。
 * 只给 trailing 动作位用（字体列表页的一键下载），菜单/返回仍用 56dp chip。
 */
@Composable
fun TokiHeaderAvatarButton(
    icon: String,
    label: String,
    backdropBlur: Boolean,
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val content = MaterialTheme.colorScheme.onSurface
    // 顶栏按钮的长按标签一律出在按钮下方（用户要求），不挡顶栏也不出屏幕。
    TokiLongPressLabel(label, modifier, below = true) {
        Box(
            Modifier
                .size(56.dp)
                .tokiChromeShadow(CircleShape)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    enabled = enabled,
                ) { onClick() }
                .pressScale(interaction)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            TokiScrollChipBackdrop(
                shape = CircleShape,
                backdropBlur = backdropBlur,
                hazeState = hazeState,
                modifier = Modifier.matchParentSize(),
                    drawShadow = false,
            )
            Symbol(icon, filled = true, size = 24.dp, tint = if (enabled) content else content.copy(alpha = .38f))
        }
    }
}

/** 返回键自己的大圆角色块，高度和标题胶囊对齐。默认就带磨砂（与标题同一套），不随滚动变化。 */
@Composable
fun TokiScrollBackChip(
    backdropBlur: Boolean,
    hazeState: HazeState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TokiCircleIconChip(
        icon = "arrow_back",
        label = "返回",
        backdropBlur = backdropBlur,
        hazeState = hazeState,
        onClick = onClick,
        modifier = modifier,
    )
}
