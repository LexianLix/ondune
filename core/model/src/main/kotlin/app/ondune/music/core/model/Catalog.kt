package app.ondune.music.core.model

import kotlinx.serialization.Serializable

enum class AudioQuality { STANDARD_128, HQ_320, SQ_FLAC, HIRES, MASTER }
enum class VipType { NONE, VIP, PURCHASE, UNKNOWN }
enum class SearchType { SONG, ALBUM, ARTIST, PLAYLIST, LYRIC }
enum class Shelf { DAILY, RADAR, FEATURED, NEW_SONGS, NEW_ALBUMS, CHARTS }

@Serializable
enum class AudioSource(val id: String, val label: String, val badge: String) {
    QQ_MUSIC("qq", "QQ 音乐", "QQ"),
    NETEASE("netease", "网易云音乐", "网易云"),
    KUGOU("kugou", "酷狗音乐", "酷狗"),
    KUWO("kuwo", "酷我音乐", "酷我"),
    XIMALAYA("ximalaya", "喜马拉雅", "喜马拉雅"),
    PODCAST_RSS("rss", "播客 RSS", "播客"),
    SUBSONIC("subsonic", "私有云", "私有云"),
    LOCAL("local", "本地无损", "本地"),
}

@Serializable
enum class ContentKind { MUSIC, PODCAST, AUDIOBOOK }

@Serializable
data class Artist(
    val mid: String,
    val name: String,
    val coverUrl: String? = null,
    val source: AudioSource = AudioSource.QQ_MUSIC,
)
@Serializable
data class Album(
    val mid: String,
    val title: String,
    val artists: List<Artist> = emptyList(),
    val coverUrl: String? = null,
    val source: AudioSource = AudioSource.QQ_MUSIC,
)
@Serializable
data class Song(
    val mid: String,
    val id: Long,
    val title: String,
    val subtitle: String = "",
    val artists: List<Artist> = emptyList(),
    val album: Album? = null,
    val coverUrl: String? = album?.coverUrl,
    val durationMs: Long = 0,
    val availableQualities: Set<AudioQuality> = setOf(AudioQuality.STANDARD_128),
    val isLiked: Boolean = false,
    val vipType: VipType = VipType.UNKNOWN,
    val mediaMid: String = mid,
    val sourceType: Int = 0,
    val source: AudioSource = AudioSource.QQ_MUSIC,
    val contentKind: ContentKind = ContentKind.MUSIC,
    val streamUrl: String? = null,
    val showNotes: String = "",
    val publishedAtMs: Long = 0L,
    val feedId: String? = null,
)
data class Playlist(
    val id: String,
    val title: String,
    val coverUrl: String? = null,
    val description: String = "",
    val trackCount: Int = 0,
    val isOwned: Boolean = false,
    val isCollected: Boolean = false,
    val directoryId: Long? = null,
    val source: AudioSource = AudioSource.QQ_MUSIC,
)

@Serializable
data class LocalPlaylist(
    val id: String,
    val title: String,
    val source: AudioSource = AudioSource.LOCAL,
    val coverUrl: String? = null,
    val description: String = "",
    val songs: List<Song> = emptyList(),
    val createdAtMs: Long = 0L,
) {
    fun toPlaylist() = Playlist(
        id = id,
        title = title,
        coverUrl = coverUrl ?: songs.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
        description = description,
        trackCount = songs.size,
        isOwned = true,
        isCollected = false,
        source = source,
    )
}

@Serializable
data class PodcastFeed(
    val id: String,
    val title: String,
    val author: String = "",
    val coverUrl: String? = null,
    val description: String = "",
    val rssUrl: String = "",
    val source: AudioSource = AudioSource.PODCAST_RSS,
    val contentKind: ContentKind = ContentKind.PODCAST,
    val episodes: List<Song> = emptyList(),
    val updatedAtMs: Long = 0L,
)

data class PodcastDirectoryItem(
    val id: String,
    val title: String,
    val author: String,
    val coverUrl: String? = null,
    val feedUrl: String,
    val genre: String = "",
    val source: AudioSource = AudioSource.PODCAST_RSS,
)

data class ChapterMarker(
    val title: String,
    val startMs: Long,
)

data class TranscriptSegment(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Serializable
data class AudiobookProgress(
    val feedId: String,
    val bookTitle: String = "",
    val coverUrl: String? = null,
    val trackMid: String = "",
    val trackTitle: String = "",
    val episodeIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val skipIntroSec: Int = 0,
    val skipOutroSec: Int = 0,
)

data class AudiobookChapterPage(
    val feed: PodcastFeed,
    val episodes: List<Song>,
    val totalCount: Int,
    val page: Int,
    val hasMore: Boolean,
)
data class UserProfile(val id: String, val name: String, val avatarUrl: String? = null)
data class Comment(
    val id: String,
    val author: UserProfile,
    val text: String,
    val publishedAtMs: Long,
    val likeCount: Int = 0,
)
data class SearchSuggestion(val text: String, val type: SearchType? = null)
data class Page<T>(val items: List<T>, val nextPage: Int? = null)
data class SearchResult(
    val type: SearchType,
    val page: Int,
    val nextPage: Int? = null,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val lyricHits: List<LyricHit> = emptyList(),
)
data class LyricHit(val song: Song, val excerpt: String)
data class Chart(val id: String, val title: String, val coverUrl: String? = null)
data class ArtistDetails(val artist: Artist, val songs: List<Song>, val albums: List<Album>)
data class PlaylistCategory(val id: String, val title: String)

data class HomeFeed(
    val daily: List<Song> = emptyList(),
    val radar: List<Song> = emptyList(),
    val featured: List<Playlist> = emptyList(),
    val newSongs: List<Song> = emptyList(),
    val newAlbums: List<Album> = emptyList(),
    val charts: List<Chart> = emptyList(),
    val unavailable: Set<Shelf> = emptySet(),
)
