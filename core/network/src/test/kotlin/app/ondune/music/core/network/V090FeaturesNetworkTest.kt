package app.ondune.music.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V090FeaturesNetworkTest {

    @Test
    fun subsonicUrlNormalizationAndSaltedMd5() {
        assertEquals("https://music.example.com", SubsonicApi.normalizeServerUrl("music.example.com/"))
        assertEquals("http://192.168.1.5:4533", SubsonicApi.normalizeServerUrl("http://192.168.1.5:4533/"))
        assertNull(SubsonicApi.normalizeServerUrl("   "))
        // Standard MD5("sesamec19b2d") verification
        val md5 = SubsonicApi.md5Hex("sesamec19b2d")
        assertEquals(32, md5.length)
        assertEquals("26719a1196d2a940705a59634eb18eab", md5)
    }

    @Test
    fun subsonicPingAndRandomSongsViaMockServer() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setBody(
                """{"subsonic-response":{"status":"ok","version":"1.16.1","type":"navidrome","serverVersion":"0.53.3"}}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"subsonic-response":{"status":"ok","randomSongs":{"song":[{"id":"s1","title":"晴天","artist":"周杰伦","album":"叶惠美","duration":269,"suffix":"flac","bitRate":980,"coverArt":"c1"}]}}}"""
            )
        )
        server.start()
        try {
            val api = SubsonicApi(OkHttpClient())
            val session = api.ping(server.url("/").toString(), "alex", "secret")
            assertTrue(session.displayName.contains("navidrome", ignoreCase = true))
            val songs = api.randomSongs(session, 10)
            assertEquals(1, songs.size)
            assertEquals("晴天", songs.first().title)
            assertEquals("sub_s1", songs.first().mid)
            assertNotNull(songs.first().streamUrl)
            assertTrue(songs.first().streamUrl!!.contains("stream.view"))
            assertTrue(songs.first().streamUrl!!.contains("t="))
            assertTrue(songs.first().streamUrl!!.contains("s="))
        } finally {
            server.shutdown()
        }
    }
}
