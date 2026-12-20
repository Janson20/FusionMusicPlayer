package com.fusionlab.fusionmusic.ui.account

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fusionlab.fusionmusic.AppContainer
import com.fusionlab.fusionmusic.ui.components.FusionDetailScaffold
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.fusionlab.fusionmusic.ui.icons.FusionIcons

private const val LOGIN_URL = "https://music.163.com/login?targetUrl=/"
private const val COOKIE_URL = "https://music.163.com/"

/**
 * 官方网页登录：不模拟网易的登录协议，由用户在 WebView 里完成短信或扫码，
 * 登录成功后读取 CookieManager 中的 MUSIC_U 并交给现有凭据流程。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebLoginScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onLoggedIn: () -> Unit
) {
    val account = container.account
    val state by account.snapshot.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    val webView = remember(context) {
        val view = WebView(context)
        view.setBackgroundColor(AndroidColor.WHITE)
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = false
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        view.webChromeClient = WebChromeClient()
        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                loading = true
                pageError = null
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                loading = false
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    loading = false
                    pageError = "网页加载失败：" + (error?.description?.toString() ?: "请检查网络")
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase()
                return scheme != "http" && scheme != "https"
            }
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
            // 每次从干净状态进入官方登录页，避免上一次登录的 MUSIC_U 被自动导入。
            removeAllCookies {
                view.post { view.loadUrl(LOGIN_URL) }
            }
            flush()
        }
        view
    }

    fun importCookie(raw: String) {
        if (submitting || finished) return
        submitting = true
        pageError = null
        scope.launch {
            val ok = account.loginWithCookie(raw)
            if (ok) {
                finished = true
                onLoggedIn()
            } else {
                submitting = false
            }
        }
    }

    fun submitCurrentCookie() {
        CookieManager.getInstance().flush()
        val raw = CookieManager.getInstance().getCookie(COOKIE_URL).orEmpty()
        if (!raw.contains("MUSIC_U=")) {
            pageError = "还没有检测到登录 Cookie，请先在网页里完成短信或扫码登录。"
            return
        }
        importCookie(raw)
    }

    LaunchedEffect(Unit) {
        account.clearError()
        while (isActive) {
            delay(1000)
            if (submitting || finished) continue
            val raw = CookieManager.getInstance().getCookie(COOKIE_URL).orEmpty()
            if (raw.contains("MUSIC_U=")) {
                importCookie(raw)
                break
            }
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    val goBack = {
        if (webView.canGoBack()) webView.goBack() else onBack()
    }
    BackHandler(onBack = goBack)

    FusionDetailScaffold(
        title = "官方网页登录",
        onBack = goBack,
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (loading || submitting) {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        text = when {
                            submitting -> "正在验证登录…"
                            else -> "请在网页中完成短信或扫码登录；成功后会自动读取 Cookie。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val error = pageError ?: state.error
                    if (!error.isNullOrBlank()) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { submitCurrentCookie() },
                            enabled = !submitting
                        ) {
                            if (submitting) {
                                CircularWavyProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = LocalContentColor.current,
                                    stroke = Stroke(width = with(LocalDensity.current) { 2.dp.toPx() })
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    FusionIcons.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                            Text(if (submitting) "验证中…" else "完成登录")
                        }
                        OutlinedButton(
                            onClick = { webView.reload() },
                            enabled = !submitting
                        ) {
                            Text("重新加载")
                        }
                    }
                }
            }
        }
    ) { padding ->
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}
