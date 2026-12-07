package app.ondune.music.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val changelog: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val info: ReleaseUpdateInfo) : UpdateUiState
    data class Downloading(
        val info: ReleaseUpdateInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateUiState
    data class ReadyToInstall(val info: ReleaseUpdateInfo, val apkFile: File) : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Error(val message: String, val info: ReleaseUpdateInfo? = null) : UpdateUiState
}

/**
 * In-app online updater querying GitHub Releases for `LexianLix/ondune`:
 * - SemVer 2.0 comparison supporting prereleases (`0.6.0-alpha.2 > 0.6.0-alpha.1`, `0.6.0 > 0.6.0-alpha.9`)
 * - Multi-mirror APK download fallback for reliable mainland China download speeds
 * - ZIP/APK magic header integrity check + FileProvider one-tap native package installer launch
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    baseClient: OkHttpClient,
) {
    companion object {
        private const val EDGE_RELEASE_API = "https://myhexu.xyz/api/release/ondune"
        private const val REPO_API = "https://api.github.com/repos/LexianLix/ondune/releases?per_page=10"
        private const val OWN_EDGE_APK_URL = "https://myhexu.xyz/dl/ondune"
        private val DOWNLOAD_MIRRORS = listOf(
            "https://ghfast.top/",
            "https://gh-proxy.com/",
            "", // Direct GitHub fallback
        )
    }

    private val prefs = context.getSharedPreferences("ondune_update_prefs", Context.MODE_PRIVATE)
    private val http = baseClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun currentVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "0.10.0-beta.1" }

    fun dismissDialog() {
        if (_state.value !is UpdateUiState.Downloading) {
            _state.value = UpdateUiState.Idle
        }
    }

    fun ignoreVersion(versionName: String) {
        prefs.edit().putString("ignored_version", versionName).apply()
        _state.value = UpdateUiState.Idle
    }

    suspend fun checkForUpdates(silent: Boolean) = withContext(Dispatchers.IO) {
        if (_state.value is UpdateUiState.Downloading) return@withContext
        if (!silent) {
            _state.value = UpdateUiState.Checking
        }
        val current = currentVersionName()
        val ignored = prefs.getString("ignored_version", null)

        val result = runCatching {
            var lastErr: Throwable? = null
            var best: ReleaseUpdateInfo? = null
            for (apiUrl in listOf(EDGE_RELEASE_API, REPO_API)) {
                val attempt = runCatching {
                    val req = Request.Builder()
                        .url(apiUrl)
                        .header("Accept", "application/vnd.github+json, application/json")
                        .header("User-Agent", "Ondune-Android/$current")
                        .build()
                    http.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("更新接口返回 HTTP ${resp.code}")
                        val body = resp.body?.string().orEmpty().trim()
                        val array = if (body.startsWith("[")) JSONArray(body) else JSONArray().apply { put(org.json.JSONObject(body)) }
                        parseBestRelease(array)
                    }
                }
                val parsed = attempt.getOrNull()
                if (parsed != null) {
                    best = parsed
                    break
                }
                lastErr = attempt.exceptionOrNull()
            }
            best ?: throw (lastErr ?: IllegalStateException("未找到可用版本"))
        }

        result.onSuccess { latest ->
            if (latest != null && compareSemVer(latest.versionName, current) > 0) {
                if (silent && ignored == latest.versionName) {
                    return@onSuccess
                }
                _state.value = UpdateUiState.Available(latest)
            } else if (!silent) {
                _state.value = UpdateUiState.UpToDate(current)
            }
        }.onFailure { err ->
            if (!silent) {
                _state.value = UpdateUiState.Error(
                    message = "检查更新失败：${err.message ?: "网络连接超时"}",
                )
            }
        }
    }

    suspend fun downloadAndInstall(info: ReleaseUpdateInfo) = withContext(Dispatchers.IO) {
        if (_state.value is UpdateUiState.Downloading) return@withContext
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean stale APKs before downloading
        updatesDir.listFiles()?.forEach { old -> if (old.name.endsWith(".apk")) old.delete() }
        val targetFile = File(updatesDir, info.apkName.ifBlank { "Ondune-${info.tagName}.apk" })
        val partFile = File(updatesDir, "${targetFile.name}.part")

        var lastError: String? = null
        var success = false

        val candidateUrls = buildList {
            add("$OWN_EDGE_APK_URL?tag=${Uri.encode(info.tagName)}")
            DOWNLOAD_MIRRORS.forEach { prefix ->
                add(if (prefix.isEmpty()) info.apkUrl else prefix + info.apkUrl)
            }
        }

        for (url in candidateUrls) {
            _state.value = UpdateUiState.Downloading(info, 0f, 0L, info.apkSizeBytes)
            val attempt = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Ondune-Android/${currentVersionName()}")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val ctype = resp.header("Content-Type").orEmpty().lowercase()
                    if (ctype.contains("text/html") || ctype.contains("application/json")) {
                        error("镜像返回非安装包响应 ($ctype)")
                    }
                    val body = resp.body ?: error("空响应体")
                    val total = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                    var downloaded = 0L
                    var lastEmit = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read < 0) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 120L) {
                                    lastEmit = now
                                    val prog = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f) else 0f
                                    _state.value = UpdateUiState.Downloading(info, prog, downloaded, total)
                                }
                            }
                            output.flush()
                        }
                    }
                }
                // Verify valid APK (ZIP magic header "PK" and size > 1MB)
                if (!partFile.exists() || partFile.length() < 1_000_000L) {
                    error("安装包不完整")
                }
                val header = ByteArray(2)
                partFile.inputStream().use { it.read(header) }
                if (header[0] != 'P'.code.toByte() || header[1] != 'K'.code.toByte()) {
                    error("镜像返回非有效 APK 文件")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
            }
            if (attempt.isSuccess) {
                success = true
                break
            } else {
                partFile.delete()
                lastError = attempt.exceptionOrNull()?.message
            }
        }

        if (success) {
            _state.value = UpdateUiState.ReadyToInstall(info, targetFile)
            withContext(Dispatchers.Main) {
                launchPackageInstaller(targetFile)
            }
        } else {
            _state.value = UpdateUiState.Error(
                message = "下载失败（已尝试多路镜像）：${lastError ?: "网络异常"}",
                info = info,
            )
        }
    }

    fun launchPackageInstaller(apkFile: File) {
        if (!apkFile.exists()) return
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(permIntent) }
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(installIntent) }
    }

    private fun parseBestRelease(releases: JSONArray): ReleaseUpdateInfo? {
        var best: ReleaseUpdateInfo? = null
        for (i in 0 until releases.length()) {
            val obj = releases.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            val tag = obj.optString("tag_name", "").trim()
            if (tag.isBlank()) continue
            val ver = tag.removePrefix("v").removePrefix("V")
            val assets = obj.optJSONArray("assets") ?: continue
            var apkAsset: org.json.JSONObject? = null
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                if (a.optString("name", "").endsWith(".apk", ignoreCase = true)) {
                    apkAsset = a
                    break
                }
            }
            if (apkAsset == null) continue

            val candidate = ReleaseUpdateInfo(
                tagName = tag,
                versionName = ver,
                title = obj.optString("name", "").ifBlank { tag },
                changelog = obj.optString("body", "").trim(),
                apkUrl = apkAsset.optString("browser_download_url", ""),
                apkName = apkAsset.optString("name", ""),
                apkSizeBytes = apkAsset.optLong("size", 0L),
                htmlUrl = obj.optString("html_url", ""),
            )
            if (candidate.apkUrl.isBlank()) continue
            if (best == null || compareSemVer(candidate.versionName, best.versionName) > 0) {
                best = candidate
            }
        }
        return best
    }
}

/**
 * Full SemVer 2.0 comparator supporting prerelease tags (`alpha.2 > alpha.1`, `0.6.0 > 0.6.0-alpha.9`).
 */
internal fun compareSemVer(a: String, b: String): Int {
    val cleanA = a.trim().removePrefix("v").removePrefix("V")
    val cleanB = b.trim().removePrefix("v").removePrefix("V")
    val (coreA, preA) = cleanA.split("-", limit = 2).let { it[0] to it.getOrNull(1) }
    val (coreB, preB) = cleanB.split("-", limit = 2).let { it[0] to it.getOrNull(1) }

    val numsA = coreA.split(".").map { it.toIntOrNull() ?: 0 }
    val numsB = coreB.split(".").map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(numsA.size, numsB.size)
    for (i in 0 until maxLen) {
        val diff = numsA.getOrElse(i) { 0 }.compareTo(numsB.getOrElse(i) { 0 })
        if (diff != 0) return diff
    }

    if (preA == null && preB == null) return 0
    if (preA == null) return 1 // Release > Pre-release
    if (preB == null) return -1

    val partsA = preA.split(".")
    val partsB = preB.split(".")
    val maxPre = maxOf(partsA.size, partsB.size)
    for (i in 0 until maxPre) {
        val pa = partsA.getOrNull(i) ?: return -1
        val pb = partsB.getOrNull(i) ?: return 1
        val na = pa.toIntOrNull()
        val nb = pb.toIntOrNull()
        val diff = if (na != null && nb != null) na.compareTo(nb) else pa.compareTo(pb)
        if (diff != 0) return diff
    }
    return 0
}
