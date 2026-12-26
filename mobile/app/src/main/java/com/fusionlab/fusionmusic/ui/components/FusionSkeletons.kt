package com.fusionlab.fusionmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 与正文同形状的静态骨架块；不拦截触摸，加载中也不显示可点击暗示。 */
@Composable
fun FusionSkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
    )
}

@Composable
fun FusionSkeletonLine(
    width: Dp,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp
) {
    FusionSkeletonBlock(
        modifier = modifier.width(width).height(height),
        shape = MaterialTheme.shapes.extraSmall
    )
}

@Composable
fun FusionTrackRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FusionSkeletonBlock(modifier = Modifier.size(48.dp))
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            FusionSkeletonLine(width = 156.dp, height = 16.dp)
            FusionSkeletonLine(width = 104.dp, height = 12.dp)
        }
        FusionSkeletonLine(width = 38.dp, height = 12.dp)
    }
}

/** 列表首屏骨架：条数与常规列表一致（默认 5 行），顶部可带详情页头图占位。 */
@Composable
fun FusionTrackListSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 5,
    showHero: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "正在加载" }
    ) {
        if (showHero) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FusionSkeletonBlock(modifier = Modifier.size(104.dp), shape = MaterialTheme.shapes.large)
                Column(
                    modifier = Modifier.weight(1f).padding(start = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FusionSkeletonLine(width = 144.dp, height = 22.dp)
                    FusionSkeletonLine(width = 92.dp, height = 14.dp)
                    FusionSkeletonLine(width = 184.dp, height = 12.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FusionSkeletonBlock(modifier = Modifier.width(108.dp).height(40.dp), shape = MaterialTheme.shapes.extraLarge)
                        FusionSkeletonBlock(modifier = Modifier.width(84.dp).height(40.dp), shape = MaterialTheme.shapes.extraLarge)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
        repeat(rows.coerceAtLeast(1)) {
            FusionTrackRowSkeleton()
        }
    }
}

/** 发现页首屏骨架：推荐歌单、排行榜卡片和最新音乐行都按正常结构的数量占位。 */
@Composable
fun FusionDiscoverSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "正在加载推荐内容" }
    ) {
        FusionSkeletonLine(width = 88.dp, height = 18.dp, modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(3) {
                Column(
                    modifier = Modifier.width(148.dp).height(214.dp).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FusionSkeletonBlock(modifier = Modifier.size(132.dp))
                    FusionSkeletonLine(width = 112.dp, height = 14.dp)
                    FusionSkeletonLine(width = 48.dp, height = 12.dp)
                }
            }
        }
        FusionSkeletonLine(width = 72.dp, height = 18.dp, modifier = Modifier.padding(start = 20.dp, top = 26.dp, bottom = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(3) {
                Column(
                    modifier = Modifier.width(132.dp).height(190.dp).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FusionSkeletonBlock(modifier = Modifier.size(116.dp))
                    FusionSkeletonLine(width = 92.dp, height = 14.dp)
                }
            }
        }
        FusionSkeletonLine(width = 88.dp, height = 18.dp, modifier = Modifier.padding(start = 20.dp, top = 26.dp, bottom = 8.dp))
        repeat(4) { FusionTrackRowSkeleton() }
    }
}

/** 简单的设置/详情页骨架行：用于纯文本列表的加载首屏。 */
@Composable
fun FusionTextListSkeleton(modifier: Modifier = Modifier, rows: Int = 4) {
    Column(
        modifier = modifier.fillMaxWidth().padding(20.dp).semantics { contentDescription = "正在加载" },
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(rows.coerceAtLeast(1)) { index ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FusionSkeletonLine(width = if (index % 2 == 0) 136.dp else 104.dp, height = 16.dp)
                FusionSkeletonLine(width = 236.dp, height = 12.dp)
            }
        }
    }
}
