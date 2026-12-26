package com.fusionlab.fusionmusic.ui.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.AlbumInfo
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.ui.components.FusionTrackListSkeleton
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton
import com.fusionlab.fusionmusic.ui.navigation.LocalCatalogNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

@Composable
fun AlbumScreen(
    container: AppContainer,
    albumId: String,
    albumName: String,
    artistName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val navigator = LocalCatalogNavigator.current
    val cached = remember(albumId, albumName, artistName) {
        container.neteaseCatalog.peekAlbum(albumId, albumName, artistName)
    }
    var page by remember { mutableStateOf(cached) }
    var loading by remember { mutableStateOf(cached == null) }
    var error by remember { mutableStateOf("") }
    var reloadToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(albumId, albumName, artistName, reloadToken) {
        if (reloadToken == 0 && cached != null) {
            return@LaunchedEffect
        }
        val hasContent = page != null
        if (!hasContent) loading = true
        error = ""
        val catalog = container.neteaseCatalog
        val result = withContext(Dispatchers.IO) {
            try {
                catalog.albumPage(albumId, albumName, artistName)
            } catch (_: Exception) {
                null
            }
        }
        if (result != null) page = result
        loading = false
        if (result == null && !hasContent) error = "没有找到这张专辑的资料"
    }

    FusionDetailScaffold(title = "专辑", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            when {
                loading && page == null -> FusionTrackListSkeleton(
                    modifier = Modifier.fillMaxSize(),
                    rows = 5,
                    showHero = true
                )
                page == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    FusionErrorState(message = error.ifBlank { "没有找到这张专辑的资料" }, onRetry = { reloadToken += 1 })
                }
                else -> {
                    val info = page ?: return@FusionPageSurface
                    val tracks = remember(info) { info.songs.map { Track.fromMusicInfo(it) } }
                    val heroCovers = remember(info.cover) {
                        listOfNotNull(info.cover.takeIf { it.isNotBlank() })
                    }
                    PreloadCovers(urls = heroCovers, size = 112.dp)
                    PreloadTrackCovers(tracks = tracks, size = 48.dp)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        item {
                            AlbumHero(
                                info = info,
                                tracks = tracks,
                                onPlayAll = {
                                    if (tracks.isNotEmpty()) {
                                        PlaybackController.playTracks(context, tracks, 0)
                                    }
                                },
                                onArtistClick = {
                                    if (navigator != null && info.artistNames.isNotBlank()) {
                                        navigator.openArtist(
                                            info.artists.firstOrNull()?.id ?: "",
                                            info.artistNames
                                        )
                                    }
                                },
                                batchDownload = { BatchDownloadButton(container, tracks) }
                            )
                        }
                        item { FusionSectionHeader("歌曲") }
                        if (tracks.isEmpty()) {
                            item {
                                FusionEmptyState(
                                    title = "专辑没有可播放的歌曲",
                                    message = "曲目信息可能不完整，稍后重试或换一个音源搜索。",
                                    action = {
                                        FilledTonalButton(onClick = { reloadToken += 1 }) {
                                            Icon(FusionIcons.Refresh, contentDescription = null)
                                            Text("重新加载", modifier = Modifier.padding(start = 8.dp))
                                        }
                                    }
                                )
                            }
                        } else {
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
            }
        }
    }
}

@Composable
private fun AlbumHero(
    info: AlbumInfo,
    tracks: List<Track>,
    onPlayAll: () -> Unit,
    onArtistClick: () -> Unit,
    batchDownload: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            FusionCover(
                url = info.cover,
                size = 112.dp,
                shape = MaterialTheme.shapes.large,
                contentDescription = info.name
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = info.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (info.artistNames.isNotBlank()) {
                    TextButton(
                        onClick = onArtistClick,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(
                            text = info.artistNames,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val meta = listOf(info.typeText, info.publishText, info.company)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onPlayAll, enabled = tracks.isNotEmpty()) {
                Icon(FusionIcons.PlayArrow, contentDescription = null)
                Text("播放全部", modifier = Modifier.padding(start = 8.dp))
            }
            batchDownload()
        }
    }
}
