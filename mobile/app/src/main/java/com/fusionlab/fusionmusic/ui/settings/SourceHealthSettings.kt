package com.fusionlab.fusionmusic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.SourceRegistryMeta
import com.fusionlab.fusionmusic.data.source.SourceHealthStats

/**
 * 设置 → 音源 → 音源体检。
 *
 * 数字来自 SourceHealth（搜索 / 取地址两个网络入口的真实记账），不是估算；
 * 「近期不可用」只影响跨源兜底的尝试顺序，不会阻止用户手动选这个源。
 */
@Composable
fun SourceHealthSettings(container: AppContainer, revision: Long) {
    val config = container.config
    var tick by remember { mutableStateOf(0) }
    val ids = remember { SourceRegistryMeta.SOURCE_META.map { it.id } }
    val rows = remember(revision, tick) {
        container.sourceHealth.snapshot(ids).ifEmpty { ids.map { container.sourceHealth.stats(it) } }
    }
    SettingsSubheader("音源体检")
    SettingsInfo(
        "按搜索与取播放地址的成功率统计；样本超过 8 次且成功率低于 50% 时标记「近期不可用」，跨源兜底时排到最后（只降级不剔除）。"
    )
    for (row in rows) {
        HealthRow(
            row = row,
            onReset = {
                container.sourceHealth.reset(row.source)
                tick++
            }
        )
    }
    ExtraSwitchRow(
        "按健康度自动降级",
        "关闭后跨源兜底完全按优先级顺序，不再参考近期成功率",
        config.getBoolean("sources.auto_demote", true)
    ) { config.setBoolean("sources.auto_demote", it) }
    SettingsActionRow {
        TextButton(onClick = {
            container.sourceHealth.reset()
            tick++
        }) { Text("全部重置") }
    }
}

@Composable
private fun HealthRow(row: SourceHealthStats, onReset: () -> Unit) {
    val name = SourceRegistryMeta.SOURCE_NAMES[row.source] ?: row.source
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "  " + row.statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (row.degraded) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            val detail = buildString {
                append("成功率 ").append(row.rateText)
                if (row.avgText.isNotBlank()) append(" · 平均 ").append(row.avgText)
                if (row.samples > 0) {
                    append(" · 样本 ").append(row.samples).append(" 次（成功 ").append(row.ok)
                        .append(" / 失败 ").append(row.fail).append("）")
                }
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onReset) { Text("重置") }
    }
}
