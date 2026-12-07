package app.ondune.music.core.player

import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.PlaybackState
import app.ondune.music.core.model.RepeatMode
import app.ondune.music.core.model.Song
import kotlinx.coroutines.flow.StateFlow

data class EqualizerPreset(val id: Int, val name: String)

interface PlayerController {
    val state: StateFlow<PlaybackState>
    val positionMs: StateFlow<Long>
    val dspTelemetry: StateFlow<DspTelemetry>
    val audioEnergy: StateFlow<Float>
    val customEqGains: StateFlow<List<Float>>
    suspend fun playQueue(songs: List<Song>, startIndex: Int = 0, resume: Boolean = true)
    suspend fun play()
    suspend fun pause()
    suspend fun seekTo(positionMs: Long)
    suspend fun seekBy(deltaMs: Long)
    suspend fun skipNext()
    suspend fun skipPrevious()
    suspend fun seekToQueueIndex(index: Int)
    suspend fun playNext(song: Song)
    suspend fun moveQueueItem(from: Int, to: Int)
    suspend fun removeQueueItem(index: Int)
    suspend fun setRepeat(mode: RepeatMode)
    suspend fun setShuffle(enabled: Boolean)
    suspend fun setQuality(quality: AudioQuality)
    suspend fun setSpeed(speed: Float)
    suspend fun setSkipSilence(enabled: Boolean)
    suspend fun equalizerPresets(): List<EqualizerPreset>
    suspend fun setEqualizerPreset(id: Int?)
    suspend fun setCustomEqualizerGains(gainsDb: List<Float>)
    suspend fun setLoudnessLeveling(enabled: Boolean)
    suspend fun setCrossfadeSeconds(seconds: Int)
    suspend fun setHeadphoneAutoResume(enabled: Boolean)
    suspend fun setSleepTimer(durationMs: Long?)
    suspend fun setSleepEndOfTrack(enabled: Boolean)
    suspend fun setSleepAfterEpisodes(count: Int)
}
