package app.ondune.music.core.data

import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
data class WebDavConfig(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val remotePath: String = "Ondune/ondune-backup.ondune",
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

/**
 * Lightweight WebDAV client (compatible with Jianguoyun 坚果云, Alist, Nextcloud, Synology)
 * for zero-loss backup upload & restore of `.ondune` JSON bundles.
 */
class WebDavSyncClient(private val http: OkHttpClient) {

    fun resolveTargetUrl(config: WebDavConfig): String {
        val base = config.serverUrl.trim().trimEnd('/')
        require(base.startsWith("http://", ignoreCase = true) || base.startsWith("https://", ignoreCase = true)) {
            "WebDAV 地址必须以 http:// 或 https:// 开头"
        }
        val rel = config.remotePath.trim().trimStart('/').ifBlank { "Ondune/ondune-backup.ondune" }
        return "$base/$rel"
    }

    fun resolveParentDirUrl(config: WebDavConfig): String? {
        val target = resolveTargetUrl(config)
        val idx = target.lastIndexOf('/')
        val base = config.serverUrl.trim().trimEnd('/')
        if (idx <= base.length) return null
        return target.substring(0, idx)
    }

    fun authHeader(config: WebDavConfig): String =
        Credentials.basic(config.username.trim(), config.password)

    suspend fun upload(config: WebDavConfig, payloadJson: String) = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请先填写完整的 WebDAV 服务器、账号与应用密码")
        }
        val auth = authHeader(config)
        // Best-effort MKCOL to ensure the /Ondune directory exists on Jianguoyun / Nextcloud
        resolveParentDirUrl(config)?.let { dirUrl ->
            runCatching {
                val mkcol = Request.Builder()
                    .url(dirUrl)
                    .method("MKCOL", ByteArray(0).toRequestBody(null))
                    .header("Authorization", auth)
                    .build()
                http.newCall(mkcol).execute().close()
            }
        }
        val targetUrl = try {
            resolveTargetUrl(config)
        } catch (e: IllegalArgumentException) {
            throw OnduneException(FailureKind.INVALID_RESPONSE, e.message ?: "WebDAV 地址格式无效")
        }
        val body = payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder()
            .url(targetUrl)
            .put(body)
            .header("Authorization", auth)
            .build()
        http.newCall(req).execute().use { resp ->
            when (resp.code) {
                in 200..299 -> Unit
                401, 403 -> throw OnduneException(FailureKind.FORBIDDEN, "WebDAV 鉴权失败，请检查账号或应用专用密码")
                else -> throw OnduneException(FailureKind.NETWORK, "WebDAV 上传失败 (HTTP ${resp.code})")
            }
        }
    }

    suspend fun download(config: WebDavConfig): String = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请先填写完整的 WebDAV 服务器、账号与应用密码")
        }
        val targetUrl = try {
            resolveTargetUrl(config)
        } catch (e: IllegalArgumentException) {
            throw OnduneException(FailureKind.INVALID_RESPONSE, e.message ?: "WebDAV 地址格式无效")
        }
        val req = Request.Builder()
            .url(targetUrl)
            .get()
            .header("Authorization", authHeader(config))
            .build()
        http.newCall(req).execute().use { resp ->
            when (resp.code) {
                in 200..299 -> resp.body?.string()?.takeIf { it.isNotBlank() }
                    ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "云端备份文件为空")
                401, 403 -> throw OnduneException(FailureKind.FORBIDDEN, "WebDAV 鉴权失败，请检查账号或应用专用密码")
                404 -> throw OnduneException(FailureKind.UNAVAILABLE, "云端尚未找到 Ondune 备份文件，请先上传")
                else -> throw OnduneException(FailureKind.NETWORK, "WebDAV 下载失败 (HTTP ${resp.code})")
            }
        }
    }
}
