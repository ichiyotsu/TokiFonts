package com.ichiyotsu.tokifonts

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CancellationException

private val Pages = listOf(
    NavEntry("text_fields", "字体"),
    NavEntry("download", "安装"),
    NavEntry("settings", "设置"),
)

/**
 * App 骨架（沉浸式边到边，对照 TokiStudio 的 TokiStudioApp）：
 * - 顶栏统一：全 App 只用一个顶栏（主页面、字体详情、各二级页），
 *   标题只用 headlineMedium 一个角色，返回键是 56dp 圆 chip。返回键与标题
 *   默认就带同一块磨砂（或实色退路），不随滚动出现或消失，两者间距固定
 *   12dp。高度实测值统一作各页内容顶部内边距。
 * - 悬浮导航 = 内容之上的 overlay：胶囊右侧 8dp 处一颗独立圆形玻璃按钮，
 *   功能随页面变。玻璃关闭时底栏改叫莫奈悬浮底栏，独立按钮填底栏边框色。
 * - 模糊：内容根挂 hazeSource。尺寸会变的表面（底栏胶囊、顶栏标题胶囊）
 *   用 Haze 的内容源采样（Sources），尺寸动画里不黑边；固定尺寸的表面
 *   （独立按钮）用 Backdrop 采窗口里已经画好的像素，采不到再回退到这个
 *   内容根。不是 Modifier.blur。
 * - 页面切换走 AnimatedContent，规格读 motionScheme。
 * - 页面底色为统一的纯色 surface；底部仅胶囊采样。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TokiApp(vm: FontsViewModel, startTab: Int = -1) {
    CompositionLocalProvider(LocalGlassVisualization provides vm.glassVisualization, LocalBackdropBlur provides vm.backdropBlur) {
        TokiAppWithChrome(vm, startTab)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TokiAppWithChrome(vm: FontsViewModel, startTab: Int) {
    val reduced = LocalReduceMotion.current
    LaunchedEffect(startTab) { if (startTab >= 0) vm.tab = startTab }
    val haze = remember { HazeState() }
    val glass = tokiChrome(haze, vm.backdropBlur)
    // 底栏胶囊的玻璃单独走内容源采样：胶囊宽度随标签展开/收起连续
    // 变化，平台窗口背景采样在尺寸动画里边缘会发黑（见 Glass.kt）。
    val barGlass = tokiContentChrome(haze, vm.backdropBlur)
    val frostedChrome = vm.backdropBlur && vm.glassVisualization.samplesBlur && TokiBlurCapability.canSampleInWindow
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.messageSeq) {
        val text = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        vm.consumeMessage()
    }
    // 预测性返回（Android 17）：手势进度驱动内容层缩放/淡出做预览反馈，
    // 手势完成才真正执行原来的返回动作；取消则复位，导航状态与目的地不变。
    // 不支持预测返回的系统上 PredictiveBackHandler 自动退化为普通返回。
    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = vm.openFamilyId != null || (vm.tab == 0 && (vm.librarySearchOpen || vm.libraryFiltersOpen)) || (vm.tab == 1 && vm.installSearchOpen && vm.installPage == "fonts") || (vm.tab == 1 && vm.installPage != "fonts") || (vm.tab == 2 && vm.settingsPage != "main")) { progress ->
        try {
            progress.collect { event -> backProgress = if (reduced) 0f else event.progress }
            when {
                vm.openFamilyId != null -> vm.openFamilyId = null
                vm.tab == 0 && vm.librarySearchOpen -> vm.closeLibrarySearch()
                vm.tab == 0 && vm.libraryFiltersOpen -> vm.libraryFiltersOpen = false
                vm.tab == 1 && vm.installSearchOpen && vm.installPage == "fonts" -> { vm.installSearchOpen = false; vm.installSearchQuery = "" }
                vm.tab == 1 && vm.installPage != "fonts" -> vm.installPage = installerGuideBack(vm.installPage)
                vm.tab == 2 && vm.settingsPage != "main" -> vm.settingsPage = "main"
            }
        } catch (e: CancellationException) {
            // 手势取消：什么都不做，进度在 finally 里复位。
        } finally {
            backProgress = 0f
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= TokiSpacing.expandedWindow
        val showDock = wide || (vm.openFamilyId == null &&
            (vm.tab != 1 || vm.installPage == "fonts") &&
            (vm.tab != 2 || vm.settingsPage == "main"))
        val density = LocalDensity.current
        // 只用 navigationBars（与底栏的 navigationBarsPadding 同一口径，照 TokiMusic）：
        // 旧写法把 systemGestures 底部也取 max，手势设备上会把内容底留白和底栏一起抬高，
        // 底栏下方空出一条（真机反馈，详见 NavBar.kt 的注释）。
        val navPx = WindowInsets.navigationBars.getBottom(density)
        val nav = with(density) { navPx.toDp() }
        var topBarHeight by remember { mutableStateOf(0.dp) }
        val padding = PaddingValues(
            start = if (wide) 96.dp else 0.dp, // 宽窗口：官方 NavigationRail 80dp + 16dp 间距。
            // 顶部留白按顶栏实测高度算（实测值已含状态栏 inset）。
            top = topBarHeight,
            // 底部留白按底栏高度算：导航栏 + 胶囊 72.dp + 悬空 8.dp + 16.dp 间隙。
            bottom = if (wide) 24.dp else if (showDock) bottomDockSpacing(nav) + BottomBarHeight + 16.dp else nav + 16.dp,
        )
        val actionIcon = when (vm.tab) {
            0 -> "search"
            1 -> "menu_book"
            else -> "palette"
        }
        val actionLabel = when (vm.tab) {
            0 -> "搜索"
            1 -> "教程"
            else -> "切换动态取色"
        }
        // 没写颜色的文字取 LocalContentColor。MaterialExpressiveTheme 不提供它，
        // 默认是黑色——深色模式下直接放在背景上的文字（二级页正文）就是黑字
        // 压深底、无法阅读。这里按背景提供 onBackground，Surface、按钮、列表项
        // 内部仍用各自的内容色，不受影响。
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalHazeState provides haze,
            LocalBackdropBlur provides vm.backdropBlur,
        ) {
            TokiAppContent(
                vm, padding, haze, glass, barGlass, frostedChrome, snackbar, nav, wide,
                actionIcon, actionLabel, showDock,
                backProgress = backProgress,
                onHeaderHeight = { topBarHeight = it },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TokiAppContent(
    vm: FontsViewModel,
    padding: PaddingValues,
    haze: HazeState,
    glass: Modifier,
    barGlass: Modifier,
    frostedChrome: Boolean,
    snackbar: SnackbarHostState,
    nav: Dp,
    wide: Boolean,
    actionIcon: String,
    actionLabel: String,
    showDock: Boolean,
    backProgress: Float,
    onHeaderHeight: (Dp) -> Unit,
) {
    val reduced = LocalReduceMotion.current
    // 遮罩的点击源：必须无条件 remember，不能放在条件分支里。
    val scrimInteraction = remember { MutableInteractionSource() }
    // 字体页左边栏已按用户要求整体删除（大分类切换进了字体页的筛选面板，
    // 从左侧滑出）；左侧浮板有搜索、筛选两块，都在骨架这一层渲染（见底部）。
    val onLibraryList = vm.tab == 0 && vm.openFamilyId == null
    // 顶栏右端的一键下载：像 TokiMusic 的头像一样单独一个贴右（48dp 独立圆钮），
    // 常驻显示（没有待下载时点它提示已下完）。
    val bulkPending = rememberBulkPending(vm)
    var bulkConfirm by remember { mutableStateOf(false) }
    // 进行中的下载（排队 / 下载中，含一键下载带起来的）：顶栏右端单独显示一颗
    // 「下载中」钮（与一键下载同一头像式落位），点它直达那个字体所属的详情页。
    // 下载状态在 ViewModel 的 downloads 里，关掉下载面板、切到别的页面都不会丢，
    // 所以这颗钮在任何页面都可能出现；已经站在那个字体的详情页时不再显示。
    val activeDownload = vm.catalog?.let { catalog ->
        catalog.families.asSequence()
            .flatMap { family -> family.faces.asSequence().map { family to it } }
            .firstOrNull { (_, face) ->
                val s = vm.status(face.id)
                s is FaceStatus.Downloading || s is FaceStatus.Queued
            }
    }
    val headerTrailing: (@Composable () -> Unit)? = when {
        activeDownload != null && vm.openFamilyId != activeDownload.first.id -> {
            val family = activeDownload.first
            {
                TokiHeaderAvatarButton(
                    icon = "downloading",
                    label = "下载中",
                    backdropBlur = vm.backdropBlur,
                    hazeState = haze,
                    onClick = { vm.tab = 0; vm.openFamilyId = family.id },
                )
            }
        }
        onLibraryList -> {
            {
                TokiHeaderAvatarButton(
                    icon = "download",
                    label = "一键下载",
                    backdropBlur = vm.backdropBlur,
                    hazeState = haze,
                    enabled = vm.bulk == null,
                    onClick = { if (bulkPending.isEmpty()) vm.flash("全部字体已下载") else bulkConfirm = true },
                )
            }
        }
        // 安装页主页：顶栏右端单独一颗搜索钮（与一键下载同款落位），点它展开页内
        // 搜索框，跨全部工具搜机型 / 构建号 / 系统版本，点结果跳对应工具的机型页。
        vm.tab == 1 && vm.installPage == "fonts" -> {
            {
                TokiHeaderAvatarButton(
                    icon = "search",
                    label = "搜索",
                    backdropBlur = vm.backdropBlur,
                    hazeState = haze,
                    onClick = {
                        vm.installSearchOpen = !vm.installSearchOpen
                        if (!vm.installSearchOpen) vm.installSearchQuery = ""
                    },
                )
            }
        }
        // 机型支持页顶栏不再有「显示机型」开关（用户裁定下线）：卡片一律按统一
        // 格式直接渲染，营销名与型号代码恒同时显示，没有查看时查表机制。
        else -> null
    }
    val headerTitle: String = when {
        vm.tab == 0 && vm.openFamilyId != null -> vm.catalog?.family(vm.openFamilyId!!)?.name ?: "字体"
        vm.tab == 0 -> "字体"
        vm.tab == 1 && vm.installPage.startsWith("guide:") -> "图文教程"
        vm.tab == 1 && vm.installPage.startsWith("releases:") ->
            InstallerTools.firstOrNull { it.id == vm.installPage.removePrefix("releases:") }?.name ?: "版本"
        vm.tab == 1 && vm.installPage.startsWith("models:") ->
            InstallerTools.firstOrNull { it.id == vm.installPage.removePrefix("models:") }?.name ?: "机型支持"
        vm.tab == 1 && vm.installPage == "autoconfig" -> "自动配置"
        vm.tab == 1 -> "安装"
        vm.tab == 2 && vm.settingsPage == "files" -> "字体文件"
        vm.tab == 2 && vm.settingsPage == "devicefonts" -> "设备字体文件"
        vm.tab == 2 && vm.settingsPage == "general" -> "通用"
        vm.tab == 2 && vm.settingsPage == "storage" -> "存储"
        vm.tab == 2 && vm.settingsPage == "about" -> ""
        vm.tab == 2 && vm.settingsPage == "testing" && vm.testingUnlocked -> "测试"
        else -> "设置"
    }
    val headerBack: (() -> Unit)? = when {
        vm.tab == 0 && vm.openFamilyId != null -> { { vm.openFamilyId = null } }
        vm.tab == 1 && vm.installPage != "fonts" -> { { vm.installPage = installerGuideBack(vm.installPage) } }
        vm.tab == 2 && vm.settingsPage != "main" -> { { vm.settingsPage = "main" } }
        else -> null
    }
    // 页面键：AnimatedContent 按它切页；详情/教程/版本把 id 写进键里，过渡期间
    // 新旧两页各按自己的键渲染，不会串页。
    val pageKey = when {
        vm.catalog == null && vm.loadError == null -> "loading"
        vm.catalog == null -> "error"
        vm.tab == 0 && vm.openFamilyId != null -> "detail:${vm.openFamilyId}"
        vm.tab == 0 -> "library"
        vm.tab == 1 && vm.installPage.startsWith("guide:") -> vm.installPage
        vm.tab == 1 && vm.installPage.startsWith("releases:") -> vm.installPage
        vm.tab == 1 && vm.installPage.startsWith("models:") -> vm.installPage
        vm.tab == 1 && vm.installPage == "autoconfig" -> "autoconfig"
        vm.tab == 1 -> "install"
        vm.tab == 2 && vm.settingsPage == "files" -> "settings-files"
        vm.tab == 2 && vm.settingsPage == "devicefonts" -> "settings-devicefonts"
        vm.tab == 2 && vm.settingsPage == "general" -> "settings-general"
        vm.tab == 2 && vm.settingsPage == "storage" -> "settings-storage"
        vm.tab == 2 && vm.settingsPage == "about" -> "settings-about"
        vm.tab == 2 && vm.settingsPage == "testing" && vm.testingUnlocked -> "settings-testing"
        else -> "settings"
    }
    // Keep exactly one refresh loop outside animated transitions. It is cancelled when
    // the catalogue is left or the app stops, and rechecks immediately on resume.
    val catalogueLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(pageKey, catalogueLifecycle) {
        if (pageKey == "install" || pageKey.startsWith("models:")) {
            catalogueLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    vm.refreshCompatibilityCatalogue()
                    delay(CompatibilityCatalogue.VISIBLE_REFRESH_MS)
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = pageKey,
            transitionSpec = {
                if (reduced) EnterTransition.None togetherWith ExitTransition.None
                else {
                    val ease = CubicBezierEasing(.2f, 0f, .8f, 1f)
                    (fadeIn(tween(300, easing = ease)) +
                        slideInHorizontally(tween(300, easing = ease)) { it / 14 }) togetherWith
                        (fadeOut(tween(300, easing = ease)) +
                            slideOutHorizontally(tween(300, easing = ease)) { -it / 14 })
                }
            },
            modifier = Modifier
                .fillMaxSize()
                // 预测性返回手势进行中：当前页随进度轻微缩小并淡出，作为返回预览反馈；
                // 进度复位（完成/取消）后变换自动归零，不影响页面切换动画与滚动位置。
                .graphicsLayer {
                    val p = backProgress.coerceIn(0f, 1f)
                    scaleX = 1f - 0.05f * p
                    scaleY = 1f - 0.05f * p
                    alpha = 1f - 0.25f * p
                }
                .then(if (frostedChrome) Modifier.hazeSource(haze) else Modifier)
                .background(tokiPageBackground()),
            label = "page",
        ) { key ->
            when {
                key == "loading" -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                }
                key == "error" -> {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            vm.loadError ?: "字库索引读取失败",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = vm::retryLoad,
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) {
                            Text("重试", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                key.startsWith("detail:") -> FontDetail(vm, key.removePrefix("detail:"), padding)
                key == "library" -> LibraryScreen(vm, padding)
                key.startsWith("guide:") -> InstallerGuidePage(vm, key.removePrefix("guide:"), padding)
                key.startsWith("releases:") -> InstallToolReleases(vm, key.removePrefix("releases:"), padding)
                key.startsWith("models:") -> InstallToolModels(vm, key.removePrefix("models:"), padding)
                key == "autoconfig" -> InstallAutoConfigScreen(vm, padding)
                key == "install" -> InstallResourcesScreen(vm, padding)
                key == "settings-files" -> FontFileManagerScreen(vm, padding)
                key == "settings-devicefonts" -> DeviceFontFilesScreen(vm, padding)
                key == "settings-general" -> SettingsGeneralScreen(vm, padding)
                key == "settings-storage" -> SettingsStorageScreen(vm, padding)
                key == "settings-about" -> SettingsAboutScreen(vm, padding)
                key == "settings-testing" -> SettingsTestingScreen(vm, padding)
                else -> SettingsScreen(vm, padding)
            }
        }
        TokiProgressiveChrome(haze, vm.backdropBlur, top = true,
            modifier = Modifier.align(Alignment.TopCenter).padding(start = if (wide) 96.dp else 0.dp).fillMaxWidth().height(maxOf(padding.calculateTopPadding(), if (onLibraryList && !vm.librarySearchOpen) vm.libraryToolbarHeight else 0.dp) + 16.dp))
        val fontDetail = vm.tab == 0 && vm.openFamilyId != null
        val toolModels = vm.tab == 1 && vm.installPage.startsWith("models:")
        val toolReleases = vm.tab == 1 && vm.installPage.startsWith("releases:")
        OverlayTitleHeader(
            title = when { fontDetail -> "字体详情"; toolModels -> "机型支持"; toolReleases -> "版本"; else -> headerTitle },
            secondaryTitle = if (fontDetail || toolModels || toolReleases) headerTitle else null,
            onBack = headerBack,
            onHeightMeasured = onHeaderHeight,
            backdropBlur = vm.backdropBlur,
            hazeState = haze,
            modifier = Modifier.align(Alignment.TopCenter).padding(start = if (wide) 96.dp else 0.dp),
            trailing = headerTrailing,
            titleBadge = if (vm.tab == 1 && vm.installPage.startsWith("guide:")) { { InstallerGuideBetaBadge() } } else null,
        )
        // 字体页悬浮工具区（筛选 / 计数 / 视图切换药丸）：与筛选面板同理渲染在
        // 骨架层、内容根（hazeSource）之外——内容源采样的消费方必须站在被采样
        // 内容之外。旧实现长在 LibraryScreen 页里、改用窗口背景采样，采到的是
        // 列表之下的窗口底色，药丸在真机上读作实心深色胶囊（用户截图）；搬到
        // 这里后用 TokiScrollChipBackdrop 采样身下滚动的列表本身。筛选面板与
        // 搜索面板在本 Box 里画得更晚，仍压在工具区之上。
        if (onLibraryList && !vm.librarySearchOpen) {
            vm.catalog?.let {
                LibraryFloatingToolbar(vm, padding, Modifier.align(Alignment.TopStart))
            }
        }
        val select = { index: Int ->
            if (index != 0) vm.closeLibrarySearch()
            vm.tab = index
            vm.openFamilyId = null
            vm.installPage = "fonts"
            vm.settingsPage = "main"
            vm.libraryFiltersOpen = false
            vm.installSearchOpen = false
            vm.installSearchQuery = ""
        }
        val act = {
            when (vm.tab) {
                0 -> {
                    val returningFromDetail = vm.openFamilyId != null
                    vm.openFamilyId = null
                    if (!returningFromDetail || !vm.librarySearchOpen) vm.toggleLibrarySearch()
                }
                // 教程模块已删除：安装页的独立按钮保留原位，点击只提示重制中。
                1 -> vm.flash("教程功能正在重制中")
                else -> vm.toggleDynamic()
            }
        }
        if (wide) {
            TokiNavRail(Pages, vm.tab, select, actionIcon, actionLabel, act, glass, !frostedChrome, Modifier.align(Alignment.CenterStart))
        } else if (showDock) {
            ExpressiveBottomBar(Pages, vm.tab, select, actionIcon, actionLabel, act, glass, barGlass, !frostedChrome, Modifier.align(Alignment.BottomCenter), reduceMotion = reduced, systemBottom = nav)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = padding.calculateBottomPadding()))
        // 更新提醒（TokiMusic 机制）：检查在 ViewModel，弹窗与下载状态归 UpdatePrompt。
        vm.updateOffer?.let { release ->
            UpdatePrompt(release, BuildConfig.VERSION_NAME, onDismiss = vm::dismissUpdate)
        }
        if (bulkConfirm) {
            BulkDownloadDialog(
                pending = bulkPending,
                onConfirm = { bulkConfirm = false; vm.startBulkDownload() },
                onDismiss = { bulkConfirm = false },
            )
        }
        val panelDensity = LocalDensity.current
        val statusBarTop = with(panelDensity) { WindowInsets.statusBars.getTop(panelDensity).toDp() }
        val panelModifier = Modifier.align(Alignment.TopStart)
            .padding(
                start = if (wide) 96.dp + 16.dp else 16.dp,
                top = statusBarTop + 4.dp,
                bottom = 16.dp,
                end = 16.dp,
            )
        // 左侧浮板（筛选面板）：落位、几何、玻璃背板如下
        //（TokiScrollChipBackdrop，顶栏标题胶囊同配方）。它必须画在这一层
        //（内容根 hazeSource 之外）：最初它画在 LibraryScreen 内部，即被采样
        // 内容的里面，内容源采样被自我压制，真机上磨砂不生效、只剩一层半
        // 透明色（TokiLearn 踩过的同一个坑）。几何与原页内版本一字不变：
        // 300dp 宽、满高、左边距 16dp（宽屏在导航轨之外）、顶边与标题胶囊
        // 顶边持平、底边距 16dp；遮罩与滑入/淡入动画也照旧。开关状态在
        // ViewModel（libraryFiltersOpen），返回键在骨架的预测性返回里关。
        val filtersPanelOpen = vm.libraryFiltersOpen && onLibraryList
        if (filtersPanelOpen) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = scrimInteraction, indication = null) {
                        vm.libraryFiltersOpen = false
                    },
            )
        }
        AnimatedVisibility(
            visible = filtersPanelOpen,
            enter = if (reduced) EnterTransition.None else fadeIn(tween(200)) +
                slideInHorizontally(tween(300, easing = CubicBezierEasing(.2f, 0f, .8f, 1f))) { -it },
            exit = if (reduced) ExitTransition.None else fadeOut(tween(150)) +
                slideOutHorizontally(tween(150)) { -it },
            modifier = panelModifier,
        ) {
            Box(Modifier.widthIn(max = 300.dp).fillMaxWidth().fillMaxHeight()) {
                TokiScrollChipBackdrop(
                    shape = RoundedCornerShape(28.dp),
                    backdropBlur = vm.backdropBlur,
                    hazeState = haze,
                    modifier = Modifier.matchParentSize(),
                )
                LibraryFiltersPanel(
                    vm,
                    vm.catalog?.sections?.filter { vm.groupId == "all" || it.group == vm.groupId } ?: emptyList(),
                    onDismiss = { vm.libraryFiltersOpen = false },
                )
            }
        }
    }
}

@Composable
fun PaddingValues.asPagePadding(horizontal: Dp = TokiSpacing.pageMargin, vertical: Dp = TokiSpacing.sm): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction) + horizontal,
        end = calculateEndPadding(direction) + horizontal,
        top = calculateTopPadding() + vertical,
        bottom = calculateBottomPadding() + vertical,
    )
}
