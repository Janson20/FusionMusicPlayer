package com.fusionlab.fusionmusic.ui.download

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.core.model.QualityLevel
import com.fusionlab.fusionmusic.core.model.Track
import com.fusionlab.fusionmusic.core.model.qualityLabel

@Composable
fun DownloadOptionsDialog(
    track: Track,
    defaultQuality: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    QualitySheet(
        title = "下载「" + track.name + "」",
        subtitle = "音源：" + track.sourceText + " · 可用音质：" +
            (track.qualityList.joinToString(" / ").ifBlank { "未知" }),
        defaultQuality = defaultQuality,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

@Composable
fun BatchDownloadDialog(
    tracks: List<Track>,
    defaultQuality: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    QualitySheet(
        title = "下载 " + tracks.size + " 首歌曲",
        subtitle = "按当前音源与设置的音质逐首下载；本地曲目会自动跳过。",
        defaultQuality = defaultQuality,
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

@Composable
fun BatchDownloadButton(container: AppContainer, tracks: List<Track>, label: String = "下载全部") {
    val context = LocalContext.current
    val candidates = tracks.filterNot { it.isLocal }
    var open by remember { mutableStateOf(false) }
    TextButton(
        enabled = candidates.isNotEmpty(),
        onClick = { open = true }
    ) { Text(label) }
    if (open) {
        BatchDownloadDialog(
            tracks = candidates,
            defaultQuality = container.config.getString("download.quality", "320k"),
            onDismiss = { open = false },
            onConfirm = { quality ->
                container.downloadRepository.enqueue(candidates, quality)
                open = false
                Toast.makeText(
                    context,
                    "已加入下载队列（" + candidates.size + " 首）",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QualitySheet(
    title: String,
    subtitle: String,
    defaultQuality: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val choices = remember { listOf(QualityLevel.AUTO) + QualityLevel.ALL }
    var selected by remember {
        mutableStateOf(if (choices.contains(defaultQuality)) defaultQuality else QualityLevel.MEDIUM)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            for (choice in choices) {
                ListItem(
                    headlineContent = {
                        Text(if (choice == QualityLevel.AUTO) "自动（尽力取最高档）" else qualityLabel(choice))
                    },
                    leadingContent = {
                        RadioButton(
                            selected = selected == choice,
                            onClick = null
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected == choice,
                            onClick = { selected = choice }
                        )
                        .padding(horizontal = 8.dp)
                )
            }
            Button(
                onClick = { onConfirm(selected) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text("开始下载")
            }
        }
    }
}
