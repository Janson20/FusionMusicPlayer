package com.fusionlab.fusionmusic.ui.library

import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.AddToPlaylistDialog
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionSelectionBar
import com.fusionlab.fusionmusic.core.image.PreloadTrackCovers
import com.fusionlab.fusionmusic.ui.components.TrackRow
import com.fusionlab.fusionmusic.ui.download.BatchDownloadButton

@Composable
internal fun LibraryTrackList(
    container: AppContainer,
    tracks: List<Track>,
    emptyTitle: String,
    emptyMessage: String,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Outlined.FavoriteBorder
) {
    val context = LocalContext.current
    var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var playlistDialog by remember { mutableStateOf(false) }
    val selectionMode = selectedUids.isNotEmpty()
    val selectedTracks = tracks.filter { selectedUids.contains(it.uid) }
    val toggle: (String) -> Unit = { uid ->
        selectedUids = if (selectedUids.contains(uid)) selectedUids - uid else selectedUids + uid
    }
    LaunchedEffect(tracks) { selectedUids = emptySet() }

    BackHandler(enabled = selectionMode) {
        selectedUids = emptySet()
    }

    if (playlistDialog) {
        AddToPlaylistDialog(container, selectedTracks) { playlistDialog = false }
    }

    PreloadTrackCovers(tracks = tracks, size = 48.dp)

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
                            Toast.makeText(context, "已加入队列", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("队列") }
                    BatchDownloadButton(container, selectedTracks, "下载")
                }
            )
        }

        if (tracks.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FusionEmptyState(
                    title = emptyTitle,
                    message = emptyMessage,
                    icon = emptyIcon
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(tracks, key = { _, track -> track.uid }) { index, track ->
                    TrackRow(
                        track = track,
                        selected = selectedUids.contains(track.uid),
                        openPlayerOnClick = !selectionMode,
                        onPlay = {
                            if (selectionMode) toggle(track.uid)
                            else PlaybackController.playTracks(context, tracks, index)
                        },
                        onLongClick = { toggle(track.uid) },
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
