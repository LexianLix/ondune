package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.SearchResult
import app.ondune.music.core.model.SearchType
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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64

@Serializable
data class KuGouSession(
    val userId: String,
    val nickname: String,
    val avatarUrl: String? = null,
    val cookieHeader: String,
) {
    fun toUserProfile() = UserProfile(
        id = "kg_$userId",
        name = nickname.ifBlank { "酷狗用户 $userId" },
        avatarUrl = avatarUrl,
    )

    override fun toString() = "KuGouSession(userId=$userId, nickname=$nickname)"
}

data class SimpleStreamGrant(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

class KuGouApi(http: OkHttpClient) {
    private val client: OkHttpClient = http.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val defaultMid: String = md5("ondune-kugou-client-v1")

    suspend fun verifyCookie(rawCookie: String): KuGouSession = withContext(Dispatchers.IO) {
        val cleaned = rawCookie.trim().replace("\r", "").replace("\n", "; ")
        if (cleaned.isBlank()) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请提供有效的酷狗音乐 Cookie")
        }
        val uid = Regex("""(?:^|;\s*)(?:KugooID|userid|kugou_uid)=([^;\s]+)""").find(cleaned)?.groupValues?.get(1)
            ?: Regex("""(?:^|;\s*)t=([^;\s]+)""").find(cleaned)?.groupValues?.get(1)?.take(12)
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "未检测到酷狗登录凭证（KugooID / t）")
        val nick = Regex("""(?:^|;\s*)(?:nickname|KugooName)=([^;\s]+)""").find(cleaned)?.groupValues?.get(1)
            ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            ?.takeIf { it.isNotBlank() }
            ?: "酷狗用户 ${uid.takeLast(6)}"
        KuGouSession(
            userId = uid,
            nickname = nick,
            avatarUrl = null,
            cookieHeader = cleaned,
        )
    }

    suspend fun search(
        query: String,
        type: SearchType,
        page: Int,
        pageSize: Int,
    ): SearchResult = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(query, "UTF-8")
        when (type) {
            SearchType.SONG, SearchType.LYRIC -> {
                val url = "https://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword=$enc&page=$page&pagesize=$pageSize&showtype=1"
                val root = getJson(url, referer = "https://m.kugou.com/")
                val data = root["data"]?.asObj() ?: return@withContext SearchResult(type, page)
                val info = data["info"]?.asArr().orEmpty()
                val total = data.int("total")
                val songs = info.mapNotNull { elem -> parseSearchSong(elem.asObj()) }
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (page * pageSize < total && songs.isNotEmpty()) page + 1 else null,
                    songs = songs,
                )
            }
            SearchType.PLAYLIST -> {
                val url = "https://mobilecdn.kugou.com/api/v3/search/special?format=json&keyword=$enc&page=$page&pagesize=$pageSize"
                val root = getJson(url, referer = "https://m.kugou.com/")
                val data = root["data"]?.asObj() ?: return@withContext SearchResult(type, page)
                val info = data["info"]?.asArr().orEmpty()
                val total = data.int("total")
                val playlists = info.mapNotNull { elem ->
                    val o = elem.asObj() ?: return@mapNotNull null
                    val id = o.str("specialid").ifBlank { return@mapNotNull null }
                    Playlist(
                        id = "$PREFIX$id",
                        title = o.str("specialname").ifBlank { return@mapNotNull null },
                        coverUrl = o.str("imgurl").replace("{size}", "400").toHttps(),
                        description = o.str("intro"),
                        trackCount = o.int("songcount"),
                        source = AudioSource.KUGOU,
                    )
                }
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (page * pageSize < total && playlists.isNotEmpty()) page + 1 else null,
                    playlists = playlists,
                )
            }
            SearchType.ALBUM -> {
                val url = "https://mobilecdn.kugou.com/api/v3/search/album?format=json&keyword=$enc&page=$page&pagesize=$pageSize"
                val root = getJson(url, referer = "https://m.kugou.com/")
                val data = root["data"]?.asObj() ?: return@withContext SearchResult(type, page)
                val info = data["info"]?.asArr().orEmpty()
                val total = data.int("total")
                val albums = info.mapNotNull { elem ->
                    val o = elem.asObj() ?: return@mapNotNull null
                    val id = o.str("albumid").ifBlank { return@mapNotNull null }
                    val singer = o.str("singername")
                    val artists = if (singer.isNotBlank()) listOf(Artist("kg_a_$id", singer, source = AudioSource.KUGOU)) else emptyList()
                    Album(
                        mid = "${PREFIX}al_$id",
                        title = o.str("albumname").ifBlank { return@mapNotNull null },
                        artists = artists,
                        coverUrl = o.str("imgurl").replace("{size}", "400").toHttps(),
                        source = AudioSource.KUGOU,
                    )
                }
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (page * pageSize < total && albums.isNotEmpty()) page + 1 else null,
                    albums = albums,
                )
            }
            SearchType.ARTIST -> SearchResult(type, page)
        }
    }

    suspend fun resolveStreamUrl(song: Song, cookie: String?): SimpleStreamGrant? = withContext(Dispatchers.IO) {
        val hash = song.mediaMid.removePrefix(PREFIX).ifBlank { song.mid.removePrefix(PREFIX) }
        if (hash.isBlank()) return@withContext null
        val albumId = song.album?.mid?.removePrefix("${PREFIX}al_")?.takeIf { it.all(Char::isDigit) }.orEmpty()
        val url = buildString {
            append("https://wwwapi.kugou.com/yy/index.php?r=play/getdata&hash=").append(hash)
            if (albumId.isNotBlank()) append("&album_id=").append(albumId)
            append("&mid=").append(defaultMid)
        }
        val cookieHeader = buildString {
            append("kg_mid=").append(defaultMid)
            if (!cookie.isNullOrBlank()) {
                append("; ")
                append(cookie)
            }
        }
        val root = runCatching { getJson(url, referer = "https://www.kugou.com/", cookie = cookieHeader) }.getOrNull()
            ?: return@withContext null
        val data = root["data"]?.asObj() ?: return@withContext null
        val playUrl = data.str("play_url").ifBlank { data.str("play_backup_url") }.toHttps()
            ?: return@withContext null
        SimpleStreamGrant(
            url = playUrl,
            headers = mapOf(
                "Referer" to "https://www.kugou.com/",
                "User-Agent" to MOBILE_UA,
                "Cookie" to cookieHeader,
            ),
        )
    }

    suspend fun lyrics(song: Song): LyricData = withContext(Dispatchers.IO) {
        val hash = song.mediaMid.removePrefix(PREFIX).ifBlank { song.mid.removePrefix(PREFIX) }
        val keyword = URLEncoder.encode("${song.artists.firstOrNull()?.name.orEmpty()} - ${song.title}", "UTF-8")
        val dur = song.durationMs.coerceAtLeast(0L)
        val searchUrl = "https://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=$keyword&duration=$dur&hash=$hash"
        val searchRoot = runCatching { getJson(searchUrl, referer = "https://www.kugou.com/") }.getOrNull()
            ?: return@withContext LyricData(emptyList())
        val candidate = searchRoot["candidates"]?.asArr()?.firstOrNull()?.asObj()
            ?: return@withContext LyricData(emptyList())
        val id = candidate.str("id")
        val accesskey = candidate.str("accesskey")
        if (id.isBlank() || accesskey.isBlank()) return@withContext LyricData(emptyList())
        val dlUrl = "https://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$accesskey&fmt=lrc&charset=utf8"
        val dlRoot = runCatching { getJson(dlUrl, referer = "https://www.kugou.com/") }.getOrNull()
            ?: return@withContext LyricData(emptyList())
        val b64 = dlRoot.str("content").ifBlank { return@withContext LyricData(emptyList()) }
        val decoded = runCatching { Base64.getDecoder().decode(b64).decodeToString() }.getOrNull().orEmpty()
        if (decoded.isBlank()) LyricData(emptyList()) else LyricData(Lyrics.parse(decoded))
    }

    private fun parseSearchSong(o: JsonObject?): Song? {
        if (o == null) return null
        val hash = o.str("hash").ifBlank { return null }
        val title = o.str("songname").ifBlank { o.str("filename") }.ifBlank { return null }
        val singerRaw = o.str("singername")
        val artists = singerRaw.split("、", "/", "&", ",").map { it.trim() }.filter { it.isNotBlank() }
            .mapIndexed { idx, name -> Artist("kg_a_${hash}_$idx", name, source = AudioSource.KUGOU) }
        val albumId = o.str("album_id")
        val albumName = o.str("album_name")
        val durationMs = (o.long("duration") ?: 0L) * 1000L
        val qualities = buildSet {
            add(AudioQuality.STANDARD_128)
            if (o.str("320hash").isNotBlank()) add(AudioQuality.HQ_320)
            if (o.str("sqhash").isNotBlank()) add(AudioQuality.SQ_FLAC)
        }
        val privilege = o.int("privilege")
        val vipType = when {
            privilege >= 10 -> VipType.VIP
            privilege == 8 -> VipType.NONE
            else -> VipType.UNKNOWN
        }
        return Song(
            mid = "$PREFIX$hash",
            id = hash.hashCode().toLong() and 0x7fffffffL,
            title = title,
            artists = artists,
            album = albumId.takeIf { it.isNotBlank() && it != "0" }?.let {
                Album("${PREFIX}al_$it", albumName, artists, source = AudioSource.KUGOU)
            },
            coverUrl = null,
            durationMs = durationMs,
            availableQualities = qualities,
            vipType = vipType,
            mediaMid = hash,
            source = AudioSource.KUGOU,
        )
    }

    private fun getJson(url: String, referer: String, cookie: String? = null): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("User-Agent", MOBILE_UA)
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
            .get()
            .build()
        val body = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "酷狗接口返回 HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接酷狗音乐服务")
        }
        return runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse {
            throw OnduneException(FailureKind.INVALID_RESPONSE, "酷狗接口返回了无法解析的数据")
        }
    }

    private fun md5(input: String): String =
        MessageDigest.getInstance("MD5").digest(input.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val PREFIX = "kg_"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun isKuGouId(id: String): Boolean = id.startsWith(PREFIX)
    }
}

private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asArr(): JsonArray? = this as? JsonArray
private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
private fun JsonObject.int(key: String, default: Int = 0): Int = (this[key] as? JsonPrimitive)?.intOrNull ?: default
private fun String.toHttps(): String? = trim().takeIf { it.isNotBlank() }?.let {
    when {
        it.startsWith("http://") -> "https://" + it.removePrefix("http://")
        it.startsWith("//") -> "https:$it"
        else -> it
    }
}
