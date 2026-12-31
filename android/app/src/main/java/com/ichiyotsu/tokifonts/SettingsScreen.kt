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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.ichiyotsu.codesign.blur.CodesignSettingsBody
import io.github.ichiyotsu.codesign.blur.CodesignSettingsGroup
import io.github.ichiyotsu.codesign.blur.CodesignPreferenceRow
import io.github.ichiyotsu.codesign.blur.codesignRowPosition

private fun settingsIcon(name: String): ImageVector? = RoundedIconByName[name]

@Composable
private fun FontsSettingsBody(
    padding: PaddingValues,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    CodesignSettingsBody(
        modifier = Modifier.fillMaxSize().contentEdgeFade().imePadding()
            .padding(start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction)),
        topPadding = padding.calculateTopPadding() + 8.dp,
        bottomPadding = padding.calculateBottomPadding() + 24.dp,
        scrollState = scrollState,
        content = content,
    )
}

@Composable
fun SettingsNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
fun SettingsScreen(vm: FontsViewModel, padding: PaddingValues) {
    FontsSettingsBody(padding, vm.settingsScrollState) {
        CodesignSettingsGroup {
            val count = if (vm.testingUnlocked) 4 else 3
            CodesignPreferenceRow("通用", position = codesignRowPosition(0, count),
                leadingIcon = settingsIcon("tune"), onClick = { vm.settingsPage = "general" })
            CodesignPreferenceRow("存储", position = codesignRowPosition(1, count),
                leadingIcon = settingsIcon("folder_open"), onClick = { vm.settingsPage = "storage" })
            CodesignPreferenceRow("关于", position = codesignRowPosition(2, count),
                leadingIcon = settingsIcon("smartphone"), onClick = { vm.settingsPage = "about" })
            if (vm.testingUnlocked) CodesignPreferenceRow("测试", position = codesignRowPosition(3, count),
                leadingIcon = settingsIcon("palette"), onClick = { vm.settingsPage = "testing" })
        }
        CodesignSettingsGroup(title = "全局预览文字") {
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

@Composable
fun SettingsAboutScreen(vm: FontsViewModel, padding: PaddingValues) {
    DisposableEffect(vm) { onDispose { vm.resetAboutTaps() } }
    FontsSettingsBody(padding) {
        CodesignSettingsGroup {
            CodesignPreferenceRow(
                title = "TokiFontsTest", position = codesignRowPosition(0, 2),
                summary = "版本 ${BuildConfig.VERSION_NAME} · versionCode ${BuildConfig.VERSION_CODE}",
                leadingIcon = settingsIcon("text_fields"),
                modifier = Modifier.testTag("about-version-card"),
                onClick = vm::tapAboutCard,
                showArrow = false,
            )
            CodesignPreferenceRow(
                title = if (vm.updateChecking) "正在检查" else "检查更新",
                position = codesignRowPosition(1, 2),
                leadingIcon = settingsIcon("download"),
                enabled = !vm.updateChecking,
                onClick = { vm.checkUpdate(manual = true) },
                showArrow = false,
            )
        }
    }
}

@Composable
fun SettingsGeneralScreen(vm: FontsViewModel, padding: PaddingValues) {
    FontsSettingsBody(padding) {
        CodesignSettingsGroup {
            CodesignPreferenceRow(
                title = "主题", position = codesignRowPosition(0, 3),
                leadingIcon = settingsIcon("palette"),
                trailing = { SettingsValueDropdown(listOf("跟随系统", "浅色", "深色"), vm.themeMode, vm::persistTheme) },
            )
            CodesignPreferenceRow(
                title = "动态取色", summary = if (supportsDynamicColor) "用壁纸颜色生成界面配色" else "当前系统不支持动态取色",
                position = codesignRowPosition(1, 3), leadingIcon = settingsIcon("palette"), enabled = supportsDynamicColor,
                trailing = { Switch(checked = vm.dynamicColor && supportsDynamicColor, onCheckedChange = vm::setDynamic, enabled = supportsDynamicColor) },
            )
            CodesignPreferenceRow(
                title = "减少动效", summary = "减少位移、缩放与页面动画，同时遵循系统动画设置",
                position = codesignRowPosition(2, 3), leadingIcon = settingsIcon("tune"),
                trailing = { Switch(checked = vm.reduceMotion, onCheckedChange = vm::persistReduceMotion) },
            )
        }
    }
}

@Composable
fun SettingsTestingScreen(vm: FontsViewModel, padding: PaddingValues) {
    FontsSettingsBody(padding) {
        CodesignSettingsGroup(title = "可视化") {
            CodesignPreferenceRow(
                title = "玻璃可视化", leadingIcon = settingsIcon("palette"),
                trailing = { SettingsValueDropdown(GlassVisualization.entries.map { "${it.percentage}%" },
                    vm.glassVisualization.ordinal, { vm.persistGlassVisualization(GlassVisualization.entries[it]) }) },
            )
        }
        SettingsNote("100% 为纯色，25%–75% 逐级降低遮罩强度与背景模糊。")
    }
}

@Composable
private fun SettingsValueDropdown(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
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


@Composable
fun SettingsStorageScreen(vm: FontsViewModel, padding: PaddingValues) {
    val catalog = vm.catalog
    var confirmClear by remember { mutableStateOf(false) }
    val downloaded = catalog?.families?.sumOf { family -> family.faces.count { vm.status(it.id) is FaceStatus.Ready } } ?: 0
    FontsSettingsBody(padding, vm.settingsStorageScrollState) {
        CodesignSettingsGroup {
            CodesignPreferenceRow("已下载字体", summary = "$downloaded 个 · ${vm.cacheBytes.toSizeLabel()}",
                position = codesignRowPosition(0, 5), leadingIcon = settingsIcon("download"))
            CodesignPreferenceRow("字体文件管理", position = codesignRowPosition(1, 5),
                leadingIcon = settingsIcon("folder_open"), enabled = downloaded > 0,
                onClick = { vm.settingsPage = "files" })
            CodesignPreferenceRow("设备字体文件", position = codesignRowPosition(2, 5),
                leadingIcon = settingsIcon("smartphone"), onClick = { vm.settingsPage = "devicefonts" })
            CodesignPreferenceRow("清除预览缓存", position = codesignRowPosition(3, 5),
                leadingIcon = settingsIcon("restart_alt"), onClick = { vm.clearPreviewCache() }, showArrow = false)
            CodesignPreferenceRow("清除下载", position = codesignRowPosition(4, 5),
                leadingIcon = settingsIcon("restart_alt"), enabled = downloaded > 0 || vm.cacheBytes > 0,
                onClick = { confirmClear = true }, showArrow = false)
        }
        SettingsNote("正式下载保存在 Download/TokiFontsTest。默认预览可离线查看，自定义预览的字体只保存在应用缓存。")
        BulkDownloadEntry(vm)
        vm.bulk?.let { bulk -> BulkProgressCard(bulk, onCancel = vm::cancelBulkDownload) }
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
