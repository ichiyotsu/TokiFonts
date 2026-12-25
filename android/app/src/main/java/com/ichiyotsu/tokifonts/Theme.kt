package com.ichiyotsu.tokifonts

import android.app.Activity
import android.animation.ValueAnimator
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** 是否处于深色（玻璃配方等需要知道时读）。 */
val LocalDarkTheme = staticCompositionLocalOf { false }
internal val LocalReduceMotion = staticCompositionLocalOf { false }
internal val LocalCustomAccent = staticCompositionLocalOf { false }

@Composable
internal fun rememberSystemReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var reduced by remember(resolver) { mutableStateOf(!ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced = !ValueAnimator.areAnimatorsEnabled() }
        }
        val registered = runCatching {
            resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        }.isSuccess
        reduced = !ValueAnimator.areAnimatorsEnabled()
        onDispose { if (registered) resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

/**
 * 卡片形状：全 App 定死一档 —— 形状阶梯的 extraLarge（28dp 对称大圆角矩形）。
 * 功能界面不使用非对称圆角。
 */
val TokiCardShape: Shape = RoundedCornerShape(28.dp)

/**
 * 间距：M3 的 4dp 基线网格阶梯；紧凑窗口的页面水平边距为 24dp。
 *（对照 TokiStudio `ui/design/TokiDesignData.kt` 的 TokiSpacing，同一 commit 的 TokiUI 仓库。）
 */
object TokiSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** 页面水平边距（紧凑窗口 margin）：24dp。 */
    val pageMargin: Dp = xl

    /**
     * 大标题字形相对页面边距再往里的距离。顶栏标题胶囊的文字内边距用它，
     * 标题字形和下面的正文左缘是同一条线。
     */
    val titleGlyphInset: Dp = lg

    /** 悬浮容器与屏幕边缘的间距量级。 */
    val floatingBarMargin: Dp = 16.dp

    /** 悬浮导航下方留给内容的安全间距（在实测底栏高度之外追加）。 */
    val contentGap: Dp = 16.dp

    /** 窗口宽度达到此值时，主导航从悬浮胶囊换成 NavigationRail。 */
    val expandedWindow: Dp = 840.dp
}

private fun Typography.withTokiType(family: FontFamily): Typography {
    fun TextStyle.bold() = copy(fontFamily = family, fontWeight = FontWeight.Bold)
    fun TextStyle.regular() = copy(fontFamily = family, fontWeight = FontWeight.Normal)
    return Typography(
        displayLarge = displayLarge.bold(), displayMedium = displayMedium.bold(), displaySmall = displaySmall.bold(),
        headlineLarge = headlineLarge.bold(), headlineMedium = headlineMedium.bold(), headlineSmall = headlineSmall.bold(),
        titleLarge = titleLarge.bold(), titleMedium = titleMedium.bold(), titleSmall = titleSmall.bold(),
        bodyLarge = bodyLarge.regular(), bodyMedium = bodyMedium.regular(), bodySmall = bodySmall.regular(),
        labelLarge = labelLarge.bold(), labelMedium = labelMedium.bold(), labelSmall = labelSmall.bold(),
        displayLargeEmphasized = displayLargeEmphasized.bold(), displayMediumEmphasized = displayMediumEmphasized.bold(), displaySmallEmphasized = displaySmallEmphasized.bold(),
        headlineLargeEmphasized = headlineLargeEmphasized.bold(), headlineMediumEmphasized = headlineMediumEmphasized.bold(), headlineSmallEmphasized = headlineSmallEmphasized.bold(),
        titleLargeEmphasized = titleLargeEmphasized.bold(), titleMediumEmphasized = titleMediumEmphasized.bold(), titleSmallEmphasized = titleSmallEmphasized.bold(),
        bodyLargeEmphasized = bodyLargeEmphasized.bold(), bodyMediumEmphasized = bodyMediumEmphasized.bold(), bodySmallEmphasized = bodySmallEmphasized.bold(),
        labelLargeEmphasized = labelLargeEmphasized.bold(), labelMediumEmphasized = labelMediumEmphasized.bold(), labelSmallEmphasized = labelSmallEmphasized.bold(),
    )
}

/**
 * 主题：Material 3 Expressive 官方入口 MaterialExpressiveTheme。
 *（对照 TokiStudio `ui/theme/Theme.kt`，同一 commit 的 TokiUI 仓库。）
 *
 * - colorScheme：动态取色或种子色 HCT 生成（见 Color.kt）；
 * - motionScheme：MotionScheme.expressive()；「减少动效」时切回
 *   MotionScheme.standard() —— MD3E 的两套官方弹簧方案，全 App 组件与
 *   自定义动效都读 MaterialTheme.motionScheme 的规格，不再有手写弹簧常数；
 * - shapes：MD3E 官方形状阶梯（Shapes() 默认值）；
 * - typography：M3 官方字阶的字号和行高，字体族跟随 Android 当前系统默认字体。
 *   标题、标签用 FontWeight.Bold（wght 700）；正文用 FontWeight.Normal（wght 400）。
 *   层级靠字号和行距，不再在 regular 和 medium 之间混一档。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TokiTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = false,
    seedIndex: Int = 0,
    reduceMotion: Boolean = false,
    accentArgb: Int? = null,
    content: @Composable () -> Unit,
) {
    val scheme = resolveColorScheme(dark, dynamic, seedIndex, accentArgb)
    val systemReduced = rememberSystemReduceMotion()
    val reduced = reduceMotion || systemReduced
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalDarkTheme provides dark, LocalReduceMotion provides reduced, LocalCustomAccent provides (dynamic || accentArgb != null || seedIndex != 0), LocalContentColor provides scheme.onBackground) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = if (reduced) MotionScheme.standard() else MotionScheme.expressive(),
            shapes = Shapes(),
            typography = Typography().withTokiType(FontFamily.Default),
            content = content,
        )
    }
}

@OptIn(ExperimentalTextApi::class)
private val symbolFonts = HashMap<Int, FontFamily>()

@OptIn(ExperimentalTextApi::class)
private fun symbolFont(fill: Int, weight: Int) = symbolFonts.getOrPut(fill * 1000 + weight) {
    FontFamily(
        Font(
            R.font.material_symbols,
            variationSettings = FontVariation.Settings(
                FontVariation.Setting("FILL", fill.toFloat()),
                FontVariation.weight(weight),
            ),
        ),
    )
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun Symbol(
    name: String,
    modifier: Modifier = Modifier,
    // 保留参数只为兼容既有调用点：矢量图标没有 FILL 轴，选中态历来由容器
    // 的 pill 背景与着色承担（与 TokiMusic 的底栏同款——同一个 Rounded
    // 图标两态共用），本参数对映射表内的图标不再改变字形。
    filled: Boolean = false,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    // 只剩字体回退路径在用（映射表外的名字）：Symbols 字形在 wght 200 仍
    // 完整可读，再低小尺寸下笔画开始发虚，所以回退字重定在 200。
    weight: Int = 200,
) {
    val vector = RoundedIconByName[name]
    if (vector != null) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            modifier = modifier.size(size),
            tint = tint,
        )
        return
    }
    // 回退：映射表里没有的名字才走 Material Symbols 字体字形（见 Icons.kt）。
    val fill by animateFloatAsState(if (filled) 1f else 0f, animationSpec = if (LocalReduceMotion.current) snap() else androidx.compose.animation.core.spring(), label = "fill")
    Text(
        name,
        modifier = modifier,
        color = tint,
        fontSize = size.value.sp,
        lineHeight = size.value.sp,
        fontFamily = symbolFont(if (fill > 0.5f) 1 else 0, weight),
    )
}
