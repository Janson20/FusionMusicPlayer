package com.fusionlab.fusionmusic.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

internal enum class SettingsCategory(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    ACCOUNT("account", "网易云账号", "登录状态、凭据与便携密钥", FusionIcons.AccountCircle),
    NOTIFICATION("notification", "通知", "媒体通知状态与系统通知设置", FusionIcons.VolumeUp),
    PLAYBACK("playback", "播放", "音质、淡入淡出、跨源兜底与播放记录", FusionIcons.PlayArrow),
    LOUDNESS("loudness", "音量均衡", "EBU R128 目标响度、前级与缓存", FusionIcons.Tune),
    LYRICS("lyrics", "歌词", "翻译、罗马音、逐字歌词、字号与对齐", FusionIcons.LibraryMusic),
    APPEARANCE("appearance", "外观与背景", "主题、强调色与背景图", FusionIcons.Settings),
    SOURCES("sources", "音源", "启用开关、优先级与健康状态", FusionIcons.Radio),
    DOWNLOAD("download", "下载", "音质、文件名模板、并发与存储格式", FusionIcons.Download),
    STORAGE("storage", "存储与缓存", "缓存占用、清理、下载目录与默认设置", FusionIcons.FolderOpen),
    DATA_BUNDLE("data_bundle", "数据包", "备份与迁移歌单、收藏、历史与设置", FusionIcons.PlaylistAdd),
    UPDATE("update", "更新", "检查版本、下载进度与安装", FusionIcons.Refresh),
    ADVANCED("advanced", "高级", "HTTP 代理与请求超时", FusionIcons.Tune),
    ABOUT("about", "关于", "版本、开源许可、用户协议与隐私声明", FusionIcons.MusicNote);

    companion object {
        fun fromKey(key: String?): SettingsCategory? = entries.firstOrNull { it.key == key }
    }
}

private data class SettingsGroup(val title: String, val categories: List<SettingsCategory>)

private val SETTINGS_GROUPS = listOf(
    SettingsGroup(
        "播放与账号",
        listOf(
            SettingsCategory.ACCOUNT,
            SettingsCategory.NOTIFICATION,
            SettingsCategory.PLAYBACK,
            SettingsCategory.LOUDNESS,
            SettingsCategory.LYRICS
        )
    ),
    SettingsGroup(
        "外观与媒体",
        listOf(
            SettingsCategory.APPEARANCE,
            SettingsCategory.SOURCES,
            SettingsCategory.DOWNLOAD,
            SettingsCategory.STORAGE,
            SettingsCategory.DATA_BUNDLE
        )
    ),
    SettingsGroup(
        "系统与关于",
        listOf(
            SettingsCategory.UPDATE,
            SettingsCategory.ADVANCED,
            SettingsCategory.ABOUT
        )
    )
)

/**
 * 设置首页只做分类导航：每组 3-5 项，低频设置进入二级页面；
 * 不在首屏把 13 组控件平铺成一张长表单。
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onDesktopScan: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = SettingsCategory.fromKey(selectedKey)
    BackHandler(enabled = selected != null) { selectedKey = null }

    if (selected != null) {
        SettingsCategoryPage(
            container = container,
            category = selected,
            onBack = { selectedKey = null },
            onLogin = onLogin,
            onDesktopScan = onDesktopScan,
            onOpenTerms = onOpenTerms,
            onOpenPrivacy = onOpenPrivacy
        )
        return
    }

    val accountState by container.account.snapshot.collectAsState()
    FusionDetailScaffold(title = "设置", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 880.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 32.dp)
                ) {
                    SETTINGS_GROUPS.forEach { group ->
                        item(key = "header_" + group.title) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 6.dp)
                            )
                        }
                        items(group.categories.size, key = { index -> group.categories[index].key }) { index ->
                            val category = group.categories[index]
                            val supporting = if (category == SettingsCategory.ACCOUNT && accountState.loggedIn) {
                                accountState.nickname.ifBlank { accountState.status }
                            } else {
                                category.subtitle
                            }
                            SettingsHomeRow(
                                category = category,
                                supporting = supporting,
                                onClick = { selectedKey = category.key }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHomeRow(
    category: SettingsCategory,
    supporting: String,
    onClick: () -> Unit
) {
    ListItem(
        onClick = onClick,
        leadingContent = {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp).size(22.dp)
                )
            }
        },
        supportingContent = {
            Text(text = supporting, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = { Icon(FusionIcons.ChevronRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
        content = { Text(category.title, style = MaterialTheme.typography.bodyLarge) }
    )
}
