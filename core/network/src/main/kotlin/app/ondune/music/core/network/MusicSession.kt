package app.ondune.music.core.network

import app.ondune.music.core.model.UserProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
class MusicSession internal constructor(
    val id: String,
    internal val musicKey: String,
    val loginType: Int,
    val encryptedId: String? = null,
    internal val refreshKey: String? = null,
    internal val loginOpenId: String? = null,
    internal val loginRefreshToken: String? = null,
    val expiresAtMs: Long? = null,
    val nickName: String? = null,
    val avatarUrl: String? = null,
) {
    init {
        require(id.matches(Regex("[0-9]{1,24}")))
        require(musicKey.matches(Regex("[A-Za-z0-9_+./=~%-]{1,2048}")))
        require(loginType in 0..6)
    }

    internal fun cookieHeader() =
        "uin=$id; qqmusic_uin=$id; qqmusic_key=$musicKey; qm_keyst=$musicKey; tmeLoginType=$loginType"

    fun withProfile(profile: UserProfile, euin: String? = null): MusicSession = MusicSession(
        id = id,
        musicKey = musicKey,
        loginType = loginType,
        encryptedId = euin?.takeIf { it.isNotBlank() } ?: encryptedId,
        refreshKey = refreshKey,
        loginOpenId = loginOpenId,
        loginRefreshToken = loginRefreshToken,
        expiresAtMs = expiresAtMs,
        nickName = profile.name.takeIf { it.isNotBlank() && !isPlaceholderName(it) }
            ?: nickName?.takeIf { it.isNotBlank() && !isPlaceholderName(it) },
        avatarUrl = normalizeAvatar(profile.avatarUrl) ?: avatarUrl,
    )

    fun needsProfileHydration(): Boolean =
        nickName.isNullOrBlank() || isPlaceholderName(nickName) || avatarUrl.isNullOrBlank() || encryptedId.isNullOrBlank()

    fun canRefresh(): Boolean = !refreshKey.isNullOrBlank()

    fun profile() = UserProfile(
        id = id,
        name = nickName?.takeIf { it.isNotBlank() && !isPlaceholderName(it) } ?: when (loginType) {
            1 -> "微信用户"
            2 -> "QQ 用户"
            else -> "QQ 音乐用户"
        },
        avatarUrl = avatarUrl,
    )

    override fun toString() = "MusicSession(redacted)"

    companion object {
        private val PLACEHOLDER_NAMES = setOf("手机用户", "QQ 用户", "微信用户", "QQ 音乐用户", "QQ音乐用户")

        fun isPlaceholderName(raw: String?): Boolean = raw.isNullOrBlank() || raw.trim() in PLACEHOLDER_NAMES

        private fun normalizeAvatar(raw: String?): String? = when {
            raw.isNullOrBlank() -> null
            raw.startsWith("https://") -> raw
            raw.startsWith("http://") -> "https://" + raw.removePrefix("http://")
            raw.startsWith("//") -> "https:$raw"
            else -> null
        }

        fun fromCookie(cookie: String): MusicSession {
            require(cookie.length <= 8192 && cookie.none { it == '\r' || it == '\n' })
            val fields = cookie.trim().removePrefix("Cookie:").split(';')
                .mapNotNull { entry ->
                    val separator = entry.indexOf('=')
                    if (separator < 1) null else entry.substring(0, separator).trim() to entry.substring(separator + 1).trim()
                }.toMap()
            val key = fields["qqmusic_key"] ?: fields["qm_keyst"] ?: fields["musickey"]
            val id = fields["qqmusic_uin"] ?: fields["musicid"] ?: fields["uin"]
            require(!id.isNullOrBlank() && !key.isNullOrBlank())
            val normalizedId = id.trimStart('o', '0')
            return MusicSession(
                normalizedId, key, fields["tmeLoginType"]?.toIntOrNull() ?: if (key.startsWith("W_X")) 1 else 2,
                fields["encrypt_uin"] ?: fields["encryptUin"], fields["refresh_key"],
                fields["openid"], fields["refresh_token"],
            )
        }

        internal fun fromResponse(data: JsonObject, type: Int, previous: MusicSession? = null): MusicSession {
            val id = data.text("musicid", "str_musicid", "musicId", "uin") ?: previous?.id ?: invalidResponse()
            val key = data.text("musickey", "qqmusic_key", "qm_keyst") ?: invalidResponse()
            return MusicSession(
                id, key, type,
                data.text("encryptUin", "encrypt_uin", "euin") ?: previous?.encryptedId,
                data.text("refresh_key", "refreshKey") ?: previous?.refreshKey,
                data.text("openid", "strOpenid") ?: previous?.loginOpenId,
                data.text("refresh_token", "strRefreshToken") ?: previous?.loginRefreshToken,
                data.long("keyExpiresIn", "key_expires_in", "musickey_expires_in")?.takeIf { it in 1..31_536_000 }
                    ?.let { System.currentTimeMillis() + it * 1000 },
                nickName = data.text("nick", "strNick", "nickname", "nickName") ?: previous?.nickName,
                avatarUrl = normalizeAvatar(data.text("headurl", "headUrl", "avatar", "headimgurl")) ?: previous?.avatarUrl,
            )
        }
    }
}
