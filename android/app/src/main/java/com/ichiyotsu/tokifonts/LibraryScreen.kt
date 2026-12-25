@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import android.graphics.Typeface as AndroidTypeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily as ComposeFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 字体库页（内容区照 Google Fonts 列表页；顶栏/底栏不动；左边栏已按用户要求删除）：
 * 「筛选」胶囊 + 计数 + 视图切换（列表/网格两段）是悬浮工具区，浮在列表之上，
 * 列表从它们底下滚过；计数紧贴筛选胶囊右侧显示（「26/26」式）。
 * 页面上的分组选择器行（苹果/谷歌…）已删——来源/分类筛选都在筛选面板里，
 * 面板从左侧滑出（原左边栏的落位）。列表本体是无卡片的发丝线分隔行：
 * 族名 → 元信息行（「N个字重 · 由 xx 提供」，无署名时用来源名）→ 一行用该
 * 字体自身渲染的大预览句（全局预览文字，单行、到边缘切断，不可删减；
 * 预览 face 在后台静默取缓存，用户无感知，见 rememberFamilyPreview）。
 * 网格模式同一批数据换两列排布，预览句同样保留。
 */
/** 字体页当前可见集合：分组范围内的 sections、范围内总数、过滤后的 families。 */
internal class LibraryVisible(
    val families: List<FontFamily>,
    val scopeTotal: Int,
    val sections: List<FontSection>,
)

/**
 * 可见集合的唯一算法（只读 vm 状态）：列表本体与骨架层的悬浮工具区（计数药丸、
 * 激活 chips）共用同一份，两边数字永远一致。过滤口径：分组（groupId）圈定
 * 范围，来源（sectionId）、搜索词、下载状态、语言/分类筛选再在范围内过滤。
 */
internal fun computeLibraryVisible(vm: FontsViewModel, catalog: Catalog, applySearch: Boolean = true): LibraryVisible {
    val sections = catalog.sections.filter { vm.groupId == "all" || it.group == vm.groupId }
    val scopeTotal = catalog.families.count { vm.groupId == "all" || it.group == vm.groupId }
    val families = catalog.families.filter { family ->
        (vm.groupId == "all" || family.group == vm.groupId) &&
            (vm.sectionId == "all" || family.section == vm.sectionId) &&
            when (vm.libraryDownloadedFilter) {
                1 -> family.faces.any { vm.status(it.id) is FaceStatus.Ready }
                2 -> family.faces.none { vm.status(it.id) is FaceStatus.Ready }
                else -> true
            } &&
            familyMatchesLanguageFilters(
                family.effectiveLanguageInfo(),
                vm.libraryScriptFilter,
                vm.libraryLanguageFilter,
                vm.libraryCategoryFilter,
            ) &&
            (!applySearch || !vm.librarySearchOpen || (
                (vm.librarySearchFamilyId == null || family.id == vm.librarySearchFamilyId) &&
                    family.matchesFontSearch(vm.librarySearchQuery)
                ))
    }
    return LibraryVisible(families, scopeTotal, sections)
}

/** 任一筛选（含预览覆盖）生效时为真：悬浮工具区据此换激活态并显示 chips 行。 */
internal fun libraryFiltersActive(vm: FontsViewModel): Boolean =
    vm.libraryDownloadedFilter != 0 || vm.sectionId != "all" || vm.groupId != "all" ||
        vm.libraryScriptFilter != null || vm.libraryLanguageFilter != null || vm.libraryCategoryFilter != null ||
        vm.libraryPreviewOverride.isNotBlank()

@Composable
fun LibraryScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog ?: return
    val searching = vm.librarySearchOpen
    val families = computeLibraryVisible(vm, catalog).families
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val searchListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val searchGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val searchQuery = vm.librarySearchQuery
    LaunchedEffect(searching, searchQuery, vm.libraryViewMode) {
        if (searching) {
            if (vm.libraryViewMode == 1) searchGridState.scrollToItem(0) else searchListState.scrollToItem(0)
        }
    }
    val start = padding.calculateStartPadding(layoutDirection) + TokiSpacing.pageMargin
    val end = padding.calculateEndPadding(layoutDirection) + TokiSpacing.pageMargin
    Box(Modifier.fillMaxSize()) {
        val listPadding = PaddingValues(
            start = start,
            end = end,
            top = padding.calculateTopPadding() + TokiSpacing.sm +
                (if (searching) vm.librarySearchHeaderHeight else vm.libraryToolbarHeight) + TokiSpacing.sm,
            bottom = padding.calculateBottomPadding() + TokiSpacing.sm,
        )
        if (vm.libraryViewMode == 1) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = if (searching) searchGridState else vm.libraryGridState,
                modifier = Modifier.fillMaxSize().contentEdgeFade(),
                contentPadding = listPadding,
                horizontalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
            ) {
                if (families.isEmpty()) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Text("没有匹配的字体", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                gridItems(families, key = { it.id }) { family ->
                    FamilyGridCell(vm, family)
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().contentEdgeFade(),
                state = if (searching) searchListState else vm.libraryListState,
                contentPadding = listPadding,
            ) {
                if (families.isEmpty()) {
                    item {
                        Text(
                            "没有匹配的字体",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(families, key = { it.id }) { family ->
                    FamilyRow(vm, family)
                }
            }
        }
        // The search field is a sibling of the Haze source, rendered by the app shell.
        // 悬浮工具区不在这一页里画：它与筛选面板一样由 TokiApp 骨架渲染在内容根
        // 之外（见 LibraryFloatingToolbar），本页只通过 vm 状态与它共享数据
        //（计数走 computeLibraryVisible、高度走 vm.libraryToolbarHeight）。
        // 筛选面板不在这一页里画：它由 TokiApp 骨架渲染在内容根之外（几何、
        // 遮罩、滑入动画、玻璃背板都在那边，与搜索面板同一块地方），本页只
        // 通过 vm.libraryFiltersOpen 开关它——内容源采样的消费方必须站在被
        // 采样内容之外，长在页里会被自我压制（面板最初就坏在这里）。
    }
}
/** Same exterior Haze source as the title/filter chrome; keeps search content in its original workflow. */
@Composable
internal fun LibrarySearchFloatingPanel(vm: FontsViewModel, padding: PaddingValues, modifier: Modifier = Modifier) {
    val catalog = vm.catalog ?: return
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val query = vm.librarySearchQuery
    val scoped = computeLibraryVisible(vm, catalog, applySearch = false).families
    val suggestions = if (query.isNotBlank()) remember(scoped, query) { suggestFontFilenames(scoped, query) } else emptyList()
    FontSearchPanel(
        vm, suggestions,
        modifier.fillMaxWidth().padding(
            start = padding.calculateStartPadding(direction) + TokiSpacing.pageMargin,
            end = padding.calculateEndPadding(direction) + TokiSpacing.pageMargin,
            top = padding.calculateTopPadding() + TokiSpacing.sm,
        ).onSizeChanged { vm.librarySearchHeaderHeight = with(density) { it.height.toDp() } },
    )
}

/**
 * 字体页悬浮工具区（筛选胶囊 + 计数 + 视图切换 + 一键下载进度卡）：由 TokiApp
 * 骨架在内容根之外渲染（见 TokiApp 的调用点）——内容源采样（Sources）的消费方
 * 必须站在被采样内容之外，长在页里会被自我压制。高度经 [FontsViewModel.libraryToolbarHeight]
 * 回报给 LibraryScreen 给列表留位。
 */
@Composable
fun LibraryFloatingToolbar(vm: FontsViewModel, padding: PaddingValues, modifier: Modifier = Modifier) {
    val catalog = vm.catalog ?: return
    val visible = computeLibraryVisible(vm, catalog)
    val families = visible.families
    val scopeTotal = visible.scopeTotal
    val sections = visible.sections
    val filtersActive = libraryFiltersActive(vm)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    // 悬浮工具区：筛选胶囊 + 计数 + 视图切换（+ 进行中一键下载的进度卡）。
    // 胶囊是单个 Surface(onClick)：涟漪按胶囊形裁剪——旧实现把 clickable 放在
    // 胶囊内的矩形 Row/Text 上，按下时涟漪是方框（用户反馈「点了有一个框」）。
    Column(
        modifier.then(Modifier)
            .fillMaxWidth()
            .onSizeChanged { vm.libraryToolbarHeight = with(density) { it.height.toDp() } }
            .padding(
                start = padding.calculateStartPadding(layoutDirection) + TokiSpacing.pageMargin,
                end = padding.calculateEndPadding(layoutDirection) + TokiSpacing.pageMargin,
                top = padding.calculateTopPadding() + TokiSpacing.sm,
            ),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
    ) {
        vm.bulk?.let {
            BulkProgressCard(it, onCancel = vm::cancelBulkDownload)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 三颗悬浮药丸同高 44dp、同一套真磨砂玻璃：筛选 / 计数 / 视图切换，
            // 列表从它们底下滚过时背后是糊开的列表字形，不是半透明色。
            // 本工具区由 TokiApp 骨架渲染在内容根（hazeSource）之外，与顶栏、
            // 筛选面板同层，玻璃用内容源采样版背板（TokiScrollChipBackdrop）：
            // 采样输入就是身下滚动的列表本身。旧实现长在页面内容里面、改用
            // 窗口背景采样（Backdrop），采到的是列表之下的窗口底色，药丸在
            // 真机上读作实心深色胶囊（用户截图）——故整体搬到骨架层。
            // 筛选药丸保持单个 Surface(onClick) 的无框结构（方框 ripple 的
            // 教训），玻璃画在它的内容层之下。
            // 激活态不再整颗填 primary 实色（会盖住磨砂）：玻璃常开，激活只
            // 把图标与文字着成 primary。
            val pillShape = RoundedCornerShape(percent = 50)
            Surface(
                onClick = { vm.libraryFiltersOpen = true },
                shape = pillShape,
                color = Color.Transparent,
                modifier = Modifier.height(44.dp).tokiSolidChromeShadow(pillShape),
            ) {
                Box {
                    TokiScrollChipBackdrop(shape = pillShape, modifier = Modifier.matchParentSize())
                    Row(
                        Modifier.padding(horizontal = TokiSpacing.sm).fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (filtersActive) {
                            // 激活态：✕ 是独立圆钮（清全部筛选），点胶囊其余部分仍开面板。
                            IconButton(onClick = { vm.clearLibraryFilters() }, modifier = Modifier.size(32.dp)) {
                                Symbol("close", size = 16.dp, tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                "筛选",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        } else {
                            Row(
                                Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Symbol("tune", size = LibraryToolbarIconSize)
                                Text("筛选", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
            // 计数药丸：紧贴筛选药丸右侧，同高同玻璃，不可点。
            Surface(
                shape = pillShape,
                color = Color.Transparent,
                modifier = Modifier.padding(start = TokiSpacing.sm).height(44.dp).tokiSolidChromeShadow(pillShape),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    TokiScrollChipBackdrop(shape = pillShape, modifier = Modifier.matchParentSize())
                    Text(
                        "${families.size}/$scopeTotal",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            // Radius = outer 22dp minus the 4dp inset, for concentric edges in both glass modes.
            Surface(shape = pillShape, color = Color.Transparent, modifier = Modifier.height(44.dp).tokiSolidChromeShadow(pillShape)) {
                Box {
                    TokiScrollChipBackdrop(shape = pillShape, modifier = Modifier.matchParentSize())
                    Row(
                        Modifier.fillMaxHeight().padding(4.dp)
                            .testTag("library-view-selector")
                            .pointerInput(vm, layoutDirection) {
                                var drag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { drag = 0f },
                                    onDragCancel = { drag = 0f },
                                    onDragEnd = {
                                        if (drag != 0f) {
                                            val logicalDrag = if (layoutDirection == LayoutDirection.Ltr) drag else -drag
                                            vm.libraryViewMode = if (logicalDrag > 0f) 1 else 0
                                        }
                                    },
                                ) { change, delta ->
                                    change.consume()
                                    drag += delta
                                }
                            },
                    ) {
                        listOf("列表视图", "网格视图").forEachIndexed { mode, label ->
                            val active = vm.libraryViewMode == mode
                            TokiLongPressLabel(label, Modifier.width(44.dp).fillMaxHeight(), below = true) {
                                Surface(
                                    onClick = { vm.libraryViewMode = mode },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    modifier = Modifier.fillMaxSize().semantics {
                                        contentDescription = label
                                        selected = active
                                    },
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        LibraryLayoutIcon(
                                            grid = mode == 1,
                                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (filtersActive) {
            // 激活筛选 chips 行（照 Google Fonts）：每条筛选一颗填充 chip，✕ 只删这一条；
            // 行末「清除」清全部。没有激活筛选时整行不出现。
            val chips = buildList<Pair<String, () -> Unit>> {
                if (vm.libraryPreviewOverride.isNotBlank()) {
                    add("预览：“${vm.libraryPreviewOverride.take(12)}”" to { vm.libraryPreviewOverride = "" })
                }
                vm.libraryScriptFilter?.let { v -> add(v to { vm.libraryScriptFilter = null }) }
                vm.libraryLanguageFilter?.let { v -> add(v to { vm.libraryLanguageFilter = null }) }
                vm.libraryCategoryFilter?.let { v -> add(v to { vm.libraryCategoryFilter = null }) }
                if (vm.libraryDownloadedFilter != 0) {
                    add((if (vm.libraryDownloadedFilter == 1) "已下载" else "未下载") to { vm.libraryDownloadedFilter = 0 })
                }
                if (vm.sectionId != "all") {
                    add((sections.firstOrNull { it.id == vm.sectionId }?.name ?: vm.sectionId) to { vm.sectionId = "all" })
                }
                if (vm.groupId != "all") {
                    add((catalog.groups.firstOrNull { it.id == vm.groupId }?.name ?: vm.groupId) to { vm.setGroup("all") })
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                chips.forEach { (label, clear) ->
                    Surface(shape = RoundedCornerShape(percent = 50), color = MaterialTheme.colorScheme.primary) {
                        Row(
                            Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            IconButton(onClick = clear, modifier = Modifier.size(28.dp)) {
                                Symbol("close", size = 14.dp, tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
                TextButton(onClick = { vm.clearLibraryFilters() }) { Text("清除") }
            }
        }
    }
}

/**
 * 元信息行（纯函数，用户定稿格式）：「N个字重 · 由 xx 提供」；没有署名（credit 为空）时
 * 后半段用来源名兜底（如「3个字重 · TokiFontsResource」式，来源名取该族所属分组名）。
 */
fun familyMetaLine(family: FontFamily, sectionName: String): String {
    val weights = family.faces.distinctBy { it.weight }.size
    val provider = if (family.credit.isNotBlank()) "由 ${family.credit} 提供" else sectionName
    return "${weights}个字重 · $provider"
}

private val LibraryToolbarIconSize = 18.dp

/** The filter's Tune vector occupies 18 of its 24 viewport units; match its visible bounds. */
private val LibraryLayoutGlyphSize = LibraryToolbarIconSize * (18f / 24f)

@Composable
private fun LibraryLayoutIcon(grid: Boolean, color: Color) = Canvas(Modifier.size(LibraryLayoutGlyphSize)) {
    val stroke = 1.6.dp.toPx()
    val inset = stroke / 2
    if (grid) {
        val gap = 3.dp.toPx()
        val side = (size.width - gap - 2 * inset) / 2f
        repeat(2) { row ->
            repeat(2) { column ->
                drawRoundRect(
                    color, Offset(inset + (side + gap) * column, inset + (side + gap) * row),
                    Size(side, side), CornerRadius(1.3.dp.toPx()), style = Stroke(stroke),
                )
            }
        }
    } else {
        for (y in listOf(inset, size.height / 2f, size.height - inset)) {
            drawLine(color, Offset(inset, y), Offset(size.width - inset, y), stroke, StrokeCap.Round)
        }
    }
}

/** Font list never requests font binaries. Only the user's explicit custom specimen in detail can. */
@Composable
private fun FontListSpecimen(vm: FontsViewModel, family: FontFamily, size: Int) {
    val face = family.initialFace()
    val custom = vm.libraryPreviewOverride.ifBlank { vm.previewFor(family.id) }.ifBlank { DEFAULT_PREVIEW }
    var localTypeface by remember(face?.id, custom) { mutableStateOf<AndroidTypeface?>(null) }
    LaunchedEffect(face?.id, custom, face?.let { vm.status(it.id) }) {
        localTypeface = if (custom == DEFAULT_PREVIEW) null else face?.let { vm.typefaceFor(it, null) }
    }
    val typeface = localTypeface
    if (custom != DEFAULT_PREVIEW && typeface != null) {
        Text(
            text = custom,
            fontSize = size.sp,
            lineHeight = (size * 1.27f).sp,
            fontFamily = ComposeFontFamily(ComposeTypeface(typeface)),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    } else {
        BundledFontSpecimen(face, size)
        if (custom != DEFAULT_PREVIEW) {
            Text("打开详情预览自定义文字", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun FamilyRow(vm: FontsViewModel, family: FontFamily) {
    val catalog = vm.catalog
    val sectionName = catalog?.sections?.firstOrNull { it.id == family.section }?.name.orEmpty()
    Column(
        Modifier.fillMaxWidth().clickable { vm.openFamilyId = family.id }
            .padding(vertical = TokiSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
    ) {
        Text(family.name, style = MaterialTheme.typography.titleLarge)
        Text(
            familyMetaLine(family, sectionName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FontListSpecimen(vm, family, vm.libraryPreviewSizeSp)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** 网格模式的一格：与列表行同一批信息（族名 / 元信息 / 自身字体预览句），字号略小以适配两列。 */
@Composable
private fun FamilyGridCell(vm: FontsViewModel, family: FontFamily) {
    val catalog = vm.catalog
    val sectionName = catalog?.sections?.firstOrNull { it.id == family.section }?.name.orEmpty()
    Column(
        Modifier.fillMaxWidth().clickable { vm.openFamilyId = family.id }
            .padding(vertical = TokiSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
    ) {
        Text(family.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            familyMetaLine(family, sectionName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FontListSpecimen(vm, family, (vm.libraryPreviewSizeSp * 0.7f).toInt())
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * 可搜索下拉（筛选面板的书写系统/语言用）：输入框可打字过滤选项，点尾部箭头
 * 展开菜单；选项来自 FamilyLanguageData 里实际出现过的值，另有「全部」清空。
 * （用普通 DropdownMenu 锚在输入框下，不用 ExposedDropdownMenuBox——本工程的
 * M3 1.5.0-rc01 里它的作用域 API 与稳定版不一致。）
 */
@Composable
private fun SearchableFilterDropdown(
    label: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var text by remember(selected) { mutableStateOf(selected ?: "") }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; expanded = true },
            label = { Text(label) },
            placeholder = { Text("搜索$label") },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = !expanded }) {
                    Symbol(if (expanded) "arrow_drop_up" else "arrow_drop_down", size = 22.dp)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("全部") },
                onClick = { onSelect(null); text = ""; expanded = false },
            )
            options.filter { text.isBlank() || it == selected || it.contains(text, ignoreCase = true) }.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = { onSelect(option); text = option; expanded = false },
                )
            }
        }
    }
}

/**
 * 筛选面板内容（从左侧滑出的浮板，结构照 Google Fonts 的 Filters 面板）：
 * 顶行「重置 + 关闭」；Preview 区（输入框改列表预览文字覆盖 + 字号下拉/滑杆）；
 * Filter 区先是可折叠的 Language 组（书写系统 / 语言两个可搜索下拉，数据见
 * FamilyLanguageData，未知的族在启用语言筛选时被排除），其下是 Category
 * （分类）chips；最后是应用原有的分区（下载状态 / 来源分组 / 大分类——页面上的
 * 来源选择器行已删，分组筛选只在这里），口径与之前完全一致。
 * 顶栏搜索仍走 query，不在这里重复。容器（浮板几何、玻璃背板）由 TokiApp 骨架给出。
 */
@Composable
fun LibraryFiltersPanel(vm: FontsViewModel, sections: List<FontSection>, onDismiss: () -> Unit) {
    val catalog = vm.catalog ?: return
    var languageExpanded by remember { mutableStateOf(true) }
    var sizeMenuOpen by remember { mutableStateOf(false) }
    val languageInfo = remember(catalog) { catalog.families.mapNotNull { it.effectiveLanguageInfo() } }
    val scriptOptions = remember(languageInfo) { languageInfo.flatMap { it.scripts.orEmpty() }.distinct().sorted() }
    val languageOptions = remember(languageInfo) { languageInfo.flatMap { it.languages.orEmpty() }.distinct().sorted() }
    val categoryOptions = remember(languageInfo) { languageInfo.mapNotNull { it.category }.distinct() }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.clearLibraryFilters(); vm.libraryPreviewSizeSp = 30 }) {
                Symbol("restart_alt", size = 18.dp)
                Text("重置", modifier = Modifier.padding(start = 4.dp))
            }
            IconButton(onClick = onDismiss) { Symbol("close", size = 24.dp) }
        }
        Text("预览", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = vm.libraryPreviewOverride,
            onValueChange = { vm.libraryPreviewOverride = it },
            placeholder = { Text("输入预览文字") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            shape = RoundedCornerShape(16.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                Surface(
                    onClick = { sizeMenuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${vm.libraryPreviewSizeSp}px", style = MaterialTheme.typography.labelLarge)
                        Symbol("arrow_drop_down", size = 18.dp)
                    }
                }
                DropdownMenu(expanded = sizeMenuOpen, onDismissRequest = { sizeMenuOpen = false }) {
                    listOf(18, 24, 30, 40, 48, 56).forEach { size ->
                        DropdownMenuItem(
                            text = { Text("${size}px") },
                            onClick = { vm.libraryPreviewSizeSp = size; sizeMenuOpen = false },
                        )
                    }
                }
            }
            Slider(
                value = vm.libraryPreviewSizeSp.toFloat(),
                onValueChange = { vm.libraryPreviewSizeSp = it.toInt() },
                valueRange = 18f..56f,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("筛选", style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { languageExpanded = !languageExpanded }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol("language", size = 22.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("语言", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp).weight(1f))
            Symbol(if (languageExpanded) "expand_less" else "expand_more", size = 24.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (languageExpanded) {
            SearchableFilterDropdown("书写系统", scriptOptions, vm.libraryScriptFilter) { vm.libraryScriptFilter = it }
            SearchableFilterDropdown("语言", languageOptions, vm.libraryLanguageFilter) { vm.libraryLanguageFilter = it }
        }
        Text("字体分类", style = MaterialTheme.typography.titleMedium)
        ChipRow {
            FilterChip(selected = vm.libraryCategoryFilter == null, onClick = { vm.libraryCategoryFilter = null }, label = { Text("全部") })
            categoryOptions.forEach { category ->
                FilterChip(
                    selected = vm.libraryCategoryFilter == category,
                    onClick = { vm.libraryCategoryFilter = category },
                    label = { Text(category) },
                )
            }
        }
        Text("下载状态", style = MaterialTheme.typography.titleMedium)
        ChipRow {
            listOf(0 to "全部", 1 to "已下载", 2 to "未下载").forEach { (value, label) ->
                FilterChip(
                    selected = vm.libraryDownloadedFilter == value,
                    onClick = { vm.libraryDownloadedFilter = value },
                    label = { Text(label) },
                )
            }
        }
        Text("来源分组", style = MaterialTheme.typography.titleMedium)
        ChipRow {
            FilterChip(selected = vm.sectionId == "all", onClick = { vm.sectionId = "all" }, label = { Text("全部分组") })
            sections.forEach { section ->
                FilterChip(
                    selected = vm.sectionId == section.id,
                    onClick = { vm.sectionId = section.id },
                    label = { Text(section.name) },
                )
            }
        }
        Text("大分类", style = MaterialTheme.typography.titleMedium)
        ChipRow {
            FilterChip(selected = vm.groupId == "all", onClick = { vm.setGroup("all") }, label = { Text("全部分类") })
            catalog.groups.forEach { group ->
                FilterChip(
                    selected = vm.groupId == group.id,
                    onClick = { vm.setGroup(group.id) },
                    label = { Text(group.name) },
                )
            }
        }
    }
}


@Composable
fun FontDetail(vm: FontsViewModel, familyId: String, padding: PaddingValues) {
    val catalog = vm.catalog ?: return
    val family = catalog.family(familyId) ?: return
    var selectedId by remember(family.id) { mutableStateOf(family.initialFace()?.id) }
    val selected = family.faces.firstOrNull { it.id == selectedId } ?: family.initialFace()
    var previewSize by remember(family.id) { mutableIntStateOf(32) }
    var axis by remember(selected?.id) { mutableFloatStateOf((selected?.weight ?: 400).toFloat()) }
    val state = selected?.let { vm.status(it.id) } ?: FaceStatus.Absent
    val sample = vm.previewFor(family.id)
    val useBundled = selected != null && selected.id == family.initialFace()?.id &&
        sample == DEFAULT_PREVIEW && (!selected.variable || axis.toInt() == selected.weight)
    var typeface by remember(selected?.id) { mutableStateOf<AndroidTypeface?>(null) }
    var failedPreview by remember(selected?.id, sample) { mutableStateOf(false) }
    var retryPreview by remember(selected?.id) { mutableIntStateOf(0) }
    LaunchedEffect(selected?.id, axis.toInt(), useBundled, state is FaceStatus.Ready, retryPreview) {
        val face = selected ?: return@LaunchedEffect
        failedPreview = false
        if (useBundled) {
            typeface = null
        } else {
            typeface = vm.typefaceFor(face, if (face.variable) axis.toInt() else null, allowPreviewDownload = true)
            failedPreview = typeface == null
        }
    }
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        PreviewEditor(vm, family.id, typeface, previewSize, selected.takeIf { useBundled }, failedPreview)
        if (failedPreview) TextButton(onClick = { retryPreview++ }) { Text("重试预览") }
        if (selected == null) {
            Text(family.statusDetail.ifBlank { "这个名字还没有字体文件。" }, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("字号 ${previewSize}px", style = MaterialTheme.typography.titleMedium)
            Slider(value = previewSize.toFloat(), onValueChange = { previewSize = it.toInt() }, valueRange = 18f..72f)
            if (selected.variable) {
                Text("可变字重 ${axis.toInt()}", style = MaterialTheme.typography.titleMedium)
                Slider(value = axis, onValueChange = { axis = it }, valueRange = 100f..900f)
            }
            val opticals = family.faces.map { it.optical to it.opticalLabel }.distinct().filter { it.first.isNotBlank() }
            if (opticals.size > 1) {
                Text("光学尺寸", style = MaterialTheme.typography.titleMedium)
                ChipRow(fadeColor = MaterialTheme.colorScheme.surface) {
                    opticals.forEach { (optical, label) ->
                        FilterChip(
                            selected = selected.optical == optical,
                            onClick = {
                                selectedId = family.faces.firstOrNull {
                                    it.optical == optical && it.weight == selected.weight && it.italic == selected.italic && it.variable == selected.variable
                                }?.id ?: family.faces.first { it.optical == optical }.id
                            },
                            label = { Text(label.ifBlank { optical }) },
                        )
                    }
                }
            }
            val pool = family.faces.filter { selected.optical.isBlank() || it.optical == selected.optical }
            val weights = pool.distinctBy { it.variable to it.weight }.sortedWith(compareBy({ it.variable }, { it.weight }))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("字重", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                // 预览字重的显式下载钮（用户定）：就一个钮，把当前预览用的这个
                // 字重下到本地存储；与上面的静默自动预览缓存并存，不带状态/徽标。
                Button(onClick = { vm.download(selected) }) { Text("下载预览字体") }
            }
            ChipRow(fadeColor = MaterialTheme.colorScheme.surface) {
                weights.forEach { chip ->
                    FilterChip(
                        selected = selected.variable == chip.variable && selected.weight == chip.weight,
                        onClick = {
                            selectedId = (pool.firstOrNull {
                                it.variable == chip.variable && it.weight == chip.weight && it.italic == selected.italic
                            } ?: pool.first { it.variable == chip.variable && it.weight == chip.weight }).id
                        },
                        label = { Text(if (chip.variable) "可变" else chip.weightLabel) },
                    )
                }
                if (pool.any { it.italic }) {
                    val twin = pool.any { it.weight == selected.weight && it.variable == selected.variable && it.italic != selected.italic }
                    FilterChip(
                        selected = selected.italic,
                        onClick = {
                            if (twin) {
                                selectedId = pool.first {
                                    it.weight == selected.weight && it.variable == selected.variable && it.italic != selected.italic
                                }.id
                            }
                        },
                        enabled = twin,
                        label = { Text("斜体") },
                    )
                }
            }
            DownloadBlock(vm, family, selected, state)
        }
        InfoCard("介绍", family.summary)
        InfoCard("许可", family.license, family.licenseUrl)
    }
}

/**
 * 详情页预览卡：点文字进入编辑态，写回即是这套字体单独的预览文字
 * （[FontsViewModel.setFamilyPreview]，与全局预览同一套持久化）；
 * 右下角 × 已按用户决定整个删掉——清空输入框再提交就是恢复全局预览的路子，
 * 框永远不会变空白。查看态仍是原来的字体 / 字号 / 行高渲染。
 */
@Composable
private fun PreviewEditor(
    vm: FontsViewModel, familyId: String, typeface: AndroidTypeface?, size: Int,
    bundledFace: FontFace?, failedPreview: Boolean,
) {
    val current = vm.previewFor(familyId)
    var editing by remember(familyId) { mutableStateOf(false) }
    var draft by remember(familyId) { mutableStateOf(current) }
    // 外面改了预览文字（比如设置页改了全局预览）时跟上；正在编辑不碰草稿。
    LaunchedEffect(current) {
        if (!editing) draft = current
    }
    val focusRequester = remember(familyId) { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // 失焦提交的守卫：onFocusChanged 进组合时先发一次初始未聚焦态，
    // 必须确认之前聚焦过才算“失焦”；editing 翻转时复位。
    var hadFocus by remember(editing) { mutableStateOf(false) }
    val textStyle = TextStyle(
        fontFamily = typeface?.let { ComposeFontFamily(ComposeTypeface(it)) },
        fontSize = size.sp,
        lineHeight = (size * 1.35f).sp,
        color = MaterialTheme.colorScheme.onSurface,
    )
    // 提交是幂等的：按完成和失焦可能连着触发两次，第二次 editing 已是 false 直接返回。
    fun commit() {
        if (!editing) return
        editing = false
        if (draft.isBlank()) vm.clearFamilyPreview(familyId) else vm.setFamilyPreview(familyId, draft)
    }
    LaunchedEffect(editing) {
        if (editing) focusRequester.requestFocus()
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (editing) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().padding(TokiSpacing.xl)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        if (it.hasFocus) hadFocus = true
                        else if (hadFocus) {
                            hadFocus = false
                            commit()
                        }
                    },
                textStyle = textStyle,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit(); focusManager.clearFocus() }),
                minLines = 3,
                maxLines = 8,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    if (draft.isEmpty()) {
                        Text(
                            "清空后恢复全局预览",
                            style = textStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                        )
                    }
                    innerTextField()
                },
            )
        } else {
            Column(
                Modifier.fillMaxWidth().padding(TokiSpacing.xl).clickable { draft = current; editing = true },
                verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
            ) {
                when {
                    bundledFace != null -> BundledFontSpecimen(bundledFace, size)
                    typeface != null -> Text(
                        text = current,
                        modifier = Modifier.fillMaxWidth(),
                        style = textStyle,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    else -> Text(
                        if (failedPreview) "无法加载自定义预览" else "正在加载预览…",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                // “可点编辑”的提示，顺带说明 × 删掉之后恢复全局预览的办法：清空再提交。
                Text(
                    "轻点文字可编辑，清空后恢复全局预览",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DownloadBlock(vm: FontsViewModel, family: FontFamily, face: FontFace, state: FaceStatus) {
    // 下载入口：主按钮点开底部面板（FontDownloadSheet），每个字重在面板里单独
    // 下载、看状态和进度（旧的分体按钮 + 多选下拉菜单已被面板取代）。
    // 当前选中的字重正在下载时，主按钮变「取消」（掐这一个），与旧行为一致。
    // 删除 / 打开已按用户要求从本页移除（删除在设置的文件管理里、打开位置在
    // 下载面板里都有，不在本页重复）。
    var sheetOpen by remember(family.id) { mutableStateOf(false) }
    if (state is FaceStatus.Downloading && state.progress >= 0f) {
        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
    } else if (state is FaceStatus.Downloading || state is FaceStatus.Queued) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = {
                when (state) {
                    is FaceStatus.Downloading, FaceStatus.Queued -> vm.cancel(face)
                    else -> sheetOpen = true
                }
            },
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shape = RoundedCornerShape(28.dp),
        ) {
            Text(
                when (state) {
                    is FaceStatus.Downloading, FaceStatus.Queued -> "取消"
                    else -> "下载字体"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
            )
        }
    }
    if (sheetOpen) {
        FontDownloadSheet(vm, family, face, onDismiss = { sheetOpen = false })
    }
}

/**
 * 详情页的下载面板（底部弹出）：同一套字体的每个字重一行，各自下载、各自看状态。
 * 行内状态直接读 ViewModel 的 downloads——下载状态在 ViewModel 级，关掉面板、
 * 切到别的页面，下载都在后台继续；顶栏右端同时会出现「下载中」钮可以跳回来。
 * 下载中在对应行下方出进度条；到 100%（Ready）显示「完成」，并给出打开所在
 * 文件夹的入口（走 [FontsViewModel.openInFileManager]：文件本体就在公共下载
 * 目录的 TokiFonts 文件夹里，直接打开那个文件夹）。
 * 候选与旧下拉菜单同一口径：按当前选中字重的光学尺寸过滤后按字重去重。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontDownloadSheet(
    vm: FontsViewModel,
    family: FontFamily,
    selected: FontFace,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val pool = family.faces.filter { selected.optical.isBlank() || it.optical == selected.optical }
    val weights = pool.distinctBy { it.variable to it.weight }
        .sortedWith(compareBy({ it.variable }, { it.weight }))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // 内容居中限宽 640dp（M3 面板在宽屏上的标准上限）：手机上仍是全宽面板，
        // 宽屏时字重列表不拉满整屏。
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
            ) {
                Text(family.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "每个字重单独下载，关掉面板也会在后台继续。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                weights.forEach { face -> DownloadWeightRow(vm, face) }
            }
        }
    }
}

/** 下载面板里的一行：一个字重的名字、状态（完成 / 下载中百分比 / 失败原因）和它自己的动作。 */
@Composable
private fun DownloadWeightRow(vm: FontsViewModel, face: FontFace) {
    val state = vm.status(face.id)
    Column(Modifier.fillMaxWidth().padding(vertical = TokiSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (face.variable) "可变" else face.weightLabel,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    when (state) {
                        is FaceStatus.Ready -> "完成"
                        is FaceStatus.Downloading ->
                            if (state.progress >= 0f) "下载中 ${(state.progress * 100).toInt()}%" else "正在解压"
                        FaceStatus.Queued -> "排队中"
                        is FaceStatus.Failed -> "下载失败：${state.message}"
                        FaceStatus.Absent -> "未下载 · ${face.bytes.toSizeLabel()}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state is FaceStatus.Ready) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            when (state) {
                is FaceStatus.Ready -> TextButton(onClick = { vm.openInFileManager(face) }) {
                    Symbol("folder_open", size = 18.dp)
                    Text("打开位置", modifier = Modifier.padding(start = 4.dp))
                }
                is FaceStatus.Downloading, FaceStatus.Queued ->
                    TextButton(onClick = { vm.cancel(face) }) { Text("取消") }
                is FaceStatus.Failed ->
                    TextButton(onClick = { vm.download(face) }) { Text("重试") }
                FaceStatus.Absent ->
                    Button(onClick = { vm.download(face) }) { Text("下载") }
            }
        }
        if (state is FaceStatus.Downloading || state is FaceStatus.Queued) {
            if (state is FaceStatus.Downloading && state.progress >= 0f) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().padding(top = TokiSpacing.sm),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = TokiSpacing.sm))
            }
        }
    }
}

/**
 * 单行横向内容的边缘淡出：只在对应方向还能继续滚动时淡出该边；
 * 内容放得下时两边都不淡出。
 *
 * 淡出直接画背景色的透明度渐变盖在内容上（TokiUI/MD3E 做法）：
 * 边缘是实色背景色、向内淡到透明，只调透明度，不用 DstIn 遮罩——
 * 遮罩会把同一画布上已画好的页面渐变也一起擦掉，边缘发黑。
 * [color] 取这行所在位置的页面底色：列表顶部是 surfaceContainer，
 * 详情页中部传 surface。
 */
@Composable
private fun Modifier.horizontalEdgeFade(
    showStart: Boolean,
    showEnd: Boolean,
    fadeWidth: Dp = 24.dp,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier =
    drawWithContent {
        drawContent()
        if ((!showStart && !showEnd) || size.width <= 0f) return@drawWithContent
        val fade = fadeWidth.toPx().coerceAtMost(size.width / 2f)
        val fraction = fade / size.width
        val ltr = layoutDirection == LayoutDirection.Ltr
        val fadeStart = if (ltr) showStart else showEnd
        val fadeEnd = if (ltr) showEnd else showStart
        drawRect(
            brush = Brush.horizontalGradient(
                0f to color.copy(alpha = if (fadeStart) 1f else 0f),
                fraction to color.copy(alpha = 0f),
                (1f - fraction) to color.copy(alpha = 0f),
                1f to color.copy(alpha = if (fadeEnd) 1f else 0f),
            ),
        )
    }

@Composable
private fun Modifier.horizontalEdgeFade(
    scroll: ScrollState,
    fadeWidth: Dp = 24.dp,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier =
    horizontalEdgeFade(showStart = scroll.value > 0, showEnd = scroll.value < scroll.maxValue, fadeWidth = fadeWidth, color = color)

@Composable
private fun ChipRow(fadeColor: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Row(
        Modifier.horizontalScroll(scroll).horizontalEdgeFade(scroll, color = fadeColor),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun InfoCard(title: String, body: String, licenseUrl: String = "") {
    val context = androidx.compose.ui.platform.LocalContext.current
    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            if (licenseUrl.isNotBlank()) {
                TextButton(onClick = { openLink(context, licenseUrl) }) { Text("查看原版许可证") }
            }
        }
    }
}
