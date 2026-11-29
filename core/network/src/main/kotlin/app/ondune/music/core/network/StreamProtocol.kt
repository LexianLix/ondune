package app.ondune.music.core.network

import app.ondune.music.core.model.*
import kotlinx.serialization.json.*
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class StreamGrant internal constructor(
    val url: HttpUrl,
    val quality: AudioQuality,
    val encryptedKey: String?,
) {
    override fun toString() = "StreamGrant(quality=$quality, credentials=redacted)"
}

class StreamProtocol(private val gateway: Gateway) {
    suspend fun stream(song: Song, quality: AudioQuality, guid: String, session: MusicSession?): StreamGrant {
        require(song.mid.matches(MID) && song.mediaMid.matches(MID))
        val needed = quality != AudioQuality.STANDARD_128 || song.vipType == VipType.VIP || song.vipType == VipType.PURCHASE
        if (needed && session == null) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "This quality requires a QQ Music session")
        }
        return when (quality) {
            AudioQuality.STANDARD_128 -> request(song, quality, "M500", "mp3", false, guid, session)
            AudioQuality.HQ_320 -> try {
                request(song, quality, "O8M0", "mgg", true, guid, session)
            } catch (e: OnduneException) {
                if (e.kind != FailureKind.FORBIDDEN) throw e
                request(song, quality, "M800", "mp3", false, guid, session)
            }
            AudioQuality.SQ_FLAC -> request(song, quality, "F0M0", "mflac", true, guid, session)
            AudioQuality.HIRES -> request(song, quality, "RS01", "flac", false, guid, session)
            AudioQuality.MASTER -> request(song, quality, "AIM0", "mflac", true, guid, session)
        }
    }

    private suspend fun request(song: Song, quality: AudioQuality, prefix: String, suffix: String,
        encrypted: Boolean, guid: String, session: MusicSession?): StreamGrant {
        val file = "$prefix${song.mediaMid}.$suffix"
        val row = gateway.call(
            if (encrypted) "music.vkey.GetEVkey" else "vkey.GetVkeyServer",
            if (encrypted) "CgiGetEVkey" else "CgiGetVkey",
            buildJsonObject {
                put("uin", session?.id ?: "0")
                put("guid", guid)
                put("ctx", 0)
                put("loginflag", if (session != null) 1 else 0)
                put("platform", "20")
                putJsonArray("filename") { add(file) }
                putJsonArray("songmid") { add(song.mid) }
                putJsonArray("songtype") { add(song.sourceType) }
            },
            session,
            if (encrypted) GatewayEncoding.SIGNED else GatewayEncoding.WEB,
        )
        val response = row.array("midurlinfo").objects().firstOrNull() ?: invalidResponse()
        val purl = response.text("purl") ?: denied()
        if (response.text("songmid") != song.mid || response.text("filename") != file ||
            response.long("result")?.let { it != 0L } == true || response.long("pneedbuy") == 1L) denied()
        val cdn = row.array("sip")?.mapNotNull { entry ->
            (entry as? JsonPrimitive)?.contentOrNull?.toHttpUrlOrNull()
                ?.let { if (!it.isHttps) it.newBuilder().scheme("https").build() else it }
        }.orEmpty()
        val url = purl.toHttpUrlOrNull() ?: cdn.firstNotNullOfOrNull { base ->
            base.takeIf(::allowedMediaUrl)?.resolve(purl)?.takeIf(::allowedMediaUrl)
        } ?: invalidResponse()
        if (!allowedMediaUrl(url) || url.pathSegments.lastOrNull()?.let { it.endsWith(".$suffix") && it.startsWith(prefix) } != true) {
            invalidResponse()
        }
        val key = if (encrypted) response.text("ekey")?.takeIf { it.length in 16..2048 } ?: denied() else null
        return StreamGrant(url, quality, key)
    }

    private fun denied(): Nothing =
        throw OnduneException(FailureKind.FORBIDDEN, "QQ Music did not grant the requested audio format")

    companion object {
        private val MID = Regex("[A-Za-z0-9]{1,48}")

        fun allowedMediaUrl(url: HttpUrl): Boolean {
            val host = url.host
            return url.isHttps && url.port == 443 && url.encodedUsername.isEmpty() && url.encodedPassword.isEmpty() &&
                (host.endsWith(".qq.com") || host.endsWith(".qpic.cn") || host.endsWith(".gtimg.cn") ||
                    host.endsWith(".tencentmusic.com"))
        }
    }
}
