package com.fusionlab.fusionmusic.ui.account

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
    Button(onClick = onStart, enabled = !busy) {
        Text(if (running) "重新获取二维码" else "获取二维码")
    }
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
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
                "等待手机确认…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    Text(
        "使用网易云音乐 App 扫描二维码，并在手机上确认登录。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun PhoneLogin(
    phone: String,
    onPhoneChange: (String) -> Unit,
    countryCode: String,
    onCountryCodeChange: (String) -> Unit,
    secret: String,
    onSecretChange: (String) -> Unit,
    usePassword: Boolean,
    onUsePasswordChange: (Boolean) -> Unit,
    busy: Boolean,
    onSendCaptcha: () -> Unit,
    onLogin: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = countryCode,
            onValueChange = onCountryCodeChange,
            label = { Text("区号") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.width(96.dp)
        )
        OutlinedTextField(
            value = phone,
            onValueChange = onPhoneChange,
            label = { Text("手机号") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f)
        )
    }
    OutlinedTextField(
        value = secret,
        onValueChange = onSecretChange,
        label = { Text(if (usePassword) "密码" else "短信验证码") },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        visualTransformation = if (usePassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Switch(
            checked = usePassword,
            onCheckedChange = onUsePasswordChange,
            enabled = !busy
        )
        Text("使用密码登录", modifier = Modifier.padding(start = 8.dp))
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        FilledTonalButton(onClick = onSendCaptcha, enabled = !busy && phone.isNotBlank()) {
            Text("发送验证码")
        }
        Button(
            onClick = onLogin,
            enabled = !busy && phone.isNotBlank() && secret.isNotBlank()
        ) {
            Text("登录")
        }
    }
    Text(
        "网易云已逐步下线密码登录，服务端返回 502 时请改用扫码或短信验证码。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun CookieLogin(
    cookie: String,
    onCookieChange: (String) -> Unit,
    busy: Boolean,
    onLogin: () -> Unit
) {
    OutlinedTextField(
        value = cookie,
        onValueChange = onCookieChange,
        label = { Text("粘贴 Cookie（需包含 MUSIC_U）") },
        minLines = 4,
        maxLines = 8,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = onLogin,
        enabled = !busy && cookie.isNotBlank()
    ) { Text("使用 Cookie 登录") }
    Text(
        "Cookie 只保存在本机加密凭据文件中，不会上传到自建服务器。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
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
