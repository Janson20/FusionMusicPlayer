package com.fusionlab.fusionmusic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fusionlab.fusionmusic.AppContainer

@Composable
fun LyricsSettings(container: AppContainer) {
    val config = container.config
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSwitchRow(
            title = "显示翻译",
            subtitle = "读取网易云 tlyric",
            checked = config.getBoolean("lyrics.show_translation", true),
            onCheckedChange = { config.setBoolean("lyrics.show_translation", it) }
        )
        SettingsSwitchRow(
            title = "显示罗马音",
            subtitle = "读取网易云 romalrc",
            checked = config.getBoolean("lyrics.show_romaji", false),
            onCheckedChange = { config.setBoolean("lyrics.show_romaji", it) }
        )
        SettingsSwitchRow(
            title = "逐字歌词",
            subtitle = "没有真逐字时使用伪动态",
            checked = config.getBoolean("lyrics.dynamic", true),
            onCheckedChange = { config.setBoolean("lyrics.dynamic", it) }
        )
        SettingsSliderRow(
            label = "歌词字号",
            valueText = config.getInt("lyrics.font_size", 17).toString() + "sp",
            value = config.getInt("lyrics.font_size", 17).toFloat(),
            valueRange = 12f..26f,
            onValueChange = { config.setInt("lyrics.font_size", it.toInt().coerceIn(12, 26)) }
        )
        val alignment = config.getString("lyrics.alignment", "center")
        SettingsChoiceRow(
            label = "歌词对齐",
            options = listOf("左", "中", "右"),
            selected = when (alignment) {
                "left" -> "左"
                "right" -> "右"
                else -> "中"
            },
            onSelected = { label ->
                config.setString(
                    "lyrics.alignment",
                    when (label) {
                        "左" -> "left"
                        "右" -> "right"
                        else -> "center"
                    }
                )
            }
        )
    }
}
