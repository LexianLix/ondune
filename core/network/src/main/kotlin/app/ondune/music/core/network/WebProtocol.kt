@file:OptIn(ExperimentalStdlibApi::class)

package app.ondune.music.core.network

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// The wire format is based on qmweb-sign (MIT). See THIRD_PARTY_NOTICES.md.
internal object WebProtocol {
    private val prefixIndices = intArrayOf(23, 14, 6, 36, 16, 7, 19)
    private val suffixIndices = intArrayOf(16, 1, 32, 12, 19, 27, 8, 5)
    private val mask = "5927b396da523afcb134ba7b7840f2858fa179b3".hexToByteArray()
    private val requestKey = SecretKeySpec("bd305f10d0ff74b6ef54dab835b5e1cf".hexToByteArray(), "AES")
    private val responseMask = "7a3f8c1d5e9b2f0a6c4d7e8b1f3a5c9d0e2b6f4a81".hexToByteArray()
    private val random = SecureRandom()

    fun sign(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.encodeToByteArray())
        val hex = digest.toHexString()
        val mixed = ByteArray(digest.size) { (digest[it].toInt() xor mask[it].toInt()).toByte() }
        val middle = Base64.getEncoder().withoutPadding().encodeToString(mixed)
            .filterNot { it == '/' || it == '+' }
        return buildString {
            append("zzc")
            prefixIndices.forEach { append(hex[it]) }
            append(middle)
            suffixIndices.forEach { append(hex[it]) }
        }.lowercase(Locale.ROOT)
    }

    fun encodeRequest(payload: String): ByteArray {
        val nonce = ByteArray(12).also(random::nextBytes)
        return nonce + crypt(Cipher.ENCRYPT_MODE, nonce, payload.encodeToByteArray())
    }

    fun decodeRequest(envelope: ByteArray): String {
        require(envelope.size >= 28)
        return crypt(Cipher.DECRYPT_MODE, envelope.copyOfRange(0, 12), envelope.copyOfRange(12, envelope.size))
            .decodeToString()
    }

    fun decodeResponse(bytes: ByteArray): String =
        ByteArray(bytes.size) { (bytes[it].toInt() xor responseMask[it % responseMask.size].toInt()).toByte() }
            .decodeToString()

    private fun crypt(mode: Int, nonce: ByteArray, input: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, requestKey, GCMParameterSpec(128, nonce))
            doFinal(input)
        }
}
