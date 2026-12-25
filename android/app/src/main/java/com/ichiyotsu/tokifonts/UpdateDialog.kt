package com.ichiyotsu.tokifonts

import android.widget.Toast
import java.io.File
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * 新版本提醒（照 TokiMusic 的 UpdateDialog/UpdatePrompt 重写）：底部弹窗，
 * 不自动下载——当前版本 → 新版本、更新说明全文（限高 280dp 可滚动，不截断）、
 * 安装包大小、「立即更新」/「稍后再说」。点「立即更新」后先确认「安装未知
 * 应用」权限（没有就跳系统设置页 + Toast，不下载），再流式下载：按钮区换成
 * 真实字节进度（占位高与按钮同为 56dp，弹窗不跳高），下完调起系统安装器，启动成功才关闭弹窗；失败可重试。下载状态由 UpdatePrompt 自己持有（与 TokiMusic 同构），ViewModel
 * 只负责检查与 offer 的有无。弹窗宽度按本 App 面板规则：内容居中限宽 640dp。
 */

/** 下载进度占比（纯函数，照 TokiMusic）：总字节未知（≤0）时返回 null，UI 显示不确定进度条；已知时钳制到 0..1。 */
fun downloadProgressFraction(downloadedBytes: Long, totalBytes: Long): Float? =
    if (totalBytes <= 0) null
    else (downloadedBytes.coerceAtLeast(0).toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

/** 下载进度文案（纯函数，照 TokiMusic）：已知总量时「NN% · 已下载 / 总量」，未知时只报已下载量。 */
fun downloadProgressText(downloadedBytes: Long, totalBytes: Long): String {
    val done = downloadedBytes.coerceAtLeast(0).toSizeLabel()
    val fraction = downloadProgressFraction(downloadedBytes, totalBytes)
        ?: return "已下载 $done"
    return "${(fraction * 100).toInt()}% · $done / ${totalBytes.toSizeLabel()}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatePrompt(release: LatestRelease, currentVersion: String, embedded: Boolean = false, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var downloadedApk by remember(release.version) { mutableStateOf<File?>(null) }
    fun launchInstaller(apk: File) {
        if (UpdateInstaller.installApk(context, apk)) {
            onDismiss()
        } else {
            errorMessage = "无法打开系统安装器，已保留安装包，请重试"
        }
    }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(-1L) }
    val content: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxWidth().widthIn(max = 640.dp)
                    .then(if (embedded) Modifier else Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)),
                verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm),
            ) {
                val testVersion = isTestVersion(release.version)
                Text(
                    if (testVersion) "发现测试版本 ${release.version}" else "发现新版本 ${release.version}",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    "当前版本 $currentVersion → ${if (testVersion) "测试版本" else "新版本"} ${release.version}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // 更新说明全文：限高 280dp，超出滚动看全（不截断）。
                Box(Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        release.notes.ifBlank { "这个版本没有附带说明。" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                release.apkSizeBytes?.let {
                    Text(
                        "安装包大小 ${it.toSizeLabel()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                errorMessage?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (downloading) {
                        Column(
                            Modifier.fillMaxWidth().height(56.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val fraction = downloadProgressFraction(downloadedBytes, totalBytes)
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            Text(
                                downloadProgressText(downloadedBytes, totalBytes),
                                Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                val apkUrl = release.apkUrl
                                if (apkUrl.isNullOrEmpty()) {
                                    errorMessage = "下载失败，请稍后重试"
                                    return@Button
                                }
                                if (!UpdateInstaller.canInstallPackages(context)) {
                                    UpdateInstaller.openUnknownSourcesSettings(context)
                                    Toast.makeText(context, "请允许安装未知应用，回来后点「立即更新」", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                downloadedApk?.takeIf { it.isFile && it.length() > 0L }?.let {
                                    errorMessage = null
                                    launchInstaller(it)
                                    return@Button
                                }
                                downloadedApk = null
                                downloading = true
                                errorMessage = null
                                downloadedBytes = 0L
                                totalBytes = -1L
                                scope.launch {
                                    val apk = UpdateInstaller.downloadApk(context, apkUrl, release.version, release.sha256) { done, total ->
                                        downloadedBytes = done
                                        totalBytes = total
                                    }
                                    downloading = false
                                    if (apk != null) {
                                        downloadedApk = apk
                                        launchInstaller(apk)
                                    } else {
                                        errorMessage = "下载失败，请稍后重试"
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) {
                            Text(if (downloadedApk != null) "安装更新" else "立即更新", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    TextButton(onClick = onDismiss, enabled = !downloading, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("稍后再说")
                    }
                }
            }
        }
    }
    if (embedded) {
        content()
    } else {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(onDismissRequest = { if (!downloading) onDismiss() }, sheetState = sheetState) { content() }
    }
}
