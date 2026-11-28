package com.fusionlab.fusionmusic.ui.discover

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.MusicInfo
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.DiscoverPlaylist
import com.fusionlab.fusionmusic.data.source.NeteaseExtras
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.ToplistInfo
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionLoadingState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.ui.components.TrackRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DiscoverScreen(
    container: AppContainer,
    onOpenPlaylist: (String) -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var playlists by remember { mutableStateOf<List<DiscoverPlaylist>>(emptyList()) }
    var newSongs by remember { mutableStateOf<List<MusicInfo>>(emptyList()) }
    var toplists by remember { mutableStateOf<List<ToplistInfo>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(reloadToken) {
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            val source = container.sourceRegistry.getSource("wy") as? NeteaseSource
            if (source == null) {
                null
            } else {
                val extras = NeteaseExtras(source)
                Triple(extras.recommendPlaylists(12), extras.newSongs(12), extras.toplists())
            }
        }
        if (result == null) {
            error = "网易云音源不可用"
        } else {
            playlists = result.first
            newSongs = result.second
            toplists = result.third
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "发现音乐",
            subtitle = "每日推荐、排行榜与新歌",
            actions = {
                IconButton(onClick = { reloadToken += 1 }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "刷新")
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            when {
                loading -> FusionLoadingState(message = "正在整理今日推荐…")
                error != null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    FusionErrorState(message = error ?: "加载失败", onRetry = { reloadToken += 1 })
                }
                playlists.isEmpty() && newSongs.isEmpty() && toplists.isEmpty() -> FusionEmptyState(
                    title = "今天还没有推荐",
                    message = "检查网络后重新刷新，或者先去搜索想听的歌。"
                )
                else -> DiscoverList(
                    container = container,
                    playlists = playlists,
                    newSongs = newSongs,
                    toplists = toplists,
                    context = context,
                    onOpenPlaylist = onOpenPlaylist
                )
            }
        }
    }
}

@Composable
private fun DiscoverList(
    container: AppContainer,
    playlists: List<DiscoverPlaylist>,
    newSongs: List<MusicInfo>,
    toplists: List<ToplistInfo>,
    context: android.content.Context,
    onOpenPlaylist: (String) -> Unit
) {
    val tracks = remember(newSongs) { newSongs.map { Track.fromMusicInfo(it) } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        if (playlists.isNotEmpty()) {
            item { FusionSectionHeader("推荐歌单") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        PlaylistCard(playlist = playlist, onClick = { onOpenPlaylist(playlist.id) })
                    }
                }
            }
        }
        if (toplists.isNotEmpty()) {
            item { FusionSectionHeader("排行榜") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(toplists, key = { it.id }) { toplist ->
                        ToplistCard(toplist = toplist, onClick = { onOpenPlaylist(toplist.id) })
                    }
                }
            }
        }
        if (tracks.isNotEmpty()) {
            item {
                FusionSectionHeader(
                    title = "最新音乐",
                    action = {
                        TextButton(onClick = {
                            PlaybackController.playTracks(context, tracks, 0)
                        }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Text("播放全部")
                        }
                    }
                )
            }
            itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                TrackRow(
                    track = track,
                    onPlay = { PlaybackController.playTracks(context, tracks, index) },
                    onPlayNext = { container.playbackRepository.insertNext(track) },
                    onAddToQueue = { container.playbackRepository.appendToQueue(track) },
                    onFavorite = { container.library.toggleFavorite(track) },
                    onDownload = { container.downloadRepository.requestDownload(track) }
                )
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: DiscoverPlaylist,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .size(width = 148.dp, height = 214.dp)
            .clip(MaterialTheme.shapes.medium),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            FusionCover(
                url = playlist.cover,
                size = 132.dp,
                shape = MaterialTheme.shapes.small,
                contentDescription = playlist.name
            )
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = playlist.trackCount.toString() + " 首",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun ToplistCard(
    toplist: ToplistInfo,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .size(width = 132.dp, height = 190.dp)
            .clip(MaterialTheme.shapes.medium),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            FusionCover(
                url = toplist.cover,
                size = 116.dp,
                shape = MaterialTheme.shapes.small,
                contentDescription = toplist.name
            )
            Text(
                text = toplist.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = toplist.updateFrequency,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}