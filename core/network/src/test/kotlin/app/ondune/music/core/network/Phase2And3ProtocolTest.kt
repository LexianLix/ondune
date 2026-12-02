package app.ondune.music.core.network

import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.ContentKind
import app.ondune.music.core.model.PodcastFeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2And3ProtocolTest {

    @Test
    fun rssXmlParserExtractsChannelEpisodesDurationAndShowNotes() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
              <channel>
                <title>音潋电台</title>
                <itunes:author>Ondune FM</itunes:author>
                <itunes:image href="https://example.com/cover.jpg" />
                <description><![CDATA[<p>探索声音美学与无损声学。</p>]]></description>
                <item>
                  <title>EP01 液态玻璃与黑胶声学</title>
                  <guid>ep-001</guid>
                  <itunes:duration>01:02:05</itunes:duration>
                  <enclosure url="https://cdn.example.com/ep01.mp3" type="audio/mpeg" length="123456" />
                  <description><![CDATA[<p>00:00 开场</p><p>12:30 黑胶物理引擎</p>]]></description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val feed = PodcastRssApi.parseRssXml(sampleRss, "https://example.com/feed.xml")
        assertEquals("音潋电台", feed.title)
        assertEquals("Ondune FM", feed.author)
        assertEquals("https://example.com/cover.jpg", feed.coverUrl)
        assertEquals(1, feed.episodes.size)

        val ep = feed.episodes.first()
        assertEquals(AudioSource.PODCAST_RSS, ep.source)
        assertEquals(ContentKind.PODCAST, ep.contentKind)
        assertEquals("https://cdn.example.com/ep01.mp3", ep.streamUrl)
        assertEquals((3600 + 120 + 5) * 1000L, ep.durationMs)

        val chapters = PodcastRssApi.parseChaptersFromShowNotes(ep.showNotes)
        assertEquals(2, chapters.size)
        assertEquals(0L, chapters[0].startMs)
        assertEquals("开场", chapters[0].title)
        assertEquals((12 * 60 + 30) * 1000L, chapters[1].startMs)
        assertEquals("黑胶物理引擎", chapters[1].title)
    }

    @Test
    fun opmlRoundTripPreservesSubscriptionUrls() {
        val feeds = listOf(
            PodcastFeed(id = "p1", title = "声东击西", rssUrl = "https://feeds.example.com/a.xml"),
            PodcastFeed(id = "p2", title = "随机波动 & 声音", rssUrl = "https://feeds.example.com/b.xml"),
        )
        val xml = PodcastRssApi.exportOpml(feeds)
        assertTrue(xml.contains("<opml version=\"2.0\">"))
        val parsed = PodcastRssApi.parseOpml(xml)
        assertEquals(listOf("https://feeds.example.com/a.xml", "https://feeds.example.com/b.xml"), parsed)
    }

    @Test
    fun durationParserHandlesSecondsMinutesAndHours() {
        assertEquals(95_000L, PodcastRssApi.parseDurationMs("95"))
        assertEquals(754_000L, PodcastRssApi.parseDurationMs("12:34"))
        assertEquals(3_723_000L, PodcastRssApi.parseDurationMs("01:02:03"))
    }
}
