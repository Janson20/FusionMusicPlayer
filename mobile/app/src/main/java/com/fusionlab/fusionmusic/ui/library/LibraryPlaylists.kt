package com.fusionlab.fusionmusic.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.data.account.AccountState
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.store.Playlist
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionInlineError
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.ui.components.FusionTextListSkeleton
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

/*
 * 音乐库「歌单」分段：自建歌单，以及登录用户的网易云歌单（创建 / 收藏两个分组）。
 * 网易云歌单只读（与桌面端一致），不写入本地歌单库；未登录时只给出登录引导。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryPlaylists(
    playlists: List<Playlist>,
    accountState: AccountState,
    onOpen: (Playlist) -> Unit,
    onDelete: (Playlist) -> Unit,
    onCreate: () -> Unit,
    onImport: (Playlist) -> Unit,
    onExport: (Playlist) -> Unit,
    onOpenRemote: (NeteaseSource.RemotePlaylist) -> Unit,
    onSyncRemote: () -> Unit,
    onOpenLogin: () -> Unit
) {
    var menuFor by remember { mutableStateOf<String?>(null) }
    val remote = accountState.remotePlaylists
    val subscribed = accountState.remoteSubscribedPlaylists
    val error = accountState.remotePlaylistsError
    val loading = accountState.remotePlaylistsLoading
    val hasRemote = remote.isNotEmpty() || subscribed.isNotEmpty()
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item(key = "local_header") { FusionSectionHeader(title = "自建歌单") }
            if (playlists.isEmpty()) {
                item(key = "local_empty") {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                        Text("还没有自建歌单", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "点右下角「新建歌单」，把喜欢的歌收进来。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                items(playlists, key = { it.id }) { playlist ->
                    LocalPlaylistRow(
                        playlist = playlist,
                        menuOpen = menuFor == playlist.id,
                        onMenuOpen = { menuFor = playlist.id },
                        onMenuDismiss = { menuFor = null },
                        onOpen = {
                            menuFor = null
                            onOpen(playlist)
                        },
                        onImport = {
                            menuFor = null
                            onImport(playlist)
                        },
                        onExport = {
                            menuFor = null
                            onExport(playlist)
                        },
                        onDelete = {
                            menuFor = null
                            onDelete(playlist)
                        }
                    )
                }
            }
            item(key = "remote_header") {
                FusionSectionHeader(
                    title = "网易云歌单",
                    action = if (accountState.loggedIn) {
                        {
                            IconButton(
                                onClick = onSyncRemote,
                                enabled = !accountState.remotePlaylistsLoading
                            ) {
                                if (accountState.remotePlaylistsLoading) {
                                    LoadingIndicator(
                                        modifier = Modifier.size(20.dp)
                                            .semantics { contentDescription = "正在同步歌单" },
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(FusionIcons.Refresh, contentDescription = "重新同步歌单")
                                }
                            }
                        }
                    } else {
                        null
                    }
                )
            }
            when {
                !accountState.loggedIn -> item(key = "remote_login") {
                    RemoteLoginPrompt(onOpenLogin)
                }
                error != null && !hasRemote -> item(key = "remote_error") {
                    FusionInlineError(message = error, onRetry = onSyncRemote)
                }
                loading && !hasRemote -> item(key = "remote_loading") {
                    FusionTextListSkeleton(rows = 3)
                }
                else -> {
                    if (error != null) {
                        item(key = "remote_error") {
                            // 同步失败但还留着上次的歌单：保留列表，只提示失败并给重试。
                            FusionInlineError(message = error, onRetry = onSyncRemote)
                        }
                    }
                    if (remote.isEmpty()) {
                        item(key = "remote_empty") {
                            RemotePlaylistsEmpty(
                                title = "还没有创建的歌单",
                                message = "账号里创建的歌单会显示在这里，包括「我喜欢的音乐」。",
                                onSync = onSyncRemote
                            )
                        }
                    } else {
                        items(remote, key = { "wy:" + it.id }) { playlist ->
                            RemotePlaylistRow(playlist = playlist, onClick = { onOpenRemote(playlist) })
                        }
                    }
                    item(key = "subscribed_header") { FusionSectionHeader(title = "收藏的歌单") }
                    if (subscribed.isEmpty()) {
                        item(key = "subscribed_empty") {
                            RemotePlaylistsEmpty(
                                title = "还没有收藏的歌单",
                                message = "在网易云音乐里收藏（订阅）的歌单会显示在这里。",
                                onSync = onSyncRemote
                            )
                        }
                    } else {
                        items(subscribed, key = { "wy_sub:" + it.id }) { playlist ->
                            RemotePlaylistRow(playlist = playlist, onClick = { onOpenRemote(playlist) })
                        }
                    }
                }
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
private fun LocalPlaylistRow(
    playlist: Playlist,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    ListItem(
        onClick = onOpen,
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
                IconButton(onClick = onMenuOpen) {
                    Icon(FusionIcons.MoreVert, contentDescription = "歌单操作")
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = onMenuDismiss
                ) {
                    DropdownMenuItem(text = { Text("打开") }, onClick = onOpen)
                    DropdownMenuItem(text = { Text("导入歌单…") }, onClick = onImport)
                    DropdownMenuItem(text = { Text("导出歌单…") }, onClick = onExport)
                    DropdownMenuItem(
                        text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                        onClick = onDelete
                    )
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        content = { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    )
}

@Composable
private fun RemotePlaylistRow(
    playlist: NeteaseSource.RemotePlaylist,
    onClick: () -> Unit
) {
    ListItem(
        onClick = onClick,
        leadingContent = {
            FusionCover(
                url = playlist.coverUrl,
                size = 48.dp,
                shape = MaterialTheme.shapes.small,
                contentDescription = null
            )
        },
        supportingContent = { Text(playlist.trackCount.toString() + " 首") },
        trailingContent = {
            Icon(
                FusionIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        content = { Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    )
}

@Composable
private fun RemoteLoginPrompt(onOpenLogin: () -> Unit) {
    ListItem(
        onClick = onOpenLogin,
        leadingContent = {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Icon(
                    FusionIcons.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp).size(24.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        },
        supportingContent = { Text("登录后可同步你创建与收藏的歌单") },
        trailingContent = {
            Icon(
                FusionIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        content = { Text("登录网易云同步歌单") }
    )
}

@Composable
private fun RemotePlaylistsEmpty(title: String, message: String, onSync: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        TextButton(onClick = onSync, modifier = Modifier.padding(top = 4.dp)) {
            Icon(FusionIcons.Refresh, contentDescription = null)
            Text("重新同步", modifier = Modifier.padding(start = 8.dp))
        }
    }
}
