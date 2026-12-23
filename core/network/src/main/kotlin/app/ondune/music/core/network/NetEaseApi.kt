package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.ArtistDetails
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.Comment
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.LyricLine
import app.ondune.music.core.model.LyricWord
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Page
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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.math.BigInteger
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

@Serializable
data class NetEaseSession(
    val userId: Long,
    val nickname: String,
    val avatarUrl: String? = null,
    val musicU: String,
    val cookieHeader: String,
) {
    fun toUserProfile() = UserProfile(
        id = "ne_$userId",
        name = nickname.ifBlank { "网易云用户 $userId" },
        avatarUrl = avatarUrl,
    )

    override fun toString() = "NetEaseSession(userId=$userId, nickname=$nickname)"
}

data class NetEaseStreamGrant(
    val url: String,
    val headers: Map<String, String>,
    val isTrial: Boolean = false,
    val actualQuality: AudioQuality? = null,
)

enum class NetEaseQrStatus {
    WAITING_SCAN,
    WAITING_CONFIRM,
    COMPLETED,
    EXPIRED,
}

data class NetEaseQrPollResult(
    val status: NetEaseQrStatus,
    val nickname: String? = null,
    val avatarUrl: String? = null,
    val session: NetEaseSession? = null,
)

class NetEaseApi(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val random = SecureRandom()

    suspend fun createQrKey(): String {
        val payload = buildJsonObject { put("type", 1) }.toString()
        val (root, _) = postWeapiWithCookies("https://music.163.com/weapi/login/qrcode/unikey", payload, null)
        val unikey = root.str("unikey")
        if (unikey.isBlank()) {
            throw OnduneException(FailureKind.UNAVAILABLE, "获取网易云登录二维码失败，请稍后重试")
        }
        return unikey
    }

    fun qrLoginUrl(unikey: String): String = "https://music.163.com/login?codekey=$unikey"

    suspend fun pollQrStatus(unikey: String): NetEaseQrPollResult {
        val payload = buildJsonObject {
            put("key", unikey)
            put("type", 1)
        }.toString()
        val (root, setCookies) = postWeapiWithCookies(
            "https://music.163.com/weapi/login/qrcode/client/login",
            payload,
            null,
            allowNon200 = true,
        )
        return when (root.int("code", -1)) {
            800 -> NetEaseQrPollResult(NetEaseQrStatus.EXPIRED)
            801 -> NetEaseQrPollResult(NetEaseQrStatus.WAITING_SCAN)
            802 -> NetEaseQrPollResult(
                status = NetEaseQrStatus.WAITING_CONFIRM,
                nickname = root.str("nickname").takeIf { it.isNotBlank() },
                avatarUrl = root.str("avatarUrl").toHttps(),
            )
            803 -> {
                val mergedCookie = mergeSetCookies(null, setCookies)
                val session = verifyCookie(mergedCookie)
                NetEaseQrPollResult(
                    status = NetEaseQrStatus.COMPLETED,
                    nickname = session.nickname,
                    avatarUrl = session.avatarUrl,
                    session = session,
                )
            }
            else -> NetEaseQrPollResult(NetEaseQrStatus.WAITING_SCAN)
        }
    }

    suspend fun sendSmsCaptcha(phone: String, ctcode: Int = 86) {
        val clean = phone.trim()
        require(clean.matches(Regex("[0-9]{5,20}"))) { "请输入有效的手机号" }
        val payload = buildJsonObject {
            put("cellphone", clean)
            put("ctcode", ctcode.toString())
        }.toString()
        val (root, _) = postWeapiWithCookies(
            "https://music.163.com/weapi/sms/captcha/sent",
            payload,
            null,
            allowNon200 = true,
        )
        val code = root.int("code", -1)
        if (code != 200) {
            val msg = root.str("message").ifBlank { root.str("msg") }.ifBlank { "发送网易云验证码失败 ($code)" }
            throw OnduneException(FailureKind.UNAVAILABLE, msg)
        }
    }

    suspend fun loginWithSmsCaptcha(phone: String, captcha: String, ctcode: Int = 86): NetEaseSession {
        val cleanPhone = phone.trim()
        val cleanCaptcha = captcha.trim()
        require(cleanPhone.matches(Regex("[0-9]{5,20}"))) { "请输入有效的手机号" }
        require(cleanCaptcha.matches(Regex("[0-9]{4,8}"))) { "请输入 4–8 位短信验证码" }
        val payload = buildJsonObject {
            put("phone", cleanPhone)
            put("countrycode", ctcode.toString())
            put("captcha", cleanCaptcha)
            put("rememberLogin", "true")
        }.toString()
        val (root, setCookies) = postWeapiWithCookies(
            "https://music.163.com/weapi/w/login/cellphone",
            payload,
            null,
            allowNon200 = true,
        )
        val code = root.int("code", -1)
        if (code != 200) {
            val msg = root.str("message").ifBlank { root.str("msg") }.ifBlank { "网易云短信登录失败 ($code)" }
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, msg)
        }
        val cookieHeader = mergeSetCookies(null, setCookies)
        if (extractMusicU(cookieHeader).isNullOrBlank()) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "登录响应未包含 MUSIC_U，建议使用网易云扫码登录")
        }
        val profile = root["profile"]?.asObjectOrNull()
        val uid = profile?.long("userId") ?: root["account"]?.asObjectOrNull()?.long("id")
        return if (uid != null && uid > 0L) {
            NetEaseSession(
                userId = uid,
                nickname = profile?.str("nickname")?.takeIf { it.isNotBlank() } ?: "网易云用户",
                avatarUrl = profile?.str("avatarUrl")?.toHttps(),
                musicU = extractMusicU(cookieHeader)!!,
                cookieHeader = cookieHeader,
            )
        } else {
            verifyCookie(cookieHeader)
        }
    }

    suspend fun likeSong(songId: Long, like: Boolean, cookieHeader: String) {
        if (songId <= 0L) return
        val payload = buildJsonObject {
            put("alg", "itembased")
            put("trackId", songId)
            put("like", like)
            put("time", "25")
        }.toString()
        val (root, _) = postWeapiWithCookies(
            "https://music.163.com/weapi/radio/like",
            payload,
            cookieHeader,
            allowNon200 = true,
        )
        val code = root.int("code", -1)
        if (code != 200) {
            throw OnduneException(FailureKind.UNAVAILABLE, "网易云收藏同步失败 ($code)")
        }
    }

    suspend fun refreshLogin(cookie: String): String? = runCatching {
        val (root, setCookies) = postWeapiWithCookies(
            "https://music.163.com/weapi/login/token/refresh",
            "{}",
            cookie,
            allowNon200 = true,
        )
        if (root.int("code", -1) == 200 && setCookies.isNotEmpty()) {
            val merged = mergeSetCookies(cookie, setCookies)
            merged.takeIf { !extractMusicU(it).isNullOrBlank() }
        } else null
    }.getOrNull()

    suspend fun verifyCookie(rawCookie: String): NetEaseSession {
        val cookieHeader = normalizeCookieHeader(rawCookie)
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "未在 Cookie 中检测到有效的 MUSIC_U 凭证")
        val musicU = extractMusicU(cookieHeader)
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "未检测到 MUSIC_U 凭证")
        val root = postWeapi("https://music.163.com/weapi/w/nuser/account/get", "{}", cookieHeader)
        val profile = root["profile"]?.asObjectOrNull()
        val account = root["account"]?.asObjectOrNull()
        val uid = profile?.long("userId") ?: account?.long("id")
            ?: throw OnduneException(FailureKind.SESSION_EXPIRED, "网易云登录凭证无效或已过期，请重新登录")
        if (uid <= 0L) {
            throw OnduneException(FailureKind.SESSION_EXPIRED, "网易云登录凭证无效或已过期，请重新登录")
        }
        val nickname = profile?.str("nickname")?.takeIf { it.isNotBlank() } ?: "网易云用户"
        val avatar = profile?.str("avatarUrl")?.toHttps()
        return NetEaseSession(
            userId = uid,
            nickname = nickname,
            avatarUrl = avatar,
            musicU = musicU,
            cookieHeader = cookieHeader,
        )
    }

    suspend fun userPlaylists(uid: Long, cookie: String): Pair<List<Playlist>, List<Playlist>> {
        val payload = buildJsonObject {
            put("uid", uid)
            put("limit", 100)
            put("offset", 0)
            put("includeVideo", true)
        }.toString()
        val root = postWeapi("https://music.163.com/weapi/user/playlist", payload, cookie)
        val items = root["playlist"]?.asArrayOrNull().orEmpty().mapNotNull { it.asObjectOrNull() }
        val owned = mutableListOf<Playlist>()
        val collected = mutableListOf<Playlist>()
        items.forEach { obj ->
            val id = obj.long("id") ?: return@forEach
            val creatorId = obj["creator"]?.asObjectOrNull()?.long("userId")
            val isOwned = creatorId == uid
            val pl = Playlist(
                id = "$PREFIX$id",
                title = obj.str("name").ifBlank { "网易云歌单" },
                coverUrl = obj.str("coverImgUrl").toHttps(),
                description = obj.str("description"),
                trackCount = obj.int("trackCount"),
                isOwned = isOwned,
                isCollected = !isOwned,
                source = AudioSource.NETEASE,
            )
            if (isOwned) owned += pl else collected += pl
        }
        return owned to collected
    }

    suspend fun playlistDetail(playlistId: Long, cookie: String?): Pair<Playlist, List<Song>> {
        val payload = buildJsonObject {
            put("id", playlistId)
            put("n", 1000)
            put("s", 8)
        }.toString()
        val root = postWeapi("https://music.163.com/weapi/v6/playlist/detail", payload, cookie)
        val plObj = root["playlist"]?.asObjectOrNull()
            ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "未能读取网易云歌单信息")
        val initialTracks = plObj["tracks"]?.asArrayOrNull().orEmpty().mapNotNull { parseSong(it.asObjectOrNull()) }
        val trackIds = plObj["trackIds"]?.asArrayOrNull().orEmpty()
            .mapNotNull { it.asObjectOrNull()?.long("id") }
        val songs = if (trackIds.size > initialTracks.size) {
            val loadedIds = initialTracks.map { it.id }.toHashSet()
            val missing = trackIds.filterNot { it in loadedIds }.take(200)
            if (missing.isEmpty()) initialTracks else initialTracks + fetchSongsByIds(missing, cookie)
        } else initialTracks

        val playlist = Playlist(
            id = "$PREFIX$playlistId",
            title = plObj.str("name").ifBlank { "网易云歌单" },
            coverUrl = plObj.str("coverImgUrl").toHttps() ?: songs.firstOrNull()?.coverUrl,
            description = plObj.str("description"),
            trackCount = plObj.int("trackCount").takeIf { it > 0 } ?: songs.size,
            source = AudioSource.NETEASE,
        )
        return playlist to songs
    }

    suspend fun fetchSongsByIds(ids: List<Long>, cookie: String?): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val result = mutableListOf<Song>()
        ids.chunked(100).forEach { chunk ->
            val cField = chunk.joinToString(",", "[", "]") { """{"id":$it}""" }
            val payload = buildJsonObject { put("c", cField) }.toString()
            val root = postWeapi("https://music.163.com/weapi/v3/song/detail", payload, cookie)
            root["songs"]?.asArrayOrNull().orEmpty().mapNotNull { parseSong(it.asObjectOrNull()) }
                .forEach { result += it }
        }
        return result
    }

    suspend fun search(
        query: String,
        type: SearchType,
        page: Int,
        pageSize: Int,
        cookie: String?,
    ): SearchResult {
        val neType = when (type) {
            SearchType.SONG -> 1
            SearchType.ALBUM -> 10
            SearchType.ARTIST -> 100
            SearchType.PLAYLIST -> 1000
            SearchType.LYRIC -> 1006
        }
        val offset = ((page - 1).coerceAtLeast(0)) * pageSize
        val payload = buildJsonObject {
            put("s", query)
            put("type", neType)
            put("limit", pageSize)
            put("offset", offset)
            put("total", true)
        }.toString()
        val root = postWeapi("https://music.163.com/weapi/cloudsearch/get/web", payload, cookie)
        val res = root["result"]?.asObjectOrNull() ?: return SearchResult(type, page)
        return when (type) {
            SearchType.SONG, SearchType.LYRIC -> {
                val songs = res["songs"]?.asArrayOrNull().orEmpty().mapNotNull { parseSong(it.asObjectOrNull()) }
                val total = res.int("songCount")
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (offset + songs.size < total && songs.isNotEmpty()) page + 1 else null,
                    songs = songs,
                )
            }
            SearchType.ALBUM -> {
                val albums = res["albums"]?.asArrayOrNull().orEmpty().mapNotNull { obj ->
                    val a = obj.asObjectOrNull() ?: return@mapNotNull null
                    val id = a.long("id") ?: return@mapNotNull null
                    val artists = a["artists"]?.asArrayOrNull().orEmpty().mapNotNull { parseArtist(it.asObjectOrNull()) }
                    Album(
                        mid = "$PREFIX$id",
                        title = a.str("name"),
                        artists = artists,
                        coverUrl = a.str("picUrl").toHttps(),
                        source = AudioSource.NETEASE,
                    )
                }
                val total = res.int("albumCount")
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (offset + albums.size < total && albums.isNotEmpty()) page + 1 else null,
                    albums = albums,
                )
            }
            SearchType.ARTIST -> {
                val artists = res["artists"]?.asArrayOrNull().orEmpty().mapNotNull { parseArtist(it.asObjectOrNull()) }
                val total = res.int("artistCount")
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (offset + artists.size < total && artists.isNotEmpty()) page + 1 else null,
                    artists = artists,
                )
            }
            SearchType.PLAYLIST -> {
                val playlists = res["playlists"]?.asArrayOrNull().orEmpty().mapNotNull { obj ->
                    val p = obj.asObjectOrNull() ?: return@mapNotNull null
                    val id = p.long("id") ?: return@mapNotNull null
                    Playlist(
                        id = "$PREFIX$id",
                        title = p.str("name"),
                        coverUrl = p.str("coverImgUrl").toHttps(),
                        description = p.str("description"),
                        trackCount = p.int("trackCount"),
                        source = AudioSource.NETEASE,
                    )
                }
                val total = res.int("playlistCount")
                SearchResult(
                    type = type,
                    page = page,
                    nextPage = if (offset + playlists.size < total && playlists.isNotEmpty()) page + 1 else null,
                    playlists = playlists,
                )
            }
        }
    }

    suspend fun resolveStreamUrl(songId: Long, quality: AudioQuality, cookie: String?): NetEaseStreamGrant {
        val levels = when (quality) {
            AudioQuality.MASTER, AudioQuality.HIRES -> listOf("hires", "lossless", "exhigh", "standard")
            AudioQuality.SQ_FLAC -> listOf("lossless", "exhigh", "standard")
            AudioQuality.HQ_320 -> listOf("exhigh", "standard")
            AudioQuality.STANDARD_128 -> listOf("standard")
        }
        for (level in levels) {
            val encodeType = if (level == "hires" || level == "lossless") "flac" else "mp3"
            val payload = buildJsonObject {
                put("ids", "[$songId]")
                put("level", level)
                put("encodeType", encodeType)
            }.toString()
            val root = runCatching {
                postWeapi("https://interface3.music.163.com/weapi/song/enhance/player/url/v1", payload, cookie)
            }.getOrNull() ?: continue
            val item = root["data"]?.asArrayOrNull()?.firstOrNull()?.asObjectOrNull() ?: continue
            val url = item.str("url").toHttps()
            if (!url.isNullOrBlank()) {
                val isTrial = item["freeTrialInfo"]?.asObjectOrNull() != null
                val br = item.int("br")
                val returnedLevel = item.str("level").lowercase()
                val actualQuality = when {
                    returnedLevel == "hires" || returnedLevel == "jymaster" || br >= 1_200_000 -> AudioQuality.HIRES
                    returnedLevel == "lossless" || br >= 600_000 -> AudioQuality.SQ_FLAC
                    returnedLevel == "exhigh" || br >= 256_000 -> AudioQuality.HQ_320
                    else -> AudioQuality.STANDARD_128
                }
                val headers = buildMap {
                    put("Referer", "https://music.163.com/")
                    put("User-Agent", WEB_UA)
                    if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                }
                return NetEaseStreamGrant(url = url, headers = headers, isTrial = isTrial, actualQuality = actualQuality)
            }
        }
        val hint = if (cookie.isNullOrBlank()) "该网易云曲目需要登录网易云账号或受版权限制" else "当前网易云账号暂无该曲目的播放权限"
        throw OnduneException(FailureKind.FORBIDDEN, hint)
    }

    suspend fun lyrics(songId: Long, cookie: String?): LyricData = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("id", songId.toString())
            .add("cp", "false")
            .add("tv", "0")
            .add("lv", "0")
            .add("rv", "0")
            .add("kv", "0")
            .add("yv", "0")
            .add("ytv", "0")
            .add("yrv", "0")
            .build()
        val req = Request.Builder()
            .url("https://interface3.music.163.com/api/song/lyric/v1")
            .header("Referer", "https://music.163.com/")
            .header("User-Agent", WEB_UA)
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
            .post(form)
            .build()
        val body = try {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "网易云歌词请求失败 (${resp.code})")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接网易云歌词服务")
        }
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return@withContext LyricData(emptyList())
        val yrc = root["yrc"]?.asObjectOrNull()?.str("lyric")
        val lrc = root["lrc"]?.asObjectOrNull()?.str("lyric")
        val trans = root["tlyric"]?.asObjectOrNull()?.str("lyric")
        val roma = root["romalrc"]?.asObjectOrNull()?.str("lyric")
        parseNetEaseLyrics(yrc, lrc, trans, roma)
    }

    suspend fun comments(songId: Long, page: Int, pageSize: Int, cookie: String?): Page<Comment> {
        val offset = ((page - 1).coerceAtLeast(0)) * pageSize
        val payload = buildJsonObject {
            put("rid", "R_SO_4_$songId")
            put("limit", pageSize)
            put("offset", offset)
            put("beforeTime", 0)
        }.toString()
        val root = postWeapi("https://music.163.com/weapi/v1/resource/comments/R_SO_4_$songId", payload, cookie)
        val combined = mutableListOf<Comment>()
        if (page == 1) {
            root["hotComments"]?.asArrayOrNull().orEmpty().mapNotNull { parseComment(it.asObjectOrNull()) }
                .forEach { combined += it }
        }
        val normal = root["comments"]?.asArrayOrNull().orEmpty().mapNotNull { parseComment(it.asObjectOrNull()) }
        val seen = combined.map { it.id }.toHashSet()
        normal.filterTo(combined) { seen.add(it.id) }
        val more = root["more"]?.jsonPrimitive?.booleanOrNull == true
        return Page(items = combined, nextPage = if (more && normal.isNotEmpty()) page + 1 else null)
    }

    suspend fun albumSongs(albumId: Long, cookie: String?): List<Song> {
        val root = postWeapi("https://music.163.com/weapi/v1/album/$albumId", "{}", cookie)
        val albumObj = root["album"]?.asObjectOrNull()
        val albumCover = albumObj?.str("picUrl")?.toHttps()
        val albumTitle = albumObj?.str("name").orEmpty()
        return root["songs"]?.asArrayOrNull().orEmpty().mapNotNull { elem ->
            parseSong(elem.asObjectOrNull(), fallbackAlbumCover = albumCover, fallbackAlbumTitle = albumTitle, fallbackAlbumId = albumId)
        }
    }

    suspend fun artistDetail(artistId: Long, cookie: String?): ArtistDetails {
        val root = postWeapi("https://music.163.com/weapi/v1/artist/$artistId", "{}", cookie)
        val artistObj = root["artist"]?.asObjectOrNull()
        val artist = Artist(
            mid = "$PREFIX$artistId",
            name = artistObj?.str("name").orEmpty().ifBlank { "网易云歌手" },
            coverUrl = artistObj?.str("picUrl")?.toHttps() ?: artistObj?.str("img1v1Url")?.toHttps(),
            source = AudioSource.NETEASE,
        )
        val songs = root["hotSongs"]?.asArrayOrNull().orEmpty().mapNotNull { parseSong(it.asObjectOrNull()) }
        val albumsPayload = buildJsonObject {
            put("limit", 20)
            put("offset", 0)
            put("total", true)
        }.toString()
        val albums = runCatching {
            val albumRoot = postWeapi("https://music.163.com/weapi/artist/albums/$artistId", albumsPayload, cookie)
            albumRoot["hotAlbums"]?.asArrayOrNull().orEmpty().mapNotNull { elem ->
                val a = elem.asObjectOrNull() ?: return@mapNotNull null
                val id = a.long("id") ?: return@mapNotNull null
                Album(
                    mid = "$PREFIX$id",
                    title = a.str("name"),
                    artists = listOf(artist),
                    coverUrl = a.str("picUrl").toHttps(),
                    source = AudioSource.NETEASE,
                )
            }
        }.getOrDefault(emptyList())
        return ArtistDetails(artist = artist, songs = songs, albums = albums)
    }

    private suspend fun postWeapi(url: String, jsonPayload: String, cookie: String?): JsonObject =
        postWeapiWithCookies(url, jsonPayload, cookie, allowNon200 = false).first

    private suspend fun postWeapiWithCookies(
        url: String,
        jsonPayload: String,
        cookie: String?,
        allowNon200: Boolean = false,
    ): Pair<JsonObject, List<String>> =
        withContext(Dispatchers.IO) {
            val (params, encSecKey) = encryptWeapi(jsonPayload, randomSecretKey())
            val form = FormBody.Builder()
                .add("params", params)
                .add("encSecKey", encSecKey)
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Referer", "https://music.163.com/")
                .header("Origin", "https://music.163.com")
                .header("User-Agent", WEB_UA)
                .header("Cookie", buildCookieHeader(cookie))
                .post(form)
                .build()
            val (raw, setCookies) = try {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw OnduneException(FailureKind.NETWORK, "网易云接口返回 HTTP ${resp.code}")
                    }
                    resp.body?.string().orEmpty() to resp.headers("Set-Cookie")
                }
            } catch (e: IOException) {
                throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接网易云音乐服务")
            }
            val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrElse {
                throw OnduneException(FailureKind.INVALID_RESPONSE, "网易云返回了无法解析的数据")
            }
            if (!allowNon200) {
                val code = obj.int("code", 200)
                if (code == 301) {
                    throw OnduneException(FailureKind.SESSION_EXPIRED, "网易云登录已失效，请重新登录")
                }
            }
            obj to setCookies
        }

    private fun mergeSetCookies(existing: String?, setCookies: List<String>): String {
        val map = linkedMapOf<String, String>()
        existing?.split(';')?.forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val k = part.substring(0, idx).trim()
                val v = part.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
            }
        }
        setCookies.forEach { header ->
            val first = header.substringBefore(';')
            val idx = first.indexOf('=')
            if (idx > 0) {
                val k = first.substring(0, idx).trim()
                val v = first.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) map[k] = v
            }
        }
        return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun buildCookieHeader(cookie: String?): String {
        val base = "os=pc; appver=2.10.13"
        return if (cookie.isNullOrBlank()) base else "$base; $cookie"
    }

    private fun randomSecretKey(): String = buildString(16) {
        repeat(16) { append(BASE62[random.nextInt(BASE62.length)]) }
    }

    private fun parseSong(
        obj: JsonObject?,
        fallbackAlbumCover: String? = null,
        fallbackAlbumTitle: String? = null,
        fallbackAlbumId: Long? = null,
    ): Song? {
        if (obj == null) return null
        val id = obj.long("id") ?: return null
        val title = obj.str("name").ifBlank { return null }
        val alias = obj["alia"]?.asArrayOrNull()?.firstOrNull()?.jsonPrimitive?.contentOrNull.orEmpty()
        val artists = (obj["ar"] ?: obj["artists"])?.asArrayOrNull().orEmpty()
            .mapNotNull { parseArtist(it.asObjectOrNull()) }
        val alObj = (obj["al"] ?: obj["album"])?.asObjectOrNull()
        val alId = alObj?.long("id") ?: fallbackAlbumId
        val alTitle = alObj?.str("name")?.ifBlank { fallbackAlbumTitle.orEmpty() } ?: fallbackAlbumTitle.orEmpty()
        val alCover = alObj?.str("picUrl")?.toHttps() ?: fallbackAlbumCover
        val album = if (alId != null && alId > 0L) {
            Album(
                mid = "$PREFIX$alId",
                title = alTitle,
                artists = artists,
                coverUrl = alCover,
                source = AudioSource.NETEASE,
            )
        } else null
        val duration = obj.long("dt") ?: obj.long("duration") ?: 0L
        val fee = obj.int("fee")
        val vipType = when (fee) {
            1 -> VipType.VIP
            4 -> VipType.PURCHASE
            0, 8 -> VipType.NONE
            else -> VipType.UNKNOWN
        }
        val qualities = buildSet {
            add(AudioQuality.STANDARD_128)
            if (obj["h"] != null && obj["h"] !is kotlinx.serialization.json.JsonNull) add(AudioQuality.HQ_320)
            if (obj["sq"] != null && obj["sq"] !is kotlinx.serialization.json.JsonNull) add(AudioQuality.SQ_FLAC)
            if (obj["hr"] != null && obj["hr"] !is kotlinx.serialization.json.JsonNull) add(AudioQuality.HIRES)
        }
        return Song(
            mid = "$PREFIX$id",
            id = id,
            title = title,
            subtitle = alias,
            artists = artists,
            album = album,
            coverUrl = alCover,
            durationMs = duration,
            availableQualities = qualities,
            vipType = vipType,
            mediaMid = "$PREFIX$id",
            source = AudioSource.NETEASE,
        )
    }

    private fun parseArtist(obj: JsonObject?): Artist? {
        if (obj == null) return null
        val id = obj.long("id") ?: return null
        val name = obj.str("name").ifBlank { return null }
        val cover = obj.str("picUrl").toHttps() ?: obj.str("img1v1Url").toHttps()
        return Artist(
            mid = "$PREFIX$id",
            name = name,
            coverUrl = cover,
            source = AudioSource.NETEASE,
        )
    }

    private fun parseComment(obj: JsonObject?): Comment? {
        if (obj == null) return null
        val id = obj.long("commentId")?.toString() ?: return null
        val text = obj.str("content").trim().ifBlank { return null }
        val user = obj["user"]?.asObjectOrNull()
        val author = UserProfile(
            id = "ne_${user?.long("userId") ?: 0L}",
            name = user?.str("nickname")?.ifBlank { "网易云乐迷" } ?: "网易云乐迷",
            avatarUrl = user?.str("avatarUrl")?.toHttps(),
        )
        return Comment(
            id = "ne_$id",
            author = author,
            text = text,
            publishedAtMs = obj.long("time") ?: 0L,
            likeCount = obj.int("likedCount"),
        )
    }

    companion object {
        const val PREFIX = "ne_"
        private const val PRESET_KEY = "0CoJUm6Qyw8W8jud"
        private const val IV = "0102030405060708"
        private const val BASE62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        private const val RSA_MODULUS_HEX =
            "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629ec4ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7"
        private const val RSA_EXPONENT_HEX = "010001"
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private val yrcLineRegex = Regex("""^\[(\d{1,10}),(\d{1,10})](.*)$""")
        private val yrcWordRegex = Regex("""\((\d{1,10}),(\d{1,10}),\d+\)([^(]*)""")
        private val musicURegex = Regex("""(?:^|;\s*)MUSIC_U=([^;\s]+)""")

        fun isNetEaseId(id: String): Boolean = id.startsWith(PREFIX)

        fun parseId(prefixed: String): Long? =
            prefixed.removePrefix(PREFIX).toLongOrNull()

        fun normalizeCookieHeader(raw: String): String? {
            val cleaned = raw.trim().replace("\r", "").replace("\n", "; ")
            if (cleaned.isBlank()) return null
            val match = musicURegex.find(cleaned)
            return if (match != null) {
                cleaned
            } else if (!cleaned.contains('=') && cleaned.length >= 24 && cleaned.all { it.isLetterOrDigit() || it in "_-." }) {
                "MUSIC_U=$cleaned"
            } else {
                null
            }
        }

        fun extractMusicU(cookieHeader: String): String? =
            musicURegex.find(cookieHeader)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

        internal fun encryptWeapi(jsonPayload: String, secretKey: String): Pair<String, String> {
            require(secretKey.length == 16)
            val firstPass = aesCbcBase64(jsonPayload, PRESET_KEY)
            val params = aesCbcBase64(firstPass, secretKey)
            val reversed = secretKey.reversed().encodeToByteArray()
            val bi = BigInteger(1, reversed)
            val modulus = BigInteger(RSA_MODULUS_HEX, 16)
            val exponent = BigInteger(RSA_EXPONENT_HEX, 16)
            val encSecKey = bi.modPow(exponent, modulus).toString(16).padStart(256, '0')
            return params to encSecKey
        }

        private fun aesCbcBase64(plaintext: String, key: String): String {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            val keySpec = SecretKeySpec(key.encodeToByteArray(), "AES")
            val ivSpec = IvParameterSpec(IV.encodeToByteArray())
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
            val encrypted = cipher.doFinal(plaintext.encodeToByteArray())
            return Base64.getEncoder().encodeToString(encrypted)
        }

        fun parseNetEaseLyrics(
            yrc: String?,
            lrc: String?,
            translation: String?,
            romanization: String?,
        ): LyricData {
            val primary = parseYrc(yrc).ifEmpty {
                lrc?.takeIf { it.isNotBlank() }?.let(Lyrics::parse).orEmpty()
            }
            if (primary.isEmpty()) return LyricData(emptyList())
            val translated = translation?.takeIf { it.isNotBlank() }?.let(Lyrics::parse)
                ?.filter { it.text != "//" }.orEmpty()
            val romanized = romanization?.takeIf { it.isNotBlank() }?.let(Lyrics::parse)
                ?.filter { it.text != "//" }.orEmpty()
            return LyricData(primary.map { line ->
                line.copy(
                    translation = translated.closestText(line.startMs),
                    romanization = romanized.closestText(line.startMs),
                )
            })
        }

        private fun parseYrc(content: String?): List<LyricLine> {
            val raw = content?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
            val lines = mutableListOf<LyricLine>()
            raw.lineSequence().forEach { row ->
                val trimmed = row.trim()
                if (trimmed.startsWith("{")) return@forEach // skip JSON credit metadata lines
                val match = yrcLineRegex.matchEntire(trimmed) ?: return@forEach
                val start = match.groupValues[1].toLongOrNull() ?: return@forEach
                val dur = match.groupValues[2].toLongOrNull() ?: 0L
                val body = match.groupValues[3]
                val words = yrcWordRegex.findAll(body).mapNotNull { wm ->
                    val ws = wm.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                    val wd = wm.groupValues[2].toLongOrNull() ?: 0L
                    val text = wm.groupValues[3]
                    if (text.isEmpty()) null else LyricWord(text, ws, (ws + wd).coerceAtLeast(ws))
                }.toList()
                val lineText = if (words.isNotEmpty()) words.joinToString("") { it.text }.trim() else body.trim()
                if (lineText.isNotBlank()) {
                    lines += LyricLine(
                        text = lineText,
                        startMs = start,
                        endMs = (start + dur).coerceAtLeast(start + 1),
                        words = words,
                    )
                }
            }
            return lines.sortedBy { it.startMs }
        }

        private fun List<LyricLine>.closestText(startMs: Long): String? {
            if (isEmpty()) return null
            val idx = binarySearchBy(startMs) { it.startMs }
            if (idx >= 0) return this[idx].text.takeUnless { it == "//" || it.isBlank() }
            val after = -idx - 1
            return listOfNotNull(getOrNull(after - 1), getOrNull(after))
                .minByOrNull { abs(it.startMs - startMs) }
                ?.takeIf { abs(it.startMs - startMs) <= 300 }
                ?.text
                ?.takeUnless { it == "//" || it.isBlank() }
        }
    }
}

private fun JsonElement.asObjectOrNull(): JsonObject? = this as? JsonObject
private fun JsonElement.asArrayOrNull(): JsonArray? = this as? JsonArray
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
