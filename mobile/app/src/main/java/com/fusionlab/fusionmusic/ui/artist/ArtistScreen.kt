package com.fusionlab.fusionmusic.ui.artist

import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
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
import com.fusionlab.fusionmusic.data.source.ArtistInfo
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

@Composable
fun ArtistScreen(
    container: AppContainer,
    artistId: String,
    artistName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val cached = remember(artistId, artistName) {
        container.neteaseCatalog.peekArtist(artistId, artistName)
    }
    var page by remember { mutableStateOf(cached) }
    var loading by remember { mutableStateOf(cached == null) }
    var error by remember { mutableStateOf("") }
    var reloadToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(artistId, artistName, reloadToken) {
        if (reloadToken == 0 && cached != null) {
            return@LaunchedEffect
        }
        val hasContent = page != null
        if (!hasContent) loading = true
        error = ""
        val catalog = container.neteaseCatalog
        val result = withContext(Dispatchers.IO) {
            try {
                catalog.artistPage(artistId, artistName)
            } catch (_: Exception) {
                null
            }
        }
        if (result != null) page = result
        loading = false
        if (result == null && !hasContent) error = "没有找到这个歌手的资料"
    }

    FusionDetailScaffold(title = "歌手", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            when {
                loading && page == null -> FusionTrackListSkeleton(
                    modifier = Modifier.fillMaxSize(),
                    rows = 5,
                    showHero = true
                )
                page == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    FusionErrorState(
                        message = error.ifBlank { "没有找到这个歌手的资料" },
                        onRetry = { reloadToken += 1 }
                    )
                }
                else -> {
                    val info = page ?: return@FusionPageSurface
                    val tracks = remember(info) { info.hotSongs.map { Track.fromMusicInfo(it) } }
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
                            ArtistHero(
                                info = info,
                                tracks = tracks,
                                onPlayAll = {
                                    if (tracks.isNotEmpty()) {
                                        PlaybackController.playTracks(context, tracks, 0)
                                    }
                                },
                                batchDownload = { BatchDownloadButton(container, tracks) }
                            )
                        }
                        if (info.briefDesc.isNotBlank()) {
                            item(key = "bio") { ArtistBio(info.briefDesc) }
                        }
                        item { FusionSectionHeader("热门歌曲") }
                        if (tracks.isEmpty()) {
                            item {
                                FusionEmptyState(
                                    title = "暂时没有热门歌曲",
                                    message = "这个歌手可能没有公开的热门曲目。",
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
                                        Toast.makeText(
                                            context,
                                            if (added) "已收藏" else "已取消收藏",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onDownload = {
                                        container.downloadRepository.requestDownload(track)
                                    }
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
private fun ArtistHero(
    info: ArtistInfo,
    tracks: List<Track>,
    onPlayAll: () -> Unit,
    batchDownload: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FusionCover(
                url = info.cover,
                size = 112.dp,
                shape = CircleShape,
                contentDescription = info.name
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = info.name,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (info.alias.isNotEmpty()) {
                    Text(
                        text = info.alias.joinToString(" / "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "单曲 " + info.musicSize + " · 专辑 " + info.albumSize + " · MV " + info.mvSize,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onPlayAll, enabled = tracks.isNotEmpty()) {
                Icon(FusionIcons.PlayArrow, contentDescription = null)
                Text("播放热门", modifier = Modifier.padding(start = 8.dp))
            }
            batchDownload()
        }
    }
}

@Composable
private fun ArtistBio(text: String) {
    var expanded by remember(text) { mutableStateOf(false) }
    val canExpand = text.length > 60
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis
        )
        if (canExpand) {
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text(if (expanded) "收起简介" else "展开简介")
            }
        }
    }
}
