@file:OptIn(ExperimentalStdlibApi::class)

package app.ondune.music.core.player

import org.junit.Assert.*
import org.junit.Test

class Qmc2Test {
    @Test fun mapWindowMatchesKnownVector() {
        val output = ByteArray(16)
        MapCipher("ABCDEFGHIJKLMNOP".encodeToByteArray()).apply(0, output, 0, output.size)
        assertArrayEquals("3f8ac1493f49c18a3f8ac1493f49c18a".hexToByteArray(), output)
    }

    @Test fun rc4SegmentMatchesKnownVector() {
        val output = ByteArray(16)
        Rc4Cipher(ByteArray(255) { it.toByte() }).apply(5120, output, 0, output.size)
        assertArrayEquals("9738c601e2ad7f04b5a5ab155298c3d2".hexToByteArray(), output)
    }

    @Test fun mapAndRc4PreserveAbsoluteOffsetsAcrossSeeksAndChunkBoundaries() {
        val data = ByteArray(91_000) { ((it * 19 + 186) % 256).toByte() }
        val makers = listOf<() -> StreamCipher>(
            { MapCipher(ByteArray(256) { (it * 17).toByte() }) },
            { Rc4Cipher(ByteArray(512) { (it * 109 + 11).toByte() }) },
        )
        for (make in makers) {
            val ciphertext = data.copyOf()
            make().apply(0, ciphertext, 0, ciphertext.size)
            val seekCipher = make()
            for ((start, count) in listOf(32765 to 9, 121 to 35, 5109 to 97, 8721 to 9330, 65552 to 13544, 0 to 8000)) {
                val output = ByteArray(count + 12) { 0x21 }
                ciphertext.copyInto(output, 6, start, start + count)
                var at = 0
                while (at < count) {
                    val read = minOf(257, count - at)
                    seekCipher.apply((start + at).toLong(), output, 6 + at, read)
                    at += read
                }
                assertArrayEquals(data.copyOfRange(start, start + count), output.copyOfRange(6, count + 6))
                assertTrue(output.take(6).all { it == 0x21.toByte() })
                assertTrue(output.takeLast(6).all { it == 0x21.toByte() })
            }
        }
    }

    @Test fun decodesReferenceEKey() {
        val encoded = "VGhpcyBpcyBHFWEh4cjZ1Vi7rJ56XeoPlqGM1sxBGPg7mt89umKclFBr9iqfmFdS"
        assertEquals("This is a test key for test purpose :D", EKey.decode(encoded).decodeToString())
        assertThrows(IllegalArgumentException::class.java) { EKey.decode(encoded.dropLast(8)) }
    }
}
