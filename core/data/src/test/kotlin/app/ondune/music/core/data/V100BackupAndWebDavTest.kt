package app.ondune.music.core.data

import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.AudiobookProgress
import app.ondune.music.core.model.LocalPlaylist
import app.ondune.music.core.model.PodcastFeed
import app.ondune.music.core.model.Song
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V100BackupAndWebDavTest {

    @Test
    fun backupCodecRoundTripAndZeroLossMergeWorkCleanly() {
        val song1 = Song(mid = "s1", id = 1L, title = "晴天")
        val song2 = Song(mid = "s2", id = 2L, title = "夜曲")
        val pl1 = LocalPlaylist(id = "local_pl_1", title = "深夜歌单", songs = listOf(song1))
        val pl1Updated = LocalPlaylist(id = "local_pl_1", title = "深夜歌单", songs = listOf(song1, song2))
        val pl2 = LocalPlaylist(id = "local_pl_2", title = "跑步歌单", songs = listOf(song2))

        val feed1 = PodcastFeed(id = "pod_1", title = "科技漫谈", rssUrl = "https://example.com/rss1.xml")
        val feed1Dup = PodcastFeed(id = "pod_1_other", title = "科技漫谈副本", rssUrl = "https://example.com/rss1.xml")
        val feed2 = PodcastFeed(id = "pod_2", title = "故事FM", rssUrl = "https://example.com/rss2.xml")

        val progOld = AudiobookProgress(feedId = "xm_1", bookTitle = "三体", positionMs = 12_000L, updatedAtMs = 100L)
        val progNew = AudiobookProgress(feedId = "xm_1", bookTitle = "三体", positionMs = 45_000L, updatedAtMs = 200L)

        val bundle = OnduneBackupBundle(
            appVersion = "1.0.0",
            exportedAtMs = 1_700_000_000_000L,
            localPlaylists = listOf(pl1Updated, pl2),
            podcastFeeds = listOf(feed1, feed2),
            audiobookProgress = mapOf("xm_1" to progNew),
            lyricOffsets = mapOf("s1" to 400L),
            dspPrefs = mapOf("dsp_leveling" to "B:true"),
            deviceEqProfilesJson = """{"bt:xm5":{"deviceKey":"bt:xm5","deviceName":"XM5"}}""",
            uiPrefs = mapOf("theme" to "S:DARK"),
        )

        val encoded = OnduneBackupCodec.encode(bundle)
        val decoded = OnduneBackupCodec.decode(encoded)
        assertEquals(bundle, decoded)

        val mergedPl = OnduneBackupCodec.mergePlaylists(listOf(pl1), listOf(pl1Updated, pl2))
        assertEquals(2, mergedPl.size)
        assertEquals(2, mergedPl.first { it.id == "local_pl_1" }.songs.size)

        val mergedPods = OnduneBackupCodec.mergePodcasts(listOf(feed1), listOf(feed1Dup, feed2))
        assertEquals(2, mergedPods.size)

        val mergedProg = OnduneBackupCodec.mergeAudiobookProgress(mapOf("xm_1" to progOld), mapOf("xm_1" to progNew))
        assertEquals(45_000L, mergedProg["xm_1"]?.positionMs)
    }

    @Test
    fun webDavSyncClientResolvesUrlsAndAuthHeadersCorrectly() {
        val client = WebDavSyncClient(OkHttpClient())
        val cfg = WebDavConfig(
            serverUrl = "https://dav.jianguoyun.com/dav///",
            username = "user@example.com",
            password = "app-secret-password",
            remotePath = "/Ondune/ondune-backup.ondune",
        )
        assertTrue(cfg.isConfigured)
        assertEquals("https://dav.jianguoyun.com/dav/Ondune/ondune-backup.ondune", client.resolveTargetUrl(cfg))
        assertEquals("https://dav.jianguoyun.com/dav/Ondune", client.resolveParentDirUrl(cfg))
        assertTrue(client.authHeader(cfg).startsWith("Basic "))
    }
}
