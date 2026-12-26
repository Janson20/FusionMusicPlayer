package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.data.source.WikiRow
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot
import com.fusionlab.fusionmusic.playback.PlaybackController
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.navigation.LocalCatalogNavigator
import com.fusionlab.fusionmusic.ui.theme.LocalFusionChrome
import com.fusionlab.fusionmusic.ui.theme.withAlphaSafely
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PAGE_COVER = "cover"
private const val PAGE_LYRICS = "lyrics"
private const val PAGE_WIKI = "wiki"
private const val TAB_COVER = "封面"
private const val TAB_LYRICS = "歌词"
private const val TAB_WIKI = "百科"

@Composable
fun NowPlayingScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onQueue: () -> Unit
) {
    val snapshot by container.playbackRepository.snapshot.collectAsStateWithLifecycle()
    val track = snapshot.current
    val context = LocalContext.current
    val configRevision by container.config.revisions.collectAsStateWithLifecycle()
    val catalogNavigator = LocalCatalogNavigator.current
    val chrome = LocalFusionChrome.current
    val lyricFontSize = remember(configRevision) {
        container.config.getInt("lyrics.font_size", 17).coerceIn(12, 26).sp
    }
    val seekStepSeconds = remember(configRevision) {
        (container.config.getInt("playback.seek_step_ms", 5000) / 1000).coerceAtLeast(1)
    }
    val muted = remember(configRevision) {
        container.config.getBoolean("playback.muted", false)
    }
    val lyricAlignment = remember(configRevision) {
        container.config.getString("lyrics.alignment", "center")
    }
    var page by rememberSaveable { mutableStateOf(PAGE_COVER) }
    var dragging by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var wikiLoading by remember { mutableStateOf(false) }
    var wikiRows by remember { mutableStateOf<List<WikiRow>>(emptyList()) }
    var wikiError by remember { mutableStateOf("") }
    var wikiReloadToken by remember { mutableStateOf(0) }

    LaunchedEffect(page, track?.uid, wikiReloadToken) {
        if (page != PAGE_WIKI || track == null) return@LaunchedEffect
        wikiLoading = true
        wikiRows = emptyList()
        wikiError = ""
        val catalog = container.neteaseCatalog
        val pageData = withContext(Dispatchers.IO) {
            try {
                catalog.songWiki(
                    songId = if (track.source == "wy") track.songmid else "",
                    name = track.name,
                    singer = track.singer,
                    albumName = track.album,
                    albumId = if (track.source == "wy") track.albumId else "",
                    interval = track.interval
                )
            } catch (_: Exception) {
                null
            }
        }
        wikiRows = pageData?.rows ?: emptyList()
        wikiError = if (wikiRows.isEmpty()) "没有找到这首歌的百科资料。" else ""
        wikiLoading = false
    }

    LaunchedEffect(snapshot.positionMs, dragging) {
        if (!dragging) sliderValue = snapshot.positionMs.toFloat()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.surface.withAlphaSafely(
                    if (chrome.hasBackgroundImage) 0.93f else 1f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            PlayerTopBar(
                hasTrack = track != null,
                onBack = onBack,
                onQueue = onQueue
            )
            if (track == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    FusionEmptyState(
                        title = "还没有在播放的歌曲",
                        message = "从发现、搜索或音乐库里选一首歌开始播放。",
                        action = { FilledTonalButton(onClick = onBack) { Text("返回选歌") } }
                    )
                }
                return@Column
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val wide = maxWidth >= 840.dp
                val effectivePage = if (wide && page == PAGE_COVER) PAGE_LYRICS else page
                if (wide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        CoverPane(
                            track = track,
                            snapshot = snapshot,
                            catalogNavigator = catalogNavigator,
                            modifier = Modifier.weight(0.42f),
                            wide = true
                        )
                        Column(modifier = Modifier.weight(0.58f).fillMaxSize()) {
                            NowPlayingTabs(
                                labels = listOf(TAB_LYRICS, TAB_WIKI),
                                selectedIndex = if (effectivePage == PAGE_WIKI) 1 else 0,
                                onSelected = { index ->
                                    page = if (index == 1) PAGE_WIKI else PAGE_LYRICS
                                }
                            )
                            PageContent(
                                page = effectivePage,
                                track = track,
                                snapshot = snapshot,
                                lyricFontSize = lyricFontSize,
                                lyricAlignment = lyricAlignment,
                                wikiLoading = wikiLoading,
                                wikiRows = wikiRows,
                                wikiError = wikiError,
                                onWikiRetry = { wikiReloadToken += 1 },
                                onOpenCover = null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        val labels = listOf(TAB_COVER, TAB_LYRICS, TAB_WIKI)
                        val selected = when (page) {
                            PAGE_LYRICS -> 1
                            PAGE_WIKI -> 2
                            else -> 0
                        }
                        NowPlayingTabs(
                            labels = labels,
                            selectedIndex = selected,
                            onSelected = { index ->
                                page = when (index) {
                                    1 -> PAGE_LYRICS
                                    2 -> PAGE_WIKI
                                    else -> PAGE_COVER
                                }
                            }
                        )
                        PageContent(
                            page = effectivePage,
                            track = track,
                            snapshot = snapshot,
                            lyricFontSize = lyricFontSize,
                            lyricAlignment = lyricAlignment,
                            wikiLoading = wikiLoading,
                            wikiRows = wikiRows,
                            wikiError = wikiError,
                            onWikiRetry = { wikiReloadToken += 1 },
                            onOpenCover = { page = PAGE_COVER },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            PlayerControls(
                snapshot = snapshot,
                favorite = snapshot.favorite,
                muted = muted,
                seekStepSeconds = seekStepSeconds,
                sliderValue = sliderValue,
                onSliderChange = {
                    dragging = true
                    sliderValue = it
                },
                onSliderFinished = {
                    PlaybackController.seek(context, sliderValue.toLong())
                    dragging = false
                },
                onSeekBack = {
                    PlaybackController.seek(
                        context,
                        (snapshot.positionMs - seekStepSeconds * 1000L).coerceAtLeast(0L)
                    )
                },
                onSeekForward = {
                    PlaybackController.seek(
                        context,
                        (snapshot.positionMs + seekStepSeconds * 1000L)
                            .coerceAtMost(snapshot.durationMs.coerceAtLeast(0L))
                    )
                },
                onToggle = { PlaybackController.toggle(context) },
                onPrevious = { PlaybackController.previous(context) },
                onNext = { PlaybackController.next(context) },
                onCycleMode = { container.playbackRepository.cycleMode() },
                onFavorite = { container.playbackRepository.toggleFavorite() },
                onMute = { PlaybackController.toggleMute(context) }
            )
        }
    }
}

@Composable
private fun PageContent(
    page: String,
    track: com.fusionlab.fusionmusic.core.model.Track,
    snapshot: PlaybackSnapshot,
    lyricFontSize: androidx.compose.ui.unit.TextUnit,
    lyricAlignment: String,
    wikiLoading: Boolean,
    wikiRows: List<WikiRow>,
    wikiError: String,
    onWikiRetry: () -> Unit,
    onOpenCover: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        when (page) {
            PAGE_COVER -> CoverPane(
                track = track,
                snapshot = snapshot,
                catalogNavigator = LocalCatalogNavigator.current,
                modifier = Modifier.fillMaxSize(),
                onOpenLyrics = onOpenCover
            )
            PAGE_LYRICS -> PlayerBackdrop(onDismiss = onOpenCover) {
                Column(modifier = Modifier.fillMaxSize()) {
                    LyricToolsBar(snapshot = snapshot)
                    LyricsPane(
                        lyrics = snapshot.lyrics,
                        positionMs = snapshot.positionMs,
                        baseFontSize = lyricFontSize,
                        alignment = lyricAlignment,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }
            else -> PlayerBackdrop(onDismiss = onOpenCover) {
                WikiPane(
                    loading = wikiLoading,
                    rows = wikiRows,
                    error = wikiError,
                    onRetry = onWikiRetry,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
