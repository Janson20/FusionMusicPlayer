package com.fusionlab.fusionmusic.ui.account

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.data.account.AccountState
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionInfoPill
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import com.fusionlab.fusionmusic.ui.icons.FusionIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onDesktopScan: () -> Unit,
    onWebLogin: () -> Unit
) {
    val account = container.account
    val state by account.snapshot.collectAsState()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf("qr") }
    var otherExpanded by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var qrKey by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrRunning by remember { mutableStateOf(false) }
    var cookie by remember { mutableStateOf("") }

    LaunchedEffect(qrRunning, qrKey) {
        val key = qrKey ?: return@LaunchedEffect
        while (isActive && qrRunning) {
            delay(1500)
            val check = account.pollQr(key) ?: continue
            if (check.code == 803) {
                qrRunning = false
                break
            }
            if (check.code == 800) {
                qrRunning = false
                qrKey = null
                qrBitmap = null
                break
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出网易云账号？") },
            text = { Text("退出后，需要重新登录才能同步歌单、收藏与播放记录。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        qrRunning = false
                        qrKey = null
                        qrBitmap = null
                        scope.launch { account.logout() }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("退出登录") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("取消") } }
        )
    }

    FusionDetailScaffold(title = "网易云账号", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AccountStatus(state = state)
                if (!state.error.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Text(
                            text = state.error.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                Text(
                    text = "选择登录方式",
                    style = MaterialTheme.typography.titleMedium
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    ButtonGroup(
                        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                        modifier = Modifier.wrapContentWidth(Alignment.Start)
                    ) {
                        toggleableItem(
                            checked = tab == "qr",
                            label = "扫码登录",
                            onCheckedChange = { tab = "qr" }
                        )
                        toggleableItem(
                            checked = tab == "cookie",
                            label = "Cookie 登录",
                            onCheckedChange = { tab = "cookie" }
                        )
                    }
                }

                when (tab) {
                    "qr" -> QrLogin(
                        bitmap = qrBitmap,
                        running = qrRunning,
                        busy = state.busy,
                        onStart = {
                            scope.launch {
                                qrBitmap = null
                                qrKey = account.startQrLogin()
                                qrRunning = qrKey != null
                                val key = qrKey
                                if (key != null) {
                                    qrBitmap = withContext(Dispatchers.Default) {
                                        renderQr("https://music.163.com/login?codekey=" + key)
                                    }
                                }
                            }
                        }
                    )
                    else -> CookieLogin(
                        cookie = cookie,
                        onCookieChange = { cookie = it },
                        busy = state.busy,
                        onLogin = { scope.launch { account.loginWithCookie(cookie) } }
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ListItem(
                            onClick = { otherExpanded = !otherExpanded },
                            leadingContent = { Icon(FusionIcons.OpenInBrowser, contentDescription = null) },
                            supportingContent = {
                                Text(
                                    if (otherExpanded) "收起官方网页登录与电脑扫码" else "展开更多（+2）：官方网页登录、电脑扫码"
                                )
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = if (otherExpanded) FusionIcons.ArrowUpward else FusionIcons.ArrowDownward,
                                    contentDescription = if (otherExpanded) "收起其他登录方式" else "展开其他登录方式"
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            content = { Text("其他登录方式") }
                        )
                        AnimatedVisibility(visible = otherExpanded) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                ListItem(
                                    onClick = onWebLogin,
                                    leadingContent = { Icon(FusionIcons.OpenInNew, contentDescription = null) },
                                    supportingContent = { Text("在网易云官方网页完成短信或扫码登录") },
                                    trailingContent = { Icon(FusionIcons.ChevronRight, contentDescription = null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    content = { Text("在官方网页中登录") }
                                )
                                ListItem(
                                    onClick = onDesktopScan,
                                    leadingContent = { Icon(FusionIcons.QrCodeScanner, contentDescription = null) },
                                    supportingContent = { Text("电脑端已登录时，把登录状态一次性同步到手机") },
                                    trailingContent = { Icon(FusionIcons.ChevronRight, contentDescription = null) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    content = { Text("从电脑扫码登录") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountStatus(state: AccountState) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (state.loggedIn) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (state.loggedIn) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FusionInfoPill(if (state.loggedIn) "已登录" else "未登录")
                Text(
                    text = state.nickname.ifBlank { state.status },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            if (state.loggedIn) {
                Text(
                    text = state.vipLabel + " · 凭据剩余 " + state.daysLeft + " 天",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Text(
                    text = "登录后可同步歌单、收藏与播放记录。",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
