package com.ichiyotsu.tokifonts

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** TokiMusic 0.2.2 AboutInfoCard: 28dp outline, 24dp inset, 12dp content gap. */
@Composable
private fun AboutInfoCard(onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val click = if (onClick != null) Modifier.clip(TokiCardShape).clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier.fillMaxWidth().then(click),
        shape = TokiCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun SettingsAboutScreen(vm: FontsViewModel, padding: PaddingValues, active: Boolean = true) {
    val taps = remember(active) { HiddenTestUnlock() }
    val onTap: (() -> Unit)? = if (vm.hiddenTestMenuUnlocked || !active) null else ({
        if (taps.tap(SystemClock.elapsedRealtime())) vm.unlockTesting()
    })
    val context = LocalContext.current
    val reduced = LocalReduceMotion.current
    var showNotice by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).imePadding().padding(padding.asPagePadding(horizontal = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AboutInfoCard(onClick = onTap, modifier = Modifier.testTag("about-identity")) {
            // Launcher remains TokiFontsTest; in-app brand follows TokiMusic's common identity.
            Text("TokiFonts", style = MaterialTheme.typography.headlineMedium)
            Text("版本 ${BuildConfig.VERSION_NAME} · Codesign Beta", style = MaterialTheme.typography.bodyLarge)
            Text("versionCode ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AboutInfoCard(modifier = Modifier.testTag("about-update")) {
            Text("更新", style = MaterialTheme.typography.titleLarge)
            Button(
                enabled = !vm.updateChecking && vm.manualUpdateResult !is UpdateCheckResult.UpdateAvailable,
                onClick = { vm.checkUpdate(manual = true) },
            ) { Text("检查更新") }
            AnimatedVisibility(
                visible = vm.manualUpdateExpanded,
                enter = if (reduced) EnterTransition.None else fadeIn(),
                exit = if (reduced) ExitTransition.None else fadeOut(),
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.updateChecking) LinearProgressIndicator(Modifier.fillMaxWidth())
                    when (val state = vm.manualUpdateResult) {
                        is UpdateCheckResult.UpdateAvailable -> UpdatePrompt(state.release, BuildConfig.VERSION_NAME, embedded = true, onDismiss = vm::dismissManualUpdate)
                        UpdateCheckResult.UpToDate -> Text("已是最新版本")
                        UpdateCheckResult.Failed -> Text("检查更新失败，请稍后重试", color = MaterialTheme.colorScheme.error)
                        null -> Unit
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsEntryRow("项目主页", SettingsSegment.First, icon = "language") {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ichiyotsu/TokiFonts"))) }
                    .onFailure { vm.flash("无法打开项目主页") }
            }
            SettingsEntryRow("第三方许可", SettingsSegment.Last, icon = "description") { showNotice = true }
        }
    }
    if (showNotice) {
        var licenseFile by remember { mutableStateOf("NOTICE.txt") }
        val licenseText = remember(licenseFile) {
            runCatching { context.assets.open("licenses/$licenseFile").bufferedReader().use { it.readText() } }
                .getOrElse { "暂时无法读取该本地许可。" }
        }
        AlertDialog(
            onDismissRequest = { showNotice = false },
            title = { Text("第三方许可") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { licenseFile = "NOTICE.txt" }) { Text("声明") }
                        TextButton(onClick = { licenseFile = "OFL-1.1.txt" }) { Text("OFL") }
                        TextButton(onClick = { licenseFile = "APACHE-2.0.txt" }) { Text("Apache") }
                    }
                    SelectionContainer {
                        Text(licenseText, Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNotice = false }) { Text("关闭") } },
        )
    }
}

/** Font-app general settings preserve the former automatic update default. */
@Composable
fun SettingsGeneralScreen(vm: FontsViewModel, padding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding(horizontal = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSwitchRow("启动时检查更新", vm.checkUpdatesOnStart, vm::persistCheckUpdatesOnStart, SettingsSegment.Single)
        DesignHint("每次打开软件时检查一次新版本；关闭后仍可在关于页手动检查。")
    }
}

@Composable
fun SettingsDesignScreen(vm: FontsViewModel, padding: PaddingValues) {
    var picker by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding(horizontal = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DesignHeading("外观")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsChoiceDropdown(
                "外观模式", listOf("跟随系统", "浅色", "深色"), vm.themeMode,
                position = SettingsSegment.First, tag = "appearance-mode", onSelect = vm::persistTheme,
            )
            Card(
                onClick = { picker = true },
                enabled = !vm.dynamicColor,
                modifier = Modifier.fillMaxWidth(),
                shape = settingsSegmentShape(SettingsSegment.Last),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("强调色", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                        color = if (vm.dynamicColor) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    DesignSwatch(MaterialTheme.colorScheme.primary, Modifier.size(34.dp))
                }
            }
        }
        DesignHeading("动效")
        SettingsSwitchRow("减少动效", vm.reduceMotion, vm::persistReduceMotion, SettingsSegment.Single)
        DesignHint("减少位移、缩放与页面动画，同时遵循系统动画设置。")
    }
    if (picker && !vm.dynamicColor) {
        DesignAccentPicker(vm.designAccentArgb, onDismiss = { picker = false }) {
            vm.persistDesignAccent(it)
            picker = false
        }
    }
}

@Composable
fun SettingsTestingScreen(vm: FontsViewModel, padding: PaddingValues) {
    if (!vm.hiddenTestMenuUnlocked) return
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding(horizontal = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsChoiceDropdown(
            "可视化",
            GlassVisualization.entries.map { "${it.percentage}%" },
            vm.glassVisualization.ordinal,
            position = SettingsSegment.Single,
            tag = "glass-visualization",
            onSelect = { vm.persistGlassVisualization(GlassVisualization.entries[it]) },
        )
        DesignHint("调整悬浮标题、底栏与小标题的玻璃感。100% 为纯色，25%–75% 依次降低遮罩和背景模糊。")
        SettingsSwitchRow("动态取色", vm.dynamicColor && supportsDynamicColor, vm::setDynamic, SettingsSegment.Single, enabled = supportsDynamicColor)
        DesignHint(if (supportsDynamicColor) "用壁纸颜色生成界面强调色，页面底色与中性表面保持不变。" else "当前系统不支持动态取色。")
    }
}

@Composable
private fun DesignHeading(text: String) {
    Text(text, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun DesignHint(text: String) {
    Text(text, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** TokiMusic's full-row trigger: title left, current value + down arrow right. */
@Composable
private fun SettingsChoiceDropdown(
    title: String, options: List<String>, selected: Int, position: SettingsSegment, tag: String, onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = selected.coerceIn(options.indices)
    Card(
        onClick = { expanded = true },
        modifier = Modifier.fillMaxWidth().testTag(tag),
        shape = settingsSegmentShape(position),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Box {
                Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(options[current], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Symbol("arrow_drop_down", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TokiDropdownMenu(expanded, { expanded = false }, modifier = Modifier.width(150.dp)) {
                    // Current option remains the footer; selected options have no additional caret.
                    (options.indices.filterNot { it == current } + current).forEach { index ->
                        TokiSelectableMenuItem(index == current, options[index]) {
                            expanded = false
                            if (index != current) onSelect(index)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignSwatch(color: Color, modifier: Modifier) {
    Box(modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(4.dp).background(color, CircleShape))
}

private val DesignAccentPresets = listOf(0xFFFF3B50, 0xFFFF8EBA, 0xFF8C66DA, 0xFF3C82D4, 0xFF369D8A, 0xFFCE8036).map(Long::toInt)

internal fun designAccentHex(argb: Int): String = "#" + (argb and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()
internal fun parseDesignAccentHex(text: String): Int? {
    val value = text.trim().removePrefix("#")
    if (value.length != 6 || value.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
    return value.toInt(16) or 0xFF000000.toInt()
}

@Composable
private fun DesignAccentPicker(current: Int?, onDismiss: () -> Unit, onSelect: (Int?) -> Unit) {
    var hex by remember(current) { mutableStateOf(designAccentHex(current ?: 0xFF8C66DA.toInt())) }
    val candidate = parseDesignAccentHex(hex)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("强调色") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DesignAccentPresets.chunked(3).forEach { colors ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        colors.forEach { argb ->
                            val label = designAccentHex(argb)
                            DesignSwatch(Color(argb), Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label }.clickable { hex = label })
                        }
                    }
                }
                OutlinedTextField(
                    value = hex, onValueChange = { hex = it.take(12) }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text("十六进制颜色") },
                    trailingIcon = { candidate?.let { DesignSwatch(Color(it), Modifier.size(28.dp)) } },
                )
                TextButton(onClick = { onSelect(null) }) { Text("恢复默认") }
            }
        },
        confirmButton = { TextButton(enabled = candidate != null, onClick = { candidate?.let(onSelect) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
