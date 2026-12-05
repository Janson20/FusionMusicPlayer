package com.fusionlab.fusionmusic.ui.player

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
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
    // 多选整理队列：只在模式里改变点击语义，不抢原来的双击播放与长按拖动
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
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
                        text = if (selectionMode) {
                            "已选 " + selected.size + " 首 · 点歌曲切换勾选"
                        } else {
                            snapshot.queue.size.toString() + " 首 · 长按歌曲拖动排序"
                        },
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
                    onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selected = emptySet()
                    },
                    enabled = snapshot.queue.isNotEmpty()
                ) {
                    Icon(
                        Icons.Outlined.Checklist,
                        contentDescription = if (selectionMode) "退出多选" else "多选",
                        tint = if (selectionMode) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = { confirmClear = true },
                    enabled = snapshot.queue.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.ClearAll, contentDescription = "清空队列")
                }
            }

            if (selectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "已选 " + selected.size + " 首",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { selected = snapshot.queue.map { it.uid }.toSet() }) {
                        Text("全选")
                    }
                    TextButton(
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            var count = 0
                            snapshot.queue.filter { it.uid in selected }.forEach { track ->
                                if (!container.library.isFavorite(track)) {
                                    container.library.toggleFavorite(track)
                                    count += 1
                                }
                            }
                            Toast.makeText(
                                context,
                                if (count > 0) "已收藏 " + count + " 首" else "选中的歌曲都已经收藏过了",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) { Text("收藏") }
                    TextButton(
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            val wasCurrent = snapshot.current?.uid in selected
                            selected.forEach { uid -> container.playbackRepository.removeByUid(uid) }
                            selected = emptySet()
                            if (wasCurrent) {
                                val next = container.playbackRepository.queue.index
                                if (next >= 0) {
                                    PlaybackController.playIndex(context, next)
                                } else {
                                    PlaybackController.stop(context)
                                }
                            }
                        }
                    ) { Text("移除", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = {
                        selectionMode = false
                        selected = emptySet()
                    }) { Text("完成") }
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
                        val isSelected = track.uid in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selectionMode && isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        Color.Transparent
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectionMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) selected + track.uid else selected - track.uid
                                    },
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .offset {
                                        IntOffset(
                                            x = 0,
                                            y = if (dragUid == track.uid) dragOffset.roundToInt() else 0
                                        )
                                    }
                                    .pointerInput(track.uid, selectionMode) {
                                        // 多选模式下长按拖动要和勾选共存：只在该模式外启用拖动
                                        if (!selectionMode) {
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
                                        }
                                    }
                            ) {
                                TrackRow(
                                    track = track,
                                    active = index == snapshot.queueIndex,
                                    showAlbum = false,
                                    showSource = false,
                                    openPlayerOnClick = false,
                                    onPlay = {
                                        if (selectionMode) {
                                            selected = if (isSelected) {
                                                selected - track.uid
                                            } else {
                                                selected + track.uid
                                            }
                                        } else {
                                            container.playbackRepository.playIndex(index)
                                            PlaybackController.playIndex(context, index)
                                        }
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
}
