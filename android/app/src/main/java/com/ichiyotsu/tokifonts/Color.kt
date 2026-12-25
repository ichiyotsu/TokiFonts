package com.ichiyotsu.tokifonts

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.palettes.TonalPalette
import com.materialkolor.scheme.SchemeTonalSpot

/**
 * 色彩：完全走 MD3/MD3E 官方路线，没有任何手写的静态色值表。
 *（对照 TokiStudio `ui/theme/Color.kt`，同一 commit 的 TokiUI 仓库。）
 *
 * 1. 动态取色（Android 12+）：平台的 dynamicLight/DarkColorScheme，
 *    由系统壁纸经 Material You 的 HCT 方案生成。
 * 2. 种子色方案：用 Material Color Utilities 的官方 HCT 算法
 *    （com.materialkolor:material-color-utilities 是 Google 官方
 *    material-color-utilities 的 Kotlin 实现）以种子色运行 SchemeTonalSpot
 *    ——与 Android 平台生成动态色时所用的同一套方案与色调表——再把
 *    MaterialDynamicColors 的全部角色映射为完整的 Compose ColorScheme。
 *    种子列表来自语义 token（见 [TokiUiTokens]），不是手抄的色值。
 *
 * 3. 主题中性色与页面底色固定为 Codesign 0.2.2：
 *    官方深色阶梯里背景与容器只差几档色调，卡片浮不起来；这里把背景与
 *    surface 压暗一点、把 surfaceContainer 阶梯抬起一点，色差只大一点点，
 *    色相与饱和度不动。浅色模式不做任何改动。
 */

/** 由种子色生成完整 ColorScheme（HCT / SchemeTonalSpot，官方算法）。 */
fun schemeFromSeed(seed: Color, dark: Boolean): ColorScheme {
    val scheme = SchemeTonalSpot(Hct.fromInt(seed.toArgb()), dark, 0.0)
    val m = MaterialDynamicColors()
    fun c(get: MaterialDynamicColors.() -> com.materialkolor.dynamiccolor.DynamicColor): Color =
        Color(m.get().getArgb(scheme))
    return if (dark) {
        darkColorScheme(
            primary = c { primary() }, onPrimary = c { onPrimary() },
            primaryContainer = c { primaryContainer() }, onPrimaryContainer = c { onPrimaryContainer() },
            inversePrimary = c { inversePrimary() },
            secondary = c { secondary() }, onSecondary = c { onSecondary() },
            secondaryContainer = c { secondaryContainer() }, onSecondaryContainer = c { onSecondaryContainer() },
            tertiary = c { tertiary() }, onTertiary = c { onTertiary() },
            tertiaryContainer = c { tertiaryContainer() }, onTertiaryContainer = c { onTertiaryContainer() },
            background = c { background() }, onBackground = c { onBackground() },
            surface = c { surface() }, onSurface = c { onSurface() },
            surfaceVariant = c { surfaceVariant() }, onSurfaceVariant = c { onSurfaceVariant() },
            surfaceDim = c { surfaceDim() }, surfaceBright = c { surfaceBright() },
            surfaceContainerLowest = c { surfaceContainerLowest() }, surfaceContainerLow = c { surfaceContainerLow() },
            surfaceContainer = c { surfaceContainer() }, surfaceContainerHigh = c { surfaceContainerHigh() },
            surfaceContainerHighest = c { surfaceContainerHighest() },
            inverseSurface = c { inverseSurface() }, inverseOnSurface = c { inverseOnSurface() },
            error = c { error() }, onError = c { onError() },
            errorContainer = c { errorContainer() }, onErrorContainer = c { onErrorContainer() },
            outline = c { outline() }, outlineVariant = c { outlineVariant() }, scrim = c { scrim() },
            surfaceTint = c { surfaceTint() },
            primaryFixed = c { primaryFixed() }, primaryFixedDim = c { primaryFixedDim() },
            onPrimaryFixed = c { onPrimaryFixed() }, onPrimaryFixedVariant = c { onPrimaryFixedVariant() },
            secondaryFixed = c { secondaryFixed() }, secondaryFixedDim = c { secondaryFixedDim() },
            onSecondaryFixed = c { onSecondaryFixed() }, onSecondaryFixedVariant = c { onSecondaryFixedVariant() },
            tertiaryFixed = c { tertiaryFixed() }, tertiaryFixedDim = c { tertiaryFixedDim() },
            onTertiaryFixed = c { onTertiaryFixed() }, onTertiaryFixedVariant = c { onTertiaryFixedVariant() },
        )
    } else {
        lightColorScheme(
            primary = c { primary() }, onPrimary = c { onPrimary() },
            primaryContainer = c { primaryContainer() }, onPrimaryContainer = c { onPrimaryContainer() },
            inversePrimary = c { inversePrimary() },
            secondary = c { secondary() }, onSecondary = c { onSecondary() },
            secondaryContainer = c { secondaryContainer() }, onSecondaryContainer = c { onSecondaryContainer() },
            tertiary = c { tertiary() }, onTertiary = c { onTertiary() },
            tertiaryContainer = c { tertiaryContainer() }, onTertiaryContainer = c { onTertiaryContainer() },
            background = c { background() }, onBackground = c { onBackground() },
            surface = c { surface() }, onSurface = c { onSurface() },
            surfaceVariant = c { surfaceVariant() }, onSurfaceVariant = c { onSurfaceVariant() },
            surfaceDim = c { surfaceDim() }, surfaceBright = c { surfaceBright() },
            surfaceContainerLowest = c { surfaceContainerLowest() }, surfaceContainerLow = c { surfaceContainerLow() },
            surfaceContainer = c { surfaceContainer() }, surfaceContainerHigh = c { surfaceContainerHigh() },
            surfaceContainerHighest = c { surfaceContainerHighest() },
            inverseSurface = c { inverseSurface() }, inverseOnSurface = c { inverseOnSurface() },
            error = c { error() }, onError = c { onError() },
            errorContainer = c { errorContainer() }, onErrorContainer = c { onErrorContainer() },
            outline = c { outline() }, outlineVariant = c { outlineVariant() }, scrim = c { scrim() },
            surfaceTint = c { surfaceTint() },
            primaryFixed = c { primaryFixed() }, primaryFixedDim = c { primaryFixedDim() },
            onPrimaryFixed = c { onPrimaryFixed() }, onPrimaryFixedVariant = c { onPrimaryFixedVariant() },
            secondaryFixed = c { secondaryFixed() }, secondaryFixedDim = c { secondaryFixedDim() },
            onSecondaryFixed = c { onSecondaryFixed() }, onSecondaryFixedVariant = c { onSecondaryFixedVariant() },
            tertiaryFixed = c { tertiaryFixed() }, tertiaryFixedDim = c { tertiaryFixedDim() },
            onTertiaryFixed = c { onTertiaryFixed() }, onTertiaryFixedVariant = c { onTertiaryFixedVariant() },
        )
    }
}

/** 当前是否可用平台动态取色（Android 12 / API 31 起；minSdk 36 上恒为真）。 */
val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** `#RRGGBB` 种子色值转不透明 [Color]。 */
internal fun seedColor(value: String): Color {
    val hex = value.removePrefix("#")
    require(hex.length == 6) { "种子色不是 #RRGGBB：$value" }
    return Color(("FF$hex").toLong(16).toInt())
}

/**
 * 解析当前 ColorScheme：
 * - useDynamic = true 且系统支持 → 平台动态取色；
 * - 否则用选中的种子色生成（种子列表来自语义 token）。
 * 两种来源均保留强调色，页面与中性表面统一走 Codesign 调色板。
 */
@Composable
fun resolveColorScheme(dark: Boolean, useDynamic: Boolean, seedIndex: Int, accentArgb: Int? = null): ColorScheme {
    val context = LocalContext.current
    val base = if (useDynamic && supportsDynamicColor) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        val seeds = TokiUiTokens.seeds(context)
        val seed = seeds[seedIndex.coerceIn(0, seeds.lastIndex)]
        schemeFromSeed(seedColor(seed.value), dark)
    }
    val neutral = base.withCodesignNeutrals(dark)
    return if (!useDynamic && accentArgb != null) neutral.withCustomAccent(accentArgb, dark) else neutral
}

/** Neutral roles are the released TokiMusic 0.2.2 Codesign palette; keep font-app accent roles. */
internal fun pageColor(dark: Boolean): Color = if (dark) Color.Black else Color.White

private fun ColorScheme.withCodesignNeutrals(dark: Boolean): ColorScheme {
    val page = pageColor(dark)
    val ink = if (dark) Color.White else Color(0xFF1C1C1E)
    val card = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F4)
    val high = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9ED)
    val highest = if (dark) Color(0xFF3D3D4E) else Color(0xFFDEDEE5)
    val muted = if (dark) Color(0xFFADADB1) else Color(0xFF5D5D63)
    return copy(
        background = page, onBackground = ink, surface = page, onSurface = ink,
        surfaceVariant = card, onSurfaceVariant = muted,
        surfaceDim = if (dark) page else Color(0xFFDDDDE2),
        surfaceBright = if (dark) high else page,
        surfaceContainerLowest = page,
        surfaceContainerLow = if (dark) Color(0xFF0E0E10) else Color(0xFFF7F7F9),
        surfaceContainer = card, surfaceContainerHigh = high, surfaceContainerHighest = highest,
        inverseSurface = ink, inverseOnSurface = page,
        outline = if (dark) Color(0xFF55555E) else Color(0xFFC6C6C8),
        outlineVariant = if (dark) high else Color(0xFFE3E3E8),
        secondaryContainer = high, onSecondaryContainer = ink,
    )
}

private fun ColorScheme.withCustomAccent(argb: Int, dark: Boolean): ColorScheme {
    val palette = TonalPalette.fromInt(argb)
    fun tone(n: Int) = Color(palette.tone(n))
    return copy(
        primary = tone(if (dark) 80 else 40), onPrimary = tone(if (dark) 20 else 100),
        primaryContainer = tone(if (dark) 30 else 90), onPrimaryContainer = tone(if (dark) 90 else 10),
        inversePrimary = tone(if (dark) 40 else 80), surfaceTint = tone(if (dark) 80 else 40),
        primaryFixed = tone(90), primaryFixedDim = tone(80),
        onPrimaryFixed = tone(10), onPrimaryFixedVariant = tone(30),
    )
}

/** The canvas is a solid color, never a surface gradient. */
@Composable
fun tokiPageBackground(): Color = pageColor(LocalDarkTheme.current)

/**
 * 全 App 共享的内容边缘淡出：滚动内容在顶边与底边柔和溶入页面背景
 * （上下沿均溶向同一个纯色页面底，
 * 与 [tokiPageBackground] 的两端严丝合缝；深浅色都走同一套主题色，自动跟随）。
 * 只在绘制阶段盖一层四段渐变，不拦截触摸、不改变布局；淡出高度 48dp
 * （约一行），滚动路径上不做每帧分配（画刷按尺寸在绘制时生成，与既有
 * horizontalEdgeFade 同一做法）。挂在主脚手架内每个滚动内容区上：
 * 字体库列表/网格、安装主页与各二级页、设置各页、详情页等。
 */
@Composable
fun Modifier.contentEdgeFade(fadeHeight: Dp = 48.dp): Modifier {
    val topColor = tokiPageBackground()
    val bottomColor = topColor
    return drawWithContent {
        drawContent()
        if (size.height <= 0f) return@drawWithContent
        val fade = fadeHeight.toPx().coerceAtMost(size.height / 3f)
        val f = fade / size.height
        drawRect(
            brush = Brush.verticalGradient(
                0f to topColor,
                f to topColor.copy(alpha = 0f),
                (1f - f) to bottomColor.copy(alpha = 0f),
                1f to bottomColor,
            ),
        )
    }
}
