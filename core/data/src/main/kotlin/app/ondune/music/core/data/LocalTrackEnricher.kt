package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.SearchType
import app.ondune.music.core.model.Song
import app.ondune.music.core.network.Lyrics
import app.ondune.music.core.network.NetEaseApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class LocalTrackEnrichment(
    val coverUrl: String? = null,
    val matchedArtist: String? = null,
    val matchedAlbum: String? = null,
    val remoteSongId: Long? = null,
)

/**
 * Automatically enriches local FLAC/MP3/WAV tracks with online high-resolution cover art
 * and cached synchronized LRC lyrics so local files look and play like streaming tracks even offline.
 */
@Singleton
internal class LocalTrackEnricher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val netEaseApi: NetEaseApi,
    private val remoteCatalog: RemoteCatalog,
    private val multiAccount: MultiPlatformAccountHub,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val serializer = MapSerializer(String.serializer(), LocalTrackEnrichment.serializer())
    private val lock = Mutex()
    private val metaFile: File by lazy { File(context.filesDir, "ondune_local_enrichment_v1.json") }
    private val lyricsDir: File by lazy { File(context.filesDir, "local_lyrics").apply { mkdirs() } }

    @Volatile
    private var cache: Map<String, LocalTrackEnrichment> = loadSync()

    private fun loadSync(): Map<String, LocalTrackEnrichment> {
        if (!metaFile.isFile) return emptyMap()
        return runCatching { json.decodeFromString(serializer, metaFile.readText()) }.getOrDefault(emptyMap())
    }

    private suspend fun persist(map: Map<String, LocalTrackEnrichment>) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(serializer, map)
        val tmp = File(metaFile.parentFile, "${metaFile.name}.tmp")
        tmp.writeText(encoded)
        if (!tmp.renameTo(metaFile)) {
            metaFile.writeText(encoded)
            tmp.delete()
        }
    }

    fun applyCachedEnrichment(songs: List<Song>): List<Song> {
        val snapshot = cache
        if (snapshot.isEmpty()) return songs
        return songs.map { song ->
            val extra = snapshot[song.mid] ?: return@map song
            val mergedCover = extra.coverUrl?.takeIf { it.isNotBlank() } ?: song.coverUrl
            val mergedAlbum = song.album?.let { alb ->
                if (!extra.matchedAlbum.isNullOrBlank() && alb.title == "本地曲库") {
                    alb.copy(title = extra.matchedAlbum, coverUrl = mergedCover)
                } else {
                    alb.copy(coverUrl = mergedCover)
                }
            }
            song.copy(coverUrl = mergedCover, album = mergedAlbum)
        }
    }

    fun readCachedLyrics(mid: String): LyricData? {
        val file = lyricFile(mid)
        if (!file.isFile || file.length() <= 0L) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val lines = Lyrics.parse(text)
        return if (lines.isNotEmpty()) LyricData(lines) else null
    }

    fun saveCachedLyrics(mid: String, data: LyricData) {
        if (data.lines.isEmpty()) return
        runCatching {
            val lrc = buildString {
                for (line in data.lines) {
                    val m = line.startMs / 60_000
                    val s = (line.startMs % 60_000) / 1000
                    val cs = (line.startMs % 1000) / 10
                    append("[%02d:%02d.%02d]%s\n".format(m, s, cs, line.text))
                }
            }
            lyricFile(mid).writeText(lrc, Charsets.UTF_8)
        }
    }

    suspend fun enrichTracks(songs: List<Song>, maxBatch: Int = 35): Pair<Int, List<Song>> = withContext(Dispatchers.IO) {
        val cookie = multiAccount.currentNetEaseCookie()
        var enrichedCount = 0
        val updatedMap = lock.withLock { cache.toMutableMap() }

        val candidates = songs.filter { it.source == AudioSource.LOCAL }.take(maxBatch)
        for (song in candidates) {
            val existing = updatedMap[song.mid]
            if (existing?.coverUrl?.isNotBlank() == true && readCachedLyrics(song.mid) != null) {
                continue
            }
            val cleanArtist = song.artists.firstOrNull()?.name
                ?.takeUnless { it == "本地歌手" || it.equals("<unknown>", true) }
                .orEmpty()
            val query = "${song.title} $cleanArtist".trim()
            if (query.isBlank()) continue

            val neMatch = runCatching {
                netEaseApi.search(query, SearchType.SONG, 1, 1, cookie).songs.firstOrNull()
            }.getOrNull()

            val fallbackMatch = if (neMatch == null) {
                runCatching { remoteCatalog.search(query, SearchType.SONG, 1, 1).songs.firstOrNull() }.getOrNull()
            } else null

            val hit = neMatch ?: fallbackMatch ?: continue
            val cover = hit.coverUrl?.takeIf { it.isNotBlank() } ?: hit.album?.coverUrl
            val neId = if (neMatch != null) (NetEaseApi.parseId(neMatch.mid) ?: neMatch.id) else null

            if (neId != null && readCachedLyrics(song.mid) == null) {
                val lrcData = runCatching { netEaseApi.lyrics(neId, cookie) }.getOrNull()
                if (lrcData != null && lrcData.lines.isNotEmpty()) {
                    saveCachedLyrics(song.mid, lrcData)
                }
            } else if (fallbackMatch != null && readCachedLyrics(song.mid) == null) {
                val lrcData = runCatching { remoteCatalog.lyrics(fallbackMatch) }.getOrNull()
                if (lrcData != null && lrcData.lines.isNotEmpty()) {
                    saveCachedLyrics(song.mid, lrcData)
                }
            }

            updatedMap[song.mid] = LocalTrackEnrichment(
                coverUrl = cover ?: existing?.coverUrl,
                matchedArtist = hit.artists.firstOrNull()?.name ?: existing?.matchedArtist,
                matchedAlbum = hit.album?.title ?: existing?.matchedAlbum,
                remoteSongId = neId ?: existing?.remoteSongId,
            )
            enrichedCount++
        }

        if (enrichedCount > 0) {
            lock.withLock {
                cache = updatedMap.toMap()
                persist(cache)
            }
        }
        enrichedCount to applyCachedEnrichment(songs)
    }

    private fun lyricFile(mid: String): File {
        val safe = mid.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(lyricsDir, "$safe.lrc")
    }
}
