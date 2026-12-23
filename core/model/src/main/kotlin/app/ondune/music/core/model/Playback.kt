package app.ondune.music.core.model

data class LyricData(val lines: List<LyricLine>, val isWordByWord: Boolean = lines.any { it.isWordByWord })
data class LyricLine(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val words: List<LyricWord> = emptyList(),
    val translation: String? = null,
    val romanization: String? = null,
    val isWordByWord: Boolean = words.isNotEmpty(),
)
data class LyricWord(val text: String, val startMs: Long, val endMs: Long)

enum class RepeatMode { OFF, ONE, ALL }

data class PlaybackState(
    val song: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<Song> = emptyList(),
    val queueIndex: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffle: Boolean = false,
    val quality: AudioQuality = AudioQuality.STANDARD_128,
    val actualQuality: AudioQuality? = null,
    val speed: Float = 1f,
    val skipSilence: Boolean = false,
    val sleepRemainingMs: Long? = null,
    val sleepEndOfTrack: Boolean = false,
    val sleepEpisodesRemaining: Int = 0,
    val equalizerPreset: Int? = null,
    val error: PlaybackFailure? = null,
    val activeFallbackSource: AudioSource? = null,
    val crossfadeSeconds: Int = 0,
    val headphoneAutoResume: Boolean = false,
    val activeAudioDeviceName: String = "扬声器",
    val activeAutoEqId: String? = null,
    val deviceEqMemoryEnabled: Boolean = true,
    val stereoWidth: Float = 1.0f,
    val bassBoostDb: Float = 0f,
    val crossfeedEnabled: Boolean = false,
)

data class PlaybackFailure(val kind: FailureKind, val detail: String)
enum class FailureKind { NETWORK, SIGN_IN_REQUIRED, SESSION_EXPIRED, FORBIDDEN, UNAVAILABLE, INVALID_RESPONSE, DEVICE }

class OnduneException(val kind: FailureKind, message: String) : Exception(message)
