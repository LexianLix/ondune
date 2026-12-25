package app.ondune.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.rememberCoroutineScope
import app.ondune.music.core.data.OnduneBackupSummary
import app.ondune.music.core.data.WebDavConfig
import app.ondune.music.core.player.StreamCacheStats
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import app.ondune.music.CrashReporter
import app.ondune.music.core.player.DspTelemetry
import app.ondune.music.ui.state.DetectedClipboardCookie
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import app.ondune.music.ui.graphics.HoldToConfirmButton
import app.ondune.music.ui.graphics.LiquidOpticsToggle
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
    val netEaseState by viewModel.netEaseAuthState.collectAsStateWithLifecycle()
    val kuGouState by viewModel.kuGouAuthState.collectAsStateWithLifecycle()
    val kuWoState by viewModel.kuWoAuthState.collectAsStateWithLifecycle()
    val ximalayaState by viewModel.ximalayaAuthState.collectAsStateWithLifecycle()
    val subsonicState by viewModel.subsonicAuthState.collectAsStateWithLifecycle()
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = OnduneColors.current
    val context = LocalContext.current

    var selectedPlatform by remember { mutableIntStateOf(0) } // 0=QQ, 1=网易云, 2=酷狗, 3=酷我, 4=喜马拉雅, 5=私有云
    var loginTab by remember { mutableIntStateOf(0) } // QQ: 0=手机号, 1=扫码, 2=网页/Cookie
    var neLoginTab by remember { mutableIntStateOf(0) } // NetEase: 0=扫码(推荐), 1=手机号, 2=网页/Cookie
    var countryCode by remember { mutableStateOf("86") }
    var phoneInput by remember { mutableStateOf("") }
    var smsCodeInput by remember { mutableStateOf("") }
    var nePhoneInput by remember { mutableStateOf("") }
    var neSmsInput by remember { mutableStateOf("") }
    var cookieInput by remember { mutableStateOf("") }
    var neCookieInput by remember { mutableStateOf("") }
    var subUrl by remember { mutableStateOf("") }
    var subUser by remember { mutableStateOf("") }
    var subPass by remember { mutableStateOf("") }
    var activeWebSpec by remember { mutableStateOf<PlatformWebLoginSpec?>(null) }
    var detectedClip by remember { mutableStateOf<DetectedClipboardCookie?>(null) }

    fun readClipboardText(): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
    }

    LaunchedEffect(Unit) {
        detectedClip = viewModel.detectClipboardCredential(readClipboardText())
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.cancelActiveQr()
            viewModel.cancelNetEaseQr()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassCircleButton(onClick = onBack, size = 40.dp) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("账号中心", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text(
                        text = "本地双备份加密存储 · 自动续期保活",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
            }
        }

        // 1-Tap Smart Clipboard Credential Auto-Detect Banner
        val clipHit = detectedClip
        if (clipHit != null) {
            item("smart_clip_banner") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    accentTint = palette.accent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "检测到剪贴板中的${clipHit.label}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "点击即可直接验证并加密绑定，免手动输入",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                        Button(
                            onClick = {
                                viewModel.importDetectedCredential(clipHit) { msg ->
                                    detectedClip = null
                                    onMessage(msg)
                                }
                            },
                            enabled = !ui.busy,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("一键绑定", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Scrollable 6-Platform Liquid Glass Switcher
        item {
            val platforms = listOf(
                Triple("QQ 音乐", authState is AuthState.SignedIn, Color(0xFF10B981)),
                Triple("网易云", netEaseState is AuthState.SignedIn, Color(0xFFEF4444)),
                Triple("酷狗", kuGouState is AuthState.SignedIn, Color(0xFF3B82F6)),
                Triple("酷我", kuWoState is AuthState.SignedIn, Color(0xFFF59E0B)),
                Triple("喜马拉雅", ximalayaState is AuthState.SignedIn, Color(0xFFF97316)),
                Triple("私有云", subsonicState is AuthState.SignedIn, Color(0xFF8B5CF6)),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(platforms) { idx, (name, connected, dotColor) ->
                    val active = selectedPlatform == idx
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        accentTint = if (active) dotColor else Color.Transparent,
                        modifier = Modifier
                            .height(42.dp)
                            .applePressable(pressedScale = 0.95f) {
                                if (idx != 0) viewModel.cancelActiveQr()
                                if (idx != 1) viewModel.cancelNetEaseQr()
                                selectedPlatform = idx
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 14.dp),
                        ) {
                            if (connected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (active) palette.textPrimary else palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (selectedPlatform == 1) {
            // ---------------- NetEase Cloud Music Account Section ----------------
            if (netEaseState is AuthState.SignedIn) {
                val current = netEaseState as AuthState.SignedIn
                item {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        accentTint = Color(0xFFEF4444),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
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
                                        text = "网易云已连接 · 启动自动保活续期",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = viewModel::refreshNetEaseSession,
                                    enabled = !ui.busy,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("刷新凭据")
                                }
                                Button(
                                    onClick = {
                                        AuthQrHelpers.clearDomainCookies(listOf("https://music.163.com", "https://y.music.163.com"))
                                        viewModel.signOutNetEase()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A)),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("退出登录", color = Color.White)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceElevated)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("扫码登录", "手机号", "网页 / Cookie").forEachIndexed { idx, label ->
                            val active = neLoginTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) palette.primaryButtonBg else Color.Transparent)
                                    .applePressable(pressedScale = 0.95f) {
                                        if (idx != 0) viewModel.cancelNetEaseQr()
                                        neLoginTab = idx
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.surface)
                            .border(0.6.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (neLoginTab) {
                            // Tab 0: Native NetEase QR Login (Fastest, zero WebView wrestling!)
                            0 -> {
                                Text(
                                    text = "网易云原生扫码登录（推荐）",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "生成官方二维码，单机可一键保存至相册后跳转网易云音乐「扫一扫 → 相册」秒登，凭据稳定不易掉线。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                val neQr = ui.netEaseQrSession
                                if (neQr == null) {
                                    Button(
                                        onClick = { viewModel.startNetEaseQr { onMessage("网易云音乐已连接") } },
                                        enabled = !ui.busy,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("生成网易云登录二维码", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    val qrBitmap = remember(neQr.qrUrl) { AuthQrHelpers.generateQrBitmap(neQr.qrUrl) }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(204.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(Color.White)
                                                .padding(12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (qrBitmap != null) {
                                                Image(
                                                    bitmap = qrBitmap.asImageBitmap(),
                                                    contentDescription = "网易云登录二维码",
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                CircularProgressIndicator(color = Color(0xFFEF4444))
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (qrBitmap != null && AuthQrHelpers.saveBitmapToGallery(context, qrBitmap, "ondune_netease_qr")) {
                                                        onMessage("二维码已保存至相册 Pictures/Ondune")
                                                    } else {
                                                        onMessage("保存失败，请截图后扫码")
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("存图")
                                            }
                                            Button(
                                                onClick = {
                                                    if (qrBitmap != null) {
                                                        AuthQrHelpers.saveBitmapToGallery(context, qrBitmap, "ondune_netease_qr")
                                                    }
                                                    if (!AuthQrHelpers.launchExternalApp(context, "com.netease.cloudmusic")) {
                                                        onMessage("未检测到网易云音乐 App，请用另一台设备扫码")
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1.3f),
                                            ) {
                                                Text("存图并打开网易云", color = Color.White, maxLines = 1)
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { viewModel.pollNetEaseQrNow { onMessage("网易云音乐已连接") } },
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("我已确认")
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.startNetEaseQr { onMessage("网易云音乐已连接") } },
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("刷新二维码")
                                            }
                                        }
                                    }
                                }
                            }

                            // Tab 1: Native NetEase Phone SMS Login
                            1 -> {
                                Text(
                                    text = "网易云手机号验证码登录",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "直接调用网易云官方短信验证通道，免打开网页。如遇风控拦截可切回「扫码登录」。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                OutlinedTextField(
                                    value = nePhoneInput,
                                    onValueChange = { nePhoneInput = it.filter(Char::isDigit) },
                                    placeholder = { Text("输入网易云绑定手机号") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = neSmsInput,
                                        onValueChange = { if (it.length <= 8) neSmsInput = it.filter(Char::isDigit) },
                                        placeholder = { Text("短信验证码") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    val canSend = !ui.busy && ui.netEasePhoneCooldownSec == 0 && nePhoneInput.length >= 5
                                    OutlinedButton(
                                        onClick = { viewModel.sendNetEaseSmsCode(nePhoneInput) },
                                        enabled = canSend,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.height(54.dp),
                                    ) {
                                        Text(if (ui.netEasePhoneCooldownSec > 0) "${ui.netEasePhoneCooldownSec}s" else "获取验证码")
                                    }
                                }
                                Button(
                                    onClick = {
                                        viewModel.loginNetEaseWithSms(nePhoneInput, neSmsInput) {
                                            neSmsInput = ""
                                            onMessage("网易云音乐已连接")
                                        }
                                    },
                                    enabled = !ui.busy && nePhoneInput.length >= 5 && neSmsInput.length >= 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    if (ui.busy) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    } else {
                                        Text("验证并登录", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Tab 2: Full-Screen Official Web + Cookie Import
                            else -> {
                                Text(
                                    text = "全屏官方页 / Cookie 登录",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Button(
                                    onClick = {
                                        activeWebSpec = PlatformWebLoginSpec(
                                            platformName = "网易云音乐",
                                            accent = Color(0xFFEF4444),
                                            mobileLoginUrl = "https://music.163.com/m/login",
                                            desktopLoginUrl = "https://music.163.com/",
                                            cookieDomains = listOf("https://music.163.com", "https://y.music.163.com"),
                                            cookieMatcher = { it.contains("MUSIC_U=") },
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("打开全屏官方登录页（自动捕获）", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
                                OutlinedTextField(
                                    value = neCookieInput,
                                    onValueChange = { neCookieInput = it },
                                    placeholder = { Text("或粘贴 MUSIC_U=... 凭据") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    maxLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        val snap = neCookieInput
                                        viewModel.loginNetEaseWithCookie(snap) {
                                            neCookieInput = ""
                                            onMessage("网易云凭据导入成功")
                                        }
                                    },
                                    enabled = !ui.busy && neCookieInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                ) {
                                    Text("验证并加密保存", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        } else if (selectedPlatform == 2) {
            item {
                GenericPlatformAccountCard(
                    platformName = "酷狗音乐",
                    accent = Color(0xFF3B82F6),
                    state = kuGouState,
                    busy = ui.busy,
                    webSpec = PlatformWebLoginSpec(
                        platformName = "酷狗音乐",
                        accent = Color(0xFF3B82F6),
                        mobileLoginUrl = "https://m.kugou.com/login",
                        desktopLoginUrl = "https://www.kugou.com/",
                        cookieDomains = listOf("https://m.kugou.com", "https://www.kugou.com", "https://kugou.com"),
                        cookieMatcher = { it.contains("KugooID=") || it.contains("t=") },
                    ),
                    cookiePlaceholder = "KugooID=...; t=...",
                    hint = "点击下方按钮打开独立全屏浏览器完成登录（彻底解决手机小窗按不到的问题，支持切换桌面版与双指缩放），登录成功自动绑定。",
                    onOpenFullScreenLogin = { activeWebSpec = it },
                    onLoginCookie = { raw ->
                        viewModel.loginKuGouWithCookie(raw) { onMessage("酷狗账号已连接") }
                    },
                    onSignOut = {
                        AuthQrHelpers.clearDomainCookies(listOf("https://m.kugou.com", "https://www.kugou.com"))
                        viewModel.signOutKuGou()
                    },
                    onPasteClipboard = { readClipboardText().orEmpty() },
                )
            }
        } else if (selectedPlatform == 3) {
            item {
                GenericPlatformAccountCard(
                    platformName = "酷我音乐",
                    accent = Color(0xFFF59E0B),
                    state = kuWoState,
                    busy = ui.busy,
                    webSpec = PlatformWebLoginSpec(
                        platformName = "酷我音乐",
                        accent = Color(0xFFF59E0B),
                        mobileLoginUrl = "https://m.kuwo.cn/",
                        desktopLoginUrl = "https://www.kuwo.cn/",
                        cookieDomains = listOf("https://m.kuwo.cn", "https://www.kuwo.cn", "https://kuwo.cn"),
                        cookieMatcher = { it.contains("userid=") || it.contains("websid=") || it.contains("kw_token=") },
                        preferDesktopDefault = true,
                    ),
                    cookiePlaceholder = "userid=...; websid=...; kw_token=...",
                    hint = "已默认开启桌面版全屏登录页（避免酷我手机页诱导下载 App），支持双指缩放与 800ms 自动捕获登录态。",
                    onOpenFullScreenLogin = { activeWebSpec = it },
                    onLoginCookie = { raw ->
                        viewModel.loginKuWoWithCookie(raw) { onMessage("酷我账号已连接") }
                    },
                    onSignOut = {
                        AuthQrHelpers.clearDomainCookies(listOf("https://m.kuwo.cn", "https://www.kuwo.cn"))
                        viewModel.signOutKuWo()
                    },
                    onPasteClipboard = { readClipboardText().orEmpty() },
                )
            }
        } else if (selectedPlatform == 4) {
            item {
                GenericPlatformAccountCard(
                    platformName = "喜马拉雅",
                    accent = Color(0xFFF97316),
                    state = ximalayaState,
                    busy = ui.busy,
                    webSpec = PlatformWebLoginSpec(
                        platformName = "喜马拉雅",
                        accent = Color(0xFFF97316),
                        mobileLoginUrl = "https://m.ximalaya.com/login",
                        desktopLoginUrl = "https://www.ximalaya.com/passport/login",
                        cookieDomains = listOf("https://m.ximalaya.com", "https://www.ximalaya.com", "https://ximalaya.com"),
                        cookieMatcher = { it.contains("1&_token=") },
                    ),
                    cookiePlaceholder = "1&_token=...",
                    hint = "点击打开全屏登录页完成验证，登录成功后自动同步喜马拉雅听书已购/会员权限。",
                    onOpenFullScreenLogin = { activeWebSpec = it },
                    onLoginCookie = { raw ->
                        viewModel.loginXimalayaWithCookie(raw) { onMessage("喜马拉雅账号已连接") }
                    },
                    onSignOut = {
                        AuthQrHelpers.clearDomainCookies(listOf("https://m.ximalaya.com", "https://www.ximalaya.com"))
                        viewModel.signOutXimalaya()
                    },
                    onPasteClipboard = { readClipboardText().orEmpty() },
                )
            }
        } else if (selectedPlatform == 5) {
            // ---------------- Navidrome / OpenSubsonic Private Cloud ----------------
            item {
                if (subsonicState is AuthState.SignedIn) {
                    val current = subsonicState as AuthState.SignedIn
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        accentTint = Color(0xFF8B5CF6),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x288B5CF6)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = current.user.name,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary,
                                    )
                                    Text(
                                        text = "OpenSubsonic / Navidrome 私有云已连接 · 原生无损直出",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                    )
                                }
                            }
                            Button(
                                onClick = viewModel::signOutSubsonic,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("断开私有云连接", color = Color.White)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.surface)
                            .border(0.6.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "连接 Navidrome / OpenSubsonic",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "支持 Navidrome、Gonic、Airsonic、Jellyfin-Subsonic 等私有无损音乐库，支持局域网 HTTP 与公网 HTTPS。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                        OutlinedTextField(
                            value = subUrl,
                            onValueChange = { subUrl = it },
                            placeholder = { Text("服务器地址，如 https://music.myhost.com") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = subUser,
                            onValueChange = { subUser = it },
                            placeholder = { Text("用户名") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = subPass,
                            onValueChange = { subPass = it },
                            placeholder = { Text("密码（采用加盐 Token 验证，本地加密保存）") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                viewModel.loginSubsonic(subUrl, subUser, subPass) {
                                    subPass = ""
                                    onMessage("Navidrome 私有云已连接")
                                }
                            },
                            enabled = !ui.busy && subUrl.isNotBlank() && subUser.isNotBlank() && subPass.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            if (ui.busy) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Text("测试连接并保存", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else if (authState is AuthState.SignedIn) {
            val current = authState as AuthState.SignedIn
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = Color(0xFF10B981),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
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
                                    text = "ID: ${current.user.id} · 凭据已双备份加密保护",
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
                                onClick = {
                                    AuthQrHelpers.clearDomainCookies(listOf("https://y.qq.com", "https://qq.com"))
                                    viewModel.signOut()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF453A)),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("退出登录", color = Color.White)
                            }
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
            // QQ Music: 3-mode login switcher (手机号 / 扫码 / 网页·Cookie)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("手机号验证码", "QQ / 微信扫码", "网页 / Cookie").forEachIndexed { idx, label ->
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
                                    text = "直接向 QQ 音乐官方发送短信验证码，自动获取可长期续期的官方凭据。",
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

                                var showInAppCaptcha by remember { mutableStateOf(false) }
                                LaunchedEffect(ui.captchaSecurityUrl) {
                                    if (!ui.captchaSecurityUrl.isNullOrBlank()) {
                                        showInAppCaptcha = true
                                    }
                                }

                                if (showInAppCaptcha && !ui.captchaSecurityUrl.isNullOrBlank()) {
                                    InAppSecurityCaptchaDialog(
                                        securityUrl = ui.captchaSecurityUrl!!,
                                        accent = palette.accent,
                                        onVerified = {
                                            showInAppCaptcha = false
                                            viewModel.sendPhoneCode(phoneInput, countryCode.toIntOrNull() ?: 86)
                                        },
                                        onDismiss = { showInAppCaptcha = false },
                                    )
                                }

                                if (!ui.captchaSecurityUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { showInAppCaptcha = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("在应用内完成安全验证")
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

                            // Tab 1: QQ / WeChat QR Login (with 1-tap Save QR + Launch QQ/WeChat!)
                            1 -> {
                                Text(
                                    text = "扫码授权登录",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Text(
                                    text = "支持一键存图并直达 QQ / 微信扫一扫（相册扫码），确认后切回本页自动完成登录并支持后台自动续期。",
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
                                    val rawBitmap = remember(qr.imageBase64) {
                                        qr.imageBase64?.let { b64 ->
                                            runCatching {
                                                val clean = b64.substringAfter("base64,", b64)
                                                val bytes = Base64.decode(clean, Base64.DEFAULT)
                                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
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
                                                rawBitmap != null -> Image(bitmap = rawBitmap.asImageBitmap(), contentDescription = "登录二维码", modifier = Modifier.fillMaxSize())
                                                !qr.imageUrl.isNullOrBlank() -> OnduneArtwork(url = qr.imageUrl, contentDescription = "登录二维码", modifier = Modifier.fillMaxSize())
                                                else -> CircularProgressIndicator(color = palette.accent)
                                            }
                                        }
                                        val isWechat = qr.provider == LoginProvider.WECHAT
                                        val targetPkg = if (isWechat) "com.tencent.mm" else "com.tencent.mobileqq"
                                        val targetLabel = if (isWechat) "微信" else "QQ"
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (rawBitmap != null && AuthQrHelpers.saveBitmapToGallery(context, rawBitmap, "ondune_qq_qr")) {
                                                        onMessage("二维码已保存至相册 Pictures/Ondune")
                                                    } else {
                                                        onMessage("保存失败，请截图后扫码")
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("存图")
                                            }
                                            Button(
                                                onClick = {
                                                    if (rawBitmap != null) {
                                                        AuthQrHelpers.saveBitmapToGallery(context, rawBitmap, "ondune_qq_qr")
                                                    }
                                                    if (!AuthQrHelpers.launchExternalApp(context, targetPkg)) {
                                                        onMessage("未检测到${targetLabel}客户端，请用另一台设备扫码")
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1.3f),
                                            ) {
                                                Text("存图并打开$targetLabel", color = Color.White, maxLines = 1)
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

                            // Tab 2: Full-Screen Official Web + Manual Cookie Import
                            else -> {
                                Text(
                                    text = "全屏官方页 / 导入 Cookie",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                Button(
                                    onClick = {
                                        activeWebSpec = PlatformWebLoginSpec(
                                            platformName = "QQ 音乐",
                                            accent = Color(0xFF10B981),
                                            mobileLoginUrl = "https://y.qq.com/",
                                            desktopLoginUrl = "https://y.qq.com/",
                                            cookieDomains = listOf("https://y.qq.com", "https://qq.com"),
                                            cookieMatcher = { (it.contains("qqmusic_key=") || it.contains("qm_keyst=")) && (it.contains("uin=") || it.contains("qqmusic_uin=")) },
                                            preferDesktopDefault = true,
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("打开 QQ 音乐全屏登录页", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                HorizontalDivider(color = palette.divider, thickness = 0.5.dp)
                                Text(
                                    text = "或粘贴包含 uin / qqmusic_uin 与 qqmusic_key / qm_keyst 的 Cookie：",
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
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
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

    // Full-Screen Unobstructed Modal Browser Login Dialog
    val webSpec = activeWebSpec
    if (webSpec != null) {
        FullScreenPlatformLoginDialog(
            spec = webSpec,
            busy = ui.busy,
            onCookieCaptured = { cookie ->
                activeWebSpec = null
                when (webSpec.platformName) {
                    "QQ 音乐" -> viewModel.importCookie(cookie) { onMessage("QQ 音乐已自动连接") }
                    "网易云音乐" -> viewModel.loginNetEaseWithCookie(cookie) { onMessage("网易云账号已自动连接") }
                    "酷狗音乐" -> viewModel.loginKuGouWithCookie(cookie) { onMessage("酷狗账号已自动连接") }
                    "酷我音乐" -> viewModel.loginKuWoWithCookie(cookie) { onMessage("酷我账号已自动连接") }
                    "喜马拉雅" -> viewModel.loginXimalayaWithCookie(cookie) { onMessage("喜马拉雅账号已自动连接") }
                }
            },
            onDismiss = { activeWebSpec = null },
            onMessage = onMessage,
        )
    }
}

@Composable
private fun GenericPlatformAccountCard(
    platformName: String,
    accent: Color,
    state: AuthState,
    busy: Boolean,
    webSpec: PlatformWebLoginSpec,
    cookiePlaceholder: String,
    hint: String,
    onOpenFullScreenLogin: (PlatformWebLoginSpec) -> Unit,
    onLoginCookie: (String) -> Unit,
    onSignOut: () -> Unit,
    onPasteClipboard: () -> String,
) {
    val palette = OnduneColors.current
    var showManualCookie by remember(platformName) { mutableStateOf(false) }
    var cookieInput by remember(platformName) { mutableStateOf("") }

    if (state is AuthState.SignedIn) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            accentTint = accent,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OnduneArtwork(
                        url = state.user.avatarUrl,
                        contentDescription = state.user.name,
                        shape = CircleShape,
                        modifier = Modifier.size(54.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.user.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "${platformName}已连接 · 凭据已本地双备份加密保存",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
                HoldToConfirmButton(
                    label = "长按退出 $platformName 登录",
                    holdingLabel = "继续按住以断开 $platformName…",
                    confirmedLabel = "已安全退出",
                    onConfirmed = onSignOut,
                    dangerColor = Color(0xFFFF453A),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface)
                .border(0.6.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "登录 $platformName",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
            )
            Text(hint, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

            Button(
                onClick = { onOpenFullScreenLogin(webSpec) },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "打开 $platformName 全屏登录页",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val pasted = onPasteClipboard()
                        if (pasted.isNotBlank()) {
                            cookieInput = pasted
                            showManualCookie = true
                        } else {
                            showManualCookie = !showManualCookie
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("粘贴 Cookie 导入")
                }
            }

            if (showManualCookie) {
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = { cookieInput = it },
                    placeholder = { Text(cookiePlaceholder) },
                    visualTransformation = PasswordVisualTransformation(),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val snap = cookieInput
                        onLoginCookie(snap)
                        cookieInput = ""
                    },
                    enabled = !busy && cookieInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Text("验证并加密保存", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun UpcomingPlatformCard(
    name: String,
    status: String,
    detail: String,
    accent: Color,
) {
    val palette = OnduneColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        accentTint = accent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
            }
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    authState: AuthState,
    netEaseAuthState: AuthState = AuthState.SignedOut,
    userSettings: UserSettings,
    uiPrefs: UiPreferencesState,
    dspTelemetry: DspTelemetry,
    streamCacheStats: StreamCacheStats = StreamCacheStats(),
    webDavConfig: WebDavConfig = WebDavConfig(),
    backupBusy: Boolean = false,
    enrichingLocalAudio: Boolean = false,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onMessage: (String) -> Unit,
    onSetPreferredQuality: (AudioQuality) -> Unit,
    onSetRememberPlayback: (Boolean) -> Unit,
    onToggleLoudnessLeveling: (Boolean) -> Unit,
    onSetBluetoothLyricsEnabled: (Boolean) -> Unit = {},
    onSetStreamCacheLimitMb: (Int) -> Unit = {},
    onClearStreamCache: () -> Unit = {},
    onEnrichLocalAudio: () -> Unit = {},
    onBuildBackupJson: suspend () -> Pair<String, OnduneBackupSummary> = { "{}" to OnduneBackupSummary(0, 0, 0, 0, 0L) },
    onImportBackupJson: (String) -> Unit = {},
    onSaveWebDavConfig: (WebDavConfig) -> Unit = {},
    onUploadWebDav: (WebDavConfig) -> Unit = {},
    onRestoreWebDav: (WebDavConfig) -> Unit = {},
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
    val scope = rememberCoroutineScope()
    val hasOverlayPermission = Settings.canDrawOverlays(context)
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val ignoringBatteryOpt = remember(powerManager) {
        runCatching { powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true }.getOrDefault(false)
    }
    val appVersionLabel = remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "v${info.versionName ?: "1.0.0"}"
        }.getOrDefault("v1.0.0")
    }
    var showWebDavEditor by remember { mutableStateOf(false) }
    var davUrl by remember(webDavConfig.serverUrl) { mutableStateOf(webDavConfig.serverUrl) }
    var davUser by remember(webDavConfig.username) { mutableStateOf(webDavConfig.username) }
    var davPass by remember(webDavConfig.password) { mutableStateOf(webDavConfig.password) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val (payload, summary) = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("无法写入所选文件")
                summary
            }.onSuccess { summary ->
                onMessage("已导出备份：${summary.playlistCount} 个歌单 · ${summary.podcastCount} 个播客")
            }.onFailure { err ->
                onMessage("导出失败：${err.message ?: "请检查存储权限"}")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("无法读取备份文件")
            }.onSuccess { text ->
                onImportBackupJson(text)
            }.onFailure { err ->
                onMessage("读取失败：${err.message ?: "文件不可访问"}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Minimal Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            ) {
                LiquidGlassCircleButton(onClick = onBack, size = 40.dp) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text("设置", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
            }
        }

        // Section 1: Account Entry
        item {
            val signedIn = authState as? AuthState.SignedIn
            val neSignedIn = netEaseAuthState as? AuthState.SignedIn
            val heroUser = signedIn?.user ?: neSignedIn?.user
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .applePressable(pressedScale = 0.98f, onClick = onOpenAccount),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.accentSoft)
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (heroUser != null && !heroUser.avatarUrl.isNullOrBlank()) {
                            OnduneArtwork(
                                url = heroUser.avatarUrl,
                                contentDescription = heroUser.name,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = heroUser?.name ?: "账号中心",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
        }

        // Section 2: Playback
        item {
            SettingsGroupContainer(header = "播放") {
                SettingsRowHeader(
                    icon = Icons.Rounded.HighQuality,
                    iconBg = Color(0xFF38BDF8),
                    title = "默认音质",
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

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.Restore,
                        iconBg = Color(0xFF34D399),
                        title = "记住播放进度",
                        modifier = Modifier.weight(1f),
                    )
                    LiquidOpticsToggle(
                        checked = userSettings.rememberPlayback,
                        onCheckedChange = onSetRememberPlayback,
                        accentColor = palette.accent,
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.GraphicEq,
                        iconBg = Color(0xFF6366F1),
                        title = "智能响度均衡",
                        subtitle = "音乐 -14 / 播客听书 -16 LUFS 自动齐平",
                        modifier = Modifier.weight(1f),
                    )
                    LiquidOpticsToggle(
                        checked = dspTelemetry.loudnessLeveling,
                        onCheckedChange = onToggleLoudnessLeveling,
                        accentColor = palette.accent,
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.BluetoothAudio,
                        iconBg = Color(0xFF0EA5E9),
                        title = "蓝牙车载 / 手表歌词推送",
                        subtitle = "通过 AVRCP 实时同步滚动歌词到车机或手环",
                        modifier = Modifier.weight(1f),
                    )
                    LiquidOpticsToggle(
                        checked = uiPrefs.bluetoothLyricsEnabled,
                        onCheckedChange = onSetBluetoothLyricsEnabled,
                        accentColor = palette.accent,
                    )
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .applePressable(pressedScale = 0.98f) {
                            if (ignoringBatteryOpt) {
                                onMessage("已开启后台防杀白名单，锁屏听歌更稳定")
                            } else {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                            Uri.parse("package:${context.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                            }
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconBg = Color(0xFF22C55E),
                        title = "后台防杀保活优化",
                        subtitle = if (ignoringBatteryOpt) "已加入电池白名单 · 后台稳如磐石" else "点击授予忽略电池优化，防止锁屏断流",
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
        }

        // Section 2.5: Smart Stream Cache, Local Enrichment & Zero-Loss Backup / WebDAV
        item {
            val usedMb = streamCacheStats.usedBytes / (1024f * 1024f)
            val limitMb = (streamCacheStats.limitBytes / (1024L * 1024L)).toInt()
            SettingsGroupContainer(header = "缓存、本地曲库与云端备份") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.Storage,
                        iconBg = Color(0xFF8B5CF6),
                        title = "边听边存 (LRU 智能缓存)",
                        subtitle = String.format(Locale.US, "已缓存 %.1f MB · %d 首（地铁弱网秒开）", usedMb, streamCacheStats.fileCount),
                        modifier = Modifier.weight(1f),
                    )
                    if (streamCacheStats.fileCount > 0) {
                        TextButton(
                            onClick = onClearStreamCache,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("清空")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0 to "关闭", 512 to "512M", 1024 to "1 GB", 2048 to "2 GB").forEach { (mb, label) ->
                        SettingsSegmentChip(
                            label = label,
                            selected = limitMb == mb,
                            onClick = { onSetStreamCacheLimitMb(mb) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .applePressable(pressedScale = 0.98f) { if (!enrichingLocalAudio) onEnrichLocalAudio() }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.AutoFixHigh,
                        iconBg = Color(0xFFF59E0B),
                        title = "自动补全本地歌曲封面与歌词",
                        subtitle = if (enrichingLocalAudio) "正在智能匹配高清封面与同步歌词…" else "为本地 FLAC / MP3 匹配高清封面与 LRC 歌词",
                        modifier = Modifier.weight(1f),
                    )
                    if (enrichingLocalAudio) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = palette.accent)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                SettingsRowHeader(
                    icon = Icons.Rounded.SaveAlt,
                    iconBg = Color(0xFF14B8A6),
                    title = "零丢失 .ondune 数据备份",
                    subtitle = "完整备份自建歌单、播客订阅、听书进度、EQ 与设备音效",
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            exportBackupLauncher.launch("ondune-backup-$stamp.ondune")
                        },
                        enabled = !backupBusy,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出备份")
                    }
                    OutlinedButton(
                        onClick = { importBackupLauncher.launch(arrayOf("*/*")) },
                        enabled = !backupBusy,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导入恢复")
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .applePressable(pressedScale = 0.98f) { showWebDavEditor = !showWebDavEditor }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.CloudQueue,
                        iconBg = Color(0xFF3B82F6),
                        title = "WebDAV 云端同步",
                        subtitle = if (webDavConfig.isConfigured) "已配置 · 支持坚果云 / Alist / Nextcloud" else "点击配置个人网盘，换机一键还原",
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (showWebDavEditor) "收起" else "配置",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                    )
                }

                if (showWebDavEditor) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = davUrl,
                            onValueChange = { davUrl = it },
                            placeholder = { Text("https://dav.jianguoyun.com/dav/") },
                            label = { Text("WebDAV 服务器地址") },
                            singleLine = true,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = davUser,
                            onValueChange = { davUser = it },
                            label = { Text("账号 / 邮箱") },
                            singleLine = true,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = davPass,
                            onValueChange = { davPass = it },
                            label = { Text("应用专用密码（加密存储）") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val draft = WebDavConfig(serverUrl = davUrl.trim(), username = davUser.trim(), password = davPass)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onUploadWebDav(draft) },
                                enabled = !backupBusy && draft.isConfigured,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("上传云端", color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { onRestoreWebDav(draft) },
                                enabled = !backupBusy && draft.isConfigured,
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("云端恢复")
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Desktop Lyrics (sub-options hidden until toggled on!)
        item {
            SettingsGroupContainer(header = "桌面歌词") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SettingsRowHeader(
                        icon = Icons.Rounded.Subtitles,
                        iconBg = Color(0xFF06B6D4),
                        title = "开启桌面悬浮歌词",
                        modifier = Modifier.weight(1f),
                    )
                    LiquidOpticsToggle(
                        checked = uiPrefs.desktopLyricsEnabled && hasOverlayPermission,
                        onCheckedChange = { enable ->
                            if (enable && !Settings.canDrawOverlays(context)) {
                                onMessage("请先授予悬浮窗权限")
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
                        accentColor = palette.accent,
                    )
                }

                if (uiPrefs.desktopLyricsEnabled && hasOverlayPermission) {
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
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(14.5f to "小", 16.5f to "中", 19.0f to "大").forEach { (sp, label) ->
                            SettingsSegmentChip(
                                label = label,
                                selected = kotlin.math.abs(uiPrefs.desktopLyricsFontSp - sp) < 0.6f,
                                onClick = { onSetDesktopLyricsFontSp(sp) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("锁定防误触", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        LiquidOpticsToggle(
                            checked = uiPrefs.desktopLyricsLocked,
                            onCheckedChange = onSetDesktopLyricsLocked,
                            accentColor = palette.accent,
                        )
                    }
                }
            }
        }

        // Section 4: Appearance (Theme + App Icon)
        item {
            SettingsGroupContainer(header = "外观") {
                SettingsRowHeader(
                    icon = Icons.Rounded.Palette,
                    iconBg = Color(0xFFFB7185),
                    title = "界面主题",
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

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider, thickness = 0.6.dp)
                Spacer(Modifier.height(14.dp))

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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when (style) {
                                            AppIconStyle.AURORA -> Brush.linearGradient(listOf(Color(0xFFE5384F), Color(0xFF5A1634)))
                                            AppIconStyle.OBSIDIAN -> Brush.linearGradient(listOf(Color(0xFF1A1C24), Color(0xFF0A0B0F)))
                                            AppIconStyle.OPAL -> Brush.linearGradient(listOf(Color(0xFFF6F5F2), Color(0xFFE5E3DC)))
                                        }
                                    ),
                            ) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = style.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (style == AppIconStyle.AURORA) 4.dp else 0.dp)
                                        .clip(RoundedCornerShape(if (style == AppIconStyle.AURORA) 11.dp else 14.dp)),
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
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.accent else palette.textPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Section 5: Updates & Version
        item {
            SettingsGroupContainer(header = "关于") {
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
                        title = "检查更新",
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$appVersionLabel 稳定版",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textTertiary)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupContainer(
    header: String,
    content: @Composable () -> Unit,
) {
    val palette = OnduneColors.current
    val groupShape = RoundedCornerShape(18.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = header,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textSecondary,
            modifier = Modifier.padding(start = 6.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(groupShape)
                .background(palette.surface)
                .border(0.6.dp, palette.divider, groupShape),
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
        // Unified monochrome architectural hardware icon well (eliminates 8-color rainbow clutter!)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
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
