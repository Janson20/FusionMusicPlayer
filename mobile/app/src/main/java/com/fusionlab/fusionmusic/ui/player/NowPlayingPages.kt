package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.WikiRow
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionInfoPill
import com.fusionlab.fusionmusic.ui.components.FusionVipBadge
import com.fusionlab.fusionmusic.ui.navigation.CatalogNavigator

@Composable
internal fun NowPlayingTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    PrimaryTabRow(
        selectedTabIndex = selectedIndex,
        modifier = modifier.fillMaxWidth(),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.primary,
        divider = {}
    ) {
        labels.forEachIndexed { index, label ->
            Tab(
                selected = index == selectedIndex,
                onClick = { onSelected(index) },
                text = { Text(label, style = MaterialTheme.typography.labelLarge) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun CoverPane(
    track: Track,
    snapshot: PlaybackSnapshot,
    catalogNavigator: CatalogNavigator?,
    modifier: Modifier = Modifier,
    onOpenLyrics: (() -> Unit)? = null,
    wide: Boolean = false
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val tight = maxHeight < 420.dp
        val scrollState = rememberScrollState()
        val horizontalFactor = if (wide) 0.74f else 0.72f
        val maxCover = if (wide) 320.dp else 300.dp
        val coverSize = minOf(
            maxWidth * horizontalFactor,
            maxHeight * (if (tight) 0.52f else 0.62f),
            maxCover
        ).coerceAtLeast(120.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (tight) Modifier.verticalScroll(scrollState) else Modifier)
                .then(
                    if (onOpenLyrics != null) {
                        Modifier.clickable(onClick = onOpenLyrics)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (tight) Arrangement.Top else Arrangement.Center
        ) {
            FusionCover(
                url = track.cover,
                size = coverSize,
                shape = RoundedCornerShape(28.dp),
                contentDescription = "专辑封面"
            )
            Text(
                text = track.displayName,
                style = if (wide) {
                    MaterialTheme.typography.headlineMedium
                } else {
                    MaterialTheme.typography.headlineSmall
                },
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.singer.ifBlank { "未知歌手" },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .then(
                        if (catalogNavigator != null && track.singer.isNotBlank()) {
                            Modifier.clickable {
                                catalogNavigator.openArtist(
                                    "",
                                    track.singer.substringBefore("、").trim()
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                textAlign = TextAlign.Center
            )
            if (track.album.isNotBlank()) {
                Text(
                    text = track.album,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .then(
                            if (catalogNavigator != null) {
                                Modifier.clickable {
                                    catalogNavigator.openAlbum(
                                        if (track.source == "wy") track.albumId else "",
                                        track.album,
                                        track.singer.substringBefore("、").trim()
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.size(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (track.vip) FusionVipBadge()
                FusionInfoPill(if (track.isLocal) "本地" else track.sourceText)
                FusionInfoPill(track.qualityShort)
                if (snapshot.loudnessText.isNotBlank()) {
                    FusionInfoPill(snapshot.loudnessText)
                }
            }
            if (onOpenLyrics != null) {
                Text(
                    text = "轻点封面查看歌词",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}

@Composable
internal fun PlayerBackdrop(
    onDismiss: (() -> Unit)?,
    content: @Composable () -> Unit
) {
    if (onDismiss == null) {
        content()
        return
    }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "返回封面",
                onClick = onDismiss
            )
    ) {
        content()
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun WikiPane(
    loading: Boolean,
    rows: List<WikiRow>,
    error: String,
    modifier: Modifier = Modifier
) {
    when {
        loading -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator()
        }
        rows.isNotEmpty() -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 24.dp
            )
        ) {
            items(rows) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 14.dp)
                    )
                    Text(
                        text = row.value,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        else -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = error.ifBlank { "暂无百科资料" },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

internal fun formatMillis(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val minutes = total / 60
    val seconds = total % 60
    return minutes.toString() + ":" + seconds.toString().padStart(2, '0')
}
