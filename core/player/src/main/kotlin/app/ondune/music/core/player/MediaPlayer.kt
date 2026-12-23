package app.ondune.music.core.player

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import java.io.File
import app.ondune.music.core.data.AppScope
import app.ondune.music.core.data.AuthRepository
import app.ondune.music.core.data.PlaybackHistory
import app.ondune.music.core.data.PlaybackStreamResolver
import app.ondune.music.core.data.SettingsRepository
import app.ondune.music.core.model.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(UnstableApi::class)
internal class MediaPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val resolver: PlaybackStreamResolver,
    private val history: PlaybackHistory,
    private val settings: SettingsRepository,
    auth: AuthRepository,
    @AppScope appScope: CoroutineScope,
    client: OkHttpClient,
) : PlayerController, Player.Listener {
    private val scope = CoroutineScope(appScope.coroutineContext + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(PlaybackState())
    override val state = mutableState.asStateFlow()
    private val position = MutableStateFlow(0L)
    override val positionMs = position.asStateFlow()
    private val dspPrefs = context.getSharedPreferences("ondune_dsp_prefs", Context.MODE_PRIVATE)
    private val dspProcessor = OnduneDspAudioProcessor().apply {
        val savedCustom = dspPrefs.getString("dsp_custom_10band", null)
            ?.split(',')
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
        if (savedCustom != null) {
            setCustomBandGains(savedCustom)
        }
        val savedPreset = dspPrefs.getInt("dsp_preset", -1).takeIf { it >= 0 }
        val savedLeveling = dspPrefs.getBoolean("dsp_leveling", false)
        val savedWidth = dspPrefs.getFloat("dsp_stereo_width", 1.0f)
        val savedBass = dspPrefs.getFloat("dsp_bass_boost_db", 0f)
        val savedCrossfeed = dspPrefs.getBoolean("dsp_crossfeed", false)
        setPreset(savedPreset)
        setLoudnessLeveling(savedLeveling)
        setStereoWidth(savedWidth)
        setBassBoostDb(savedBass)
        setCrossfeedEnabled(savedCrossfeed)
    }
    private val mutableDspTelemetry = MutableStateFlow(dspProcessor.telemetry())
    override val dspTelemetry = mutableDspTelemetry.asStateFlow()
    private val mutableAudioEnergy = MutableStateFlow(0f)
    override val audioEnergy = mutableAudioEnergy.asStateFlow()
    private val mutableCustomEqGains = MutableStateFlow(dspProcessor.customBandGains())
    override val customEqGains = mutableCustomEqGains.asStateFlow()
    private val deviceProfileStore = AudioDeviceProfileStore(context)
    private var streamCacheLimitMb = dspPrefs.getInt("stream_cache_limit_mb", StreamAudioCache.DEFAULT_LIMIT_MB).coerceIn(0, 4096)
    private val streamCache = StreamAudioCache(File(context.cacheDir, "ondune_stream_cache")) {
        streamCacheLimitMb.toLong() * 1024L * 1024L
    }
    private val mutableStreamCacheStats = MutableStateFlow(streamCache.stats())
    override val streamCacheStats = mutableStreamCacheStats.asStateFlow()
    internal val avrcpLyricLine = MutableStateFlow<String?>(null)
    private var activeDeviceKey: String = "speaker"
    private var activeDeviceName: String = "扬声器"
    private var activeAutoEqId: String? = dspPrefs.getString("dsp_autoeq_id", null)?.takeIf { it.isNotBlank() }
    private var deviceEqMemoryEnabled: Boolean = deviceProfileStore.isAutoMemoryEnabled()
    private var transientRetryCount = 0
    private var retryJob: Job? = null
    private var lastLufsSongMid: String? = null
    private var quality = AudioQuality.STANDARD_128
    private var deadline: Long? = null
    private var sleepEndOfTrack = false
    private var sleepEpisodesRemaining = 0
    private var skipSilenceEnabled = false
    private var crossfadeSeconds = dspPrefs.getInt("crossfade_sec", 0).coerceIn(0, 8)
    private var headphoneAutoResume = dspPrefs.getBoolean("headphone_auto_resume", false)
    private var pausedByHeadphoneDisconnectAt = 0L
    private val fallbackSourceByMid = ConcurrentHashMap<String, AudioSource>()
    private val resolvedQualityByMid = ConcurrentHashMap<String, AudioQuality>()
    private var requestedPreset: Int? = dspProcessor.currentPresetId()
    private var error: PlaybackFailure? = null
    private var queueContext: Pair<Boolean, String?>? = null
    private var inProgress = false
    private val commands = Mutex()

    private fun isHeadphoneOutput(device: AudioDeviceInfo): Boolean = device.isSink && device.type in setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
    )

    private val audioManager by lazy { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    private val headphoneCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            syncActiveAudioDevice(applySavedProfile = true)
            if (removedDevices.none(::isHeadphoneOutput)) return
            val stillConnected = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.any(::isHeadphoneOutput) == true
            if (stillConnected) return
            // Anti-Leak Guard: instantaneously zero volume & pause so zero audio leaks through speaker!
            if (queueContext != null && engine.isPlaying) {
                engine.volume = 0f
                engine.pause()
                pausedByHeadphoneDisconnectAt = SystemClock.elapsedRealtime()
                publish()
                scope.launch {
                    delay(180L)
                    if (!engine.isPlaying) engine.volume = 1f
                }
            }
        }

        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            syncActiveAudioDevice(applySavedProfile = true)
            if (!headphoneAutoResume || pausedByHeadphoneDisconnectAt == 0L) return
            if (addedDevices.none(::isHeadphoneOutput)) return
            val elapsed = SystemClock.elapsedRealtime() - pausedByHeadphoneDisconnectAt
            pausedByHeadphoneDisconnectAt = 0L
            if (elapsed in 300L..600_000L && queueContext != null && engine.mediaItemCount > 0 && !engine.isPlaying) {
                scope.launch {
                    engine.volume = 0.05f
                    ensureService()
                    engine.play()
                    // Gentle 450ms fade-in back to ears
                    for (step in 1..10) {
                        delay(45L)
                        if (!engine.isPlaying) break
                        engine.volume = (step / 10f).coerceIn(0.05f, 1f)
                    }
                    publish()
                }
            }
        }
    }

    private fun resolvePrimaryAudioDevice(): AudioDeviceInfo? {
        val outputs = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
        return outputs.firstOrNull {
            it.isSink && it.type in setOf(
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            )
        }
    }

    private fun syncActiveAudioDevice(applySavedProfile: Boolean) {
        val (key, name) = AudioDeviceProfileStore.deviceKeyFor(resolvePrimaryAudioDevice())
        val changed = key != activeDeviceKey || name != activeDeviceName
        activeDeviceKey = key
        activeDeviceName = name
        if (applySavedProfile && changed && deviceEqMemoryEnabled) {
            val saved = deviceProfileStore.get(key)
            if (saved != null) {
                requestedPreset = saved.presetId
                activeAutoEqId = saved.autoEqId
                if (saved.presetId == OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID) {
                    dspProcessor.setCustomBandGains(saved.customGains)
                    mutableCustomEqGains.value = saved.customGains
                } else {
                    dspProcessor.setPreset(saved.presetId)
                }
                dspProcessor.setLoudnessLeveling(saved.loudnessLeveling)
                mutableDspTelemetry.value = dspProcessor.telemetry()
            }
        }
        if (changed) publish()
    }

    private fun persistActiveDeviceProfile() {
        if (!deviceEqMemoryEnabled) return
        deviceProfileStore.save(
            AudioDeviceEqProfile(
                deviceKey = activeDeviceKey,
                deviceName = activeDeviceName,
                presetId = requestedPreset,
                customGains = dspProcessor.customBandGains(),
                autoEqId = activeAutoEqId,
                loudnessLeveling = dspProcessor.isLoudnessLevelingEnabled(),
            ),
        )
    }

    private val http = client.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .addNetworkInterceptor { chain ->
            val request = chain.request()
            val range = request.header("Range")?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull()
            val reply = chain.proceed(request)
            if (range != null && range > 0 && reply.code !in 300..399 &&
                (reply.code != 206 || reply.header("Content-Range")?.startsWith("bytes $range-") != true)) {
                reply.close()
                throw IOException("The CDN did not honor the media range request")
            }
            reply
        }.build()

    val engine: ExoPlayer by lazy {
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .build()
            }
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build().also { it.addListener(this) }
    }

    init {
        runCatching {
            syncActiveAudioDevice(applySavedProfile = true)
            audioManager?.registerAudioDeviceCallback(headphoneCallback, Handler(Looper.getMainLooper()))
        }
        scope.launch {
            combine(settings.useMockData, auth.state) { mock, state ->
                mock to (state as? AuthState.SignedIn)?.user?.id
            }.distinctUntilChanged().collect { mode ->
                val previous = queueContext
                if (previous != null && mode != previous) {
                    queueContext = null
                    engine.stop()
                    engine.clearMediaItems()
                    error = null
                    publish()
                }
            }
        }
        scope.launch {
            state.map { it.isPlaying || it.sleepRemainingMs != null }.distinctUntilChanged().collectLatest { active ->
                if (!active) {
                    mutableAudioEnergy.value = 0f
                    return@collectLatest
                }
                var persistedAt = SystemClock.elapsedRealtime()
                while (isActive) {
                    val now = SystemClock.elapsedRealtime()
                    if (deadline?.let { now >= it } == true) {
                        deadline = null
                        engine.pause()
                        engine.volume = 1f
                        publish()
                    }
                    if (engine.isPlaying) {
                        val pos = engine.currentPosition
                        val dur = duration()
                        position.value = pos
                        mutableAudioEnergy.value = dspProcessor.reactiveEnergy()
                        applyVolumeEnvelope(pos, dur)
                        val nextTelemetry = dspProcessor.telemetry()
                        if (nextTelemetry != mutableDspTelemetry.value) {
                            mutableDspTelemetry.value = nextTelemetry
                        }
                        if (now - persistedAt >= 5000L) {
                            persistedAt = now
                            saveCurrent()
                            publish()
                        }
                    } else {
                        mutableAudioEnergy.value = 0f
                    }
                    if (deadline != null && state.value.sleepRemainingMs?.div(1000) != remaining()?.div(1000)) {
                        publish()
                    }
                    delay(if (engine.isPlaying) 33L else 250L)
                }
            }
        }
        scope.launch {
            settings.settings.map { it.preferredQuality }.distinctUntilChanged().collect {
                if (queueContext == null) {
                    quality = it
                    mutableState.value = mutableState.value.copy(quality = it)
                }
            }
        }
    }

    private val authState = auth.state

    override suspend fun playQueue(songs: List<Song>, startIndex: Int, resume: Boolean) = onMain {
        require(songs.isNotEmpty() && startIndex in songs.indices)
        val mode = settings.useMockData.value
        if (songs.any { mode != it.mid.startsWith("mock-") }) {
            throw OnduneException(FailureKind.UNAVAILABLE, "曲目来源与当前数据模式不一致")
        }
        val currentAccount = (authState.value as? AuthState.SignedIn)?.user?.id
        val requestedQuality = settings.settings.first().preferredQuality
        val start = if (resume) history.position(songs[startIndex].mid)
            .takeUnless { songs[startIndex].durationMs > 0 && it + 3000 >= songs[startIndex].durationMs } ?: 0L else 0L
        if (mode != settings.useMockData.value || currentAccount != (authState.value as? AuthState.SignedIn)?.user?.id) {
            throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "播放来源已变更，请重新选择曲目")
        }
        saveCurrent()
        ensureService()
        error = null
        quality = requestedQuality
        queueContext = mode to currentAccount
        engine.setMediaSources(songs.map { source(it, mode) }, startIndex, start)
        engine.prepare()
        engine.play()
        publish()
    }

    override suspend fun play() = onMain {
        if (engine.mediaItemCount > 0) {
            ensureService()
            retryJob?.cancel()
            transientRetryCount = 0
            engine.volume = 1f
            if (engine.playerError != null) {
                error = null
                engine.prepare()
            }
            engine.play()
        }
    }

    override suspend fun pause() = onMain {
        engine.pause()
    }

    override suspend fun seekTo(positionMs: Long) = onMain {
        val duration = duration()
        engine.seekTo(if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0))
    }

    override suspend fun seekBy(deltaMs: Long) = onMain {
        val target = engine.currentPosition + deltaMs
        val duration = duration()
        engine.seekTo(if (duration > 0) target.coerceIn(0, duration) else target.coerceAtLeast(0))
        publish()
    }

    override suspend fun skipNext() = onMain { engine.seekToNextMediaItem() }
    override suspend fun skipPrevious() = onMain { engine.seekToPreviousMediaItem() }
    override suspend fun seekToQueueIndex(index: Int) = onMain {
        if (index in 0 until engine.mediaItemCount) {
            if (index != engine.currentMediaItemIndex) {
                engine.seekTo(index, 0L)
            }
            if (!engine.isPlaying) {
                ensureService()
                engine.play()
            }
            publish()
        }
    }

    override suspend fun playNext(song: Song) = onMain {
        val (mock, _) = queueContext ?: throw OnduneException(FailureKind.UNAVAILABLE, "请先开始播放")
        require(mock == song.mid.startsWith("mock-"))
        val index = engine.currentMediaItemIndex + 1
        engine.addMediaSource(index.coerceIn(0, engine.mediaItemCount), source(song, mock))
        if (engine.shuffleModeEnabled) {
            // Remove the randomly inserted item, then preserve Media3's order around the current track.
            val timeline = engine.currentTimeline
            val current = engine.currentMediaItemIndex
            val order = generateSequence(timeline.getFirstWindowIndex(true).takeUnless { it == C.INDEX_UNSET }) { previous ->
                timeline.getNextWindowIndex(previous, Player.REPEAT_MODE_OFF, true).takeUnless { it == C.INDEX_UNSET }
            }.filter { it != index }.toMutableList()
            order.add(order.indexOf(current) + 1, index)
            engine.setShuffleOrder(androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), SystemClock.elapsedRealtime()))
        }
    }

    override suspend fun moveQueueItem(from: Int, to: Int) = onMain {
        require(from in 0 until engine.mediaItemCount && to in 0 until engine.mediaItemCount)
        engine.moveMediaItem(from, to)
    }

    override suspend fun removeQueueItem(index: Int) = onMain {
        require(index in 0 until engine.mediaItemCount)
        engine.removeMediaItem(index)
        if (engine.mediaItemCount == 0) {
            queueContext = null
            engine.pause()
            engine.stop()
        }
        publish()
    }

    override suspend fun setRepeat(mode: RepeatMode) = onMain {
        engine.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        }
    }

    override suspend fun setShuffle(enabled: Boolean) = onMain { engine.shuffleModeEnabled = enabled }

    override suspend fun setQuality(quality: AudioQuality) = onMain {
        settings.setPreferredQuality(quality)
        if (this.quality != quality) {
            this.quality = quality
            val mode = queueContext?.first
            if (mode != null && engine.mediaItemCount > 0) {
                val index = engine.currentMediaItemIndex
                val at = engine.currentPosition
                val resume = engine.playWhenReady
                error = null
                engine.setMediaSources(queue().map { source(it, mode) }, index, at)
                engine.prepare()
                engine.playWhenReady = resume
            }
            if (queueContext == null) mutableState.value = mutableState.value.copy(quality = quality)
            else publish()
        }
    }

    override suspend fun setSpeed(speed: Float) = onMain {
        require(speed in .5f..3.0f)
        engine.setPlaybackSpeed(speed)
    }

    override suspend fun setSkipSilence(enabled: Boolean) = onMain {
        skipSilenceEnabled = enabled
        engine.skipSilenceEnabled = enabled
        publish()
    }

    override suspend fun equalizerPresets(): List<EqualizerPreset> = OnduneDspAudioProcessor.BUILTIN_PRESETS

    override suspend fun setEqualizerPreset(id: Int?) = onMain {
        if (id != null && id != OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID &&
            OnduneDspAudioProcessor.BUILTIN_PRESETS.none { it.id == id }
        ) {
            throw OnduneException(FailureKind.DEVICE, "没有找到这个 DSP 均衡器预设")
        }
        requestedPreset = id
        if (id != OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID) {
            activeAutoEqId = null
            dspPrefs.edit().remove("dsp_autoeq_id").apply()
        }
        dspProcessor.setPreset(id)
        dspPrefs.edit().putInt("dsp_preset", id ?: -1).apply()
        persistActiveDeviceProfile()
        mutableDspTelemetry.value = dspProcessor.telemetry()
        publish()
    }

    override suspend fun setCustomEqualizerGains(gainsDb: List<Float>) = onMain {
        val clamped = List(10) { idx -> gainsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
        requestedPreset = OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID
        activeAutoEqId = null
        dspProcessor.setCustomBandGains(clamped)
        dspPrefs.edit()
            .putInt("dsp_preset", OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID)
            .putString("dsp_custom_10band", clamped.joinToString(",") { "%.2f".format(it) })
            .remove("dsp_autoeq_id")
            .apply()
        persistActiveDeviceProfile()
        mutableCustomEqGains.value = clamped
        mutableDspTelemetry.value = dspProcessor.telemetry()
        publish()
    }

    override suspend fun applyAutoEqProfile(profileId: String?) = onMain {
        val profile = AutoEqCatalog.findById(profileId)
        if (profile == null) {
            activeAutoEqId = null
            requestedPreset = null
            dspProcessor.setPreset(null)
            dspPrefs.edit().putInt("dsp_preset", -1).remove("dsp_autoeq_id").apply()
        } else {
            val clamped = List(10) { idx -> profile.gainsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
            activeAutoEqId = profile.id
            requestedPreset = OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID
            dspProcessor.setCustomBandGains(clamped)
            dspPrefs.edit()
                .putInt("dsp_preset", OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID)
                .putString("dsp_custom_10band", clamped.joinToString(",") { "%.2f".format(it) })
                .putString("dsp_autoeq_id", profile.id)
                .apply()
            mutableCustomEqGains.value = clamped
        }
        persistActiveDeviceProfile()
        mutableDspTelemetry.value = dspProcessor.telemetry()
        publish()
    }

    override suspend fun setDeviceEqMemoryEnabled(enabled: Boolean) = onMain {
        deviceEqMemoryEnabled = enabled
        deviceProfileStore.setAutoMemoryEnabled(enabled)
        if (enabled) persistActiveDeviceProfile()
        publish()
    }

    override suspend fun setLoudnessLeveling(enabled: Boolean) = onMain {
        dspProcessor.setLoudnessLeveling(enabled)
        dspPrefs.edit().putBoolean("dsp_leveling", enabled).apply()
        persistActiveDeviceProfile()
        mutableDspTelemetry.value = dspProcessor.telemetry()
    }

    override suspend fun setStereoWidth(width: Float) = onMain {
        val safe = width.coerceIn(0.5f, 1.65f)
        dspProcessor.setStereoWidth(safe)
        dspPrefs.edit().putFloat("dsp_stereo_width", safe).apply()
        mutableDspTelemetry.value = dspProcessor.telemetry()
        publish()
    }

    override suspend fun setBassBoostDb(gainDb: Float) = onMain {
        val safe = gainDb.coerceIn(0f, 10f)
        dspProcessor.setBassBoostDb(safe)
        dspPrefs.edit().putFloat("dsp_bass_boost_db", safe).apply()
        mutableDspTelemetry.value = dspProcessor.telemetry()
        publish()
    }

    override suspend fun setCrossfeedEnabled(enabled: Boolean) = onMain {
        dspProcessor.setCrossfeedEnabled(enabled)
        dspPrefs.edit().putBoolean("dsp_crossfeed", enabled).apply()
        mutableDspTelemetry.value = dspProcessor.telemetry()
        publish()
    }

    override fun setDspBypassPreview(bypass: Boolean) {
        dspProcessor.setBypassPreview(bypass)
        mutableDspTelemetry.value = dspProcessor.telemetry()
    }

    override suspend fun setStreamCacheLimitMb(limitMb: Int) = onMain {
        val safe = limitMb.coerceIn(0, 4096)
        streamCacheLimitMb = safe
        dspPrefs.edit().putInt("stream_cache_limit_mb", safe).apply()
        mutableStreamCacheStats.value = withContext(Dispatchers.IO) { streamCache.evictIfNeeded() }
    }

    override suspend fun clearStreamCache() = onMain {
        mutableStreamCacheStats.value = withContext(Dispatchers.IO) { streamCache.clear() }
    }

    override fun updateAvrcpLyricLine(lyricLine: String?) {
        avrcpLyricLine.value = lyricLine?.trim()?.takeIf { it.isNotEmpty() }
    }

    override fun exportDeviceEqProfilesJson(): String = deviceProfileStore.exportJson()

    override fun importDeviceEqProfilesJson(rawJson: String) {
        deviceProfileStore.importJson(rawJson)
    }

    override suspend fun setCrossfadeSeconds(seconds: Int) = onMain {
        crossfadeSeconds = seconds.coerceIn(0, 8)
        dspPrefs.edit().putInt("crossfade_sec", crossfadeSeconds).apply()
        if (crossfadeSeconds == 0) engine.volume = 1f
        publish()
    }

    override suspend fun setHeadphoneAutoResume(enabled: Boolean) = onMain {
        headphoneAutoResume = enabled
        dspPrefs.edit().putBoolean("headphone_auto_resume", enabled).apply()
        publish()
    }

    private fun applyVolumeEnvelope(posMs: Long, durMs: Long) {
        val fadeMs = crossfadeSeconds * 1000L
        val crossfadeVol = if (fadeMs > 0L && durMs >= fadeMs * 2L + 4000L && engine.repeatMode != Player.REPEAT_MODE_ONE) {
            val remainingMs = durMs - posMs
            when {
                remainingMs in 0L..fadeMs -> {
                    val progress = 1.0 - (remainingMs.toDouble() / fadeMs.toDouble())
                    (0.5 * (1.0 + cos(PI * progress))).toFloat().coerceIn(0.04f, 1f)
                }
                posMs in 0L..fadeMs -> {
                    val progress = posMs.toDouble() / fadeMs.toDouble()
                    (0.5 * (1.0 - cos(PI * progress))).toFloat().coerceIn(0.08f, 1f)
                }
                else -> 1f
            }
        } else 1f

        // Smooth 15s cosine fade-out for sleep countdown or final track/episode stop
        val sleepVol = when {
            deadline != null -> SleepFadeCurve.volumeMultiplier(remaining() ?: Long.MAX_VALUE)
            (sleepEndOfTrack || sleepEpisodesRemaining == 1) && durMs > 20_000L -> {
                SleepFadeCurve.volumeMultiplier((durMs - posMs).coerceAtLeast(0L))
            }
            else -> 1f
        }

        val targetVol = (crossfadeVol * sleepVol).coerceIn(0.02f, 1f)
        if (kotlin.math.abs(engine.volume - targetVol) > 0.012f) {
            engine.volume = targetVol
        }
    }

    override suspend fun setSleepTimer(durationMs: Long?) = onMain {
        require(durationMs == null || durationMs in 1L..86_400_000L)
        if (durationMs != null) {
            sleepEndOfTrack = false
            sleepEpisodesRemaining = 0
        } else {
            engine.volume = 1f
        }
        deadline = durationMs?.let { SystemClock.elapsedRealtime() + it }
        publish()
    }

    override suspend fun setSleepEndOfTrack(enabled: Boolean) = onMain {
        sleepEndOfTrack = enabled
        sleepEpisodesRemaining = if (enabled) 1 else 0
        if (enabled) deadline = null else engine.volume = 1f
        publish()
    }

    override suspend fun setSleepAfterEpisodes(count: Int) = onMain {
        val safe = count.coerceIn(0, 10)
        sleepEpisodesRemaining = safe
        sleepEndOfTrack = safe == 1
        if (safe > 0) deadline = null else engine.volume = 1f
        publish()
    }

    override fun onPlayerError(error: PlaybackException) {
        val cause = generateSequence(error.cause) { it.cause }.filterIsInstance<OnduneException>().firstOrNull()
        val isTransientNetwork = cause == null && (
            generateSequence(error.cause) { it.cause }.any { it is HttpDataSource.HttpDataSourceException } ||
                error.errorCode in setOf(
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                )
            )
        if (isTransientNetwork && transientRetryCount < 2 && queueContext != null && engine.mediaItemCount > 0) {
            val attempt = ++transientRetryCount
            val resumePos = engine.currentPosition.coerceAtLeast(0L)
            val resumeIdx = engine.currentMediaItemIndex.coerceIn(0, engine.mediaItemCount - 1)
            val shouldPlay = engine.playWhenReady
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(800L * attempt)
                if (queueContext != null && engine.mediaItemCount > resumeIdx) {
                    this@MediaPlayer.error = null
                    engine.seekTo(resumeIdx, resumePos)
                    engine.prepare()
                    engine.playWhenReady = shouldPlay
                    publish()
                }
            }
            return
        }
        this.error = cause?.let { PlaybackFailure(it.kind, it.message.orEmpty()) }
            ?: PlaybackFailure(FailureKind.DEVICE, "播放失败 (${error.errorCodeName})")
        publish()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY) {
            transientRetryCount = 0
        }
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        if (oldPosition.mediaItem?.mediaId != newPosition.mediaItem?.mediaId) {
            val previous = oldPosition.mediaItem?.song()
            if (previous != null) save(previous, if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) 0 else oldPosition.positionMs)
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION && (sleepEpisodesRemaining > 0 || sleepEndOfTrack)) {
                val left = if (sleepEpisodesRemaining > 0) sleepEpisodesRemaining - 1 else 0
                sleepEpisodesRemaining = left
                sleepEndOfTrack = left == 1
                if (left <= 0) {
                    engine.pause()
                    engine.volume = 1f
                }
                publish()
            }
        }
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (inProgress && !engine.isPlaying) saveCurrent()
        inProgress = engine.isPlaying
        publish()
    }

    private fun source(song: Song, mock: Boolean): MediaSource {
        val metadata = MediaMetadata.Builder().setTitle(song.title)
            .setArtist(song.artists.joinToString("、") { it.name })
            .setAlbumTitle(song.album?.title)
            .setArtworkUri(song.coverUrl?.let(Uri::parse)).build()
        val item = MediaItem.Builder().setMediaId(song.mid).setTag(song).setMediaMetadata(metadata)
        return if (mock) {
            val clipped = MediaItem.ClippingConfiguration.Builder().setEndPositionMs(song.durationMs).build()
            DefaultMediaSourceFactory(context).createMediaSource(item.setUri("asset:///ondune/mock-clock.ogg")
                .setClippingConfiguration(clipped).build())
        } else {
            val selected = quality
            val factory = DataSource.Factory {
                StreamDataSource(
                    context = context,
                    song = song,
                    quality = selected,
                    resolver = resolver,
                    client = http,
                    streamCache = streamCache,
                    onCacheUpdated = {
                        scope.launch(Dispatchers.IO) {
                            mutableStreamCacheStats.value = streamCache.stats()
                        }
                    },
                    onFallbackResolved = { mid, fallback ->
                        if (fallback != null) {
                            fallbackSourceByMid[mid] = fallback
                        } else {
                            fallbackSourceByMid.remove(mid)
                        }
                        scope.launch { publish() }
                    },
                    onQualityResolved = { mid, actual ->
                        if (actual != null) {
                            resolvedQualityByMid[mid] = actual
                        } else {
                            resolvedQualityByMid.remove(mid)
                        }
                        scope.launch { publish() }
                    },
                )
            }
            ProgressiveMediaSource.Factory(factory).createMediaSource(item.setUri("ondune:///stream/${song.mid}").build())
        }
    }

    private fun publish() {
        val index = if (engine.mediaItemCount > 0) engine.currentMediaItemIndex else -1
        position.value = if (index >= 0) engine.currentPosition.coerceAtLeast(0) else 0L
        val currentSong = engine.currentMediaItem?.song()
        if (currentSong != null && currentSong.mid != lastLufsSongMid) {
            lastLufsSongMid = currentSong.mid
            val targetLufs = if (currentSong.contentKind == ContentKind.MUSIC) {
                OnduneDspAudioProcessor.TARGET_LUFS
            } else {
                OnduneDspAudioProcessor.SPOKEN_TARGET_LUFS
            }
            dspProcessor.setTargetLufs(targetLufs)
            mutableDspTelemetry.value = dspProcessor.telemetry()
        }
        mutableState.value = PlaybackState(
            currentSong, engine.isPlaying, engine.playbackState == Player.STATE_BUFFERING,
            position.value, duration(), queue(), index,
            when (engine.repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                else -> RepeatMode.OFF
            },
            engine.shuffleModeEnabled, quality,
            actualQuality = currentSong?.mid?.let { resolvedQualityByMid[it] },
            speed = engine.playbackParameters.speed, skipSilence = skipSilenceEnabled, sleepRemainingMs = remaining(),
            sleepEndOfTrack = sleepEndOfTrack, sleepEpisodesRemaining = sleepEpisodesRemaining, equalizerPreset = requestedPreset, error = error,
            activeFallbackSource = currentSong?.mid?.let { fallbackSourceByMid[it] },
            crossfadeSeconds = crossfadeSeconds,
            headphoneAutoResume = headphoneAutoResume,
            activeAudioDeviceName = activeDeviceName,
            activeAutoEqId = activeAutoEqId,
            deviceEqMemoryEnabled = deviceEqMemoryEnabled,
            stereoWidth = dspProcessor.currentStereoWidth(),
            bassBoostDb = dspProcessor.currentBassBoostDb(),
            crossfeedEnabled = dspProcessor.isCrossfeedEnabled(),
        )
    }

    private fun duration() = engine.duration.takeUnless { it == C.TIME_UNSET }
        ?: engine.currentMediaItem?.song()?.durationMs ?: 0L

    private fun queue() = List(engine.mediaItemCount) { engine.getMediaItemAt(it).song() }.filterNotNull()
    private fun MediaItem.song() = localConfiguration?.tag as? Song
    private fun remaining() = deadline?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0) }
    private fun saveCurrent() = engine.currentMediaItem?.song()?.let { save(it, engine.currentPosition) }

    private fun save(song: Song, position: Long) {
        if (queueContext == null) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                history.record(song, position)
            } catch (_: android.database.sqlite.SQLiteException) {
                // A local history write must not interrupt playback.
            }
        }
    }

    private fun ensureService() {
        try {
            context.startService(Intent(context, OndunePlaybackService::class.java))
        } catch (_: IllegalStateException) {
            throw OnduneException(FailureKind.DEVICE, "请从音潋前台界面开始播放")
        }
    }

    private suspend fun <T> onMain(block: suspend () -> T): T =
        withContext(Dispatchers.Main.immediate) { commands.withLock { block() } }
}
