package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.*
import app.ondune.music.core.network.StreamProtocol
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

interface PlaybackStreamResolver {
    suspend fun resolve(song: Song, quality: AudioQuality): AuthorizedStream
}

class AuthorizedStream internal constructor(
    val location: String,
    val encryptedKey: String?,
    val cacheFile: File?,
) {
    override fun toString() = "AuthorizedStream(redacted)"
}

@Singleton
internal class MediaAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    private val protocol: StreamProtocol,
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val dao: OnduneDao,
) : PlaybackStreamResolver {
    private val random = SecureRandom()
    private val guid: String by lazy {
        val local = context.getSharedPreferences("installation", Context.MODE_PRIVATE)
        local.getString("playback_guid", null) ?: buildString(10) {
            repeat(10) { append(random.nextInt(10)) }
        }.also { local.edit().putString("playback_guid", it).apply() }
    }

    override suspend fun resolve(song: Song, quality: AudioQuality) =
        resolve(song, quality, allowCache = true, requireAccount = false)

    suspend fun download(song: Song, quality: AudioQuality) =
        resolve(song, quality, allowCache = false, requireAccount = true)

    fun id(owner: String, mid: String, quality: AudioQuality): String =
        MessageDigest.getInstance("SHA-256").digest("$owner/$mid/${quality.name}".encodeToByteArray())
            .joinToString("") { ((it.toInt() and 255) + 256).toString(16).substring(1) }

    fun cacheFile(id: String): File {
        require(id.matches(Regex("[a-f0-9]{64}")))
        return File(File(context.noBackupFilesDir, "encrypted-audio"), "$id.qmc")
    }

    private suspend fun resolve(song: Song, quality: AudioQuality, allowCache: Boolean, requireAccount: Boolean): AuthorizedStream {
        if (settings.useMockData.value || song.mid.startsWith("mock-")) {
            fail(FailureKind.UNAVAILABLE, "模拟曲目由本地媒体源播放")
        }
        if (account.state.value is AuthState.SignedOut && !requireAccount) {
            val grant = protocol.stream(song, quality, guid, null)
            return AuthorizedStream(grant.url.toString(), null, null)
        }
        return account.authorized { credentials ->
            val grant = protocol.stream(song, quality, guid, credentials)
            val id = id(credentials.id, song.mid, quality)
            val file = if (allowCache && grant.encryptedKey != null) cacheFile(id).takeIf {
                it.isFile && dao.download(id)?.let { row ->
                    row.account == credentials.id && row.status == DownloadStatus.COMPLETED.name && it.length() == row.downloaded
                } == true
            } else null
            AuthorizedStream(grant.url.toString(), grant.encryptedKey, file)
        }
    }
}
