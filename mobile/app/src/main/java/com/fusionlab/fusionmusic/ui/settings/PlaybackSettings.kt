package com.fusionlab.fusionmusic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.QualityLevel
import com.fusionlab.fusionmusic.core.model.qualityLabel
import com.fusionlab.fusionmusic.playback.PlaybackController

@Composable
fun PlaybackSettings(container: AppContainer) {
    val config = container.config
    val context = LocalContext.current
    val qualityLabels = listOf("自动") + QualityLevel.ALL.map { qualityLabel(it) }
    val qualityValue = config.getString("playback.quality", "320k")
    val qualitySelected = if (qualityValue == QualityLevel.AUTO) {
        "自动"
    } else {
        qualityLabel(qualityValue)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSubheader("音质与音量")
        SettingsChoiceRow(
            label = "音质上限",
            options = qualityLabels,
            selected = qualitySelected,
            onSelected = { label ->
                val value = if (label == "自动") {
                    QualityLevel.AUTO
                } else {
                    QualityLevel.ALL.firstOrNull { qualityLabel(it) == label } ?: QualityLevel.MEDIUM
                }
                config.setString("playback.quality", value)
            }
        )
        SettingsInfo("实际音质以音源返回的可用档位为准，不可用时会自动降级。")
        SettingsSliderRow(
            label = "音量",
            valueText = config.getInt("playback.volume", 65).toString() + "%",
            value = config.getInt("playback.volume", 65).toFloat(),
            valueRange = 0f..100f,
            onValueChange = {
                val value = it.toInt().coerceIn(0, 100)
                config.setInt("playback.volume", value)
                PlaybackController.setVolume(context, value)
            }
        )

        SettingsSubheader("播放行为")
        SettingsSwitchRow(
            title = "跨音源兜底",
            subtitle = "当前音源不可用时自动换源",
            checked = config.getBoolean("sources.fallback", true),
            onCheckedChange = { config.setBoolean("sources.fallback", it) }
        )
        SettingsSwitchRow(
            title = "优先原唱",
            subtitle = "搜索与兜底时优先原唱版本",
            checked = config.getBoolean("sources.prefer_original", true),
            onCheckedChange = { config.setBoolean("sources.prefer_original", it) }
        )
        SettingsSwitchRow(
            title = "启动时恢复上次播放",
            subtitle = "恢复队列与进度，但不自动出声",
            checked = config.getBoolean("playback.restore_session", true),
            onCheckedChange = { config.setBoolean("playback.restore_session", it) }
        )
        SettingsSwitchRow(
            title = "自动播放下一首",
            subtitle = "顺序模式播到末尾时停止",
            checked = config.getBoolean("playback.auto_play_next", true),
            onCheckedChange = { config.setBoolean("playback.auto_play_next", it) }
        )
        SettingsSwitchRow(
            title = "记住播放进度",
            subtitle = "重启后从上一次的进度继续",
            checked = config.getBoolean("playback.remember_progress", true),
            onCheckedChange = { config.setBoolean("playback.remember_progress", it) }
        )

        SettingsSubheader("手势与过渡")
        val seekLabels = listOf("3 秒", "5 秒", "10 秒", "15 秒")
        val seekSelected = when (config.getInt("playback.seek_step_ms", 5000)) {
            3000 -> "3 秒"
            10000 -> "10 秒"
            15000 -> "15 秒"
            else -> "5 秒"
        }
        SettingsChoiceRow(
            label = "快进 / 快退步长",
            options = seekLabels,
            selected = seekSelected,
            onSelected = { label ->
                val ms = when (label) {
                    "3 秒" -> 3000
                    "10 秒" -> 10000
                    "15 秒" -> 15000
                    else -> 5000
                }
                config.setInt("playback.seek_step_ms", ms)
            }
        )
        val fadeLabels = listOf("关闭", "0.3 秒", "0.5 秒", "1 秒")
        val fadeSelected = when (config.getInt("playback.fade_in_ms", 0)) {
            300 -> "0.3 秒"
            500 -> "0.5 秒"
            1000 -> "1 秒"
            else -> "关闭"
        }
        SettingsChoiceRow(
            label = "切歌淡入",
            options = fadeLabels,
            selected = fadeSelected,
            onSelected = { label ->
                val ms = when (label) {
                    "0.3 秒" -> 300
                    "0.5 秒" -> 500
                    "1 秒" -> 1000
                    else -> 0
                }
                config.setInt("playback.fade_in_ms", ms)
            }
        )
    }
}
