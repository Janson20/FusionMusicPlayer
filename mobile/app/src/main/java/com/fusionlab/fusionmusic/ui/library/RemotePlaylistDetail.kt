package com.fusionlab.fusionmusic.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionTrackListSkeleton
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

/**
 * 登录用户的网易云歌单详情：只读的远程歌单，与桌面端选中远程歌单后的行为一致。
 * 曲目来自进程内缓存，不写回本地歌单库；加载中、失败、空歌单分别有独立状态。
 */
@Composable
internal fun RemotePlaylistDetail(
    container: AppContainer,
    playlist: NeteaseSource.RemotePlaylist,
    onBack: () -> Unit
) {
    val repository = container.remotePlaylistTracks
    val accountState by container.account.snapshot.collectAsState()
    val state by repository.snapshot.collectAsState()
    val owner = repository.ownerKey()
    val current = state.takeIf { it.playlistId == playlist.id && it.accountKey == owner }
    val loading = current?.loading ?: true
    val error = current?.error
    val tracks = current?.tracks ?: emptyList()
    val context = LocalContext.current

    LaunchedEffect(playlist.id, owner) {
        if (accountState.loggedIn) repository.load(playlist.id)
    }

    FusionDetailScaffold(title = playlist.name.ifBlank { "网易云歌单" }, onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                when {
                    !accountState.loggedIn -> Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        FusionEmptyState(
                            title = "请先登录网易云账号",
                            message = "登录后才能读取你创建的歌单曲目。",
                            icon = FusionIcons.AccountCircle,
                            action = {
                                FilledTonalButton(onClick = onBack) { Text("返回音乐库") }
                            }
                        )
                    }
                    loading && tracks.isEmpty() -> FusionTrackListSkeleton(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        rows = 5,
                        showHero = true
                    )
                    error != null && tracks.isEmpty() -> {
                        RemotePlaylistHero(playlist = playlist, trackCount = null)
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            FusionErrorState(
                                message = error,
                                onRetry = { repository.load(playlist.id) }
                            )
                        }
                    }
                    tracks.isEmpty() -> {
                        RemotePlaylistHero(playlist = playlist, trackCount = 0)
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            FusionEmptyState(
                                title = "这个歌单没有可显示的歌曲",
                                message = "部分歌单需要会员权限才能读取完整曲目。",
                                icon = FusionIcons.PlaylistPlay,
                                action = {
                                    FilledTonalButton(onClick = { repository.load(playlist.id) }) {
                                        Icon(FusionIcons.Refresh, contentDescription = null)
                                        Text("重新加载", modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                            )
                        }
                    }
                    else -> {
                        RemotePlaylistHero(
                            playlist = playlist,
                            trackCount = tracks.size,
                            onPlayAll = { PlaybackController.playTracks(context, tracks, 0) },
                            download = { BatchDownloadButton(container, tracks) }
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            LibraryTrackList(
                                container = container,
                                tracks = tracks,
                                emptyTitle = "这个歌单没有可显示的歌曲",
                                emptyMessage = "部分歌单需要会员权限才能读取完整曲目。",
                                emptyIcon = FusionIcons.PlaylistPlay
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemotePlaylistHero(
    playlist: NeteaseSource.RemotePlaylist,
    trackCount: Int?,
    onPlayAll: (() -> Unit)? = null,
    download: (@Composable () -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FusionCover(
                url = playlist.coverUrl,
                size = 96.dp,
                shape = MaterialTheme.shapes.large,
                contentDescription = playlist.name
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "网易云歌单 · " + (trackCount ?: playlist.trackCount) + " 首",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "只读同步自网易云账号",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (onPlayAll != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onPlayAll) {
                    Icon(FusionIcons.PlayArrow, contentDescription = null)
                    Text("播放全部", modifier = Modifier.padding(start = 8.dp))
                }
                download?.invoke()
            }
        }
    }
}
