package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.*
import java.util.concurrent.ThreadLocalRandom
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RemoteCatalog @Inject constructor(
    private val gateway: Gateway,
    private val web: PublicWebApi,
    private val account: AccountRepository,
) : BrowseRepository, SearchRepository {
    suspend fun daily(): List<Song> = account.authorized { session ->
        playlistPage(web.dailyPlaylist(session), 1, 30, session).items
    }

    suspend fun radar(): List<Song> = account.authorized { session ->
        gateway.call("music.recommend.TrackRelationServer", "GetRadarSong", buildJsonObject {
            put("Page", 1)
            put("ReqType", 0)
            put("FavSongs", JsonArray(emptyList()))
            put("EntranceSongs", JsonArray(emptyList()))
        }, session).rows("VecSongs").mapNotNull { it.song() }
    }

    suspend fun featured(): List<Playlist> = call("music.playlist.PlaylistSquare", "GetRecommendFeed") {
        put("From", 0)
        put("Size", 24)
    }.rows("List").mapNotNull { it.playlist() }

    override suspend fun charts(): List<Chart> = call("music.musicToplist.Toplist", "GetAll")
        .rows("group").flatMap { it.rows("toplist") }.mapNotNull { it.chart() }

    override suspend fun chartSongs(id: String, page: Int, pageSize: Int): Page<Song> {
        val start = offset(page, pageSize)
        val result = call("musicToplist.ToplistInfoServer", "GetDetail") {
            put("topId", id.toLong())
            put("offset", start)
            put("num", pageSize)
            put("period", "")
        }
        return result.rows("songInfoList").mapNotNull { it.song() }
            .page(page, pageSize, result.obj("data")?.long("totalNum"))
    }

    override suspend fun newSongs(page: Int, pageSize: Int): Page<Song> {
        return call("newsong.NewSongServer", "get_new_song_info") { put("type", 0) }
            .rows("songlist").mapNotNull { it.song() }.slice(page, pageSize)
    }

    override suspend fun newAlbums(page: Int, pageSize: Int): Page<Album> {
        val start = offset(page, pageSize)
        return call("newalbum.NewAlbumServer", "get_new_album_info") {
            put("area", 1)
            put("num", pageSize)
            put("start", start)
        }.rows("albums").mapNotNull { it.album() }.page(page, pageSize)
    }

    override suspend fun playlistCategories() = web.playlistCategories()
        .rows("categories").flatMap { it.rows("items") }.mapNotNull {
            val id = it.text("categoryId") ?: return@mapNotNull null
            val title = it.text("categoryName") ?: return@mapNotNull null
            PlaylistCategory(id, title)
        }.distinctBy { it.id }

    override suspend fun playlists(categoryId: String, page: Int, pageSize: Int): Page<Playlist> {
        val data = web.categoryPlaylists(categoryId.toLong(), offset(page, pageSize), pageSize)
        return data.rows("list").mapNotNull { it.playlist() }.page(page, pageSize, data.long("sum"))
    }

    override suspend fun playlistSongs(id: String, page: Int, pageSize: Int) =
        playlistPage(id, page, pageSize)

    suspend fun playlistInfoWithSongs(id: String): Pair<Playlist, List<Song>> {
        val numericId = id.toLongOrNull() ?: fail(FailureKind.INVALID_RESPONSE, "QQ 音乐歌单 ID 无效")
        val result = gateway.call("music.srfDissInfo.DissInfo", "CgiGetDiss", buildJsonObject {
            put("disstid", numericId)
            put("song_begin", 0)
            put("song_num", 200)
            put("tag", true)
            put("userinfo", true)
            put("orderlist", true)
        }, null)
        checkDiss(result)
        val songs = result.rows("songlist").mapNotNull { it.song() }
        val info = result["dirinfo"] as? JsonObject
        val title = info?.text("title")?.takeIf { it.isNotBlank() } ?: "QQ 导入歌单 #$id"
        val cover = info?.text("picurl")?.takeIf { it.isNotBlank() } ?: songs.firstOrNull()?.coverUrl
        val desc = info?.text("desc").orEmpty()
        return Playlist(
            id = id,
            title = title,
            coverUrl = cover,
            description = desc,
            trackCount = songs.size,
            source = AudioSource.QQ_MUSIC,
        ) to songs
    }

    private suspend fun playlistPage(id: String, page: Int, pageSize: Int, session: MusicSession? = null): Page<Song> {
        val start = offset(page, pageSize)
        val result = gateway.call("music.srfDissInfo.DissInfo", "CgiGetDiss", buildJsonObject {
            put("disstid", id.toLong())
            put("song_begin", start)
            put("song_num", pageSize)
            put("tag", true)
            put("userinfo", true)
            put("orderlist", true)
        }, session)
        checkDiss(result)
        return result.rows("songlist").mapNotNull { it.song() }.page(page, pageSize, result.long("total_song_num"))
    }

    override suspend fun albumSongs(mid: String, page: Int, pageSize: Int): Page<Song> {
        val start = offset(page, pageSize)
        val data = call("music.musichallAlbum.AlbumSongList", "GetAlbumSongList") {
            put("albumMid", mid)
            put("begin", start)
            put("num", pageSize)
            put("order", 2)
        }
        return data.rows("songList").mapNotNull { it.song() }.page(page, pageSize, data.long("totalNum"))
    }

    override suspend fun popularArtists(page: Int, pageSize: Int): Page<Artist> {
        val desired = offset(page, pageSize)
        val providerSize = 80
        val providerPage = desired / providerSize + 1
        suspend fun get(p: Int) = call("music.musichallSinger.SingerList", "GetSingerListIndex") {
            put("area", -100)
            put("sex", -100)
            put("genre", -100)
            put("index", -100)
            put("cur_page", p)
            put("sin", (p - 1) * providerSize)
        }
        val first = get(providerPage)
        val total = first.long("total")
        val items = first.rows("singerlist").drop(desired % providerSize).toMutableList()
        var next = providerPage + 1
        while (items.size < pageSize && total != null && (next - 1L) * providerSize < total) {
            val additional = get(next++).rows("singerlist")
            if (additional.isEmpty()) break
            items += additional
        }
        return items.take(pageSize).mapNotNull { it.artist() }.page(page, pageSize, total)
    }

    override suspend fun artist(mid: String): ArtistDetails = coroutineScope {
        val songs = async {
            call("musichall.song_list_server", "GetSingerSongList") {
                put("singerMid", mid)
                put("order", 1)
                put("number", 30)
                put("begin", 0)
            }.rows("songList").mapNotNull { it.song() }
        }
        val albums = async {
            call("music.musichallAlbum.AlbumListServer", "GetAlbumList") {
                put("singerMid", mid)
                put("order", 1)
                put("number", 30)
                put("begin", 0)
            }.rows("albumList").mapNotNull { it.album() }
        }
        val details = songs.await()
        val profile = details.asSequence().flatMap { it.artists.asSequence() }.firstOrNull { it.mid == mid }
            ?: call("music.musichallSinger.SingerInfoInter", "GetSingerDetail") {
                putJsonArray("singer_mids") { add(mid) }
                put("group_singer", 1)
                put("wiki_singer", 0)
                put("ex_singer", 1)
            }.array("singer_list", "singerList", "singer_infos").objects().firstNotNullOfOrNull { it.artist() }
            ?: invalidResponse()
        ArtistDetails(profile, details, albums.await())
    }

    override suspend fun hotKeywords(): List<SearchSuggestion> =
        call("music.musicsearch.HotkeyService", "GetHotkeyForQQMusicMobile") { put("search_id", searchId()) }
            .rows("vec_hotkey").mapNotNull { row -> row.text("query", "title", "keyword")?.let { SearchSuggestion(it) } }

    override suspend fun suggestions(query: String): List<SearchSuggestion> {
        if (query.isBlank()) return emptyList()
        return call("music.smartboxCgi.SmartBoxCgi", "GetSmartBoxResult") {
            put("search_id", searchId())
            put("query", query.take(200))
            put("num_per_page", 0)
            put("page_idx", 0)
        }.rows("items").mapNotNull { it.text("hint", "title", "query")?.let { text -> SearchSuggestion(text) } }
            .distinctBy { it.text }
    }

    override suspend fun search(query: String, type: SearchType, page: Int, pageSize: Int): SearchResult {
        offset(page, pageSize)
        if (query.isBlank()) return SearchResult(type, page)
        val bucket = when (type) {
            SearchType.SONG -> "song"
            SearchType.ALBUM -> "album"
            SearchType.ARTIST -> "singer"
            SearchType.PLAYLIST -> "songlist"
            SearchType.LYRIC -> "lyric"
        }
        val searchType = when (type) {
            SearchType.SONG -> 0
            SearchType.ALBUM -> 8
            SearchType.ARTIST -> 9
            SearchType.PLAYLIST -> null
            SearchType.LYRIC -> 7
        }
        val items: List<JsonObject>
        val next: Int?
        if (searchType != null) {
            val group = web.search(query.take(200), searchType, page, pageSize).obj(bucket)
            items = group?.array("list").objects()
            next = items.page(page, pageSize, group?.long("totalnum")).nextPage
        } else {
            val queryFields = buildJsonObject {
                put("query", query.take(200))
                put("search_type", 3)
                put("num_per_page", pageSize)
                put("page_num", page)
                put("searchid", searchId())
                put("grp", 1)
                put("remoteplace", "txt.yqq.top")
            }
            val data = if (account.state.value is AuthState.SignedIn) account.authorized { session ->
                gateway.call("music.search.SearchCgiService", "DoSearchForQQMusicDesktop", queryFields, session)
            } else gateway.call("music.search.SearchCgiService", "DoSearchForQQMusicDesktop", queryFields)
            val body = data.obj("body") ?: invalidResponse()
            items = (body.obj(bucket)?.array("list") ?: body.array(bucket, "item_$bucket")).objects()
            val meta = data.obj("meta")
            if (page == 1 && items.isEmpty() && (meta?.long("estimate_sum") ?: 0) > 0 && meta?.long("sum") == 0L) {
                fail(FailureKind.UNAVAILABLE, "QQ 音乐暂未返回歌单搜索结果")
            }
            next = meta?.long("nextpage")?.toInt()?.takeIf { it > page }
                ?: (page + 1).takeIf { items.size >= pageSize }
        }
        return SearchResult(type, page, next,
            songs = if (type == SearchType.SONG) items.mapNotNull { it.song() } else emptyList(),
            albums = if (type == SearchType.ALBUM) items.mapNotNull { it.album() } else emptyList(),
            artists = if (type == SearchType.ARTIST) items.mapNotNull { it.artist() } else emptyList(),
            playlists = if (type == SearchType.PLAYLIST) items.mapNotNull { it.playlist() } else emptyList(),
            lyricHits = if (type == SearchType.LYRIC) items.mapNotNull { row ->
                row.song()?.let { LyricHit(it, row.text("lyric", "content").orEmpty()) }
            } else emptyList())
    }

    suspend fun lyrics(song: Song): LyricData {
        val row = call("music.musichallSong.PlayLyricInfo", "GetPlayLyricInfo") {
            if (song.id > 0) put("songID", song.id) else put("songMID", song.mid)
            put("type", song.sourceType)
            put("crypt", 1)
            put("qrc", 1)
            put("trans", 1)
            put("roma", 1)
            put("lrc_t", 0)
            put("qrc_t", 0)
            put("trans_t", 0)
            put("roma_t", 0)
        }
        val result = Lyrics.decode(row.text("lyric", "qrc"), row.text("lrc"), row.text("trans"), row.text("roma"))
        if (result.lines.isNotEmpty() || row.text("lyric", "qrc", "lrc") == null) return result
        val plain = call("music.musichallSong.PlayLyricInfo", "GetPlayLyricInfo") {
            if (song.id > 0) put("songID", song.id) else put("songMID", song.mid)
            put("type", song.sourceType)
            put("qrc", 0)
            put("trans", 1)
            put("roma", 1)
        }
        return Lyrics.decode(plain.text("lyric"), plain.text("lrc"), plain.text("trans"), plain.text("roma"))
    }

    suspend fun comments(song: Song, page: Int, pageSize: Int): Page<Comment> {
        offset(page, pageSize)
        val safeSize = pageSize.coerceIn(1, 25)
        // Primary: QQ Music H5 comment API (returns both 热门评论 + 最新评论 in one call)
        val h5Result = runCatching {
            val root = web.songComments(song.id, page - 1, safeSize)
            val hot = if (page == 1) {
                root.obj("hot_comment")?.array("commentlist").objects().mapNotNull { it.comment() }
            } else emptyList()
            val latestObj = root.obj("comment")
            val latest = latestObj?.array("commentlist").objects().mapNotNull { it.comment() }
            val merged = (hot + latest).distinctBy { it.id }
            val total = latestObj?.long("commenttotal")
            val hasMore = latest.size >= safeSize
            Page(merged, if (hasMore) page + 1 else null)
        }.getOrNull()
        if (h5Result != null && h5Result.items.isNotEmpty()) {
            return h5Result
        }

        // Secondary: music.globalComment.CommentRead / GetNewCommentList (strictly PageSize <= 25!)
        val body = call("music.globalComment.CommentRead", "GetNewCommentList") {
            put("BizType", 1)
            put("BizId", song.id.toString())
            put("PageNum", page - 1)
            put("PageSize", safeSize)
            put("LastCommentSeqNo", "")
        }.obj("CommentList") ?: return h5Result ?: Page(emptyList(), null)
        val items = body.array("Comments").objects().mapNotNull { it.comment() }
        return items.page(page, safeSize, body.long("Total"), body.flag("HasMore"))
    }

    private suspend fun call(module: String, method: String, fields: JsonObjectBuilder.() -> Unit = {}) =
        gateway.call(module, method, buildJsonObject(fields))

    private fun searchId() = ThreadLocalRandom.current().nextLong(100_000_000, 9_999_999_999).toString()
}

internal fun checkDiss(data: JsonObject) {
    if (listOfNotNull(data.long("code"), data.long("subcode")).any { it != 0L }) {
        fail(FailureKind.UNAVAILABLE, "QQ 音乐返回了歌单错误")
    }
}
