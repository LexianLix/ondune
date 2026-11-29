package app.ondune.music.core.network

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

class PublicWebApi(client: OkHttpClient) {
    private val http = client.newBuilder().followRedirects(false).followSslRedirects(false).build()

    suspend fun playlistCategories(): JsonObject = fetch("fcg_get_diss_tag_conf.fcg")
    suspend fun categoryPlaylists(category: Long, start: Int, size: Int): JsonObject =
        fetch("fcg_get_diss_by_tag.fcg", mapOf(
            "categoryId" to category.toString(), "sortId" to "5", "sin" to start.toString(),
            "ein" to (start + size - 1).toString(),
        ))

    suspend fun search(query: String, type: Int, page: Int, size: Int): JsonObject =
        get("https://c.y.qq.com/soso/fcgi-bin/client_search_cp", mapOf(
            "w" to query, "t" to type.toString(), "p" to page.toString(), "n" to size.toString(),
            "aggr" to "1", "lossless" to "1", "cr" to "1", "new_json" to "1",
        ))

    suspend fun songComments(songId: Long, pageZeroBased: Int, size: Int): JsonObject {
        val url = "https://c.y.qq.com/base/fcgi-bin/fcg_global_comment_h5.fcg".toHttpUrl().newBuilder()
            .addQueryParameter("biztype", "1")
            .addQueryParameter("topid", songId.toString())
            .addQueryParameter("cmd", "8")
            .addQueryParameter("pagenum", pageZeroBased.coerceAtLeast(0).toString())
            .addQueryParameter("pagesize", size.coerceIn(1, 25).toString())
            .addQueryParameter("format", "json")
            .addQueryParameter("inCharset", "utf8")
            .addQueryParameter("outCharset", "utf-8")
            .build()
        val request = Request.Builder().url(url).header("Referer", "https://y.qq.com/").build()
        val json = try {
            Json.parseToJsonElement(http.read(request).bytes.decodeToString()) as? JsonObject ?: invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
        if (json.long("code") != 0L) invalidResponse()
        return json
    }

    suspend fun dailyPlaylist(session: MusicSession): String {
        val request = Request.Builder().url("https://c.y.qq.com/node/musicmac/v6/index.html")
            .header("Referer", "https://y.qq.com/").header("Cookie", session.cookieHeader()).build()
        val page = http.read(request).bytes.decodeToString()
        return dailyRow.findAll(page).firstNotNullOfOrNull { row ->
            if ("今日私享" in row.value || "每日推荐" in row.value) dailyId.find(row.value)?.groupValues?.get(1)
            else null
        } ?: invalidResponse()
    }

    private suspend fun fetch(path: String, query: Map<String, String> = emptyMap()): JsonObject =
        get("https://c.y.qq.com/splcloud/fcgi-bin/$path", query)

    private suspend fun get(address: String, query: Map<String, String>): JsonObject {
        val url = address.toHttpUrl().newBuilder()
            .addQueryParameter("format", "json").addQueryParameter("inCharset", "utf8")
            .addQueryParameter("outCharset", "utf-8")
            .apply { query.forEach { (key, value) -> addQueryParameter(key, value) } }.build()
        val request = Request.Builder().url(url).header("Referer", "https://y.qq.com/").build()
        val json = try {
            Json.parseToJsonElement(http.read(request).bytes.decodeToString()) as? JsonObject ?: invalidResponse()
        } catch (_: IllegalArgumentException) {
            invalidResponse()
        }
        if (json.long("code") != 0L) invalidResponse()
        return json.obj("data") ?: invalidResponse()
    }

    private companion object {
        val dailyRow = Regex("""(?is)<li\b[^>]*>.*?</li>""")
        val dailyId = Regex("""\bdata-rid=["'](\d{1,18})["']""")
    }
}
