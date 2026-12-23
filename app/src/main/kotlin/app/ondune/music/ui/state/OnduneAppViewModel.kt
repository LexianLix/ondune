package app.ondune.music.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ondune.music.core.data.AuthRepository
import app.ondune.music.core.data.BackupRepository
import app.ondune.music.core.data.BrowseRepository
import app.ondune.music.core.data.DownloadRepository
import app.ondune.music.core.data.HomeRepository
import app.ondune.music.core.data.LibraryRepository
import app.ondune.music.core.data.MultiPlatformRepository
import app.ondune.music.core.data.OnduneBackupSummary
import app.ondune.music.core.data.SettingsRepository
import app.ondune.music.core.data.SongDetailRepository
import app.ondune.music.core.data.WebDavConfig
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.Comment
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.MockDataMode
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.TranscriptSegment
import app.ondune.music.core.model.UserSettings
import app.ondune.music.core.player.AutoEqCatalog
import app.ondune.music.core.player.DspTelemetry
import app.ondune.music.core.player.EqualizerPreset
import app.ondune.music.core.player.PlayerController
import app.ondune.music.core.player.StreamCacheStats
import app.ondune.music.overlay.DesktopLyricsOverlayManager
import app.ondune.music.ui.theme.AppIconStyle
import app.ondune.music.ui.theme.AppThemeMode
import app.ondune.music.ui.theme.AudioReactiveMode
import app.ondune.music.ui.theme.DesktopLyricsStyle
import app.ondune.music.ui.theme.LyricAlignMode
import app.ondune.music.ui.theme.LyricFontScale
import app.ondune.music.ui.theme.MotionQuality
import app.ondune.music.ui.theme.UiPreferencesState
import app.ondune.music.ui.theme.UiPreferencesStore
import app.ondune.music.update.AppUpdateManager
import app.ondune.music.update.ReleaseUpdateInfo
import app.ondune.music.update.UpdateUiState
import app.ondune.music.widget.OnduneWidgetUpdater
import kotlinx.coroutines.delay
import java.io.File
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

data class TranscriptUiState(
    val songMid: String? = null,
    val loading: Boolean = false,
    val segments: List<TranscriptSegment> = emptyList(),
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
    private val multiPlatformRepository: MultiPlatformRepository,
    private val homeRepository: HomeRepository,
    private val browseRepository: BrowseRepository,
    private val libraryRepository: LibraryRepository,
    private val songDetailRepository: SongDetailRepository,
    private val downloadRepository: DownloadRepository,
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val uiPreferencesStore: UiPreferencesStore,
    private val desktopLyricsOverlay: DesktopLyricsOverlayManager,
    private val updateManager: AppUpdateManager,
    @Suppress("unused") private val widgetUpdater: OnduneWidgetUpdater,
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = player.state
    val positionMs: StateFlow<Long> = player.positionMs
    val dspTelemetry: StateFlow<DspTelemetry> = player.dspTelemetry
    val audioEnergy: StateFlow<Float> = player.audioEnergy
    val customEqGains: StateFlow<List<Float>> = player.customEqGains
    val streamCacheStats: StateFlow<StreamCacheStats> = player.streamCacheStats
    val updateState: StateFlow<UpdateUiState> = updateManager.state
    private val _webDavConfig = MutableStateFlow(WebDavConfig())
    val webDavConfig: StateFlow<WebDavConfig> = _webDavConfig.asStateFlow()
    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()
    private val _enrichingLocalAudio = MutableStateFlow(false)
    val enrichingLocalAudio: StateFlow<Boolean> = _enrichingLocalAudio.asStateFlow()
    val authState: StateFlow<AuthState> = authRepository.state
    val netEaseAuthState: StateFlow<AuthState> = multiPlatformRepository.netEaseState
    val useMockData: StateFlow<Boolean> = settingsRepository.useMockData
    val uiPrefs: StateFlow<UiPreferencesState> = uiPreferencesStore.state
    val userSettings: StateFlow<UserSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings(),
    )

    private val _shelfSongs = MutableStateFlow<List<Song>>(emptyList())
    val shelfSongs: StateFlow<List<Song>> = _shelfSongs.asStateFlow()
    private val _shelfLoading = MutableStateFlow(false)
    val shelfLoading: StateFlow<Boolean> = _shelfLoading.asStateFlow()

    val lyricOffsetMs: StateFlow<Long> = playbackState
        .map { it.song?.mid }
        .distinctUntilChanged()
        .flatMapLatest { mid ->
            if (mid == null) flowOf(0L) else songDetailRepository.lyricOffsetMs(mid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _transcriptState = MutableStateFlow(TranscriptUiState())
    val transcriptState: StateFlow<TranscriptUiState> = _transcriptState.asStateFlow()

    private var lastIntroSkippedMid: String? = null
    private var lastOutroSkippedMid: String? = null
    private var lastSavedProgressAtMs: Long = 0L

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
                        _transcriptState.value = TranscriptUiState()
                    } else if (song.contentKind != ContentKind.MUSIC) {
                        _lyricsState.value = LyricsUiState(songMid = song.mid)
                        loadAudiobookTranscript(song)
                    } else {
                        _transcriptState.value = TranscriptUiState()
                        loadLyrics(song)
                    }
                }
        }
        // Audiobook/Podcast automatic resume progress tracker + intro/outro skipper
        viewModelScope.launch {
            positionMs.collect { posMs ->
                val pb = playbackState.value
                val song = pb.song ?: return@collect
                if (song.contentKind == ContentKind.MUSIC) return@collect
                val feedId = song.feedId?.takeIf { it.isNotBlank() } ?: song.album?.mid?.takeIf { it.isNotBlank() } ?: return@collect
                val durMs = pb.durationMs.coerceAtLeast(song.durationMs)
                val cfg = multiPlatformRepository.audiobookProgress.value[feedId]

                // 1. Auto skip intro once per episode start
                val introMs = (cfg?.skipIntroSec ?: 0) * 1000L
                if (pb.isPlaying && introMs > 0L && posMs in 200L until introMs && lastIntroSkippedMid != song.mid && (durMs == 0L || durMs > introMs + 10_000L)) {
                    lastIntroSkippedMid = song.mid
                    runCatching { player.seekTo(introMs) }
                }

                // 2. Auto skip outro near chapter end
                val outroMs = (cfg?.skipOutroSec ?: 0) * 1000L
                if (pb.isPlaying && outroMs > 0L && durMs > introMs + outroMs + 15_000L && posMs >= durMs - outroMs && lastOutroSkippedMid != song.mid) {
                    lastOutroSkippedMid = song.mid
                    if (pb.queueIndex in 0 until pb.queue.lastIndex) {
                        runCatching { player.skipNext() }
                    }
                }

                // 3. Persist resume checkpoint every 4s while playing
                val now = System.currentTimeMillis()
                if (posMs > 1500L && now - lastSavedProgressAtMs >= 4000L) {
                    lastSavedProgressAtMs = now
                    multiPlatformRepository.recordAudiobookProgress(
                        feedId = feedId,
                        bookTitle = song.album?.title.orEmpty().ifBlank { song.subtitle },
                        coverUrl = song.album?.coverUrl ?: song.coverUrl,
                        trackMid = song.mid,
                        trackTitle = song.title,
                        episodeIndex = pb.queueIndex.coerceAtLeast(0),
                        positionMs = posMs,
                        durationMs = durMs,
                    )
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
            libraryRepository.likedMids.collect { persistedMids ->
                if (!useMockData.value && persistedMids.isNotEmpty()) {
                    val current = _likedOverrides.value.toMutableMap()
                    var changed = false
                    for (mid in persistedMids) {
                        if (mid !in current) {
                            current[mid] = true
                            changed = true
                        }
                    }
                    if (changed) _likedOverrides.value = current
                }
            }
        }
        viewModelScope.launch {
            runCatching { player.equalizerPresets() }.onSuccess {
                _equalizerPresets.value = it
            }
        }
        viewModelScope.launch {
            lyricOffsetMs.collect { offset ->
                val cur = _lyricsState.value
                desktopLyricsOverlay.updateLyrics(cur.songMid, cur.data, offset)
            }
        }
        // Pre-warm 3D CD Shelf recommended stack silently in background for 0ms instant open!
        viewModelScope.launch {
            loadCdShelfSource(0)
        }
        // Gentle cold-start silent update check (respects ignored version!)
        viewModelScope.launch {
            delay(2800L)
            updateManager.checkForUpdates(silent = true)
        }
        viewModelScope.launch {
            runCatching { backupRepository.loadWebDavConfig() }
                .onSuccess { _webDavConfig.value = it }
        }
    }

    fun isSongLiked(song: Song): Boolean =
        _likedOverrides.value[song.mid]
            ?: (if (!useMockData.value && song.mid in libraryRepository.likedMids.value) true else song.isLiked)

    private fun loadLyrics(song: Song) {
        viewModelScope.launch {
            _lyricsState.value = LyricsUiState(songMid = song.mid, loading = true)
            desktopLyricsOverlay.updateLyrics(song.mid, null, lyricOffsetMs.value)
            runCatching { songDetailRepository.lyrics(song) }
                .onSuccess { data ->
                    _lyricsState.value = LyricsUiState(songMid = song.mid, loading = false, data = data)
                    desktopLyricsOverlay.updateLyrics(song.mid, data, lyricOffsetMs.value)
                }
                .onFailure { err ->
                    _lyricsState.value = LyricsUiState(
                        songMid = song.mid,
                        loading = false,
                        error = err.toFriendlyMessage(),
                    )
                    desktopLyricsOverlay.updateLyrics(song.mid, null, lyricOffsetMs.value)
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

    private fun loadAudiobookTranscript(song: Song) {
        if (song.source != AudioSource.XIMALAYA && !song.mid.startsWith("xm_")) {
            _transcriptState.value = TranscriptUiState(songMid = song.mid)
            return
        }
        viewModelScope.launch {
            _transcriptState.value = TranscriptUiState(songMid = song.mid, loading = true)
            val segs = runCatching { multiPlatformRepository.fetchXimalayaTranscript(song.mid) }
                .getOrDefault(emptyList())
            if (_transcriptState.value.songMid == song.mid) {
                _transcriptState.value = TranscriptUiState(songMid = song.mid, loading = false, segments = segs)
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0, shuffleFirst: Boolean = false) {
        if (songs.isEmpty()) return
        lastIntroSkippedMid = null
        lastOutroSkippedMid = null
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

    fun playQueueAndSeek(songs: List<Song>, startIndex: Int, seekMs: Long) {
        if (songs.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, songs.lastIndex)
        lastIntroSkippedMid = songs[safeIdx].mid // Don't re-trigger intro skip when resuming mid-chapter
        lastOutroSkippedMid = null
        viewModelScope.launch {
            runCatching {
                player.playQueue(songs, startIndex = safeIdx, resume = true)
                if (seekMs > 1500L) {
                    delay(450L)
                    player.seekTo(seekMs)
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

    fun seekBy(deltaMs: Long) {
        viewModelScope.launch {
            runCatching { player.seekBy(deltaMs) }
        }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { player.setSkipSilence(enabled) }
                .onSuccess { emitMessage(if (enabled) "已开启跳过静音" else "已关闭跳过静音") }
        }
    }

    fun setSleepEndOfTrack(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { player.setSleepEndOfTrack(enabled) }
                .onSuccess { emitMessage(if (enabled) "将在本集/本首播完后自动停止" else "已取消播完停止") }
        }
    }

    fun setSleepAfterEpisodes(count: Int) {
        viewModelScope.launch {
            runCatching { player.setSleepAfterEpisodes(count) }
                .onSuccess {
                    emitMessage(
                        if (count <= 0) "已取消按集定时停止"
                        else "将在播完接下来 $count 集后自动停止"
                    )
                }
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

    fun setCustomEqualizerGains(gainsDb: List<Float>) {
        viewModelScope.launch { runCatching { player.setCustomEqualizerGains(gainsDb) } }
    }

    fun applyAutoEqProfile(profileId: String?) {
        viewModelScope.launch {
            runCatching { player.applyAutoEqProfile(profileId) }
                .onSuccess {
                    val name = AutoEqCatalog.findById(profileId)?.displayName
                    emitMessage(if (name != null) "已启用 AutoEQ 校准：$name" else "已关闭耳机校准")
                }
        }
    }

    fun setDeviceEqMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { player.setDeviceEqMemoryEnabled(enabled) }
                .onSuccess { emitMessage(if (enabled) "已开启蓝牙/耳机独立音效记忆" else "已关闭设备独立音效记忆") }
        }
    }

    fun setStreamCacheLimitMb(limitMb: Int) {
        viewModelScope.launch {
            runCatching { player.setStreamCacheLimitMb(limitMb) }
                .onSuccess {
                    val label = when {
                        limitMb <= 0 -> "已关闭边听边存缓存"
                        limitMb >= 1024 -> "边听边存上限已设为 ${limitMb / 1024} GB"
                        else -> "边听边存上限已设为 $limitMb MB"
                    }
                    emitMessage(label)
                }
        }
    }

    fun clearStreamCache() {
        viewModelScope.launch {
            runCatching { player.clearStreamCache() }
                .onSuccess { emitMessage("已清空边听边存播放缓存") }
        }
    }

    fun setBluetoothLyricsEnabled(enabled: Boolean) {
        uiPreferencesStore.setBluetoothLyricsEnabled(enabled)
        if (!enabled) player.updateAvrcpLyricLine(null)
        emitMessage(if (enabled) "已开启蓝牙车载 / 手表歌词推送" else "已关闭蓝牙歌词推送")
    }

    fun enrichLocalAudio() {
        if (_enrichingLocalAudio.value) return
        viewModelScope.launch {
            _enrichingLocalAudio.value = true
            try {
                val count = multiPlatformRepository.enrichLocalAudio()
                emitMessage(
                    if (count > 0) "已为 $count 首本地歌曲补全在线封面与歌词"
                    else "本地曲库封面与歌词已全部就绪，或尚未扫描到本地歌曲",
                )
            } catch (e: Throwable) {
                emitMessage(e.toFriendlyMessage())
            } finally {
                _enrichingLocalAudio.value = false
            }
        }
    }

    suspend fun buildBackupJson(): Pair<String, OnduneBackupSummary> =
        backupRepository.exportBackupJson(player.exportDeviceEqProfilesJson())

    fun importBackupJson(rawJson: String) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                val summary = backupRepository.importBackupJson(rawJson) { deviceEq ->
                    player.importDeviceEqProfilesJson(deviceEq)
                }
                uiPreferencesStore.reload()
                _libraryVersion.value += 1
                emitMessage("已恢复备份：${summary.playlistCount} 个歌单 · ${summary.podcastCount} 个播客 · ${summary.audiobookProgressCount} 条听书进度")
            } catch (e: Throwable) {
                emitMessage(e.toFriendlyMessage())
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun saveWebDavConfig(config: WebDavConfig) {
        viewModelScope.launch {
            runCatching { backupRepository.saveWebDavConfig(config) }
                .onSuccess {
                    _webDavConfig.value = config
                    emitMessage("WebDAV 配置已加密保存")
                }
                .onFailure { emitMessage(it.toFriendlyMessage()) }
        }
    }

    fun uploadBackupToWebDav(config: WebDavConfig? = null) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                if (config != null) {
                    backupRepository.saveWebDavConfig(config)
                    _webDavConfig.value = config
                }
                val summary = backupRepository.uploadToWebDav(player.exportDeviceEqProfilesJson())
                emitMessage("已同步至 WebDAV（${summary.playlistCount} 个歌单 · ${summary.podcastCount} 个播客）")
            } catch (e: Throwable) {
                emitMessage(e.toFriendlyMessage())
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun restoreBackupFromWebDav(config: WebDavConfig? = null) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                if (config != null) {
                    backupRepository.saveWebDavConfig(config)
                    _webDavConfig.value = config
                }
                val summary = backupRepository.restoreFromWebDav { deviceEq ->
                    player.importDeviceEqProfilesJson(deviceEq)
                }
                uiPreferencesStore.reload()
                _libraryVersion.value += 1
                emitMessage("已从 WebDAV 恢复：${summary.playlistCount} 个歌单 · ${summary.podcastCount} 个播客")
            } catch (e: Throwable) {
                emitMessage(e.toFriendlyMessage())
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch {
            runCatching { player.setCrossfadeSeconds(seconds) }
                .onSuccess { emitMessage(if (seconds == 0) "已关闭切歌淡入淡出" else "已开启 ${seconds} 秒平滑切歌") }
        }
    }

    fun setHeadphoneAutoResume(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { player.setHeadphoneAutoResume(enabled) }
                .onSuccess { emitMessage(if (enabled) "已开启耳机重连自动续播" else "已关闭耳机重连自动续播") }
        }
    }

    fun setAudioReactiveMode(mode: AudioReactiveMode) {
        uiPreferencesStore.setAudioReactiveMode(mode)
    }

    fun setLoudnessLeveling(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { player.setLoudnessLeveling(enabled) }
                .onSuccess { emitMessage(if (enabled) "已开启 LUFS 智能响度均衡" else "已关闭响度均衡") }
        }
    }

    fun setStereoWidth(width: Float) {
        viewModelScope.launch {
            runCatching { player.setStereoWidth(width) }
        }
    }

    fun setBassBoostDb(gainDb: Float) {
        viewModelScope.launch {
            runCatching { player.setBassBoostDb(gainDb) }
        }
    }

    fun setCrossfeedEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { player.setCrossfeedEnabled(enabled) }
                .onSuccess { emitMessage(if (enabled) "已开启 BS2B 耳机自然串扰（减少听觉疲劳）" else "已关闭耳机自然串扰") }
        }
    }

    fun setDspBypassPreview(bypass: Boolean) {
        player.setDspBypassPreview(bypass)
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
    fun setLyricAlign(align: LyricAlignMode) = uiPreferencesStore.setLyricAlign(align)
    fun setLyricFontScale(scale: LyricFontScale) = uiPreferencesStore.setLyricFontScale(scale)
    fun recordSearchQuery(query: String) = uiPreferencesStore.recordSearchQuery(query)
    fun removeSearchQuery(query: String) = uiPreferencesStore.removeSearchQuery(query)
    fun clearSearchHistory() = uiPreferencesStore.clearSearchHistory()

    // Desktop Floating Lyrics Controls
    fun canDrawDesktopLyrics(): Boolean = desktopLyricsOverlay.canDrawOverlays()
    fun setDesktopLyricsEnabled(enabled: Boolean) {
        uiPreferencesStore.setDesktopLyricsEnabled(enabled)
        if (enabled && desktopLyricsOverlay.canDrawOverlays()) {
            desktopLyricsOverlay.triggerPreview(4000L)
        }
    }
    fun setDesktopLyricsLocked(locked: Boolean) {
        uiPreferencesStore.setDesktopLyricsLocked(locked)
        if (locked) emitMessage("桌面歌词已开启触摸穿透锁，可随时从通知栏解锁")
    }
    fun setDesktopLyricsDualLine(dual: Boolean) {
        uiPreferencesStore.setDesktopLyricsDualLine(dual)
        desktopLyricsOverlay.triggerPreview(3500L)
    }
    fun setDesktopLyricsShowInApp(show: Boolean) = uiPreferencesStore.setDesktopLyricsShowInApp(show)
    fun setDesktopLyricsStyle(style: DesktopLyricsStyle) {
        uiPreferencesStore.setDesktopLyricsStyle(style)
        desktopLyricsOverlay.triggerPreview(4000L)
    }
    fun setDesktopLyricsFontSp(sp: Float) {
        uiPreferencesStore.setDesktopLyricsFontSp(sp)
        desktopLyricsOverlay.triggerPreview(3500L)
    }
    fun previewDesktopLyrics() {
        if (!desktopLyricsOverlay.canDrawOverlays()) {
            emitMessage("请先授予「悬浮窗权限」以启用桌面歌词")
            return
        }
        if (!uiPrefs.value.desktopLyricsEnabled) {
            uiPreferencesStore.setDesktopLyricsEnabled(true)
        }
        desktopLyricsOverlay.triggerPreview(4500L)
    }

    /**
     * Loads a curated stack of songs with crisp cover art for the 3D CD Jewel-Case Shelf.
     * Source: 0 = 推荐漫游 (Home + New Songs), 1 = 我喜欢, 2 = 当前队列
     */
    fun loadCdShelfSource(source: Int) {
        viewModelScope.launch {
            _shelfLoading.value = true
            val list = when (source) {
                2 -> playbackState.value.queue
                1 -> runCatching { libraryRepository.likedSongs(page = 1, pageSize = 40).items }.getOrDefault(emptyList())
                else -> {
                    val homeSongs = runCatching {
                        val feed = homeRepository.home()
                        (feed.daily + feed.radar + feed.newSongs)
                    }.getOrDefault(emptyList())
                    val extra = if (homeSongs.size < 16) {
                        runCatching { browseRepository.newSongs(page = 1, pageSize = 36).items }.getOrDefault(emptyList())
                    } else emptyList()
                    (homeSongs + extra).distinctBy { it.mid }
                }
            }
            val fallback = if (list.isEmpty()) {
                playbackState.value.queue.ifEmpty {
                    runCatching { browseRepository.newSongs(page = 1, pageSize = 32).items }.getOrDefault(emptyList())
                }
            } else list
            _shelfSongs.value = fallback.distinctBy { it.mid }
            _shelfLoading.value = false
        }
    }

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

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch { updateManager.checkForUpdates(silent = silent) }
    }

    fun startUpdateDownload(info: ReleaseUpdateInfo) {
        viewModelScope.launch { updateManager.downloadAndInstall(info) }
    }

    fun installReadyUpdate(apkFile: File) = updateManager.launchPackageInstaller(apkFile)
    fun ignoreUpdateVersion(versionName: String) = updateManager.ignoreVersion(versionName)
    fun dismissUpdateDialog() = updateManager.dismissDialog()

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }
}
