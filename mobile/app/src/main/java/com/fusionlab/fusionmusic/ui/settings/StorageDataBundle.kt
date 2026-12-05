package com.fusionlab.fusionmusic.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.data.transfer.BundleImportMode
import com.fusionlab.fusionmusic.data.transfer.BundlePreview
import com.fusionlab.fusionmusic.playback.PlaybackController
import kotlinx.coroutines.launch

/**
 * 数据包（备份 / 迁移）：导出、预览、合并 / 整体替换。
 *
 * 导出与导入都走 SAF，不申请存储权限；导入前一定先读 manifest 给用户看数量，
 * 再让用户选合并还是替换 —— 这是唯一会覆盖现有歌单的操作，不能一键下去就改。
 */
@Composable
fun StorageDataBundleSettings(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeConfig by rememberSaveable { mutableStateOf(true) }
    var preview by remember { mutableStateOf<BundlePreview?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val result = container.dataTransfer.export(uri, includeConfig)
                Toast.makeText(
                    context,
                    "数据包已导出（" + humanSize(result.size) + "）",
                    Toast.LENGTH_LONG
                ).show()
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    "导出失败：" + (error.message ?: "未知错误"),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                busy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val manifest = container.dataTransfer.readManifest(uri)
                pendingUri = uri
                preview = manifest
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    "读取数据包失败：" + (error.message ?: "未知错误"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun runImport(mode: BundleImportMode) {
        val uri = pendingUri ?: return
        preview = null
        pendingUri = null
        busy = true
        scope.launch {
            try {
                val result = container.dataTransfer.import(uri, mode)
                // 导入可能整体替换了歌词覆盖：正在播放的 Service 手里还缓存着旧歌词
                PlaybackController.reloadLyricOverrides(context)
                Toast.makeText(context, result.summary(), Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    "导入失败：" + (error.message ?: "未知错误"),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                busy = false
            }
        }
    }

    SettingsInfo("把歌单、收藏、历史、歌词校准与音源统计打成一个文件；换设备导入即可继续用。")
    ExtraSwitchRow(
        "导出时包含设置",
        "会把主题、播放、音源等设置一起打包；合并导入时不会覆盖本机设置",
        includeConfig
    ) { includeConfig = it }
    SettingsActionRow {
        TextButton(onClick = {
            if (!busy) exportLauncher.launch(container.dataTransfer.defaultBundleName())
        }) { Text("导出数据包…") }
        TextButton(onClick = {
            if (!busy) importLauncher.launch(arrayOf("*/*"))
        }) { Text("导入数据包…") }
    }
    if (busy) SettingsInfo("正在处理数据包，请稍候…")

    preview?.let { manifest ->
        AlertDialog(
            onDismissRequest = {
                preview = null
                pendingUri = null
            },
            title = { Text("导入数据包") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "来源：" + manifest.platformText + " · 版本 " +
                            manifest.appVersion.ifBlank { "未知" },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "导出时间：" + manifest.createdAtText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        "歌单 " + manifest.counts.playlists + " 个 · 收藏 " +
                            manifest.counts.favorites + " 首 · 历史 " +
                            manifest.counts.history + " 条 · 歌词校准 " +
                            manifest.counts.lyricOverrides + " 条",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    if (manifest.includesConfig) {
                        Text(
                            "包含设置：整体替换时会一并替换本机设置",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Text(
                        "合并：保留现有数据，只补充包里多出来的歌曲；整体替换：用包里的数据覆盖现有歌单、收藏、历史、歌词校准与音源统计。导入前会自动把现有文件备份到 data/backups。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { runImport(BundleImportMode.MERGE) }) { Text("合并") }
                    TextButton(onClick = { runImport(BundleImportMode.REPLACE) }) { Text("整体替换") }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    preview = null
                    pendingUri = null
                }) { Text("取消") }
            }
        )
    }
}
