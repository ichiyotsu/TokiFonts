@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ichiyotsu.tokifonts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import dev.chrisbanes.haze.HazeState

/** Codesign native dropdown: separate window, clean rounded outline and no extra frame. */
val TokiMenuShape: Shape = RoundedCornerShape(34.dp)

/** Popup retains native placement, dismissal, focus and keyboard behavior. */
@Composable
fun TokiDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val surface = lerp(scheme.surfaceContainerHigh, scheme.primaryContainer, .7f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = DpOffset(0.dp, 6.dp),
        shape = TokiMenuShape,
        // Native popup is a separate window: opaque semantic container gives a predictable
        // accessible contrast instead of sampling or stacking glass from behind the popup.
        containerColor = if (LocalDarkTheme.current) surface else lerp(surface, Color.White, .08f),
        border = null,
        content = content,
    )
}

/**
 * 下拉菜单里的可选项：文字一律 titleMedium 粗体；
 * 选中项使用强调色胶囊（primary / onPrimary，不缀 ✓），
 * 未选中项是裸字。
 *
 * 间距按 8dp 一档定死（M3 实测值，见下）：
 * - 菜单容器自身上下各留 8dp（M3 `DropdownMenuVerticalPadding`），
 *   所以选项自身左右留 8dp；上下各留 2dp——相邻两项同时选中时，
 *   胶囊之间留出 4dp 缝，不会上下贴合连成一片（2026-11-24 修：
 *   之前上下留 0，细体/常规同时选中时两个胶囊连成一个）。
 *   代价是端部胶囊离菜单边框上下是 10dp（8dp 容器 + 2dp 项距），
 *   比三边等距的 8dp 多 2dp，缝隙优先，可以接受。
 * - 每项仍是 M3 的 48dp 最小高，外加上下 2dp 项距，整项 52dp；
 *   未选中项没有背景，项距只表现为行间距。
 * - 菜单宽度随内容：M3 菜单以 IntrinsicSize.Max 度量，取最长
 *   选项的文本宽，不设固定宽。点选项只切换选中态、不关菜单（多选用）。
 */
@Composable
fun TokiSelectableMenuItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DropdownMenuItem(
        // M3 1.5 没有 MenuItemDefaults（以 AAR 实测为准），颜色直接写在内容上，
        // 不走 colors 参数；未选中态的文字色取 M3 菜单默认值。
        text = {
            Text(
                label,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                color = if (selected) scheme.onPrimary else scheme.onPrimaryContainer,
            )
        },
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = TokiSpacing.sm, vertical = 1.5.dp)
            .then(if (selected) Modifier.clip(CircleShape).background(scheme.primary) else Modifier),
    )
}
