package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

data class ParsedPlaylistShare(
    val source: AudioSource,
    val remoteId: String,
    val resolvedUrl: String,
)

class ShareLinkParser(http: OkHttpClient) {
    private val followClient: OkHttpClient = http.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun resolveShareTarget(input: String): ParsedPlaylistShare = withContext(Dispatchers.IO) {
        val trimmed = input.trim()
        // Support direct numeric ID or prefixed ID if user pasted a URL or raw share copy
        val extractedUrl = extractUrl(trimmed)
            ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "未检测到有效歌单链接，请粘贴 QQ 音乐 / 网易云 / 酷狗 / 酷我歌单分享文案或链接")

        // Try direct URL match first before making any network call
        parseCanonicalUrl(extractedUrl)?.let { return@withContext it }

        // Follow short-link redirects (163cn.tv, c6.y.qq.com, t1.kugou.com, etc.)
        val req = Request.Builder()
            .url(extractedUrl)
            .header("User-Agent", MOBILE_UA)
            .get()
            .build()
        val (finalUrl, htmlSnippet) = try {
            followClient.newCall(req).execute().use { resp ->
                val url = resp.request.url.toString()
                val body = resp.body?.string()?.take(65_536).orEmpty()
                url to body
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "短链接解析失败，请检查网络连接")
        }

        parseCanonicalUrl(finalUrl)?.let { return@withContext it }
        parseFromHtmlFallback(finalUrl, htmlSnippet)?.let { return@withContext it }

        throw OnduneException(
            FailureKind.INVALID_RESPONSE,
            "暂无法识别该链接对应的歌单（已解析至 ${finalUrl.take(64)}），请确认粘贴的是歌单分享链接",
        )
    }

    suspend fun fetchKuGouPlaylist(idOrGcid: String): Pair<Playlist, List<Song>> = withContext(Dispatchers.IO) {
        val isNumeric = idOrGcid.all(Char::isDigit)
        if (isNumeric) {
            val url = "https://m.kugou.com/plist/list/$idOrGcid?json=true"
            val root = getJson(url, referer = "https://m.kugou.com/")
            val info = root["info"]?.asObj()?.get("list")?.asObj()
            val title = info?.str("specialname")?.ifBlank { "酷狗导入歌单" } ?: "酷狗导入歌单"
            val cover = info?.str("imgurl")?.replace("{size}", "400")?.toHttps()
            val desc = info?.str("intro").orEmpty()
            val listItems = root["list"]?.asObj()?.get("list")?.asObj()?.get("info")?.asArr().orEmpty()
            val songs = listItems.mapIndexedNotNull { idx, elem ->
                val item = elem.asObj() ?: return@mapIndexedNotNull null
                val hash = item.str("hash").ifBlank { "kg_${idOrGcid}_$idx" }
                val rawName = item.str("filename").ifBlank { item.str("songname") }
                val (artistNames, songTitle) = splitDashTitle(rawName)
                val durationMs = (item.long("duration") ?: 0L) * 1000L
                val albumId = item.str("album_id")
                val artists = artistNames.mapIndexed { aIdx, n ->
                    Artist(mid = "kg_a_${hash}_$aIdx", name = n, source = AudioSource.KUGOU)
                }
                Song(
                    mid = "kg_$hash",
                    id = hash.hashCode().toLong() and 0x7fffffffL,
                    title = songTitle,
                    artists = artists,
                    album = albumId.takeIf { it.isNotBlank() && it != "0" }?.let {
                        Album(mid = "kg_al_$it", title = item.str("remark"), artists = artists, source = AudioSource.KUGOU)
                    },
                    coverUrl = cover,
                    durationMs = durationMs,
                    availableQualities = setOf(AudioQuality.STANDARD_128),
                    mediaMid = hash,
                    source = AudioSource.KUGOU,
                )
            }
            if (songs.isEmpty()) {
                throw OnduneException(FailureKind.UNAVAILABLE, "该酷狗歌单暂无可读取曲目或为私密歌单")
            }
            return@withContext Playlist(
                id = "kg_$idOrGcid",
                title = title,
                coverUrl = cover,
                description = desc,
                trackCount = songs.size,
                source = AudioSource.KUGOU,
            ) to songs
        }
        // Global collection ID fallback (kugou v2 share links)
        val metaUrl = "https://pubsongscdn.kugou.com/v2/get_other_list_file?plat=2&type=1&area_code=1&global_collection_id=$idOrGcid&page=1&pagesize=200"
        val root = getJson(metaUrl, referer = "https://m.kugou.com/")
        val data = root["data"]?.asObj()
        val infoList = data?.get("info")?.asArr().orEmpty()
        val songs = infoList.mapIndexedNotNull { idx, elem ->
            val item = elem.asObj() ?: return@mapIndexedNotNull null
            val hash = item.str("hash").ifBlank { "kg_${idOrGcid}_$idx" }
            val rawName = item.str("name").ifBlank { item.str("filename") }
            val (artistNames, songTitle) = splitDashTitle(rawName)
            val artists = artistNames.mapIndexed { aIdx, n ->
                Artist(mid = "kg_a_${hash}_$aIdx", name = n, source = AudioSource.KUGOU)
            }
            val cover = item.str("cover").replace("{size}", "400").toHttps()
            Song(
                mid = "kg_$hash",
                id = hash.hashCode().toLong() and 0x7fffffffL,
                title = songTitle,
                artists = artists,
                coverUrl = cover,
                durationMs = item.long("timelen") ?: 0L,
                availableQualities = setOf(AudioQuality.STANDARD_128),
                mediaMid = hash,
                source = AudioSource.KUGOU,
            )
        }
        if (songs.isEmpty()) {
            throw OnduneException(FailureKind.UNAVAILABLE, "未能从酷狗歌单读取曲目，请确认歌单已设为公开")
        }
        val title = data?.str("name")?.ifBlank { "酷狗导入歌单" } ?: "酷狗导入歌单"
        val cover = songs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
        Playlist(
            id = "kg_$idOrGcid",
            title = title,
            coverUrl = cover,
            trackCount = songs.size,
            source = AudioSource.KUGOU,
        ) to songs
    }

    suspend fun fetchKuWoPlaylist(pid: String): Pair<Playlist, List<Song>> = withContext(Dispatchers.IO) {
        val url = "https://nplserver.kuwo.cn/pl.svc?op=getlistinfo&pid=$pid&pn=0&rn=200&encode=utf8&keyset=pl2012&identity=kuwo&pcmp4=1&newver=1"
        val root = getJson(url, referer = "https://www.kuwo.cn/")
        val title = root.str("title").ifBlank { "酷我导入歌单" }
        val cover = root.str("pic").toHttps()
        val desc = root.str("info")
        val musicList = root["musiclist"]?.asArr().orEmpty()
        val songs = musicList.mapNotNull { elem ->
            val item = elem.asObj() ?: return@mapNotNull null
            val rid = item.str("id").ifBlank { return@mapNotNull null }
            val name = item.str("name").ifBlank { return@mapNotNull null }
            val artistStr = item.str("artist")
            val artists = artistStr.split("&", "/", "、").map { it.trim() }.filter { it.isNotBlank() }
                .mapIndexed { idx, n -> Artist(mid = "kw_a_${rid}_$idx", name = n, source = AudioSource.KUWO) }
            val albumName = item.str("album")
            val albumId = item.str("albumid")
            val durationSec = item.long("duration") ?: 0L
            Song(
                mid = "kw_$rid",
                id = rid.toLongOrNull() ?: (rid.hashCode().toLong() and 0x7fffffffL),
                title = name,
                artists = artists,
                album = albumName.takeIf { it.isNotBlank() }?.let {
                    Album(mid = "kw_al_${albumId.ifBlank { rid }}", title = it, artists = artists, source = AudioSource.KUWO)
                },
                coverUrl = cover,
                durationMs = durationSec * 1000L,
                availableQualities = setOf(AudioQuality.STANDARD_128),
                mediaMid = rid,
                source = AudioSource.KUWO,
            )
        }
        if (songs.isEmpty()) {
            throw OnduneException(FailureKind.UNAVAILABLE, "该酷我歌单暂无可读取曲目或为私密歌单")
        }
        Playlist(
            id = "kw_$pid",
            title = title,
            coverUrl = cover,
            description = desc,
            trackCount = songs.size,
            source = AudioSource.KUWO,
        ) to songs
    }

    private fun getJson(url: String, referer: String): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Referer", referer)
            .header("User-Agent", MOBILE_UA)
            .get()
            .build()
        val body = try {
            followClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "歌单接口返回 HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "网络连接失败")
        }
        return runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse {
            throw OnduneException(FailureKind.INVALID_RESPONSE, "歌单响应格式异常")
        }
    }

    companion object {
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val urlRegex = Regex("""https?://[^\s"'<>]+""")

        private val qqIdRegexes = listOf(
            Regex("""[?&](?:id|disstid|tid)=(\d{5,})"""),
            Regex("""/details/(\d{5,})"""),
            Regex("""/playlist/(\d{5,})"""),
        )
        private val netEaseIdRegexes = listOf(
            Regex("""playlist\?[^#]*\bid=(\d{5,})"""),
            Regex("""/playlist/(\d{5,})"""),
            Regex("""[?&]id=(\d{5,})"""),
        )
        private val kugouGcidRegex = Regex("""(?:global_collection_id|gcid)=([a-zA-Z0-9_-]{8,})""")
        private val kugouSpecialRegex = Regex("""(?:special/single/|plist/list/|specialid=)(\d{4,})""")
        private val kuwoPidRegex = Regex("""(?:playlist_detail/|playlist/|pid=)(\d{4,})""")

        fun extractUrl(text: String): String? =
            urlRegex.find(text)?.value?.trimEnd(')', ']', '】', '）', ',', '.', '，', '。', '!', '！')

        fun parseCanonicalUrl(url: String): ParsedPlaylistShare? {
            val lower = url.lowercase()
            return when {
                "qq.com" in lower -> {
                    val id = qqIdRegexes.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }
                    id?.let { ParsedPlaylistShare(AudioSource.QQ_MUSIC, it, url) }
                }
                "163.com" in lower -> {
                    val id = netEaseIdRegexes.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }
                    id?.let { ParsedPlaylistShare(AudioSource.NETEASE, it, url) }
                }
                "kugou.com" in lower -> {
                    val id = kugouGcidRegex.find(url)?.groupValues?.get(1)
                        ?: kugouSpecialRegex.find(url)?.groupValues?.get(1)
                    id?.let { ParsedPlaylistShare(AudioSource.KUGOU, it, url) }
                }
                "kuwo.cn" in lower -> {
                    val id = kuwoPidRegex.find(url)?.groupValues?.get(1)
                    id?.let { ParsedPlaylistShare(AudioSource.KUWO, it, url) }
                }
                else -> null
            }
        }

        private fun parseFromHtmlFallback(url: String, html: String): ParsedPlaylistShare? {
            val lower = url.lowercase()
            if ("kugou.com" in lower) {
                val gcid = Regex(""""global_collection_id"\s*:\s*"([a-zA-Z0-9_-]{8,})"""").find(html)?.groupValues?.get(1)
                if (gcid != null) return ParsedPlaylistShare(AudioSource.KUGOU, gcid, url)
                val sid = Regex(""""specialid"\s*:\s*(\d{4,})""").find(html)?.groupValues?.get(1)
                if (sid != null) return ParsedPlaylistShare(AudioSource.KUGOU, sid, url)
            }
            if ("qq.com" in lower) {
                val tid = Regex(""""disstid"\s*:\s*"?(\d{5,})"?""").find(html)?.groupValues?.get(1)
                if (tid != null) return ParsedPlaylistShare(AudioSource.QQ_MUSIC, tid, url)
            }
            if ("163.com" in lower) {
                val pid = Regex("""playlist\?id=(\d{5,})""").find(html)?.groupValues?.get(1)
                if (pid != null) return ParsedPlaylistShare(AudioSource.NETEASE, pid, url)
            }
            return null
        }

        internal fun splitDashTitle(raw: String): Pair<List<String>, String> {
            val parts = raw.split(" - ", limit = 2)
            return if (parts.size == 2) {
                val artists = parts[0].split("、", "/", "&", ",").map { it.trim() }.filter { it.isNotBlank() }
                artists to parts[1].trim()
            } else {
                emptyList<String>() to raw.trim()
            }
        }
    }
}

private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asArr(): JsonArray? = this as? JsonArray
private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
private fun String.toHttps(): String? = trim().takeIf { it.isNotBlank() }?.let {
    when {
        it.startsWith("http://") -> "https://" + it.removePrefix("http://")
        it.startsWith("//") -> "https:$it"
        else -> it
    }
}
