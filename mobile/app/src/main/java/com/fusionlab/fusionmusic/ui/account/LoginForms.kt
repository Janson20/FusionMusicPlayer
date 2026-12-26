package com.fusionlab.fusionmusic.ui.account

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@Composable
internal fun QrLogin(
    bitmap: Bitmap?,
    running: Boolean,
    busy: Boolean,
    onStart: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bitmap != null) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color.White,
                    shadowElevation = 2.dp
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "网易云登录二维码",
                        modifier = Modifier.padding(14.dp).size(240.dp)
                    )
                }
            }
        }
        if (running) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    stroke = Stroke(width = with(LocalDensity.current) { 2.dp.toPx() })
                )
                Text(
                    text = "等待手机确认…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Button(
            onClick = onStart,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (busy) {
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    stroke = Stroke(width = with(LocalDensity.current) { 2.dp.toPx() })
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (running) "重新获取二维码" else "获取二维码")
        }
        Text(
            text = "使用网易云音乐 App 扫描二维码，并在手机上确认登录。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun CookieLogin(
    cookie: String,
    onCookieChange: (String) -> Unit,
    busy: Boolean,
    onLogin: () -> Unit
) {
    val submit = { if (!busy && cookie.isNotBlank()) onLogin() }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = cookie,
            onValueChange = onCookieChange,
            label = { Text("粘贴 Cookie（需包含 MUSIC_U）") },
            enabled = !busy,
            minLines = 4,
            maxLines = 8,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = submit,
            enabled = !busy && cookie.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (busy) {
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    stroke = Stroke(width = with(LocalDensity.current) { 2.dp.toPx() })
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text("使用 Cookie 登录")
        }
        Text(
            text = "Cookie 只保存在本机加密凭据文件中，不会上传到自建服务器。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

internal fun renderQr(text: String): Bitmap? {
    return try {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            512,
            512,
            mapOf(EncodeHintType.MARGIN to 1)
        )
        val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                bitmap.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}
