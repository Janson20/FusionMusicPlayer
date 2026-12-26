package com.fusionlab.fusionmusic.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.data.store.LibraryStore
import com.fusionlab.fusionmusic.data.store.Playlist
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.components.LocalOpenSettings
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import com.fusionlab.fusionmusic.ui.local.LocalLibraryTab
import com.fusionlab.fusionmusic.ui.theme.LocalFusionChrome
import com.fusionlab.fusionmusic.ui.theme.withAlphaSafely

private const val TAB_FAVORITES = 0
private const val TAB_HISTORY = 1
private const val TAB_PLAYLISTS = 2
private const val TAB_LOCAL = 3
private val LIBRARY_TABS = listOf("收藏", "历史", "歌单", "本地")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(container: AppContainer, onBrowse: () -> Unit) {
    val library = container.library
    val openSettings = LocalOpenSettings.current
    var tab by rememberSaveable { mutableStateOf(TAB_FAVORITES) }
    var favorites by remember { mutableStateOf(library.favorites()) }
    var history by remember { mutableStateOf(library.history()) }
    var playlists by remember { mutableStateOf(library.userPlaylists()) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var newPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }
    // 歌单导入 / 导出：菜单只设置请求，SAF 与进度交给 PlaylistTransferHost
    var transfer by remember { mutableStateOf<PlaylistTransferRequest?>(null) }

    DisposableEffect(Unit) {
        val listener: (String) -> Unit = {
            favorites = library.favorites()
            history = library.history()
            playlists = library.userPlaylists()
            selectedPlaylist = selectedPlaylist?.let { library.getPlaylist(it.id) }
        }
        library.addListener(listener)
        onDispose { library.removeListener(listener) }
    }

    if (newPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { newPlaylistDialog = false },
            title = { Text("新建歌单") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    label = { Text("歌单名称") },
                    shape = MaterialTheme.shapes.small
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    library.createPlaylist(newPlaylistName.ifBlank { "新建歌单" })
                    newPlaylistName = ""
                    newPlaylistDialog = false
                }) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { newPlaylistDialog = false }) { Text("取消") }
            }
        )
    }

    BackHandler(enabled = selectedPlaylist != null) { selectedPlaylist = null }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除歌单") },
            text = { Text("确定删除「" + (deleteTarget?.name ?: "") + "」？歌曲不会从本地文件中删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget?.let { library.deletePlaylist(it.id) }
                        deleteTarget = null
                        selectedPlaylist = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }

    transfer?.let { request ->
        PlaylistTransferHost(container, request) { transfer = null }
    }

    if (selectedPlaylist != null) {
        PlaylistDetail(
            container = container,
            playlist = selectedPlaylist ?: return,
            onBack = { selectedPlaylist = null },
            onDelete = { deleteTarget = it }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "音乐库",
            subtitle = "收藏、历史、歌单与本地文件",
            actions = {
                IconButton(onClick = openSettings) {
                    Icon(FusionIcons.Settings, contentDescription = "设置")
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ButtonGroup(
                        overflowIndicator = { state -> ButtonGroupDefaults.OverflowIndicator(state) },
                        // 放宽 minWidth：窄屏或大字号时多余项进入溢出菜单，不触发 tight 约束闪退。
                        modifier = Modifier.wrapContentWidth(Alignment.Start)
                    ) {
                        LIBRARY_TABS.forEachIndexed { index, label ->
                            toggleableItem(
                                checked = tab == index,
                                label = label,
                                onCheckedChange = { tab = index }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (tab) {
                        TAB_FAVORITES -> LibraryTrackList(
                            container = container,
                            tracks = favorites,
                            emptyTitle = "还没有收藏的歌曲",
                            emptyMessage = "在歌曲菜单或播放页点收藏，喜欢的歌会出现在这里。",
                            emptyIcon = FusionIcons.Favorite,
                            emptyAction = {
                                FilledTonalButton(onClick = onBrowse) {
                                    Icon(FusionIcons.Search, contentDescription = null)
                                    Text("去搜索歌曲", modifier = Modifier.padding(start = 8.dp))
                                }
                            },
                            playlistId = LibraryStore.FAVORITES_ID
                        )
                        TAB_HISTORY -> LibraryTrackList(
                            container = container,
                            tracks = history,
                            emptyTitle = "还没有播放记录",
                            emptyMessage = "开始播放后，最近听过的歌曲会按时间出现在这里。",
                            emptyIcon = FusionIcons.History,
                            emptyAction = {
                                FilledTonalButton(onClick = onBrowse) {
                                    Icon(FusionIcons.Search, contentDescription = null)
                                    Text("去搜索歌曲", modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        )
                        TAB_PLAYLISTS -> PlaylistList(
                            container = container,
                            playlists = playlists,
                            onOpen = { selectedPlaylist = it },
                            onDelete = { deleteTarget = it },
                            onCreate = { newPlaylistDialog = true },
                            onImport = { transfer = PlaylistTransferRequest.Import(it) },
                            onExport = { transfer = PlaylistTransferRequest.Export(it) }
                        )
                        else -> LocalLibraryTab(container)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistList(
    container: AppContainer,
    playlists: List<Playlist>,
    onOpen: (Playlist) -> Unit,
    onDelete: (Playlist) -> Unit,
    onCreate: () -> Unit,
    onImport: (Playlist) -> Unit,
    onExport: (Playlist) -> Unit
) {
    if (playlists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            FusionEmptyState(
                title = "还没有自建歌单",
                message = "把喜欢的歌曲收进一个歌单，之后可以按场景播放。",
                icon = FusionIcons.LibraryMusic,
                action = {
                    FilledTonalButton(onClick = onCreate) {
                        Icon(FusionIcons.Add, contentDescription = null)
                        Text("新建歌单", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            )
        }
        return
    }
    var menuFor by remember { mutableStateOf<String?>(null) }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            items(playlists, key = { it.id }) { playlist ->
                ListItem(
                    onClick = { onOpen(playlist) },
                    supportingContent = { Text(playlist.count.toString() + " 首") },
                    leadingContent = {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Icon(
                                FusionIcons.PlaylistPlay,
                                contentDescription = null,
                                modifier = Modifier.padding(10.dp).size(22.dp)
                            )
                        }
                    },
                    trailingContent = {
                        Box {
                            IconButton(onClick = { menuFor = playlist.id }) {
                                Icon(FusionIcons.MoreVert, contentDescription = "歌单操作")
                            }
                            DropdownMenu(
                                expanded = menuFor == playlist.id,
                                onDismissRequest = { menuFor = null }
                            ) {
                                DropdownMenuItem(text = { Text("打开") }, onClick = {
                                    menuFor = null
                                    onOpen(playlist)
                                })
                                DropdownMenuItem(text = { Text("导入歌单…") }, onClick = {
                                    menuFor = null
                                    onImport(playlist)
                                })
                                DropdownMenuItem(text = { Text("导出歌单…") }, onClick = {
                                    menuFor = null
                                    onExport(playlist)
                                })
                                DropdownMenuItem(
                                    text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuFor = null
                                        onDelete(playlist)
                                    }
                                )
                            }
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    content = { Text(playlist.name) }
                )
            }
        }
        ExtendedFloatingActionButton(
            onClick = onCreate,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            icon = { Icon(FusionIcons.Add, contentDescription = null) },
            text = { Text("新建歌单") }
        )
    }
}

@Composable
private fun PlaylistDetail(
    container: AppContainer,
    playlist: Playlist,
    onBack: () -> Unit,
    onDelete: (Playlist) -> Unit
) {
    val tracks = playlist.songs
    val context = LocalContext.current
    val chrome = LocalFusionChrome.current
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface.withAlphaSafely(maxOf(chrome.topBarAlpha, 0.68f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(FusionIcons.ArrowBack, contentDescription = "返回")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tracks.size.toString() + " 首",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onDelete(playlist) }) {
                    Icon(
                        FusionIcons.Delete,
                        contentDescription = "删除歌单",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(
                            FusionIcons.PlaylistPlay,
                            contentDescription = null,
                            modifier = Modifier.padding(20.dp).size(34.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tracks.size.toString() + " 首 · 自建歌单",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (tracks.isNotEmpty()) PlaybackController.playTracks(context, tracks, 0)
                        },
                        enabled = tracks.isNotEmpty()
                    ) {
                        Icon(FusionIcons.PlayArrow, contentDescription = null)
                        Text("播放全部", modifier = Modifier.padding(start = 8.dp))
                    }
                    BatchDownloadButton(container, tracks)
                }
                Box(modifier = Modifier.weight(1f)) {
                    LibraryTrackList(
                        container = container,
                        tracks = tracks,
                        emptyTitle = "歌单是空的",
                        emptyMessage = "在歌曲的更多菜单里选择加入歌单，就能把歌曲放进来。",
                        emptyIcon = FusionIcons.PlaylistPlay,
                        emptyAction = {
                            TextButton(onClick = onBack) { Text("返回音乐库") }
                        },
                        playlistId = playlist.id
                    )
                }
            }
        }
    }
}
