package app.ondune.music.core.network

import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class XimalayaApiTest {

    @Test
    fun decryptPlayUrl_decodesAesEcbUrlSafeBase64() {
        val api = XimalayaApi(OkHttpClient())
        val expected = "https://audiopay.cos.tx.xmcdn.com/download/1.0.0/storages/test.m4a?token=3656&duration=234"
        val key = byteArrayOf(
            0xaa.toByte(), 0xad.toByte(), 0x3e, 0x4f, 0xd5.toByte(), 0x40, 0xb0.toByte(), 0xf7.toByte(),
            0x9d.toByte(), 0xca.toByte(), 0x95.toByte(), 0x60, 0x6e, 0x72, 0xbf.toByte(), 0x93.toByte(),
        )
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        val encrypted = Base64.getUrlEncoder().withoutPadding().encodeToString(
            cipher.doFinal(expected.toByteArray(Charsets.UTF_8))
        )

        assertEquals(expected, api.decryptPlayUrl(encrypted))
    }

    @Test
    fun decryptPlayUrl_passesThroughPlainHttpUrl_andRejectsGarbage() {
        val api = XimalayaApi(OkHttpClient())
        assertEquals("https://example.com/audio.m4a", api.decryptPlayUrl("https://example.com/audio.m4a"))
        assertNull(api.decryptPlayUrl("not-valid-base64!!!"))
        assertNull(api.decryptPlayUrl(""))
    }
}
