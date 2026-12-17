package app.ondune.music.core.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import app.ondune.music.core.model.Album
import app.ondune.music.core.model.Artist
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.Song
import app.ondune.music.core.model.VipType
import app.ondune.music.core.network.Lyrics
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local Lossless Audio Scanner backed by Android MediaStore.
 * Scans FLAC / ALAC / WAV / MP3 / M4A / OGG files on device and parses sibling .lrc lyrics if present.
 */
@Singleton
internal class LocalAudioScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    suspend fun scan(): List<Song> = withContext(Dispatchers.IO) {
        _scanning.value = true
        try {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                add(MediaStore.Audio.Media.DATA)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    add(MediaStore.Audio.Media.BITRATE)
                }
            }.toTypedArray()

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

            val found = mutableListOf<Song>()
            runCatching {
                context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                    } else -1

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                        val displayName = cursor.getString(nameCol).orEmpty()
                        val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }
                        if (title.isBlank()) continue
                        val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                        val artistName = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", true)) "本地歌手" else rawArtist
                        val rawAlbum = cursor.getString(albumCol).orEmpty().trim()
                        val albumName = if (rawAlbum.isBlank() || rawAlbum.equals("<unknown>", true)) "本地曲库" else rawAlbum
                        val albumId = cursor.getLong(albumIdCol)
                        val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
                        val mime = cursor.getString(mimeCol).orEmpty().lowercase()
                        val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                        val bitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0

                        val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                        val artUri = if (albumId > 0L) {
                            ContentUris.withAppendedId(ALBUM_ART_URI, albumId).toString()
                        } else null

                        val ext = displayName.substringAfterLast('.', "").lowercase()
                        val isLossless = ext in setOf("flac", "alac", "wav", "aiff", "ape", "dsf") ||
                            mime.contains("flac") || mime.contains("wav") || mime.contains("alac")
                        val qualities = buildSet {
                            add(AudioQuality.STANDARD_128)
                            if (isLossless || bitrateBps >= 256_000) add(AudioQuality.HQ_320)
                            if (isLossless) add(AudioQuality.SQ_FLAC)
                            if (isLossless && bitrateBps >= 1_500_000) add(AudioQuality.HIRES)
                        }
                        val formatBadge = buildString {
                            if (ext.isNotBlank()) append(ext.uppercase())
                            if (bitrateBps >= 1000) {
                                if (isNotEmpty()) append(" · ")
                                append("${bitrateBps / 1000}kbps")
                            }
                        }
                        val artists = listOf(Artist("${PREFIX}ar_${artistName.hashCode()}", artistName, source = AudioSource.LOCAL))
                        found += Song(
                            mid = "$PREFIX$id",
                            id = id,
                            title = title,
                            subtitle = formatBadge,
                            artists = artists,
                            album = Album("${PREFIX}al_$albumId", albumName, artists, artUri, AudioSource.LOCAL),
                            coverUrl = artUri,
                            durationMs = durationMs,
                            availableQualities = qualities,
                            vipType = VipType.NONE,
                            mediaMid = filePath.ifBlank { contentUri.toString() },
                            source = AudioSource.LOCAL,
                            streamUrl = contentUri.toString(),
                        )
                    }
                }
            }
            _songs.value = found
            found
        } finally {
            _scanning.value = false
        }
    }

    fun replaceSongs(updated: List<Song>) {
        _songs.value = updated
    }

    /**
     * Reads sibling .lrc file alongside a local audio file when present.
     */
    fun readSiblingLyrics(song: Song): LyricData? {
        val path = song.mediaMid
        if (path.isBlank() || path.startsWith("content://")) return null
        val audioFile = File(path)
        if (!audioFile.isFile) return null
        val lrcFile = File(audioFile.parentFile, audioFile.nameWithoutExtension + ".lrc")
        if (!lrcFile.isFile || lrcFile.length() > 512 * 1024L) return null
        val content = runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val parsed = Lyrics.parse(content)
        return if (parsed.isNotEmpty()) LyricData(parsed) else null
    }

    companion object {
        const val PREFIX = "local_"
        private val ALBUM_ART_URI: Uri = Uri.parse("content://media/external/audio/albumart")
        fun isLocalId(id: String): Boolean = id.startsWith(PREFIX)
    }
}
