package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.PodcastFeed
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
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class PodcastSubscriptionStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val lock = Mutex()
    private val file: File by lazy { File(context.filesDir, "ondune_podcasts_v1.json") }

    private val _feeds = MutableStateFlow<List<PodcastFeed>>(emptyList())
    val feeds: StateFlow<List<PodcastFeed>> = _feeds.asStateFlow()

    init {
        scope.launch { loadFromDisk() }
    }

    private suspend fun loadFromDisk() {
        val loaded = withContext(Dispatchers.IO) {
            if (!file.isFile) return@withContext emptyList()
            runCatching {
                json.decodeFromString(ListSerializer(PodcastFeed.serializer()), file.readText())
            }.getOrDefault(emptyList())
        }
        lock.withLock { _feeds.value = loaded }
    }

    private suspend fun persist(list: List<PodcastFeed>) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(ListSerializer(PodcastFeed.serializer()), list)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(encoded)
        if (!tmp.renameTo(file)) {
            file.writeText(encoded)
            tmp.delete()
        }
    }

    suspend fun upsert(feed: PodcastFeed): PodcastFeed = lock.withLock {
        val filtered = _feeds.value.filterNot { it.id == feed.id || (feed.rssUrl.isNotBlank() && it.rssUrl == feed.rssUrl) }
        val updated = listOf(feed) + filtered
        _feeds.value = updated
        persist(updated)
        feed
    }

    suspend fun remove(id: String): Boolean = lock.withLock {
        val current = _feeds.value
        val updated = current.filterNot { it.id == id }
        if (updated.size == current.size) return@withLock false
        _feeds.value = updated
        persist(updated)
        true
    }

    fun findById(id: String): PodcastFeed? = _feeds.value.firstOrNull { it.id == id }

    suspend fun mergeAll(incoming: List<PodcastFeed>) = lock.withLock {
        if (incoming.isEmpty()) return@withLock
        val merged = OnduneBackupCodec.mergePodcasts(_feeds.value, incoming)
        _feeds.value = merged
        persist(merged)
    }
}
