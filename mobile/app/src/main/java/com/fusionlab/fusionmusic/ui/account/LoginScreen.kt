package com.fusionlab.fusionmusic.ui.account

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionInfoPill
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var tab by remember { mutableStateOf("qr") }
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

    FusionDetailScaffold(title = "网易云账号", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FusionInfoPill(
                        if (state.loggedIn) "已登录" else "未登录"
                    )
                    Text(
                        text = state.status,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.error != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (!state.error.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Text(
                            text = state.error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Card(
                    onClick = onWebLogin,
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        ) {
                            Icon(
                                Icons.Outlined.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.padding(10.dp).size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "在官方网页中登录",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "在网易云官方网页完成短信或扫码登录，成功后自动读取 Cookie，避开协议登录风控。",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                    }
                }

                Card(
                    onClick = onDesktopScan,
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        ) {
                            Icon(
                                Icons.Outlined.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.padding(10.dp).size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "从电脑扫码登录",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "电脑端已登录网易云时，扫码把登录状态同步到手机，不用重新输密码。",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("扫码", "Cookie").forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = tab == listOf("qr", "cookie")[index],
                            onClick = { tab = listOf("qr", "cookie")[index] },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 2)
                        ) {
                            Text(label)
                        }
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

                if (state.loggedIn) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(
                                "当前账号",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                state.nickname.ifBlank { "已登录" } + "  " + state.vipLabel,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "凭据剩余 " + state.daysLeft + " 天",
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(onClick = { scope.launch { account.logout() } }) {
                                Text("退出登录")
                            }
                        }
                    }
                }
            }
        }
    }
}