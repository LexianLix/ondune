package app.ondune.music.core.network

import app.ondune.music.core.model.AudioSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetEaseAndImportTest {

    @Test
    fun weapiEncryptionProducesDeterministicLengthsAndValidHex() {
        val (params, encSecKey) = NetEaseApi.encryptWeapi("""{"id":12345}""", "0123456789abcdef")
        assertTrue(params.isNotBlank())
        assertEquals(256, encSecKey.length)
        assertTrue(encSecKey.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun cookieNormalizerHandlesFullHeaderAndBareToken() {
        val full = NetEaseApi.normalizeCookieHeader("os=pc; MUSIC_U=abcdef1234567890abcdef1234567890; __csrf=xyz")
        assertNotNull(full)
        assertEquals("abcdef1234567890abcdef1234567890", NetEaseApi.extractMusicU(full!!))

        val bare = NetEaseApi.normalizeCookieHeader("abcdef1234567890abcdef1234567890")
        assertEquals("MUSIC_U=abcdef1234567890abcdef1234567890", bare)

        assertNull(NetEaseApi.normalizeCookieHeader("foo=bar"))
    }

    @Test
    fun yrcLyricsParserExtractsWordTimestampsAndTranslation() {
        val yrc = """
            {"t":0,"c":[{"tx":"作词 : 测试"}]}
            [1200,2500](1200,500,0)你(1700,800,0)好(2500,1200,0)世界
            [4000,1500](4000,1500,0)Ondune
        """.trimIndent()
        val trans = """
            [00:01.20]Hello World
            [00:04.00]音潋
        """.trimIndent()
        val parsed = NetEaseApi.parseNetEaseLyrics(yrc = yrc, lrc = null, translation = trans, romanization = null)
        assertTrue(parsed.isWordByWord)
        assertEquals(2, parsed.lines.size)
        assertEquals("你好世界", parsed.lines[0].text)
        assertEquals(3, parsed.lines[0].words.size)
        assertEquals("Hello World", parsed.lines[0].translation)
        assertEquals("音潋", parsed.lines[1].translation)
    }

    @Test
    fun shareLinkParserRecognizesAllFourMusicPlatforms() {
        val qq = ShareLinkParser.parseCanonicalUrl("https://i.y.qq.com/n2/m/share/details/taoge.html?id=8912345678")
        assertEquals(AudioSource.QQ_MUSIC, qq?.source)
        assertEquals("8912345678", qq?.remoteId)

        val ne = ShareLinkParser.parseCanonicalUrl("https://y.music.163.com/m/playlist?id=24381616&userid=123")
        assertEquals(AudioSource.NETEASE, ne?.source)
        assertEquals("24381616", ne?.remoteId)

        val kg = ShareLinkParser.parseCanonicalUrl("https://www.kugou.com/yy/special/single/543210.html")
        assertEquals(AudioSource.KUGOU, kg?.source)
        assertEquals("543210", kg?.remoteId)

        val kgGcid = ShareLinkParser.parseCanonicalUrl("https://m.kugou.com/share/?global_collection_id=collection_3_12345_1_0")
        assertEquals(AudioSource.KUGOU, kgGcid?.source)
        assertEquals("collection_3_12345_1_0", kgGcid?.remoteId)

        val kw = ShareLinkParser.parseCanonicalUrl("https://m.kuwo.cn/newh5app/playlist_detail/3456789012")
        assertEquals(AudioSource.KUWO, kw?.source)
        assertEquals("3456789012", kw?.remoteId)
    }

    @Test
    fun extractUrlStripsChineseShareCopy() {
        val copy = "分享乐迷创建的歌单「深夜循环」: https://y.music.163.com/m/playlist?id=24381616 （来自@网易云音乐）"
        assertEquals("https://y.music.163.com/m/playlist?id=24381616", ShareLinkParser.extractUrl(copy))
    }
}
