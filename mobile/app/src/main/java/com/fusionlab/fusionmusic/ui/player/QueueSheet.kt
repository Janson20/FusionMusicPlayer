package com.fusionlab.fusionmusic.ui.player

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.core.model.PlayMode
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(container: AppContainer, onDismiss: () -> Unit) {
    val snapshot by container.playbackRepository.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var dragUid by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var confirmClear by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    // 多选整理队列：只在模式里改变点击语义，不抢原来的单击播放与长按拖动。
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val currentQueue by rememberUpdatedState(snapshot.queue)
    val queueCovers = remember(snapshot.queue) { snapshot.queue.map { it.cover } }
    PreloadCovers(urls = queueCovers, size = 48.dp)
    val allSelected = snapshot.queue.isNotEmpty() && selected.size == snapshot.queue.size

    LaunchedEffect(snapshot.queue) {
        val ids = snapshot.queue.map { it.uid }.toSet()
        selected = selected.intersect(ids)
        if (ids.isEmpty()) selectionMode = false
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空播放队列") },
            text = { Text("清空后会停止播放，当前歌曲与队列都会移除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        container.playbackRepository.clearQueue()
                        PlaybackController.stop(context)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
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
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "播放队列", style = MaterialTheme.typography.titleLarge)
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
                if (selectionMode) {
                    TextButton(onClick = {
                        selectionMode = false
                        selected = emptySet()
                    }) { Text("完成") }
                } else {
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            enabled = snapshot.queue.isNotEmpty()
                        ) {
                            Icon(FusionIcons.MoreVert, contentDescription = "队列操作")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("切换播放模式（" + snapshot.mode.label + "）") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (snapshot.mode) {
                                            PlayMode.SHUFFLE -> FusionIcons.Shuffle
                                            PlayMode.LOOP_SINGLE -> FusionIcons.RepeatOne
                                            else -> FusionIcons.Repeat
                                        },
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    container.playbackRepository.cycleMode()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("整理队列（多选）") },
                                leadingIcon = { Icon(FusionIcons.Checklist, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    selectionMode = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("清空队列", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        FusionIcons.ClearAll,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    confirmClear = true
                                }
                            )
                        }
                    }
                }
            }

            if (snapshot.queue.isEmpty()) {
                FusionEmptyState(
                    title = "播放队列是空的",
                    message = "从歌曲菜单选择「下一首播放」或「添加到队列」即可开始。",
                    icon = FusionIcons.QueueMusic
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp)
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
                                    showActions = !selectionMode,
                                    openPlayerOnClick = false,
                                    onPlay = {
                                        if (selectionMode) {
                                            selected = if (isSelected) selected - track.uid else selected + track.uid
                                        } else {
                                            container.playbackRepository.playIndex(index)
                                            PlaybackController.playIndex(context, index)
                                        }
                                    },
                                    onFavorite = { container.library.toggleFavorite(track) },
                                    onPlayNext = { container.playbackRepository.insertNext(track) },
                                    onAddToQueue = { container.playbackRepository.appendToQueue(track) },
                                    onDownload = { container.downloadRepository.requestDownload(track) },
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
                if (selectionMode) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(onClick = {
                                selected = if (allSelected) emptySet() else snapshot.queue.map { it.uid }.toSet()
                            }) { Text(if (allSelected) "取消全选" else "全选") }
                            Spacer(modifier = Modifier.weight(1f))
                            FilledTonalButton(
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
                                    val nextQueue = container.playbackRepository.queue
                                    if (nextQueue.isEmpty) selectionMode = false
                                    if (wasCurrent) {
                                        val next = nextQueue.index
                                        if (next >= 0) PlaybackController.playIndex(context, next) else PlaybackController.stop(context)
                                    }
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) { Text("移除") }
                        }
                    }
                }
            }
        }
    }
}
