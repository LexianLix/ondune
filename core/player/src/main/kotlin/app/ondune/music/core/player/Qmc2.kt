package app.ondune.music.core.player

import java.nio.ByteBuffer
import java.util.Base64

// Wire format based on qmc2-rust (MIT) and tc_tea (MIT). See THIRD_PARTY_NOTICES.md.
internal fun interface StreamCipher {
    fun apply(position: Long, buffer: ByteArray, offset: Int, length: Int)
}

internal object Qmc2 {
    fun cipher(eKey: String): StreamCipher {
        val key = EKey.decode(eKey)
        return try {
            if (key.size > 300) Rc4Cipher(key) else MapCipher(key)
        } finally {
            key.fill(0)
        }
    }
}

internal class MapCipher(key: ByteArray) : StreamCipher {
    private val mask = ByteArray(key.size) {
        val byte = key[it].toInt() and 255
        val shift = (it + 4) and 7
        ((byte shl shift) or (byte ushr shift)).toByte()
    }.also { require(it.isNotEmpty()) }

    override fun apply(position: Long, buffer: ByteArray, offset: Int, length: Int) {
        for (i in 0 until length) {
            val absolute = position + i
            val index = if (absolute > 0x7fff) absolute % 0x7fff else absolute
            val slot = ((index * index + 71214) % mask.size).toInt()
            buffer[offset + i] = (buffer[offset + i].toInt() xor mask[slot].toInt()).toByte()
        }
    }
}

internal class Rc4Cipher(keyBytes: ByteArray) : StreamCipher {
    private val key = IntArray(keyBytes.size) { keyBytes[it].toInt() and 255 }.also { require(it.isNotEmpty()) }
    private val seedBox = IntArray(key.size) { it and 255 }
    private val stream = IntArray(key.size)
    private val segmentMask = ByteArray(SEGMENT_SIZE)
    private val hash: Long
    private var cachedSegment = -1L

    init {
        var hashBase = 1L
        for (value in key) {
            if (value == 0) continue
            val next = (hashBase * value) and 0xffffffffL
            if (next <= hashBase) break
            hashBase = next
        }
        hash = hashBase
        var j = 0
        for (i in key.indices) {
            j = (j + seedBox[i] + key[i]) % key.size
            swap(seedBox, i, j)
        }
    }

    override fun apply(position: Long, buffer: ByteArray, offset: Int, length: Int) {
        var cursor = 0
        while (cursor < length && position + cursor < FIRST_SIZE) {
            val absolute = position + cursor
            val base = key[(absolute % key.size).toInt()]
            val mask = key[(segmentKey(absolute, base) % key.size.toULong()).toInt()]
            buffer[offset + cursor] = (buffer[offset + cursor].toInt() xor mask).toByte()
            cursor++
        }
        while (cursor < length) {
            val absolute = position + cursor
            val segment = absolute / SEGMENT_SIZE
            val start = (absolute % SEGMENT_SIZE).toInt()
            if (segment != cachedSegment) prepare(segment)
            val count = minOf(length - cursor, SEGMENT_SIZE - start)
            for (i in 0 until count) {
                val index = offset + cursor + i
                buffer[index] = (buffer[index].toInt() xor segmentMask[start + i].toInt()).toByte()
            }
            cursor += count
        }
    }

    private fun prepare(segment: Long) {
        val seed = key[((segment and 511) % key.size).toInt()]
        val skip = (segmentKey(segment, seed) and 511uL).toInt()
        seedBox.copyInto(stream)
        var i = 0
        var j = 0
        repeat(skip + SEGMENT_SIZE) { count ->
            i = (i + 1) % key.size
            j = (j + stream[i]) % key.size
            swap(stream, i, j)
            if (count >= skip) segmentMask[count - skip] = stream[(stream[i] + stream[j]) % key.size].toByte()
        }
        cachedSegment = segment
    }

    private fun segmentKey(segment: Long, seed: Int) =
        if (seed == 0) ULong.MAX_VALUE else (hash.toDouble() / ((segment + 1) * seed) * 100).toULong()

    private fun swap(array: IntArray, first: Int, second: Int) {
        val old = array[first]
        array[first] = array[second]
        array[second] = old
    }

    private companion object {
        const val FIRST_SIZE = 128
        const val SEGMENT_SIZE = 5120
    }
}

internal object EKey {
    private val prefix = "QQMusic EncV2,Key:".encodeToByteArray()
    private val v2First = "386ZJY!@#*$%^&)(".encodeToByteArray()
    private val v2Second = "**#!(#$%&^a1cZ,T".encodeToByteArray()
    private val seed = byteArrayOf(0x69, 0x56, 0x46, 0x38, 0x2b, 0x20, 0x15, 0x0b)

    fun decode(encoded: String): ByteArray {
        require(encoded.length in 16..2048)
        val wrapped = Base64.getDecoder().decode(encoded.trim('\u0000'))
        val v1 = if (wrapped.size >= prefix.size && wrapped.copyOfRange(0, prefix.size).contentEquals(prefix)) {
            val first = TencentTea.decrypt(wrapped.copyOfRange(prefix.size, wrapped.size), v2First)
            Base64.getDecoder().decode(TencentTea.decrypt(first, v2Second))
        } else wrapped
        require(v1.size >= 24)
        val header = v1.copyOfRange(0, 8)
        val tea = ByteArray(16) { index -> if (index % 2 == 0) seed[index / 2] else header[index / 2] }
        return header + TencentTea.decrypt(v1.copyOfRange(8, v1.size), tea)
    }
}

internal object TencentTea {
    private const val DELTA = -1640531527

    fun decrypt(ciphertext: ByteArray, key: ByteArray): ByteArray {
        require(key.size == 16 && ciphertext.size >= 16 && ciphertext.size % 8 == 0)
        val data = ciphertext.copyOf()
        val words = ByteBuffer.wrap(key).asIntBuffer()
        var previous = 0L
        val input = ByteBuffer.wrap(ciphertext)
        val output = ByteBuffer.wrap(data)
        while (input.hasRemaining()) {
            val index = input.position()
            val block = input.long xor previous
            var left = (block ushr 32).toInt()
            var right = block.toInt()
            var sum = 0xe3779b90.toInt()
            repeat(16) {
                right -= ((left shl 4) + words[2]) xor (left + sum) xor ((left ushr 5) + words[3])
                left -= ((right shl 4) + words[0]) xor (right + sum) xor ((right ushr 5) + words[1])
                sum -= DELTA
            }
            previous = (left.toLong() shl 32) or (right.toLong() and 0xffffffff)
            val lastCipher = if (index == 0) 0L else input.getLong(index - 8)
            output.putLong(previous xor lastCipher)
        }
        val start = 3 + (data[0].toInt() and 7)
        val end = data.size - 7
        require(start <= end && (end until data.size).all { data[it] == 0.toByte() })
        return data.copyOfRange(start, end)
    }
}
