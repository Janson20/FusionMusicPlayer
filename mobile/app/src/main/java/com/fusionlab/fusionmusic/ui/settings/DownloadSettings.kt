package com.fusionlab.fusionmusic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.QualityLevel
import com.fusionlab.fusionmusic.core.model.qualityLabel

@Composable
fun DownloadSettings(container: AppContainer) {
    val config = container.config
    val currentTemplate = config.getString("download.filename_template", "{singer} - {name}")
    var templateText by remember { mutableStateOf(currentTemplate) }
    LaunchedEffect(currentTemplate) {
        if (templateText != currentTemplate) templateText = currentTemplate
    }
    val qualityLabels = QualityLevel.ALL.map { qualityLabel(it) }
    val qualitySelected = qualityLabel(config.getString("download.quality", "320k"))
    val duplicateLabels = listOf("重命名", "跳过", "覆盖")
    val duplicateSelected = when (config.getString("download.duplicate", "rename")) {
        "skip" -> "跳过"
        "overwrite" -> "覆盖"
        else -> "重命名"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSubheader("下载品质")
        SettingsChoiceRow(
            label = "下载音质",
            options = qualityLabels,
            selected = qualitySelected,
            onSelected = { label ->
                val value = QualityLevel.ALL.firstOrNull { qualityLabel(it) == label }
                if (value != null) config.setString("download.quality", value)
            }
        )
        SettingsSubheader("文件写入")
        OutlinedTextField(
            value = templateText,
            onValueChange = {
                templateText = it
                config.setString("download.filename_template", it)
            },
            label = { Text("文件名模板") },
            supportingText = { Text("{singer} / {name} / {album}") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )
        SettingsSwitchRow(
            title = "写入标签",
            subtitle = "标题、歌手、专辑与年份",
            checked = config.getBoolean("download.write_tags", true),
            onCheckedChange = { config.setBoolean("download.write_tags", it) }
        )
        SettingsSwitchRow(
            title = "内嵌封面",
            subtitle = "把封面写入音频标签",
            checked = config.getBoolean("download.embed_cover", true),
            onCheckedChange = { config.setBoolean("download.embed_cover", it) }
        )
        SettingsSwitchRow(
            title = "保存歌词",
            subtitle = "在同目录写入 .lrc",
            checked = config.getBoolean("download.save_lyric", true),
            onCheckedChange = { config.setBoolean("download.save_lyric", it) }
        )
        SettingsSwitchRow(
            title = "加入本地曲库",
            subtitle = "下载完成后加入本地音乐列表",
            checked = config.getBoolean("download.add_to_library", false),
            onCheckedChange = { config.setBoolean("download.add_to_library", it) }
        )

        SettingsSubheader("任务")
        SettingsChoiceRow(
            label = "同名文件",
            options = duplicateLabels,
            selected = duplicateSelected,
            onSelected = { label ->
                val value = when (label) {
                    "跳过" -> "skip"
                    "覆盖" -> "overwrite"
                    else -> "rename"
                }
                config.setString("download.duplicate", value)
            }
        )
        val concurrency = config.getInt("download.concurrency", 2)
        SettingsChoiceRow(
            label = "并发下载 " + concurrency + " 个",
            options = listOf("1", "2", "3", "4"),
            selected = concurrency.toString(),
            onSelected = { config.setInt("download.concurrency", it.toIntOrNull() ?: 2) }
        )
    }
}