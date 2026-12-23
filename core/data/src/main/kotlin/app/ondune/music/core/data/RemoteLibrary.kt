package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RemoteLibrary @Inject constructor(private val gateway: Gateway, private val account: AccountRepository) {
    @Volatile
    private var cachedLikedTid: Pair<String, Long>? = null

    suspend fun likedSongs(page: Int, size: Int): Page<Song> = account.authorized { session ->
        val data = gateway.call("music.srfDissInfo.DissInfo", "CgiGetDiss", buildJsonObject {
            put("disstid", 0)
            put("dirid", LIKED_DIRECTORY)
            put("enc_host_uin", encryptedId(session))
            put("tag", true)
            put("userinfo", true)
            put("orderlist", true)
            put("song_begin", offset(page, size))
            put("song_num", size)
        }, session)
        checkDiss(data)
        data.rows("songlist").mapNotNull { it.song()?.copy(isLiked = true) }.page(page, size, data.long("total_song_num"))
    }

    suspend fun setLiked(song: Song, liked: Boolean) = account.authorized(readOnly = false) { session ->
        val resolvedSong = if (song.id > 0L) song else resolveQqSongId(song, session) ?: song
        val likedTid = resolveLikedTid(session)
        editTracks(LIKED_DIRECTORY, likedTid, listOf(resolvedSong), liked, session)
    }

    private suspend fun resolveLikedTid(session: MusicSession): Long {
        cachedLikedTid?.takeIf { it.first == session.id && it.second > 0L }?.let { return it.second }
        val tid = runCatching {
            own(session).firstOrNull { it.directoryId == LIKED_DIRECTORY }?.id?.toLongOrNull()
        }.getOrNull() ?: 0L
        if (tid > 0L) cachedLikedTid = session.id to tid
        return tid
    }

    private suspend fun resolveQqSongId(song: Song, session: MusicSession): Song? {
        val cleanMid = song.mid.trim()
        if (cleanMid.isBlank() || cleanMid.contains('_')) return null
        return runCatching {
            val data = gateway.call(
                module = "music.trackInfo.UniformRuleCtrl",
                method = "CgiGetTrackInfo",
                parameters = buildJsonObject {
                    putJsonArray("mids") { add(cleanMid) }
                    putJsonArray("types") { add(0) }
                },
                session = session,
            )
            val id = data.array("tracks").objects().firstOrNull()?.long("id") ?: 0L
            if (id > 0L) song.copy(id = id) else null
        }.getOrNull()
    }

    suspend fun ownPlaylists(page: Int, size: Int): Page<Playlist> = account.authorized { session ->
        own(session).filter { it.directoryId != LIKED_DIRECTORY }.slice(page, size)
    }

    private suspend fun own(session: MusicSession): List<Playlist> =
        gateway.call("music.musicasset.PlaylistBaseRead", "GetPlaylistByUin",
            buildJsonObject { put("uin", session.id) }, session).rows("v_playlist").mapNotNull { it.playlist(owned = true) }

    suspend fun collectedPlaylists(page: Int, size: Int): Page<Playlist> = account.authorized { session ->
        val data = gateway.call("music.musicasset.PlaylistFavRead", "CgiGetPlaylistFavInfo", buildJsonObject {
            put("uin", encryptedId(session))
            put("offset", offset(page, size))
            put("size", size)
        }, session)
        data.rows("v_list").mapNotNull { it.playlist(collected = true) }.page(page, size, data.long("total"), data.flag("hasmore"))
    }

    suspend fun collectedAlbums(page: Int, size: Int): Page<Album> = account.authorized { session ->
        val data = gateway.call("music.musicasset.AlbumFavRead", "CgiGetAlbumFavInfo", buildJsonObject {
            put("euin", encryptedId(session))
            put("offset", offset(page, size))
            put("size", size)
        }, session)
        data.rows("v_list").mapNotNull { it.album() }.page(page, size, data.long("total"), data.flag("hasmore"))
    }

    suspend fun followedArtists(page: Int, size: Int): Page<Artist> = account.authorized { session ->
        val data = gateway.call("music.concern.RelationList", "GetFollowSingerList", buildJsonObject {
            put("HostUin", encryptedId(session))
            put("From", offset(page, size))
            put("Size", size)
        }, session)
        data.rows("List", "SingerList", "v_singer").mapNotNull { (it.obj("Singer") ?: it).artist() }
            .page(page, size, data.long("Total", "total"))
    }

    suspend fun createPlaylist(title: String): Playlist = account.authorized(readOnly = false) { session ->
        require(title.isNotBlank() && title.length <= 100)
        val data = gateway.call("music.musicasset.PlaylistBaseWrite", "AddPlaylist",
            buildJsonObject { put("dirName", title) }, session)
        checkMutation(data)
        val directory = data.long("dirId", "dirid")
        val publicId = data.text("tid", "dissid", "playlistId")?.takeUnless { it == "0" }
        if (publicId != null) Playlist(publicId, title, isOwned = true, directoryId = directory)
        else own(session).firstOrNull { it.directoryId == directory && directory != null } ?: invalidResponse()
    }

    suspend fun deletePlaylist(id: String) = account.authorized(readOnly = false) { session ->
        val directory = ownedPlaylist(session, id).directoryId ?: invalidResponse()
        val data = gateway.call("music.musicasset.PlaylistBaseWrite", "DelPlaylist",
            buildJsonObject { put("dirId", directory) }, session)
        checkMutation(data)
    }

    suspend fun changeTracks(id: String, songs: List<Song>, add: Boolean) {
        account.authorized(readOnly = false) { session ->
            val playlist = ownedPlaylist(session, id)
            editTracks(playlist.directoryId ?: invalidResponse(), playlist.id.toLong(), songs, add, session)
        }
    }

    private suspend fun editTracks(directory: Long, tid: Long, songs: List<Song>, add: Boolean) {
        account.authorized(readOnly = false) { editTracks(directory, tid, songs, add, it) }
    }

    private suspend fun editTracks(directory: Long, tid: Long, songs: List<Song>, add: Boolean, session: MusicSession) {
        if (songs.isEmpty()) return
        require(songs.size <= 100 && songs.all { it.id > 0 })
        val data = gateway.call("music.musicasset.PlaylistDetailWrite", if (add) "AddSonglist" else "DelSonglist",
            buildJsonObject {
                put("dirId", directory)
                put("tid", tid)
                put("bFmtUtf8", true)
                putJsonArray("v_songInfo") {
                    songs.distinctBy { it.id }.forEach { song ->
                        add(buildJsonObject {
                            put("songId", song.id)
                            put("songType", when (song.sourceType) {
                                0, 1 -> 0
                                5, 111, 112, 113 -> song.sourceType
                                else -> 1
                            })
                        })
                    }
                }
            }, session)
        checkMutation(data)
    }

    suspend fun setCollected(id: String, collected: Boolean) = account.authorized(readOnly = false) { session ->
        val data = gateway.call("music.musicasset.PlaylistFavWrite",
            if (collected) "FavPlaylist" else "CancelFavPlaylist",
            buildJsonObject {
                put("uin", encryptedId(session))
                putJsonArray("v_playlistId") { add(id.toLong()) }
            }, session)
        checkMutation(data)
    }

    private suspend fun ownedPlaylist(session: MusicSession, id: String): Playlist =
        own(session).firstOrNull { it.id == id && it.directoryId != LIKED_DIRECTORY }
            ?: fail(FailureKind.FORBIDDEN, "当前账号没有这个歌单的编辑权限")

    private suspend fun encryptedId(session: MusicSession): String {
        session.encryptedId?.takeIf { it.isNotBlank() }?.let { return it }
        // 1. Try UnifiedHomepageSrv.GetHomepageHeader (returns EncryptedUin directly for numeric uin)
        runCatching {
            val hp = gateway.call(
                module = "music.UnifiedHomepage.UnifiedHomepageSrv",
                method = "GetHomepageHeader",
                parameters = buildJsonObject {
                    put("uin", session.id)
                    put("IsQueryTabDetail", 1)
                },
                session = session,
                common = buildJsonObject {
                    put("ct", 11)
                    put("cv", 13020508)
                    put("v", 13020508)
                    put("tmeAppID", "qqmusic")
                    put("tmeLoginType", if (session.loginType > 0) session.loginType else 1)
                },
            )
            hp.obj("Info")?.obj("BaseInfo")?.text("EncryptedUin", "encryptedUin")
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }

        // 2. Fallback: GetPlaylistByUin -> CgiGetDiss(dirinfo.encrypt_uin)
        val data = gateway.call("music.musicasset.PlaylistBaseRead", "GetPlaylistByUin",
            buildJsonObject { put("uin", session.id) }, session)
        val rows = data.array("v_playlist").objects()
        val likedRow = rows.firstOrNull { it.long("dirid", "dirId") == LIKED_DIRECTORY }
        val direct = data.text("encrypt_uin", "encryptUin", "euin")
            ?: likedRow?.text("encrypt_uin", "encryptUin", "euin")
        if (!direct.isNullOrBlank()) return direct

        val anchorTid = likedRow?.long("tid") ?: rows.firstNotNullOfOrNull { it.long("tid")?.takeIf { tid -> tid > 0L } }
        if (anchorTid != null && anchorTid > 0L) {
            runCatching {
                val diss = gateway.call(
                    module = "music.srfDissInfo.DissInfo",
                    method = "CgiGetDiss",
                    parameters = buildJsonObject {
                        put("disstid", anchorTid)
                        put("song_begin", 0)
                        put("song_num", 1)
                        put("userinfo", true)
                    },
                    session = session,
                )
                diss.obj("dirinfo")?.text("encrypt_uin")
                    ?: diss.obj("dirinfo")?.obj("creator")?.text("encrypt_uin")
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        fail(FailureKind.UNAVAILABLE, "此登录会话缺少资料库所需的账号标识")
    }

    private fun checkMutation(data: JsonObject) {
        val codes = listOfNotNull(data.long("retCode", "retcode", "code"), data.long("result"))
        if (codes.any { it != 0L } || !data.array("v_failedPlaylistId", "v_failSongs").isNullOrEmpty()) {
            fail(FailureKind.UNAVAILABLE, "QQ 音乐未确认本次修改")
        }
    }

    private companion object {
        const val LIKED_DIRECTORY = 201L
    }
}
