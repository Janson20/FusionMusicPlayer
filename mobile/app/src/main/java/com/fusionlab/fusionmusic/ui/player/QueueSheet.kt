package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.PlayMode
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    container: AppContainer,
    onDismiss: () -> Unit
) {
    val snapshot by container.playbackRepository.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dragUid by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var confirmClear by remember { mutableStateOf(false) }
    val currentQueue by rememberUpdatedState(snapshot.queue)
    val queueCovers = remember(snapshot.queue) { snapshot.queue.map { it.cover } }
    PreloadCovers(urls = queueCovers, size = 48.dp)

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空播放队列") },
            text = { Text("清空后会停止播放，当前歌曲与队列都会移除。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    container.playbackRepository.clearQueue()
                    PlaybackController.stop(context)
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "播放队列",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = snapshot.queue.size.toString() + " 首 · 长按歌曲拖动排序",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalIconButton(onClick = { container.playbackRepository.cycleMode() }) {
                    Icon(
                        imageVector = when (snapshot.mode) {
                            PlayMode.SHUFFLE -> Icons.Outlined.Shuffle
                            PlayMode.LOOP_SINGLE -> Icons.Outlined.RepeatOne
                            else -> Icons.Outlined.Repeat
                        },
                        contentDescription = snapshot.mode.label
                    )
                }
                IconButton(
                    onClick = { confirmClear = true },
                    enabled = snapshot.queue.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.ClearAll, contentDescription = "清空队列")
                }
            }

            if (snapshot.queue.isEmpty()) {
                FusionEmptyState(
                    title = "播放队列是空的",
                    message = "从歌曲菜单选择「下一首播放」或「添加到队列」即可开始。",
                    icon = Icons.AutoMirrored.Outlined.QueueMusic
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    itemsIndexed(snapshot.queue, key = { _, track -> track.uid }) { index, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset {
                                    IntOffset(
                                        x = 0,
                                        y = if (dragUid == track.uid) dragOffset.roundToInt() else 0
                                    )
                                }
                                .pointerInput(track.uid) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            dragUid = track.uid
                                            dragOffset = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount.y
                                            val queue = currentQueue
                                            val from = queue.indexOfFirst { it.uid == track.uid }
                                            if (from < 0) return@detectDragGesturesAfterLongPress
                                            val threshold = 68.dp.toPx()
                                            if (dragOffset > threshold && from < queue.lastIndex) {
                                                container.playbackRepository.moveQueueItem(from, from + 1)
                                                dragOffset -= threshold
                                            } else if (dragOffset < -threshold && from > 0) {
                                                container.playbackRepository.moveQueueItem(from, from - 1)
                                                dragOffset += threshold
                                            }
                                        },
                                        onDragEnd = {
                                            dragUid = null
                                            dragOffset = 0f
                                        },
                                        onDragCancel = {
                                            dragUid = null
                                            dragOffset = 0f
                                        }
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackRow(
                                track = track,
                                active = index == snapshot.queueIndex,
                                showAlbum = false,
                                showSource = false,
                                openPlayerOnClick = false,
                                onPlay = {
                                    container.playbackRepository.playIndex(index)
                                    PlaybackController.playIndex(context, index)
                                },
                                onFavorite = { container.library.toggleFavorite(track) },
                                onRemoveFromQueue = {
                                    val wasCurrent = index == snapshot.queueIndex
                                    container.playbackRepository.removeAt(index)
                                    if (wasCurrent) {
                                        val next = container.playbackRepository.queue.index
                                        if (next >= 0) PlaybackController.playIndex(context, next)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
