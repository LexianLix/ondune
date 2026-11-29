package app.ondune.music.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ondune.music.core.data.AuthRepository
import app.ondune.music.core.data.DownloadRepository
import app.ondune.music.core.data.LibraryRepository
import app.ondune.music.core.data.SettingsRepository
import app.ondune.music.core.data.SongDetailRepository
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.Comment
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.MockDataMode
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.UserSettings
import app.ondune.music.core.player.EqualizerPreset
import app.ondune.music.core.player.PlayerController
import app.ondune.music.ui.theme.AppIconStyle
import app.ondune.music.ui.theme.AppThemeMode
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.PlayerStyle
import app.ondune.music.ui.theme.UiPreferencesState
import app.ondune.music.ui.theme.UiPreferencesStore
import app.ondune.music.ui.theme.shortLabel
import app.ondune.music.ui.theme.toFriendlyMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LyricsUiState(
    val songMid: String? = null,
    val loading: Boolean = false,
    val data: LyricData? = null,
    val error: String? = null,
)

data class CommentsUiState(
    val songMid: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val items: List<Comment> = emptyList(),
    val nextPage: Int? = null,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnduneAppViewModel @Inject constructor(
    private val player: PlayerController,
    private val authRepository: AuthRepository,
    private val libraryRepository: LibraryRepository,
    private val songDetailRepository: SongDetailRepository,
    private val downloadRepository: DownloadRepository,
    private val settingsRepository: SettingsRepository,
    private val uiPreferencesStore: UiPreferencesStore,
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = player.state
    val positionMs: StateFlow<Long> = player.positionMs
    val authState: StateFlow<AuthState> = authRepository.state
    val useMockData: StateFlow<Boolean> = settingsRepository.useMockData
    val uiPrefs: StateFlow<UiPreferencesState> = uiPreferencesStore.state
    val userSettings: StateFlow<UserSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings(),
    )

    val lyricOffsetMs: StateFlow<Long> = playbackState
        .map { it.song?.mid }
        .distinctUntilChanged()
        .flatMapLatest { mid ->
            if (mid == null) flowOf(0L) else songDetailRepository.lyricOffsetMs(mid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _commentsState = MutableStateFlow(CommentsUiState())
    val commentsState: StateFlow<CommentsUiState> = _commentsState.asStateFlow()

    private val _equalizerPresets = MutableStateFlow<List<EqualizerPreset>>(emptyList())
    val equalizerPresets: StateFlow<List<EqualizerPreset>> = _equalizerPresets.asStateFlow()

    private val _ownedPlaylists = MutableStateFlow<List<Playlist>>(emptyList())
    val ownedPlaylists: StateFlow<List<Playlist>> = _ownedPlaylists.asStateFlow()

    private val _likedOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val likedOverrides: StateFlow<Map<String, Boolean>> = _likedOverrides.asStateFlow()

    private val _libraryVersion = MutableStateFlow(0L)
    val libraryVersion: StateFlow<Long> = _libraryVersion.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            playbackState
                .map { it.song }
                .distinctUntilChanged { a, b -> a?.mid == b?.mid }
                .collect { song ->
                    if (song == null) {
                        _lyricsState.value = LyricsUiState()
                    } else {
                        loadLyrics(song)
                    }
                }
        }
        viewModelScope.launch {
            useMockData.collect {
                _likedOverrides.value = emptyMap()
                refreshOwnedPlaylists()
            }
        }
        viewModelScope.launch {
            runCatching { player.equalizerPresets() }.onSuccess {
                _equalizerPresets.value = it
            }
        }
    }

    fun isSongLiked(song: Song): Boolean = _likedOverrides.value[song.mid] ?: song.isLiked

    private fun loadLyrics(song: Song) {
        viewModelScope.launch {
            _lyricsState.value = LyricsUiState(songMid = song.mid, loading = true)
            runCatching { songDetailRepository.lyrics(song) }
                .onSuccess { data ->
                    _lyricsState.value = LyricsUiState(songMid = song.mid, loading = false, data = data)
                }
                .onFailure { err ->
                    _lyricsState.value = LyricsUiState(
                        songMid = song.mid,
                        loading = false,
                        error = err.toFriendlyMessage(),
                    )
                }
        }
    }

    fun reloadCurrentLyrics() {
        playbackState.value.song?.let { loadLyrics(it) }
    }

    fun adjustLyricOffset(deltaMs: Long) {
        val mid = playbackState.value.song?.mid ?: return
        val next = (lyricOffsetMs.value + deltaMs).coerceIn(-5_000L, 5_000L)
        viewModelScope.launch {
            runCatching { songDetailRepository.setLyricOffsetMs(mid, next) }
        }
    }

    fun resetLyricOffset() {
        val mid = playbackState.value.song?.mid ?: return
        viewModelScope.launch {
            runCatching { songDetailRepository.setLyricOffsetMs(mid, 0L) }
        }
    }

    fun loadComments(song: Song) {
        viewModelScope.launch {
            _commentsState.value = CommentsUiState(songMid = song.mid, loading = true)
            runCatching { songDetailRepository.comments(song, page = 1, pageSize = 20) }
                .onSuccess { page ->
                    _commentsState.value = CommentsUiState(
                        songMid = song.mid,
                        loading = false,
                        items = page.items,
                        nextPage = page.nextPage,
                    )
                }
                .onFailure { err ->
                    _commentsState.value = CommentsUiState(
                        songMid = song.mid,
                        loading = false,
                        error = err.toFriendlyMessage(),
                    )
                }
        }
    }

    fun loadMoreComments(song: Song) {
        val current = _commentsState.value
        val next = current.nextPage ?: return
        if (current.loadingMore || current.songMid != song.mid) return
        viewModelScope.launch {
            _commentsState.value = current.copy(loadingMore = true)
            runCatching { songDetailRepository.comments(song, page = next, pageSize = 20) }
                .onSuccess { page ->
                    _commentsState.value = _commentsState.value.copy(
                        loadingMore = false,
                        items = (_commentsState.value.items + page.items).distinctBy { it.id },
                        nextPage = page.nextPage,
                    )
                }
                .onFailure { err ->
                    _commentsState.value = _commentsState.value.copy(loadingMore = false)
                    emitMessage(err.toFriendlyMessage())
                }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0, shuffleFirst: Boolean = false) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                if (shuffleFirst) {
                    val shuffled = songs.shuffled()
                    player.setShuffle(true)
                    player.playQueue(shuffled, startIndex = 0, resume = true)
                } else {
                    player.playQueue(songs, startIndex = startIndex.coerceIn(0, songs.lastIndex), resume = true)
                }
            }.onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun togglePlayPause() {
        viewModelScope.launch {
            runCatching {
                if (playbackState.value.isPlaying) player.pause() else player.play()
            }.onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun seekTo(ms: Long) {
        viewModelScope.launch {
            runCatching { player.seekTo(ms.coerceAtLeast(0L)) }
        }
    }

    fun skipNext() {
        viewModelScope.launch { runCatching { player.skipNext() } }
    }

    fun skipPrevious() {
        viewModelScope.launch { runCatching { player.skipPrevious() } }
    }

    fun jumpToQueueIndex(index: Int) {
        viewModelScope.launch { runCatching { player.seekToQueueIndex(index) } }
    }

    fun playNext(song: Song) {
        viewModelScope.launch {
            runCatching { player.playNext(song) }
                .onSuccess { emitMessage("已将「${song.title}」添加到下一首播放") }
                .onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        viewModelScope.launch { runCatching { player.moveQueueItem(from, to) } }
    }

    fun removeQueueItem(index: Int) {
        viewModelScope.launch { runCatching { player.removeQueueItem(index) } }
    }

    fun cycleRepeatMode() {
        val next = when (playbackState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        viewModelScope.launch { runCatching { player.setRepeat(next) } }
    }

    fun toggleShuffle() {
        viewModelScope.launch { runCatching { player.setShuffle(!playbackState.value.shuffle) } }
    }

    fun setQuality(quality: AudioQuality) {
        viewModelScope.launch {
            runCatching { player.setQuality(quality) }
                .onSuccess { emitMessage("已切换至 ${quality.shortLabel}") }
                .onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun setSpeed(speed: Float) {
        viewModelScope.launch { runCatching { player.setSpeed(speed) } }
    }

    fun setEqualizerPreset(id: Int?) {
        viewModelScope.launch { runCatching { player.setEqualizerPreset(id) } }
    }

    fun setSleepTimer(durationMs: Long?) {
        viewModelScope.launch {
            runCatching { player.setSleepTimer(durationMs) }
                .onSuccess {
                    if (durationMs == null) emitMessage("已关闭睡眠定时")
                    else emitMessage("将在 ${durationMs / 60_000} 分钟后暂停播放")
                }
        }
    }

    fun toggleLike(song: Song) {
        val target = !isSongLiked(song)
        _likedOverrides.value = _likedOverrides.value + (song.mid to target)
        viewModelScope.launch {
            runCatching { libraryRepository.setLiked(song, target) }
                .onSuccess {
                    _libraryVersion.value += 1
                    emitMessage(if (target) "已加入我喜欢的音乐" else "已从我喜欢移除")
                }
                .onFailure { err ->
                    _likedOverrides.value = _likedOverrides.value + (song.mid to !target)
                    emitMessage(err.toFriendlyMessage())
                }
        }
    }

    fun enqueueDownload(song: Song, quality: AudioQuality = playbackState.value.quality) {
        viewModelScope.launch {
            runCatching { downloadRepository.enqueue(song, quality) }
                .onSuccess { emitMessage("已加入离线缓存（${quality.shortLabel}）") }
                .onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun refreshOwnedPlaylists() {
        viewModelScope.launch {
            runCatching { libraryRepository.ownPlaylists(page = 1, pageSize = 50) }
                .onSuccess { _ownedPlaylists.value = it.items }
        }
    }

    fun addSongToPlaylist(playlist: Playlist, song: Song) {
        viewModelScope.launch {
            runCatching { libraryRepository.addToPlaylist(playlist.id, listOf(song)) }
                .onSuccess {
                    _libraryVersion.value += 1
                    emitMessage("已收藏到「${playlist.title}」")
                    refreshOwnedPlaylists()
                }
                .onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun createPlaylistAndAdd(title: String, song: Song? = null) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val created = libraryRepository.createPlaylist(clean)
                if (song != null) {
                    libraryRepository.addToPlaylist(created.id, listOf(song))
                }
                created
            }.onSuccess { created ->
                _libraryVersion.value += 1
                emitMessage(if (song != null) "已新建「${created.title}」并加入歌曲" else "已新建歌单「${created.title}」")
                refreshOwnedPlaylists()
            }.onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun setMockDataMode(mode: MockDataMode) {
        viewModelScope.launch { settingsRepository.setMockDataMode(mode) }
    }

    fun setPreferredQuality(quality: AudioQuality) {
        viewModelScope.launch { settingsRepository.setPreferredQuality(quality) }
    }

    fun setRememberPlayback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRememberPlayback(enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) = uiPreferencesStore.setThemeMode(mode)
    fun setMotionQuality(quality: MotionQuality) = uiPreferencesStore.setMotionQuality(quality)
    fun setPlayerStyle(style: PlayerStyle) {
        uiPreferencesStore.setPlayerStyle(style)
        emitMessage("播放器已切换为「${style.label}」")
    }
    fun setLyricAlign(align: LyricAlignMode) = uiPreferencesStore.setLyricAlign(align)
    fun setLyricFontScale(scale: LyricFontScale) = uiPreferencesStore.setLyricFontScale(scale)
    fun recordSearchQuery(query: String) = uiPreferencesStore.recordSearchQuery(query)
    fun removeSearchQuery(query: String) = uiPreferencesStore.removeSearchQuery(query)
    fun clearSearchHistory() = uiPreferencesStore.clearSearchHistory()

    fun setIconStyle(style: AppIconStyle) {
        uiPreferencesStore.setIconStyle(style)
        emitMessage("桌面图标已切换为「${style.label}」，返回桌面稍候生效")
    }

    fun setShowTranslation(show: Boolean) = uiPreferencesStore.setShowTranslation(show)
    fun setShowRomanization(show: Boolean) = uiPreferencesStore.setShowRomanization(show)

    fun refreshAccountProfile() {
        viewModelScope.launch {
            runCatching { authRepository.refresh() }
                .onSuccess { profile ->
                    _libraryVersion.value += 1
                    emitMessage("已同步账号资料：${profile.name}")
                }
                .onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }
}
