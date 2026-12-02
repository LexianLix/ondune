package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.LyricLine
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

@Serializable
data class KuWoSession(
    val userId: String,
    val nickname: String,
    val avatarUrl: String? = null,
    val cookieHeader: String,
) {
    fun toUserProfile() = UserProfile(
        id = "kw_$userId",
        name = nickname.ifBlank { "酷我用户 $userId" },
        avatarUrl = avatarUrl,
    )

    override fun toString() = "KuWoSession(userId=$userId, nickname=$nickname)"
}

class KuWoApi(http: OkHttpClient) {
    private val client: OkHttpClient = http.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun verifyCookie(rawCookie: String): KuWoSession = withContext(Dispatchers.IO) {
        val cleaned = rawCookie.trim().replace("\r", "").replace("\n", "; ")
        if (cleaned.isBlank()) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请提供有效的酷我音乐 Cookie")
        }
        val uid = Regex("""(?:^|;\s*)(?:userid|uid|websid|kw_token)=([^;\s]+)""").find(cleaned)?.groupValues?.get(1)
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "未检测到酷我登录凭证（userid / websid / kw_token）")
        val nick = Regex("""(?:^|;\s*)(?:uname|nickname)=([^;\s]+)""").find(cleaned)?.groupValues?.get(1)
            ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            ?.takeIf { it.isNotBlank() }
            ?: "酷我用户 ${uid.takeLast(6)}"
        KuWoSession(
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
        val pn = (page - 1).coerceAtLeast(0)
        when (type) {
            SearchType.SONG, SearchType.LYRIC -> {
                val url = "https://search.kuwo.cn/r.s?client=kt&all=$enc&pn=$pn&rn=$pageSize&uid=0&ver=kwplayer_ar_9.9.9&vipver=1&show_copyright_off=1&newver=1&ft=music&cluster=0&strategy=2012&encoding=utf8&rformat=json&vermerge=1&mobi=1"
                val root = getJson(url)
                val abslist = root["abslist"]?.asKwArr().orEmpty()
                val total = root.kwStr("TOTAL").toIntOrNull() ?: 0
                val songs = abslist.mapNotNull { parseSearchSong(it.asKwObj()) }
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if ((pn + 1) * pageSize < total && songs.isNotEmpty()) page + 1 else null,
                    songs = songs,
                )
            }
            SearchType.PLAYLIST -> {
                val url = "https://search.kuwo.cn/r.s?all=$enc&ft=playlist&itemset=web_2013&client=kt&pn=$pn&rn=$pageSize&rformat=json&encoding=utf8"
                val root = getJson(url)
                val list = root["abslist"]?.asKwArr().orEmpty()
                val total = root.kwStr("TOTAL").toIntOrNull() ?: 0
                val playlists = list.mapNotNull { elem ->
                    val o = elem.asKwObj() ?: return@mapNotNull null
                    val id = o.kwStr("playlistid").ifBlank { return@mapNotNull null }
                    Playlist(
                        id = "$PREFIX$id",
                        title = o.kwStr("name").decodeHtmlEntities().ifBlank { return@mapNotNull null },
                        coverUrl = o.kwStr("pic").toKwHttps(),
                        description = o.kwStr("intro").decodeHtmlEntities(),
                        trackCount = o.kwStr("songnum").toIntOrNull() ?: 0,
                        source = AudioSource.KUWO,
                    )
                }
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if ((pn + 1) * pageSize < total && playlists.isNotEmpty()) page + 1 else null,
                    playlists = playlists,
                )
            }
            SearchType.ALBUM -> {
                val url = "https://search.kuwo.cn/r.s?all=$enc&ft=album&itemset=web_2013&client=kt&pn=$pn&rn=$pageSize&rformat=json&encoding=utf8"
                val root = getJson(url)
                val list = root["albumlist"]?.asKwArr().orEmpty()
                val total = root.kwStr("total").toIntOrNull() ?: 0
                val albums = list.mapNotNull { elem ->
                    val o = elem.asKwObj() ?: return@mapNotNull null
                    val id = o.kwStr("albumid").ifBlank { return@mapNotNull null }
                    val artist = o.kwStr("artist").decodeHtmlEntities()
                    val pic = o.kwStr("pic").let { p ->
                        if (p.startsWith("http")) p.toKwHttps() else if (p.isNotBlank()) "https://img1.kuwo.cn/star/albumcover/$p" else null
                    }
                    Album(
                        mid = "${PREFIX}al_$id",
                        title = o.kwStr("name").decodeHtmlEntities().ifBlank { return@mapNotNull null },
                        artists = if (artist.isNotBlank()) listOf(Artist("kw_a_$id", artist, source = AudioSource.KUWO)) else emptyList(),
                        coverUrl = pic,
                        source = AudioSource.KUWO,
                    )
                }
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if ((pn + 1) * pageSize < total && albums.isNotEmpty()) page + 1 else null,
                    albums = albums,
                )
            }
            SearchType.ARTIST -> SearchResult(type, page)
        }
    }

    suspend fun resolveStreamUrl(song: Song, quality: AudioQuality, cookie: String?): SimpleStreamGrant? =
        withContext(Dispatchers.IO) {
            val rid = song.mediaMid.removePrefix(PREFIX).ifBlank { song.mid.removePrefix(PREFIX) }
                .removePrefix("MUSIC_")
            if (rid.isBlank()) return@withContext null
            val br = when (quality) {
                AudioQuality.HQ_320, AudioQuality.SQ_FLAC, AudioQuality.HIRES, AudioQuality.MASTER -> "320kmp3"
                AudioQuality.STANDARD_128 -> "128kmp3"
            }
            val url = "https://antiserver.kuwo.cn/anti.s?type=convert_url3&rid=$rid&format=mp3&br=$br"
            val root = runCatching { getJson(url, cookie = cookie) }.getOrNull() ?: return@withContext null
            val streamUrl = root.kwStr("url").toKwHttps() ?: return@withContext null
            SimpleStreamGrant(
                url = streamUrl,
                headers = buildMap {
                    put("Referer", "https://www.kuwo.cn/")
                    put("User-Agent", WEB_UA)
                    if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                },
            )
        }

    suspend fun lyrics(song: Song): LyricData = withContext(Dispatchers.IO) {
        val rid = song.mediaMid.removePrefix(PREFIX).ifBlank { song.mid.removePrefix(PREFIX) }
            .removePrefix("MUSIC_")
        if (rid.isBlank()) return@withContext LyricData(emptyList())
        val url = "https://m.kuwo.cn/newh5/singles/songinfoandlrc?musicId=$rid&httpsStatus=1"
        val root = runCatching { getJson(url) }.getOrNull() ?: return@withContext LyricData(emptyList())
        val lrcList = root["data"]?.asKwObj()?.get("lrclist")?.asKwArr().orEmpty()
        if (lrcList.isEmpty()) return@withContext LyricData(emptyList())
        val rawLines = lrcList.mapNotNull { elem ->
            val o = elem.asKwObj() ?: return@mapNotNull null
            val sec = o.kwStr("time").toDoubleOrNull() ?: return@mapNotNull null
            val text = o.kwStr("lineLyric").trim().ifBlank { return@mapNotNull null }
            val startMs = (sec * 1000.0).toLong().coerceAtLeast(0L)
            LyricLine(text = text, startMs = startMs, endMs = startMs)
        }.sortedBy { it.startMs }
        val timed = rawLines.mapIndexed { idx, line ->
            val end = rawLines.getOrNull(idx + 1)?.startMs ?: (line.startMs + 3500L)
            line.copy(endMs = end.coerceAtLeast(line.startMs + 100L))
        }
        LyricData(timed)
    }

    private fun parseSearchSong(o: JsonObject?): Song? {
        if (o == null) return null
        val rid = o.kwStr("MUSICRID").removePrefix("MUSIC_").ifBlank { o.kwStr("DC_TARGETID") }
        if (rid.isBlank()) return null
        val title = o.kwStr("SONGNAME").ifBlank { o.kwStr("NAME") }.decodeHtmlEntities().ifBlank { return null }
        val artistRaw = o.kwStr("ARTIST").decodeHtmlEntities()
        val artists = artistRaw.split("&", "/", "、").map { it.trim() }.filter { it.isNotBlank() }
            .mapIndexed { idx, name -> Artist("kw_a_${rid}_$idx", name, source = AudioSource.KUWO) }
        val albumId = o.kwStr("ALBUMID")
        val albumName = o.kwStr("ALBUM").decodeHtmlEntities()
        val cover = o.kwStr("hts_MVPIC").ifBlank {
            val rawPic = o.kwStr("web_albumpic_short")
            if (rawPic.isNotBlank()) "https://img1.kuwo.cn/star/albumcover/$rawPic" else ""
        }.toKwHttps()
        val durSec = o.kwStr("DURATION").toLongOrNull() ?: 0L
        val payFlag = o.kwStr("payInfo").contains("play\":\"1100") || o.kwStr("ONLINE") == "0"
        val vipType = if (payFlag) VipType.VIP else VipType.UNKNOWN
        return Song(
            mid = "$PREFIX$rid",
            id = rid.toLongOrNull() ?: (rid.hashCode().toLong() and 0x7fffffffL),
            title = title,
            artists = artists,
            album = albumId.takeIf { it.isNotBlank() && it != "0" }?.let {
                Album("${PREFIX}al_$it", albumName, artists, cover, source = AudioSource.KUWO)
            },
            coverUrl = cover,
            durationMs = durSec * 1000L,
            availableQualities = setOf(AudioQuality.STANDARD_128, AudioQuality.HQ_320),
            vipType = vipType,
            mediaMid = rid,
            source = AudioSource.KUWO,
        )
    }

    private fun getJson(url: String, cookie: String? = null): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Referer", "https://www.kuwo.cn/")
            .header("User-Agent", WEB_UA)
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
            .get()
            .build()
        val body = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "酷我接口返回 HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接酷我音乐服务")
        }
        // KuWo search sometimes returns single-quoted JSON keys/values
        val normalized = body.trim()
        return runCatching { json.parseToJsonElement(normalized).jsonObject }.getOrElse {
            throw OnduneException(FailureKind.INVALID_RESPONSE, "酷我接口返回了无法解析的数据")
        }
    }

    companion object {
        const val PREFIX = "kw_"
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        fun isKuWoId(id: String): Boolean = id.startsWith(PREFIX)
    }
}

private fun JsonElement.asKwObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asKwArr(): JsonArray? = this as? JsonArray
private fun JsonObject.kwStr(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun String.toKwHttps(): String? = trim().takeIf { it.isNotBlank() }?.let {
    when {
        it.startsWith("http://") -> "https://" + it.removePrefix("http://")
        it.startsWith("//") -> "https:$it"
        else -> it
    }
}

private fun String.decodeHtmlEntities(): String = this
    .replace("&amp;", "&")
    .replace("&nbsp;", " ")
    .replace("&quot;", "\"")
    .replace("&apos;", "'")
    .replace("&#39;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
