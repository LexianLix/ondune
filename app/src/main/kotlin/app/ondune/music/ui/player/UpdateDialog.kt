package app.ondune.music.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ondune.music.ui.theme.OnduneColors
import app.ondune.music.update.ReleaseUpdateInfo
import app.ondune.music.update.UpdateUiState
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: UpdateUiState,
    onStartDownload: (ReleaseUpdateInfo) -> Unit,
    onInstallReady: (java.io.File) -> Unit,
    onIgnoreVersion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = OnduneColors.current
    when (state) {
        UpdateUiState.Idle -> return
        UpdateUiState.Checking -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.surface,
                title = { Text("正在检查更新…", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("正在连接 GitHub Releases 获取最新版本信息", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)), color = palette.accent)
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text("取消") }
                },
            )
        }
        is UpdateUiState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.surface,
                title = { Text("已是最新版本", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("当前安装版本 v${state.currentVersion} 已是最新。", color = palette.textSecondary) },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("知道了", color = Color.White) }
                },
            )
        }
        is UpdateUiState.Available -> {
            val info = state.info
            val sizeMb = if (info.apkSizeBytes > 0) String.format(Locale.US, "%.2f MB", info.apkSizeBytes / (1024f * 1024f)) else "未知大小"
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.surface,
                title = {
                    Column {
                        Text("发现新版本 ${info.tagName}", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Text("安装包大小：$sizeMb · 支持覆盖安装保留数据", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = info.changelog.ifBlank { "包含全新视觉打磨、交互动效升级与稳定性优化。" },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { onIgnoreVersion(info.versionName) }) {
                            Text("忽略此版", color = palette.textTertiary)
                        }
                        TextButton(onClick = onDismiss) {
                            Text("稍后", color = palette.textSecondary)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onStartDownload(info) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("立即更新", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
            )
        }
        is UpdateUiState.Downloading -> {
            val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
            val dlMb = String.format(Locale.US, "%.2f", state.downloadedBytes / (1024f * 1024f))
            val totMb = if (state.totalBytes > 0) String.format(Locale.US, "%.2f MB", state.totalBytes / (1024f * 1024f)) else ""
            AlertDialog(
                onDismissRequest = {},
                containerColor = palette.surface,
                title = { Text("正在下载 ${state.info.tagName}", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                            color = palette.accent,
                        )
                        Text(
                            text = "已下载 $dlMb MB / $totMb ($pct%) · 自动启用镜像加速",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                        )
                    }
                },
                confirmButton = {},
            )
        }
        is UpdateUiState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.surface,
                title = { Text("安装包已就绪", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        text = "${state.info.tagName} 下载并校验完成，点击立即拉起系统安装器完成覆盖升级。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("稍后安装") }
                },
                confirmButton = {
                    Button(
                        onClick = { onInstallReady(state.apkFile) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("立即安装", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
            )
        }
        is UpdateUiState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = palette.surface,
                title = { Text("在线更新提示", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(state.message, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary) },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("关闭") }
                },
                confirmButton = {
                    val info = state.info
                    if (info != null) {
                        Button(
                            onClick = { onStartDownload(info) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("重试下载", color = Color.White) }
                    }
                },
            )
        }
    }
}
