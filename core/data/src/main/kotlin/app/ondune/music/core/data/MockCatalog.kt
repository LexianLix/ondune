package app.ondune.music.core.data

import app.ondune.music.core.model.*
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class MockCatalog @Inject constructor() {
    private fun cover(index: Int) = "file:///android_asset/ondune/cover-${index % 4}.jpg"
    val artists = listOf("泊岸", "沈遥", "南方集", "Lumen").mapIndexed { index, title ->
        Artist("mock-artist-$index", title, cover(index))
    }
    val albums = listOf("水下来信", "日落之前", "岛屿信号", "Polar Light").mapIndexed { index, title ->
        Album("mock-album-$index", title, listOf(artists[index]), cover(index))
    }
    private val titles = listOf(
        "回潮", "雾从海面升起", "群岛失眠", "Afterglow", "沿着留声机散步", "越过蓝色",
        "给旧日的信", "第二个月亮", "雪线", "风过长堤", "远处回响", "静水湾",
        "夜轮渡", "所有光的方向", "将冬夜收好", "Half a Signal", "微亮之前", "向海的窗",
        "暗河", "空白航线", "青苔与砂砾", "隔岸的灯", "凌晨五点的海", "Blue Longitude",
        "候鸟经过", "云层底下", "再见夏末", "长声", "无人车站", "潮退之后",
    )
    val songs = titles.mapIndexed { i, title ->
        Song("mock-song-$i", 10_000L + i, title, artists = listOf(artists[i % 4]), album = albums[i % 4],
            durationMs = 168_000L + i * 1200, availableQualities = AudioQuality.entries.toSet(), vipType = VipType.NONE)
    }
    val charts = listOf("音潋流行榜", "深夜电台", "岛屿新声").mapIndexed { i, name -> Chart("mock-chart-$i", name, cover(i)) }
    val categories = listOf(PlaylistCategory("mock-all", "全部"), PlaylistCategory("mock-night", "深夜"))
    val recommendations = listOf(
        Playlist("mock-feature-0", "夜风刚好", cover(0), "留给深夜和静水的歌", 12),
        Playlist("mock-feature-1", "太阳落进海里", cover(1), "从落日听到潮水", 18),
        Playlist("mock-feature-2", "岛屿来信", cover(2), "在群岛之间往返", 16),
    )
    private val liked = mutableSetOf(songs[0].mid, songs[4].mid, songs[8].mid)
    private val owned = LinkedHashMap<String, Pair<Playlist, List<Song>>>()
    private val collected = linkedSetOf(recommendations[0].id)

    fun home() = HomeFeed(songs.map(::withLikes), songs.shuffled().take(12).map(::withLikes),
        recommendations, songs.takeLast(12).map(::withLikes), albums, charts)

    fun lyrics(): LyricData {
        val verses = listOf(
            "潮", "水", "推", "来", "一", "封", "信",
            "我", "在", "灯", "下", "慢", "慢", "读",
            "风", "把", "地", "平", "线", "吹", "亮",
            "海", "替", "我", "留", "住", "回", "声",
        ).chunked(7)
        val translation = listOf("The tide brings in a letter", "I read it slowly by the lamp",
            "Wind lights up the horizon", "The sea keeps the echo for me")
        val roman = listOf("cháo shuǐ tuī lái yì fēng xìn", "wǒ zài dēng xià màn màn dú",
            "fēng bǎ dì píng xiàn chuī liàng", "hǎi tì wǒ liú zhù huí shēng")
        return LyricData(List(24) { line ->
            val verse = line % verses.size
            val start = 4_500L + line * 5800
            val words = verses[verse].mapIndexed { i, word ->
                val begin = start + i * 670
                LyricWord(word, begin, begin + 670)
            }
            LyricLine(words.joinToString("") { it.text }, start, words.last().endMs, words, translation[verse], roman[verse])
        })
    }

    fun comments(song: Song): List<Comment> = List(34) { index ->
        val phrases = listOf("耳机里听到潮水的感觉。", "很喜欢这段留白。", "适合一个人走夜路。", "副歌的和声真好听。")
        Comment("mock-comment-$index", UserProfile("mock-user-$index", "听众 ${index + 1}", cover(index)),
            phrases[index % phrases.size], 1_755_600_000_000L - index * 3_600_000, 34 - index + (song.id % 7).toInt())
    }

    @Synchronized fun withLikes(song: Song) = song.copy(isLiked = song.mid in liked)
    @Synchronized fun likedSongs() = songs.filter { it.mid in liked }.map(::withLikes)
    @Synchronized fun setLiked(song: Song, value: Boolean) {
        if (value) liked.add(song.mid) else liked.remove(song.mid)
    }

    @Synchronized fun ownPlaylists() = owned.values.map { (playlist, tracks) -> playlist.copy(trackCount = tracks.size) }
    @Synchronized fun collectedPlaylists() = recommendations.filter { it.id in collected }.map { it.copy(isCollected = true) }
    @Synchronized fun create(title: String): Playlist {
        require(title.isNotBlank() && title.length <= 100)
        val playlist = Playlist("mock-owned-${UUID.randomUUID()}", title, cover(3), isOwned = true)
        owned[playlist.id] = playlist to emptyList()
        return playlist
    }

    @Synchronized fun delete(id: String) {
        if (owned.remove(id) == null) fail(FailureKind.UNAVAILABLE, "模拟歌单不存在")
    }

    @Synchronized fun edit(id: String, tracks: List<Song>, add: Boolean) {
        val (playlist, previous) = owned[id] ?: fail(FailureKind.UNAVAILABLE, "模拟歌单不存在")
        val updated = if (add) (previous + tracks).distinctBy { it.mid } else previous.filterNot { row ->
            tracks.any { it.mid == row.mid }
        }
        owned[id] = playlist to updated
    }

    @Synchronized fun setCollected(id: String, value: Boolean) {
        if (recommendations.none { it.id == id }) fail(FailureKind.UNAVAILABLE, "模拟歌单不存在")
        if (value) collected.add(id) else collected.remove(id)
    }

    @Synchronized fun playlistSongs(id: String): List<Song> {
        val index = recommendations.indexOfFirst { it.id == id }
        val tracks = owned[id]?.second ?: recommendations.getOrNull(index)?.let { songs.drop(index).take(it.trackCount) }
            ?: fail(FailureKind.UNAVAILABLE, "模拟歌单不存在")
        return tracks.map(::withLikes)
    }

    fun search(query: String, type: SearchType, page: Int, size: Int): SearchResult {
        fun matches(title: String) = query.isNotBlank() && title.contains(query.trim(), ignoreCase = true)
        return when (type) {
            SearchType.SONG -> songs.filter { matches(it.title) || it.artists.any { artist -> matches(artist.name) } }
                .map(::withLikes).slice(page, size).let { SearchResult(type, page, it.nextPage, songs = it.items) }
            SearchType.ALBUM -> albums.filter { matches(it.title) }.slice(page, size)
                .let { SearchResult(type, page, it.nextPage, albums = it.items) }
            SearchType.ARTIST -> artists.filter { matches(it.name) }.slice(page, size)
                .let { SearchResult(type, page, it.nextPage, artists = it.items) }
            SearchType.PLAYLIST -> (recommendations + ownPlaylists()).filter { matches(it.title) }.slice(page, size)
                .let { SearchResult(type, page, it.nextPage, playlists = it.items) }
            SearchType.LYRIC -> {
                val line = lyrics().lines.firstOrNull { matches(it.text) }
                songs.mapNotNull { song -> line?.let { LyricHit(withLikes(song), it.text) } }.slice(page, size)
                    .let { SearchResult(type, page, it.nextPage, lyricHits = it.items) }
            }
        }
    }
}
