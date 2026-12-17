package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.AudiobookProgress
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists per-audiobook / per-podcast listening resume checkpoints and intro/outro skip preferences.
 */
@Singleton
internal class AudiobookProgressStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Mutex()
    private val file: File by lazy { File(context.filesDir, "ondune_audiobook_progress_v1.json") }
    private val serializer = MapSerializer(String.serializer(), AudiobookProgress.serializer())

    private val _progress = MutableStateFlow<Map<String, AudiobookProgress>>(emptyMap())
    val progress: StateFlow<Map<String, AudiobookProgress>> = _progress.asStateFlow()

    init {
        scope.launch { loadFromDisk() }
    }

    private suspend fun loadFromDisk() {
        val loaded = withContext(Dispatchers.IO) {
            if (!file.isFile) return@withContext emptyMap()
            runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyMap())
        }
        lock.withLock { _progress.value = loaded }
    }

    private suspend fun persist(map: Map<String, AudiobookProgress>) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(serializer, map)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(encoded)
        if (!tmp.renameTo(file)) {
            file.writeText(encoded)
            tmp.delete()
        }
    }

    fun get(feedId: String): AudiobookProgress? = _progress.value[feedId]

    suspend fun recordPlayback(
        feedId: String,
        bookTitle: String,
        coverUrl: String?,
        trackMid: String,
        trackTitle: String,
        episodeIndex: Int,
        positionMs: Long,
        durationMs: Long,
    ) {
        if (feedId.isBlank() || trackMid.isBlank()) return
        lock.withLock {
            val prev = _progress.value[feedId]
            val updated = AudiobookProgress(
                feedId = feedId,
                bookTitle = bookTitle.ifBlank { prev?.bookTitle.orEmpty() },
                coverUrl = coverUrl ?: prev?.coverUrl,
                trackMid = trackMid,
                trackTitle = trackTitle,
                episodeIndex = episodeIndex.coerceAtLeast(0),
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                updatedAtMs = System.currentTimeMillis(),
                skipIntroSec = prev?.skipIntroSec ?: 0,
                skipOutroSec = prev?.skipOutroSec ?: 0,
            )
            val next = _progress.value + (feedId to updated)
            _progress.value = next
            persist(next)
        }
    }

    suspend fun setSkip(feedId: String, introSec: Int, outroSec: Int) {
        if (feedId.isBlank()) return
        lock.withLock {
            val prev = _progress.value[feedId] ?: AudiobookProgress(feedId = feedId)
            val updated = prev.copy(
                skipIntroSec = introSec.coerceIn(0, 180),
                skipOutroSec = outroSec.coerceIn(0, 180),
                updatedAtMs = System.currentTimeMillis(),
            )
            val next = _progress.value + (feedId to updated)
            _progress.value = next
            persist(next)
        }
    }

    suspend fun mergeAll(incoming: Map<String, AudiobookProgress>) = lock.withLock {
        if (incoming.isEmpty()) return@withLock
        val merged = OnduneBackupCodec.mergeAudiobookProgress(_progress.value, incoming)
        _progress.value = merged
        persist(merged)
    }
}
