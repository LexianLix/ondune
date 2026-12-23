package app.ondune.music.core.data

import android.content.Context
import app.ondune.music.core.model.AudiobookProgress
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.LocalPlaylist
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.PodcastFeed
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class OnduneBackupBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String = "1.1.0",
    val exportedAtMs: Long = System.currentTimeMillis(),
    val localPlaylists: List<LocalPlaylist> = emptyList(),
    val podcastFeeds: List<PodcastFeed> = emptyList(),
    val audiobookProgress: Map<String, AudiobookProgress> = emptyMap(),
    val lyricOffsets: Map<String, Long> = emptyMap(),
    val dspPrefs: Map<String, String> = emptyMap(),
    val deviceEqProfilesJson: String? = null,
    val uiPrefs: Map<String, String> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class OnduneBackupSummary(
    val playlistCount: Int,
    val podcastCount: Int,
    val audiobookProgressCount: Int,
    val lyricOffsetCount: Int,
    val exportedAtMs: Long,
)

interface BackupRepository {
    suspend fun exportBackupJson(deviceEqProfilesJson: String?): Pair<String, OnduneBackupSummary>
    suspend fun importBackupJson(rawJson: String, onRestoreDeviceEq: (String) -> Unit): OnduneBackupSummary
    suspend fun loadWebDavConfig(): WebDavConfig
    suspend fun saveWebDavConfig(config: WebDavConfig)
    suspend fun uploadToWebDav(deviceEqProfilesJson: String?): OnduneBackupSummary
    suspend fun restoreFromWebDav(onRestoreDeviceEq: (String) -> Unit): OnduneBackupSummary
}

/**
 * Pure serialization & zero-loss merge helpers for `.ondune` JSON backups (JVM-testable).
 */
object OnduneBackupCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(bundle: OnduneBackupBundle): String =
        json.encodeToString(OnduneBackupBundle.serializer(), bundle)

    fun decode(raw: String): OnduneBackupBundle = runCatching {
        json.decodeFromString(OnduneBackupBundle.serializer(), raw)
    }.getOrElse {
        throw OnduneException(FailureKind.INVALID_RESPONSE, "无法解析 .ondune 备份文件，请确认文件完整")
    }

    fun mergePlaylists(existing: List<LocalPlaylist>, incoming: List<LocalPlaylist>): List<LocalPlaylist> {
        val byId = LinkedHashMap<String, LocalPlaylist>()
        for (item in existing) byId[item.id] = item
        for (item in incoming) {
            val prev = byId[item.id]
            byId[item.id] = if (prev == null || item.songs.size >= prev.songs.size) item else prev
        }
        return byId.values.toList()
    }

    fun mergePodcasts(existing: List<PodcastFeed>, incoming: List<PodcastFeed>): List<PodcastFeed> {
        val byKey = LinkedHashMap<String, PodcastFeed>()
        for (feed in existing) byKey[feed.id] = feed
        for (feed in incoming) {
            if (byKey.containsKey(feed.id)) continue
            if (feed.rssUrl.isNotBlank() && byKey.values.any { it.rssUrl == feed.rssUrl }) continue
            byKey[feed.id] = feed
        }
        return byKey.values.toList()
    }

    fun mergeAudiobookProgress(
        existing: Map<String, AudiobookProgress>,
        incoming: Map<String, AudiobookProgress>,
    ): Map<String, AudiobookProgress> {
        val merged = LinkedHashMap(existing)
        for ((feedId, item) in incoming) {
            val prev = merged[feedId]
            if (prev == null || item.updatedAtMs >= prev.updatedAtMs) {
                merged[feedId] = item
            }
        }
        return merged
    }
}

@Singleton
internal class OnduneBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localPlaylists: LocalPlaylistStore,
    private val podcastStore: PodcastSubscriptionStore,
    private val progressStore: AudiobookProgressStore,
    private val dao: OnduneDao,
    private val vault: CredentialVault,
    http: OkHttpClient,
) : BackupRepository {
    private val webDavClient = WebDavSyncClient(
        http.newBuilder().followRedirects(true).followSslRedirects(true).build(),
    )
    private val configJson = Json { ignoreUnknownKeys = true }

    override suspend fun exportBackupJson(deviceEqProfilesJson: String?): Pair<String, OnduneBackupSummary> =
        withContext(Dispatchers.IO) {
            val playlists = localPlaylists.playlists.value
            val podcasts = podcastStore.feeds.value
            val progress = progressStore.progress.value
            val offsets = dao.allOffsets().associate { it.mid to it.offsetMs }
            val dspMap = snapshotPrefs("ondune_dsp_prefs")
            val uiMap = snapshotPrefs("ondune_ui_prefs")
            val now = System.currentTimeMillis()
            val bundle = OnduneBackupBundle(
                schemaVersion = OnduneBackupBundle.CURRENT_SCHEMA_VERSION,
                appVersion = "1.0.0",
                exportedAtMs = now,
                localPlaylists = playlists,
                podcastFeeds = podcasts,
                audiobookProgress = progress,
                lyricOffsets = offsets,
                dspPrefs = dspMap,
                deviceEqProfilesJson = deviceEqProfilesJson,
                uiPrefs = uiMap,
            )
            val encoded = OnduneBackupCodec.encode(bundle)
            val summary = OnduneBackupSummary(
                playlistCount = playlists.size,
                podcastCount = podcasts.size,
                audiobookProgressCount = progress.size,
                lyricOffsetCount = offsets.size,
                exportedAtMs = now,
            )
            encoded to summary
        }

    override suspend fun importBackupJson(
        rawJson: String,
        onRestoreDeviceEq: (String) -> Unit,
    ): OnduneBackupSummary = withContext(Dispatchers.IO) {
        val bundle = OnduneBackupCodec.decode(rawJson)
        localPlaylists.mergeAll(bundle.localPlaylists)
        podcastStore.mergeAll(bundle.podcastFeeds)
        progressStore.mergeAll(bundle.audiobookProgress)
        for ((mid, offset) in bundle.lyricOffsets) {
            dao.putOffset(OffsetRow(mid, offset.coerceIn(-5000L, 5000L)))
        }
        restorePrefs("ondune_dsp_prefs", bundle.dspPrefs)
        restorePrefs("ondune_ui_prefs", bundle.uiPrefs)
        bundle.deviceEqProfilesJson?.takeIf { it.isNotBlank() }?.let(onRestoreDeviceEq)
        OnduneBackupSummary(
            playlistCount = bundle.localPlaylists.size,
            podcastCount = bundle.podcastFeeds.size,
            audiobookProgressCount = bundle.audiobookProgress.size,
            lyricOffsetCount = bundle.lyricOffsets.size,
            exportedAtMs = bundle.exportedAtMs,
        )
    }

    override suspend fun loadWebDavConfig(): WebDavConfig {
        val raw = vault.loadRaw(WEBDAV_VAULT_SLOT) ?: return WebDavConfig()
        return runCatching { configJson.decodeFromString(WebDavConfig.serializer(), raw) }
            .getOrDefault(WebDavConfig())
    }

    override suspend fun saveWebDavConfig(config: WebDavConfig) {
        if (!config.isConfigured && config.serverUrl.isBlank()) {
            vault.clearSlot(WEBDAV_VAULT_SLOT)
        } else {
            vault.storeRaw(WEBDAV_VAULT_SLOT, configJson.encodeToString(WebDavConfig.serializer(), config))
        }
    }

    override suspend fun uploadToWebDav(deviceEqProfilesJson: String?): OnduneBackupSummary {
        val cfg = loadWebDavConfig()
        val (payload, summary) = exportBackupJson(deviceEqProfilesJson)
        webDavClient.upload(cfg, payload)
        return summary
    }

    override suspend fun restoreFromWebDav(onRestoreDeviceEq: (String) -> Unit): OnduneBackupSummary {
        val cfg = loadWebDavConfig()
        val payload = webDavClient.download(cfg)
        return importBackupJson(payload, onRestoreDeviceEq)
    }

    private fun snapshotPrefs(name: String): Map<String, String> {
        val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val out = linkedMapOf<String, String>()
        for ((k, v) in sp.all) {
            when (v) {
                is Boolean -> out[k] = "B:$v"
                is Int -> out[k] = "I:$v"
                is Long -> out[k] = "L:$v"
                is Float -> out[k] = "F:$v"
                is String -> out[k] = "S:$v"
            }
        }
        return out
    }

    private fun restorePrefs(name: String, entries: Map<String, String>) {
        if (entries.isEmpty()) return
        val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
        for ((k, tagged) in entries) {
            val type = tagged.substringBefore(':', "")
            val value = tagged.substringAfter(':', "")
            when (type) {
                "B" -> editor.putBoolean(k, value.toBooleanStrictOrNull() ?: continue)
                "I" -> editor.putInt(k, value.toIntOrNull() ?: continue)
                "L" -> editor.putLong(k, value.toLongOrNull() ?: continue)
                "F" -> editor.putFloat(k, value.toFloatOrNull() ?: continue)
                "S" -> editor.putString(k, value)
            }
        }
        editor.apply()
    }

    private companion object {
        const val WEBDAV_VAULT_SLOT = "webdav_sync_v1"
    }
}
