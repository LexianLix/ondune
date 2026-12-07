package app.ondune.music.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ondune.music.core.data.AuthRepository
import app.ondune.music.core.data.BrowseRepository
import app.ondune.music.core.data.DownloadRepository
import app.ondune.music.core.data.HomeRepository
import app.ondune.music.core.data.LibraryRepository
import app.ondune.music.core.data.MultiPlatformRepository
import app.ondune.music.core.data.SearchRepository
import app.ondune.music.core.data.SettingsRepository
import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.ArtistDetails
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.AudiobookProgress
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.Chart
import app.ondune.music.core.model.DownloadTask
import app.ondune.music.core.model.HomeFeed
import app.ondune.music.core.model.LoginProvider
import app.ondune.music.core.model.NetEaseQrSession
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.PlaylistCategory
import app.ondune.music.core.model.PodcastDirectoryItem
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.QrLoginSession
import app.ondune.music.core.model.QrLoginStatus
import app.ondune.music.core.model.RecentPlay
import app.ondune.music.core.model.SearchResult
import app.ondune.music.core.model.SearchSuggestion
import app.ondune.music.core.model.SearchType
import app.ondune.music.core.model.Song
import app.ondune.music.ui.theme.toFriendlyMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------------- Home ----------------

data class HomeUiState(
    val activeChannel: Int = 0, // 0 = 音乐, 1 = 播客, 2 = 听书 (persists across navigation!)
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val feed: HomeFeed = HomeFeed(),
    val discoveryPlaylists: List<Playlist> = emptyList(),
    val discoveryNextPage: Int? = 1,
    val loadingMoreDiscovery: Boolean = false,
    val error: String? = null,
    val podcastSearchResults: List<PodcastDirectoryItem> = emptyList(),
    val podcastSearching: Boolean = false,
    val podcastBusy: Boolean = false,
    val ximalayaHot: List<PodcastDirectoryItem> = emptyList(),
    val ximalayaMySubs: List<PodcastDirectoryItem> = emptyList(),
    val ximalayaGenre: String = "全部",
    val ximalayaGenreItems: List<PodcastDirectoryItem> = emptyList(),
    val ximalayaSearchResults: List<PodcastDirectoryItem> = emptyList(),
    val ximalayaLoading: Boolean = false,
    val ximalayaError: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val browseRepository: BrowseRepository,
    private val multiPlatformRepository: MultiPlatformRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val podcastFeeds: StateFlow<List<PodcastFeed>> = multiPlatformRepository.podcastFeeds
    val audiobookProgress: StateFlow<Map<String, AudiobookProgress>> = multiPlatformRepository.audiobookProgress

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var discoveryCategoryId: String = "10000000"

    fun selectChannel(channel: Int) {
        val safe = channel.coerceIn(0, 2)
        if (_uiState.value.activeChannel != safe) {
            _uiState.value = _uiState.value.copy(activeChannel = safe)
        }
    }

    fun selectXimalayaGenre(genre: String) {
        if (_uiState.value.ximalayaGenre == genre && (genre == "全部" || _uiState.value.ximalayaGenreItems.isNotEmpty())) return
        _uiState.value = _uiState.value.copy(ximalayaGenre = genre, ximalayaError = null)
        if (genre == "全部") {
            _uiState.value = _uiState.value.copy(ximalayaGenreItems = emptyList())
            loadXimalayaHotIfNeeded(force = false)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(ximalayaLoading = true)
            runCatching { multiPlatformRepository.searchXimalayaAudiobooks("$genre 有声小说") }
                .onSuccess { items ->
                    _uiState.value = _uiState.value.copy(
                        ximalayaLoading = false,
                        ximalayaGenreItems = items,
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        ximalayaLoading = false,
                        ximalayaError = err.toFriendlyMessage(),
                    )
                }
        }
    }

    fun toggleBookshelfItem(item: PodcastDirectoryItem, onDone: (String) -> Unit) {
        val feedId = if (item.id.startsWith("xm_")) item.id else "xm_${item.feedUrl}"
        viewModelScope.launch {
            if (multiPlatformRepository.isInBookshelf(feedId)) {
                runCatching { multiPlatformRepository.unsubscribePodcast(feedId) }
                onDone("已将「${item.title}」移出书架")
            } else {
                _uiState.value = _uiState.value.copy(podcastBusy = true)
                runCatching { multiPlatformRepository.subscribeXimalayaAlbum(item.feedUrl) }
                    .onSuccess { feed ->
                        _uiState.value = _uiState.value.copy(podcastBusy = false)
                        onDone("已加入书架「${feed.title}」")
                    }
                    .onFailure { err ->
                        _uiState.value = _uiState.value.copy(podcastBusy = false)
                        onDone(err.toFriendlyMessage())
                    }
            }
        }
    }

    init {
        viewModelScope.launch {
            combine(settingsRepository.useMockData, authRepository.state) { mock, auth ->
                mock to (auth is AuthState.SignedIn)
            }.distinctUntilChanged().collect {
                load(isRefresh = false)
            }
        }
        viewModelScope.launch {
            multiPlatformRepository.ximalayaState
                .map { it is AuthState.SignedIn }
                .distinctUntilChanged()
                .collect { signedIn ->
                    if (signedIn) {
                        loadXimalayaHotIfNeeded(force = true)
                    } else {
                        _uiState.value = _uiState.value.copy(ximalayaMySubs = emptyList())
                    }
                }
        }
    }

    fun load(isRefresh: Boolean = true) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                loading = !isRefresh && _uiState.value.feed.daily.isEmpty() && _uiState.value.feed.featured.isEmpty(),
                refreshing = isRefresh,
                error = null,
            )
            runCatching {
                coroutineScope {
                    val feedJob = async { homeRepository.home() }
                    val catsJob = async { runCatching { browseRepository.playlistCategories() }.getOrDefault(emptyList()) }
                    val feed = feedJob.await()
                    val cats = catsJob.await()
                    discoveryCategoryId = cats.firstOrNull { it.id == "10000000" }?.id
                        ?: cats.firstOrNull()?.id
                        ?: "10000000"
                    val firstDiscovery = runCatching {
                        browseRepository.playlists(discoveryCategoryId, page = 1, pageSize = 20)
                    }.getOrNull()
                    Triple(feed, firstDiscovery?.items.orEmpty(), firstDiscovery?.nextPage)
                }
            }.onSuccess { (feed, discovery, nextPage) ->
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    refreshing = false,
                    feed = feed,
                    discoveryPlaylists = discovery,
                    discoveryNextPage = nextPage,
                    loadingMoreDiscovery = false,
                    error = null,
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    refreshing = false,
                    error = err.toFriendlyMessage(),
                )
            }
        }
    }

    fun subscribePodcast(urlOrText: String, onDone: (String) -> Unit) {
        if (urlOrText.isBlank()) {
            onDone("请输入播客 RSS 链接或小宇宙链接")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(podcastBusy = true)
            runCatching { multiPlatformRepository.subscribePodcast(urlOrText) }
                .onSuccess { feed ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone("已订阅播客「${feed.title}」（${feed.episodes.size} 集）")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone(err.toFriendlyMessage())
                }
        }
    }

    fun refreshPodcast(feedId: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(podcastBusy = true)
            runCatching { multiPlatformRepository.refreshPodcast(feedId) }
                .onSuccess { feed ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone("已更新「${feed.title}」（${feed.episodes.size} 集）")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone(err.toFriendlyMessage())
                }
        }
    }

    fun unsubscribePodcast(feedId: String, title: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { multiPlatformRepository.unsubscribePodcast(feedId) }
            onDone("已取消订阅「$title」")
        }
    }

    fun importOpml(opmlXml: String, onDone: (String) -> Unit) {
        if (opmlXml.isBlank()) {
            onDone("请粘贴 OPML XML 内容")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(podcastBusy = true)
            runCatching { multiPlatformRepository.importOpml(opmlXml) }
                .onSuccess { count ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone("已成功从 OPML 导入 $count 档播客")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone(err.toFriendlyMessage())
                }
        }
    }

    fun exportOpml(): String = multiPlatformRepository.exportOpml()

    fun searchPodcasts(query: String, onError: (String) -> Unit = {}) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(podcastSearchResults = emptyList(), podcastSearching = false)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(podcastSearching = true)
            runCatching { multiPlatformRepository.searchPodcastDirectory(clean) }
                .onSuccess { items ->
                    _uiState.value = _uiState.value.copy(podcastSearching = false, podcastSearchResults = items)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(podcastSearching = false)
                    onError(err.toFriendlyMessage())
                }
        }
    }

    fun loadXimalayaHotIfNeeded(force: Boolean = false) {
        if (!force && _uiState.value.ximalayaHot.isNotEmpty()) return
        if (_uiState.value.ximalayaLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(ximalayaLoading = true, ximalayaError = null)
            runCatching {
                coroutineScope {
                    val hotDef = async { runCatching { multiPlatformRepository.hotXimalayaAudiobooks() }.getOrDefault(emptyList()) }
                    val subsDef = async { runCatching { multiPlatformRepository.ximalayaUserSubscriptions() }.getOrDefault(emptyList()) }
                    hotDef.await() to subsDef.await()
                }
            }.onSuccess { (hot, subs) ->
                _uiState.value = _uiState.value.copy(
                    ximalayaLoading = false,
                    ximalayaHot = hot,
                    ximalayaMySubs = subs,
                    ximalayaError = if (hot.isEmpty() && subs.isEmpty()) "暂时无法加载喜马拉雅推荐，请下拉或点下方重试" else null,
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    ximalayaLoading = false,
                    ximalayaError = err.toFriendlyMessage(),
                )
            }
        }
    }

    fun searchXimalaya(query: String, onError: (String) -> Unit = {}) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(ximalayaSearchResults = emptyList(), ximalayaLoading = false)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(ximalayaLoading = true)
            runCatching { multiPlatformRepository.searchXimalayaAudiobooks(clean) }
                .onSuccess { items ->
                    _uiState.value = _uiState.value.copy(ximalayaLoading = false, ximalayaSearchResults = items)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(ximalayaLoading = false)
                    onError(err.toFriendlyMessage())
                }
        }
    }

    fun subscribeXimalayaAlbum(albumId: String, onDone: (String, PodcastFeed?) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(podcastBusy = true)
            runCatching { multiPlatformRepository.subscribeXimalayaAlbum(albumId) }
                .onSuccess { feed ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone("已加入书架「${feed.title}」（${feed.episodes.size} 集）", feed)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(podcastBusy = false)
                    onDone(err.toFriendlyMessage(), null)
                }
        }
    }

    fun loadMoreDiscovery() {
        val current = _uiState.value
        val next = current.discoveryNextPage ?: return
        if (current.loading || current.loadingMoreDiscovery) return
        viewModelScope.launch {
            _uiState.value = current.copy(loadingMoreDiscovery = true)
            runCatching {
                browseRepository.playlists(discoveryCategoryId, page = next, pageSize = 20)
            }.onSuccess { page ->
                _uiState.value = _uiState.value.copy(
                    discoveryPlaylists = (_uiState.value.discoveryPlaylists + page.items).distinctBy { it.id },
                    discoveryNextPage = page.nextPage,
                    loadingMoreDiscovery = false,
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(loadingMoreDiscovery = false)
            }
        }
    }
}

// ---------------- Browse ----------------

data class BrowseUiState(
    val loading: Boolean = true,
    val charts: List<Chart> = emptyList(),
    val categories: List<PlaylistCategory> = emptyList(),
    val selectedCategoryId: String? = null,
    val categoryPlaylists: List<Playlist> = emptyList(),
    val categoryLoading: Boolean = false,
    val newSongs: List<Song> = emptyList(),
    val newAlbums: List<Album> = emptyList(),
    val popularArtists: List<Artist> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val browseRepository: BrowseRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.useMockData.collect { load() }
        }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            runCatching {
                coroutineScope {
                    val chartsDef = async { runCatching { browseRepository.charts() }.getOrDefault(emptyList()) }
                    val catsDef = async { runCatching { browseRepository.playlistCategories() }.getOrDefault(emptyList()) }
                    val songsDef = async { runCatching { browseRepository.newSongs(1, 15).items }.getOrDefault(emptyList()) }
                    val albumsDef = async { runCatching { browseRepository.newAlbums(1, 12).items }.getOrDefault(emptyList()) }
                    val artistsDef = async { runCatching { browseRepository.popularArtists(1, 12).items }.getOrDefault(emptyList()) }

                    val charts = chartsDef.await()
                    val cats = catsDef.await()
                    val firstCatId = cats.firstOrNull()?.id
                    val firstPlaylists = if (firstCatId != null) {
                        runCatching { browseRepository.playlists(firstCatId, 1, 12).items }.getOrDefault(emptyList())
                    } else emptyList()

                    BrowseUiState(
                        loading = false,
                        charts = charts,
                        categories = cats,
                        selectedCategoryId = firstCatId,
                        categoryPlaylists = firstPlaylists,
                        newSongs = songsDef.await(),
                        newAlbums = albumsDef.await(),
                        popularArtists = artistsDef.await(),
                    )
                }
            }.onSuccess { state ->
                _uiState.value = state
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(loading = false, error = err.toFriendlyMessage())
            }
        }
    }

    fun selectCategory(categoryId: String) {
        if (_uiState.value.selectedCategoryId == categoryId) return
        _uiState.value = _uiState.value.copy(selectedCategoryId = categoryId, categoryLoading = true)
        viewModelScope.launch {
            runCatching { browseRepository.playlists(categoryId, 1, 18).items }
                .onSuccess { list ->
                    _uiState.value = _uiState.value.copy(categoryPlaylists = list, categoryLoading = false)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(categoryLoading = false)
                }
        }
    }
}

// ---------------- Search ----------------

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val activeType: SearchType = SearchType.SONG,
    val activeSource: AudioSource? = null,
    val hotKeywords: List<SearchSuggestion> = emptyList(),
    val suggestions: List<SearchSuggestion> = emptyList(),
    val searching: Boolean = false,
    val loadingMore: Boolean = false,
    val result: SearchResult? = null,
    val error: String? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.useMockData.collect {
                loadHotKeywords()
                if (_uiState.value.submittedQuery.isNotBlank()) {
                    submitSearch(_uiState.value.submittedQuery, _uiState.value.activeType, _uiState.value.activeSource)
                }
            }
        }
    }

    private fun loadHotKeywords() {
        viewModelScope.launch {
            runCatching { searchRepository.hotKeywords() }
                .onSuccess { _uiState.value = _uiState.value.copy(hotKeywords = it) }
        }
    }

    fun onQueryChanged(text: String) {
        _uiState.value = _uiState.value.copy(query = text)
        suggestionJob?.cancel()
        if (text.isBlank()) {
            _uiState.value = _uiState.value.copy(
                suggestions = emptyList(),
                submittedQuery = "",
                result = null,
                error = null,
            )
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(220)
            runCatching { searchRepository.suggestions(text.trim()) }
                .onSuccess { list ->
                    _uiState.value = _uiState.value.copy(suggestions = list)
                }
        }
    }

    fun submitSearch(
        query: String = _uiState.value.query,
        type: SearchType = _uiState.value.activeType,
        source: AudioSource? = _uiState.value.activeSource,
    ) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        suggestionJob?.cancel()
        searchJob?.cancel()
        _uiState.value = _uiState.value.copy(
            query = clean,
            submittedQuery = clean,
            activeType = type,
            activeSource = source,
            suggestions = emptyList(),
            searching = true,
            error = null,
        )
        searchJob = viewModelScope.launch {
            runCatching { searchRepository.searchBySource(clean, type, source, page = 1, pageSize = 30) }
                .onSuccess { res ->
                    _uiState.value = _uiState.value.copy(searching = false, result = res)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(searching = false, error = err.toFriendlyMessage())
                }
        }
    }

    fun selectType(type: SearchType) {
        if (_uiState.value.activeType == type && _uiState.value.result != null) return
        _uiState.value = _uiState.value.copy(activeType = type)
        if (_uiState.value.submittedQuery.isNotBlank()) {
            submitSearch(_uiState.value.submittedQuery, type, _uiState.value.activeSource)
        }
    }

    fun selectSource(source: AudioSource?) {
        if (_uiState.value.activeSource == source && _uiState.value.result != null) return
        _uiState.value = _uiState.value.copy(activeSource = source)
        if (_uiState.value.submittedQuery.isNotBlank()) {
            submitSearch(_uiState.value.submittedQuery, _uiState.value.activeType, source)
        }
    }

    fun loadMore() {
        val state = _uiState.value
        val current = state.result ?: return
        val next = current.nextPage ?: return
        if (state.loadingMore || state.submittedQuery.isBlank()) return
        viewModelScope.launch {
            _uiState.value = state.copy(loadingMore = true)
            runCatching { searchRepository.searchBySource(state.submittedQuery, state.activeType, state.activeSource, page = next, pageSize = 30) }
                .onSuccess { page ->
                    val merged = current.copy(
                        page = page.page,
                        nextPage = page.nextPage,
                        songs = (current.songs + page.songs).distinctBy { it.mid },
                        albums = (current.albums + page.albums).distinctBy { it.mid },
                        artists = (current.artists + page.artists).distinctBy { it.mid },
                        playlists = (current.playlists + page.playlists).distinctBy { it.id },
                        lyricHits = current.lyricHits + page.lyricHits,
                    )
                    _uiState.value = _uiState.value.copy(loadingMore = false, result = merged)
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(loadingMore = false)
                }
        }
    }

    fun clearQuery() {
        suggestionJob?.cancel()
        searchJob?.cancel()
        _uiState.value = _uiState.value.copy(
            query = "",
            submittedQuery = "",
            suggestions = emptyList(),
            result = null,
            error = null,
        )
    }
}

// ---------------- Library ----------------

data class LibraryUiState(
    val loading: Boolean = true,
    val importing: Boolean = false,
    val likedCount: Int = 0,
    val ownPlaylists: List<Playlist> = emptyList(),
    val collectedPlaylists: List<Playlist> = emptyList(),
    val collectedAlbums: List<Album> = emptyList(),
    val followedArtists: List<Artist> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val multiPlatformRepository: MultiPlatformRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val recentPlays: StateFlow<List<RecentPlay>> = libraryRepository.recentPlays.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )
    val localAudioSongs: StateFlow<List<Song>> = multiPlatformRepository.localAudioSongs
    val localScanning: StateFlow<Boolean> = multiPlatformRepository.localScanning
    val subsonicState: StateFlow<AuthState> = multiPlatformRepository.subsonicState

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.useMockData,
                authRepository.state,
                multiPlatformRepository.netEaseState,
                multiPlatformRepository.subsonicState,
                multiPlatformRepository.localPlaylists,
            ) { mock, auth, neAuth, subAuth, locals ->
                listOf(mock, auth is AuthState.SignedIn, neAuth is AuthState.SignedIn, subAuth is AuthState.SignedIn, locals.size)
            }.distinctUntilChanged().collect {
                refresh()
            }
        }
    }

    fun scanLocalAudio(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val found = runCatching { multiPlatformRepository.scanLocalAudio() }.getOrDefault(emptyList())
            onDone(found.size)
        }
    }

    fun importPlaylistFromShare(shareText: String, onDone: (String) -> Unit) {
        val clean = shareText.trim()
        if (clean.isEmpty()) {
            onDone("请粘贴歌单分享链接或分享文案")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(importing = true)
            runCatching { multiPlatformRepository.importPlaylistFromShareText(clean) }
                .onSuccess { pl ->
                    _uiState.value = _uiState.value.copy(importing = false)
                    refresh()
                    onDone("已成功导入「${pl.title}」（${pl.trackCount} 首 · ${pl.source.label}）")
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(importing = false)
                    onDone(err.toFriendlyMessage())
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            runCatching {
                coroutineScope {
                    val liked = async { runCatching { libraryRepository.likedSongs(1, 30).items.size }.getOrDefault(0) }
                    val own = async { runCatching { libraryRepository.ownPlaylists(1, 50).items }.getOrDefault(emptyList()) }
                    val col = async { runCatching { libraryRepository.collectedPlaylists(1, 50).items }.getOrDefault(emptyList()) }
                    val alb = async { runCatching { libraryRepository.collectedAlbums(1, 30).items }.getOrDefault(emptyList()) }
                    val art = async { runCatching { libraryRepository.followedArtists(1, 30).items }.getOrDefault(emptyList()) }
                    LibraryUiState(
                        loading = false,
                        likedCount = liked.await(),
                        ownPlaylists = own.await(),
                        collectedPlaylists = col.await(),
                        collectedAlbums = alb.await(),
                        followedArtists = art.await(),
                    )
                }
            }.onSuccess { _uiState.value = it }
                .onFailure { _uiState.value = _uiState.value.copy(loading = false, error = it.toFriendlyMessage()) }
        }
    }

    fun createPlaylist(title: String, onDone: (String) -> Unit) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { libraryRepository.createPlaylist(clean) }
                .onSuccess {
                    refresh()
                    onDone("已新建歌单「${it.title}」")
                }
                .onFailure { onDone(it.toFriendlyMessage()) }
        }
    }

    fun deletePlaylist(playlist: Playlist, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { libraryRepository.deletePlaylist(playlist.id) }
                .onSuccess {
                    refresh()
                    onDone("已删除歌单「${playlist.title}」")
                }
                .onFailure { onDone(it.toFriendlyMessage()) }
        }
    }

    fun uncollectPlaylist(playlist: Playlist, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { libraryRepository.setPlaylistCollected(playlist.id, false) }
                .onSuccess {
                    refresh()
                    onDone("已取消收藏「${playlist.title}」")
                }
                .onFailure { onDone(it.toFriendlyMessage()) }
        }
    }
}

// ---------------- Collection Detail ----------------

enum class CollectionKind {
    PLAYLIST, ALBUM, CHART, LIKED, RECENT, DAILY, RADAR, NEW_SONGS, LOCAL_AUDIO, SUBSONIC_ALL, AUDIOBOOK, PODCAST
}

data class CollectionUiState(
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val title: String = "",
    val subtitle: String = "",
    val coverUrl: String? = null,
    val isOwned: Boolean = false,
    val isCollected: Boolean = false,
    val songs: List<Song> = emptyList(),
    val nextPage: Int? = null,
    val error: String? = null,
    val sourceLabel: String = "",
    val isLongForm: Boolean = false,
    val totalEpisodeCount: Int = 0,
    val currentChapterPage: Int = 1,
    val chapterPageSize: Int = 50,
    val isAsc: Boolean = true,
    val inBookshelf: Boolean = false,
    val bookFeed: PodcastFeed? = null,
    val resumeProgress: AudiobookProgress? = null,
)

@HiltViewModel
class CollectionViewModel @Inject constructor(
    private val browseRepository: BrowseRepository,
    private val libraryRepository: LibraryRepository,
    private val homeRepository: HomeRepository,
    private val multiPlatformRepository: MultiPlatformRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CollectionUiState())
    val uiState: StateFlow<CollectionUiState> = _uiState.asStateFlow()

    private var currentKind: CollectionKind = CollectionKind.PLAYLIST
    private var currentId: String = ""
    private var progressJob: Job? = null

    private fun inferSourceLabel(kind: CollectionKind, id: String, songs: List<Song>): String {
        if (kind == CollectionKind.AUDIOBOOK || id.startsWith("xm_")) return "喜马拉雅有声书"
        if (kind == CollectionKind.PODCAST || id.startsWith("pod_")) return "播客节目"
        if (kind == CollectionKind.LOCAL_AUDIO) return "本地无损音乐"
        if (kind == CollectionKind.SUBSONIC_ALL || id.startsWith("sub_")) return "Navidrome 私有云"
        if (id.startsWith("ne_")) return "网易云音乐"
        if (id.startsWith("kg_")) return "酷狗音乐"
        if (id.startsWith("kw_")) return "酷我音乐"
        if (id.startsWith("local_")) return "本地自建歌单"
        val firstSource = songs.firstOrNull()?.source
        return when (firstSource) {
            AudioSource.NETEASE -> "网易云音乐"
            AudioSource.KUGOU -> "酷狗音乐"
            AudioSource.KUWO -> "酷我音乐"
            AudioSource.XIMALAYA -> "喜马拉雅有声书"
            AudioSource.PODCAST_RSS -> "播客节目"
            AudioSource.SUBSONIC -> "Navidrome 私有云"
            AudioSource.LOCAL -> "本地无损音乐"
            else -> "QQ 音乐"
        }
    }

    fun load(
        kind: CollectionKind,
        id: String,
        title: String,
        subtitle: String = "",
        coverUrl: String? = null,
        isOwned: Boolean = false,
        isCollected: Boolean = false,
    ) {
        val effectiveKind = when {
            kind == CollectionKind.AUDIOBOOK || id.startsWith("xm_") -> CollectionKind.AUDIOBOOK
            kind == CollectionKind.PODCAST || id.startsWith("pod_") -> CollectionKind.PODCAST
            else -> kind
        }
        currentKind = effectiveKind
        currentId = id
        val isLongForm = effectiveKind == CollectionKind.AUDIOBOOK || effectiveKind == CollectionKind.PODCAST

        progressJob?.cancel()
        if (isLongForm) {
            progressJob = viewModelScope.launch {
                multiPlatformRepository.audiobookProgress.collect { map ->
                    _uiState.value = _uiState.value.copy(
                        resumeProgress = map[id],
                        inBookshelf = multiPlatformRepository.isInBookshelf(id),
                    )
                }
            }
        }

        _uiState.value = CollectionUiState(
            loading = true,
            title = title,
            subtitle = subtitle,
            coverUrl = coverUrl,
            isOwned = isOwned,
            isCollected = isCollected,
            sourceLabel = inferSourceLabel(effectiveKind, id, emptyList()),
            isLongForm = isLongForm,
            inBookshelf = if (isLongForm) multiPlatformRepository.isInBookshelf(id) else false,
            resumeProgress = if (isLongForm) multiPlatformRepository.audiobookProgress.value[id] else null,
        )
        if (effectiveKind == CollectionKind.AUDIOBOOK) {
            loadAudiobookPage(page = 1, isAsc = true)
            return
        }
        viewModelScope.launch {
            runCatching {
                when (effectiveKind) {
                    CollectionKind.PLAYLIST, CollectionKind.PODCAST -> browseRepository.playlistSongs(id, 1, 50)
                    CollectionKind.ALBUM -> browseRepository.albumSongs(id, 1, 50)
                    CollectionKind.CHART -> browseRepository.chartSongs(id, 1, 50)
                    CollectionKind.LIKED -> libraryRepository.likedSongs(1, 50)
                    CollectionKind.NEW_SONGS -> browseRepository.newSongs(1, 50)
                    CollectionKind.DAILY -> app.ondune.music.core.model.Page(homeRepository.home().daily)
                    CollectionKind.RADAR -> app.ondune.music.core.model.Page(homeRepository.home().radar)
                    CollectionKind.RECENT -> app.ondune.music.core.model.Page(emptyList())
                    CollectionKind.LOCAL_AUDIO -> app.ondune.music.core.model.Page(
                        multiPlatformRepository.localAudioSongs.value.ifEmpty { multiPlatformRepository.scanLocalAudio() }
                    )
                    CollectionKind.SUBSONIC_ALL -> app.ondune.music.core.model.Page(
                        multiPlatformRepository.subsonicRandomSongs(80)
                    )
                    CollectionKind.AUDIOBOOK -> app.ondune.music.core.model.Page(emptyList())
                }
            }.onSuccess { page ->
                if (effectiveKind == CollectionKind.RECENT) {
                    libraryRepository.recentPlays.collect { recents ->
                        val songs = recents.map { it.song }
                        _uiState.value = _uiState.value.copy(
                            loading = false,
                            songs = songs,
                            sourceLabel = "最近播放",
                            coverUrl = _uiState.value.coverUrl ?: songs.firstOrNull()?.coverUrl,
                        )
                    }
                } else {
                    val podFeed = if (effectiveKind == CollectionKind.PODCAST) {
                        multiPlatformRepository.podcastFeeds.value.firstOrNull { it.id == id }
                    } else null
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        songs = page.items,
                        nextPage = page.nextPage,
                        totalEpisodeCount = podFeed?.episodes?.size ?: page.items.size,
                        bookFeed = podFeed,
                        subtitle = _uiState.value.subtitle.ifBlank { podFeed?.description.orEmpty() },
                        sourceLabel = inferSourceLabel(effectiveKind, id, page.items),
                        coverUrl = _uiState.value.coverUrl ?: podFeed?.coverUrl ?: page.items.firstOrNull()?.coverUrl,
                    )
                }
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(loading = false, error = err.toFriendlyMessage())
            }
        }
    }

    fun loadAudiobookPage(page: Int, isAsc: Boolean = _uiState.value.isAsc) {
        if (currentKind != CollectionKind.AUDIOBOOK) return
        val safePage = page.coerceAtLeast(1)
        val pageSize = _uiState.value.chapterPageSize
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                loading = true,
                error = null,
                currentChapterPage = safePage,
                isAsc = isAsc,
            )
            runCatching {
                multiPlatformRepository.fetchXimalayaAlbumPage(
                    albumId = currentId,
                    page = safePage,
                    pageSize = pageSize,
                    isAsc = isAsc,
                )
            }.onSuccess { result ->
                val feed = result.feed
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    title = _uiState.value.title.ifBlank { feed.title },
                    subtitle = _uiState.value.subtitle.ifBlank {
                        feed.description.ifBlank { feed.author }
                    },
                    coverUrl = _uiState.value.coverUrl ?: feed.coverUrl,
                    songs = result.episodes,
                    totalEpisodeCount = result.totalCount,
                    currentChapterPage = result.page,
                    nextPage = if (result.hasMore) result.page + 1 else null,
                    bookFeed = feed,
                    inBookshelf = multiPlatformRepository.isInBookshelf(currentId),
                    sourceLabel = "喜马拉雅有声书",
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = err.toFriendlyMessage(),
                )
            }
        }
    }

    fun toggleChapterOrder() {
        if (currentKind == CollectionKind.AUDIOBOOK) {
            loadAudiobookPage(page = 1, isAsc = !_uiState.value.isAsc)
        } else if (currentKind == CollectionKind.PODCAST) {
            val nextAsc = !_uiState.value.isAsc
            _uiState.value = _uiState.value.copy(
                isAsc = nextAsc,
                songs = _uiState.value.songs.reversed(),
            )
        }
    }

    fun toggleBookshelf(onMessage: (String) -> Unit) {
        val state = _uiState.value
        val feed = state.bookFeed ?: PodcastFeed(
            id = currentId,
            title = state.title.ifBlank { "有声书" },
            author = state.subtitle,
            coverUrl = state.coverUrl,
            rssUrl = if (currentId.startsWith("xm_")) "https://www.ximalaya.com/album/${currentId.removePrefix("xm_")}" else "",
            source = if (currentId.startsWith("xm_")) AudioSource.XIMALAYA else AudioSource.PODCAST_RSS,
            contentKind = if (currentKind == CollectionKind.AUDIOBOOK) app.ondune.music.core.model.ContentKind.AUDIOBOOK else app.ondune.music.core.model.ContentKind.PODCAST,
            episodes = state.songs,
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            val added = runCatching { multiPlatformRepository.toggleXimalayaBookshelf(feed) }.getOrNull()
            if (added != null) {
                _uiState.value = _uiState.value.copy(inBookshelf = added)
                onMessage(if (added) "已加入书架「${feed.title}」" else "已从书架移除「${feed.title}」")
            }
        }
    }

    fun updateBookSkip(introSec: Int, outroSec: Int, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            multiPlatformRepository.setAudiobookSkip(currentId, introSec, outroSec)
            onMessage(
                if (introSec == 0 && outroSec == 0) "已关闭片头片尾跳过"
                else "已设置跳过片头 ${introSec}s · 片尾 ${outroSec}s"
            )
        }
    }

    fun loadMore() {
        val state = _uiState.value
        val next = state.nextPage ?: return
        if (state.loadingMore) return
        viewModelScope.launch {
            _uiState.value = state.copy(loadingMore = true)
            runCatching {
                when (currentKind) {
                    CollectionKind.AUDIOBOOK -> {
                        val res = multiPlatformRepository.fetchXimalayaAlbumPage(currentId, next, state.chapterPageSize, state.isAsc)
                        app.ondune.music.core.model.Page(res.episodes, if (res.hasMore) next + 1 else null)
                    }
                    CollectionKind.PLAYLIST, CollectionKind.PODCAST -> browseRepository.playlistSongs(currentId, next, 50)
                    CollectionKind.ALBUM -> browseRepository.albumSongs(currentId, next, 50)
                    CollectionKind.CHART -> browseRepository.chartSongs(currentId, next, 50)
                    CollectionKind.LIKED -> libraryRepository.likedSongs(next, 50)
                    CollectionKind.NEW_SONGS -> browseRepository.newSongs(next, 50)
                    else -> app.ondune.music.core.model.Page(emptyList())
                }
            }.onSuccess { page ->
                _uiState.value = _uiState.value.copy(
                    loadingMore = false,
                    songs = (_uiState.value.songs + page.items).distinctBy { it.mid },
                    nextPage = page.nextPage,
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(loadingMore = false)
            }
        }
    }

    fun toggleCollected(onMessage: (String) -> Unit) {
        if (currentKind != CollectionKind.PLAYLIST || _uiState.value.isOwned) return
        val target = !_uiState.value.isCollected
        _uiState.value = _uiState.value.copy(isCollected = target)
        viewModelScope.launch {
            runCatching { libraryRepository.setPlaylistCollected(currentId, target) }
                .onSuccess { onMessage(if (target) "已收藏该歌单" else "已取消收藏") }
                .onFailure {
                    _uiState.value = _uiState.value.copy(isCollected = !target)
                    onMessage(it.toFriendlyMessage())
                }
        }
    }

    fun removeSongFromOwnedPlaylist(song: Song, onMessage: (String) -> Unit) {
        if (currentKind != CollectionKind.PLAYLIST || !_uiState.value.isOwned) return
        viewModelScope.launch {
            runCatching { libraryRepository.removeFromPlaylist(currentId, listOf(song)) }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        songs = _uiState.value.songs.filterNot { it.mid == song.mid }
                    )
                    onMessage("已从歌单移除「${song.title}」")
                }
                .onFailure { onMessage(it.toFriendlyMessage()) }
        }
    }
}

// ---------------- Artist Detail ----------------

data class ArtistUiState(
    val loading: Boolean = true,
    val details: ArtistDetails? = null,
    val error: String? = null,
)

@HiltViewModel
class ArtistViewModel @Inject constructor(
    private val browseRepository: BrowseRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArtistUiState())
    val uiState: StateFlow<ArtistUiState> = _uiState.asStateFlow()

    fun load(mid: String) {
        viewModelScope.launch {
            _uiState.value = ArtistUiState(loading = true)
            runCatching { browseRepository.artist(mid) }
                .onSuccess { _uiState.value = ArtistUiState(loading = false, details = it) }
                .onFailure { _uiState.value = ArtistUiState(loading = false, error = it.toFriendlyMessage()) }
        }
    }
}

// ---------------- Downloads ----------------

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
) : ViewModel() {
    val tasks: StateFlow<List<DownloadTask>> = downloadRepository.tasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun remove(taskId: String) {
        viewModelScope.launch {
            runCatching { downloadRepository.remove(taskId) }
        }
    }
}

// ---------------- Auth ----------------

data class DetectedClipboardCookie(
    val source: AudioSource,
    val label: String,
    val rawCookie: String,
)

data class AuthUiState(
    val qrSession: QrLoginSession? = null,
    val netEaseQrSession: NetEaseQrSession? = null,
    val busy: Boolean = false,
    val statusText: String? = null,
    val error: String? = null,
    val phoneCooldownSec: Int = 0,
    val netEasePhoneCooldownSec: Int = 0,
    val captchaSecurityUrl: String? = null,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val multiPlatformRepository: MultiPlatformRepository,
) : ViewModel() {

    val authState: StateFlow<AuthState> = authRepository.state
    val netEaseAuthState: StateFlow<AuthState> = multiPlatformRepository.netEaseState
    val kuGouAuthState: StateFlow<AuthState> = multiPlatformRepository.kuGouState
    val kuWoAuthState: StateFlow<AuthState> = multiPlatformRepository.kuWoState
    val ximalayaAuthState: StateFlow<AuthState> = multiPlatformRepository.ximalayaState
    val subsonicAuthState: StateFlow<AuthState> = multiPlatformRepository.subsonicState

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var netEasePollJob: Job? = null
    private var cooldownJob: Job? = null
    private var netEaseCooldownJob: Job? = null

    fun detectClipboardCredential(raw: String?): DetectedClipboardCookie? {
        val text = raw?.trim()?.takeIf { it.length >= 16 } ?: return null
        return when {
            (text.contains("qqmusic_key=") || text.contains("qm_keyst=")) &&
                (text.contains("uin=") || text.contains("qqmusic_uin=")) ->
                DetectedClipboardCookie(AudioSource.QQ_MUSIC, "QQ 音乐凭据", text)
            text.contains("MUSIC_U=") ->
                DetectedClipboardCookie(AudioSource.NETEASE, "网易云音乐凭据", text)
            text.contains("1&_token=") ->
                DetectedClipboardCookie(AudioSource.XIMALAYA, "喜马拉雅凭据", text)
            text.contains("KugooID=") || (text.contains("kg_mid=") && text.contains("t=")) ->
                DetectedClipboardCookie(AudioSource.KUGOU, "酷狗音乐凭据", text)
            text.contains("kw_token=") || (text.contains("userid=") && text.contains("websid=")) ->
                DetectedClipboardCookie(AudioSource.KUWO, "酷我音乐凭据", text)
            else -> null
        }
    }

    fun importDetectedCredential(detected: DetectedClipboardCookie, onSuccess: (String) -> Unit) {
        when (detected.source) {
            AudioSource.QQ_MUSIC -> importCookie(detected.rawCookie) { onSuccess("已一键绑定 QQ 音乐账号") }
            AudioSource.NETEASE -> loginNetEaseWithCookie(detected.rawCookie) { onSuccess("已一键绑定网易云音乐账号") }
            AudioSource.KUGOU -> loginKuGouWithCookie(detected.rawCookie) { onSuccess("已一键绑定酷狗音乐账号") }
            AudioSource.KUWO -> loginKuWoWithCookie(detected.rawCookie) { onSuccess("已一键绑定酷我音乐账号") }
            AudioSource.XIMALAYA -> loginXimalayaWithCookie(detected.rawCookie) { onSuccess("已一键绑定喜马拉雅账号") }
            else -> Unit
        }
    }

    fun startNetEaseQr(onSuccess: () -> Unit) {
        cancelNetEaseQr()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在获取网易云二维码…")
            runCatching { multiPlatformRepository.beginNetEaseQr() }
                .onSuccess { session ->
                    _uiState.value = _uiState.value.copy(
                        netEaseQrSession = session,
                        busy = false,
                        statusText = "请用网易云音乐 App 扫码（或保存二维码后打开网易云相册扫码）",
                        error = null,
                    )
                    beginNetEaseQrPolling(session, onSuccess)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, error = err.toFriendlyMessage(), statusText = null)
                }
        }
    }

    private fun beginNetEaseQrPolling(initial: NetEaseQrSession, onSuccess: () -> Unit) {
        netEasePollJob?.cancel()
        netEasePollJob = viewModelScope.launch {
            var current = initial
            var netErrors = 0
            while (isActive) {
                delay(2_200L)
                val poll = runCatching { multiPlatformRepository.pollNetEaseQr(current) }
                val updated = poll.getOrNull()
                if (updated == null) {
                    if (++netErrors <= 5) continue
                    _uiState.value = _uiState.value.copy(error = poll.exceptionOrNull()?.toFriendlyMessage())
                    break
                }
                netErrors = 0
                current = updated
                when (updated.status) {
                    QrLoginStatus.WAITING_FOR_SCAN -> {
                        _uiState.value = _uiState.value.copy(netEaseQrSession = updated, error = null)
                    }
                    QrLoginStatus.WAITING_FOR_CONFIRMATION -> {
                        val who = updated.scannedNickname?.let { "「$it」" }.orEmpty()
                        _uiState.value = _uiState.value.copy(
                            netEaseQrSession = updated,
                            statusText = "已扫码${who}，请在网易云音乐 App 点击确认授权",
                            error = null,
                        )
                    }
                    QrLoginStatus.COMPLETED -> {
                        _uiState.value = _uiState.value.copy(
                            netEaseQrSession = null,
                            statusText = "网易云音乐扫码登录成功",
                            error = null,
                        )
                        onSuccess()
                        break
                    }
                    QrLoginStatus.EXPIRED, QrLoginStatus.CANCELLED -> {
                        _uiState.value = _uiState.value.copy(
                            netEaseQrSession = updated,
                            statusText = "网易云二维码已过期，请重新获取",
                        )
                        break
                    }
                }
            }
        }
    }

    fun pollNetEaseQrNow(onSuccess: () -> Unit) {
        val current = _uiState.value.netEaseQrSession ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(statusText = "正在检查网易云扫码状态…", error = null)
            runCatching { multiPlatformRepository.pollNetEaseQr(current) }
                .onSuccess { updated ->
                    if (updated.status == QrLoginStatus.COMPLETED) {
                        netEasePollJob?.cancel()
                        _uiState.value = _uiState.value.copy(netEaseQrSession = null, statusText = "网易云音乐扫码登录成功")
                        onSuccess()
                    } else {
                        _uiState.value = _uiState.value.copy(
                            netEaseQrSession = updated,
                            statusText = statusMessage(updated.status),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(error = err.toFriendlyMessage())
                }
        }
    }

    fun cancelNetEaseQr() {
        netEasePollJob?.cancel()
        netEasePollJob = null
        _uiState.value = _uiState.value.copy(netEaseQrSession = null)
    }

    fun sendNetEaseSmsCode(phone: String, ctcode: Int = 86) {
        if (_uiState.value.netEasePhoneCooldownSec > 0 || _uiState.value.busy) return
        val clean = phone.trim()
        if (!clean.matches(Regex("[0-9]{5,20}"))) {
            _uiState.value = _uiState.value.copy(error = "请输入正确的手机号", statusText = null)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在发送网易云验证码…")
            runCatching { multiPlatformRepository.sendNetEaseSmsCode(clean, ctcode) }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(busy = false, statusText = "网易云短信验证码已发送，请查收", error = null)
                    netEaseCooldownJob?.cancel()
                    netEaseCooldownJob = viewModelScope.launch {
                        for (sec in 60 downTo 0) {
                            _uiState.value = _uiState.value.copy(netEasePhoneCooldownSec = sec)
                            if (sec > 0) delay(1_000L)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, statusText = null, error = err.toFriendlyMessage())
                }
        }
    }

    fun loginNetEaseWithSms(phone: String, captcha: String, ctcode: Int = 86, onSuccess: () -> Unit) {
        val cleanPhone = phone.trim()
        val cleanCode = captcha.trim()
        if (!cleanPhone.matches(Regex("[0-9]{5,20}"))) {
            _uiState.value = _uiState.value.copy(error = "请输入正确的手机号")
            return
        }
        if (!cleanCode.matches(Regex("[0-9]{4,8}"))) {
            _uiState.value = _uiState.value.copy(error = "请输入 4–8 位短信验证码")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在登录网易云音乐…")
            runCatching { multiPlatformRepository.loginNetEaseWithSms(cleanPhone, cleanCode, ctcode) }
                .onSuccess { p ->
                    netEaseCooldownJob?.cancel()
                    _uiState.value = AuthUiState(statusText = "已连接网易云账号「${p.name}」")
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, statusText = null, error = err.toFriendlyMessage())
                }
        }
    }

    fun loginSubsonic(serverUrl: String, username: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在连接 Navidrome / OpenSubsonic 服务器…")
            runCatching { multiPlatformRepository.loginSubsonic(serverUrl, username, password) }
                .onSuccess { p ->
                    _uiState.value = AuthUiState(statusText = "已连接私有云「${p.name}」")
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, statusText = null, error = err.toFriendlyMessage())
                }
        }
    }

    fun signOutSubsonic() {
        viewModelScope.launch {
            runCatching { multiPlatformRepository.signOutSubsonic() }
            _uiState.value = AuthUiState(statusText = "已断开私有云服务器")
        }
    }

    fun sendPhoneCode(phone: String, countryCode: Int = 86) {
        if (_uiState.value.phoneCooldownSec > 0 || _uiState.value.busy) return
        val clean = phone.trim()
        if (!clean.matches(Regex("[0-9]{5,20}"))) {
            _uiState.value = _uiState.value.copy(error = "请输入正确的手机号", statusText = null)
            return
        }
        cancelActiveQr()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, captchaSecurityUrl = null, statusText = "正在发送验证码…")
            runCatching { authRepository.sendPhoneCode(clean, countryCode) }
                .onSuccess { res ->
                    when (res.status) {
                        app.ondune.music.core.model.PhoneAuthCodeStatus.SENT -> {
                            _uiState.value = _uiState.value.copy(
                                busy = false,
                                statusText = "验证码已发送，请注意查收短信",
                                error = null,
                                captchaSecurityUrl = null,
                            )
                            startPhoneCooldown()
                        }
                        app.ondune.music.core.model.PhoneAuthCodeStatus.CAPTCHA_REQUIRED -> {
                            _uiState.value = _uiState.value.copy(
                                busy = false,
                                statusText = null,
                                error = "腾讯安全风控提示：请先点击下方按钮完成滑块/安全验证，完成后再重新获取验证码",
                                captchaSecurityUrl = res.securityUrl,
                            )
                        }
                        app.ondune.music.core.model.PhoneAuthCodeStatus.RATE_LIMITED -> {
                            _uiState.value = _uiState.value.copy(
                                busy = false,
                                statusText = null,
                                error = "验证码请求过于频繁，请稍后再试",
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, statusText = null, error = err.toFriendlyMessage())
                }
        }
    }

    private fun startPhoneCooldown() {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (sec in 60 downTo 0) {
                _uiState.value = _uiState.value.copy(phoneCooldownSec = sec)
                if (sec > 0) delay(1_000L)
            }
        }
    }

    fun loginWithPhone(phone: String, authCode: String, onSuccess: () -> Unit) {
        val cleanPhone = phone.trim()
        val cleanCode = authCode.trim()
        if (!cleanPhone.matches(Regex("[0-9]{5,20}"))) {
            _uiState.value = _uiState.value.copy(error = "请输入正确的手机号")
            return
        }
        if (!cleanCode.matches(Regex("[0-9]{4,8}"))) {
            _uiState.value = _uiState.value.copy(error = "请输入 4–8 位短信验证码")
            return
        }
        cancelActiveQr()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在验证短信登录…")
            runCatching { authRepository.loginWithPhone(cleanPhone, cleanCode) }
                .onSuccess {
                    cooldownJob?.cancel()
                    _uiState.value = AuthUiState(statusText = "手机号登录成功")
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, statusText = null, error = err.toFriendlyMessage())
                }
        }
    }

    fun startQrLogin(provider: LoginProvider) {
        cancelActiveQr()
        viewModelScope.launch {
            _uiState.value = AuthUiState(busy = true, statusText = "正在获取登录二维码…")
            runCatching { authRepository.beginQrLogin(provider) }
                .onSuccess { session ->
                    _uiState.value = AuthUiState(
                        qrSession = session,
                        busy = false,
                        statusText = statusMessage(session.status),
                    )
                    beginPolling(session)
                }
                .onFailure { err ->
                    _uiState.value = AuthUiState(busy = false, error = err.toFriendlyMessage())
                }
        }
    }

    private fun beginPolling(initial: QrLoginSession) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var current = initial
            var consecutiveNetworkErrors = 0
            while (isActive) {
                delay(current.pollIntervalMs.coerceAtLeast(1_500L))
                val pollResult = runCatching { authRepository.pollQrLogin(current.id) }
                val updated = pollResult.getOrNull()
                if (updated == null) {
                    val err = pollResult.exceptionOrNull()
                    val isTransientNetwork = (err as? app.ondune.music.core.model.OnduneException)?.kind ==
                        app.ondune.music.core.model.FailureKind.NETWORK
                    if (isTransientNetwork && consecutiveNetworkErrors < 5) {
                        consecutiveNetworkErrors++
                        _uiState.value = _uiState.value.copy(
                            statusText = "正在重新连接验证扫码状态（$consecutiveNetworkErrors/5）…",
                            error = null,
                        )
                        continue
                    }
                    _uiState.value = _uiState.value.copy(error = err?.toFriendlyMessage())
                    break
                }
                consecutiveNetworkErrors = 0
                current = updated
                _uiState.value = _uiState.value.copy(
                    qrSession = updated,
                    statusText = statusMessage(updated.status),
                    error = null,
                )
                if (updated.status == QrLoginStatus.COMPLETED ||
                    updated.status == QrLoginStatus.EXPIRED ||
                    updated.status == QrLoginStatus.CANCELLED
                ) {
                    if (updated.status == QrLoginStatus.COMPLETED) {
                        _uiState.value = _uiState.value.copy(qrSession = null, statusText = "登录成功")
                    }
                    break
                }
            }
        }
    }

    fun pollNow() {
        val current = _uiState.value.qrSession ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(statusText = "正在检查扫码状态…", error = null)
            runCatching { authRepository.pollQrLogin(current.id) }
                .onSuccess { updated ->
                    _uiState.value = _uiState.value.copy(
                        qrSession = if (updated.status == QrLoginStatus.COMPLETED) null else updated,
                        statusText = statusMessage(updated.status),
                        error = null,
                    )
                    if (updated.status == QrLoginStatus.COMPLETED) {
                        pollJob?.cancel()
                    }
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(error = err.toFriendlyMessage())
                }
        }
    }

    fun cancelActiveQr() {
        pollJob?.cancel()
        pollJob = null
        val id = _uiState.value.qrSession?.id
        _uiState.value = _uiState.value.copy(qrSession = null, statusText = null)
        if (id != null) {
            viewModelScope.launch { runCatching { authRepository.cancelQrLogin(id) } }
        }
    }

    fun importCookie(rawCookie: String, onSuccess: () -> Unit) {
        if (rawCookie.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "请先粘贴有效的 QQ 音乐 Cookie")
            return
        }
        cancelActiveQr()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在验证凭据…")
            runCatching { authRepository.importCookie(rawCookie.trim()) }
                .onSuccess {
                    _uiState.value = AuthUiState(statusText = "凭据导入成功")
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, error = err.toFriendlyMessage(), statusText = null)
                }
        }
    }

    fun refreshSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null)
            runCatching { authRepository.refresh() }
                .onSuccess { _uiState.value = AuthUiState(statusText = "账号凭据已刷新") }
                .onFailure { _uiState.value = AuthUiState(error = it.toFriendlyMessage()) }
        }
    }

    fun signOut() {
        cancelActiveQr()
        viewModelScope.launch {
            runCatching { authRepository.signOut() }
            _uiState.value = AuthUiState(statusText = "已退出 QQ 音乐登录")
        }
    }

    fun loginNetEaseWithCookie(rawCookie: String, onSuccess: () -> Unit) {
        val clean = rawCookie.trim()
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(error = "请先粘贴有效的网易云 Cookie 或 MUSIC_U")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在验证网易云凭据…")
            runCatching { multiPlatformRepository.loginNetEaseWithCookie(clean) }
                .onSuccess { profile ->
                    _uiState.value = AuthUiState(statusText = "已连接网易云账号「${profile.name}」")
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(busy = false, error = err.toFriendlyMessage(), statusText = null)
                }
        }
    }

    fun refreshNetEaseSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null)
            runCatching { multiPlatformRepository.refreshNetEase() }
                .onSuccess { _uiState.value = AuthUiState(statusText = "网易云凭据已刷新") }
                .onFailure { _uiState.value = AuthUiState(error = it.toFriendlyMessage()) }
        }
    }

    fun signOutNetEase() {
        viewModelScope.launch {
            runCatching { multiPlatformRepository.signOutNetEase() }
            _uiState.value = AuthUiState(statusText = "已退出网易云登录")
        }
    }

    fun loginKuGouWithCookie(rawCookie: String, onSuccess: () -> Unit) {
        val clean = rawCookie.trim()
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(error = "请先粘贴酷狗音乐 Cookie")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在验证酷狗凭据…")
            runCatching { multiPlatformRepository.loginKuGouWithCookie(clean) }
                .onSuccess { p ->
                    _uiState.value = AuthUiState(statusText = "已连接酷狗账号「${p.name}」")
                    onSuccess()
                }
                .onFailure { e -> _uiState.value = _uiState.value.copy(busy = false, error = e.toFriendlyMessage(), statusText = null) }
        }
    }

    fun signOutKuGou() {
        viewModelScope.launch {
            runCatching { multiPlatformRepository.signOutKuGou() }
            _uiState.value = AuthUiState(statusText = "已退出酷狗登录")
        }
    }

    fun loginKuWoWithCookie(rawCookie: String, onSuccess: () -> Unit) {
        val clean = rawCookie.trim()
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(error = "请先粘贴酷我音乐 Cookie")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在验证酷我凭据…")
            runCatching { multiPlatformRepository.loginKuWoWithCookie(clean) }
                .onSuccess { p ->
                    _uiState.value = AuthUiState(statusText = "已连接酷我账号「${p.name}」")
                    onSuccess()
                }
                .onFailure { e -> _uiState.value = _uiState.value.copy(busy = false, error = e.toFriendlyMessage(), statusText = null) }
        }
    }

    fun signOutKuWo() {
        viewModelScope.launch {
            runCatching { multiPlatformRepository.signOutKuWo() }
            _uiState.value = AuthUiState(statusText = "已退出酷我登录")
        }
    }

    fun loginXimalayaWithCookie(rawCookie: String, onSuccess: () -> Unit) {
        val clean = rawCookie.trim()
        if (clean.isEmpty()) {
            _uiState.value = _uiState.value.copy(error = "请先粘贴喜马拉雅 Cookie")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null, statusText = "正在验证喜马拉雅凭据…")
            runCatching { multiPlatformRepository.loginXimalayaWithCookie(clean) }
                .onSuccess { p ->
                    _uiState.value = AuthUiState(statusText = "已连接喜马拉雅账号「${p.name}」")
                    onSuccess()
                }
                .onFailure { e -> _uiState.value = _uiState.value.copy(busy = false, error = e.toFriendlyMessage(), statusText = null) }
        }
    }

    fun signOutXimalaya() {
        viewModelScope.launch {
            runCatching { multiPlatformRepository.signOutXimalaya() }
            _uiState.value = AuthUiState(statusText = "已退出喜马拉雅登录")
        }
    }

    private fun statusMessage(status: QrLoginStatus): String = when (status) {
        QrLoginStatus.WAITING_FOR_SCAN -> "请使用手机扫码登录"
        QrLoginStatus.WAITING_FOR_CONFIRMATION -> "已扫码，请在手机上点击确认"
        QrLoginStatus.COMPLETED -> "登录成功"
        QrLoginStatus.EXPIRED -> "二维码已过期，请重新获取"
        QrLoginStatus.CANCELLED -> "已取消扫码"
    }

    override fun onCleared() {
        cancelActiveQr()
        cancelNetEaseQr()
        super.onCleared()
    }
}
