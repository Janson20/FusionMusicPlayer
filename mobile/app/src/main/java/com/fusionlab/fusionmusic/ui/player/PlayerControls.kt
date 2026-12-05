package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.core.model.PlayMode
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.playback.PlaybackRepository
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot

@Composable
internal fun PlayerTopBar(
    muted: Boolean,
    hasTrack: Boolean,
    onBack: () -> Unit,
    onQueue: () -> Unit,
    onMute: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
        }
        Text(
            text = "正在播放",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        if (hasTrack) {
            IconButton(onClick = onMute) {
                Icon(
                    imageVector = if (muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = if (muted) "取消静音" else "静音"
                )
            }
            IconButton(onClick = onQueue) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "播放队列")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerControls(
    snapshot: PlaybackSnapshot,
    favorite: Boolean,
    seekStepSeconds: Int,
    sliderValue: Float,
    onSliderChange: (Float) -> Unit,
    onSliderFinished: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCycleMode: () -> Unit,
    onFavorite: () -> Unit
) {
    val context = LocalContext.current
    var optionsOpen by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    val optionsActive = snapshot.sleepMode != PlaybackRepository.SLEEP_OFF ||
        kotlin.math.abs(snapshot.rate - 1.0f) > 0.01f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSeekBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.FastRewind, contentDescription = "后退 " + seekStepSeconds + " 秒")
            }
            Slider(
                value = sliderValue,
                onValueChange = onSliderChange,
                onValueChangeFinished = onSliderFinished,
                valueRange = 0f..(snapshot.durationMs.coerceAtLeast(1L).toFloat()),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onSeekForward, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.FastForward, contentDescription = "前进 " + seekStepSeconds + " 秒")
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            Text(
                text = formatMillis(sliderValue.toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatMillis(snapshot.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = onCycleMode, modifier = Modifier.size(52.dp)) {
                Icon(
                    imageVector = when (snapshot.mode) {
                        PlayMode.SHUFFLE -> Icons.Outlined.Shuffle
                        PlayMode.LOOP_SINGLE -> Icons.Outlined.RepeatOne
                        else -> Icons.Outlined.Repeat
                    },
                    contentDescription = snapshot.mode.label,
                    tint = if (snapshot.mode == PlayMode.ORDER) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                Icon(
                    Icons.Outlined.SkipPrevious,
                    contentDescription = "上一首",
                    modifier = Modifier.size(30.dp)
                )
            }
            FilledIconButton(
                onClick = onToggle,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = if (snapshot.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (snapshot.playing) "暂停" else "播放",
                    modifier = Modifier.size(36.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                Icon(
                    Icons.Outlined.SkipNext,
                    contentDescription = "下一首",
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = onFavorite, modifier = Modifier.size(52.dp)) {
                Icon(
                    imageVector = if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(onClick = { optionsOpen = true }, modifier = Modifier.size(52.dp)) {
                Icon(
                    Icons.Outlined.Tune,
                    contentDescription = "播放选项：倍速与睡眠定时",
                    tint = if (optionsActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        if (optionsOpen) {
            ModalBottomSheet(
                onDismissRequest = { optionsOpen = false },
                sheetState = sheetState
            ) {
                PlaybackOptions(
                    snapshot = snapshot,
                    onRate = { PlaybackController.setPlaybackRate(context, it) },
                    onSleepMinutes = { PlaybackController.startSleepTimer(context, it) },
                    onSleepAfterTrack = { PlaybackController.sleepAfterCurrent(context) },
                    onCancelSleep = { PlaybackController.cancelSleepTimer(context) }
                )
            }
        }
    }
}

/*!
    播放选项：倍速与睡眠定时。

    都是「偶尔调一次」的东西，塞进底部弹层而不是常驻一排按钮 —— 播放页的主体
    应该是封面、歌词与控制键。倍速与定时生效时，入口图标会染色，不用打开也知道
    现在不是 1.0x / 正在倒计时。
*/
@Composable
private fun PlaybackOptions(
    snapshot: PlaybackSnapshot,
    onRate: (Float) -> Unit,
    onSleepMinutes: (Int) -> Unit,
    onSleepAfterTrack: () -> Unit,
    onCancelSleep: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("播放选项", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "播放速度",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { value ->
                FilterChip(
                    selected = kotlin.math.abs(snapshot.rate - value) < 0.01f,
                    onClick = { onRate(value) },
                    label = { Text(formatRate(value)) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "睡眠定时",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = sleepSummary(snapshot),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(10, 20, 30, 45, 60, 90).forEach { minutes ->
                FilterChip(
                    selected = false,
                    onClick = { onSleepMinutes(minutes) },
                    label = { Text(minutes.toString() + " 分钟") }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = snapshot.sleepMode == PlaybackRepository.SLEEP_AFTER_TRACK,
                onClick = onSleepAfterTrack,
                label = { Text("播完当前曲目后暂停") }
            )
            TextButton(
                onClick = onCancelSleep,
                enabled = snapshot.sleepMode != PlaybackRepository.SLEEP_OFF,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text("取消定时")
            }
        }
        Text(
            text = "睡眠定时只暂停播放，不清空队列；到点前 5 秒会淡出。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )
    }
}

private fun formatRate(value: Float): String = when (value) {
    1.0f -> "1.0x"
    2.0f -> "2.0x"
    else -> value.toString().trimEnd('0').trimEnd('.') + "x"
}

private fun sleepSummary(snapshot: PlaybackSnapshot): String = when (snapshot.sleepMode) {
    PlaybackRepository.SLEEP_COUNTDOWN -> {
        val seconds = snapshot.sleepRemainingSec.coerceAtLeast(0)
        "剩余 " + (seconds / 60) + ":" + (seconds % 60).toString().padStart(2, '0')
    }
    PlaybackRepository.SLEEP_AFTER_TRACK -> "播完本曲后暂停"
    else -> "未开启"
}