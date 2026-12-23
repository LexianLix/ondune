package app.ondune.music.ui.screens

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.applePressable
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay

internal const val MOBILE_LOGIN_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
internal const val DESKTOP_LOGIN_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

data class PlatformWebLoginSpec(
    val platformName: String,
    val accent: Color,
    val mobileLoginUrl: String,
    val desktopLoginUrl: String = mobileLoginUrl,
    val cookieDomains: List<String>,
    val cookieMatcher: (String) -> Boolean,
    val preferDesktopDefault: Boolean = false,
)

/**
 * Dedicated Full-Screen Modal Login Browser:
 * - Zero LazyColumn touch-stealing so every button, SMS box, and captcha slider works effortlessly on phones.
 * - Blocks custom app-store hijack schemes (kugou://, kuwo://, orpheus://, iting://, intent://) so pages never break.
 * - 800ms live CookieManager polling + flush() catches AJAX/SPA logins automatically without needing page reload.
 * - One-tap Mobile ↔ Desktop UA toggle for platforms whose mobile homepage hides web login.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FullScreenPlatformLoginDialog(
    spec: PlatformWebLoginSpec,
    busy: Boolean,
    onCookieCaptured: (String) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val palette = OnduneColors.current
    var desktopMode by remember(spec.platformName) { mutableStateOf(spec.preferDesktopDefault) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(if (spec.preferDesktopDefault) spec.desktopLoginUrl else spec.mobileLoginUrl) }
    var captured by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun collectCookie(): String? {
        val cm = CookieManager.getInstance()
        runCatching { cm.flush() }
        val urls = (spec.cookieDomains + listOfNotNull(currentUrl.takeIf { it.startsWith("http") })).distinct()
        val combined = urls.mapNotNull { cm.getCookie(it) }
            .filter { it.isNotBlank() }
            .joinToString("; ")
        return combined.takeIf(spec.cookieMatcher)
    }

    // Live 800ms cookie watcher so SPA/AJAX logins auto-capture immediately!
    LaunchedEffect(spec.platformName, captured) {
        if (captured) return@LaunchedEffect
        while (!captured) {
            delay(800L)
            val found = collectCookie()
            if (found != null) {
                captured = true
                onCookieCaptured(found)
                break
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            runCatching { webViewRef?.stopLoading(); webViewRef?.destroy() }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Crisp Native Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassCircleButton(
                    onClick = {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) wv.goBack() else onDismiss()
                    },
                    size = 38.dp,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${spec.platformName} 官方登录",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (captured) "已检测到登录凭证，正在安全绑定…" else "登录后自动识别，无需手动复制",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (captured) Color(0xFF22C55E) else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Mobile <-> Desktop UA Toggle Pill (rescues any mobile page that forces app download!)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.surfaceElevated)
                        .border(0.6.dp, palette.glassBorder, RoundedCornerShape(999.dp))
                        .applePressable(pressedScale = 0.94f) {
                            desktopMode = !desktopMode
                            val targetUrl = if (desktopMode) spec.desktopLoginUrl else spec.mobileLoginUrl
                            webViewRef?.let { wv ->
                                wv.settings.userAgentString = if (desktopMode) DESKTOP_LOGIN_UA else MOBILE_LOGIN_UA
                                wv.settings.loadWithOverviewMode = true
                                wv.settings.useWideViewPort = true
                                wv.loadUrl(targetUrl)
                            }
                            onMessage(if (desktopMode) "已切换桌面版网页（支持双指缩放）" else "已切换手机版网页")
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = spec.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (desktopMode) "桌面版" else "手机版",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                    )
                }

                LiquidGlassCircleButton(
                    onClick = { webViewRef?.reload() },
                    size = 38.dp,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }

                LiquidGlassCircleButton(
                    onClick = onDismiss,
                    size = 38.dp,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = spec.accent,
                    trackColor = palette.divider,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                )
            }

            // Full-Screen Unobstructed WebView (zero scroll/touch interception!)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            isFocusable = true
                            isFocusableInTouchMode = true
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.setSupportZoom(true)
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.userAgentString = if (desktopMode) DESKTOP_LOGIN_UA else MOBILE_LOGIN_UA
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                    // Block native app-hijack deep links so login never crashes with ERR_UNKNOWN_URL_SCHEME
                                    if (scheme != "http" && scheme != "https" && scheme != "about") {
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    runCatching { CookieManager.getInstance().flush() }
                                    if (!captured) {
                                        val found = collectCookie()
                                        if (found != null) {
                                            captured = true
                                            onCookieCaptured(found)
                                        }
                                    }
                                }
                            }
                            webViewRef = this
                            loadUrl(if (desktopMode) spec.desktopLoginUrl else spec.mobileLoginUrl)
                        }
                    },
                )
            }

            // Bottom Fixed Floating Sync Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .border(0.6.dp, palette.glassBorder)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (captured) Color(0xFF22C55E) else spec.accent),
                )
                Text(
                    text = if (captured) "已捕获登录态" else "支持双指缩放 · 页面难按可点右上切换桌面版",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                )
                Button(
                    onClick = {
                        val found = collectCookie()
                        if (found != null) {
                            captured = true
                            onCookieCaptured(found)
                        } else {
                            onMessage("暂未检测到 ${spec.platformName} 登录凭证，请先完成登录再点击同步")
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = spec.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(42.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("立即同步", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * Dedicated In-App Security Captcha Modal Dialog for QQ Music SMS verification:
 * - Loads Tencent's securityURL directly inside Ondune (never kicks the user out to an external browser!).
 * - Supports full touch/slider drag gestures and third-party cookies required by Tencent captcha.
 * - Auto-triggers [onVerified] if the captcha page completes/closes itself, or via one-tap confirm bar.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppSecurityCaptchaDialog(
    securityUrl: String,
    accent: Color,
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = OnduneColors.current
    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var triggered by remember { mutableStateOf(false) }

    fun finishVerified() {
        if (triggered) return
        triggered = true
        runCatching { CookieManager.getInstance().flush() }
        onVerified()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            runCatching { webViewRef?.stopLoading(); webViewRef?.destroy() }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassCircleButton(
                    onClick = onDismiss,
                    size = 38.dp,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "QQ 音乐应用内安全验证",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "完成下方滑块后点「已完成验证」自动重发短信",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                LiquidGlassCircleButton(
                    onClick = { webViewRef?.reload() },
                    size = 38.dp,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = accent,
                    trackColor = palette.divider,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                )
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString = MOBILE_LOGIN_UA
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onCloseWindow(window: WebView?) {
                                finishVerified()
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val next = request?.url?.toString().orEmpty()
                                if (next.isBlank()) return false
                                val lower = next.lowercase()
                                // Block hijacking into external QQ / QQMusic apps or intent schemes
                                if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                                    if (lower.contains("verify") || lower.contains("success") || lower.contains("close") || lower.contains("callback")) {
                                        finishVerified()
                                    }
                                    return true
                                }
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val lower = url.orEmpty().lowercase()
                                if (lower.contains("verify_succ") || lower.contains("verifysuccess") || lower.contains("ret=0&")) {
                                    finishVerified()
                                }
                            }
                        }
                        loadUrl(securityUrl)
                        webViewRef = this
                    }
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { finishVerified() },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "已完成安全验证，立即重发验证码",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

internal object AuthQrHelpers {
    fun generateQrBitmap(content: String, sizePx: Int = 560): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1,
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bmp
    }.getOrNull()

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, filenamePrefix: String): Boolean = runCatching {
        val name = "${filenamePrefix}_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Ondune")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)

    fun launchExternalApp(context: Context, packageName: String): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    /**
     * Expires cookies ONLY for the specified domains instead of calling CookieManager.removeAllCookies(null)
     * which previously wiped every other platform's login session!
     */
    fun clearDomainCookies(domains: List<String>) {
        runCatching {
            val cm = CookieManager.getInstance()
            domains.forEach { domain ->
                val raw = cm.getCookie(domain).orEmpty()
                raw.split(';').forEach { pair ->
                    val key = pair.substringBefore('=').trim()
                    if (key.isNotEmpty()) {
                        cm.setCookie(domain, "$key=; Max-Age=0; path=/")
                    }
                }
            }
            cm.flush()
        }
    }
}
