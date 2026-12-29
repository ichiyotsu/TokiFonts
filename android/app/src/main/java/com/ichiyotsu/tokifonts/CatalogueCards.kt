package com.ichiyotsu.tokifonts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
internal fun CatalogueVersionCard(vm: FontsViewModel) {
    val state = vm.compatibilityCatalogue
    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("仓库机型数据库", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.refreshCompatibilityCatalogue() }, enabled = !state.refreshing) {
                    Text(if (state.refreshing) "更新中" else "刷新")
                }
            }
            val revision = state.snapshot
            Text(if (revision == null) "正在准备机型数据" else "${revision.published} · ${state.source} · ${revision.entries.size} 条",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.message.isNotBlank()) {
                Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("信息仅供查阅。上游清单、社区报告与未验证条目不等于本机可用，不会改变自动配置匹配。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun CatalogueRowCard(row: CatalogueRow, showTool: Boolean = false, onClick: (() -> Unit)? = null) {
    Surface(shape = TokiCardShape, color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Column(Modifier.padding(TokiSpacing.xl), verticalArrangement = Arrangement.spacedBy(TokiSpacing.sm)) {
            if (showTool) Text(InstallerTools.firstOrNull { it.id == row.tool }?.name ?: row.tool,
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(row.model, style = MaterialTheme.typography.titleMedium)
            Text(row.codes, style = MaterialTheme.typography.bodyMedium)
            Text("地区：${row.region} · 系统：${row.system}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("固件/记录：${row.firmware}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(row.statusLabel, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("来源：${row.source} · ${row.origin}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
