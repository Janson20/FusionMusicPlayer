package com.fusionlab.fusionmusic.ui.roam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.core.model.MusicInfo
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.NeteaseExtras
import com.fusionlab.fusionmusic.data.source.NeteaseSource
import com.fusionlab.fusionmusic.data.source.RoamContent
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionErrorState
import com.fusionlab.fusionmusic.ui.components.FusionInlineError
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.components.FusionSectionHeader
import com.fusionlab.fusionmusic.ui.components.FusionTrackListSkeleton
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoamScreen(container: AppContainer, onBack: () -> Unit) {
    val cached = remember { container.catalogCache.roam() }
    var initialLoading by remember { mutableStateOf(cached == null) }
    var refreshing by remember { mutableStateOf(false) }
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
    val hasContent = tracks.isNotEmpty()

    LaunchedEffect(reloadToken) {
        if (reloadToken == 0 && cached != null && cached.isFresh()) {
            return@LaunchedEffect
        }
        if (hasContent) refreshing = true else initialLoading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            val source = container.sourceRegistry.getSource("wy") as? NeteaseSource
            if (source == null) null else NeteaseExtras(source).roamBatch(15)
        }
        if (result == null) {
            error = "漫游加载失败，请检查网络后重试"
        } else {
            items = result
            if (result.isNotEmpty()) {
                container.catalogCache.putRoam(RoamContent(result))
            }
        }
        initialLoading = false
        refreshing = false
    }

    FusionDetailScaffold(
        title = "漫游",
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { if (!refreshing) reloadToken += 1 },
                enabled = !initialLoading && !refreshing
            ) {
                Icon(FusionIcons.Refresh, contentDescription = "换一批")
            }
        }
    ) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            when {
                initialLoading && !hasContent -> FusionTrackListSkeleton(
                    modifier = Modifier.fillMaxSize(),
                    rows = 5
                )
                error != null && !hasContent -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    FusionErrorState(message = error ?: "加载失败", onRetry = { reloadToken += 1 })
                }
                !hasContent -> FusionEmptyState(
                    title = "暂时没有推荐",
                    message = "换一批试试，或者先登录网易云账号。",
                    icon = FusionIcons.Radio,
                    action = {
                        FilledTonalButton(onClick = { reloadToken += 1 }) {
                            Icon(FusionIcons.Refresh, contentDescription = null)
                            Text("换一批", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                )
                else -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { if (!refreshing) reloadToken += 1 },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp)
                    ) {
                        if (error != null) {
                            item(key = "partial_error") {
                                FusionInlineError(message = error ?: "刷新失败", onRetry = { reloadToken += 1 })
                            }
                        }
                        item(key = "header") { FusionSectionHeader("本批推荐") }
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
}
