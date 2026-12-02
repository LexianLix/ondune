package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.*
import app.ondune.music.core.network.NetEaseApi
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
    val headers: Map<String, String> = emptyMap(),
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
    private val netEaseApi: NetEaseApi,
    private val multiAccount: MultiPlatformAccountHub,
    private val remoteCatalog: RemoteCatalog,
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
        // Route NetEase Cloud Music natively
        if (song.source == AudioSource.NETEASE || NetEaseApi.isNetEaseId(song.mid)) {
            val neId = NetEaseApi.parseId(song.mid) ?: song.id
            val grant = netEaseApi.resolveStreamUrl(neId, quality, multiAccount.currentNetEaseCookie())
            return AuthorizedStream(grant.url, null, null, grant.headers)
        }
        // Phase 1 smart cross-source resolution for imported KuGou / KuWo tracks
        if (song.source == AudioSource.KUGOU || song.source == AudioSource.KUWO) {
            return resolveCrossMatchedStream(song, quality)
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

    private suspend fun resolveCrossMatchedStream(song: Song, quality: AudioQuality): AuthorizedStream {
        val query = buildString {
            append(song.title)
            song.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let {
                append(' ')
                append(it)
            }
        }
        // Try NetEase first if signed in or as fast match, then QQ Music
        val neCookie = multiAccount.currentNetEaseCookie()
        val neMatch = runCatching {
            netEaseApi.search(query, SearchType.SONG, 1, 5, neCookie).songs.firstOrNull()
        }.getOrNull()
        if (neMatch != null) {
            val neGrant = runCatching {
                val neId = NetEaseApi.parseId(neMatch.mid) ?: neMatch.id
                netEaseApi.resolveStreamUrl(neId, quality, neCookie)
            }.getOrNull()
            if (neGrant != null) {
                return AuthorizedStream(neGrant.url, null, null, neGrant.headers)
            }
        }
        val qqMatch = runCatching {
            remoteCatalog.search(query, SearchType.SONG, 1, 5).songs.firstOrNull()
        }.getOrNull()
        if (qqMatch != null) {
            return resolve(qqMatch, quality, allowCache = false, requireAccount = false)
        }
        fail(FailureKind.UNAVAILABLE, "暂未找到《${song.title}》的可用音源，可先登录 QQ 音乐或网易云账号")
    }
}
