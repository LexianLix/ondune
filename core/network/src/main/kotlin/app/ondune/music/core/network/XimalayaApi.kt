package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.AudiobookChapterPage
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.TranscriptSegment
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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

@Serializable
data class XimalayaSession(
    val userId: String,
    val nickname: String,
    val avatarUrl: String? = null,
    val cookieHeader: String,
) {
    fun toUserProfile() = UserProfile(
        id = "xm_$userId",
        name = nickname.ifBlank { "喜马拉雅用户 $userId" },
        avatarUrl = avatarUrl,
    )

    override fun toString() = "XimalayaSession(userId=$userId, nickname=$nickname)"
}

class XimalayaApi(http: OkHttpClient) {
    private val client: OkHttpClient = http.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun verifyCookie(rawCookie: String): XimalayaSession = withContext(Dispatchers.IO) {
        val cleaned = rawCookie.trim().replace("\r", "").replace("\n", "; ")
        if (cleaned.isBlank()) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请提供有效的喜马拉雅 Cookie")
        }
        val remote = runCatching {
            val root = getJson("https://www.ximalaya.com/revision/main/getCurrentUser", cookie = cleaned)
            val data = root["data"]?.asXmObj()
            val uid = data?.xmStr("uid")?.takeIf { it.isNotBlank() && it != "0" }
            if (uid != null) {
                XimalayaSession(
                    userId = uid,
                    nickname = data.xmStr("nickname").ifBlank { "喜马拉雅用户" },
                    avatarUrl = data.xmStr("logoPic").toXmHttps(),
                    cookieHeader = cleaned,
                )
            } else null
        }.getOrNull()
        if (remote != null) return@withContext remote

        // Fallback: parse 1&_token=<uid>&... directly from Cookie
        val tokenUid = Regex("""(?:^|;\s*)1&_token=([0-9]+)&""").find(cleaned)?.groupValues?.get(1)
            ?: throw OnduneException(FailureKind.SESSION_EXPIRED, "未检测到有效的喜马拉雅登录凭证（1&_token），请重新登录")
        XimalayaSession(
            userId = tokenUid,
            nickname = "喜马拉雅用户 ${tokenUid.takeLast(5)}",
            avatarUrl = null,
            cookieHeader = cleaned,
        )
    }

    suspend fun searchAlbums(
        query: String,
        page: Int = 1,
        pageSize: Int = 20,
        cookie: String? = null,
    ): List<PodcastDirectoryItem> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isEmpty()) return@withContext emptyList()
            val enc = URLEncoder.encode(clean, "UTF-8")

            // 1. Primary: Official mobile searchwsa endpoint (fast, zero web WAF)
            val wsaItems = runCatching {
                val wsaUrl = "https://searchwsa.ximalaya.com/front/v1?appid=0&condition=relation&core=album&device=android&kw=$enc&page=$page&rows=$pageSize&spellchecker=true&version=9.2.0"
                val root = getJson(wsaUrl, cookie = cookie, mobileUa = true)
                val docs = root["response"]?.asXmObj()?.get("docs")?.asXmArr().orEmpty()
                docs.mapNotNull { elem ->
                    val o = elem.asXmObj() ?: return@mapNotNull null
                    val id = o.xmStr("id").ifBlank { o.xmStr("albumId") }.ifBlank { return@mapNotNull null }
                    PodcastDirectoryItem(
                        id = "$PREFIX$id",
                        title = o.xmStr("title").ifBlank { return@mapNotNull null },
                        author = o.xmStr("nickname"),
                        coverUrl = o.xmStr("cover_path").ifBlank { o.xmStr("coverPath") }.toXmHttps(),
                        feedUrl = id,
                        genre = o.xmStr("category_title").ifBlank { "喜马拉雅" },
                        source = AudioSource.XIMALAYA,
                    )
                }
            }.getOrDefault(emptyList())
            if (wsaItems.isNotEmpty()) return@withContext wsaItems

            // 2. Fallback: m-revision search (works with logged-in cookie)
            val mobItems = runCatching {
                val mobUrl = "https://m.ximalaya.com/m-revision/page/search?kw=$enc&core=album&page=$page&rows=$pageSize"
                val root = getJson(mobUrl, cookie = cookie, mobileUa = true)
                val docs = root["data"]?.asXmObj()
                    ?.get("albumViews")?.asXmObj()
                    ?.get("albums")?.asXmArr().orEmpty()
                docs.mapNotNull { elem ->
                    val info = elem.asXmObj()?.get("albumInfo")?.asXmObj() ?: return@mapNotNull null
                    val id = info.xmStr("id").ifBlank { return@mapNotNull null }
                    PodcastDirectoryItem(
                        id = "$PREFIX$id",
                        title = info.xmStr("title").ifBlank { return@mapNotNull null },
                        author = info.xmStr("nickname"),
                        coverUrl = info.xmStr("cover_path").toXmHttps(),
                        feedUrl = id,
                        genre = info.xmStr("category_title").ifBlank { "喜马拉雅" },
                        source = AudioSource.XIMALAYA,
                    )
                }
            }.getOrDefault(emptyList())
            if (mobItems.isNotEmpty()) return@withContext mobItems

            // 3. Secondary fallback: web search with cookie
            runCatching {
                val webUrl = "https://www.ximalaya.com/revision/search/main?kw=$enc&core=album&page=$page&rows=$pageSize&spellchecker=true&device=iPhone"
                val root = getJson(webUrl, cookie = cookie)
                val docs = root["data"]?.asXmObj()
                    ?.get("album")?.asXmObj()
                    ?.get("docs")?.asXmArr().orEmpty()
                docs.mapNotNull { elem ->
                    val o = elem.asXmObj() ?: return@mapNotNull null
                    val id = o.xmStr("albumId").ifBlank { return@mapNotNull null }
                    PodcastDirectoryItem(
                        id = "$PREFIX$id",
                        title = o.xmStr("title").ifBlank { return@mapNotNull null },
                        author = o.xmStr("nickname"),
                        coverUrl = o.xmStr("coverPath").toXmHttps(),
                        feedUrl = id,
                        genre = o.xmStr("categoryTitle").ifBlank { "喜马拉雅" },
                        source = AudioSource.XIMALAYA,
                    )
                }
            }.getOrDefault(emptyList())
        }

    suspend fun hotAudiobooks(cookie: String? = null): List<PodcastDirectoryItem> = withContext(Dispatchers.IO) {
        // 1. Primary: Official mobile category recommends for Audiobooks (categoryId=3)
        // Strictly filter for real albums with valid `albumId` — skip UI shortcut modules (moduleType=14 "糖葫芦")!
        val recommended = runCatching {
            val root = getJson(
                "https://mobile.ximalaya.com/mobile/discovery/v3/category/recommends?categoryId=3&contentType=album&device=android&version=9.2.0",
                cookie = cookie,
                mobileUa = true,
            )
            val modules = root["categoryContents"]?.asXmObj()?.get("list")?.asXmArr().orEmpty()
            val out = mutableListOf<PodcastDirectoryItem>()
            val seen = HashSet<String>()
            for (mod in modules) {
                val modObj = mod.asXmObj() ?: continue
                val moduleType = modObj.xmLong("moduleType") ?: 0L
                // Skip shortcut/banner/ranking container modules that don't hold direct album items
                if (moduleType in setOf(2L, 10L, 11L, 14L)) continue
                val modTitle = modObj.xmStr("title").ifBlank { "热门有声书" }
                val list = modObj["list"]?.asXmArr().orEmpty()
                for (elem in list) {
                    val o = elem.asXmObj() ?: continue
                    val id = o.xmStr("albumId").trim()
                    if (id.isBlank() || id == "0" || !seen.add(id)) continue
                    val title = o.xmStr("title").trim()
                    if (title.isBlank()) continue
                    val cover = o.xmStr("coverLarge")
                        .ifBlank { o.xmStr("coverMiddle") }
                        .ifBlank { o.xmStr("albumCoverUrl290") }
                        .toXmHttps()
                    out += PodcastDirectoryItem(
                        id = "$PREFIX$id",
                        title = title,
                        author = o.xmStr("nickname").ifBlank { o.xmStr("intro").take(24) },
                        coverUrl = cover,
                        feedUrl = id,
                        genre = modTitle,
                        source = AudioSource.XIMALAYA,
                    )
                    if (out.size >= 36) break
                }
                if (out.size >= 36) break
            }
            out
        }.getOrDefault(emptyList())
        if (recommended.isNotEmpty()) return@withContext recommended

        // 2. Fallback: mobile search for popular audiobooks
        runCatching { searchAlbums("有声小说", 1, 24, cookie) }.getOrDefault(emptyList())
    }

    suspend fun userSubscriptions(cookie: String?): List<PodcastDirectoryItem> = withContext(Dispatchers.IO) {
        if (cookie.isNullOrBlank()) return@withContext emptyList()
        // 1. Official web subscribed albums list
        val webSubs = runCatching {
            val root = getJson(
                "https://www.ximalaya.com/revision/my/getMySubList?page=1&pageSize=30",
                cookie = cookie,
            )
            val arr = root["data"]?.asXmObj()?.get("albumsInfo")?.asXmArr().orEmpty()
            arr.mapNotNull { elem ->
                val o = elem.asXmObj() ?: return@mapNotNull null
                val id = o.xmStr("id").ifBlank { o.xmStr("albumId") }.ifBlank { return@mapNotNull null }
                PodcastDirectoryItem(
                    id = "$PREFIX$id",
                    title = o.xmStr("title").ifBlank { return@mapNotNull null },
                    author = o.xmStr("anchorName").ifBlank { o.xmStr("nickname") },
                    coverUrl = o.xmStr("albumCover").ifBlank { o.xmStr("coverPath") }.toXmHttps(),
                    feedUrl = id,
                    genre = "我的订阅",
                    source = AudioSource.XIMALAYA,
                )
            }
        }.getOrDefault(emptyList())
        if (webSubs.isNotEmpty()) return@withContext webSubs

        // 2. Fallback: mobile subscribe list
        runCatching {
            val root = getJson(
                "https://m.ximalaya.com/m-revision/page/subscribe/v1/list?page=1&pageSize=30",
                cookie = cookie,
                mobileUa = true,
            )
            val arr = root["data"]?.asXmObj()?.get("albumInfoList")?.asXmArr()
                ?: root["data"]?.asXmObj()?.get("albumsInfo")?.asXmArr()
                ?: return@runCatching emptyList()
            arr.mapNotNull { elem ->
                val o = elem.asXmObj() ?: return@mapNotNull null
                val id = o.xmStr("albumId").ifBlank { o.xmStr("id") }.ifBlank { return@mapNotNull null }
                PodcastDirectoryItem(
                    id = "$PREFIX$id",
                    title = o.xmStr("title").ifBlank { o.xmStr("albumTitle") }.ifBlank { return@mapNotNull null },
                    author = o.xmStr("anchorName").ifBlank { o.xmStr("nickname") },
                    coverUrl = o.xmStr("coverPath").ifBlank { o.xmStr("albumCover") }.toXmHttps(),
                    feedUrl = id,
                    genre = "我的订阅",
                    source = AudioSource.XIMALAYA,
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun albumTracks(
        albumId: String,
        page: Int = 1,
        pageSize: Int = 50,
        cookie: String? = null,
    ): Pair<PodcastFeed, List<Song>> {
        val result = albumTracksPage(albumId, page, pageSize, isAsc = true, cookie = cookie)
        return result.feed to result.episodes
    }

    suspend fun albumTracksPage(
        albumId: String,
        page: Int = 1,
        pageSize: Int = 50,
        isAsc: Boolean = true,
        cookie: String? = null,
    ): AudiobookChapterPage = withContext(Dispatchers.IO) {
        val cleanId = albumId.removePrefix(PREFIX).trim()
        if (cleanId.isBlank() || cleanId == "0") {
            throw OnduneException(FailureKind.UNAVAILABLE, "无效的喜马拉雅专辑编号")
        }

        // 1. Primary: Official mobile album tracks API (reliable, zero web WAF, supports isAsc & totalCount!)
        val mobilePage = runCatching {
            val root = getJson(
                "https://mobile.ximalaya.com/mobile/v1/album/track?albumId=$cleanId&isAsc=$isAsc&pageId=$page&pageSize=$pageSize&device=android",
                cookie = cookie,
                mobileUa = true,
            )
            val dataObj = root["data"]?.asXmObj()
            val list = dataObj?.get("list")?.asXmArr().orEmpty()
            val totalCount = (dataObj?.xmLong("totalCount") ?: list.size.toLong()).toInt().coerceAtLeast(list.size)
            val maxPageId = (dataObj?.xmLong("maxPageId") ?: page.toLong()).toInt()
            val firstObj = list.firstOrNull()?.asXmObj()
            val albumTitle = firstObj?.xmStr("albumTitle")?.ifBlank { "喜马拉雅有声书" } ?: "喜马拉雅有声书"
            val albumCover = firstObj?.xmStr("coverLarge")?.toXmHttps() ?: firstObj?.xmStr("coverMiddle")?.toXmHttps()
            val anchorName = firstObj?.xmStr("nickname").orEmpty()
            val songs = list.mapNotNull { elem ->
                val t = elem.asXmObj() ?: return@mapNotNull null
                val tid = t.xmStr("trackId").ifBlank { return@mapNotNull null }
                val title = t.xmStr("title").ifBlank { return@mapNotNull null }
                val durSec = t.xmLong("duration") ?: 0L
                val isPaid = t["isPaid"]?.let { (it as? JsonPrimitive)?.booleanOrNull } == true &&
                    t["isFree"]?.let { (it as? JsonPrimitive)?.booleanOrNull } != true
                val cover = t.xmStr("coverLarge").ifBlank { t.xmStr("coverMiddle") }.toXmHttps() ?: albumCover
                val author = t.xmStr("nickname").ifBlank { anchorName.ifBlank { "喜马拉雅主播" } }
                Song(
                    mid = "$PREFIX$tid",
                    id = tid.toLongOrNull() ?: (tid.hashCode().toLong() and 0x7fffffffL),
                    title = title,
                    subtitle = albumTitle,
                    artists = listOf(Artist("xm_a_$cleanId", author, cover, AudioSource.XIMALAYA)),
                    album = Album("$PREFIX$cleanId", albumTitle, coverUrl = albumCover, source = AudioSource.XIMALAYA),
                    coverUrl = cover,
                    durationMs = durSec * 1000L,
                    availableQualities = setOf(AudioQuality.STANDARD_128),
                    vipType = if (isPaid) VipType.VIP else VipType.NONE,
                    mediaMid = tid,
                    source = AudioSource.XIMALAYA,
                    contentKind = ContentKind.AUDIOBOOK,
                    showNotes = "",
                    feedId = "$PREFIX$cleanId",
                )
            }
            if (songs.isNotEmpty()) {
                val feed = PodcastFeed(
                    id = "$PREFIX$cleanId",
                    title = albumTitle,
                    author = anchorName,
                    coverUrl = albumCover ?: songs.firstOrNull()?.coverUrl,
                    description = "",
                    rssUrl = "https://www.ximalaya.com/album/$cleanId",
                    source = AudioSource.XIMALAYA,
                    contentKind = ContentKind.AUDIOBOOK,
                    episodes = songs,
                    updatedAtMs = System.currentTimeMillis(),
                )
                AudiobookChapterPage(
                    feed = feed,
                    episodes = songs,
                    totalCount = totalCount,
                    page = page,
                    hasMore = page < maxPageId || (maxPageId <= 0 && songs.size >= pageSize),
                )
            } else null
        }.getOrNull()
        if (mobilePage != null) return@withContext mobilePage

        // 2. Fallback: Web revision tracks API
        val meta = runCatching {
            getJson("https://www.ximalaya.com/revision/album/v1/simple?albumId=$cleanId", cookie = cookie)["data"]?.asXmObj()
        }.getOrNull()
        val albumInfo = meta?.get("albumPageMainInfo")?.asXmObj()
        val albumTitle = albumInfo?.xmStr("albumTitle")?.ifBlank { "喜马拉雅有声书" } ?: "喜马拉雅有声书"
        val albumCover = albumInfo?.xmStr("cover")?.toXmHttps()
        val albumIntro = PodcastRssApi.stripHtml(albumInfo?.xmStr("richIntro").orEmpty())
        val anchorName = meta?.get("anchorInfo")?.asXmObj()?.xmStr("anchorName").orEmpty()

        val sortParam = if (isAsc) 0 else 1
        val tracksRoot = getJson(
            "https://www.ximalaya.com/revision/album/v1/getTracksList?albumId=$cleanId&pageNum=$page&pageSize=$pageSize&sort=$sortParam",
            cookie = cookie,
        )
        val dataObj = tracksRoot["data"]?.asXmObj()
        val totalCount = (dataObj?.xmLong("trackTotalCount") ?: 0L).toInt()
        val trackArr = dataObj?.get("tracks")?.asXmArr().orEmpty()
        val songs = trackArr.mapNotNull { elem ->
            val t = elem.asXmObj() ?: return@mapNotNull null
            val tid = t.xmStr("trackId").ifBlank { return@mapNotNull null }
            val title = t.xmStr("title").ifBlank { return@mapNotNull null }
            val durSec = t.xmLong("duration") ?: 0L
            val isPaid = t["isPaid"]?.let { (it as? JsonPrimitive)?.booleanOrNull } == true
            val cover = t.xmStr("albumCoverPath").toXmHttps() ?: albumCover
            val author = t.xmStr("anchorName").ifBlank { anchorName.ifBlank { "喜马拉雅主播" } }
            Song(
                mid = "$PREFIX$tid",
                id = tid.toLongOrNull() ?: (tid.hashCode().toLong() and 0x7fffffffL),
                title = title,
                subtitle = albumTitle,
                artists = listOf(Artist("xm_a_$cleanId", author, cover, AudioSource.XIMALAYA)),
                album = Album("$PREFIX$cleanId", albumTitle, coverUrl = albumCover, source = AudioSource.XIMALAYA),
                coverUrl = cover,
                durationMs = durSec * 1000L,
                availableQualities = setOf(AudioQuality.STANDARD_128),
                vipType = if (isPaid) VipType.VIP else VipType.NONE,
                mediaMid = tid,
                source = AudioSource.XIMALAYA,
                contentKind = ContentKind.AUDIOBOOK,
                showNotes = albumIntro,
                feedId = "$PREFIX$cleanId",
            )
        }
        if (songs.isEmpty()) {
            throw OnduneException(FailureKind.UNAVAILABLE, "该有声书暂无可播放章节，可能已下架或需登录查看")
        }
        val feed = PodcastFeed(
            id = "$PREFIX$cleanId",
            title = albumTitle,
            author = anchorName,
            coverUrl = albumCover ?: songs.firstOrNull()?.coverUrl,
            description = albumIntro,
            rssUrl = "https://www.ximalaya.com/album/$cleanId",
            source = AudioSource.XIMALAYA,
            contentKind = ContentKind.AUDIOBOOK,
            episodes = songs,
            updatedAtMs = System.currentTimeMillis(),
        )
        AudiobookChapterPage(
            feed = feed,
            episodes = songs,
            totalCount = totalCount.coerceAtLeast(songs.size),
            page = page,
            hasMore = page * pageSize < totalCount || songs.size >= pageSize,
        )
    }

    suspend fun resolveTrackUrl(trackId: String, cookie: String?): SimpleStreamGrant = withContext(Dispatchers.IO) {
        val cleanId = trackId.removePrefix(PREFIX).trim()
        val headers = buildMap {
            put("Referer", "https://www.ximalaya.com/sound/$cleanId")
            put("User-Agent", WEB_UA)
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
        }

        // 1. Primary (Live-Verified 2026): www.ximalaya.com mobile-playpage track/v3/baseInfo + AES-128-ECB decrypt
        val decryptedSrc = runCatching {
            val root = getJson(
                "https://www.ximalaya.com/mobile-playpage/track/v3/baseInfo/${System.currentTimeMillis()}?device=web&trackId=$cleanId&trackQualityLevel=1",
                cookie = cookie,
            )
            val trackInfo = root["trackInfo"]?.asXmObj() ?: return@runCatching null
            val list = trackInfo["playUrlList"]?.asXmArr().orEmpty()
            val priority = listOf("128KMP3", "M4A_64", "MP3_64", "M4A_24", "MP3_32")
            val candidates = list.mapNotNull { elem ->
                val obj = elem.asXmObj() ?: return@mapNotNull null
                val type = obj.xmStr("type")
                val encUrl = obj.xmStr("url")
                val fileSize = obj.xmLong("fileSize") ?: 0L
                val decoded = decryptPlayUrl(encUrl) ?: return@mapNotNull null
                Triple(type, fileSize, decoded)
            }.sortedWith(
                compareBy<Triple<String, Long, String>> { (type, _, _) ->
                    val idx = priority.indexOf(type)
                    if (idx >= 0) idx else 99
                }.thenByDescending { it.second }
            )
            candidates.firstOrNull()?.third
        }.getOrNull()
        if (!decryptedSrc.isNullOrBlank()) {
            return@withContext SimpleStreamGrant(url = decryptedSrc, headers = headers)
        }

        // 2. Fallback: legacy mobile baseInfo direct fields
        val mobSrc = runCatching {
            val root = getJson(
                "https://mobile.ximalaya.com/mobile-playpage/track/v3/baseInfo/${System.currentTimeMillis()}?device=android&trackId=$cleanId",
                cookie = cookie,
                mobileUa = true,
            )
            val trackInfo = root["trackInfo"]?.asXmObj()
            trackInfo?.xmStr("playUrl64")?.toXmHttps()
                ?: trackInfo?.xmStr("playUrl32")?.toXmHttps()
                ?: trackInfo?.xmStr("playPathAacv224")?.toXmHttps()
                ?: trackInfo?.xmStr("playPathAacv164")?.toXmHttps()
        }.getOrNull()
        if (!mobSrc.isNullOrBlank()) {
            return@withContext SimpleStreamGrant(url = mobSrc, headers = headers)
        }

        val hint = if (cookie.isNullOrBlank()) {
            "该喜马拉雅章节需要登录喜马拉雅账号或为 VIP 专享内容"
        } else {
            "当前喜马拉雅账号暂无该付费/VIP 章节的收听权限"
        }
        throw OnduneException(FailureKind.FORBIDDEN, hint)
    }

    /**
     * Fetches word/sentence-timestamped AI transcript for a Ximalaya audiobook chapter if available.
     */
    suspend fun fetchTrackTranscript(trackId: String, cookie: String?): List<TranscriptSegment> = withContext(Dispatchers.IO) {
        val cleanId = trackId.removePrefix(PREFIX).trim()
        if (cleanId.isBlank()) return@withContext emptyList()
        runCatching {
            val tabsRoot = getJson(
                "https://mobile.ximalaya.com/mobile-playpage/playpage/tabs/$cleanId/${System.currentTimeMillis()}?device=android",
                cookie = cookie,
                mobileUa = true,
            )
            val tabList = tabsRoot["data"]?.asXmObj()?.get("tabList")?.asXmArr().orEmpty()
            val textUrl = tabList.firstNotNullOfOrNull { elem ->
                elem.asXmObj()?.get("tabExtra")?.asXmObj()?.xmStr("textUrl")?.toXmHttps()
            } ?: return@runCatching emptyList()

            val req = Request.Builder()
                .url(textUrl)
                .header("User-Agent", MOBILE_UA)
                .get()
                .build()
            val raw = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string().orEmpty().trim()
            }
            if (raw.isBlank()) return@runCatching emptyList()
            val arr = json.parseToJsonElement(raw).jsonArray
            arr.mapNotNull { elem ->
                val o = elem.asXmObj() ?: return@mapNotNull null
                val text = o.xmStr("text").trim()
                if (text.isBlank()) return@mapNotNull null
                val start = o.xmLong("start") ?: 0L
                val end = o.xmLong("end") ?: (start + 4000L)
                TranscriptSegment(text = text, startMs = start, endMs = end)
            }
        }.getOrDefault(emptyList())
    }

    internal fun decryptPlayUrl(encrypted: String): String? {
        val trimmed = encrypted.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        return runCatching {
            val standardB64 = trimmed.replace('-', '+').replace('_', '/').let { s ->
                val rem = s.length % 4
                if (rem == 0) s else s + "=".repeat(4 - rem)
            }
            val cipherBytes = Base64.getDecoder().decode(standardB64)
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(PLAY_URL_AES_KEY, "AES"))
            val decoded = String(cipher.doFinal(cipherBytes), Charsets.UTF_8).trim()
            decoded.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        }.getOrNull()
    }

    private fun getJson(url: String, cookie: String? = null, mobileUa: Boolean = false): JsonObject {
        val req = Request.Builder()
            .url(url)
            .header("Referer", if (mobileUa) "https://m.ximalaya.com/" else "https://www.ximalaya.com/")
            .header("User-Agent", if (mobileUa) MOBILE_UA else WEB_UA)
            .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
            .get()
            .build()
        val body = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "喜马拉雅接口返回 HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接喜马拉雅服务")
        }
        return runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse {
            throw OnduneException(FailureKind.INVALID_RESPONSE, "喜马拉雅返回了无法解析的数据")
        }
    }

    companion object {
        const val PREFIX = "xm_"
        private val PLAY_URL_AES_KEY = byteArrayOf(
            0xaa.toByte(), 0xad.toByte(), 0x3e, 0x4f, 0xd5.toByte(), 0x40, 0xb0.toByte(), 0xf7.toByte(),
            0x9d.toByte(), 0xca.toByte(), 0x95.toByte(), 0x60, 0x6e, 0x72, 0xbf.toByte(), 0x93.toByte(),
        )
        private const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun isXimalayaId(id: String): Boolean = id.startsWith(PREFIX)
    }
}

private fun JsonElement.asXmObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asXmArr(): JsonArray? = this as? JsonArray
private fun JsonObject.xmStr(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.xmLong(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
private fun String.toXmHttps(): String? = trim().takeIf { it.isNotBlank() }?.let {
    when {
        it.startsWith("http://") -> "https://" + it.removePrefix("http://")
        it.startsWith("//") -> "https:$it"
        else -> it
    }
}
