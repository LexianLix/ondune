package app.ondune.music.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import app.ondune.music.core.network.MusicSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class CredentialVault @Inject constructor(@ApplicationContext private val context: Context) {
    private val preferences = context.getSharedPreferences("credentials", Context.MODE_PRIVATE)
    private val fallbackKeyFile = File(context.noBackupFilesDir, ".ondune_vault_k2")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(): MusicSession? = loadRaw(NAME)?.let { raw ->
        json.decodeFromString<MusicSession>(raw)
    }

    suspend fun store(session: MusicSession) {
        storeRaw(NAME, json.encodeToString(MusicSession.serializer(), session))
    }

    suspend fun clear() = clearSlot(NAME)

    suspend fun loadRaw(slot: String): String? = withContext(Dispatchers.IO) {
        val primary = preferences.getString(slot, null)
        if (primary != null) {
            // Retry AndroidKeyStore up to 3 times to survive transient OEM ROM keystore hiccups
            for (attempt in 0..2) {
                val decrypted = runCatching { decryptWithKey(primary, slot, key(create = false)) }.getOrNull()
                if (decrypted != null) return@withContext decrypted
                if (attempt < 2) delay(60L * (attempt + 1))
            }
        }
        // Fallback recovery if OEM OS update / biometric reset invalidated AndroidKeyStore key
        val backup = preferences.getString(backupKey(slot), null) ?: return@withContext null
        val recovered = runCatching {
            decryptWithKey(backup, backupKey(slot), fallbackSecretKey(create = false) ?: return@runCatching null)
        }.getOrNull()
        if (recovered != null) {
            // Re-seal primary silently so future reads use AndroidKeyStore again
            runCatching { storeRaw(slot, recovered) }
        }
        recovered
    }

    suspend fun storeRaw(slot: String, text: String) = withContext(Dispatchers.IO) {
        val primaryEncrypted = runCatching {
            encryptWithKey(text, slot, key(create = true))
        }.getOrNull()
        val backupEncrypted = runCatching {
            encryptWithKey(text, backupKey(slot), fallbackSecretKey(create = true)!!)
        }.getOrNull()
        check(primaryEncrypted != null || backupEncrypted != null) { "Unable to encrypt credential" }
        val editor = preferences.edit()
        if (primaryEncrypted != null) editor.putString(slot, primaryEncrypted)
        if (backupEncrypted != null) editor.putString(backupKey(slot), backupEncrypted)
        check(editor.commit())
    }

    suspend fun clearSlot(slot: String) = withContext(Dispatchers.IO) {
        check(preferences.edit().remove(slot).remove(backupKey(slot)).commit())
    }

    private fun encryptWithKey(text: String, aad: String, secretKey: SecretKey): String {
        val plaintext = text.encodeToByteArray()
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            check(cipher.iv.size == 12)
            cipher.updateAAD(aad.encodeToByteArray())
            val payload = byteArrayOf(FORMAT) + cipher.iv + cipher.doFinal(plaintext)
            Base64.getEncoder().encodeToString(payload)
        } finally {
            plaintext.fill(0)
        }
    }

    private fun decryptWithKey(encoded: String, aad: String, secretKey: SecretKey): String {
        val payload = Base64.getDecoder().decode(encoded)
        require(payload.size >= 29 && payload[0] == FORMAT)
        val plaintext = Cipher.getInstance(TRANSFORMATION).run {
            init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, payload, 1, 12))
            updateAAD(aad.encodeToByteArray())
            doFinal(payload, 13, payload.size - 13)
        }
        return try {
            plaintext.decodeToString()
        } finally {
            plaintext.fill(0)
        }
    }

    private fun fallbackSecretKey(create: Boolean): SecretKey? {
        if (fallbackKeyFile.isFile) {
            val bytes = runCatching { fallbackKeyFile.readBytes() }.getOrNull()
            if (bytes != null && bytes.size == 32) return SecretKeySpec(bytes, "AES")
        }
        if (!create) return null
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        fallbackKeyFile.parentFile?.mkdirs()
        val tmp = File(fallbackKeyFile.parentFile, "${fallbackKeyFile.name}.tmp")
        tmp.writeBytes(raw)
        tmp.setReadable(true, true)
        tmp.setWritable(true, true)
        if (!tmp.renameTo(fallbackKeyFile)) {
            fallbackKeyFile.writeBytes(raw)
            tmp.delete()
        }
        return SecretKeySpec(raw, "AES")
    }

    private fun backupKey(slot: String) = "${slot}_b2"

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
