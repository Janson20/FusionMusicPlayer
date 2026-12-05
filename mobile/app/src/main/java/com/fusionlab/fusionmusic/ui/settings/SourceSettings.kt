package com.fusionlab.fusionmusic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.SourceRegistryMeta

@Composable
fun SourceSettings(container: AppContainer, revision: Long) {
    val config = container.config
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSubheader("音源开关")
        for (meta in SourceRegistryMeta.SOURCE_META) {
            val enabled = config.getStringList("sources.enabled").contains(meta.id)
            SettingsSwitchRow(
                title = meta.name,
                subtitle = if (meta.id == "bili") "默认只参与跨源兜底" else "参与搜索与播放",
                checked = enabled,
                onCheckedChange = { checked ->
                    val current = config.getStringList("sources.enabled").toMutableList()
                    if (checked && !current.contains(meta.id)) current.add(meta.id)
                    if (!checked) current.remove(meta.id)
                    if (current.isEmpty()) return@SettingsSwitchRow
                    config.setStringList("sources.enabled", current)
                }
            )
        }
        SettingsInfo("至少保留一个音源；关闭全部会导致搜索不可用。")
        SettingsSubheader("优先级")
        SourcePrioritySettings(container, revision)
        SourceHealthSettings(container, revision)
    }
}
