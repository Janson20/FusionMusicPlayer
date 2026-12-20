package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot

/*!
    歌词工具条：来源 / 换一份 / 时间轴校准。

    桌面端把这几颗做在歌词卡片右上角；手机屏窄，单独占一行更稳（放进标签栏会
    把「歌词 / 百科」两个标签挤掉）。自动兜底挑的歌词未必对，这里给用户三条路：
    换一份、整体前后挪 0.1 秒、恢复自动。
*/
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricToolsBar(snapshot: PlaybackSnapshot) {
    val context = LocalContext.current
    var sheetOpen by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (snapshot.lyricSourceLabel.isNotBlank()) {
            Text(
                text = snapshot.lyricSourceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        if (snapshot.lyricOffsetMs != 0) {
            Text(
                text = formatOffset(snapshot.lyricOffsetMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        TextButton(onClick = {
            PlaybackController.searchLyrics(context)
            sheetOpen = true
        }) { Text("换歌词") }
        TextButton(onClick = { PlaybackController.nudgeLyricOffset(context, -100) }) {
            Text("-0.1s")
        }
        TextButton(onClick = { PlaybackController.nudgeLyricOffset(context, 100) }) {
            Text("+0.1s")
        }
        if (snapshot.lyricOverridden) {
            TextButton(onClick = {
                PlaybackController.clearLyricOverride(context)
            }) { Text("恢复") }
        }
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("换一份歌词", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "按「歌名 + 歌手 + 时长」在其它音源搜索；选中后会记住这份，下次直接用它。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                when {
                    snapshot.lyricSearching -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularWavyProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                stroke = Stroke(width = with(LocalDensity.current) { 2.dp.toPx() })
                            )
                            Text(
                                text = "正在搜索其它音源…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                    snapshot.lyricCandidates.isEmpty() -> Text(
                        text = "没有找到其它音源的歌词。可以先用 -0.1s / +0.1s 校准时间轴。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                    else -> LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        itemsIndexed(snapshot.lyricCandidates) { index, candidate ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        PlaybackController.useLyricCandidate(context, index)
                                        sheetOpen = false
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = candidate.sourceName + " · " + candidate.name +
                                        (if (candidate.singer.isNotBlank()) " - " + candidate.singer else ""),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = candidate.preview.firstOrNull() ?: "（没有可预览的歌词行）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.padding(bottom = 24.dp))
            }
        }
    }
}

private fun formatOffset(offsetMs: Int): String {
    val sign = if (offsetMs > 0) "+" else ""
    return sign + String.format(java.util.Locale.US, "%.1fs", offsetMs / 1000.0)
}
