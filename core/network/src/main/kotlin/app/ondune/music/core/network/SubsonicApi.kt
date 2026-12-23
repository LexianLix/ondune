package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.UserProfile
import app.ondune.music.core.model.VipType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

@Serializable
data class SubsonicSession(
    val serverUrl: String,
    val username: String,
    val password: String,
    val displayName: String = "Navidrome",
) {
    fun toUserProfile() = UserProfile(
        id = "sub_${username}@${serverUrl.substringAfter("://").substringBefore('/')}",
        name = "$username · $displayName",
        avatarUrl = null,
    )

    override fun toString() = "SubsonicSession(serverUrl=$serverUrl, username=$username)"
}

/**
 * Standard OpenSubsonic / Navidrome REST API (v1.16.1) connector.
 * Uses salted MD5 token auth (u / t / s / v / c / f=json) with zero plaintext password on the wire.
 */
class SubsonicApi(http: OkHttpClient) {
    private val client: OkHttpClient = http.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val random = SecureRandom()

    suspend fun ping(serverUrl: String, username: String, password: String): SubsonicSession {
        val normalized = normalizeServerUrl(serverUrl)
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请输入有效的服务器地址（如 https://music.example.com）")
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请输入用户名和密码")
        }
        val probe = SubsonicSession(normalized, cleanUser, password)
        val resp = call(probe, "ping.view")
        val type = resp.subStr("type").ifBlank { "OpenSubsonic" }
        val ver = resp.subStr("serverVersion").ifBlank { resp.subStr("version") }
        val label = if (ver.isNotBlank()) "$type $ver" else type
        return probe.copy(displayName = label)
    }

    suspend fun randomSongs(session: SubsonicSession, size: Int = 50): List<Song> {
        val resp = call(session, "getRandomSongs.view", mapOf("size" to size.coerceIn(1, 200).toString()))
        val arr = resp["randomSongs"]?.asSubObj()?.get("song")?.asSubArr().orEmpty()
        return arr.mapNotNull { parseSong(session, it.asSubObj()) }
    }

    suspend fun recentAlbums(session: SubsonicSession, size: Int = 30): List<Album> {
        val resp = call(session, "getAlbumList2.view", mapOf("type" to "newest", "size" to size.coerceIn(1, 100).toString()))
        val arr = resp["albumList2"]?.asSubObj()?.get("album")?.asSubArr().orEmpty()
        return arr.mapNotNull { elem ->
            val o = elem.asSubObj() ?: return@mapNotNull null
            val id = o.subStr("id").ifBlank { return@mapNotNull null }
            val name = o.subStr("name").ifBlank { o.subStr("title") }.ifBlank { return@mapNotNull null }
            val artistName = o.subStr("artist").ifBlank { "未知歌手" }
            val coverId = o.subStr("coverArt").ifBlank { id }
            Album(
                mid = "${PREFIX}al_$id",
                title = name,
                artists = listOf(Artist("${PREFIX}ar_${o.subStr("artistId").ifBlank { artistName.hashCode().toString() }}", artistName, source = AudioSource.SUBSONIC)),
                coverUrl = coverArtUrl(session, coverId),
                source = AudioSource.SUBSONIC,
            )
        }
    }

    suspend fun albumSongs(session: SubsonicSession, albumId: String): List<Song> {
        val cleanId = albumId.removePrefix("${PREFIX}al_").removePrefix(PREFIX)
        val resp = call(session, "getAlbum.view", mapOf("id" to cleanId))
        val arr = resp["album"]?.asSubObj()?.get("song")?.asSubArr().orEmpty()
        return arr.mapNotNull { parseSong(session, it.asSubObj()) }
    }

    suspend fun playlists(session: SubsonicSession): List<Playlist> {
        val resp = call(session, "getPlaylists.view")
        val arr = resp["playlists"]?.asSubObj()?.get("playlist")?.asSubArr().orEmpty()
        return arr.mapNotNull { elem ->
            val o = elem.asSubObj() ?: return@mapNotNull null
            val id = o.subStr("id").ifBlank { return@mapNotNull null }
            val coverId = o.subStr("coverArt").takeIf { it.isNotBlank() }
            Playlist(
                id = "${PREFIX}pl_$id",
                title = o.subStr("name").ifBlank { "私有云歌单" },
                coverUrl = coverId?.let { coverArtUrl(session, it) },
                description = o.subStr("comment"),
                trackCount = o.subInt("songCount"),
                isOwned = true,
                isCollected = false,
                source = AudioSource.SUBSONIC,
            )
        }
    }

    suspend fun playlistSongs(session: SubsonicSession, playlistId: String): List<Song> {
        val cleanId = playlistId.removePrefix("${PREFIX}pl_").removePrefix(PREFIX)
        val resp = call(session, "getPlaylist.view", mapOf("id" to cleanId))
        val arr = resp["playlist"]?.asSubObj()?.get("entry")?.asSubArr().orEmpty()
        return arr.mapNotNull { parseSong(session, it.asSubObj()) }
    }

    suspend fun search(session: SubsonicSession, query: String, songCount: Int = 30): List<Song> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        val resp = call(
            session,
            "search3.view",
            mapOf("query" to clean, "songCount" to songCount.toString(), "albumCount" to "0", "artistCount" to "0"),
        )
        val arr = resp["searchResult3"]?.asSubObj()?.get("song")?.asSubArr().orEmpty()
        return arr.mapNotNull { parseSong(session, it.asSubObj()) }
    }

    fun streamUrl(session: SubsonicSession, songId: String): String {
        val cleanId = songId.removePrefix(PREFIX)
        return buildAuthedUrl(session, "stream.view", mapOf("id" to cleanId, "format" to "raw"))
    }

    suspend fun setStarred(session: SubsonicSession, songId: String, starred: Boolean) {
        val cleanId = songId.removePrefix(PREFIX)
        if (cleanId.isBlank()) return
        call(session, if (starred) "star.view" else "unstar.view", mapOf("id" to cleanId))
    }

    fun coverArtUrl(session: SubsonicSession, coverArtId: String): String =
        buildAuthedUrl(session, "getCoverArt.view", mapOf("id" to coverArtId, "size" to "500"))

    private fun parseSong(session: SubsonicSession, o: JsonObject?): Song? {
        if (o == null) return null
        val id = o.subStr("id").ifBlank { return null }
        val title = o.subStr("title").ifBlank { return null }
        val artistName = o.subStr("artist").ifBlank { "未知歌手" }
        val artistId = o.subStr("artistId").ifBlank { artistName.hashCode().toString() }
        val artists = listOf(Artist("${PREFIX}ar_$artistId", artistName, source = AudioSource.SUBSONIC))
        val albumId = o.subStr("albumId")
        val albumTitle = o.subStr("album")
        val coverId = o.subStr("coverArt").takeIf { it.isNotBlank() }
        val coverUrl = coverId?.let { coverArtUrl(session, it) }
        val durSec = o.subLong("duration") ?: 0L
        val suffix = o.subStr("suffix").lowercase()
        val bitRate = o.subInt("bitRate")
        val qualities = buildSet {
            add(AudioQuality.STANDARD_128)
            if (bitRate >= 256 || suffix in setOf("flac", "alac", "wav", "aiff", "dsf")) {
                add(AudioQuality.HQ_320)
            }
            if (suffix in setOf("flac", "alac", "wav", "aiff", "dsf") || bitRate >= 800) {
                add(AudioQuality.SQ_FLAC)
            }
        }
        return Song(
            mid = "$PREFIX$id",
            id = id.hashCode().toLong() and 0x7fffffffL,
            title = title,
            subtitle = if (suffix.isNotBlank() && bitRate > 0) "${suffix.uppercase()} · ${bitRate}kbps" else suffix.uppercase(),
            artists = artists,
            album = albumTitle.takeIf { it.isNotBlank() }?.let {
                Album("${PREFIX}al_${albumId.ifBlank { id }}", it, artists, coverUrl, AudioSource.SUBSONIC)
            },
            coverUrl = coverUrl,
            durationMs = durSec * 1000L,
            availableQualities = qualities,
            vipType = VipType.NONE,
            mediaMid = id,
            source = AudioSource.SUBSONIC,
            streamUrl = streamUrl(session, id),
        )
    }

    private suspend fun call(
        session: SubsonicSession,
        endpoint: String,
        params: Map<String, String> = emptyMap(),
    ): JsonObject = withContext(Dispatchers.IO) {
        val url = buildAuthedUrl(session, endpoint, params)
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Ondune/0.9 (OpenSubsonic)")
            .get()
            .build()
        val body = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw OnduneException(FailureKind.NETWORK, "私有云服务返回 HTTP ${resp.code}")
                }
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, "无法连接服务器：${e.message ?: "网络异常"}")
        }
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse {
            throw OnduneException(FailureKind.INVALID_RESPONSE, "服务器未返回标准 Subsonic JSON，请检查地址")
        }
        val sub = root["subsonic-response"]?.asSubObj()
            ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "非兼容的 OpenSubsonic / Navidrome 服务端点")
        if (sub.subStr("status") != "ok") {
            val errObj = sub["error"]?.asSubObj()
            val code = errObj?.subInt("code") ?: -1
            val msg = errObj?.subStr("message").orEmpty().ifBlank { "认证失败 ($code)" }
            val kind = if (code == 40 || code == 41) FailureKind.SIGN_IN_REQUIRED else FailureKind.UNAVAILABLE
            throw OnduneException(kind, "私有云错误：$msg")
        }
        sub
    }

    private fun buildAuthedUrl(
        session: SubsonicSession,
        endpoint: String,
        extra: Map<String, String>,
    ): String {
        val salt = randomSalt()
        val token = md5Hex(session.password + salt)
        val base = session.serverUrl.trimEnd('/') + "/rest/" + endpoint.trimStart('/')
        val builder = base.toHttpUrlOrNull()?.newBuilder()
            ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "无效的服务器地址")
        builder.addQueryParameter("u", session.username)
        builder.addQueryParameter("t", token)
        builder.addQueryParameter("s", salt)
        builder.addQueryParameter("v", API_VERSION)
        builder.addQueryParameter("c", CLIENT_NAME)
        builder.addQueryParameter("f", "json")
        extra.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    private fun randomSalt(): String {
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val PREFIX = "sub_"
        const val API_VERSION = "1.16.1"
        const val CLIENT_NAME = "Ondune"

        fun isSubsonicId(id: String): Boolean = id.startsWith(PREFIX)

        fun normalizeServerUrl(raw: String): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return null
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) trimmed else "https://$trimmed"
            val parsed = withScheme.toHttpUrlOrNull() ?: return null
            return parsed.toString().trimEnd('/')
        }

        internal fun md5Hex(input: String): String =
            MessageDigest.getInstance("MD5").digest(input.encodeToByteArray())
                .joinToString("") { "%02x".format(it) }
    }
}

private fun JsonElement.asSubObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asSubArr(): JsonArray? = this as? JsonArray
private fun JsonObject.subStr(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.subInt(key: String): Int = (this[key] as? JsonPrimitive)?.intOrNull ?: 0
private fun JsonObject.subLong(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
