package app.ondune.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import app.ondune.music.CrashReporter
import app.ondune.music.core.player.DspTelemetry
import app.ondune.music.ui.theme.DesktopLyricsStyle
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.ui.graphics.vector.ImageVector
import app.ondune.music.ui.graphics.LiquidGlassCircleButton
import app.ondune.music.ui.graphics.LiquidGlassSurface
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ondune.music.R
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.LoginProvider
import app.ondune.music.core.model.MockDataMode
import app.ondune.music.core.model.UserSettings
import app.ondune.music.ui.graphics.OnduneArtwork
import app.ondune.music.ui.state.AuthViewModel
import app.ondune.music.ui.theme.AppIconStyle
import app.ondune.music.ui.theme.AppThemeMode
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.ui.theme.UiPreferencesState
import app.ondune.music.ui.theme.applePressable
import app.ondune.music.ui.theme.shortLabel

@Composable
fun AccountScreen(
    viewModel: AuthViewModel,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val context = LocalContext.current

    var loginTab by remember { mutableIntStateOf(0) } // 0 = 手机号, 1 = 扫码, 2 = Cookie
    var countryCode by remember { mutableStateOf("86") }
    var phoneInput by remember { mutableStateOf("") }
    var smsCodeInput by remember { mutableStateOf("") }
    var cookieInput by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { viewModel.cancelActiveQr() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassCircleButton(onClick = onBack, size = 40.dp) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("账号与授权", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text("凭据仅使用 Android Keystore 本地加密保存", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }

        // Signed-In Card
        if (authState is AuthState.SignedIn) {
            val current = authState as AuthState.SignedIn
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.surface)
                        .border(0.6.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OnduneArtwork(
                            url = current.user.avatarUrl,
                            contentDescription = current.user.name,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.user.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "ID: ${current.user.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = viewModel::refreshSession,
                            enabled = !ui.busy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("刷新凭据")
                        }
                        Button(
                            onClick = viewModel::signOut,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("退出登录", color = Color.White)
                        }
                    }
                }
            }
        } else if (authState == AuthState.Loading) {
            item {
                Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
        } else {
            // Clean 3-mode login switcher (手机号 / 扫码 / Cookie)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("手机号验证码", "QQ / 微信扫码", "Cookie").forEachIndexed { idx, label ->
                        val active = loginTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.primaryButtonBg else Color.Transparent)
                                .applePressable(pressedScale = 0.95f) {
                                    if (idx != 1) viewModel.cancelActiveQr()
                                    loginTab = idx
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) palette.primaryButtonFg else palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            item {
                AnimatedContent(
                    targetState = loginTab,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "loginTabContent",
                ) { tab ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.surface)
                            .border(0.6.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (tab) {
                            // Tab 0: Phone SMS Verification Code Login
                            0 -> {
                                Text(
                                    text = "手机号验证码登录",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "直接向 QQ 音乐官方发送短信验证码，登录绑定该手机号的账号。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = countryCode,
                                        onValueChange = { if (it.length <= 4) countryCode = it.filter(Char::isDigit) },
                                        prefix = { Text("+") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.width(86.dp),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    OutlinedTextField(
                                        value = phoneInput,
                                        onValueChange = { phoneInput = it.filter(Char::isDigit) },
                                        placeholder = { Text("输入手机号") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = smsCodeInput,
                                        onValueChange = { if (it.length <= 8) smsCodeInput = it.filter(Char::isDigit) },
                                        placeholder = { Text("输入短信验证码") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    val canSend = !ui.busy && ui.phoneCooldownSec == 0 && phoneInput.length >= 5
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.sendPhoneCode(phoneInput, countryCode.toIntOrNull() ?: 86)
                                        },
                                        enabled = canSend,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.height(54.dp),
                                    ) {
                                        Text(
                                            text = if (ui.phoneCooldownSec > 0) "${ui.phoneCooldownSec}s" else "获取验证码",
                                            maxLines = 1,
                                        )
                                    }
                                }

                                if (!ui.captchaSecurityUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ui.captchaSecurityUrl)))
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("在浏览器中完成安全验证")
                                    }
                                }

                                Button(
                                    onClick = {
                                        viewModel.loginWithPhone(phoneInput, smsCodeInput) {
                                            smsCodeInput = ""
                                            onMessage("手机号登录成功")
                                        }
                                    },
                                    enabled = !ui.busy && phoneInput.length >= 5 && smsCodeInput.length >= 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    if (ui.busy) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    } else {
                                        Text("登录", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }

                            // Tab 1: QQ / WeChat QR Login
                            1 -> {
                                Text(
                                    text = "扫码授权登录",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "切到 QQ / 微信扫码确认后切回本页，会自动重连并完成登录。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { viewModel.startQrLogin(LoginProvider.QQ) },
                                        enabled = !ui.busy,
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(46.dp),
                                    ) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("QQ 扫码", color = Color.White)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.startQrLogin(LoginProvider.WECHAT) },
                                        enabled = !ui.busy,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(46.dp),
                                    ) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("微信扫码")
                                    }
                                }

                                val qr = ui.qrSession
                                if (qr != null) {
                                    val bitmap = remember(qr.imageBase64) {
                                        qr.imageBase64?.let { b64 ->
                                            runCatching {
                                                val clean = b64.substringAfter("base64,", b64)
                                                val bytes = Base64.decode(clean, Base64.DEFAULT)
                                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                            }.getOrNull()
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(204.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color.White)
                                                .padding(12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            when {
                                                bitmap != null -> Image(bitmap = bitmap, contentDescription = "登录二维码", modifier = Modifier.fillMaxSize())
                                                !qr.imageUrl.isNullOrBlank() -> OnduneArtwork(url = qr.imageUrl, contentDescription = "登录二维码", modifier = Modifier.fillMaxSize())
                                                else -> CircularProgressIndicator(color = palette.accent)
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(onClick = viewModel::pollNow, shape = RoundedCornerShape(12.dp)) {
                                                Text("我已扫码，立即刷新")
                                            }
                                            OutlinedButton(onClick = viewModel::cancelActiveQr, shape = RoundedCornerShape(12.dp)) {
                                                Text("取消")
                                            }
                                        }
                                    }
                                }
                            }

                            // Tab 2: Manual Cookie Import
                            else -> {
                                Text(
                                    text = "导入本人 Cookie",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "粘贴包含 uin / qqmusic_uin 与 qqmusic_key / qm_keyst 的 Cookie，全程掩码处理且不入日志。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                OutlinedTextField(
                                    value = cookieInput,
                                    onValueChange = { cookieInput = it },
                                    placeholder = { Text("uin=...; qqmusic_key=...") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    maxLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        val snapshot = cookieInput
                                        viewModel.importCookie(snapshot) {
                                            cookieInput = ""
                                            onMessage("Cookie 导入成功")
                                        }
                                    },
                                    enabled = !ui.busy && cookieInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text("验证并加密保存", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Status / Error Banner
        if (!ui.error.isNullOrBlank() || !ui.statusText.isNullOrBlank()) {
            item {
                val isErr = !ui.error.isNullOrBlank()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isErr) Color(0x28FF453A) else palette.accentSoft)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = ui.error ?: ui.statusText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isErr) Color(0xFFFF5E57) else palette.textPrimary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    authState: AuthState,
    userSettings: UserSettings,
    uiPrefs: UiPreferencesState,
    dspTelemetry: DspTelemetry,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onMessage: (String) -> Unit,
    onSetPreferredQuality: (AudioQuality) -> Unit,
    onSetRememberPlayback: (Boolean) -> Unit,
    onToggleLoudnessLeveling: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetMotionQuality: (MotionQuality) -> Unit,
    onSetLyricAlign: (LyricAlignMode) -> Unit,
    onSetLyricFontScale: (LyricFontScale) -> Unit,
    onSetIconStyle: (AppIconStyle) -> Unit,
    onSetDesktopLyricsEnabled: (Boolean) -> Unit,
    onSetDesktopLyricsLocked: (Boolean) -> Unit,
    onSetDesktopLyricsDualLine: (Boolean) -> Unit,
    onSetDesktopLyricsShowInApp: (Boolean) -> Unit,
    onSetDesktopLyricsStyle: (DesktopLyricsStyle) -> Unit,
    onSetDesktopLyricsFontSp: (Float) -> Unit,
    onPreviewDesktopLyrics: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
) {
    val palette = OnduneColors.current
    val context = LocalContext.current
    var showCrashDialog by remember { mutableStateOf(false) }
    var lastCrashText by remember { mutableStateOf(CrashReporter.readLastCrash(context)) }
    val hasOverlayPermission = Settings.canDrawOverlays(context)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Liquid Glass Header Bar
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            ) {
                LiquidGlassCircleButton(onClick = onBack, size = 40.dp) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("设置", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                    Text("外观、音质与液态玻璃体验", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }

        // Section 1: Liquid Glass Account Hero Banner
        item {
            val signedIn = authState as? AuthState.SignedIn
            LiquidGlassSurface(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .applePressable(pressedScale = 0.98f, onClick = onOpenAccount),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(palette.accentSoft)
                            .border(1.2.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (signedIn != null && !signedIn.user.avatarUrl.isNullOrBlank()) {
                            OnduneArtwork(
                                url = signedIn.user.avatarUrl,
                                contentDescription = signedIn.user.name,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent, modifier = Modifier.size(26.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = signedIn?.user?.name ?: "登录 QQ 音乐账号",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (signedIn != null) "已连接 · 点击管理或同步资料" else "支持手机号验证码、QQ/微信扫码与 Cookie",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
        }

        // Section 2: Audio & Playback Group
        item {
            SettingsGroupContainer(header = "播放与音质") {
                SettingsRowHeader(
                    icon = Icons.Rounded.HighQuality,
                    iconBg = Color(0xFF38BDF8),
                    title = "默认偏好音质",
                    subtitle = "当前：${userSettings.preferredQuality.shortLabel}（遵循账号真实权益）",
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioQuality.entries.forEach { q ->
                        SettingsSegmentChip(
                            label = q.shortLabel,
                            selected = userSettings.preferredQuality == q,
                            onClick = { onSetPreferredQuality(q) },
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.Restore,
                        iconBg = Color(0xFF34D399),
                        title = "记住播放进度",
                        subtitle = "重新打开时从上次停留处续播",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = userSettings.rememberPlayback,
                        onCheckedChange = onSetRememberPlayback,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.GraphicEq,
                        iconBg = Color(0xFF6366F1),
                        title = "32-bit DSP 智能响度均衡",
                        subtitle = if (dspTelemetry.loudnessLeveling) {
                            "ITU-R BS.1770-4 (-14 LUFS) · 透明软限幅防削波"
                        } else {
                            "自动平衡曲目音量落差（关闭时平直原声 Bit-Perfect）"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = dspTelemetry.loudnessLeveling,
                        onCheckedChange = onToggleLoudnessLeveling,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                    )
                }
            }
        }

        // Section 2.5: Native Desktop Floating Lyrics
        item {
            SettingsGroupContainer(header = "原生桌面悬浮歌词") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.Subtitles,
                        iconBg = Color(0xFF06B6D4),
                        title = "开启桌面悬浮歌词",
                        subtitle = if (hasOverlayPermission) {
                            "退后台与锁屏原生直驱同步 · 拖动调节高度"
                        } else {
                            "需要先授予系统「悬浮窗 / 显示在其他应用上层」权限"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = uiPrefs.desktopLyricsEnabled && hasOverlayPermission,
                        onCheckedChange = { enable ->
                            if (enable && !Settings.canDrawOverlays(context)) {
                                onMessage("请在系统页中允许音潋「显示在其他应用上层」")
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            } else {
                                onSetDesktopLyricsEnabled(enable)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                    )
                }

                if (!hasOverlayPermission) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("前往授予悬浮窗权限")
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DesktopLyricsStyle.entries.forEach { st ->
                            SettingsSegmentChip(
                                label = st.label,
                                selected = uiPrefs.desktopLyricsStyle == st,
                                onClick = { onSetDesktopLyricsStyle(st) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        SettingsSegmentChip(
                            label = "立即预览",
                            selected = false,
                            onClick = onPreviewDesktopLyrics,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(14.5f to "小字", 16.5f to "标准", 19.0f to "大字").forEach { (sp, label) ->
                            SettingsSegmentChip(
                                label = label,
                                selected = kotlin.math.abs(uiPrefs.desktopLyricsFontSp - sp) < 0.6f,
                                onClick = { onSetDesktopLyricsFontSp(sp) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("显示双行 / 翻译歌词", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Switch(
                            checked = uiPrefs.desktopLyricsDualLine,
                            onCheckedChange = onSetDesktopLyricsDualLine,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("触摸穿透锁定", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("锁定后防误触，可从通知栏一键解锁", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(
                            checked = uiPrefs.desktopLyricsLocked,
                            onCheckedChange = onSetDesktopLyricsLocked,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("应用内也显示桌面歌词", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Switch(
                            checked = uiPrefs.desktopLyricsShowInApp,
                            onCheckedChange = onSetDesktopLyricsShowInApp,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
                        )
                    }
                }
            }
        }

        // Section 3: Appearance & Liquid Glass Motion
        item {
            SettingsGroupContainer(header = "外观与液态玻璃") {
                SettingsRowHeader(
                    icon = Icons.Rounded.Palette,
                    iconBg = Color(0xFFFB7185),
                    title = "界面主题",
                    subtitle = "切换浅色、深色或跟随系统",
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppThemeMode.entries.forEach { mode ->
                        SettingsSegmentChip(
                            label = mode.label,
                            selected = uiPrefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

                SettingsRowHeader(
                    icon = Icons.Rounded.AutoAwesome,
                    iconBg = Color(0xFFF59E0B),
                    title = "流光动效与模糊等级",
                    subtitle = uiPrefs.motionQuality.subtitle,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MotionQuality.entries.forEach { mq ->
                        SettingsSegmentChip(
                            label = mq.label,
                            selected = uiPrefs.motionQuality == mq,
                            onClick = { onSetMotionQuality(mq) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

                SettingsRowHeader(
                    icon = Icons.Rounded.FormatQuote,
                    iconBg = Color(0xFFEC4899),
                    title = "歌词排版与字号",
                    subtitle = "对齐：${uiPrefs.lyricAlign.label} · 字号：${uiPrefs.lyricFontScale.label}",
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LyricAlignMode.entries.forEach { align ->
                        SettingsSegmentChip(
                            label = align.label,
                            selected = uiPrefs.lyricAlign == align,
                            onClick = { onSetLyricAlign(align) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    LyricFontScale.entries.forEach { fs ->
                        SettingsSegmentChip(
                            label = fs.label,
                            selected = uiPrefs.lyricFontScale == fs,
                            onClick = { onSetLyricFontScale(fs) },
                        )
                    }
                }
            }
        }

        // Section 4: Custom Desktop Icons
        item {
            SettingsGroupContainer(header = "高定桌面图标") {
                Text(
                    text = "三款 Ondune 专属图标自由切换，返回桌面即生效",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppIconStyle.entries.forEach { style ->
                        val selected = uiPrefs.iconStyle == style
                        val resId = when (style) {
                            AppIconStyle.AURORA -> R.drawable.ic_ondune_aurora_art
                            AppIconStyle.OBSIDIAN -> R.drawable.ic_ondune_obsidian_art
                            AppIconStyle.OPAL -> R.drawable.ic_ondune_opal_art
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) palette.accentSoft else palette.surfaceElevated.copy(alpha = 0.55f))
                                .border(
                                    width = if (selected) 1.5.dp else 0.6.dp,
                                    color = if (selected) palette.accent else palette.glassBorder,
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .applePressable(pressedScale = 0.94f) { onSetIconStyle(style) }
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = style.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "已选",
                                        tint = palette.accent,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) palette.accent else palette.textPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Section 5: Updates, Diagnostics & About Ondune Card
        item {
            SettingsGroupContainer(header = "更新、诊断与关于") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .applePressable(pressedScale = 0.98f, onClick = onCheckForUpdates)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.SystemUpdate,
                        iconBg = Color(0xFF10B981),
                        title = "检查在线更新",
                        subtitle = "直连 GitHub Releases · 镜像加速一键覆盖安装",
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .applePressable(pressedScale = 0.98f) {
                            lastCrashText = CrashReporter.readLastCrash(context)
                            showCrashDialog = true
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.BugReport,
                        iconBg = Color(0xFFEF4444),
                        title = "查看上次崩溃日志",
                        subtitle = if (lastCrashText != null) "检测到本地异常记录 · 点击查看或复制" else "运行稳定，暂无崩溃记录",
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Ondune · 音潋  v0.6.0-alpha.1",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "纯原生 Kotlin · Jetpack Compose · True Liquid Glass · Media3",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }

    if (showCrashDialog) {
        AlertDialog(
            onDismissRequest = { showCrashDialog = false },
            title = { Text("本地崩溃诊断日志") },
            text = {
                val text = lastCrashText
                if (text.isNullOrBlank()) {
                    Text("目前没有记录到崩溃日志。")
                } else {
                    Column(modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState())) {
                        Text(text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                if (!lastCrashText.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Ondune Crash Log", lastCrashText))
                            onMessage("已复制崩溃日志到剪贴板")
                            showCrashDialog = false
                        },
                    ) { Text("复制日志") }
                } else {
                    TextButton(onClick = { showCrashDialog = false }) { Text("关闭") }
                }
            },
            dismissButton = {
                if (!lastCrashText.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            CrashReporter.clearLastCrash(context)
                            lastCrashText = null
                            showCrashDialog = false
                            onMessage("已清除崩溃日志")
                        },
                    ) { Text("清除") }
                }
            },
        )
    }
}

@Composable
private fun SettingsGroupContainer(
    header: String,
    content: @Composable () -> Unit,
) {
    val palette = OnduneColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = header,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textSecondary,
            modifier = Modifier.padding(start = 6.dp),
        )
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRowHeader(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg.copy(alpha = if (palette.isDark) 0.24f else 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconBg, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun SettingsSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = OnduneColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) palette.primaryButtonBg else palette.surfaceElevated.copy(alpha = 0.65f))
            .border(
                width = 0.6.dp,
                color = if (selected) Color.Transparent else palette.glassBorder,
                shape = RoundedCornerShape(13.dp),
            )
            .applePressable(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.primaryButtonFg else palette.textPrimary,
            maxLines = 1,
        )
    }
}
