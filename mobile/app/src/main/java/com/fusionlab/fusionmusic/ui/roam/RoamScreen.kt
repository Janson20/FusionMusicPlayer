package com.fusionlab.fusionmusic.ui.roam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.MusicInfo
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.NeteaseExtras
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.RoamContent
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionLoadingState
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionScreenHeader
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RoamScreen(container: AppContainer) {
    val cached = remember { container.catalogCache.roam() }
    var loading by remember { mutableStateOf(cached == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember {
        mutableStateOf<List<Pair<MusicInfo, String>>>(cached?.value?.items ?: emptyList())
    }
    var reloadToken by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val tracks = remember(items) {
        items.map { pair -> Track.fromMusicInfo(pair.first).apply { reason = pair.second } }
    }
    PreloadTrackCovers(tracks = tracks, size = 48.dp)

    LaunchedEffect(reloadToken) {
        if (reloadToken == 0 && cached != null && cached.isFresh()) {
            return@LaunchedEffect
        }
        val hasContent = items.isNotEmpty()
        if (!hasContent) loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            val source = container.sourceRegistry.getSource("wy") as? NeteaseSource
            if (source == null) null else NeteaseExtras(source).roamBatch(15)
        }
        if (result == null) {
            if (!hasContent) error = "漫游加载失败"
        } else {
            items = result
            if (result.isNotEmpty()) {
                container.catalogCache.putRoam(RoamContent(result))
            }
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FusionScreenHeader(
            title = "漫游",
            subtitle = "沿着一条陌生的听歌线索走一小段",
            actions = {
                IconButton(onClick = { reloadToken += 1 }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "换一批")
                }
            }
        )
        FusionPageSurface(modifier = Modifier.weight(1f)) {
            when {
                loading && tracks.isEmpty() -> FusionLoadingState(message = "正在寻找新的方向…")
                error != null && tracks.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    FusionErrorState(message = error ?: "加载失败", onRetry = { reloadToken += 1 })
                }
                tracks.isEmpty() -> FusionEmptyState(
                    title = "暂时没有推荐",
                    message = "换一批试试，或者先登录网易云账号。"
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    item {
                        FusionSectionHeader("本批推荐")
                    }
                    itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                        TrackRow(
                            track = track,
                            showReason = true,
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
