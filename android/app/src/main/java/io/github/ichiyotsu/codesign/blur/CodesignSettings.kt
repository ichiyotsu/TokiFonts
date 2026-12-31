package io.github.ichiyotsu.codesign.blur

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousClip

/** Product-neutral settings design derived from the verified Canvas Test.11 layout.
 * No Canvas AGPL app navigation, preferences, icon mappings or business code.
 * Uses the separately Apache-2.0 licensed G2 shape renderer already in this module.
 */
enum class CodesignRowPosition { Single, First, Middle, Last }

fun codesignRowPosition(index: Int, count: Int): CodesignRowPosition = when {
    count <= 1 -> CodesignRowPosition.Single
    index <= 0 -> CodesignRowPosition.First
    index >= count - 1 -> CodesignRowPosition.Last
    else -> CodesignRowPosition.Middle
}

internal fun codesignPreferenceRadii(position: CodesignRowPosition): Pair<Int, Int> =
    when (position) {
        CodesignRowPosition.Single -> 12 to 12
        CodesignRowPosition.First -> 12 to 8
        CodesignRowPosition.Middle -> 8 to 8
        CodesignRowPosition.Last -> 8 to 12
    }

@Composable
fun Modifier.codesignPreferenceClip(position: CodesignRowPosition): Modifier {
    val (top, bottom) = codesignPreferenceRadii(position)
    return if (top == bottom) continuousClip(top.dp) else clip(
        ContinuousRoundedRectangle(
            topStart = top.dp, topEnd = top.dp,
            bottomStart = bottom.dp, bottomEnd = bottom.dp,
        ),
    )
}

/** Owns only the content layout. Use the host's measured top chrome padding and
 * root's existing inset policy. opt-in consumeSystemInsets only when the host
 * has not already consumed IME/navigationBars; never add statusBars twice.
 */
@Composable
fun CodesignSettingsBody(
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 24.dp,
    scrollState: ScrollState = rememberScrollState(),
    scrollable: Boolean = true,
    consumeSystemInsets: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val systemInsets = if (consumeSystemInsets) Modifier.imePadding().navigationBarsPadding() else Modifier
    val scroll = if (scrollable) Modifier.verticalScroll(scrollState) else Modifier
    Column(
        modifier.fillMaxWidth().then(systemInsets).then(scroll)
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Compact section heading with an outer neutral G2 card. Inside, use indexed
 * rows to keep the darker inset G2 cards visually continuous as one group.
 */
@Composable
fun CodesignSettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                title,
                Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            )
        }
        Column(
            Modifier.fillMaxWidth().continuousClip(20.dp)
                .background(backgroundColor).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** Decorative icon: adjacent title owns the accessible label. */
@Composable
fun CodesignSettingsLeadingIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Icon(icon, contentDescription = null, modifier = modifier.size(24.dp), tint = tint)
}

/**
 * Direct neutral settings row with actual Canvas dimensions and G2 shape.
 * Consumers keep their existing toggle/dropdown controller in the trailing
 * slot. For standalone controls, leave onClick null and use their own action;
 * for navigation rows use onClick with the default arrow. No fake click,
 * no new network/storage/account ownership.
 */
@Composable
fun CodesignPreferenceRow(
    title: String,
    summary: String? = null,
    position: CodesignRowPosition = CodesignRowPosition.Single,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    showArrow: Boolean = onClick != null,
    trailing: @Composable RowScope.() -> Unit = {},
    bottom: (@Composable () -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = .8f),
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    summaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    role: Role = Role.Button,
    leading: (@Composable () -> Unit)? = null,
) {
    val foregroundAlpha = if (enabled) 1f else .38f
    val action = when {
        onClick != null -> Modifier.clickable(enabled = enabled, role = role, onClick = onClick)
        !enabled -> Modifier.semantics { disabled() }
        else -> Modifier
    }
    Column(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .codesignPreferenceClip(position).background(backgroundColor)
            .then(action).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                Box(contentAlignment = Alignment.Center) { leading() }
            } else if (leadingIcon != null) {
                CodesignSettingsLeadingIcon(leadingIcon, tint = titleColor.copy(alpha = foregroundAlpha))
            }
            Column(Modifier.weight(1f)) {
                Text(title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
                    color = titleColor.copy(alpha = foregroundAlpha))
                if (!summary.isNullOrBlank()) Text(summary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = summaryColor.copy(alpha = foregroundAlpha))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                trailing()
                if (showArrow) CodesignPreferenceChevron(summaryColor.copy(alpha = foregroundAlpha))
            }
        }
        if (bottom != null) Box(Modifier.fillMaxWidth().padding(top = 8.dp)) { bottom() }
    }
}

@Composable
private fun CodesignPreferenceChevron(tint: Color) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(width = 10.dp, height = 16.dp).graphicsLayer { scaleX = if (rtl) -1f else 1f }) {
        val line = Path().apply {
            moveTo(size.width * .22f, size.height * .18f)
            lineTo(size.width * .78f, size.height * .5f)
            lineTo(size.width * .22f, size.height * .82f)
        }
        drawPath(line, tint, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
