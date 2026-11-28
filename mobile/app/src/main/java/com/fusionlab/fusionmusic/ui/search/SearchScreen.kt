package com.fusionlab.fusionmusic.ui.search

import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.AddToPlaylistDialog
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionLoadingState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.components.FusionSelectionBar
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton

@Composable
fun SearchScreen(container: AppContainer) {
    val vm: SearchViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SearchViewModel(container.sourceRegistry, container.config) as T
            }
        }
    )
    val context = LocalContext.current
    val tracks = vm.tracks()
    val coverUrls = remember(vm.groups, vm.selectedSource) { tracks.map { it.cover } }
    var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var playlistDialog by remember { mutableStateOf(false) }
    val selectionMode = selectedUids.isNotEmpty()
    val selectedTracks = tracks.filter { selectedUids.contains(it.uid) }
    val toggleSelection: (String) -> Unit = { uid ->
        selectedUids = if (selectedUids.contains(uid)) selectedUids - uid else selectedUids + uid
    }
    LaunchedEffect(vm.groups) { selectedUids = emptySet() }
    BackHandler(enabled = selectionMode) {
        selectedUids = emptySet()
    }

    if (playlistDialog) {
        AddToPlaylistDialog(container, selectedTracks) { playlistDialog = false }
    }

    PreloadCovers(urls = coverUrls, size = 48.dp)

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "搜索",
            subtitle = "歌曲、歌手、专辑与音源筛选"
        )
        FusionPageSurface(modifier = Modifier.weight(1f).imePadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                androidx.compose.animation.AnimatedVisibility(visible = selectionMode) {
                    FusionSelectionBar(
                        count = selectedTracks.size,
                        onClear = { selectedUids = emptySet() },
                        actions = {
                            TextButton(onClick = { playlistDialog = true }) { Text("歌单") }
                            TextButton(onClick = {
                                if (selectedTracks.isNotEmpty()) {
                                    container.playbackRepository.extendQueue(selectedTracks)
                                    Toast.makeText(context, "已加入队列", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("队列") }
                            BatchDownloadButton(container, selectedTracks, "下载")
                        }
                    )
                }

                SearchField(
                    query = vm.query,
                    onQueryChange = vm::onQueryChange,
                    onSearch = vm::search
                )

                if (vm.tabs().size > 1) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(vm.tabs(), key = { it.first }) { tab ->
                            FilterChip(
                                selected = vm.selectedSource == tab.first,
                                onClick = { vm.selectSource(tab.first) },
                                label = { Text(tab.second) }
                            )
                        }
                    }
                }

                if (vm.suggestions.isNotEmpty() && !vm.loading) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(vm.suggestions) { suggestion ->
                            SuggestionChip(
                                onClick = {
                                    vm.onQueryChange(suggestion)
                                    vm.search()
                                },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }

                if (vm.query.isBlank() && vm.history.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "最近搜索",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { vm.clearHistory() }) { Text("清空") }
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(vm.history) { keyword ->
                            SuggestionChip(
                                onClick = {
                                    vm.onQueryChange(keyword)
                                    vm.search()
                                },
                                label = { Text(keyword) }
                            )
                        }
                    }
                }

                if (!selectionMode && tracks.isNotEmpty() && !vm.loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "共 " + tracks.size + " 首",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        BatchDownloadButton(container, tracks)
                    }
                }

                when {
                    vm.loading -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        FusionLoadingState(message = "正在搜索…")
                    }
                    vm.error != null && tracks.isEmpty() -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        FusionErrorState(
                            message = vm.error ?: "搜索失败",
                            onRetry = vm::search
                        )
                    }
                    tracks.isEmpty() -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        FusionEmptyState(
                            title = if (vm.query.isBlank()) "输入关键词开始搜索" else "没有找到相关结果",
                            message = if (vm.query.isBlank()) {
                                "可以搜索歌名、歌手或专辑；登录后还能找到更多网易云内容。"
                            } else {
                                "换一个关键词，或者切换上方的音源筛选。"
                            }
                        )
                    }
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                            TrackRow(
                                track = track,
                                selected = selectedUids.contains(track.uid),
                                openPlayerOnClick = !selectionMode,
                                onPlay = {
                                    if (selectionMode) toggleSelection(track.uid)
                                    else PlaybackController.playTracks(context, tracks, index)
                                },
                                onLongClick = { toggleSelection(track.uid) },
                                onPlayNext = {
                                    container.playbackRepository.insertNext(track)
                                    Toast.makeText(context, "已加入下一首", Toast.LENGTH_SHORT).show()
                                },
                                onAddToQueue = {
                                    container.playbackRepository.appendToQueue(track)
                                    Toast.makeText(context, "已加入队列", Toast.LENGTH_SHORT).show()
                                },
                                onFavorite = {
                                    val added = container.library.toggleFavorite(track)
                                    Toast.makeText(context, if (added) "已收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
                                },
                                onDownload = { container.downloadRepository.requestDownload(track) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        placeholder = { Text("搜索歌曲、歌手、专辑") },
        leadingIcon = {
            Icon(Icons.Outlined.Search, contentDescription = null)
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "清空搜索")
                    }
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "搜索")
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() })
    )
}
