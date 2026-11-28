package com.fusionlab.fusionmusic.ui.discover

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material3.Button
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
import com.fusionlab.fusionmusic.data.source.CachedContent
import com.fusionlab.fusionmusic.data.source.NeteaseExtras
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.PlaylistContent
import com.fusionlab.fusionmusic.data.source.PlaylistInfo
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.AddToPlaylistDialog
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionLoadingState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.ui.components.FusionSelectionBar
import com.fusionlab.fusionmusic.core.image.PreloadCovers
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlaylistDetailScreen(
    container: AppContainer,
    playlistId: String,
    onBack: () -> Unit
) {
    val cached: CachedContent<PlaylistContent>? =
        remember(playlistId) { container.catalogCache.playlist(playlistId) }
    val cachedTracks: List<Track> = remember(cached) {
        cached?.value?.songs?.map { Track.fromMusicInfo(it) } ?: emptyList()
    }
    var loading by remember { mutableStateOf(cached == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var meta by remember { mutableStateOf(cached?.value?.info) }
    var tracks by remember { mutableStateOf(cachedTracks) }
    var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var playlistDialog by remember { mutableStateOf(false) }
    var reloadToken by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val selectionMode = selectedUids.isNotEmpty()
    val selectedTracks = tracks.filter { selectedUids.contains(it.uid) }
    val toggleSelection: (String) -> Unit = { uid ->
        selectedUids = if (selectedUids.contains(uid)) selectedUids - uid else selectedUids + uid
    }
    LaunchedEffect(tracks) { selectedUids = emptySet() }
    BackHandler(enabled = selectionMode) {
        selectedUids = emptySet()
    }

    if (playlistDialog) {
        AddToPlaylistDialog(container, selectedTracks) { playlistDialog = false }
    }

    LaunchedEffect(playlistId, reloadToken) {
        if (reloadToken == 0 && cached != null && cached.isFresh()) {
            return@LaunchedEffect
        }
        val hasContent = meta != null || tracks.isNotEmpty()
        if (!hasContent) loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            val source = container.sourceRegistry.getSource("wy") as? NeteaseSource
            if (source == null) {
                null
            } else {
                val extras = NeteaseExtras(source)
                val info = extras.playlistMeta(playlistId)
                val songs = extras.playlistTracks(playlistId)
                Pair(info, songs)
            }
        }
        if (result == null) {
            if (!hasContent) error = "歌单加载失败"
        } else {
            meta = result.first
            tracks = result.second.map { Track.fromMusicInfo(it) }
            if (result.first != null || result.second.isNotEmpty()) {
                container.catalogCache.putPlaylist(
                    playlistId,
                    PlaylistContent(info = result.first, songs = result.second)
                )
            }
        }
        loading = false
    }

    FusionDetailScaffold(title = meta?.name ?: "歌单", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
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
                                }
                            }) { Text("队列") }
                            BatchDownloadButton(container, selectedTracks, "下载")
                        }
                    )
                }
                when {
                    loading && meta == null && tracks.isEmpty() ->
                        FusionLoadingState(message = "正在打开歌单…")
                    error != null && meta == null && tracks.isEmpty() -> FusionErrorState(
                        message = error ?: "加载失败",
                        onRetry = { reloadToken += 1 }
                    )
                    meta == null && tracks.isEmpty() -> FusionEmptyState(
                        title = "没有找到这个歌单",
                        message = "它可能已被删除，或者当前账号没有访问权限。",
                        icon = Icons.AutoMirrored.Outlined.PlaylistPlay
                    )
                    else -> {
                        val info = meta
                        val heroCovers = remember(info?.cover) { listOfNotNull(info?.cover) }
                        PreloadCovers(urls = heroCovers, size = 104.dp)
                        PreloadTrackCovers(tracks = tracks, size = 48.dp)
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            if (info != null) {
                                item {
                                    PlaylistHero(
                                        info = info,
                                        tracks = tracks,
                                        onPlayAll = {
                                            if (tracks.isNotEmpty()) {
                                                PlaybackController.playTracks(context, tracks, 0)
                                            }
                                        },
                                        batchDownload = {
                                            BatchDownloadButton(container, tracks)
                                        }
                                    )
                                }
                            }
                            item {
                                FusionSectionHeader("歌曲")
                            }
                            if (tracks.isEmpty()) {
                                item {
                                    FusionEmptyState(
                                        title = "歌单是空的",
                                        message = "这个歌单暂时没有可播放的歌曲。"
                                    )
                                }
                            } else {
                                itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                                    TrackRow(
                                        track = track,
                                        selected = selectedUids.contains(track.uid),
                                        openPlayerOnClick = !selectionMode,
                                        onPlay = {
                                            if (selectionMode) {
                                                toggleSelection(track.uid)
                                            } else {
                                                PlaybackController.playTracks(context, tracks, index)
                                            }
                                        },
                                        onLongClick = { toggleSelection(track.uid) },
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
}

@Composable
private fun PlaylistHero(
    info: PlaylistInfo,
    tracks: List<Track>,
    onPlayAll: () -> Unit,
    batchDownload: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FusionCover(
            url = info.cover,
            size = 104.dp,
            shape = MaterialTheme.shapes.large,
            contentDescription = info.name
        )
        Column(
            modifier = Modifier.weight(1f).padding(start = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = info.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = info.creator + " · " + info.trackCount + " 首",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (info.description.isNotBlank()) {
                Text(
                    text = info.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onPlayAll, enabled = tracks.isNotEmpty()) {
                    androidx.compose.material3.Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                    Text("播放全部")
                }
                batchDownload()
            }
        }
    }
}
