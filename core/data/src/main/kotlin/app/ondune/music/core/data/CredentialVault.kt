package app.ondune.music.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import app.ondune.music.core.network.MusicSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class CredentialVault @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.getSharedPreferences("credentials", Context.MODE_PRIVATE)

    suspend fun load(): MusicSession? = loadRaw(NAME)?.let { raw ->
        Json.decodeFromString<MusicSession>(raw)
    }

    suspend fun store(session: MusicSession) {
        storeRaw(NAME, Json.encodeToString(MusicSession.serializer(), session))
    }

    suspend fun clear() = clearSlot(NAME)

    suspend fun loadRaw(slot: String): String? = withContext(Dispatchers.IO) {
        val stored = preferences.getString(slot, null) ?: return@withContext null
        val payload = Base64.getDecoder().decode(stored)
        require(payload.size >= 29 && payload[0] == FORMAT)
        val plaintext = Cipher.getInstance(TRANSFORMATION).run {
            init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, payload, 1, 12))
            updateAAD(slot.encodeToByteArray())
            doFinal(payload, 13, payload.size - 13)
        }
        try {
            plaintext.decodeToString()
        } finally {
            plaintext.fill(0)
        }
    }

    suspend fun storeRaw(slot: String, text: String) = withContext(Dispatchers.IO) {
        val plaintext = text.encodeToByteArray()
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
            check(cipher.iv.size == 12)
            cipher.updateAAD(slot.encodeToByteArray())
            val payload = byteArrayOf(FORMAT) + cipher.iv + cipher.doFinal(plaintext)
            check(preferences.edit().putString(slot, Base64.getEncoder().encodeToString(payload)).commit())
        } finally {
            plaintext.fill(0)
        }
    }

    suspend fun clearSlot(slot: String) = withContext(Dispatchers.IO) {
        check(preferences.edit().remove(slot).commit())
    }

    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        check(create) { "Credential key missing" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }

    private companion object {
        const val ALIAS = "ondune-session-v1"
        const val NAME = "session"
        const val FORMAT: Byte = 1
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
