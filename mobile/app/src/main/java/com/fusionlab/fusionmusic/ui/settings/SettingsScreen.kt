package com.fusionlab.fusionmusic.ui.settings

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.BuildConfig
import com.fusionlab.fusionmusic.playback.PlaybackService
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import com.fusionlab.fusionmusic.ui.components.FusionPageSurface
import kotlinx.coroutines.launch
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onDesktopScan: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val context = LocalContext.current
    val config = container.config
    val revision by config.revisions.collectAsState()
    val account = container.account
    val accountState by account.snapshot.collectAsState()
    var confirmRebuild by remember { mutableStateOf(false) }
    var proxyText by remember { mutableStateOf(config.getString("advanced.proxy", "")) }
    var timeoutText by remember { mutableStateOf(config.getInt("advanced.timeout", 15).toString()) }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsEnabled by remember { mutableStateOf(mediaNotificationsEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = mediaNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (confirmRebuild) {
        AlertDialog(
            onDismissRequest = { confirmRebuild = false },
            title = { Text("重建凭据密钥") },
            text = { Text("旧密钥会改名为 master.key.unreadable 留档，已保存的登录状态将作废，需要重新登录。") },
            confirmButton = {
                TextButton(onClick = {
                    account.rebuildKey()
                    confirmRebuild = false
                }) { Text("确认重建") }
            },
            dismissButton = { TextButton(onClick = { confirmRebuild = false }) { Text("取消") } }
        )
    }

    FusionDetailScaffold(title = "设置", onBack = onBack) { padding ->
        FusionPageSurface(modifier = Modifier.padding(padding)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxHeight().widthIn(max = 880.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "account") {
                    SettingsCard("账号", subtitle = accountState.status) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(
                                    FusionIcons.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.padding(12.dp).size(30.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(
                                    text = accountState.nickname.ifBlank {
                                        if (accountState.loggedIn) "已登录" else "未登录"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (accountState.loggedIn) {
                                        accountState.vipLabel + "  " + accountState.vipDetail
                                    } else {
                                        "登录后可同步歌单、收藏与播放记录"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (accountState.error != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        if (accountState.loggedIn) {
                            SettingsInfo("凭据剩余 " + accountState.daysLeft + " 天 · 密钥来源：" + accountState.keySource)
                            SettingsInfo("远程歌单 " + accountState.remotePlaylists.size + " 个")
                            SettingsActionRow {
                                FilledTonalButton(onClick = onDesktopScan) { Text("手机扫码") }
                                TextButton(onClick = { scope.launch { account.logout() } }) { Text("退出登录") }
                            }
                        } else {
                            SettingsActionRow {
                                FilledTonalButton(onClick = onLogin) { Text("登录网易云") }
                                TextButton(onClick = onDesktopScan) { Text("手机扫码登录") }
                            }
                        }
                        SettingsSwitchRow(
                            title = "便携密钥",
                            subtitle = if (accountState.portable) "密钥文件可随数据目录迁移" else "密钥绑定 Android Keystore",
                            checked = accountState.portable,
                            onCheckedChange = { account.setPortable(it) }
                        )
                        SettingsActionRow {
                            TextButton(onClick = { confirmRebuild = true }) { Text("重建密钥并重新登录") }
                        }
                    }
                }

                item(key = "appearance") {
                    SettingsCard("外观与背景") {
                        val theme = config.getString("appearance.theme", "auto")
                        SettingsChoiceRow(
                            label = "主题",
                            options = listOf("跟随系统", "浅色", "深色"),
                            selected = when (theme) {
                                "light" -> "浅色"
                                "dark" -> "深色"
                                else -> "跟随系统"
                            },
                            onSelected = { label ->
                                config.setString(
                                    "appearance.theme",
                                    when (label) {
                                        "浅色" -> "light"
                                        "深色" -> "dark"
                                        else -> "auto"
                                    }
                                )
                            }
                        )
                        SettingsAccentPicker(
                            selectedHex = config.getString("appearance.accent", "#6C4DF6"),
                            onSelected = { config.setString("appearance.accent", it) }
                        )
                        AppearanceSettings(container, revision)
                    }
                }

                item(key = "playback") {
                    SettingsCard("播放") {
                        PlaybackSettings(container)
                    }
                }

                item(key = "loudness") {
                    SettingsCard("音量均衡") {
                        LoudnessSettings(container, revision)
                    }
                }

                item(key = "notification") {
                    SettingsCard("通知") {
                        SettingsInfo(
                            if (notificationsEnabled) {
                                "通知已开启，播放时会在通知栏和锁屏显示上一首、播放/暂停、下一首。"
                            } else {
                                "通知已关闭，媒体控制不会显示。请允许 Fusion Music 发送通知。"
                            },
                            color = if (notificationsEnabled) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        SettingsActionRow {
                            TextButton(onClick = { openNotificationSettings(context) }) {
                                Text("打开系统通知设置")
                            }
                        }
                    }
                }

                item(key = "sources") {
                    SettingsCard("音源") {
                        SourceSettings(container, revision)
                    }
                }

                item(key = "lyrics") {
                    SettingsCard("歌词") {
                        LyricsSettings(container)
                    }
                }

                item(key = "download") {
                    SettingsCard("下载") {
                        DownloadSettings(container)
                    }
                }

                item(key = "storage") {
                    SettingsCard("存储与缓存") {
                        StorageSettings(container, revision)
                    }
                }

                item(key = "transfer") {
                    SettingsCard("数据包（备份 / 迁移）") {
                        StorageDataBundleSettings(container)
                    }
                }

                item(key = "advanced") {
                    SettingsCard("高级") {
                        SettingsActionRow {
                            TextButton(onClick = { advancedExpanded = !advancedExpanded }) {
                                Text(if (advancedExpanded) "收起代理与超时" else "展开代理与超时")
                            }
                        }
                        AnimatedVisibility(visible = advancedExpanded) {
                            Column {
                        OutlinedTextField(
                            value = proxyText,
                            onValueChange = { proxyText = it },
                            label = { Text("HTTP 代理，例如 127.0.0.1:7890") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        OutlinedTextField(
                            value = timeoutText,
                            onValueChange = { timeoutText = it },
                            label = { Text("超时（秒）") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        SettingsActionRow {
                            TextButton(onClick = {
                                config.setString("advanced.proxy", proxyText.trim())
                                config.setInt("advanced.timeout", (timeoutText.toIntOrNull() ?: 15).coerceIn(5, 60))
                                container.sourceRegistry.resetInstances()
                            }) { Text("保存代理与超时") }
                        }
                        SettingsInfo("保存后立即重建各音源实例，后续请求使用新代理与超时。")
                            }
                        }
                    }
                }

                item(key = "update") {
                    SettingsCard("更新") {
                        UpdateSettings(container)
                    }
                }

                item(key = "about") {
                    SettingsCard("关于") {
                        SettingsInfo("Fusion Music")
                        SettingsInfo("版本 " + BuildConfig.APP_VERSION)
                        SettingsInfo("Android 原生移植 · Kotlin / Compose / Media3")
                        SettingsInfo("GPL-3.0-only · 音源协议与第三方许可见仓库 NOTICE 与 THIRD_PARTY_NOTICES")
                        SettingsInfo("首次使用或协议版本更新时需重新阅读并同意")
                        SettingsActionRow {
                            TextButton(onClick = onOpenTerms) { Text("用户协议") }
                            TextButton(onClick = onOpenPrivacy) { Text("隐私声明") }
                        }
                    }
                }
            }
            }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.packageName)
            )
            context.startActivity(fallback)
        } catch (_: Exception) {
        }
    }
}

private fun mediaNotificationsEnabled(context: Context): Boolean {
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    val channel = context.getSystemService(NotificationManager::class.java)
        ?.getNotificationChannel(PlaybackService.PLAYBACK_CHANNEL_ID)
    return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
}
