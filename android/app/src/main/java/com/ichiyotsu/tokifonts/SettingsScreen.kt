@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 设置页的行语言，照 TokiMusic「我的」页（ui/settings 的 SubRow 与二级页行）：
 * 同组卡片用分段圆角（组首上 28 / 下 4、中间 4、组末上 4 / 下 28、单项 28），
 * 组内行距 4dp，行高 64dp；说明文字不塞进卡片，移到卡外单独一行
 * （bodySmall、onSurfaceVariant、水平 4dp）。
 */
enum class SettingsSegment { First, Middle, Last, Single }

fun settingsSegmentShape(segment: SettingsSegment): Shape = when (segment) {
    SettingsSegment.First -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    SettingsSegment.Middle -> RoundedCornerShape(4.dp)
    SettingsSegment.Last -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
    SettingsSegment.Single -> RoundedCornerShape(28.dp)
}

/** 设置入口行：标题 + 右侧 chevron，整卡可点（TokiMusic 的 SubRow）。 */
@Composable
fun SettingsEntryRow(
    title: String,
    segment: SettingsSegment,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(segment),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Symbol("chevron_right", size = 24.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 设置开关行：整卡可点切换，右侧是 Switch（TokiMusic 二级页的开关行）。 */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    segment: SettingsSegment,
    enabled: Boolean = true,
) {
    Card(
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(segment),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

/** 设置动作行：整卡可点的纯标题行（如「清除下载」），无 chevron、无控件。 */
@Composable
private fun SettingsActionRow(
    title: String,
    segment: SettingsSegment,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = settingsSegmentShape(segment),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
}

/** 卡外说明行：跟在对应卡片下方（TokiMusic 把备注移到栏外的做法）。 */
@Composable
fun SettingsNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/**
 * 设置索引页（settingsPage = "main"）：入口组（通用 / 存储 / 关于）+ 全局预览文字。
 * 去向：外观 → 通用页（SettingsGeneralScreen）；存储整段（计数 / 一键下载 /
 * 文件管理 / 设备字体文件 / 清除）→ 存储页（SettingsStorageScreen）；更新与关于
 * 合并进「关于」页（SettingsAboutScreen）。全局预览文字原在通用页，本轮按
 * 用户要求搬到索引页、放在入口组下方（关于入口之下）。
 */
@Composable
fun SettingsScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(vm.settingsScrollState).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SettingsEntryRow("通用", SettingsSegment.First) { vm.settingsPage = "general" }
            SettingsEntryRow("存储", SettingsSegment.Middle) { vm.settingsPage = "storage" }
            SettingsEntryRow("关于", SettingsSegment.Last) { vm.settingsPage = "about" }
        }
        // 「全局预览文字」标题在框外上方（与设置页其它段标题同一落位，用户定）；
        // 框内只剩预览文字与右侧的恢复默认图标钮。预览文字框用 Android 17 /
        // M3 Expressive 的填充式输入框：大圆角、填充容器色、静止状态不描边
        // 不画下划线；标签槽去掉后框高随之变矮（不再为空标签留位）。
        Column(verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
            Text(
                "全局预览文字",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = TokiSpacing.titleGlyphInset),
            )
            TextField(
            value = vm.previewText,
            onValueChange = vm::updatePreview,
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
            trailingIcon = {
                // 「恢复默认」改成框内右侧的图标钮（用户定）：不用文字钮。外层留
                // 12dp 右距让图标不贴框边，钮本身 40dp、字形 22dp，与框内文字区
                // 之间靠 TextField 自带的 trailing 槽位隔开，文字不会钻到图标下。
                Box(Modifier.padding(end = 12.dp)) {
                    TokiLongPressLabel("恢复默认") {
                        IconButton(onClick = vm::resetPreview, modifier = Modifier.size(40.dp)) {
                            Symbol("restart_alt", size = 22.dp)
                        }
                    }
                }
            },
            )
        }
        SettingsNote("字体列表和还没单独改过的详情页都用这段文字。某一套字体在详情页改过的，不会被这里覆盖。")
    }
}

/**
 * 关于页（settingsPage = "about"）：原索引页的「更新」与「关于」两段合并到这里，
 * 仍用 Section 卡：更新段是检查更新按钮，关于段是应用名与版本号。
 */
@Composable
fun SettingsAboutScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Section(title = "") {
            Text("TokiFontsTest", style = MaterialTheme.typography.headlineMedium)
            Text("版本 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text("versionCode ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Section(title = "更新") {
            Button(
                onClick = { vm.checkUpdate(manual = true) },
                enabled = !vm.updateChecking,
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(
                    if (vm.updateChecking) "正在检查" else "检查更新",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * 通用页（settingsPage = "general"）：原「外观」一段（预览文字已搬到索引页）。
 * 每个开关一张 Single 分段卡 + 一条卡外说明；主题组是一张 Single 卡，
 * 控件与标签收进卡内。
 */
@Composable
fun SettingsGeneralScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = settingsSegmentShape(SettingsSegment.Single),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsChoiceDropdown("主题", listOf("跟随系统", "浅色", "深色"), vm.themeMode, vm::persistTheme)
            }
        }
        SettingsSwitchRow(
            "动态取色",
            vm.dynamicColor && supportsDynamicColor,
            { vm.setDynamic(it) },
            SettingsSegment.Single,
            enabled = supportsDynamicColor,
        )
        SettingsNote(if (supportsDynamicColor) "用壁纸颜色生成界面配色" else "当前系统不支持动态取色")
        SettingsSwitchRow("减少动效", vm.reduceMotion, vm::persistReduceMotion, SettingsSegment.Single)
        SettingsNote("减少位移、缩放与页面动画，同时遵循系统动画设置")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = settingsSegmentShape(SettingsSegment.Single),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(TokiSpacing.xl)) {
                SettingsChoiceDropdown(
                    "玻璃可视化",
                    GlassVisualization.entries.map { "${it.percentage}%" },
                    vm.glassVisualization.ordinal,
                    { vm.persistGlassVisualization(GlassVisualization.entries[it]) },
                )
            }
        }
        SettingsNote("100% 为纯色，25%–75% 逐级降低遮罩强度与背景模糊")
    }
}

/** Common setting choice row, right aligned value with a single anchor. */
@Composable
private fun SettingsChoiceDropdown(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Box {
            Surface(
                onClick = { expanded = true },
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(percent = 50),
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp).padding(horizontal = TokiSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
                ) {
                    Text(options[selected.coerceIn(options.indices)], style = MaterialTheme.typography.labelLarge)
                    Symbol("expand_more", size = 20.dp)
                }
            }
            TokiDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEachIndexed { index, name ->
                    TokiSelectableMenuItem(selected = selected == index, label = name) {
                        expanded = false
                        onSelect(index)
                    }
                }
            }
        }
    }
}

/**
 * 存储页（settingsPage = "storage"）：原「存储」整段。
 * 计数 / 文件管理 / 清除下载是一组分段卡（首 / 中 / 末），说明在卡外；
 * 一键下载入口沿用原来的控件形态，清除下载的确认弹窗随页搬来。
 */
@Composable
fun SettingsStorageScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog
    var confirmClear by remember { mutableStateOf(false) }
    val downloaded = catalog?.families?.flatMap { it.faces }?.count { vm.status(it.id) is FaceStatus.Ready } ?: 0
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(vm.settingsStorageScrollState).imePadding().padding(padding.asPagePadding()),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = settingsSegmentShape(SettingsSegment.First),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("已下载字体", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("$downloaded 个 · ${vm.cacheBytes.toSizeLabel()}", style = MaterialTheme.typography.titleMedium)
                }
            }
            SettingsEntryRow("字体文件管理", SettingsSegment.Middle, enabled = downloaded > 0) { vm.settingsPage = "files" }
            SettingsEntryRow("设备字体文件", SettingsSegment.Middle) { vm.settingsPage = "devicefonts" }
            SettingsActionRow("清除预览缓存", SettingsSegment.Middle) { vm.clearPreviewCache() }
            SettingsActionRow("清除下载", SettingsSegment.Last, enabled = downloaded > 0 || vm.cacheBytes > 0) { confirmClear = true }
        }
        SettingsNote("正式下载保存在 Download/TokiFontsTest。默认预览可离线查看，自定义预览的字体只保存在应用缓存。")
        BulkDownloadEntry(vm)
        vm.bulk?.let { bulk ->
            BulkProgressCard(bulk, onCancel = vm::cancelBulkDownload)
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            modifier = Modifier.tokiDialogWidth(),
            properties = TokiDialogProperties,
            title = { Text("清除下载") },
            text = { Text("删除已经下载到本应用的字体文件。系统下载目录里另存的副本不会被删掉。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearAll()
                }) { Text("清除") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}

/**
 * MD3E 官方 ButtonGroup 的单选封装：组内是 toggleableItem（选中态由组管理）。
 *（对照 TokiStudio `ui/components/Common.kt` 的 TokiToggleButtonGroup。）
 */
@Composable
private fun TokiToggleButtonGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    ButtonGroup(
        overflowIndicator = { state ->
            TokiLongPressLabel("更多选项") {
                IconButton(
                    onClick = { state.show() },
                    modifier = Modifier.semantics { contentDescription = "更多选项" },
                ) {
                    Symbol("more_vert", size = 24.dp)
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, label ->
            toggleableItem(
                checked = i == selectedIndex,
                label = label,
                onCheckedChange = { checked -> if (checked) onSelect(i) },
                weight = 1f,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

/**
 * 设备字体文件（设置 → 存储 → 设备字体文件）：列 Download 目录下 MediaStore 对本应用
 * 可见的字体文件（进入页面时重新扫描）。每行文件名 + 大小（在子文件夹里时再加一行
 * 位置），「打开」在系统文件管理器里打开它所在的文件夹。可见范围的口径见
 * [FontStore.scanDeviceFontFiles]：无存储权限时实际只有本应用下载到 TokiFonts 的字体。
 */
@Composable
fun DeviceFontFilesScreen(vm: FontsViewModel, padding: PaddingValues) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshDeviceFontFiles() }
    val files = vm.deviceFontFiles
    LazyColumn(
        Modifier.fillMaxSize().contentEdgeFade(),
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        item {
            Text(
                if (files.isEmpty()) "在下载目录里没有找到字体文件。" else "在下载目录里找到 ${files.size} 个字体文件。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(files, key = { it.uri.toString() }) { file ->
            Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = TokiSpacing.xl, vertical = TokiSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(file.name, style = MaterialTheme.typography.titleMedium)
                        val folder = file.relativePath.trim('/')
                        Text(
                            if (folder == "Download") file.size.toSizeLabel() else "${file.size.toSizeLabel()} · $folder",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { if (!openDeviceFontFileLocation(context, file)) vm.flash("没有可以打开位置的应用") }) { Text("打开") }
                }
            }
        }
    }
}

/**
 * 字体文件管理（设置 → 存储 → 字体文件管理）：只列已经下载到本机的字体文件，
 * 按套分组，每行一个文件，点删除就卸载这个文件（删本机文件，可重新下载）。
 */
@Composable
fun FontFileManagerScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog
    val groups = catalog?.families?.mapNotNull { family ->
        val ready = family.faces.filter { vm.status(it.id) is FaceStatus.Ready }
        if (ready.isEmpty()) null else family to ready
    }.orEmpty()
    val total = groups.sumOf { it.second.size }
    LazyColumn(
        Modifier.fillMaxSize().contentEdgeFade(),
        contentPadding = padding.asPagePadding(),
        verticalArrangement = Arrangement.spacedBy(TokiSpacing.lg),
    ) {
        item {
            Text(
                if (total == 0) "还没有下载的字体文件。" else "已下载 $total 个字体文件，占用 ${vm.cacheBytes.toSizeLabel()}。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groups.forEach { (family, faces) ->
            item {
                Text(family.name, style = MaterialTheme.typography.titleLarge)
            }
            items(faces, key = { it.id }) { face ->
                Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = TokiSpacing.xl, vertical = TokiSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (face.variable) "可变" else face.weightLabel,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                face.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { vm.delete(face) }) { Text("删除") }
                    }
                }
            }
        }
    }
}
