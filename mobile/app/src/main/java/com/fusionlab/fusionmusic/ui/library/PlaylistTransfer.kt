package com.fusionlab.fusionmusic.ui.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.data.store.Playlist
import com.fusionlab.fusionmusic.data.transfer.PlaylistFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 歌单导入 / 导出的入口请求（由歌单菜单设置，交给 PlaylistTransferHost 处理）。 */
sealed interface PlaylistTransferRequest {
    /** target 为空表示导入到一个新建歌单。 */
    data class Import(val target: Playlist?) : PlaylistTransferRequest

    data class Export(val playlist: Playlist) : PlaylistTransferRequest
}

/** 进度弹窗的数据。 */
private data class ImportStage(
    val phase: String,
    val done: Int = 0,
    val total: Int = 0,
    val matched: Int = 0,
    val missing: Int = 0
) {
    val fraction: Float
        get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
}

private val EXPORT_FORMATS = listOf(
    PlaylistFile.FORMAT_M3U8 to "M3U8",
    PlaylistFile.FORMAT_CSV to "CSV",
    PlaylistFile.FORMAT_JSON to "JSON"
)

/**
 * 歌单导入 / 导出的全部界面流程（SAF 选文件、格式选择、进度与停止）。
 *
 * 单独成一个宿主组件而不是塞进列表：两个 launcher 与进度弹窗都需要稳定的
 * remember 身份，挂在列表项上每次滚动都会丢状态。
 */
@Composable
fun PlaylistTransferHost(
    container: AppContainer,
    request: PlaylistTransferRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<ImportStage?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var exportChoice by remember { mutableStateOf<Playlist?>(null) }
    var pendingExport by remember { mutableStateOf<Pair<Playlist, String>?>(null) }

    fun finish() {
        activeJob = null
        onDismiss()
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            finish()
            return@rememberLauncherForActivityResult
        }
        val fileName = displayName(context, uri)
        val target = (request as? PlaylistTransferRequest.Import)?.target
        activeJob = scope.launch {
            try {
                progress = ImportStage(phase = "正在解析歌单…")
                val parsed = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalArgumentException("无法读取歌单文件")
                    stream.use { PlaylistFile.load(it, fileName) }
                }
                val title = target?.name ?: parsed.name.ifBlank { "导入的歌单" }
                progress = ImportStage(phase = "正在匹配「" + title + "」", total = parsed.size)
                val result = container.playlistImport.import(
                    targetPlaylistId = target?.id.orEmpty(),
                    playlistName = parsed.name,
                    rows = parsed.rows
                ) { item ->
                    if (!item.cancelled) {
                        progress = ImportStage(
                            phase = "正在匹配「" + title + "」",
                            done = item.done,
                            total = item.total,
                            matched = item.matched,
                            missing = item.missing
                        )
                    }
                    // 返回 true = 继续；用户点「停止」走 Job 取消，不靠这个返回值
                    true
                }
                progress = null
                Toast.makeText(context, result.summary(), Toast.LENGTH_LONG).show()
            } catch (_: CancellationException) {
                progress = null
                Toast.makeText(context, "导入已停止", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                progress = null
                Toast.makeText(context, "导入失败：" + (error.message ?: "未知错误"), Toast.LENGTH_LONG).show()
            } finally {
                finish()
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pending = pendingExport
        pendingExport = null
        if (uri == null || pending == null) {
            finish()
            return@rememberLauncherForActivityResult
        }
        activeJob = scope.launch {
            try {
                val (playlist, format) = pending
                val text = withContext(Dispatchers.IO) {
                    PlaylistFile.writeText(playlist.name, format, playlist.songs)
                }
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IllegalArgumentException("无法写入导出文件")
                    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
                Toast.makeText(context, "已导出 " + playlist.songs.size + " 首", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                Toast.makeText(context, "导出失败：" + (error.message ?: "未知错误"), Toast.LENGTH_LONG).show()
            } finally {
                finish()
            }
        }
    }

    LaunchedEffect(request) {
        when (request) {
            is PlaylistTransferRequest.Import -> importLauncher.launch(arrayOf("*/*"))
            is PlaylistTransferRequest.Export -> {
                if (request.playlist.songs.isEmpty()) {
                    Toast.makeText(context, "这个歌单里没有歌曲", Toast.LENGTH_SHORT).show()
                    onDismiss()
                } else {
                    exportChoice = request.playlist
                }
            }
        }
    }

    exportChoice?.let { playlist ->
        AlertDialog(
            onDismissRequest = {
                exportChoice = null
                onDismiss()
            },
            title = { Text("导出歌单") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "「" + playlist.name + "」共 " + playlist.songs.size + " 首，选择导出格式：",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EXPORT_FORMATS.forEach { (format, label) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    exportChoice = null
                                    pendingExport = playlist to format
                                    exportLauncher.launch(PlaylistFile.suggestFilename(playlist.name, format))
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exportChoice = null
                    onDismiss()
                }) { Text("取消") }
            }
        )
    }

    progress?.let { stage ->
        AlertDialog(
            // 匹配中不允许误触关闭：只能点「停止」，否则用户以为停了其实还在写
            onDismissRequest = {},
            title = { Text("导入歌单") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(stage.phase, style = MaterialTheme.typography.bodyMedium)
                    if (stage.total > 0) {
                        LinearWavyProgressIndicator(
                            progress = { stage.fraction },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                        )
                    } else {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                        )
                    }
                    Text(
                        "已处理 " + stage.done + "/" + stage.total +
                            " · 已匹配 " + stage.matched + " · 未匹配 " + stage.missing,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "匹配失败的曲目会以「未匹配」占位保留，之后可以在曲目菜单里重新匹配。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { activeJob?.cancel() }) { Text("停止") }
            }
        )
    }
}

/** SAF 文件显示名：OpenDocument 不直接给名字，用它的实际格式判断解析器。 */
private fun displayName(context: Context, uri: Uri): String {
    val fallback = uri.lastPathSegment?.substringAfterLast('/') ?: "import.m3u8"
    return try {
        if (uri.scheme == "content") {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            } ?: fallback
        } else {
            fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
