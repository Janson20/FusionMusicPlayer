package com.fusionlab.fusionmusic.ui.local

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalLibraryTab(container: AppContainer) {
    val repository = container.localRepository
    val state by repository.state.collectAsStateWithLifecycle()
    val tracks by repository.tracks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var folders by remember { mutableStateOf(repository.folders()) }
    var manageOpen by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            if (repository.addFolder(uri)) {
                folders = repository.folders()
                repository.scan()
            } else {
                Toast.makeText(context, "无法保存文件夹权限，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (manageOpen) {
        ModalBottomSheet(
            onDismissRequest = { manageOpen = false },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("本地音乐管理", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "已添加 " + folders.size + " 个文件夹",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { folderPicker.launch(null) }) {
                        Icon(FusionIcons.Add, contentDescription = "添加文件夹")
                    }
                }
                if (folders.isEmpty()) {
                    Text(
                        text = "还没有添加文件夹。选择文件夹后，App 会扫描其中的音频并读取标签与内嵌封面。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                    FilledTonalButton(
                        onClick = {
                            manageOpen = false
                            folderPicker.launch(null)
                        },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        Icon(FusionIcons.FolderOpen, contentDescription = null)
                        Text("选择音乐文件夹", modifier = Modifier.padding(start = 8.dp))
                    }
                } else {
                    folders.forEach { folder ->
                        ListItem(
                            leadingContent = { Icon(FusionIcons.FolderOpen, contentDescription = null) },
                            supportingContent = {
                                Text(folder, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            trailingContent = {
                                IconButton(onClick = {
                                    repository.removeFolder(folder)
                                    folders = repository.folders()
                                }) {
                                    Icon(FusionIcons.Delete, contentDescription = "移除文件夹")
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            content = {
                                Text(
                                    folder.substringAfterLast('/').ifBlank { folder },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                    ListItem(
                        onClick = {
                            manageOpen = false
                            repository.scan()
                        },
                        enabled = !state.scanning,
                        leadingContent = { Icon(FusionIcons.Refresh, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        content = { Text("重新扫描全部文件夹") }
                    )
                    if (state.scanning) {
                        ListItem(
                            onClick = {
                                repository.cancel()
                                manageOpen = false
                            },
                            leadingContent = { Icon(FusionIcons.Close, contentDescription = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            content = { Text("取消扫描") }
                        )
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.scanning) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.phase + "  " + state.current + "/" + state.total,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.total > 0) {
                            LinearWavyProgressIndicator(
                                progress = { (state.current.toFloat() / state.total.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            )
                        } else {
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        }
                    }
                    TextButton(onClick = { repository.cancel() }) { Text("取消") }
                }
            }
        } else if (state.message.isNotBlank()) {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        PreloadTrackCovers(tracks = tracks, size = 48.dp)

        if (tracks.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FusionEmptyState(
                    title = "还没有本地音乐",
                    message = "添加一个文件夹，App 会扫描其中的音频并读取标签与内嵌封面。",
                    icon = FusionIcons.FolderOpen,
                    action = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalButton(onClick = { folderPicker.launch(null) }) {
                                Icon(FusionIcons.Add, contentDescription = null)
                                Text("添加文件夹", modifier = Modifier.padding(start = 8.dp))
                            }
                            if (folders.isNotEmpty()) {
                                TextButton(onClick = {
                                    folders = repository.folders()
                                    manageOpen = true
                                }) { Text("管理已添加的文件夹") }
                            }
                        }
                    }
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "本地歌曲 · " + tracks.size + " 首",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    folders = repository.folders()
                    manageOpen = true
                }) {
                    Icon(FusionIcons.Tune, contentDescription = null)
                    Text("管理", modifier = Modifier.padding(start = 6.dp))
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                    TrackRow(
                        track = track,
                        onPlay = { PlaybackController.playTracks(context, tracks, index) },
                        onPlayNext = { container.playbackRepository.insertNext(track) },
                        onAddToQueue = { container.playbackRepository.appendToQueue(track) },
                        onFavorite = {
                            val added = container.library.toggleFavorite(track)
                            Toast.makeText(context, if (added) "已收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
                        },
                        onDownload = {
                            Toast.makeText(context, "本地曲目不需要下载", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}
