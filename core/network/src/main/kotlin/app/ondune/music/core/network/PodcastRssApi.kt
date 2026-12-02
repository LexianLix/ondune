package app.ondune.music.core.network

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.ChapterMarker
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class PodcastRssApi(http: OkHttpClient) {
    private val client: OkHttpClient = http.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun subscribeFromUrlOrText(input: String): PodcastFeed = withContext(Dispatchers.IO) {
        val url = ShareLinkParser.extractUrl(input.trim())
            ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "请输入有效的播客 RSS 链接或小宇宙单集/节目链接")
        if ("xiaoyuzhoufm.com" in url.lowercase()) {
            resolveXiaoyuzhou(url)
        } else {
            fetchRssFeed(url)
        }
    }

    suspend fun fetchRssFeed(rssUrl: String): PodcastFeed = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(rssUrl)
            .header("User-Agent", PODCAST_UA)
            .header("Accept", "application/rss+xml, application/xml, text/xml, */*")
            .get()
            .build()
        val xml = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "播客 RSS 拉取失败 (HTTP ${resp.code})")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接该 RSS 播客源")
        }
        parseRssXml(xml, rssUrl)
    }

    suspend fun resolveXiaoyuzhou(url: String): PodcastFeed = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_UA)
            .get()
            .build()
        val html = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "小宇宙页面请求失败 (HTTP ${resp.code})")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法访问小宇宙链接")
        }
        parseXiaoyuzhouHtml(html, url)
    }

    suspend fun searchDirectory(query: String): List<PodcastDirectoryItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val enc = URLEncoder.encode(clean, "UTF-8")
        val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=20&country=CN&term=$enc"
        val req = Request.Builder().url(url).header("User-Agent", PODCAST_UA).get().build()
        val body = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw OnduneException(FailureKind.NETWORK, "播客目录搜索失败 (HTTP ${resp.code})")
                resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw OnduneException(FailureKind.NETWORK, e.message ?: "无法连接播客搜索目录")
        }
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return@withContext emptyList()
        root["results"]?.asPodArr().orEmpty().mapNotNull { elem ->
            val o = elem.asPodObj() ?: return@mapNotNull null
            val feedUrl = o.podStr("feedUrl").ifBlank { return@mapNotNull null }
            val title = o.podStr("collectionName").ifBlank { o.podStr("trackName") }.ifBlank { return@mapNotNull null }
            PodcastDirectoryItem(
                id = "itunes_${o.podStr("collectionId").ifBlank { shortHash(feedUrl) }}",
                title = title,
                author = o.podStr("artistName"),
                coverUrl = o.podStr("artworkUrl600").ifBlank { o.podStr("artworkUrl100") }.toPodHttps(),
                feedUrl = feedUrl,
                genre = o.podStr("primaryGenreName"),
                source = AudioSource.PODCAST_RSS,
            )
        }
    }

    internal fun parseXiaoyuzhouHtml(html: String, sourceUrl: String): PodcastFeed {
        val nextDataMatch = Regex("""<script\s+id="__NEXT_DATA__"[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)
        if (nextDataMatch != null) {
            val root = runCatching { json.parseToJsonElement(nextDataMatch).jsonObject }.getOrNull()
            val pageProps = root?.get("props")?.asPodObj()?.get("pageProps")?.asPodObj()
            val episodeObj = pageProps?.get("episode")?.asPodObj()
            val podcastObj = pageProps?.get("podcast")?.asPodObj() ?: episodeObj?.get("podcast")?.asPodObj()

            val podTitle = podcastObj?.podStr("title")?.ifBlank { "小宇宙播客" } ?: "小宇宙播客"
            val podAuthor = podcastObj?.podStr("author")
                ?: podcastObj?.get("podcasters")?.asPodArr()?.firstOrNull()?.asPodObj()?.podStr("nickname")
                ?: ""
            val podCover = podcastObj?.get("image")?.asPodObj()?.podStr("picUrl")?.toPodHttps()
                ?: episodeObj?.get("image")?.asPodObj()?.podStr("picUrl")?.toPodHttps()
            val podDesc = stripHtml(podcastObj?.podStr("description").orEmpty())
            val podId = "xyz_${podcastObj?.podStr("pid")?.ifBlank { shortHash(sourceUrl) } ?: shortHash(sourceUrl)}"

            val rawEpisodes = buildList {
                if (episodeObj != null) add(episodeObj)
                podcastObj?.get("episodes")?.asPodArr()?.forEach { elem ->
                    elem.asPodObj()?.let { add(it) }
                }
            }
            val episodes = rawEpisodes.mapNotNull { ep ->
                val eid = ep.podStr("eid").ifBlank { shortHash(ep.podStr("title")) }
                val epTitle = ep.podStr("title").ifBlank { return@mapNotNull null }
                val audioUrl = ep["enclosure"]?.asPodObj()?.podStr("url")
                    ?.ifBlank { ep["media"]?.asPodObj()?.get("source")?.asPodObj()?.podStr("url").orEmpty() }
                    ?.toPodHttps() ?: return@mapNotNull null
                val epCover = ep["image"]?.asPodObj()?.podStr("picUrl")?.toPodHttps() ?: podCover
                val durSec = ep.podLong("duration") ?: 0L
                val notes = stripHtml(ep.podStr("shownotes").ifBlank { ep.podStr("description") })
                Song(
                    mid = "pod_xyz_$eid",
                    id = eid.hashCode().toLong() and 0x7fffffffL,
                    title = epTitle,
                    subtitle = podTitle,
                    artists = listOf(Artist("pod_a_$podId", podAuthor.ifBlank { podTitle }, podCover, AudioSource.PODCAST_RSS)),
                    album = Album(podId, podTitle, coverUrl = podCover, source = AudioSource.PODCAST_RSS),
                    coverUrl = epCover,
                    durationMs = durSec * 1000L,
                    availableQualities = setOf(AudioQuality.STANDARD_128),
                    source = AudioSource.PODCAST_RSS,
                    contentKind = ContentKind.PODCAST,
                    streamUrl = audioUrl,
                    showNotes = notes,
                    feedId = podId,
                )
            }.distinctBy { it.mid }

            if (episodes.isNotEmpty()) {
                return PodcastFeed(
                    id = podId,
                    title = podTitle,
                    author = podAuthor,
                    coverUrl = podCover,
                    description = podDesc,
                    rssUrl = sourceUrl,
                    source = AudioSource.PODCAST_RSS,
                    contentKind = ContentKind.PODCAST,
                    episodes = episodes,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }
        }
        // Fallback: OpenGraph og:audio extraction
        val ogAudio = Regex("""<meta[^>]+property=["']og:audio["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.toPodHttps()
            ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "未能从小宇宙页面提取到音频地址，请确认链接为有效节目或单集")
        val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim()?.ifBlank { "小宇宙单集" } ?: "小宇宙单集"
        val ogImage = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.toPodHttps()
        val ogDesc = Regex("""<meta[^>]+property=["']og:description["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.let(::stripHtml).orEmpty()
        val feedId = "xyz_${shortHash(sourceUrl)}"
        val song = Song(
            mid = "pod_${shortHash(ogAudio)}",
            id = ogAudio.hashCode().toLong() and 0x7fffffffL,
            title = ogTitle,
            artists = listOf(Artist("pod_a_$feedId", "小宇宙", ogImage, AudioSource.PODCAST_RSS)),
            coverUrl = ogImage,
            source = AudioSource.PODCAST_RSS,
            contentKind = ContentKind.PODCAST,
            streamUrl = ogAudio,
            showNotes = ogDesc,
            feedId = feedId,
        )
        return PodcastFeed(
            id = feedId,
            title = ogTitle,
            author = "小宇宙",
            coverUrl = ogImage,
            description = ogDesc,
            rssUrl = sourceUrl,
            source = AudioSource.PODCAST_RSS,
            contentKind = ContentKind.PODCAST,
            episodes = listOf(song),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    companion object {
        private const val PODCAST_UA = "OndunePodcast/0.8 (Android; PureKotlin)"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private val chapterLineRegex = Regex("""(?m)^\s*[\[【(]?(\d{1,2}:\d{2}(?::\d{2})?)[\]】)]?\s*[-—:：\s]*([^\r\n]{2,90})$""")
        private val opmlXmlUrlRegex = Regex("""xmlUrl\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

        fun parseRssXml(xml: String, rssUrl: String): PodcastFeed {
            val cleanedXml = xml.trimStart('\uFEFF', ' ', '\r', '\n')
            val doc = try {
                val factory = DocumentBuilderFactory.newInstance().apply {
                    isNamespaceAware = false
                    runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                    runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                    runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                }
                factory.newDocumentBuilder().parse(ByteArrayInputStream(cleanedXml.encodeToByteArray()))
            } catch (e: Exception) {
                throw OnduneException(FailureKind.INVALID_RESPONSE, "无法解析该 RSS XML 源：${e.message ?: "格式错误"}")
            }

            val channel = doc.getElementsByTagName("channel").item(0) as? Element
                ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "该链接不是标准的 RSS 播客订阅源")

            val feedId = "pod_${shortHash(rssUrl)}"
            val title = channel.directChildText("title").ifBlank { "未命名播客" }
            val author = channel.directChildText("itunes:author")
                .ifBlank { channel.directChildText("author") }
                .ifBlank { channel.directChildText("managingEditor") }
            val description = stripHtml(
                channel.directChildText("itunes:summary").ifBlank { channel.directChildText("description") },
            )
            val coverUrl = (channel.directChildAttr("itunes:image", "href")
                ?: channel.directChildElement("image")?.directChildText("url"))
                ?.toPodHttps()

            val itemNodes = channel.getElementsByTagName("item")
            val episodes = mutableListOf<Song>()
            for (i in 0 until itemNodes.length.coerceAtMost(150)) {
                val item = itemNodes.item(i) as? Element ?: continue
                val enclosureUrl = item.directChildAttr("enclosure", "url")?.toPodHttps()
                    ?: item.directChildAttr("media:content", "url")?.toPodHttps()
                    ?: continue
                val epTitle = item.directChildText("title").ifBlank { "第 ${i + 1} 集" }
                val epCover = item.directChildAttr("itunes:image", "href")?.toPodHttps() ?: coverUrl
                val durationMs = parseDurationMs(item.directChildText("itunes:duration"))
                val pubMs = parseRfc2822Date(item.directChildText("pubDate"))
                val notes = stripHtml(
                    item.directChildText("content:encoded")
                        .ifBlank { item.directChildText("description") }
                        .ifBlank { item.directChildText("itunes:summary") },
                )
                val guid = item.directChildText("guid").ifBlank { enclosureUrl }
                episodes += Song(
                    mid = "pod_${shortHash(guid)}",
                    id = guid.hashCode().toLong() and 0x7fffffffL,
                    title = epTitle,
                    subtitle = title,
                    artists = listOf(Artist("pod_a_$feedId", author.ifBlank { title }, coverUrl, AudioSource.PODCAST_RSS)),
                    album = Album(feedId, title, coverUrl = coverUrl, source = AudioSource.PODCAST_RSS),
                    coverUrl = epCover,
                    durationMs = durationMs,
                    availableQualities = setOf(AudioQuality.STANDARD_128),
                    source = AudioSource.PODCAST_RSS,
                    contentKind = ContentKind.PODCAST,
                    streamUrl = enclosureUrl,
                    showNotes = notes,
                    publishedAtMs = pubMs,
                    feedId = feedId,
                )
            }

            if (episodes.isEmpty()) {
                throw OnduneException(FailureKind.UNAVAILABLE, "该 RSS 源中未包含可播放的音频单集")
            }

            return PodcastFeed(
                id = feedId,
                title = title,
                author = author,
                coverUrl = coverUrl,
                description = description,
                rssUrl = rssUrl,
                source = AudioSource.PODCAST_RSS,
                contentKind = ContentKind.PODCAST,
                episodes = episodes,
                updatedAtMs = System.currentTimeMillis(),
            )
        }

        fun parseOpml(opmlXml: String): List<String> =
            opmlXmlUrlRegex.findAll(opmlXml)
                .map { it.groupValues[1].replace("&amp;", "&").trim() }
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .distinct()
                .toList()

        fun exportOpml(feeds: List<PodcastFeed>): String = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<opml version="2.0">""")
            appendLine("""  <head><title>Ondune Subscriptions</title></head>""")
            appendLine("""  <body>""")
            feeds.filter { it.rssUrl.startsWith("http") }.forEach { f ->
                val escTitle = f.title.escapeXml()
                val escUrl = f.rssUrl.escapeXml()
                appendLine("""    <outline type="rss" text="$escTitle" title="$escTitle" xmlUrl="$escUrl" />""")
            }
            appendLine("""  </body>""")
            appendLine("""</opml>""")
        }

        fun parseChaptersFromShowNotes(showNotes: String): List<ChapterMarker> {
            if (showNotes.isBlank()) return emptyList()
            return chapterLineRegex.findAll(showNotes).mapNotNull { m ->
                val ms = parseDurationMs(m.groupValues[1])
                val title = m.groupValues[2].trim()
                if (title.isBlank()) null else ChapterMarker(title = title, startMs = ms)
            }.distinctBy { it.startMs }.sortedBy { it.startMs }.toList()
        }

        internal fun parseDurationMs(raw: String): Long {
            val clean = raw.trim()
            if (clean.isEmpty()) return 0L
            clean.toLongOrNull()?.let { return it * 1000L }
            val parts = clean.split(':').mapNotNull { it.trim().toLongOrNull() }
            return when (parts.size) {
                2 -> (parts[0] * 60 + parts[1]) * 1000L
                3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
                else -> 0L
            }
        }

        private fun parseRfc2822Date(raw: String): Long {
            if (raw.isBlank()) return 0L
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, d MMM yyyy HH:mm:ss Z",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
            )
            for (p in patterns) {
                runCatching { SimpleDateFormat(p, Locale.US).parse(raw.trim())?.time }
                    .getOrNull()?.let { return it }
            }
            return 0L
        }

        internal fun stripHtml(html: String): String {
            if (html.isBlank()) return ""
            return html
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</p>|</div>|</li>"), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&amp;", "&")
                .replace("&nbsp;", " ")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }

        internal fun shortHash(value: String): String =
            MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray())
                .take(8).joinToString("") { "%02x".format(it) }
    }
}

private fun Element.directChildElement(tagName: String): Element? {
    var node: Node? = firstChild
    while (node != null) {
        if (node is Element && node.tagName.equals(tagName, ignoreCase = true)) return node
        node = node.nextSibling
    }
    return null
}

private fun Element.directChildText(tagName: String): String =
    directChildElement(tagName)?.textContent?.trim().orEmpty()

private fun Element.directChildAttr(tagName: String, attr: String): String? =
    directChildElement(tagName)?.getAttribute(attr)?.trim()?.takeIf { it.isNotBlank() }

private fun JsonElement.asPodObj(): JsonObject? = this as? JsonObject
private fun JsonElement.asPodArr(): JsonArray? = this as? JsonArray
private fun JsonObject.podStr(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.podLong(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
private fun String.toPodHttps(): String? = trim().takeIf { it.isNotBlank() }?.let {
    when {
        it.startsWith("http://") -> "https://" + it.removePrefix("http://")
        it.startsWith("//") -> "https:$it"
        else -> it
    }
}
private fun String.escapeXml(): String = this
    .replace("&", "&amp;")
    .replace("\"", "&quot;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
