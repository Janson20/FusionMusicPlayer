package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.core.model.PlayMode
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.playback.PlaybackRepository
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

@Composable
internal fun PlayerTopBar(
    hasTrack: Boolean,
    onBack: () -> Unit,
    onQueue: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(FusionIcons.ArrowBack, contentDescription = "返回")
        }
        Text(
            text = "正在播放",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (hasTrack) {
            IconButton(onClick = onQueue) {
                Icon(FusionIcons.QueueMusic, contentDescription = "播放队列")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerControls(
    snapshot: PlaybackSnapshot,
    favorite: Boolean,
    muted: Boolean,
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
    onFavorite: () -> Unit,
    onMute: () -> Unit
) {
    val context = LocalContext.current
    var optionsOpen by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val optionsActive = snapshot.sleepMode != PlaybackRepository.SLEEP_OFF ||
        kotlin.math.abs(snapshot.rate - 1.0f) > 0.01f || muted
    val durationRange = 0f..(snapshot.durationMs.coerceAtLeast(1L).toFloat())
    val sliderState = remember(snapshot.durationMs) {
        SliderState(value = sliderValue, trackRange = durationRange)
    }
    sliderState.value = sliderValue

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        // 次要控制单独一行：模式、收藏、播放选项；主传输键仍只有中间一个实心 CTA。
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCycleMode, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = when (snapshot.mode) {
                        PlayMode.SHUFFLE -> FusionIcons.Shuffle
                        PlayMode.LOOP_SINGLE -> FusionIcons.RepeatOne
                        else -> FusionIcons.Repeat
                    },
                    contentDescription = "播放模式：" + snapshot.mode.label,
                    tint = if (snapshot.mode == PlayMode.ORDER) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconToggleButton(
                checked = favorite,
                onCheckedChange = { onFavorite() },
                shapes = IconButtonDefaults.toggleableShapes(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (favorite) FusionIcons.FavoriteFill else FusionIcons.Favorite,
                    contentDescription = if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { optionsOpen = true }, modifier = Modifier.size(48.dp)) {
                Icon(
                    FusionIcons.Tune,
                    contentDescription = "播放选项：倍速、静音与睡眠定时",
                    tint = if (optionsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSeekBack, modifier = Modifier.size(48.dp)) {
                Icon(FusionIcons.FastRewind, contentDescription = "后退 " + seekStepSeconds + " 秒")
            }
            Slider(
                state = sliderState,
                onValueChange = onSliderChange,
                onValueChangeFinished = onSliderFinished,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onSeekForward, modifier = Modifier.size(48.dp)) {
                Icon(FusionIcons.FastForward, contentDescription = "前进 " + seekStepSeconds + " 秒")
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            Text(
                text = formatMillis(sliderValue.toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatMillis(snapshot.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                Icon(
                    FusionIcons.SkipPrevious,
                    contentDescription = "上一首",
                    modifier = Modifier.size(30.dp)
                )
            }
            FilledIconButton(
                onClick = onToggle,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.padding(horizontal = 20.dp).size(72.dp)
            ) {
                Icon(
                    imageVector = if (snapshot.playing) FusionIcons.Pause else FusionIcons.PlayArrow,
                    contentDescription = if (snapshot.playing) "暂停" else "播放",
                    modifier = Modifier.size(36.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                Icon(
                    FusionIcons.SkipNext,
                    contentDescription = "下一首",
                    modifier = Modifier.size(30.dp)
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
                    muted = muted,
                    onRate = { PlaybackController.setPlaybackRate(context, it) },
                    onSleepMinutes = { PlaybackController.startSleepTimer(context, it) },
                    onSleepAfterTrack = { PlaybackController.sleepAfterCurrent(context) },
                    onCancelSleep = { PlaybackController.cancelSleepTimer(context) },
                    onMute = onMute
                )
            }
        }
    }
}

/*!
    播放选项：倍速、静音与睡眠定时。

    都是偶尔调一次的低频设置，放在同一个底部弹层；播放页主体只保留封面、歌词与传输控制。
    倍速、静音或定时生效时入口图标染色。
*/
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybackOptions(
    snapshot: PlaybackSnapshot,
    muted: Boolean,
    onRate: (Float) -> Unit,
    onSleepMinutes: (Int) -> Unit,
    onSleepAfterTrack: () -> Unit,
    onCancelSleep: () -> Unit,
    onMute: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("播放选项", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "播放速度",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
        ButtonGroup(
            overflowIndicator = { menuState ->
                FilledIconButton(
                    onClick = { if (menuState.isShowing) menuState.dismiss() else menuState.show() }
                ) {
                    Icon(FusionIcons.MoreVert, contentDescription = "更多倍速")
                }
            },
            // Material3 1.5.0 的 ButtonGroup 在溢出分支里要求 minWidth 为 0；
            // 先 wrapContentWidth 再测量，避免窄屏切换成溢出菜单时抛 maxWidth < minWidth。
            modifier = Modifier.wrapContentWidth(Alignment.Start).padding(top = 4.dp)
        ) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { value ->
                toggleableItem(
                    checked = kotlin.math.abs(snapshot.rate - value) < 0.01f,
                    label = formatRate(value),
                    onCheckedChange = { onRate(value) }
                )
            }
        }

        ListItem(
            onClick = onMute,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            supportingContent = { Text("只影响本机播放音量，不改变系统音量") },
            trailingContent = { Switch(checked = muted, onCheckedChange = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            content = { Text("静音") }
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(10, 20, 30, 45, 60, 90).forEach { minutes ->
                FilterChip(
                    selected = false,
                    onClick = { onSleepMinutes(minutes) },
                    label = { Text(minutes.toString() + " 分钟") }
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = snapshot.sleepMode == PlaybackRepository.SLEEP_AFTER_TRACK,
                onClick = onSleepAfterTrack,
                label = { Text("播完当前曲目后暂停") }
            )
            TextButton(
                onClick = onCancelSleep,
                enabled = snapshot.sleepMode != PlaybackRepository.SLEEP_OFF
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
