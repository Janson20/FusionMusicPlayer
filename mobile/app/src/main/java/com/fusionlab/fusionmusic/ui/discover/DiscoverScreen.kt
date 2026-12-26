package com.fusionlab.fusionmusic.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.core.model.MusicInfo
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.DiscoverContent
import com.fusionlab.fusionmusic.data.source.DiscoverPlaylist
import com.fusionlab.fusionmusic.data.source.NeteaseExtras
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.ToplistInfo
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionDiscoverSkeleton
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionInlineError
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    container: AppContainer,
    onOpenPlaylist: (String) -> Unit,
    onOpenRoam: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val cached = remember { container.catalogCache.discover() }
    var initialLoading by remember { mutableStateOf(cached == null) }
    var refreshing by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf(cached?.value?.playlists ?: emptyList()) }
    var newSongs by remember { mutableStateOf(cached?.value?.newSongs ?: emptyList()) }
    var toplists by remember { mutableStateOf(cached?.value?.toplists ?: emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val hasContent = playlists.isNotEmpty() || newSongs.isNotEmpty() || toplists.isNotEmpty()

    LaunchedEffect(reloadToken) {
        if (reloadToken == 0 && cached != null && cached.isFresh()) {
            return@LaunchedEffect
        }
        if (hasContent) refreshing = true else initialLoading = true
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
            error = "推荐刷新失败，请检查网络或网易云音源设置"
        } else {
            playlists = result.first
            newSongs = result.second
            toplists = result.third
            if (result.first.isNotEmpty() || result.second.isNotEmpty() || result.third.isNotEmpty()) {
                container.catalogCache.putDiscover(
                    DiscoverContent(
                        playlists = result.first,
                        newSongs = result.second,
                        toplists = result.third
                    )
                )
            }
        }
        initialLoading = false
        refreshing = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "发现音乐",
            subtitle = "推荐歌单、排行榜与新歌",
            actions = {
                IconButton(onClick = onOpenRoam) {
                    Icon(FusionIcons.Radio, contentDescription = "漫游")
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            when {
                initialLoading && !hasContent -> FusionDiscoverSkeleton(modifier = Modifier.fillMaxSize())
                error != null && !hasContent -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    FusionErrorState(message = error ?: "加载失败", onRetry = { reloadToken += 1 })
                }
                !hasContent -> FusionEmptyState(
                    title = "今天还没有推荐",
                    message = "下拉刷新试试，或者直接搜索想听的歌。",
                    icon = FusionIcons.Explore,
                    action = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledTonalButton(onClick = onOpenSearch) {
                                Icon(FusionIcons.Search, contentDescription = null)
                                Text("去搜索歌曲", modifier = Modifier.padding(start = 8.dp))
                            }
                            TextButton(onClick = { reloadToken += 1 }) {
                                Icon(FusionIcons.Refresh, contentDescription = null)
                                Text("刷新推荐", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                )
                else -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { reloadToken += 1 },
                    modifier = Modifier.fillMaxSize()
                ) {
                    DiscoverList(
                        container = container,
                        playlists = playlists,
                        newSongs = newSongs,
                        toplists = toplists,
                        error = error,
                        context = context,
                        onOpenPlaylist = onOpenPlaylist,
                        onRetry = { reloadToken += 1 }
                    )
                }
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
    error: String?,
    context: android.content.Context,
    onOpenPlaylist: (String) -> Unit,
    onRetry: () -> Unit
) {
    val tracks = remember(newSongs) { newSongs.map { Track.fromMusicInfo(it) } }
    val playlistCovers = remember(playlists) { playlists.map { it.cover } }
    val toplistCovers = remember(toplists) { toplists.map { it.cover } }
    PreloadCovers(urls = playlistCovers, size = 132.dp)
    PreloadCovers(urls = toplistCovers, size = 116.dp)
    PreloadTrackCovers(tracks = tracks, size = 48.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        if (error != null) {
            item(key = "partial_error") {
                FusionInlineError(message = error, onRetry = onRetry)
            }
        }
        if (playlists.isNotEmpty()) {
            item(key = "playlists_header") { FusionSectionHeader("推荐歌单") }
            item(key = "playlists") {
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
            item(key = "toplists_header") { FusionSectionHeader("排行榜") }
            item(key = "toplists") {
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
            item(key = "songs_header") {
                FusionSectionHeader(
                    title = "最新音乐",
                    action = {
                        TextButton(onClick = { PlaybackController.playTracks(context, tracks, 0) }) {
                            Icon(FusionIcons.PlayArrow, contentDescription = null)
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
private fun PlaylistCard(playlist: DiscoverPlaylist, onClick: () -> Unit) {
    Card(
        modifier = Modifier.size(width = 148.dp, height = 214.dp).clip(MaterialTheme.shapes.medium),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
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
private fun ToplistCard(toplist: ToplistInfo, onClick: () -> Unit) {
    Card(
        modifier = Modifier.size(width = 132.dp, height = 190.dp).clip(MaterialTheme.shapes.medium),
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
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
