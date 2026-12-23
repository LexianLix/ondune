package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.KuGouApi
import app.ondune.music.core.network.KuWoApi
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.ShareLinkParser
import app.ondune.music.core.network.SubsonicApi
import app.ondune.music.core.network.XimalayaApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Singleton
internal class CatalogRepositories @Inject constructor(
    private val remote: RemoteCatalog,
    private val library: RemoteLibrary,
    private val mock: MockCatalog,
    private val settings: SettingsRepository,
    private val account: AuthRepository,
    private val history: RoomHistory,
    private val dao: OnduneDao,
    private val netEaseApi: NetEaseApi,
    private val kuGouApi: KuGouApi,
    private val kuWoApi: KuWoApi,
    private val ximalayaApi: XimalayaApi,
    private val subsonicApi: SubsonicApi,
    private val shareLinkParser: ShareLinkParser,
    private val multiAccount: MultiPlatformAccountHub,
    private val localPlaylists: LocalPlaylistStore,
    private val localAudioScanner: LocalAudioScanner,
    private val localTrackEnricher: LocalTrackEnricher,
    private val podcastStore: PodcastSubscriptionStore,
) : BrowseRepository, SearchRepository, HomeRepository, SongDetailRepository, LibraryRepository {
    private val mocked get() = settings.useMockData.value

    override suspend fun home(): HomeFeed = if (mocked) mock.home() else coroutineScope {
        val daily = async { shelf { remote.daily() } }
        val radar = async { shelf { remote.radar() } }
        val featured = async { shelf { remote.featured() } }
        val newSongs = async { shelf { remote.newSongs().items } }
        val newAlbums = async { shelf { remote.newAlbums().items } }
        val charts = async { shelf { remote.charts() } }
        HomeFeed(daily.await().orEmpty(), radar.await().orEmpty(), featured.await().orEmpty(),
            newSongs.await().orEmpty(), newAlbums.await().orEmpty(), charts.await().orEmpty(), buildSet {
                if (daily.await() == null) add(Shelf.DAILY)
                if (radar.await() == null) add(Shelf.RADAR)
                if (featured.await() == null) add(Shelf.FEATURED)
                if (newSongs.await() == null) add(Shelf.NEW_SONGS)
                if (newAlbums.await() == null) add(Shelf.NEW_ALBUMS)
                if (charts.await() == null) add(Shelf.CHARTS)
            })
    }

    override suspend fun charts() = if (mocked) mock.charts else remote.charts()
    override suspend fun chartSongs(id: String, page: Int, pageSize: Int) =
        if (mocked) mock.songs.map(mock::withLikes).slice(page, pageSize) else remote.chartSongs(id, page, pageSize)

    override suspend fun newSongs(page: Int, pageSize: Int) =
        if (mocked) mock.songs.asReversed().map(mock::withLikes).slice(page, pageSize) else remote.newSongs(page, pageSize)

    override suspend fun newAlbums(page: Int, pageSize: Int) =
        if (mocked) mock.albums.slice(page, pageSize) else remote.newAlbums(page, pageSize)

    override suspend fun playlistCategories() = if (mocked) mock.categories else remote.playlistCategories()

    override suspend fun playlists(categoryId: String, page: Int, pageSize: Int) =
        if (mocked) mock.recommendations.slice(page, pageSize) else remote.playlists(categoryId, page, pageSize)

    override suspend fun playlistSongs(id: String, page: Int, pageSize: Int): Page<Song> {
        if (LocalPlaylistStore.isLocalPlaylistId(id)) {
            return localPlaylists.songsOf(id).slice(page, pageSize)
        }
        if (XimalayaApi.isXimalayaId(id)) {
            val remotePage = runCatching {
                ximalayaApi.albumTracksPage(id, page, pageSize, isAsc = true, cookie = multiAccount.currentXimalayaCookie())
            }.getOrNull()
            if (remotePage != null) {
                return Page(remotePage.episodes, if (remotePage.hasMore) page + 1 else null)
            }
            podcastStore.findById(id)?.let { cached ->
                if (cached.episodes.isNotEmpty()) return cached.episodes.slice(page, pageSize)
            }
            val pageData = ximalayaApi.albumTracksPage(id, page, pageSize, isAsc = true, cookie = multiAccount.currentXimalayaCookie())
            return Page(pageData.episodes, if (pageData.hasMore) page + 1 else null)
        }
        podcastStore.findById(id)?.let { feed ->
            return feed.episodes.slice(page, pageSize)
        }
        if (NetEaseApi.isNetEaseId(id)) {
            val neId = NetEaseApi.parseId(id) ?: fail(FailureKind.INVALID_RESPONSE, "无效的网易云歌单 ID")
            val (_, songs) = netEaseApi.playlistDetail(neId, multiAccount.currentNetEaseCookie())
            return songs.slice(page, pageSize)
        }
        if (KuGouApi.isKuGouId(id)) {
            val (_, songs) = shareLinkParser.fetchKuGouPlaylist(id.removePrefix(KuGouApi.PREFIX))
            return songs.slice(page, pageSize)
        }
        if (SubsonicApi.isSubsonicId(id)) {
            val session = multiAccount.currentSubsonicSession()
                ?: fail(FailureKind.SIGN_IN_REQUIRED, "请先在账号中心连接 Navidrome 私有云")
            return subsonicApi.playlistSongs(session, id).slice(page, pageSize)
        }
        if (KuWoApi.isKuWoId(id)) {
            val (_, songs) = shareLinkParser.fetchKuWoPlaylist(id.removePrefix(KuWoApi.PREFIX))
            return songs.slice(page, pageSize)
        }
        return if (mocked) mock.playlistSongs(id).slice(page, pageSize) else remote.playlistSongs(id, page, pageSize)
    }

    override suspend fun albumSongs(mid: String, page: Int, pageSize: Int): Page<Song> {
        if (SubsonicApi.isSubsonicId(mid)) {
            val session = multiAccount.currentSubsonicSession()
                ?: fail(FailureKind.SIGN_IN_REQUIRED, "请先在账号中心连接 Navidrome 私有云")
            return subsonicApi.albumSongs(session, mid).slice(page, pageSize)
        }
        if (NetEaseApi.isNetEaseId(mid)) {
            val neId = NetEaseApi.parseId(mid) ?: fail(FailureKind.INVALID_RESPONSE, "无效的网易云专辑 ID")
            return netEaseApi.albumSongs(neId, multiAccount.currentNetEaseCookie()).slice(page, pageSize)
        }
        return if (mocked) mock.songs.filter { it.album?.mid == mid }.map(mock::withLikes).slice(page, pageSize)
        else remote.albumSongs(mid, page, pageSize)
    }

    override suspend fun popularArtists(page: Int, pageSize: Int) =
        if (mocked) mock.artists.slice(page, pageSize) else remote.popularArtists(page, pageSize)

    override suspend fun artist(mid: String): ArtistDetails {
        if (NetEaseApi.isNetEaseId(mid)) {
            val neId = NetEaseApi.parseId(mid) ?: fail(FailureKind.INVALID_RESPONSE, "无效的网易云歌手 ID")
            return netEaseApi.artistDetail(neId, multiAccount.currentNetEaseCookie())
        }
        if (!mocked) return remote.artist(mid)
        val profile = mock.artists.firstOrNull { it.mid == mid } ?: fail(FailureKind.UNAVAILABLE, "模拟歌手不存在")
        return ArtistDetails(profile, mock.songs.filter { profile in it.artists }.map(mock::withLikes),
            mock.albums.filter { profile in it.artists })
    }

    override suspend fun hotKeywords() = if (mocked) mock.songs.take(10).map { SearchSuggestion(it.title) }
        else remote.hotKeywords()

    override suspend fun suggestions(query: String) =
        if (mocked) mock.search(query, SearchType.SONG, 1, 10).songs.map { SearchSuggestion(it.title, SearchType.SONG) }
        else remote.suggestions(query)

    override suspend fun search(query: String, type: SearchType, page: Int, pageSize: Int) =
        searchBySource(query, type, sourceFilter = null, page = page, pageSize = pageSize)

    override suspend fun searchBySource(
        query: String,
        type: SearchType,
        sourceFilter: AudioSource?,
        page: Int,
        pageSize: Int,
    ): SearchResult {
        if (mocked) return mock.search(query, type, page, pageSize)
        return when (sourceFilter) {
            AudioSource.QQ_MUSIC -> remote.search(query, type, page, pageSize)
            AudioSource.NETEASE -> netEaseApi.search(query, type, page, pageSize, multiAccount.currentNetEaseCookie())
            AudioSource.KUGOU -> kuGouApi.search(query, type, page, pageSize)
            AudioSource.KUWO -> kuWoApi.search(query, type, page, pageSize)
            AudioSource.SUBSONIC -> {
                val session = multiAccount.currentSubsonicSession()
                val songs = if (session != null && type == SearchType.SONG) {
                    subsonicApi.search(session, query, pageSize)
                } else emptyList()
                SearchResult(type = type, page = page, songs = songs)
            }
            AudioSource.LOCAL -> {
                val q = query.trim().lowercase()
                val songs = localAudioScanner.songs.value.filter { s ->
                    s.title.lowercase().contains(q) || s.artists.any { it.name.lowercase().contains(q) }
                }
                SearchResult(type = type, page = page, songs = songs)
            }
            null -> coroutineScope {
                val perSource = (pageSize / 3).coerceAtLeast(8)
                val qqDef = async { runCatching { remote.search(query, type, page, perSource) }.getOrNull() }
                val neDef = async {
                    runCatching { netEaseApi.search(query, type, page, perSource, multiAccount.currentNetEaseCookie()) }.getOrNull()
                }
                val kgDef = async { runCatching { kuGouApi.search(query, type, page, perSource) }.getOrNull() }
                val kwDef = async { runCatching { kuWoApi.search(query, type, page, perSource) }.getOrNull() }
                val results = listOfNotNull(qqDef.await(), neDef.await(), kgDef.await(), kwDef.await())
                if (results.isEmpty()) {
                    remote.search(query, type, page, pageSize)
                } else {
                    SearchResult(
                        type = type,
                        page = page,
                        nextPage = results.firstNotNullOfOrNull { it.nextPage },
                        songs = interleaveAll(results.map { it.songs }),
                        albums = interleaveAll(results.map { it.albums }),
                        artists = interleaveAll(results.map { it.artists }),
                        playlists = interleaveAll(results.map { it.playlists }),
                        lyricHits = results.flatMap { it.lyricHits },
                    )
                }
            }
            else -> remote.search(query, type, page, pageSize)
        }
    }

    override val recentPlays = combine(settings.useMockData, account.state) { _, _ -> history.scope() }
        .distinctUntilChanged().flatMapLatest(history::recent)

    override val likedMids: StateFlow<Set<String>> = localPlaylists.likedMids

    override suspend fun likedSongs(page: Int, pageSize: Int): Page<Song> {
        if (mocked) return mock.likedSongs().slice(page, pageSize)
        val unliked = localPlaylists.unlikedSet()
        val merged = LinkedHashMap<String, Song>()
        // 1. Local cross-platform liked songs always appear first & never disappear
        localPlaylists.likedList().forEach { s ->
            merged[s.mid] = s.copy(isLiked = true)
        }
        // 2. Merge QQ Music cloud liked songs if signed in
        runCatching { library.likedSongs(1, 200).items }.getOrNull().orEmpty().forEach { s ->
            if (s.mid !in unliked && s.mid !in merged) {
                merged[s.mid] = s.copy(isLiked = true)
            }
        }
        // 3. Merge NetEase Cloud Music "我喜欢的音乐" if signed in
        val neSession = multiAccount.currentNetEaseSession()
        if (neSession != null) {
            runCatching {
                val (owned, _) = netEaseApi.userPlaylists(neSession.userId, neSession.cookieHeader)
                val favId = owned.firstOrNull()?.id?.let(NetEaseApi::parseId)
                if (favId != null) {
                    netEaseApi.playlistDetail(favId, neSession.cookieHeader).second
                } else emptyList()
            }.getOrNull().orEmpty().forEach { s ->
                if (s.mid !in unliked && s.mid !in merged) {
                    merged[s.mid] = s.copy(isLiked = true)
                }
            }
        }
        return merged.values.toList().slice(page, pageSize)
    }

    override suspend fun setLiked(song: Song, liked: Boolean) {
        if (mocked) {
            mock.setLiked(song, liked)
            return
        }
        // Always persist locally first so liking ANY song on ANY platform succeeds instantaneously!
        localPlaylists.setLiked(song, liked)
        // Best-effort sync back to native cloud platform without rolling back local favorite
        when {
            song.source == AudioSource.NETEASE || NetEaseApi.isNetEaseId(song.mid) -> {
                val neCookie = multiAccount.currentNetEaseCookie()
                val neId = NetEaseApi.parseId(song.mid) ?: song.id
                if (!neCookie.isNullOrBlank() && neId > 0L) {
                    runCatching { netEaseApi.likeSong(neId, liked, neCookie) }
                }
            }
            song.source == AudioSource.SUBSONIC || SubsonicApi.isSubsonicId(song.mid) -> {
                val subSession = multiAccount.currentSubsonicSession()
                if (subSession != null) {
                    runCatching { subsonicApi.setStarred(subSession, song.mediaMid.ifBlank { song.mid }, liked) }
                }
            }
            song.source == AudioSource.QQ_MUSIC && !song.mid.contains('_') && account.state.value is AuthState.SignedIn -> {
                runCatching { library.setLiked(song, liked) }
            }
        }
    }

    override suspend fun ownPlaylists(page: Int, pageSize: Int): Page<Playlist> {
        if (mocked) return mock.ownPlaylists().slice(page, pageSize)
        val merged = mutableListOf<Playlist>()
        // 1. Local & imported cross-platform playlists always come first
        merged += localPlaylists.asPlaylists()
        // 2. QQ Music owned playlists (if signed in)
        if (account.state.value is AuthState.SignedIn) {
            runCatching { library.ownPlaylists(1, 50).items }.getOrNull()?.let { merged += it }
        }
        // 3. NetEase Cloud Music owned playlists (if signed in)
        val neSession = multiAccount.currentNetEaseSession()
        if (neSession != null) {
            runCatching { netEaseApi.userPlaylists(neSession.userId, neSession.cookieHeader).first }
                .getOrNull()?.let { merged += it }
        }
        // 4. Navidrome / OpenSubsonic playlists (if connected)
        val subSession = multiAccount.currentSubsonicSession()
        if (subSession != null) {
            runCatching { subsonicApi.playlists(subSession) }.getOrNull()?.let { merged += it }
        }
        return merged.slice(page, pageSize)
    }

    override suspend fun collectedPlaylists(page: Int, pageSize: Int): Page<Playlist> {
        if (mocked) return mock.collectedPlaylists().slice(page, pageSize)
        val merged = mutableListOf<Playlist>()
        if (account.state.value is AuthState.SignedIn) {
            runCatching { library.collectedPlaylists(1, 50).items }.getOrNull()?.let { merged += it }
        }
        val neSession = multiAccount.currentNetEaseSession()
        if (neSession != null) {
            runCatching { netEaseApi.userPlaylists(neSession.userId, neSession.cookieHeader).second }
                .getOrNull()?.let { merged += it }
        }
        return merged.slice(page, pageSize)
    }

    override suspend fun collectedAlbums(page: Int, pageSize: Int) =
        if (mocked) mock.albums.take(2).slice(page, pageSize) else library.collectedAlbums(page, pageSize)

    override suspend fun followedArtists(page: Int, pageSize: Int) =
        if (mocked) mock.artists.take(2).slice(page, pageSize) else library.followedArtists(page, pageSize)

    override suspend fun createPlaylist(title: String): Playlist {
        if (mocked) return mock.create(title)
        return if (account.state.value is AuthState.SignedIn) {
            runCatching { library.createPlaylist(title) }
                .getOrElse { localPlaylists.createLocal(title).toPlaylist() }
        } else {
            localPlaylists.createLocal(title).toPlaylist()
        }
    }

    override suspend fun deletePlaylist(id: String) {
        if (LocalPlaylistStore.isLocalPlaylistId(id)) {
            localPlaylists.delete(id)
            return
        }
        if (mocked) mock.delete(id) else library.deletePlaylist(id)
    }

    override suspend fun addToPlaylist(id: String, songs: List<Song>) {
        if (LocalPlaylistStore.isLocalPlaylistId(id)) {
            localPlaylists.addSongs(id, songs)
            return
        }
        if (mocked) {
            mock.edit(id, songs, true)
            return
        }
        val qqEligible = songs.filter { it.source == AudioSource.QQ_MUSIC && it.id > 0L }
        if (qqEligible.isNotEmpty()) {
            library.changeTracks(id, qqEligible, true)
        } else {
            fail(FailureKind.UNAVAILABLE, "该歌曲为非 QQ 音源，请收藏到本机跨平台歌单（或新建歌单）")
        }
    }

    override suspend fun removeFromPlaylist(id: String, songs: List<Song>) {
        if (LocalPlaylistStore.isLocalPlaylistId(id)) {
            localPlaylists.removeSongs(id, songs.mapTo(HashSet()) { it.mid })
            return
        }
        if (mocked) mock.edit(id, songs, false) else library.changeTracks(id, songs, false)
    }

    override suspend fun setPlaylistCollected(id: String, collected: Boolean) =
        if (mocked) mock.setCollected(id, collected) else library.setCollected(id, collected)

    override suspend fun lyrics(song: Song): LyricData {
        if (mocked) return mock.lyrics()
        if (song.contentKind != ContentKind.MUSIC) return LyricData(emptyList())
        if (song.source == AudioSource.LOCAL || LocalAudioScanner.isLocalId(song.mid)) {
            localAudioScanner.readSiblingLyrics(song)?.let { return it }
            localTrackEnricher.readCachedLyrics(song.mid)?.let { return it }
            val cleanArtist = song.artists.firstOrNull()?.name
                ?.takeUnless { it == "本地歌手" || it.equals("<unknown>", true) }
                .orEmpty()
            val query = "${song.title} $cleanArtist".trim()
            val neSong = runCatching {
                netEaseApi.search(query, SearchType.SONG, 1, 1, multiAccount.currentNetEaseCookie()).songs.firstOrNull()
            }.getOrNull()
            if (neSong != null) {
                val data = netEaseApi.lyrics(NetEaseApi.parseId(neSong.mid) ?: neSong.id, multiAccount.currentNetEaseCookie())
                if (data.lines.isNotEmpty()) {
                    localTrackEnricher.saveCachedLyrics(song.mid, data)
                    return data
                }
            }
            val qqSong = runCatching { remote.search(query, SearchType.SONG, 1, 1).songs.firstOrNull() }.getOrNull()
            if (qqSong != null) {
                val data = runCatching { remote.lyrics(qqSong) }.getOrNull()
                if (data != null && data.lines.isNotEmpty()) {
                    localTrackEnricher.saveCachedLyrics(song.mid, data)
                    return data
                }
            }
            return LyricData(emptyList())
        }
        if (song.source == AudioSource.SUBSONIC || SubsonicApi.isSubsonicId(song.mid)) {
            val query = "${song.title} ${song.artists.firstOrNull()?.name.orEmpty()}".trim()
            val neSong = runCatching {
                netEaseApi.search(query, SearchType.SONG, 1, 1, multiAccount.currentNetEaseCookie()).songs.firstOrNull()
            }.getOrNull()
            if (neSong != null) {
                return netEaseApi.lyrics(NetEaseApi.parseId(neSong.mid) ?: neSong.id, multiAccount.currentNetEaseCookie())
            }
            return LyricData(emptyList())
        }
        if (song.source == AudioSource.NETEASE || NetEaseApi.isNetEaseId(song.mid)) {
            val neId = NetEaseApi.parseId(song.mid) ?: song.id
            return netEaseApi.lyrics(neId, multiAccount.currentNetEaseCookie())
        }
        if (song.source == AudioSource.KUGOU || KuGouApi.isKuGouId(song.mid)) {
            val native = runCatching { kuGouApi.lyrics(song) }.getOrNull()
            if (native != null && native.lines.isNotEmpty()) return native
        }
        if (song.source == AudioSource.KUWO || KuWoApi.isKuWoId(song.mid)) {
            val native = runCatching { kuWoApi.lyrics(song) }.getOrNull()
            if (native != null && native.lines.isNotEmpty()) return native
        }
        if (song.source == AudioSource.KUGOU || song.source == AudioSource.KUWO) {
            val query = "${song.title} ${song.artists.firstOrNull()?.name.orEmpty()}".trim()
            val neSong = runCatching {
                netEaseApi.search(query, SearchType.SONG, 1, 1, multiAccount.currentNetEaseCookie()).songs.firstOrNull()
            }.getOrNull()
            if (neSong != null) {
                return netEaseApi.lyrics(NetEaseApi.parseId(neSong.mid) ?: neSong.id, multiAccount.currentNetEaseCookie())
            }
        }
        return remote.lyrics(song)
    }

    override suspend fun comments(song: Song, page: Int, pageSize: Int): Page<Comment> {
        if (mocked) return mock.comments(song).slice(page, pageSize)
        if (song.contentKind != ContentKind.MUSIC) return Page(emptyList())
        if (song.source == AudioSource.LOCAL || song.source == AudioSource.SUBSONIC) {
            return Page(emptyList())
        }
        if (song.source == AudioSource.NETEASE || NetEaseApi.isNetEaseId(song.mid)) {
            val neId = NetEaseApi.parseId(song.mid) ?: song.id
            return netEaseApi.comments(neId, page, pageSize, multiAccount.currentNetEaseCookie())
        }
        return remote.comments(song, page, pageSize)
    }

    override fun lyricOffsetMs(songMid: String) = dao.offset(songMid).map { it ?: 0L }.distinctUntilChanged()

    override suspend fun setLyricOffsetMs(songMid: String, offsetMs: Long) {
        require(songMid.isNotBlank())
        dao.putOffset(OffsetRow(songMid, offsetMs.coerceIn(-5000L, 5000L)))
    }

    private suspend fun <T> shelf(load: suspend () -> T): T? = try {
        load()
    } catch (_: OnduneException) {
        null
    }

    private fun <T> interleaveAll(lists: List<List<T>>): List<T> {
        val nonEmpty = lists.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return emptyList()
        if (nonEmpty.size == 1) return nonEmpty.first()
        val max = nonEmpty.maxOf { it.size }
        val out = ArrayList<T>(nonEmpty.sumOf { it.size })
        for (i in 0 until max) {
            for (list in nonEmpty) {
                if (i < list.size) out += list[i]
            }
        }
        return out
    }
}
