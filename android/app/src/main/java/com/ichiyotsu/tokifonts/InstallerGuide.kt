package com.ichiyotsu.tokifonts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext

internal data class GuideStep(val title: String, val trail: String, val detail: String)
internal data class InstallerGuide(
    val heading: String,
    val steps: List<GuideStep>,
    val sourceLabel: String,
    val sourceUrl: String,
)

internal fun installerGuide(id: String): InstallerGuide? = when (id) {
    "shizuku" -> InstallerGuide(
        "Shizuku：正常启动与权限检查",
        listOf(
            GuideStep("确认来源", "官方渠道  ›  Shizuku", "使用 Rikka 官方链接下载。Shizuku 本身不是字体安装器。"),
            GuideStep("查看启动方式", "Shizuku  ›  启动方式", "官方手册区分 Android 11 及以上的无线调试与电脑启动方式。只在你自己的设备及可信网络上使用开发者调试功能。"),
            GuideStep("检查权限", "Shizuku  ›  运行状态  ›  已授权应用", "可在主界面确认运行状态，并检查或撤销应用授权。不认识的应用不要授权。"),
        ),
        "Shizuku 官方手册",
        "https://shizuku.rikka.app/guide/setup/",
    )
    "samfonts" -> InstallerGuide(
        "SamFonts：来源与兼容性",
        listOf(
            GuideStep("了解用途", "SamFonts  ›  三星 One UI", "第三方字体工具，不是三星系统功能。系统支持范围随设备与版本变化。这里不提供修改系统限制的操作。"),
            GuideStep("用系统设置查看可用字体", "设置  ›  显示  ›  字体大小和样式  ›  字体样式", "可直接选择系统支持的字体；如果有「下载字体」，可以通过 Galaxy Store 添加字体。此路径无需 SamFonts。"),
        ),
        "三星官方字体设置指南",
        "https://www.samsung.com/uk/support/mobile-devices/how-to-adjust-the-font-size-and-style-on-your-galaxy-phone/",
    )
    "zfont" -> InstallerGuide(
        "zFont 3：选择与预览字体",
        listOf(
            GuideStep("准备字体", "TokiFonts  ›  保存字体  ›  TTF / OTF", "保存使用许可允许的字体文件。zFont 官方说明支持导入这两种格式。"),
            GuideStep("先看预览", "zFont 3  ›  导入或选择字体  ›  预览", "先确认字形、数字和标点显示是否符合预期。图示只到预览，不是设备安装或修改系统的流程。"),
        ),
        "zFont 官方说明",
        "https://zfont.github.io/",
    )
    else -> null
}

@Composable
internal fun InstallerGuideContent(guide: InstallerGuide, onOpenSource: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(guide.heading, style = MaterialTheme.typography.titleLarge)
        Text("流程示意 · 非实机截图", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        guide.steps.forEachIndexed { index, step ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainer,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = colors.primaryContainer) {
                            Text("${index + 1}", Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
                        }
                        Text(step.title, style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = colors.surface) {
                        Text(step.trail, Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    }
                    Text(step.detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        OutlinedButton(onClick = { onOpenSource(guide.sourceUrl) }) { Text(guide.sourceLabel) }
    }
}

/** Same color, corners and type scale as TokiMusic’s title badge. */
@Composable
internal fun InstallerGuideBetaBadge() {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(6.dp), color = colors.surfaceContainerHigh) {
        Text("beta", Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
}

internal fun installerGuideBack(page: String): String =
    page.removePrefix("guide:").takeIf { page.startsWith("guide:") && installerGuide(it) != null }
        ?.let { "releases:$it" } ?: "fonts"

@Composable
internal fun InstallerGuidePage(vm: FontsViewModel, id: String, padding: PaddingValues) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().contentEdgeFade().verticalScroll(rememberScrollState()).padding(padding.asPagePadding()),
    ) {
        val guide = installerGuide(id)
        if (guide == null) {
            Text("这个工具没有图文教程", style = MaterialTheme.typography.titleLarge)
        } else {
            InstallerGuideContent(guide) { url ->
                if (!openLink(context, url)) vm.flash("没有可以打开链接的应用")
            }
        }
    }
}
