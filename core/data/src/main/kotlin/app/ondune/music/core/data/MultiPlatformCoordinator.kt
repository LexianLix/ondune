package app.ondune.music.core.data

import app.ondune.music.core.model.Album
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.AudiobookChapterPage
import app.ondune.music.core.model.AudiobookProgress
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.LocalPlaylist
import app.ondune.music.core.model.NetEaseQrSession
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.TranscriptSegment
import app.ondune.music.core.model.UserProfile
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.PodcastRssApi
import app.ondune.music.core.network.ShareLinkParser
import app.ondune.music.core.network.SubsonicApi
import app.ondune.music.core.network.XimalayaApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class MultiPlatformCoordinator @Inject constructor(
    private val hub: MultiPlatformAccountHub,
    private val localStore: LocalPlaylistStore,
    private val localAudioScanner: LocalAudioScanner,
    private val localTrackEnricher: LocalTrackEnricher,
    private val podcastStore: PodcastSubscriptionStore,
    private val progressStore: AudiobookProgressStore,
    private val shareLinkParser: ShareLinkParser,
    private val netEaseApi: NetEaseApi,
    private val podcastRssApi: PodcastRssApi,
    private val ximalayaApi: XimalayaApi,
    private val subsonicApi: SubsonicApi,
    private val remoteCatalog: RemoteCatalog,
) : MultiPlatformRepository {

    override val netEaseState: StateFlow<AuthState> = hub.netEaseState
    override val kuGouState: StateFlow<AuthState> = hub.kuGouState
    override val kuWoState: StateFlow<AuthState> = hub.kuWoState
    override val ximalayaState: StateFlow<AuthState> = hub.ximalayaState
    override val subsonicState: StateFlow<AuthState> = hub.subsonicState
    override val localPlaylists: StateFlow<List<LocalPlaylist>> = localStore.playlists
    override val podcastFeeds: StateFlow<List<PodcastFeed>> = podcastStore.feeds
    override val audiobookProgress: StateFlow<Map<String, AudiobookProgress>> = progressStore.progress
    override val localAudioSongs: StateFlow<List<Song>> = localAudioScanner.songs
    override val localScanning: StateFlow<Boolean> = localAudioScanner.scanning

    override suspend fun beginNetEaseQr(): NetEaseQrSession = hub.beginNetEaseQr()
    override suspend fun pollNetEaseQr(session: NetEaseQrSession): NetEaseQrSession = hub.pollNetEaseQr(session)
    override suspend fun sendNetEaseSmsCode(phone: String, ctcode: Int) = hub.sendNetEaseSmsCode(phone, ctcode)
    override suspend fun loginNetEaseWithSms(phone: String, captcha: String, ctcode: Int): UserProfile =
        hub.loginNetEaseWithSms(phone, captcha, ctcode)
    override suspend fun loginNetEaseWithCookie(cookie: String): UserProfile = hub.loginNetEaseWithCookie(cookie)
    override suspend fun refreshNetEase(): UserProfile = hub.refreshNetEase()
    override suspend fun signOutNetEase() = hub.signOutNetEase()

    override suspend fun loginKuGouWithCookie(cookie: String): UserProfile = hub.loginKuGouWithCookie(cookie)
    override suspend fun signOutKuGou() = hub.signOutKuGou()

    override suspend fun loginKuWoWithCookie(cookie: String): UserProfile = hub.loginKuWoWithCookie(cookie)
    override suspend fun signOutKuWo() = hub.signOutKuWo()

    override suspend fun loginXimalayaWithCookie(cookie: String): UserProfile = hub.loginXimalayaWithCookie(cookie)
    override suspend fun signOutXimalaya() = hub.signOutXimalaya()

    override suspend fun loginSubsonic(serverUrl: String, username: String, password: String): UserProfile =
        hub.loginSubsonic(serverUrl, username, password)
    override suspend fun signOutSubsonic() = hub.signOutSubsonic()

    override suspend fun scanLocalAudio(): List<Song> {
        val raw = localAudioScanner.scan()
        val enriched = localTrackEnricher.applyCachedEnrichment(raw)
        if (enriched != raw) localAudioScanner.replaceSongs(enriched)
        return enriched
    }

    override suspend fun enrichLocalAudio(): Int {
        val current = localAudioScanner.songs.value.ifEmpty { localAudioScanner.scan() }
        if (current.isEmpty()) return 0
        val (count, enriched) = localTrackEnricher.enrichTracks(current)
        localAudioScanner.replaceSongs(enriched)
        return count
    }

    override suspend fun subsonicRandomSongs(size: Int): List<Song> {
        val session = hub.currentSubsonicSession() ?: return emptyList()
        return subsonicApi.randomSongs(session, size)
    }

    override suspend fun subsonicRecentAlbums(size: Int): List<Album> {
        val session = hub.currentSubsonicSession() ?: return emptyList()
        return subsonicApi.recentAlbums(session, size)
    }

    override suspend fun subsonicAlbumSongs(albumId: String): List<Song> {
        val session = hub.currentSubsonicSession()
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请先连接 Navidrome / Subsonic 服务器")
        return subsonicApi.albumSongs(session, albumId)
    }

    override suspend fun subsonicPlaylists(): List<Playlist> {
        val session = hub.currentSubsonicSession() ?: return emptyList()
        return subsonicApi.playlists(session)
    }

    override suspend fun subsonicPlaylistSongs(playlistId: String): List<Song> {
        val session = hub.currentSubsonicSession()
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "请先连接 Navidrome / Subsonic 服务器")
        return subsonicApi.playlistSongs(session, playlistId)
    }

    override suspend fun searchSubsonic(query: String): List<Song> {
        val session = hub.currentSubsonicSession() ?: return emptyList()
        return subsonicApi.search(session, query)
    }

    override suspend fun importPlaylistFromShareText(input: String): Playlist {
        val target = shareLinkParser.resolveShareTarget(input)
        val (playlist, songs) = when (target.source) {
            AudioSource.QQ_MUSIC -> remoteCatalog.playlistInfoWithSongs(target.remoteId)
            AudioSource.NETEASE -> {
                val id = target.remoteId.toLongOrNull()
                    ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "网易云歌单 ID 无效")
                netEaseApi.playlistDetail(id, hub.currentNetEaseCookie())
            }
            AudioSource.KUGOU -> shareLinkParser.fetchKuGouPlaylist(target.remoteId)
            AudioSource.KUWO -> shareLinkParser.fetchKuWoPlaylist(target.remoteId)
            else -> throw OnduneException(FailureKind.UNAVAILABLE, "暂不支持导入该平台歌单")
        }
        if (songs.isEmpty()) {
            throw OnduneException(FailureKind.UNAVAILABLE, "该歌单暂无可导入曲目（可能为私密歌单）")
        }
        val saved = localStore.saveImported(
            title = playlist.title,
            source = target.source,
            coverUrl = playlist.coverUrl,
            description = playlist.description.ifBlank { "从 ${target.source.label} 导入 · 共 ${songs.size} 首" },
            songs = songs,
        )
        return saved.toPlaylist()
    }

    override suspend fun createLocalPlaylist(title: String): Playlist =
        localStore.createLocal(title).toPlaylist()

    override suspend fun deleteLocalPlaylist(id: String) {
        localStore.delete(id)
    }

    override suspend fun subscribePodcast(urlOrText: String): PodcastFeed {
        val feed = podcastRssApi.subscribeFromUrlOrText(urlOrText)
        return podcastStore.upsert(feed)
    }

    override suspend fun refreshPodcast(feedId: String): PodcastFeed {
        val existing = podcastStore.findById(feedId)
            ?: throw OnduneException(FailureKind.UNAVAILABLE, "未找到该播客订阅")
        val updated = when (existing.source) {
            AudioSource.XIMALAYA -> {
                val albumId = existing.id.removePrefix(XimalayaApi.PREFIX)
                ximalayaApi.albumTracks(albumId, 1, 50, hub.currentXimalayaCookie()).first
            }
            else -> podcastRssApi.subscribeFromUrlOrText(existing.rssUrl)
        }
        return podcastStore.upsert(updated)
    }

    override suspend fun unsubscribePodcast(feedId: String) {
        podcastStore.remove(feedId)
    }

    override suspend fun importOpml(opmlXml: String): Int {
        val urls = PodcastRssApi.parseOpml(opmlXml)
        if (urls.isEmpty()) {
            throw OnduneException(FailureKind.INVALID_RESPONSE, "未在 OPML 内容中识别到有效的 xmlUrl 订阅源")
        }
        var count = 0
        coroutineScope {
            urls.take(30).chunked(4).forEach { batch ->
                val results = batch.map { url ->
                    async { runCatching { podcastRssApi.fetchRssFeed(url) }.getOrNull() }
                }.awaitAll()
                results.filterNotNull().forEach { feed ->
                    podcastStore.upsert(feed)
                    count++
                }
            }
        }
        if (count == 0) {
            throw OnduneException(FailureKind.NETWORK, "OPML 内的订阅源均无法访问，请检查网络连接")
        }
        return count
    }

    override fun exportOpml(): String = PodcastRssApi.exportOpml(podcastStore.feeds.value)

    override suspend fun searchPodcastDirectory(query: String): List<PodcastDirectoryItem> =
        podcastRssApi.searchDirectory(query)

    override suspend fun searchXimalayaAudiobooks(query: String): List<PodcastDirectoryItem> =
        ximalayaApi.searchAlbums(query, 1, 20, hub.currentXimalayaCookie())

    override suspend fun hotXimalayaAudiobooks(): List<PodcastDirectoryItem> =
        ximalayaApi.hotAudiobooks(hub.currentXimalayaCookie())

    override suspend fun ximalayaUserSubscriptions(): List<PodcastDirectoryItem> =
        ximalayaApi.userSubscriptions(hub.currentXimalayaCookie())

    override suspend fun subscribeXimalayaAlbum(albumId: String): PodcastFeed {
        val page = ximalayaApi.albumTracksPage(albumId, 1, 50, isAsc = true, cookie = hub.currentXimalayaCookie())
        return podcastStore.upsert(page.feed)
    }

    override suspend fun fetchXimalayaAlbumPage(
        albumId: String,
        page: Int,
        pageSize: Int,
        isAsc: Boolean,
    ): AudiobookChapterPage = ximalayaApi.albumTracksPage(
        albumId = albumId,
        page = page,
        pageSize = pageSize,
        isAsc = isAsc,
        cookie = hub.currentXimalayaCookie(),
    )

    override suspend fun toggleXimalayaBookshelf(feed: PodcastFeed): Boolean {
        val exists = podcastStore.findById(feed.id) != null
        return if (exists) {
            podcastStore.remove(feed.id)
            false
        } else {
            podcastStore.upsert(feed)
            true
        }
    }

    override fun isInBookshelf(feedId: String): Boolean = podcastStore.findById(feedId) != null

    override suspend fun fetchXimalayaTranscript(trackId: String): List<TranscriptSegment> =
        ximalayaApi.fetchTrackTranscript(trackId, hub.currentXimalayaCookie())

    override suspend fun recordAudiobookProgress(
        feedId: String,
        bookTitle: String,
        coverUrl: String?,
        trackMid: String,
        trackTitle: String,
        episodeIndex: Int,
        positionMs: Long,
        durationMs: Long,
    ) {
        progressStore.recordPlayback(
            feedId = feedId,
            bookTitle = bookTitle,
            coverUrl = coverUrl,
            trackMid = trackMid,
            trackTitle = trackTitle,
            episodeIndex = episodeIndex,
            positionMs = positionMs,
            durationMs = durationMs,
        )
    }

    override suspend fun setAudiobookSkip(feedId: String, introSec: Int, outroSec: Int) {
        progressStore.setSkip(feedId, introSec, outroSec)
    }
}
