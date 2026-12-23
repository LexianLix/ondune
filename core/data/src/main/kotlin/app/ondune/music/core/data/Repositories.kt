package app.ondune.music.core.data

import app.ondune.music.core.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val state: StateFlow<AuthState>
    suspend fun beginQrLogin(provider: LoginProvider): QrLoginSession
    suspend fun pollQrLogin(sessionId: String): QrLoginSession
    suspend fun cancelQrLogin(sessionId: String)
    suspend fun sendPhoneCode(phone: String, countryCode: Int = 86): PhoneAuthCodeResult
    suspend fun loginWithPhone(phone: String, authCode: String): UserProfile
    suspend fun importCookie(cookie: String): UserProfile
    suspend fun refresh(): UserProfile
    suspend fun signOut()
}

interface HomeRepository {
    suspend fun home(): HomeFeed
}

interface BrowseRepository {
    suspend fun charts(): List<Chart>
    suspend fun chartSongs(id: String, page: Int = 1, pageSize: Int = 30): Page<Song>
    suspend fun newSongs(page: Int = 1, pageSize: Int = 30): Page<Song>
    suspend fun newAlbums(page: Int = 1, pageSize: Int = 30): Page<Album>
    suspend fun playlistCategories(): List<PlaylistCategory>
    suspend fun playlists(categoryId: String, page: Int = 1, pageSize: Int = 30): Page<Playlist>
    suspend fun playlistSongs(id: String, page: Int = 1, pageSize: Int = 30): Page<Song>
    suspend fun albumSongs(mid: String, page: Int = 1, pageSize: Int = 30): Page<Song>
    suspend fun popularArtists(page: Int = 1, pageSize: Int = 30): Page<Artist>
    suspend fun artist(mid: String): ArtistDetails
}

interface SearchRepository {
    suspend fun hotKeywords(): List<SearchSuggestion>
    suspend fun suggestions(query: String): List<SearchSuggestion>
    suspend fun search(query: String, type: SearchType, page: Int = 1, pageSize: Int = 30): SearchResult
    suspend fun searchBySource(
        query: String,
        type: SearchType,
        sourceFilter: AudioSource?,
        page: Int = 1,
        pageSize: Int = 30,
    ): SearchResult = search(query, type, page, pageSize)
}

interface MultiPlatformRepository {
    val netEaseState: StateFlow<AuthState>
    val kuGouState: StateFlow<AuthState>
    val kuWoState: StateFlow<AuthState>
    val ximalayaState: StateFlow<AuthState>
    val subsonicState: StateFlow<AuthState>
    val localPlaylists: StateFlow<List<LocalPlaylist>>
    val podcastFeeds: StateFlow<List<PodcastFeed>>
    val audiobookProgress: StateFlow<Map<String, AudiobookProgress>>
    val localAudioSongs: StateFlow<List<Song>>
    val localScanning: StateFlow<Boolean>

    suspend fun beginNetEaseQr(): NetEaseQrSession
    suspend fun pollNetEaseQr(session: NetEaseQrSession): NetEaseQrSession
    suspend fun sendNetEaseSmsCode(phone: String, ctcode: Int = 86)
    suspend fun loginNetEaseWithSms(phone: String, captcha: String, ctcode: Int = 86): UserProfile
    suspend fun loginNetEaseWithCookie(cookie: String): UserProfile
    suspend fun refreshNetEase(): UserProfile
    suspend fun signOutNetEase()
    suspend fun loginKuGouWithCookie(cookie: String): UserProfile
    suspend fun signOutKuGou()
    suspend fun loginKuWoWithCookie(cookie: String): UserProfile
    suspend fun signOutKuWo()
    suspend fun loginXimalayaWithCookie(cookie: String): UserProfile
    suspend fun signOutXimalaya()
    suspend fun loginSubsonic(serverUrl: String, username: String, password: String): UserProfile
    suspend fun signOutSubsonic()

    suspend fun scanLocalAudio(): List<Song>
    suspend fun enrichLocalAudio(): Int
    suspend fun subsonicRandomSongs(size: Int = 50): List<Song>
    suspend fun subsonicRecentAlbums(size: Int = 24): List<Album>
    suspend fun subsonicAlbumSongs(albumId: String): List<Song>
    suspend fun subsonicPlaylists(): List<Playlist>
    suspend fun subsonicPlaylistSongs(playlistId: String): List<Song>
    suspend fun searchSubsonic(query: String): List<Song>

    suspend fun importPlaylistFromShareText(input: String): Playlist
    suspend fun createLocalPlaylist(title: String): Playlist
    suspend fun deleteLocalPlaylist(id: String)

    suspend fun subscribePodcast(urlOrText: String): PodcastFeed
    suspend fun refreshPodcast(feedId: String): PodcastFeed
    suspend fun unsubscribePodcast(feedId: String)
    suspend fun importOpml(opmlXml: String): Int
    fun exportOpml(): String
    suspend fun searchPodcastDirectory(query: String): List<PodcastDirectoryItem>
    suspend fun searchXimalayaAudiobooks(query: String): List<PodcastDirectoryItem>
    suspend fun hotXimalayaAudiobooks(): List<PodcastDirectoryItem>
    suspend fun ximalayaUserSubscriptions(): List<PodcastDirectoryItem>
    suspend fun subscribeXimalayaAlbum(albumId: String): PodcastFeed
    suspend fun fetchXimalayaAlbumPage(albumId: String, page: Int = 1, pageSize: Int = 50, isAsc: Boolean = true): AudiobookChapterPage
    suspend fun toggleXimalayaBookshelf(feed: PodcastFeed): Boolean
    fun isInBookshelf(feedId: String): Boolean
    suspend fun fetchXimalayaTranscript(trackId: String): List<TranscriptSegment>
    suspend fun recordAudiobookProgress(
        feedId: String,
        bookTitle: String,
        coverUrl: String?,
        trackMid: String,
        trackTitle: String,
        episodeIndex: Int,
        positionMs: Long,
        durationMs: Long,
    )
    suspend fun setAudiobookSkip(feedId: String, introSec: Int, outroSec: Int)
}

interface LibraryRepository {
    val recentPlays: Flow<List<RecentPlay>>
    val likedMids: StateFlow<Set<String>>
    suspend fun likedSongs(page: Int = 1, pageSize: Int = 30): Page<Song>
    suspend fun setLiked(song: Song, liked: Boolean)
    suspend fun ownPlaylists(page: Int = 1, pageSize: Int = 30): Page<Playlist>
    suspend fun collectedPlaylists(page: Int = 1, pageSize: Int = 30): Page<Playlist>
    suspend fun collectedAlbums(page: Int = 1, pageSize: Int = 30): Page<Album>
    suspend fun followedArtists(page: Int = 1, pageSize: Int = 30): Page<Artist>
    suspend fun createPlaylist(title: String): Playlist
    suspend fun deletePlaylist(id: String)
    suspend fun addToPlaylist(id: String, songs: List<Song>)
    suspend fun removeFromPlaylist(id: String, songs: List<Song>)
    suspend fun setPlaylistCollected(id: String, collected: Boolean)
}

interface SongDetailRepository {
    suspend fun lyrics(song: Song): LyricData
    suspend fun comments(song: Song, page: Int = 1, pageSize: Int = 30): Page<Comment>
    fun lyricOffsetMs(songMid: String): Flow<Long>
    suspend fun setLyricOffsetMs(songMid: String, offsetMs: Long)
}

interface DownloadRepository {
    val tasks: Flow<List<DownloadTask>>
    suspend fun enqueue(song: Song, quality: AudioQuality): String
    suspend fun remove(taskId: String)
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    val useMockData: StateFlow<Boolean>
    suspend fun setMockDataMode(mode: MockDataMode)
    suspend fun setPreferredQuality(quality: AudioQuality)
    suspend fun setRememberPlayback(enabled: Boolean)
}
