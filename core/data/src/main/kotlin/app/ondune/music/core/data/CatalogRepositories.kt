package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.NetEaseApi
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
    private val multiAccount: MultiPlatformAccountHub,
    private val localPlaylists: LocalPlaylistStore,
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
        if (NetEaseApi.isNetEaseId(id)) {
            val neId = NetEaseApi.parseId(id) ?: fail(FailureKind.INVALID_RESPONSE, "无效的网易云歌单 ID")
            val (_, songs) = netEaseApi.playlistDetail(neId, multiAccount.currentNetEaseCookie())
            return songs.slice(page, pageSize)
        }
        return if (mocked) mock.playlistSongs(id).slice(page, pageSize) else remote.playlistSongs(id, page, pageSize)
    }

    override suspend fun albumSongs(mid: String, page: Int, pageSize: Int): Page<Song> {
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
            null -> coroutineScope {
                val perSource = (pageSize / 2).coerceAtLeast(10)
                val qqDeferred = async {
                    runCatching { remote.search(query, type, page, perSource) }.getOrNull()
                }
                val neDeferred = async {
                    runCatching {
                        netEaseApi.search(query, type, page, perSource, multiAccount.currentNetEaseCookie())
                    }.getOrNull()
                }
                val qq = qqDeferred.await()
                val ne = neDeferred.await()
                if (qq == null && ne == null) {
                    // Surface real error from primary source
                    remote.search(query, type, page, pageSize)
                } else {
                    SearchResult(
                        type = type,
                        page = page,
                        nextPage = qq?.nextPage ?: ne?.nextPage,
                        songs = interleave(qq?.songs.orEmpty(), ne?.songs.orEmpty()),
                        albums = interleave(qq?.albums.orEmpty(), ne?.albums.orEmpty()),
                        artists = interleave(qq?.artists.orEmpty(), ne?.artists.orEmpty()),
                        playlists = interleave(qq?.playlists.orEmpty(), ne?.playlists.orEmpty()),
                        lyricHits = qq?.lyricHits.orEmpty(),
                    )
                }
            }
            else -> remote.search(query, type, page, pageSize)
        }
    }

    override val recentPlays = combine(settings.useMockData, account.state) { _, _ -> history.scope() }
        .distinctUntilChanged().flatMapLatest(history::recent)

    override suspend fun likedSongs(page: Int, pageSize: Int): Page<Song> {
        if (mocked) return mock.likedSongs().slice(page, pageSize)
        val qqLiked = runCatching { library.likedSongs(page, pageSize) }.getOrNull()
        if (qqLiked != null) return qqLiked
        // If QQ is signed out but NetEase is signed in, surface NetEase's first owned ("我喜欢的音乐") playlist!
        val neSession = multiAccount.currentNetEaseSession()
        if (neSession != null) {
            val (owned, _) = netEaseApi.userPlaylists(neSession.userId, neSession.cookieHeader)
            val favId = owned.firstOrNull()?.id?.let(NetEaseApi::parseId)
            if (favId != null) {
                val (_, songs) = netEaseApi.playlistDetail(favId, neSession.cookieHeader)
                return songs.slice(page, pageSize)
            }
        }
        return Page(emptyList())
    }

    override suspend fun setLiked(song: Song, liked: Boolean) {
        if (mocked) mock.setLiked(song, liked) else library.setLiked(song, liked)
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
            library.createPlaylist(title)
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
        if (mocked) mock.edit(id, songs, true) else library.changeTracks(id, songs, true)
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
        if (song.source == AudioSource.NETEASE || NetEaseApi.isNetEaseId(song.mid)) {
            val neId = NetEaseApi.parseId(song.mid) ?: song.id
            return netEaseApi.lyrics(neId, multiAccount.currentNetEaseCookie())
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

    private fun <T> interleave(first: List<T>, second: List<T>): List<T> {
        if (first.isEmpty()) return second
        if (second.isEmpty()) return first
        val out = ArrayList<T>(first.size + second.size)
        val max = maxOf(first.size, second.size)
        for (i in 0 until max) {
            if (i < first.size) out += first[i]
            if (i < second.size) out += second[i]
        }
        return out
    }
}
