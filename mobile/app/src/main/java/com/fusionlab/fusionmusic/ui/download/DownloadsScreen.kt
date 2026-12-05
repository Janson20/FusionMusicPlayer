package com.fusionlab.fusionmusic.ui.download

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.model.qualityLabel
import com.fusionlab.fusionmusic.data.download.DownloadTask
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import java.io.File

private const val FILTER_ALL = 0
private const val FILTER_RUNNING = 1
private const val FILTER_DONE = 2
private const val FILTER_FAILED = 3
private const val FILTER_PAUSED = 4

@Composable
fun DownloadsScreen(container: AppContainer) {
    val repository = container.downloadRepository
    val tasks by repository.tasks.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(FILTER_ALL) }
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

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "下载",
            subtitle = "离线缓存与任务状态",
            actions = {
                IconButton(
                    onClick = { repository.pauseAll() },
                    enabled = tasks.any { it.running }
                ) {
                    Icon(Icons.Outlined.Pause, contentDescription = "全部暂停")
                }
                IconButton(
                    onClick = { repository.clearFinished() },
                    enabled = tasks.any { it.status == DownloadTask.STATUS_DONE }
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = "清空已完成")
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryTabRow(
                    selectedTabIndex = filter,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = {}
                ) {
                    listOf(
                        FILTER_ALL to "全部",
                        FILTER_RUNNING to "进行中",
                        FILTER_PAUSED to "已暂停",
                        FILTER_DONE to "已完成",
                        FILTER_FAILED to "失败"
                    ).forEach { (value, label) ->
                        Tab(
                            selected = filter == value,
                            onClick = { filter = value },
                            text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (filtered.isEmpty()) {
                        FusionEmptyState(
                            title = if (tasks.isEmpty()) "还没有下载任务" else "这个分组是空的",
                            message = if (tasks.isEmpty()) {
                                "歌曲菜单里的「下载」会出现在这里。"
                            } else {
                                "切换到「全部」查看其他下载任务。"
                            },
                            icon = Icons.Outlined.Download
                        )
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
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FusionCover(
                    url = task.track.cover,
                    size = 48.dp,
                    shape = MaterialTheme.shapes.small,
                    contentDescription = null
                )
                Column(
                    modifier = Modifier.weight(1f).padding(start = 12.dp)
                ) {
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
                        Icon(Icons.Outlined.Pause, contentDescription = null)
                        Text("暂停")
                    }
                    task.paused -> FilledTonalButton(onClick = onResume) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Text("继续")
                    }
                    task.status == DownloadTask.STATUS_DONE -> {
                        FilledTonalButton(onClick = onPlay) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Text("播放")
                        }
                    }
                    else -> TextButton(onClick = onRetry) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Text("重试")
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "更多操作")
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        if (task.running) {
                            DropdownMenuItem(
                                text = { Text("取消下载") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    onCancel()
                                }
                            )
                        }
                        if (task.paused) {
                            DropdownMenuItem(
                                text = { Text("继续下载") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    onResume()
                                }
                            )
                        }
                        if (task.status == DownloadTask.STATUS_DONE && task.targetPath.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("用其他应用打开") },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                                },
                                onClick = {
                                    menuOpen = false
                                    onOpen()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("移除任务") },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                onRemove()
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
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            if (task.error.isNotBlank()) {
                Text(
                    text = task.error,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (task.warning.isNotBlank()) {
                Text(
                    text = task.warning,
                    style = MaterialTheme.typography.labelSmall,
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