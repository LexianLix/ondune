package app.ondune.music.core.network

import app.ondune.music.core.model.*
import kotlinx.serialization.json.*
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

class LoginProtocol(client: OkHttpClient, private val gateway: Gateway) {
    private val http = client.newBuilder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true).build()

    class Attempt internal constructor(
        val session: QrLoginSession,
        internal val challenge: String,
        internal val nonce: String,
    ) {
        override fun toString() = "QrLoginAttempt(redacted)"
    }

    class Poll internal constructor(val status: QrLoginStatus, val credentials: MusicSession? = null)

    suspend fun begin(provider: LoginProvider): Attempt {
        val attemptId = UUID.randomUUID().toString()
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val image: ByteArray
        val challenge: String
        if (provider == LoginProvider.QQ) {
            val url = url("https://ssl.ptlogin2.qq.com/ptqrshow", qqParameters + mapOf(
                "appid" to "716027609", "e" to "2", "l" to "M", "s" to "3", "d" to "72", "v" to "4",
                "t" to (System.currentTimeMillis() / 1000.0).toString(),
            ))
            val response = get(url, QQ_REFERER, maxBytes = 128 * 1024)
            challenge = cookie(response, "qrsig")
            image = response.bytes
            if (!image.take(4).toByteArray().contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47))) invalidResponse()
        } else {
            val page = get(url("https://open.weixin.qq.com/connect/qrconnect", mapOf(
                "appid" to WX_APP, "redirect_uri" to redirect(2), "response_type" to "code",
                "scope" to "snsapi_login", "state" to nonce,
            )), "https://y.qq.com/").bytes.decodeToString()
            challenge = Regex("""(?:[?&]uuid=|/connect/qrcode/)([A-Za-z0-9_-]{8,96})""")
                .find(page)?.groupValues?.get(1) ?: invalidResponse()
            image = get("https://open.weixin.qq.com/connect/qrcode/$challenge",
                "https://open.weixin.qq.com/connect/qrconnect", maxBytes = 128 * 1024).bytes
            if (image.size < 3 || image[0] != 0xff.toByte() || image[1] != 0xd8.toByte()) invalidResponse()
        }
        return Attempt(
            QrLoginSession(attemptId, provider, imageBase64 = Base64.getEncoder().encodeToString(image),
                expiresAtMs = System.currentTimeMillis() + if (provider == LoginProvider.QQ) 110_000 else 240_000),
            challenge, nonce,
        )
    }

    suspend fun poll(attempt: Attempt): Poll {
        if (System.currentTimeMillis() >= attempt.session.expiresAtMs) return Poll(QrLoginStatus.EXPIRED)
        return when (attempt.session.provider) {
            LoginProvider.QQ -> pollQq(attempt)
            LoginProvider.WECHAT -> pollWechat(attempt)
        }
    }

    suspend fun sendPhoneCode(phone: String, countryCode: Int = 86): PhoneAuthCodeResult {
        val cleanPhone = phone.trim()
        require(cleanPhone.matches(Regex("[0-9]{5,20}"))) { "请输入有效的手机号" }
        val (code, data) = gateway.callRawResult(
            module = "music.login.LoginServer",
            method = "SendPhoneAuthCode",
            parameters = buildJsonObject {
                put("tmeAppid", "qqmusic")
                put("areaCode", countryCode.toString())
                put("phoneNo", cleanPhone)
            },
            common = buildJsonObject {
                put("ct", 11)
                put("cv", 13020508)
                put("v", 13020508)
                put("tmeAppID", "qqmusic")
                put("tmeLoginMethod", 3)
            },
        )
        return when (code) {
            0L -> PhoneAuthCodeResult(PhoneAuthCodeStatus.SENT)
            20276L -> PhoneAuthCodeResult(
                status = PhoneAuthCodeStatus.CAPTCHA_REQUIRED,
                securityUrl = data.text("securityURL", "securityUrl"),
            )
            100001L -> PhoneAuthCodeResult(PhoneAuthCodeStatus.RATE_LIMITED)
            else -> throw OnduneException(FailureKind.UNAVAILABLE, "发送验证码失败 (code $code)")
        }
    }

    suspend fun loginWithPhone(phone: String, authCode: String): MusicSession {
        val cleanPhone = phone.trim()
        val cleanCode = authCode.trim()
        require(cleanPhone.matches(Regex("[0-9]{5,20}"))) { "请输入有效的手机号" }
        require(cleanCode.matches(Regex("[0-9]{4,8}"))) { "请输入有效的短信验证码" }
        val data = gateway.call(
            module = "music.login.LoginServer",
            method = "Login",
            parameters = buildJsonObject {
                put("phoneNo", cleanPhone)
                put("code", cleanCode)
                put("loginMode", 1)
            },
            common = buildJsonObject {
                put("ct", 11)
                put("cv", 13020508)
                put("v", 13020508)
                put("tmeAppID", "qqmusic")
                put("tmeLoginMethod", 3)
                put("tmeLoginType", 0)
            },
        )
        return MusicSession.fromResponse(data, type = 0)
    }

    suspend fun profile(session: MusicSession): UserProfile {
        return resolveProfileWithEuin(session).first
    }

    suspend fun resolveProfileWithEuin(session: MusicSession): Pair<UserProfile, String?> {
        var euin = session.encryptedId?.takeIf { it.isNotBlank() }
        var foundNick: String? = session.nickName?.takeIf { !MusicSession.isPlaceholderName(it) }
        var foundAvatar: String? = normalizeProfileUrl(session.avatarUrl)

        val mobileCommon = buildJsonObject {
            put("ct", 11)
            put("cv", 13020508)
            put("v", 13020508)
            put("tmeAppID", "qqmusic")
            put("tmeLoginType", if (session.loginType > 0) session.loginType else 1)
        }

        suspend fun queryHomepageHeader(targetUin: String) {
            runCatching {
                val hp = gateway.call(
                    module = "music.UnifiedHomepage.UnifiedHomepageSrv",
                    method = "GetHomepageHeader",
                    parameters = buildJsonObject {
                        put("uin", targetUin)
                        put("IsQueryTabDetail", 1)
                    },
                    session = session,
                    common = mobileCommon,
                )
                val baseInfo = hp.obj("Info")?.obj("BaseInfo") ?: hp.obj("BaseInfo") ?: hp
                baseInfo.text("Name", "name", "NickName", "nick")
                    ?.takeIf { !MusicSession.isPlaceholderName(it) }
                    ?.let { foundNick = it }
                normalizeProfileUrl(baseInfo.text("BigAvatar", "Avatar", "avatar", "HeadUrl", "headurl"))
                    ?.let { foundAvatar = it }
                baseInfo.text("EncryptedUin", "encryptedUin", "encrypt_uin")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { euin = it }
            }
        }

        // 1. Primary: UnifiedHomepageSrv.GetHomepageHeader (accepts numeric uin or euin with ct=11)
        queryHomepageHeader(euin ?: session.id)

        // 2. If euin is still missing, resolve it via GetPlaylistByUin -> CgiGetDiss(dirinfo.encrypt_uin)
        if (euin.isNullOrBlank() || foundNick.isNullOrBlank() || foundAvatar.isNullOrBlank()) {
            runCatching {
                val base = gateway.call(
                    module = "music.musicasset.PlaylistBaseRead",
                    method = "GetPlaylistByUin",
                    parameters = buildJsonObject { put("uin", session.id) },
                    session = session,
                )
                euin = euin ?: base.text("encrypt_uin", "encryptUin", "euin")
                val rows = base.array("v_playlist").objects()
                if (foundNick.isNullOrBlank()) {
                    foundNick = rows.firstNotNullOfOrNull { it.text("nickname", "nick", "nickName") }
                        ?.takeIf { !MusicSession.isPlaceholderName(it) }
                }
                if (foundAvatar.isNullOrBlank()) {
                    foundAvatar = normalizeProfileUrl(rows.firstNotNullOfOrNull { it.text("avatar", "headurl", "headUrl") })
                }
                if (euin.isNullOrBlank()) {
                    val anchorTid = rows.firstOrNull { it.long("dirId", "dirid") == 201L }?.long("tid")
                        ?: rows.firstNotNullOfOrNull { it.long("tid")?.takeIf { tid -> tid > 0L } }
                    if (anchorTid != null && anchorTid > 0L) {
                        val diss = gateway.call(
                            module = "music.srfDissInfo.DissInfo",
                            method = "CgiGetDiss",
                            parameters = buildJsonObject {
                                put("disstid", anchorTid)
                                put("song_begin", 0)
                                put("song_num", 1)
                                put("userinfo", true)
                            },
                            session = session,
                        )
                        val dirinfo = diss.obj("dirinfo")
                        val creator = dirinfo?.obj("creator")
                        euin = dirinfo?.text("encrypt_uin") ?: creator?.text("encrypt_uin")
                        if (foundNick.isNullOrBlank()) {
                            foundNick = (creator?.text("nick") ?: dirinfo?.text("host_nick"))
                                ?.takeIf { !MusicSession.isPlaceholderName(it) }
                        }
                        if (foundAvatar.isNullOrBlank()) {
                            foundAvatar = normalizeProfileUrl(creator?.text("headurl") ?: dirinfo?.text("headurl"))
                        }
                    }
                }
            }
            if (!euin.isNullOrBlank() && (foundNick.isNullOrBlank() || foundAvatar.isNullOrBlank())) {
                queryHomepageHeader(euin!!)
            }
        }

        // 3. Fallback: GetLoginUserInfo with mobile common
        if (foundNick.isNullOrBlank() || foundAvatar.isNullOrBlank()) {
            runCatching {
                val data = gateway.call(
                    module = "music.UserInfo.userInfoServer",
                    method = "GetLoginUserInfo",
                    session = session,
                    common = mobileCommon,
                )
                val info = data.obj("userInfo", "userinfo", "user_info") ?: data
                if (foundNick.isNullOrBlank()) {
                    foundNick = info.text("nick", "nickname", "nickName", "Name")
                        ?.takeIf { !MusicSession.isPlaceholderName(it) }
                }
                if (foundAvatar.isNullOrBlank()) {
                    foundAvatar = normalizeProfileUrl(info.text("headurl", "headUrl", "avatar", "Avatar"))
                }
            }
        }

        val resolved = UserProfile(
            id = session.id,
            name = foundNick?.takeIf { it.isNotBlank() } ?: session.profile().name,
            avatarUrl = foundAvatar,
        )
        return resolved to euin
    }

    private fun normalizeProfileUrl(raw: String?): String? = when {
        raw.isNullOrBlank() -> null
        raw.startsWith("https://") -> raw
        raw.startsWith("http://") -> "https://" + raw.removePrefix("http://")
        raw.startsWith("//") -> "https:$raw"
        else -> null
    }

    suspend fun refresh(session: MusicSession): MusicSession {
        val refreshKey = session.refreshKey ?: throw OnduneException(
            FailureKind.SESSION_EXPIRED, "Sign in again to renew this session"
        )
        val response = gateway.call("music.login.LoginServer", "Login", buildJsonObject {
            put("loginMode", 2)
            put("musicid", session.id.toLong())
            put("str_musicid", session.id)
            put("musickey", session.musicKey)
            put("refresh_key", refreshKey)
            session.loginOpenId?.let { put("openid", it) }
            session.loginRefreshToken?.let { put("refresh_token", it) }
        }, session)
        val refreshed = MusicSession.fromResponse(response, session.loginType, session)
        if (session.id != refreshed.id) invalidResponse()
        return refreshed
    }

    private suspend fun pollQq(attempt: Attempt): Poll {
        val result = get(url("https://ssl.ptlogin2.qq.com/ptqrlogin", qqParameters + mapOf(
            "u1" to "https://graph.qq.com/oauth2.0/login_jump",
            "ptqrtoken" to hash(attempt.challenge, 0).toString(), "ptredirect" to "0",
            "h" to "1", "t" to "1", "g" to "1", "from_ui" to "1", "ptlang" to "2052",
            "action" to "0-0-${System.currentTimeMillis()}", "js_ver" to "20102616",
            "js_type" to "1", "pt_uistyle" to "40",
        )), QQ_REFERER, "qrsig=${attempt.challenge}").bytes.decodeToString()
        val args = Regex("'([^']*)'").findAll(result).map { it.groupValues[1] }.toList()
        return when (args.firstOrNull()?.toIntOrNull()) {
            66 -> Poll(QrLoginStatus.WAITING_FOR_SCAN)
            67 -> Poll(QrLoginStatus.WAITING_FOR_CONFIRMATION)
            65 -> Poll(QrLoginStatus.EXPIRED)
            68 -> Poll(QrLoginStatus.CANCELLED)
            0 -> Poll(QrLoginStatus.COMPLETED, exchangeQq(args.getOrNull(2) ?: invalidResponse(), attempt.nonce))
            else -> invalidResponse()
        }
    }

    private suspend fun exchangeQq(callback: String, nonce: String): MusicSession {
        val supplied = callback.toHttpUrlOrNull() ?: invalidResponse()
        if (supplied.host !in setOf("ssl.ptlogin2.graph.qq.com", "ptlogin2.graph.qq.com") ||
            supplied.encodedPath != "/check_sig"
        ) {
            invalidResponse()
        }
        val uin = supplied.queryParameter("uin")?.takeIf { it.matches(Regex("[0-9]{1,24}")) } ?: invalidResponse()
        supplied.queryParameter("ptsigx")?.takeIf { it.matches(TOKEN) } ?: invalidResponse()
        val checkUrl = supplied.newBuilder()
            .scheme("https")
            .host("ssl.ptlogin2.graph.qq.com")
            .build()
            .toString()
        val check = get(checkUrl, QQ_REFERER, redirectAllowed = true)
        val pSkey = cookie(check, "p_skey")
        val checkCookies = linkedMapOf("uin" to uin, "p_uin" to "o$uin", "p_skey" to pSkey)
        check.cookies.forEach { header ->
            val pair = header.substringBefore(';')
            val sep = pair.indexOf('=')
            if (sep > 0) {
                val k = pair.substring(0, sep).trim()
                val v = pair.substring(sep + 1).trim()
                if (v.isNotEmpty() && v.matches(TOKEN)) {
                    checkCookies[k] = v
                }
            }
        }
        val cookieHeader = checkCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val form = FormBody.Builder().apply {
            mapOf("response_type" to "code", "client_id" to "100497308", "redirect_uri" to redirect(1),
                "scope" to "get_user_info", "state" to nonce, "from_ptlogin" to "1",
                "src" to "1", "update_auth" to "1", "openapi" to "1010_1030",
                "g_tk" to hash(pSkey, 5381).toString(), "auth_time" to System.currentTimeMillis().toString()
            ).forEach { (key, value) -> add(key, value) }
        }.build()
        val request = Request.Builder().url("https://graph.qq.com/oauth2.0/authorize")
            .header("Referer", QQ_REFERER).header("Cookie", cookieHeader).post(form).build()
        val result = http.read(request, allowRedirectResponse = true)
        val target = result.location?.toHttpUrlOrNull() ?: invalidResponse()
        if (target.host != "y.qq.com" || target.encodedPath != "/portal/wx_redirect.html") invalidResponse()
        val returnedState = target.queryParameter("state")
        if (returnedState != null && returnedState != nonce) invalidResponse()
        val code = target.queryParameter("code")?.takeIf { it.matches(TOKEN) } ?: invalidResponse()
        return exchange("QQConnectLogin.LoginServer", "QQLogin", code, 2)
    }

    private suspend fun pollWechat(attempt: Attempt): Poll {
        val result = get(url("https://lp.open.weixin.qq.com/connect/l/qrconnect", mapOf(
            "uuid" to attempt.challenge, "_" to System.currentTimeMillis().toString(),
        )), "https://open.weixin.qq.com/").bytes.decodeToString()
        val status = Regex("""wx_errcode\s*=\s*(\d+)""").find(result)?.groupValues?.get(1)?.toInt()
        return when (status) {
            408 -> Poll(QrLoginStatus.WAITING_FOR_SCAN)
            404 -> Poll(QrLoginStatus.WAITING_FOR_CONFIRMATION)
            402 -> Poll(QrLoginStatus.EXPIRED)
            403 -> Poll(QrLoginStatus.CANCELLED)
            405 -> {
                val code = Regex("""wx_code\s*=\s*['"]([A-Za-z0-9_-]+)['"]""").find(result)?.groupValues?.get(1)
                    ?: invalidResponse()
                Poll(QrLoginStatus.COMPLETED, exchange("music.login.LoginServer", "Login", code, 1))
            }
            else -> invalidResponse()
        }
    }

    private suspend fun exchange(module: String, method: String, code: String, loginType: Int): MusicSession {
        val data = gateway.call(module, method, buildJsonObject {
            put("code", code)
            if (loginType == 1) put("strAppid", WX_APP)
        }, common = buildJsonObject { put("tmeLoginType", loginType) })
        return MusicSession.fromResponse(data, loginType)
    }

    private suspend fun get(address: String, referer: String, cookies: String? = null,
        maxBytes: Long = 512 * 1024L, redirectAllowed: Boolean = false): HttpResult {
        val request = Request.Builder().url(address).header("Referer", referer)
            .apply { cookies?.let { header("Cookie", it) } }.build()
        return http.read(request, maxBytes, redirectAllowed)
    }

    private fun cookie(result: HttpResult, name: String): String = result.cookies
        .mapNotNull { header ->
            val pair = header.substringBefore(';')
            val sep = pair.indexOf('=')
            if (sep > 0 && pair.substring(0, sep).trim() == name) {
                pair.substring(sep + 1).trim().takeIf { it.isNotEmpty() && it.matches(TOKEN) }
            } else null
        }
        .lastOrNull() ?: invalidResponse()

    private fun url(address: String, query: Map<String, String>): String = address.toHttpUrl().newBuilder()
        .apply { query.forEach { (key, value) -> addQueryParameter(key, value) } }.build().toString()

    private fun hash(value: String, initial: Int): Int = value.fold(initial) { acc, char -> acc * 33 + char.code } and Int.MAX_VALUE

    private companion object {
        const val WX_APP = "wx48db31d50e334801"
        const val QQ_REFERER = "https://xui.ptlogin2.qq.com/"
        val TOKEN = Regex("[A-Za-z0-9_+./=~%-]{1,1024}")
        val qqParameters = mapOf("aid" to "716027609", "daid" to "383", "pt_3rd_aid" to "100497308")
        fun redirect(type: Int) = "https://y.qq.com/portal/wx_redirect.html?login_type=$type&surl=https://y.qq.com/"
    }
}
