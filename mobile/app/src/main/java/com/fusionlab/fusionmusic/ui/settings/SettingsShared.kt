package com.fusionlab.fusionmusic.ui.settings

import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import java.io.File
import java.util.Locale

/**
 * 旧设置子页使用的轻量入口，统一转发到新的卡片行组件，
 * 避免同一套开关/分段选择出现两种视觉实现。
 */
@Composable
fun ExtraSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    SettingsSwitchRow(
        title = title,
        subtitle = subtitle,
        checked = checked,
        onCheckedChange = onChange
    )
}

@Composable
fun ExtraChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

fun directorySize(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}

fun deleteDirectory(dir: File) {
    if (!dir.exists()) return
    dir.walkBottomUp().forEach { it.delete() }
}

fun humanSize(bytes: Long): String = when {
    bytes < 1024L -> bytes.toString() + " B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}