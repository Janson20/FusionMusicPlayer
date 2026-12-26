package com.fusionlab.fusionmusic.ui.legal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.data.legal.LegalDocument
import com.fusionlab.fusionmusic.data.legal.LegalRepository
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface

enum class LegalTab(val label: String) {
    TERMS("用户协议"),
    PRIVACY("隐私声明")
}

/** 首次启动或协议版本更新时的阻断式同意页；返回键与“不同意并退出”都会退出应用。 */
@Composable
fun LegalConsentScreen(
    legal: LegalRepository,
    onAccept: () -> Boolean,
    onDecline: () -> Unit
) {
    BackHandler(onBack = onDecline)
    var tabName by rememberSaveable { mutableStateOf(LegalTab.TERMS.name) }
    val tab = LegalTab.entries.firstOrNull { it.name == tabName } ?: LegalTab.TERMS
    var agreed by rememberSaveable { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 920.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(38.dp)
                            .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fusion Music Player",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "使用前请完整阅读并同意《用户协议》和《隐私声明》",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!legal.available) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "无法加载用户协议与隐私声明",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = legal.loadError.ifBlank { "内置协议文件缺失或无效，请重新安装完整版本。" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "未同意当前协议前无法使用本软件。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(onClick = onDecline) { Text("退出") }
                    }
                } else {
                    LegalDocumentViewer(
                        legal = legal,
                        tab = tab,
                        onTabChange = {
                            tabName = it.name
                            errorText = ""
                        },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                    if (errorText.isNotBlank()) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = agreed,
                                onCheckedChange = null
                            )
                            Text(
                                text = "我已阅读并同意《用户协议》和《隐私声明》",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .toggleable(
                                        value = agreed,
                                        role = Role.Checkbox,
                                        onValueChange = { agreed = it }
                                    )
                                    .padding(vertical = 12.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = onDecline,
                                modifier = Modifier.weight(1f)
                            ) { Text("不同意并退出") }
                            Button(
                                onClick = {
                                    if (!onAccept()) {
                                        errorText = legal.acceptError.ifBlank { "无法保存同意记录，请重试。" }
                                    }
                                },
                                enabled = agreed,
                                modifier = Modifier.weight(1f)
                            ) { Text("同意并继续") }
                        }
                    }
                }
            }
        }
    }
}

/** 设置 → 关于中的只读协议页面，可随时切换查看两份文档。 */
@Composable
fun LegalDocumentScreen(
    legal: LegalRepository,
    initialTab: LegalTab,
    onBack: () -> Unit
) {
    var tabName by rememberSaveable { mutableStateOf(initialTab.name) }
    val tab = LegalTab.entries.firstOrNull { it.name == tabName } ?: LegalTab.TERMS
    FusionDetailScaffold(title = "协议与隐私", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                LegalDocumentViewer(
                    legal = legal,
                    tab = tab,
                    onTabChange = { tabName = it.name },
                    modifier = Modifier.fillMaxHeight().widthIn(max = 920.dp).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LegalDocumentViewer(
    legal: LegalRepository,
    tab: LegalTab,
    onTabChange: (LegalTab) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(tab) { scrollState.scrollTo(0) }
    val document: LegalDocument? = if (tab == LegalTab.TERMS) legal.terms else legal.privacy
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LegalTab.entries.forEach { item ->
                FilterChip(
                    selected = tab == item,
                    onClick = { onTabChange(item) },
                    label = { Text(item.label) }
                )
            }
        }
        if (document == null) {
            Text(
                text = legal.loadError.ifBlank { "协议内容暂不可用。" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Text(
                text = "版本 " + document.version + " · 生效日期 " + document.effectiveDate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                LegalMarkdownContent(
                    markdown = document.content,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    scrollState = scrollState
                )
            }
        }
    }
}
