package com.fusionlab.fusionmusic.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.data.source.WikiRow
import com.fusionlab.fusionmusic.playback.PlaybackSnapshot
import com.fusionlab.fusionmusic.ui.components.FusionCover
import com.fusionlab.fusionmusic.ui.components.FusionEmptyState
import com.fusionlab.fusionmusic.ui.components.FusionInfoPill
import com.fusionlab.fusionmusic.ui.components.FusionSkeletonLine
import com.fusionlab.fusionmusic.ui.components.FusionVipBadge
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import com.fusionlab.fusionmusic.ui.navigation.CatalogNavigator

/** 封面 / 歌词 / 百科是播放页内的内容切换，使用 connected ButtonGroup 而非顶部导航标签。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NowPlayingTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        ButtonGroup(
            overflowIndicator = { state -> ButtonGroupDefaults.OverflowIndicator(state) },
            modifier = Modifier.wrapContentWidth(Alignment.Start)
        ) {
            labels.forEachIndexed { index, label ->
                toggleableItem(
                    checked = index == selectedIndex,
                    label = label,
                    onCheckedChange = { if (index != selectedIndex) onSelected(index) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
        // 先给标题、歌手、专辑、角标和提示留出高度，避免高屏上封面把信息挤出容器。
        val reserved = if (onOpenLyrics != null) 264.dp else 232.dp
        val coverSize = minOf(
            maxWidth * horizontalFactor,
            (maxHeight - reserved).coerceAtLeast(96.dp),
            maxCover
        ).coerceAtLeast(96.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (tight) Modifier.verticalScroll(scrollState) else Modifier)
                .then(
                    if (onOpenLyrics != null) {
                        Modifier.clickable(onClickLabel = "查看歌词", onClick = onOpenLyrics)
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
                shape = MaterialTheme.shapes.extraLarge,
                contentDescription = "专辑封面"
            )
            Text(
                text = track.displayName,
                style = if (wide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val singer = track.singer.ifBlank { "未知歌手" }
            if (catalogNavigator != null && track.singer.isNotBlank()) {
                Text(
                    text = singer,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClickLabel = "查看歌手") {
                            catalogNavigator.openArtist("", track.singer.substringBefore("、").trim())
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                )
            } else {
                Text(
                    text = singer,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                )
            }
            if (track.album.isNotBlank()) {
                val albumModifier = if (catalogNavigator != null) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClickLabel = "查看专辑") {
                            catalogNavigator.openAlbum(
                                if (track.source == "wy") track.albumId else "",
                                track.album,
                                track.singer.substringBefore("、").trim()
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                } else {
                    Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                }
                Text(
                    text = track.album,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = albumModifier,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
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
internal fun WikiPane(
    loading: Boolean,
    rows: List<WikiRow>,
    error: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        loading -> Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .semantics { contentDescription = "正在加载歌曲百科" },
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            repeat(4) { index ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FusionSkeletonLine(width = if (index % 2 == 0) 92.dp else 68.dp, height = 14.dp)
                    FusionSkeletonLine(width = if (index % 2 == 0) 252.dp else 204.dp, height = 16.dp)
                }
            }
        }
        rows.isNotEmpty() -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)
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
            FusionEmptyState(
                title = "暂时没有百科资料",
                message = error.ifBlank { "这首歌暂时没有可用的歌曲百科。" },
                icon = FusionIcons.Search,
                action = {
                    FilledTonalButton(onClick = onRetry) {
                        Icon(FusionIcons.Refresh, contentDescription = null)
                        Text("重试", modifier = Modifier.padding(start = 8.dp))
                    }
                }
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
