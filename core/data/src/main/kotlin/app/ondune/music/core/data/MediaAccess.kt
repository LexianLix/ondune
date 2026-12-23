package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.*
import app.ondune.music.core.network.KuGouApi
import app.ondune.music.core.network.KuWoApi
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.StreamProtocol
import app.ondune.music.core.network.SubsonicApi
import app.ondune.music.core.network.XimalayaApi
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

interface PlaybackStreamResolver {
    suspend fun resolve(song: Song, quality: AudioQuality): AuthorizedStream
}

class AuthorizedStream internal constructor(
    val location: String,
    val encryptedKey: String?,
    val cacheFile: File?,
    val headers: Map<String, String> = emptyMap(),
    val fallbackSource: AudioSource? = null,
    val resolvedQuality: AudioQuality? = null,
) {
    override fun toString() = "AuthorizedStream(redacted, fallback=$fallbackSource, quality=$resolvedQuality)"
}

@Singleton
internal class MediaAccess @Inject constructor(
    @ApplicationContext private val context: Context,
    private val protocol: StreamProtocol,
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val dao: OnduneDao,
    private val netEaseApi: NetEaseApi,
    private val kuGouApi: KuGouApi,
    private val kuWoApi: KuWoApi,
    private val ximalayaApi: XimalayaApi,
    private val subsonicApi: SubsonicApi,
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
        resolve(song, quality, allowCache = true, requireAccount = false, allowCrossFallback = true)

    suspend fun download(song: Song, quality: AudioQuality) =
        resolve(song, quality, allowCache = false, requireAccount = true, allowCrossFallback = false)

    fun id(owner: String, mid: String, quality: AudioQuality): String =
        MessageDigest.getInstance("SHA-256").digest("$owner/$mid/${quality.name}".encodeToByteArray())
            .joinToString("") { ((it.toInt() and 255) + 256).toString(16).substring(1) }

    fun cacheFile(id: String): File {
        require(id.matches(Regex("[a-f0-9]{64}")))
        return File(File(context.noBackupFilesDir, "encrypted-audio"), "$id.qmc")
    }

    private suspend fun resolve(
        song: Song,
        quality: AudioQuality,
        allowCache: Boolean,
        requireAccount: Boolean,
        allowCrossFallback: Boolean,
    ): AuthorizedStream {
        if (settings.useMockData.value || song.mid.startsWith("mock-")) {
            fail(FailureKind.UNAVAILABLE, "模拟曲目由本地媒体源播放")
        }
        // 0. OpenSubsonic / Navidrome Private Cloud (always generate fresh salted token URL)
        if (song.source == AudioSource.SUBSONIC || SubsonicApi.isSubsonicId(song.mid)) {
            val session = multiAccount.currentSubsonicSession()
                ?: fail(FailureKind.SIGN_IN_REQUIRED, "请先在账号中心连接 Navidrome 私有云")
            val freshUrl = subsonicApi.streamUrl(session, song.mediaMid.ifBlank { song.mid })
            return AuthorizedStream(
                location = freshUrl,
                encryptedKey = null,
                cacheFile = null,
                headers = mapOf("User-Agent" to "Ondune/0.9 (OpenSubsonic)"),
                resolvedQuality = AudioQuality.SQ_FLAC,
            )
        }
        // 1. Direct local content:// URI or Podcast RSS enclosure URL
        if (!song.streamUrl.isNullOrBlank()) {
            return AuthorizedStream(
                location = song.streamUrl!!,
                encryptedKey = null,
                cacheFile = null,
                headers = if (song.streamUrl!!.startsWith("http", ignoreCase = true)) {
                    mapOf("User-Agent" to "OndunePodcast/0.9 (Android)")
                } else emptyMap(),
                resolvedQuality = if (song.source == AudioSource.LOCAL) AudioQuality.SQ_FLAC else AudioQuality.STANDARD_128,
            )
        }
        // 2. Ximalaya Audiobook / Podcast Track
        if (song.source == AudioSource.XIMALAYA || XimalayaApi.isXimalayaId(song.mid)) {
            val grant = ximalayaApi.resolveTrackUrl(song.mid, multiAccount.currentXimalayaCookie())
            return AuthorizedStream(grant.url, null, null, grant.headers, resolvedQuality = AudioQuality.STANDARD_128)
        }
        // 3. NetEase Cloud Music native (auto-fallback on grey track OR 30s VIP trial clip!)
        if (song.source == AudioSource.NETEASE || NetEaseApi.isNetEaseId(song.mid)) {
            val neId = NetEaseApi.parseId(song.mid) ?: song.id
            val grantResult = runCatching {
                netEaseApi.resolveStreamUrl(neId, quality, multiAccount.currentNetEaseCookie())
            }
            val grant = grantResult.getOrNull()
            if (grant != null && (!grant.isTrial || !allowCrossFallback)) {
                return AuthorizedStream(grant.url, null, null, grant.headers, resolvedQuality = grant.actualQuality)
            }
            if (allowCrossFallback) {
                val fallback = resolveCrossMatchedStream(song, quality, exclude = AudioSource.NETEASE)
                if (fallback != null) return fallback
            }
            if (grant != null) {
                return AuthorizedStream(grant.url, null, null, grant.headers, resolvedQuality = grant.actualQuality)
            }
            throw grantResult.exceptionOrNull()
                ?: OnduneException(FailureKind.FORBIDDEN, "当前网易云账号暂无该曲目的播放权限")
        }
        // 4. KuGou native (with intelligent cross-source fallback)
        if (song.source == AudioSource.KUGOU || KuGouApi.isKuGouId(song.mid)) {
            val kgGrant = runCatching { kuGouApi.resolveStreamUrl(song, multiAccount.currentKuGouCookie()) }.getOrNull()
            if (kgGrant != null) return AuthorizedStream(kgGrant.url, null, null, kgGrant.headers, resolvedQuality = AudioQuality.STANDARD_128)
            if (allowCrossFallback) {
                resolveCrossMatchedStream(song, quality, exclude = AudioSource.KUGOU)?.let { return it }
            }
            fail(FailureKind.UNAVAILABLE, "暂未找到《${song.title}》的可用音源")
        }
        // 5. KuWo native (with intelligent cross-source fallback)
        if (song.source == AudioSource.KUWO || KuWoApi.isKuWoId(song.mid)) {
            val kwGrant = runCatching { kuWoApi.resolveStreamUrl(song, quality, multiAccount.currentKuWoCookie()) }.getOrNull()
            if (kwGrant != null) return AuthorizedStream(kwGrant.url, null, null, kwGrant.headers, resolvedQuality = quality)
            if (allowCrossFallback) {
                resolveCrossMatchedStream(song, quality, exclude = AudioSource.KUWO)?.let { return it }
            }
            fail(FailureKind.UNAVAILABLE, "暂未找到《${song.title}》的可用音源")
        }
        // 6. QQ Music native (with automatic quality downgrade + cross-platform grey-track fallback!)
        val qqResult = runCatching {
            resolveQqPrimary(song, quality, allowCache, requireAccount)
        }
        qqResult.getOrNull()?.let { return it }

        if (allowCrossFallback && song.contentKind == ContentKind.MUSIC) {
            val err = qqResult.exceptionOrNull() as? OnduneException
            val isFallbackWorthy = err == null || err.kind in setOf(
                FailureKind.FORBIDDEN,
                FailureKind.UNAVAILABLE,
                FailureKind.SIGN_IN_REQUIRED,
                FailureKind.SESSION_EXPIRED,
            )
            if (isFallbackWorthy) {
                resolveCrossMatchedStream(song, quality, exclude = AudioSource.QQ_MUSIC)?.let { return it }
            }
        }
        throw qqResult.exceptionOrNull() ?: OnduneException(FailureKind.UNAVAILABLE, "该曲目暂不可播放")
    }

    private suspend fun resolveQqPrimary(
        song: Song,
        quality: AudioQuality,
        allowCache: Boolean,
        requireAccount: Boolean,
    ): AuthorizedStream {
        if (account.state.value is AuthState.SignedOut && !requireAccount) {
            val grant = protocol.stream(song, AudioQuality.STANDARD_128, guid, null)
            return AuthorizedStream(grant.url.toString(), null, null, resolvedQuality = grant.quality)
        }
        return account.authorized { credentials ->
            val grant = try {
                protocol.stream(song, quality, guid, credentials)
            } catch (e: OnduneException) {
                if (e.kind == FailureKind.FORBIDDEN && quality != AudioQuality.STANDARD_128) {
                    protocol.stream(song, AudioQuality.STANDARD_128, guid, credentials)
                } else throw e
            }
            val id = id(credentials.id, song.mid, grant.quality)
            val file = if (allowCache && grant.encryptedKey != null) cacheFile(id).takeIf {
                it.isFile && dao.download(id)?.let { row ->
                    row.account == credentials.id && row.status == DownloadStatus.COMPLETED.name && it.length() == row.downloaded
                } == true
            } else null
            AuthorizedStream(grant.url.toString(), grant.encryptedKey, file, resolvedQuality = grant.quality)
        }
    }

    /**
     * Cross-platform intelligent fallback for grey / VIP-only / 30s-preview tracks:
     * Matches by normalized title + artist overlap + duration proximity (<= 6s preferred).
     */
    private suspend fun resolveCrossMatchedStream(
        song: Song,
        quality: AudioQuality,
        exclude: AudioSource,
    ): AuthorizedStream? {
        val query = buildString {
            append(song.title)
            song.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let {
                append(' ')
                append(it)
            }
        }.trim()
        if (query.isEmpty()) return null

        val neCookie = multiAccount.currentNetEaseCookie()
        val kgCookie = multiAccount.currentKuGouCookie()
        val kwCookie = multiAccount.currentKuWoCookie()
        val qqSignedIn = account.state.value is AuthState.SignedIn

        // Build priority order: signed-in platforms first, then KuWo / KuGou / NetEase / QQ
        val candidatesOrder = buildList {
            if (exclude != AudioSource.NETEASE && !neCookie.isNullOrBlank()) add(AudioSource.NETEASE)
            if (exclude != AudioSource.QQ_MUSIC && qqSignedIn) add(AudioSource.QQ_MUSIC)
            if (exclude != AudioSource.KUWO) add(AudioSource.KUWO)
            if (exclude != AudioSource.KUGOU) add(AudioSource.KUGOU)
            if (exclude != AudioSource.NETEASE && neCookie.isNullOrBlank()) add(AudioSource.NETEASE)
            if (exclude != AudioSource.QQ_MUSIC && !qqSignedIn) add(AudioSource.QQ_MUSIC)
        }.distinct()

        for (platform in candidatesOrder) {
            val foundList = when (platform) {
                AudioSource.NETEASE -> runCatching {
                    netEaseApi.search(query, SearchType.SONG, 1, 6, neCookie).songs
                }.getOrDefault(emptyList())
                AudioSource.KUWO -> runCatching {
                    kuWoApi.search(query, SearchType.SONG, 1, 6).songs
                }.getOrDefault(emptyList())
                AudioSource.KUGOU -> runCatching {
                    kuGouApi.search(query, SearchType.SONG, 1, 6).songs
                }.getOrDefault(emptyList())
                AudioSource.QQ_MUSIC -> runCatching {
                    remoteCatalog.search(query, SearchType.SONG, 1, 6).songs
                }.getOrDefault(emptyList())
                else -> emptyList()
            }
            val best = pickBestCrossMatch(song, foundList) ?: continue
            val resolved: AuthorizedStream? = when (platform) {
                AudioSource.NETEASE -> runCatching {
                    val neId = NetEaseApi.parseId(best.mid) ?: best.id
                    val g = netEaseApi.resolveStreamUrl(neId, quality, neCookie)
                    if (g.isTrial) null else AuthorizedStream(g.url, null, null, g.headers, fallbackSource = AudioSource.NETEASE)
                }.getOrNull()
                AudioSource.KUWO -> runCatching {
                    val g = kuWoApi.resolveStreamUrl(best, quality, kwCookie) ?: return@runCatching null
                    AuthorizedStream(g.url, null, null, g.headers, fallbackSource = AudioSource.KUWO)
                }.getOrNull()
                AudioSource.KUGOU -> runCatching {
                    val g = kuGouApi.resolveStreamUrl(best, kgCookie) ?: return@runCatching null
                    AuthorizedStream(g.url, null, null, g.headers, fallbackSource = AudioSource.KUGOU)
                }.getOrNull()
                AudioSource.QQ_MUSIC -> runCatching {
                    val s = resolveQqPrimary(best, quality, allowCache = false, requireAccount = false)
                    AuthorizedStream(s.location, s.encryptedKey, s.cacheFile, s.headers, fallbackSource = AudioSource.QQ_MUSIC)
                }.getOrNull()
                else -> null
            }
            if (resolved != null) return resolved
        }
        return null
    }

    internal companion object {
        internal fun pickBestCrossMatch(target: Song, candidates: List<Song>): Song? {
            if (candidates.isEmpty()) return null
            val targetTitle = normalizeKey(target.title)
            val targetArtists = target.artists.map { normalizeKey(it.name) }.filter { it.isNotEmpty() }.toSet()
            var bestSong: Song? = null
            var bestScore = Int.MIN_VALUE

            for (cand in candidates) {
                val candTitle = normalizeKey(cand.title)
                if (candTitle.isEmpty()) continue
                var score = 0
                when {
                    candTitle == targetTitle -> score += 60
                    candTitle.contains(targetTitle) || targetTitle.contains(candTitle) -> score += 35
                    else -> continue // Require at least partial title match
                }
                val candArtists = cand.artists.map { normalizeKey(it.name) }.filter { it.isNotEmpty() }.toSet()
                if (targetArtists.isNotEmpty() && candArtists.isNotEmpty()) {
                    val overlap = targetArtists.any { ta -> candArtists.any { ca -> ca == ta || ca.contains(ta) || ta.contains(ca) } }
                    score += if (overlap) 30 else -15
                }
                if (target.durationMs > 10_000L && cand.durationMs > 10_000L) {
                    val diff = abs(target.durationMs - cand.durationMs)
                    score += when {
                        diff <= 3_000L -> 25
                        diff <= 7_000L -> 15
                        diff <= 15_000L -> 0
                        else -> -25
                    }
                }
                if (score > bestScore && score >= 45) {
                    bestScore = score
                    bestSong = cand
                }
            }
            return bestSong
        }

        private fun normalizeKey(raw: String): String = raw
            .lowercase()
            .replace(Regex("""[\(\[（【][^)\]）】]*[\)\]）】]"""), "")
            .replace(Regex("""[^a-z0-9\u4e00-\u9fff]"""), "")
            .trim()
    }
}
