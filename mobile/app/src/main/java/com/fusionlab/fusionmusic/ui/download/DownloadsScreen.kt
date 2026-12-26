package com.fusionlab.fusionmusic.ui.download

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.model.qualityLabel
import com.fusionlab.fusionmusic.data.download.DownloadTask
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import java.io.File

private const val FILTER_ALL = 0
private const val FILTER_RUNNING = 1
private const val FILTER_DONE = 2
private const val FILTER_FAILED = 3
private const val FILTER_PAUSED = 4
private val DOWNLOAD_FILTERS = listOf(
    FILTER_ALL to "全部",
    FILTER_RUNNING to "进行中",
    FILTER_PAUSED to "已暂停",
    FILTER_DONE to "已完成",
    FILTER_FAILED to "失败"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(container: AppContainer, onBrowse: () -> Unit) {
    val repository = container.downloadRepository
    val tasks by repository.tasks.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(FILTER_ALL) }
    var filterOpen by remember { mutableStateOf(false) }
    var confirmClearFinished by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val filterLabel = DOWNLOAD_FILTERS.firstOrNull { it.first == filter }?.second ?: "全部"
    val filtered = when (filter) {
        FILTER_RUNNING -> tasks.filter { it.running }
        FILTER_DONE -> tasks.filter { it.status == DownloadTask.STATUS_DONE }
        FILTER_FAILED -> tasks.filter {
            it.status == DownloadTask.STATUS_FAILED || it.status == DownloadTask.STATUS_CANCELED
        }
        FILTER_PAUSED -> tasks.filter { it.paused }
        else -> tasks
    }
    val coverUrls = remember(tasks.map { it.id }) { tasks.map { it.track.cover } }
    PreloadCovers(urls = coverUrls, size = 48.dp)

    if (confirmClearFinished) {
        AlertDialog(
            onDismissRequest = { confirmClearFinished = false },
            title = { Text("清空已完成任务") },
            text = { Text("将移除已完成、失败和已取消的任务记录；已经下载到本地的音频文件不会删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.clearFinished()
                        confirmClearFinished = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("清空任务记录") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearFinished = false }) { Text("取消") }
            }
        )
    }

    if (filterOpen) {
        ModalBottomSheet(
            onDismissRequest = { filterOpen = false },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "筛选与批量操作",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Text(
                    text = "筛选",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp)
                )
                DOWNLOAD_FILTERS.forEach { (value, label) ->
                    ListItem(
                        onClick = {
                            filter = value
                            filterOpen = false
                        },
                        leadingContent = {
                            RadioButton(selected = filter == value, onClick = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        content = { Text(label) }
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    text = "批量操作",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, bottom = 4.dp)
                )
                ListItem(
                    onClick = {
                        repository.pauseAll()
                        filterOpen = false
                    },
                    enabled = tasks.any { it.running },
                    leadingContent = { Icon(FusionIcons.Pause, contentDescription = null) },
                    supportingContent = { Text("暂停所有进行中的下载") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    content = { Text("全部暂停") }
                )
                ListItem(
                    onClick = {
                        filterOpen = false
                        confirmClearFinished = true
                    },
                    enabled = tasks.any { it.status == DownloadTask.STATUS_DONE },
                    leadingContent = { Icon(FusionIcons.DeleteSweep, contentDescription = null) },
                    supportingContent = { Text("移除已结束的任务记录，不删除本地文件") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    content = { Text("清空已完成") }
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "下载",
            subtitle = "离线缓存与任务状态",
            actions = {
                IconButton(onClick = { filterOpen = true }) {
                    Icon(FusionIcons.Tune, contentDescription = "筛选与管理")
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (filter != FILTER_ALL) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InputChip(
                            selected = true,
                            onClick = { filter = FILTER_ALL },
                            label = { Text("状态：" + filterLabel) },
                            trailingIcon = {
                                Icon(FusionIcons.Close, contentDescription = "清除筛选", modifier = Modifier.padding(end = 4.dp))
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (tasks.isEmpty()) {
                                FusionEmptyState(
                                    title = "还没有下载任务",
                                    message = "在歌曲菜单里选择「下载」，任务会出现在这里。",
                                    icon = FusionIcons.Download,
                                    action = {
                                        FilledTonalButton(onClick = onBrowse) {
                                            Icon(FusionIcons.Search, contentDescription = null)
                                            Text("去搜索歌曲", modifier = Modifier.padding(start = 8.dp))
                                        }
                                    }
                                )
                            } else {
                                FusionEmptyState(
                                    title = "这个分组是空的",
                                    message = "当前筛选下没有任务，清除筛选可查看全部下载。",
                                    icon = FusionIcons.Download,
                                    action = {
                                        FilledTonalButton(onClick = { filter = FILTER_ALL }) {
                                            Text("清除筛选")
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id }) { task ->
                                DownloadCard(
                                    task = task,
                                    onCancel = { repository.cancel(task.id) },
                                    onPause = { repository.pause(task.id) },
                                    onResume = { repository.resume(task.id) },
                                    onRetry = { repository.retry(task.id) },
                                    onRemove = { repository.remove(task.id) },
                                    onOpen = { openDownloaded(container, task.targetPath) },
                                    onPlay = { playDownloaded(container, task) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadCard(
    task: DownloadTask,
    onCancel: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("取消下载？") },
            text = { Text("任务会标记为已取消，之后可以在卡片上点「重试」。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCancel = false
                        onCancel()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("取消下载") }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("继续下载") } }
        )
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("移除任务？") },
            text = { Text("任务记录会从列表移除，暂停任务的临时文件也会清理；已经下载的音频文件不会删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemove = false
                        onRemove()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("移除任务") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("取消") } }
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FusionCover(
                    url = task.track.cover,
                    size = 48.dp,
                    shape = MaterialTheme.shapes.small,
                    contentDescription = null
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = task.track.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = task.track.singer + " · " + statusText(task),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (task.status == DownloadTask.STATUS_FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                when {
                    task.running -> TextButton(onClick = onPause) {
                        Icon(FusionIcons.Pause, contentDescription = null)
                        Text("暂停", modifier = Modifier.padding(start = 4.dp))
                    }
                    task.paused -> FilledTonalButton(onClick = onResume) {
                        Icon(FusionIcons.PlayArrow, contentDescription = null)
                        Text("继续", modifier = Modifier.padding(start = 4.dp))
                    }
                    task.status == DownloadTask.STATUS_DONE -> FilledTonalButton(onClick = onPlay) {
                        Icon(FusionIcons.PlayArrow, contentDescription = null)
                        Text("播放", modifier = Modifier.padding(start = 4.dp))
                    }
                    else -> TextButton(onClick = onRetry) {
                        Icon(FusionIcons.Refresh, contentDescription = null)
                        Text("重试", modifier = Modifier.padding(start = 4.dp))
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(FusionIcons.MoreVert, contentDescription = "更多操作")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (task.running) {
                            DropdownMenuItem(
                                text = { Text("取消下载") },
                                leadingIcon = { Icon(FusionIcons.Delete, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    confirmCancel = true
                                }
                            )
                        }
                        if (task.paused) {
                            DropdownMenuItem(
                                text = { Text("继续下载") },
                                leadingIcon = { Icon(FusionIcons.PlayArrow, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onResume()
                                }
                            )
                        }
                        if (task.status == DownloadTask.STATUS_DONE && task.targetPath.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("用其他应用打开") },
                                leadingIcon = { Icon(FusionIcons.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onOpen()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("移除任务", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    FusionIcons.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuOpen = false
                                confirmRemove = true
                            }
                        )
                    }
                }
            }
            if (task.running || task.paused) {
                val progress = if (task.total > 0) {
                    (task.progress.toFloat() / task.total).coerceIn(0f, 1f)
                } else {
                    0f
                }
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            if (task.error.isNotBlank()) {
                Text(
                    text = task.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (task.warning.isNotBlank()) {
                Text(
                    text = task.warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

private fun playDownloaded(container: AppContainer, task: DownloadTask) {
    if (task.status != DownloadTask.STATUS_DONE || task.targetPath.isBlank()) return
    val local = Track(
        source = Track.LOCAL_SOURCE,
        songmid = task.targetPath,
        name = task.track.name,
        singer = task.track.singer,
        album = task.track.album,
        interval = task.track.interval,
        cover = task.track.cover,
        path = task.targetPath
    )
    val context = container.appContext
    PlaybackController.playTracks(context, listOf(local), 0)
}

private fun openDownloaded(container: AppContainer, path: String) {
    if (path.isBlank()) return
    val context = container.appContext
    try {
        val uri = if (path.startsWith("content://")) {
            Uri.parse(path)
        } else {
            FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                File(path)
            )
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "audio/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "没有可以打开这个文件的应用", Toast.LENGTH_SHORT).show()
    }
}

private fun statusText(task: DownloadTask): String = when (task.status) {
    DownloadTask.STATUS_QUEUED -> "等待中"
    DownloadTask.STATUS_PAUSED -> "已暂停 · 可继续下载"
    DownloadTask.STATUS_RUNNING -> "下载中 " + percent(task)
    DownloadTask.STATUS_DONE -> "已完成 · " + (
        task.actualQuality.takeIf { it.isNotBlank() }?.let { qualityLabel(it) } ?: "未知音质"
    )
    DownloadTask.STATUS_FAILED -> "失败"
    DownloadTask.STATUS_CANCELED -> "已取消"
    else -> task.status
}

private fun percent(task: DownloadTask): String {
    if (task.total <= 0) return ""
    return ((task.progress * 100 / task.total).coerceIn(0, 100)).toString() + "%"
}
