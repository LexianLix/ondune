package app.ondune.music.core.network

import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.*
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class GatewayEncoding(val endpoint: String) {
    WEB("https://u.y.qq.com/cgi-bin/musicu.fcg"),
    SIGNED("https://u.y.qq.com/cgi-bin/musics.fcg"),
    AG1("https://u6.y.qq.com/cgi-bin/musics.fcg"),
}

class Gateway(private val client: OkHttpClient, private val baseUrl: HttpUrl? = null) {
    suspend fun call(
        module: String,
        method: String,
        parameters: JsonObject = emptyJson,
        session: MusicSession? = null,
        encoding: GatewayEncoding = GatewayEncoding.WEB,
        common: JsonObject = emptyJson,
    ): JsonObject {
        val payload = buildJsonObject {
            putJsonObject("comm") {
                put("g_tk", session?.musicKey?.fold(5381) { acc, char -> acc * 33 + char.code }
                    ?.and(Int.MAX_VALUE) ?: 5381)
                put("format", "json")
                put("platform", "yqq.json")
                put("ct", 24)
                put("cv", 0)
                session?.let {
                    put("uin", it.id)
                    put("authst", it.musicKey)
                    put("tmeLoginType", it.loginType)
                }
                common.forEach { (key, value) -> put(key, value) }
            }
            putJsonObject("req_0") {
                put("module", module)
                put("method", method)
                put("param", parameters)
            }
        }.toString()
        val url = (baseUrl ?: encoding.endpoint.toHttpUrl()).newBuilder().apply {
            if (encoding != GatewayEncoding.WEB) {
                addQueryParameter("sign", WebProtocol.sign(payload))
                addQueryParameter("_", System.currentTimeMillis().toString())
            }
            if (encoding == GatewayEncoding.AG1) addQueryParameter("encoding", "ag-1")
        }.build()
        val body = if (encoding == GatewayEncoding.AG1) {
            WebProtocol.encodeRequest(payload).toRequestBody("application/octet-stream".toMediaType())
        } else {
            payload.toRequestBody("application/json".toMediaType())
        }
        val request = Request.Builder().url(url)
            .header("Referer", "https://y.qq.com/")
            .header("Origin", "https://y.qq.com")
            .apply { session?.let { header("Cookie", it.cookieHeader()) } }
            .post(body).build()
        val bytes = client.read(request).bytes
        val root = try {
            val json = if (encoding == GatewayEncoding.AG1) WebProtocol.decodeResponse(bytes) else bytes.decodeToString()
            Json.parseToJsonElement(json) as? JsonObject ?: invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
        checkCode(root.long("code"), session)
        val result = root.obj("req_0") ?: invalidResponse()
        checkCode(result.long("code"), session)
        return result.obj("data") ?: invalidResponse()
    }

    suspend fun callRawResult(
        module: String,
        method: String,
        parameters: JsonObject = emptyJson,
        session: MusicSession? = null,
        encoding: GatewayEncoding = GatewayEncoding.WEB,
        common: JsonObject = emptyJson,
    ): Pair<Long, JsonObject> {
        val payload = buildJsonObject {
            putJsonObject("comm") {
                put("g_tk", session?.musicKey?.fold(5381) { acc, char -> acc * 33 + char.code }
                    ?.and(Int.MAX_VALUE) ?: 5381)
                put("format", "json")
                put("platform", "yqq.json")
                put("ct", 24)
                put("cv", 0)
                session?.let {
                    put("uin", it.id)
                    put("authst", it.musicKey)
                    put("tmeLoginType", it.loginType)
                }
                common.forEach { (key, value) -> put(key, value) }
            }
            putJsonObject("req_0") {
                put("module", module)
                put("method", method)
                put("param", parameters)
            }
        }.toString()
        val url = (baseUrl ?: encoding.endpoint.toHttpUrl()).newBuilder().apply {
            if (encoding != GatewayEncoding.WEB) {
                addQueryParameter("sign", WebProtocol.sign(payload))
                addQueryParameter("_", System.currentTimeMillis().toString())
            }
            if (encoding == GatewayEncoding.AG1) addQueryParameter("encoding", "ag-1")
        }.build()
        val body = if (encoding == GatewayEncoding.AG1) {
            WebProtocol.encodeRequest(payload).toRequestBody("application/octet-stream".toMediaType())
        } else {
            payload.toRequestBody("application/json".toMediaType())
        }
        val request = Request.Builder().url(url)
            .header("Referer", "https://y.qq.com/")
            .header("Origin", "https://y.qq.com")
            .apply { session?.let { header("Cookie", it.cookieHeader()) } }
            .post(body).build()
        val bytes = client.read(request).bytes
        val root = try {
            val json = if (encoding == GatewayEncoding.AG1) WebProtocol.decodeResponse(bytes) else bytes.decodeToString()
            Json.parseToJsonElement(json) as? JsonObject ?: invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
        checkCode(root.long("code"), session)
        val result = root.obj("req_0") ?: invalidResponse()
        val code = result.long("code") ?: invalidResponse()
        return code to (result.obj("data") ?: emptyJson)
    }

    private fun checkCode(code: Long?, session: MusicSession?) {
        when (code) {
            0L -> Unit
            null -> invalidResponse()
            1000L, 104400L, 104401L -> if (session != null) {
                throw OnduneException(FailureKind.SESSION_EXPIRED, "QQ Music rejected the session (code $code)")
            } else {
                throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "QQ Music requires sign-in (code $code)")
            }
            else -> throw OnduneException(FailureKind.UNAVAILABLE, "QQ Music returned code $code")
        }
    }
}

internal data class HttpResult(val bytes: ByteArray, val cookies: List<String>, val location: String?)

internal suspend fun OkHttpClient.read(
    request: Request,
    limit: Long = 4L * 1024 * 1024,
    allowRedirectResponse: Boolean = false,
): HttpResult =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                val reason = when (e) {
                    is java.net.SocketTimeoutException -> "网络请求超时，请检查网络后重试"
                    is java.net.UnknownHostException -> "无法解析服务器地址，请检查网络"
                    is javax.net.ssl.SSLException -> "安全连接中断，请稍后重试"
                    else -> "网络连接异常，请重试 (${e.javaClass.simpleName})"
                }
                continuation.resumeWithException(OnduneException(FailureKind.NETWORK, reason))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use {
                        if (!it.isSuccessful && !(allowRedirectResponse && it.isRedirect)) {
                            val kind = when (it.code) {
                                401 -> FailureKind.SESSION_EXPIRED
                                403 -> FailureKind.FORBIDDEN
                                else -> FailureKind.NETWORK
                            }
                            throw OnduneException(kind, "Server returned HTTP ${it.code}")
                        }
                        val source = it.body?.source() ?: invalidResponse()
                        val sink = Buffer()
                        while (sink.size <= limit && source.read(sink, minOf(8192, limit + 1 - sink.size)) != -1L) {
                            // The response is bounded before decoding JSON or an image.
                        }
                        if (sink.size > limit) invalidResponse()
                        HttpResult(sink.readByteArray(), it.headers("Set-Cookie"), it.header("Location"))
                    }
                    continuation.resume(result)
                } catch (e: Exception) {
                    continuation.resumeWithException(
                        if (e is OnduneException) e else OnduneException(FailureKind.NETWORK, "Could not read server response")
                    )
                }
            }
        })
    }

val emptyJson = JsonObject(emptyMap())
fun JsonObject.obj(vararg names: String): JsonObject? = names.firstNotNullOfOrNull { get(it) as? JsonObject }
fun JsonObject.array(vararg names: String): JsonArray? = names.firstNotNullOfOrNull { get(it) as? JsonArray }
fun JsonObject.text(vararg names: String): String? =
    names.firstNotNullOfOrNull { (get(it) as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
fun JsonObject.long(vararg names: String): Long? =
    names.firstNotNullOfOrNull { (get(it) as? JsonPrimitive)?.longOrNull }
fun JsonArray?.objects(): List<JsonObject> = this?.mapNotNull { it as? JsonObject }.orEmpty()
fun invalidResponse(): Nothing = throw OnduneException(FailureKind.INVALID_RESPONSE, "Unexpected QQ Music response")
