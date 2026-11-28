package com.fusionlab.fusionmusic.ui.local

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalLibraryTab(container: AppContainer) {
    val repository = container.localRepository
    val state by repository.state.collectAsStateWithLifecycle()
    val tracks by repository.tracks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var folders by remember { mutableStateOf(repository.folders()) }
    var manageOpen by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            if (repository.addFolder(uri)) {
                folders = repository.folders()
                repository.scan()
            }
        }
    }

    if (manageOpen) {
        ModalBottomSheet(
            onDismissRequest = { manageOpen = false },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "已添加文件夹",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { folderPicker.launch(null) }) {
                        Icon(Icons.Outlined.Add, contentDescription = "添加文件夹")
                    }
                }
                if (folders.isEmpty()) {
                    Text(
                        "还没有添加文件夹",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                } else {
                    folders.forEach { folder ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    folder.substringAfterLast('/').ifBlank { folder },
                                    maxLines = 1
                                )
                            },
                            supportingContent = { Text(folder, maxLines = 1) },
                            trailingContent = {
                                IconButton(onClick = {
                                    repository.removeFolder(folder)
                                    folders = repository.folders()
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "移除文件夹")
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        )
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(onClick = { folderPicker.launch(null) }) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text("添加文件夹", modifier = Modifier.padding(start = 6.dp))
            }
            TextButton(onClick = { repository.scan() }) { Text("重新扫描") }
            if (state.scanning) {
                TextButton(onClick = { repository.cancel() }) { Text("取消") }
            }
            if (folders.isNotEmpty()) {
                TextButton(onClick = { manageOpen = true }) { Text("管理") }
            }
        }

        if (state.scanning) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = state.phase + "  " + state.current + "/" + state.total,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.total > 0) {
                        LinearProgressIndicator(
                            progress = {
                                (state.current.toFloat() / state.total.toFloat()).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                    }
                }
            }
        } else if (state.message.isNotBlank()) {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        PreloadTrackCovers(tracks = tracks, size = 48.dp)

        if (tracks.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FusionEmptyState(
                    title = "还没有本地音乐",
                    message = "添加一个文件夹，App 会扫描其中的音频并读取标签与内嵌封面。",
                    icon = Icons.Outlined.FolderOpen,
                    action = {
                        FilledTonalButton(onClick = { folderPicker.launch(null) }) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text("添加文件夹", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                )
            }
        } else {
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
