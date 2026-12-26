package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot

/*!
    歌词工具条只保留来源与一个「歌词选项」入口。
    换歌词、时间轴校准与恢复自动都放进同一个底部弹层，窄屏不会被多颗按钮挤爆。
*/
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = snapshot.lyricSourceLabel.ifBlank { "歌词" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (snapshot.lyricOffsetMs != 0) {
            Text(
                text = formatOffset(snapshot.lyricOffsetMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        TextButton(onClick = { sheetOpen = true }) { Text("歌词选项") }
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)
            ) {
                Text(
                    text = "歌词选项",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "当前来源：" + snapshot.lyricSourceLabel.ifBlank { "暂无歌词" },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (snapshot.lyricOffsetMs == 0) "时间轴：未偏移" else "时间轴：" + formatOffset(snapshot.lyricOffsetMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { PlaybackController.nudgeLyricOffset(context, -100) }) {
                        Text("提前 0.1 秒")
                    }
                    TextButton(onClick = { PlaybackController.nudgeLyricOffset(context, 100) }) {
                        Text("延后 0.1 秒")
                    }
                    if (snapshot.lyricOverridden) {
                        TextButton(onClick = { PlaybackController.clearLyricOverride(context) }) {
                            Text("恢复自动")
                        }
                    }
                }
                Button(
                    onClick = { PlaybackController.searchLyrics(context) },
                    enabled = !snapshot.lyricSearching,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    if (snapshot.lyricSearching) {
                        CircularWavyProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            stroke = Stroke(width = with(LocalDensity.current) { 2.dp.toPx() })
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (snapshot.lyricSearching) "正在搜索其它音源…" else "搜索其它音源的歌词")
                }
                when {
                    snapshot.lyricCandidates.isNotEmpty() -> {
                        Text(
                            text = "选择一份歌词",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp)
                        )
                        Text(
                            text = "按「歌名 + 歌手 + 时长」搜索；选中后会记住这份，下次直接用它。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 330.dp).padding(top = 6.dp)
                        ) {
                            itemsIndexed(snapshot.lyricCandidates) { index, candidate ->
                                ListItem(
                                    onClick = {
                                        PlaybackController.useLyricCandidate(context, index)
                                        sheetOpen = false
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    supportingContent = {
                                        Text(
                                            text = candidate.preview.firstOrNull() ?: "（没有可预览的歌词行）",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                    content = {
                                        Text(
                                            text = candidate.sourceName + " · " + candidate.name +
                                                (if (candidate.singer.isNotBlank()) " - " + candidate.singer else ""),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                    !snapshot.lyricSearching -> {
                        Text(
                            text = "还没有候选歌词。点上方按钮后会搜索其它音源。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatOffset(offsetMs: Int): String {
    val sign = if (offsetMs > 0) "+" else ""
    return sign + String.format(java.util.Locale.US, "%.1fs", offsetMs / 1000.0)
}
