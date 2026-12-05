package com.fusionlab.fusionmusic.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.ui.navigation.LocalCatalogNavigator
import com.fusionlab.fusionmusic.ui.navigation.LocalPlayerNavigator
import com.fusionlab.fusionmusic.ui.theme.FusionDimens

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TrackRow(
    track: Track,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    selected: Boolean = false,
    openPlayerOnClick: Boolean = true,
    showAlbum: Boolean = true,
    showSource: Boolean = true,
    showReason: Boolean = false,
    onPlay: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onFavorite: () -> Unit = {},
    onDownload: () -> Unit = {},
    onRemoveFromQueue: (() -> Unit)? = null,
    /** 仅对 missing=true 的占位曲目有效：重新联网匹配一次。 */
    onRematch: (() -> Unit)? = null
) {
    var sheetOpen by remember { mutableStateOf(false) }
    val catalog = LocalCatalogNavigator.current
    val playerNavigator = LocalPlayerNavigator.current
    val singer = track.singer.substringBefore("、").substringBefore("/").substringBefore("&").trim()
        .ifBlank { track.singer }
    val background = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(background)
                .combinedClickable(
                    onClick = {
                        onPlay()
                        if (openPlayerOnClick) playerNavigator?.open()
                    },
                    onLongClick = onLongClick,
                    onLongClickLabel = if (onLongClick != null) "选择歌曲" else null
                )
                .heightIn(min = FusionDimens.listRowMinHeight)
                .padding(start = 16.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FusionCover(
                url = track.cover,
                size = 48.dp,
                shape = MaterialTheme.shapes.small,
                contentDescription = null
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.vip) FusionVipBadge()
                    // 歌单导入没匹配上的占位曲目：用现有的信息胶囊配色，不引入新角标体系
                    if (track.missing) FusionInfoPill("未匹配")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = track.singer.ifBlank { "未知歌手" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(
                                if (catalog != null && singer.isNotBlank()) {
                                    Modifier.clickable { catalog.openArtist("", singer) }
                                } else {
                                    Modifier
                                }
                            )
                    )
                    if (showAlbum && track.album.isNotBlank()) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .then(
                                    if (catalog != null) {
                                        Modifier.clickable {
                                            catalog.openAlbum(
                                                if (track.source == "wy") track.albumId else "",
                                                track.album,
                                                singer
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
                if (showReason && track.reason.isNotBlank()) {
                    Text(
                        text = track.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showSource) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (track.isLocal) "本地" else track.sourceText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = track.durationText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (!showSource) {
                Text(
                    text = track.durationText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp)
                )
            }
            IconButton(
                onClick = { sheetOpen = true },
                modifier = Modifier.size(FusionDimens.touchTarget)
            ) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "更多操作")
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 76.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    }

    if (sheetOpen) {
        TrackActionsSheet(
            track = track,
            onDismiss = { sheetOpen = false },
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onFavorite = onFavorite,
            onDownload = onDownload,
            onRemoveFromQueue = onRemoveFromQueue,
            onRematch = onRematch
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackActionsSheet(
    track: Track,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onFavorite: () -> Unit,
    onDownload: () -> Unit,
    onRemoveFromQueue: (() -> Unit)?,
    onRematch: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FusionCover(
                url = track.cover,
                size = 56.dp,
                shape = MaterialTheme.shapes.small,
                contentDescription = null
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            ) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.singer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
        SheetAction(Icons.AutoMirrored.Outlined.PlaylistPlay, "下一首播放") {
            onDismiss()
            onPlayNext()
        }
        SheetAction(Icons.AutoMirrored.Outlined.PlaylistAdd, "添加到队列") {
            onDismiss()
            onAddToQueue()
        }
        SheetAction(Icons.Outlined.FavoriteBorder, "收藏 / 取消收藏") {
            onDismiss()
            onFavorite()
        }
        SheetAction(Icons.Outlined.Download, "下载") {
            onDismiss()
            onDownload()
        }
        if (onRemoveFromQueue != null) {
            SheetAction(Icons.Outlined.DeleteOutline, "从播放队列移除") {
                onDismiss()
                onRemoveFromQueue()
            }
        }
        if (onRematch != null && track.missing) {
            SheetAction(Icons.Outlined.Refresh, "重新匹配这首歌") {
                onDismiss()
                onRematch()
            }
        }
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}