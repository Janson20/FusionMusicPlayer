package com.fusionlab.fusionmusic.ui.search

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.AddToPlaylistDialog
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionInlineError
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.components.FusionSelectionBar
import com.fusionlab.fusionmusic.ui.components.FusionTrackListSkeleton
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    var filterOpen by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val selectionMode = selectedUids.isNotEmpty()
    val selectedTracks = tracks.filter { selectedUids.contains(it.uid) }
    val toggleSelection: (String) -> Unit = { uid ->
        selectedUids = if (selectedUids.contains(uid)) selectedUids - uid else selectedUids + uid
    }
    val hasSubmitted = vm.submittedKeyword.isNotBlank()
    val tabs = vm.tabs()
    val selectedSourceLabel = tabs.firstOrNull { it.first == vm.selectedSource }?.second ?: vm.selectedSource
    LaunchedEffect(vm.groups) { selectedUids = emptySet() }
    BackHandler(enabled = selectionMode) { selectedUids = emptySet() }

    if (playlistDialog) {
        AddToPlaylistDialog(container, selectedTracks) { playlistDialog = false }
    }

    if (filterOpen) {
        ModalBottomSheet(
            onDismissRequest = { filterOpen = false },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                Text(
                    text = "筛选音源",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Text(
                    text = "只显示所选音源的搜索结果，选择后立即生效。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
                tabs.forEach { (id, label) ->
                    ListItem(
                        onClick = {
                            vm.selectSource(id)
                            filterOpen = false
                        },
                        leadingContent = {
                            RadioButton(selected = vm.selectedSource == id, onClick = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        content = { Text(label) }
                    )
                }
            }
        }
    }

    PreloadCovers(urls = coverUrls, size = 48.dp)

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "搜索",
            actions = {
                if (tabs.size > 1) {
                    IconButton(onClick = { filterOpen = true }) {
                        Icon(FusionIcons.Tune, contentDescription = "筛选音源")
                    }
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f).imePadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                SearchField(
                    query = vm.query,
                    busy = vm.loading,
                    errorText = vm.inputError,
                    onQueryChange = vm::onQueryChange,
                    onSearch = vm::search
                )

                if (vm.selectedSource != "all" && hasSubmitted && !vm.loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InputChip(
                            selected = true,
                            onClick = vm::clearFilter,
                            label = { Text("音源：" + selectedSourceLabel) },
                            trailingIcon = {
                                Icon(FusionIcons.Close, contentDescription = "清除音源筛选", modifier = Modifier.padding(end = 4.dp))
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                when {
                    vm.loading -> FusionTrackListSkeleton(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        rows = 5
                    )
                    hasSubmitted && vm.error != null && tracks.isEmpty() -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        FusionErrorState(message = vm.error ?: "搜索失败", onRetry = vm::search)
                    }
                    !hasSubmitted -> SearchIdleContent(
                        vm = vm,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                    tracks.isEmpty() -> Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (vm.failedSources.isNotEmpty()) {
                            FusionInlineError(
                                message = "有 " + vm.failedSources.size + " 个音源暂时未响应，其余音源没有找到结果。",
                                onRetry = vm::search
                            )
                        }
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            FusionEmptyState(
                                title = "没有找到相关结果",
                                message = if (vm.selectedSource != "all") {
                                    "当前音源没有匹配结果，可以清除音源筛选或换个关键词。"
                                } else {
                                    "换一个关键词再试；部分音源暂时不可用时会只显示已返回的结果。"
                                },
                                icon = FusionIcons.Search,
                                action = if (vm.selectedSource != "all") {
                                    {
                                        FilledTonalButton(onClick = vm::clearFilter) {
                                            Text("清除音源筛选")
                                        }
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        if (vm.failedSources.isNotEmpty()) {
                            item(key = "partial_error") {
                                FusionInlineError(
                                    message = "有 " + vm.failedSources.size + " 个音源暂时未响应，已显示其余结果。",
                                    onRetry = vm::search
                                )
                            }
                        }
                        item(key = "result_summary") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "共 " + tracks.size + " 首",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!selectionMode) {
                                    BatchDownloadButton(container, tracks)
                                }
                            }
                        }
                        itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                            TrackRow(
                                track = track,
                                selected = selectedUids.contains(track.uid),
                                openPlayerOnClick = !selectionMode,
                                showActions = !selectionMode,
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

                AnimatedVisibility(visible = selectionMode) {
                    FusionSelectionBar(
                        count = selectedTracks.size,
                        onClear = { selectedUids = emptySet() },
                        actions = {
                            TextButton(onClick = { playlistDialog = true }) { Text("歌单") }
                            TextButton(onClick = {
                                if (selectedTracks.isNotEmpty()) {
                                    container.playbackRepository.extendQueue(selectedTracks)
                                    Toast.makeText(context, "已加入队列", Toast.LENGTH_SHORT).show()
                                    selectedUids = emptySet()
                                }
                            }) { Text("队列") }
                            BatchDownloadButton(container, selectedTracks, "下载")
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchIdleContent(vm: SearchViewModel, modifier: Modifier = Modifier) {
    val showHistory = vm.query.isBlank() && vm.history.isNotEmpty()
    val showSuggestions = vm.query.isNotBlank() && vm.suggestions.isNotEmpty()
    if (!showHistory && !showSuggestions) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            FusionEmptyState(
                title = if (vm.query.isBlank()) "输入关键词开始搜索" else "按搜索键开始查找",
                message = if (vm.query.isBlank()) {
                    "可以搜索歌名、歌手或专辑；登录后还能找到更多网易云内容。"
                } else {
                    "已输入「" + vm.query.trim() + "」，点搜索按钮或键盘上的搜索键。"
                },
                icon = FusionIcons.Search
            )
        }
        return
    }
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showHistory) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "最近搜索",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = vm::clearHistory) { Text("清空") }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                vm.history.forEach { keyword ->
                    SuggestionChip(
                        onClick = {
                            vm.onQueryChange(keyword)
                            vm.search()
                        },
                        label = { Text(keyword) }
                    )
                }
            }
        } else {
            Text(
                text = "搜索联想",
                style = MaterialTheme.typography.titleMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                vm.suggestions.forEach { suggestion ->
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
    }
}

@Composable
private fun SearchField(
    query: String,
    busy: Boolean,
    errorText: String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { message -> { Text(message) } },
        shape = OutlinedTextFieldDefaults.roundedShape,
        placeholder = { Text("搜索歌曲、歌手、专辑") },
        leadingIcon = { Icon(FusionIcons.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }, enabled = !busy) {
                        Icon(FusionIcons.Close, contentDescription = "清空搜索")
                    }
                }
                IconButton(onClick = onSearch, enabled = !busy) {
                    Icon(FusionIcons.Search, contentDescription = "搜索")
                }
            }
        },
        colors = OutlinedTextFieldDefaults.tonalColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { if (!busy) onSearch() })
    )
}
