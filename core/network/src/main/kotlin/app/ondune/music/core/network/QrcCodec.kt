package app.ondune.music.core.network

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.InflaterInputStream

// Nonstandard DES for QRC, based on qrc-decoder (MIT). See THIRD_PARTY_NOTICES.md.
internal object QrcCodec {
    private const val MAX_TEXT = 2 * 1024 * 1024
    private const val HALF_MASK = 0x0fffffff
    private val schedules = listOf(
        schedule("!@#)(NHL", true),
        schedule("123ZXC!@", false),
        schedule("!@#)(*$%", true),
    )
    private val sp = Array(8) { box ->
        IntArray(64) { bits ->
            val rowColumn = (bits and 32) or ((bits and 1) shl 4) or ((bits and 31) ushr 1)
            val state = QrcTables.sboxes[box][rowColumn] shl (28 - 4 * box)
            permute(state.toLong(), 32, QrcTables.pbox).toInt()
        }
    }

    fun decrypt(ciphertext: ByteArray): String {
        require(ciphertext.isNotEmpty() && ciphertext.size % 8 == 0 && ciphertext.size <= MAX_TEXT)
        val compressed = ByteArray(ciphertext.size)
        for (offset in ciphertext.indices step 8) {
            var block = 0L
            for (index in offset until offset + 8) {
                block = (block shl 8) or (ciphertext[index].toLong() and 255)
            }
            for (schedule in schedules) block = transform(block, schedule)
            for (i in 0 until 8) compressed[offset + i] = (block ushr (56 - 8 * i)).toByte()
        }
        return Inflate.qrc(compressed, MAX_TEXT)
    }

    private fun transform(block: Long, schedule: LongArray): Long {
        val initial = permute(block, 64, QrcTables.iprule)
        var left = (initial ushr 32).toInt()
        var right = initial.toInt()
        for (round in schedule.indices) {
            val bits = permute(right.toLong(), 32, QrcTables.eboxtable) xor schedule[round]
            var next = left
            for (box in 0 until 8) next = next xor sp[box][(bits ushr (42 - box * 6)).toInt() and 63]
            left = right
            right = next
        }
        return permute((right.toLong() shl 32) or (left.toLong() and 0xffffffffL), 64, QrcTables.inviprule)
    }

    private fun schedule(key: String, reverse: Boolean): LongArray {
        val bytes = key.encodeToByteArray()
        fun half(indices: IntArray) = indices.fold(0) { value, position ->
            val index = (position / 32) * 4 + 3 - (position % 32) / 8
            (value shl 1) or ((bytes[index].toInt() ushr (7 - position % 8)) and 1)
        }
        var left = half(QrcTables.keypermc)
        var right = half(QrcTables.keypermd)
        val keys = LongArray(16)
        for ((round, shift) in QrcTables.keyrndshift.withIndex()) {
            left = ((left shl shift) or (left ushr (28 - shift))) and HALF_MASK
            right = ((right shl shift) or (right ushr (28 - shift))) and HALF_MASK
            keys[if (reverse) 15 - round else round] = QrcTables.keycompression.fold(0L) { value, position ->
                val bit = if (position < 28) (left ushr (27 - position)) and 1
                else (right ushr (54 - position)) and 1
                (value shl 1) or bit.toLong()
            }
        }
        return keys
    }

    private fun permute(value: Long, bits: Int, positions: IntArray): Long =
        positions.fold(0L) { output, position -> (output shl 1) or ((value ushr (bits - position)) and 1) }
}

private object Inflate {
    fun qrc(bytes: ByteArray, limit: Int): String =
        InflaterInputStream(ByteArrayInputStream(bytes)).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                require(output.size() + read <= limit)
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name()).removePrefix("\uFEFF")
        }
}
