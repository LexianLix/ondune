package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.LocalPlaylist
import app.ondune.music.core.model.Playlist
import app.ondune.music.core.model.Song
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
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class LocalPlaylistStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val lock = Mutex()
    private val file: File by lazy { File(context.filesDir, "ondune_local_playlists_v1.json") }

    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    init {
        scope.launch { loadFromDisk() }
    }

    private suspend fun loadFromDisk() {
        val loaded = withContext(Dispatchers.IO) {
            if (!file.isFile) return@withContext emptyList()
            runCatching {
                json.decodeFromString(ListSerializer(LocalPlaylist.serializer()), file.readText())
            }.getOrDefault(emptyList())
        }
        lock.withLock {
            _playlists.value = loaded
        }
    }

    private suspend fun persist(list: List<LocalPlaylist>) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(ListSerializer(LocalPlaylist.serializer()), list)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(encoded)
        if (!tmp.renameTo(file)) {
            file.writeText(encoded)
            tmp.delete()
        }
    }

    suspend fun saveImported(
        title: String,
        source: AudioSource,
        coverUrl: String?,
        description: String,
        songs: List<Song>,
    ): LocalPlaylist = lock.withLock {
        val item = LocalPlaylist(
            id = "$PREFIX${UUID.randomUUID().toString().replace("-", "").take(12)}",
            title = title.ifBlank { "${source.label}导入歌单" },
            source = source,
            coverUrl = coverUrl ?: songs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
            description = description,
            songs = songs,
            createdAtMs = System.currentTimeMillis(),
        )
        val updated = listOf(item) + _playlists.value
        _playlists.value = updated
        persist(updated)
        item
    }

    suspend fun createLocal(title: String): LocalPlaylist =
        saveImported(title = title, source = AudioSource.LOCAL, coverUrl = null, description = "Ondune 跨平台混源歌单", songs = emptyList())

    suspend fun delete(id: String): Boolean = lock.withLock {
        val current = _playlists.value
        val updated = current.filterNot { it.id == id }
        if (updated.size == current.size) return@withLock false
        _playlists.value = updated
        persist(updated)
        true
    }

    suspend fun addSongs(id: String, songs: List<Song>): Boolean = lock.withLock {
        val current = _playlists.value
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return@withLock false
        val target = current[idx]
        val existingMids = target.songs.mapTo(HashSet()) { it.mid }
        val toAdd = songs.filter { existingMids.add(it.mid) }
        val merged = target.songs + toAdd
        val updatedItem = target.copy(
            songs = merged,
            coverUrl = target.coverUrl ?: merged.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
        )
        val updated = current.toMutableList().apply { this[idx] = updatedItem }
        _playlists.value = updated
        persist(updated)
        true
    }

    suspend fun removeSongs(id: String, songMids: Set<String>): Boolean = lock.withLock {
        val current = _playlists.value
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return@withLock false
        val target = current[idx]
        val updatedItem = target.copy(songs = target.songs.filterNot { it.mid in songMids })
        val updated = current.toMutableList().apply { this[idx] = updatedItem }
        _playlists.value = updated
        persist(updated)
        true
    }

    fun songsOf(id: String): List<Song> = _playlists.value.firstOrNull { it.id == id }?.songs.orEmpty()

    fun asPlaylists(): List<Playlist> = _playlists.value.map { it.toPlaylist() }

    suspend fun mergeAll(incoming: List<LocalPlaylist>) = lock.withLock {
        if (incoming.isEmpty()) return@withLock
        val merged = OnduneBackupCodec.mergePlaylists(_playlists.value, incoming)
        _playlists.value = merged
        persist(merged)
    }

    companion object {
        const val PREFIX = "local_pl_"
        fun isLocalPlaylistId(id: String): Boolean = id.startsWith(PREFIX)
    }
}
