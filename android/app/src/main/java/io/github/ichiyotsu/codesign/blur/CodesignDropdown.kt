package io.github.ichiyotsu.codesign.blur

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.haooz.softglass.shape.ContinuousRoundedRectangle

/** Product-neutral implementation of Canvas Test.13 anchored choice geometry.
 * Native Material3 owns popup focus, anchoring, scroll and dismissal.
 * Separate popup windows use an accessible opaque surface rather than
 * pretending to sample a backdrop in a different window.
 */
val CodesignDropdownCorner = 25.dp
val CodesignDropdownWidth = 200.dp
val CodesignDropdownRowHeight = 48.dp

internal fun dropdownAvailableHeightPx(window: Int, top: Int, bottom: Int, clearance: Int): Int =
    (window - top.coerceAtLeast(0) - bottom.coerceAtLeast(0) - clearance.coerceAtLeast(0)).coerceAtLeast(1)

internal fun dropdownAvailableWidthPx(window: Int, left: Int, right: Int, clearance: Int): Int =
    (window - left.coerceAtLeast(0) - right.coerceAtLeast(0) - clearance.coerceAtLeast(0)).coerceAtLeast(1)

/** Invoke in the trigger's Box, not a fullscreen anchor.
 * focusable=false is only for editable anchors preserving IME input.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodesignDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Dp? = null,
    preferredWidth: Dp = CodesignDropdownWidth,
    focusable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val bounds = LocalWindowInfo.current.containerSize
    val safe = WindowInsets.safeDrawing
    val direction = LocalLayoutDirection.current
    val availableHeight = with(density) {
        dropdownAvailableHeightPx(bounds.height, safe.getTop(density), safe.getBottom(density), 24.dp.roundToPx()).toDp()
    }
    val availableWidth = with(density) {
        dropdownAvailableWidthPx(bounds.width, safe.getLeft(density, direction), safe.getRight(density, direction), 12.dp.roundToPx()).toDp()
    }
    val width = preferredWidth.coerceAtLeast(1.dp).coerceAtMost(availableWidth)
    val cap = maxHeight?.coerceAtLeast(1.dp)?.coerceAtMost(availableHeight) ?: availableHeight
    val shape = remember { ContinuousRoundedRectangle(CodesignDropdownCorner) }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = width, max = availableWidth).heightIn(max = cap),
        offset = DpOffset(0.dp, 6.dp),
        shape = shape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        border = null,
        properties = PopupProperties(focusable = focusable, dismissOnClickOutside = true, dismissOnBackPress = focusable),
        content = content,
    )
}

/** Selection uses a trailing accent check and accessibility state,
 * never a permanent painted selection or redundant caret.
 */
@Composable
fun CodesignDropdownItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = {
            Column {
                Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                summary?.takeUnless { it.isBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        },
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = CodesignDropdownRowHeight).semantics { this.selected = selected },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        trailingIcon = {
            Canvas(Modifier.size(20.dp)) {
                if (selected) {
                    val stroke = 2.dp.toPx()
                    val ink = colors.primary.copy(alpha = if (enabled) 1f else .38f)
                    drawLine(ink, Offset(size.width * .16f, size.height * .54f),
                        Offset(size.width * .40f, size.height * .76f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(size.width * .40f, size.height * .76f),
                        Offset(size.width * .84f, size.height * .24f), stroke, StrokeCap.Round)
                }
            }
        },
    )
}

@Composable
fun CodesignChoiceDropdown(
    options: List<String>,
    selectedIndex: Int,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    CodesignDropdownMenu(expanded, onDismissRequest, modifier) {
        options.forEachIndexed { index, label ->
            CodesignDropdownItem(label, index == selectedIndex, onClick = {
                onSelect(index)
                onDismissRequest()
            })
        }
    }
}
