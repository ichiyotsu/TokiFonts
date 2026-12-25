package com.ichiyotsu.tokifonts

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** 安装页的三个板块：key 是收起状态的键，标题与顶栏标题同一左缘（见 InstallResourcesScreen）。 */
private data class InstallSection(val key: String, val title: String, val category: ToolCategory)

private val InstallSections = listOf(
    InstallSection("prerequisite", "前置工具", ToolCategory.Prerequisite),
    InstallSection("root", "临时Root", ToolCategory.RootTool),
    InstallSection("installer", "安装器", ToolCategory.Installer),
)

/**
 * 工具图标：三星 One UI 式圆角方形（squircle，30% 圆角），统一 24dp
 * （原 48dp，用户反馈太大，缩小一半）。13 个工具全部用真实图标，来源逐个核实：
 * Shizuku / KernelSU 是官方图标资源；RootMyS24 用仓库自带前景 PNG 合成官方背景色，
 * SamTimer / Time-My-Galaxy 用仓库 mipmap-xxxhdpi 位图（SamTimer 另与官方 APK 的
 * 640dpi 图标核对一致后取 APK 版）；zFont 从官方 APK 抽 xxxhdpi 前景+背景层合成；
 * RootMyGalaxy 三兄弟、DirtyFrag、GalaxyCrash、GhostSam、SamFonts 的官方图标只有
 * 矢量前景+背景，按原路径原色渲染成位图（脚本在 work/fix-round/vector_icon.py）。
 * 没有任何工具需要字母占位；占位分支只作兜底保留。
 */
private val ToolIconResources: Map<String, Int> = mapOf(
    "shizuku" to R.drawable.icon_shizuku,
    "rootmygalaxy" to R.drawable.icon_rootmygalaxy,
    "rootmygalaxy-next" to R.drawable.icon_rootmygalaxy_next,
    "rootmygalaxy-ultra" to R.drawable.icon_rootmygalaxy_ultra,
    "root-my-s24" to R.drawable.icon_root_my_s24,
    "samtimer" to R.drawable.icon_samtimer,
    "time-my-galaxy" to R.drawable.icon_time_my_galaxy,
    "ghostsam" to R.drawable.icon_ghostsam,
    "dirtyfrag" to R.drawable.icon_dirtyfrag,
    "galaxycrash" to R.drawable.icon_galaxycrash,
    "kernelsu" to R.drawable.icon_kernelsu,
    "samfonts" to R.drawable.icon_samfonts,
    "zfont" to R.drawable.icon_zfont,
)

private val ToolIconPalette: List<Color> = listOf(
    Color(0xFF5B7DB1), Color(0xFF7A6FB0), Color(0xFF4E937A), Color(0xFFB07D4F),
    Color(0xFF9C5B70), Color(0xFF4F7FA8), Color(0xFF6B8E5A), Color(0xFF8A6D4B),
)

@Composable
private fun ToolIcon(tool: InstallerTool) {
    val shape = RoundedCornerShape(percent = 30)
    val res = ToolIconResources[tool.id]
    if (res != null) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            modifier = Modifier.size(24.dp).clip(shape),
        )
    } else {
        val color = ToolIconPalette[(tool.id.hashCode() and Int.MAX_VALUE) % ToolIconPalette.size]
        Surface(shape = shape, color = color, modifier = Modifier.size(24.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    tool.name.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
fun InstallResourcesScreen(vm: FontsViewModel, padding: PaddingValues) {
    LaunchedEffect(Unit) {
        vm.refreshModelDb()
        vm.refreshCompatibilityCatalogue()
    }
    val searching = vm.installSearchOpen
    LazyColumn(
        Modifier.fillMaxSize().contentEdgeFade(),
        state = vm.installListState,
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        if (!searching) {
            item {
                Surface(
                    onClick = { vm.installPage = "autoconfig" },
                    shape = TokiCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(TokiSpacing.xl),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Symbol("smartphone", size = 28.dp, tint = MaterialTheme.colorScheme.primary)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("自动配置", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "检测这台手机的机型与固件，推荐能用的临时Root工具",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        if (!searching) {
            item {
                // 介绍文本与板块标题的左缘对齐顶栏标题文字：顶栏行左右 padding 是 pageMargin，
                // 标题文字在胶囊内再缩进 titleGlyphInset；页面内容左缘只有 pageMargin，
                // 所以这里再补一个 titleGlyphInset，标题字形与下方文字落在同一条线。
                // 搜索页不显示这段介绍（用户 2026-12-07 要求），只在主页非搜索态出现。
                Text(
                    "普通应用不能把字体写成系统字体。下面是可以用的安装器，各自有下载页和官方页面。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = TokiSpacing.titleGlyphInset),
                )
            }
        }
        if (searching) {
            item { InstallModelSearchBar(vm) }
            if (vm.installSearchQuery.isNotBlank()) {
                item { InstallModelSearchSuggestions(vm) }
                val references = vm.compatibilityCatalogue.snapshot?.entries.orEmpty()
                    .filter { it.matches(vm.installSearchQuery) }
                item { CatalogueVersionCard(vm) }
                if (references.isNotEmpty()) {
                    item {
                        Text("仓库参考记录（${references.size}）", style = MaterialTheme.typography.titleMedium)
                    }
                    items(references) { row -> CatalogueRowCard(row, showTool = true) }
                    item {
                        Text("内置兼容匹配", style = MaterialTheme.typography.titleMedium)
                    }
                }
                val hits = searchModelSupport(ToolModelSupport, InstallerTools, vm.installSearchQuery)
                val modelGroups = groupModelHits(hits)
                if (modelGroups.isEmpty()) {
                    item {
                        Text(
                            if (references.isEmpty()) "没有匹配的机型、版本或构建号" else "内置兼容记录未命中，仓库记录仅供查阅。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    // 结果按机型归组：机型标题（营销名 + 地区标签 + 型号代码）之下是
                    // 〈适配的工具〉分区，每个工具一块三段式（工具名大标题 / 机型行 /
                    // 固件行），点整块进该工具的机型支持页（全量构建列表在那里）。
                    items(modelGroups, key = { it.key }) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                            ) {
                                Text(group.name, style = MaterialTheme.typography.titleMedium)
                                group.region?.let { RegionTagChip(it) }
                                if (group.code != null && !group.name.contains(group.code)) {
                                    Text(
                                        group.code,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                "适配的工具",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            group.tools.forEach { fit ->
                                Surface(
                                    onClick = { vm.installPage = "models:${fit.toolId}" },
                                    shape = TokiCardShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        Modifier.padding(TokiSpacing.xl),
                                        verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                                    ) {
                                        Text(fit.toolName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        // 型号行（用户定稿格式）：营销名 + 地区标签盒 + 型号代码，
                                        // 一行排开，不再用括号包代码、地区也不再写成括号字样。
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                                        ) {
                                            Text(
                                                group.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            group.region?.let { RegionTagChip(it) }
                                            if (group.code != null && !group.name.contains(group.code)) {
                                                Text(group.code, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        // 固件行与机型支持页同一统一格式：按 One UI 版本
                                        // 分组、一版本一行（完整清单在工具的机型支持页，
                                        // 这里跨行截断到 6 个构建）。
                                        fit.firmwareLines.forEach { line ->
                                            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            InstallSections.forEach { section ->
                val tools = InstallerTools.filter { it.category == section.category }
                val collapsed = section.key in vm.collapsedInstallSections
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.toggleInstallSection(section.key) }
                            .padding(start = TokiSpacing.titleGlyphInset, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(section.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Symbol(if (collapsed) "chevron_right" else "expand_more", size = 24.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!collapsed) {
                    items(tools, key = { it.id }) { tool ->
                        // 整行可点进二级页：版本列表与官方网站入口都在二级页里（见
                        // InstallToolReleases），主页行不再放「查看版本 / 官方网站」按钮。
                        Surface(
                            onClick = { vm.installPage = "releases:${tool.id}" },
                            shape = TokiCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                                // 图标与名称同行居中对齐：图标正对名称这一行的中线。
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ToolIcon(tool)
                                    Text(tool.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Text(tool.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 读系统属性（反射 SystemProperties）：只读 ro.* 键，不需要任何权限。 */
private fun systemProperty(key: String): String? = runCatching {
    val cls = Class.forName("android.os.SystemProperties")
    cls.getMethod("get", String::class.java).invoke(null, key) as? String
}.getOrNull()?.takeIf { it.isNotBlank() }

/**
 * 检测本机信息：型号代码（Build.MODEL）、营销名（ro.product.marketname；显示时优先使用机型数据库的名称）、PDA 构建号（从指纹/显示名/Build.ID 解析）、Android 版本、
 * One UI 版本（ro.build.version.oneui，多数三星机型读不到，读不到就如实写未读到）。
 * 全程只读 Build 字段与系统属性，不申请任何权限，也不需要用户授权或点按启动。
 */
private fun readDeviceInfo(): DeviceInfo {
    val model = Build.MODEL.orEmpty()
    val marketing = systemProperty("ro.product.marketname")
    val pda = parsePdaBuild(model, Build.FINGERPRINT, Build.DISPLAY, Build.ID)
    // ro.build.version.oneui 是编码整数（90000 = One UI 9），必须解码后再显示。
    val oneUi = formatOneUiVersion(systemProperty("ro.build.version.oneui"))
    return DeviceInfo(
        modelCode = model,
        marketingName = marketing,
        pdaBuild = pda,
        androidVersion = Build.VERSION.RELEASE.orEmpty(),
        oneUiVersion = oneUi,
    )
}

@Composable
private fun DeviceInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * 自动配置（安装页主页顶部入口）：进页面即检测本机（无需授权），把机型/构建与
 * ToolModelSupport 匹配，给出建议的临时Root工具（构建被明确列出 = 强匹配；
 * 只有机型命中时如实写明构建未列出）与所需前置工具。点建议卡进该工具的二级页。
 */
@Composable
fun InstallAutoConfigScreen(vm: FontsViewModel, padding: PaddingValues) {
    LaunchedEffect(Unit) { vm.refreshModelDb() }
    val info = remember { readDeviceInfo() }
    val matches = remember(info) { matchDeviceToTools(ToolModelSupport, InstallerTools, info.modelCode, info.pdaBuild) }
    val matchedTools = remember(matches) {
        matches.map { it.toolId }.distinct().mapNotNull { id -> InstallerTools.firstOrNull { it.id == id } }
    }
    val prerequisites = remember(matchedTools) { autoConfigPrerequisites(matchedTools) }
    LazyColumn(
        Modifier.fillMaxSize().contentEdgeFade(),
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        item {
            Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                    Text("这台设备", style = MaterialTheme.typography.titleLarge)
                    DeviceInfoRow("机型", deviceModelDisplayName(info.modelCode, info.marketingName).ifBlank { "未读到" })
                    DeviceInfoRow("型号代码", info.modelCode.ifBlank { "未读到" })
                    DeviceInfoRow("固件构建", info.pdaBuild ?: "未解析到")
                    DeviceInfoRow("Android 版本", info.androidVersion.ifBlank { "未读到" })
                    DeviceInfoRow("One UI 版本", info.oneUiVersion?.let { "One UI $it" } ?: "未读到（不影响按构建号匹配）")
                }
            }
        }
        item {
            Text("建议", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = TokiSpacing.titleGlyphInset))
        }
        if (matches.isEmpty()) {
            item {
                Text(
                    "没有临时Root工具的机型数据命中这台设备。可以回安装页按机型搜索，或逐个看工具的机型支持页确认。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = TokiSpacing.titleGlyphInset),
                )
            }
        } else {
            items(matches, key = { "${it.toolId}:${it.heading}" }) { match ->
                Surface(
                    onClick = { vm.installPage = "releases:${match.toolId}" },
                    shape = TokiCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                        Text(match.toolName, style = MaterialTheme.typography.titleMedium)
                        // 机型行与搜索/机型页同一呈现：名字去掉地区括号注，地区进标签盒。
                        val (matchName, matchRegions) = modelHeadingDisplay(match.heading, showNames = false)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                        ) {
                            Text(matchName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            matchRegions.forEach { RegionTagChip(it) }
                        }
                        Text(
                            if (match.exactBuild) "强匹配：这个构建号在它的支持列表里明确列出。" else "机型命中，但你这个构建号没有在它的支持列表里列出——能不能用要以工具自己的说明为准，这里不声称支持。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (match.exactBuild) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Text("所需前置工具", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = TokiSpacing.titleGlyphInset))
            }
            items(prerequisites, key = { it.toolName }) { need ->
                Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
                        Text(
                            "${need.toolName}：${if (need.needed) "需要" else "不需要"}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(need.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Text(
                "检测只读手机的机型与固件信息，不需要任何权限或授权。匹配只对照各工具自己公布的机型数据，不在列表里的构建不会被说成支持。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = TokiSpacing.titleGlyphInset),
            )
        }
    }
}

/** 安装页主页的机型搜索框：顶栏搜索钮展开，自动聚焦；关闭钮同时清空 query。 */
@Composable
private fun InstallModelSearchBar(vm: FontsViewModel) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = vm.installSearchQuery,
            onValueChange = { vm.installSearchQuery = it },
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            singleLine = true,
            label = { Text("搜索机型、构建号或系统版本") },
            shape = RoundedCornerShape(28.dp),
        )
        IconButton(onClick = { vm.installSearchQuery = ""; vm.installSearchOpen = false }) { Symbol("close", size = 24.dp) }
    }
}

/** 地区小标签：细框小盒，里面写地区名（美版 / 韩版 / 国行 …），跟在机型名或型号代码后面。 */
@Composable
fun RegionTagChip(tag: String) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

/** 主页搜索建议：版本 / 构建号两组（跨全部工具），点一行把该行文本设为 query。机型组已删（用户定）：搜索结果本身按机型完整呈现，建议里再列一遍机型是重复。 */
@Composable
private fun InstallModelSearchSuggestions(vm: FontsViewModel) {
    val suggestions = modelSearchSuggestions(ToolModelSupport, vm.installSearchQuery)
    if (suggestions.versions.isEmpty() && suggestions.builds.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
        val groups = listOf(
            "版本" to suggestions.versions,
            "构建号" to suggestions.builds,
        )
        groups.forEach { (title, values) ->
            if (values.isNotEmpty()) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                values.forEach { value ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.installSearchQuery = value }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                    ) {
                        Text(value, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
