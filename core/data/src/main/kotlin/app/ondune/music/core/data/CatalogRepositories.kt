package app.ondune.music.core.data

import app.ondune.music.core.model.*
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

    override suspend fun playlistSongs(id: String, page: Int, pageSize: Int) =
        if (mocked) mock.playlistSongs(id).slice(page, pageSize) else remote.playlistSongs(id, page, pageSize)

    override suspend fun albumSongs(mid: String, page: Int, pageSize: Int) =
        if (mocked) mock.songs.filter { it.album?.mid == mid }.map(mock::withLikes).slice(page, pageSize)
        else remote.albumSongs(mid, page, pageSize)

    override suspend fun popularArtists(page: Int, pageSize: Int) =
        if (mocked) mock.artists.slice(page, pageSize) else remote.popularArtists(page, pageSize)

    override suspend fun artist(mid: String): ArtistDetails {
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
        if (mocked) mock.search(query, type, page, pageSize) else remote.search(query, type, page, pageSize)

    override val recentPlays = combine(settings.useMockData, account.state) { _, _ -> history.scope() }
        .distinctUntilChanged().flatMapLatest(history::recent)

    override suspend fun likedSongs(page: Int, pageSize: Int) =
        if (mocked) mock.likedSongs().slice(page, pageSize) else library.likedSongs(page, pageSize)

    override suspend fun setLiked(song: Song, liked: Boolean) {
        if (mocked) mock.setLiked(song, liked) else library.setLiked(song, liked)
    }

    override suspend fun ownPlaylists(page: Int, pageSize: Int) =
        if (mocked) mock.ownPlaylists().slice(page, pageSize) else library.ownPlaylists(page, pageSize)

    override suspend fun collectedPlaylists(page: Int, pageSize: Int) =
        if (mocked) mock.collectedPlaylists().slice(page, pageSize) else library.collectedPlaylists(page, pageSize)

    override suspend fun collectedAlbums(page: Int, pageSize: Int) =
        if (mocked) mock.albums.take(2).slice(page, pageSize) else library.collectedAlbums(page, pageSize)

    override suspend fun followedArtists(page: Int, pageSize: Int) =
        if (mocked) mock.artists.take(2).slice(page, pageSize) else library.followedArtists(page, pageSize)

    override suspend fun createPlaylist(title: String) = if (mocked) mock.create(title) else library.createPlaylist(title)
    override suspend fun deletePlaylist(id: String) = if (mocked) mock.delete(id) else library.deletePlaylist(id)
    override suspend fun addToPlaylist(id: String, songs: List<Song>) =
        if (mocked) mock.edit(id, songs, true) else library.changeTracks(id, songs, true)
    override suspend fun removeFromPlaylist(id: String, songs: List<Song>) =
        if (mocked) mock.edit(id, songs, false) else library.changeTracks(id, songs, false)
    override suspend fun setPlaylistCollected(id: String, collected: Boolean) =
        if (mocked) mock.setCollected(id, collected) else library.setCollected(id, collected)

    override suspend fun lyrics(song: Song) = if (mocked) mock.lyrics() else remote.lyrics(song)

    override suspend fun comments(song: Song, page: Int, pageSize: Int) =
        if (mocked) mock.comments(song).slice(page, pageSize) else remote.comments(song, page, pageSize)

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
}
