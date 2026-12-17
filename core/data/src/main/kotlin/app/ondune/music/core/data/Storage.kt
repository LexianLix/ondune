package app.ondune.music.core.data

import androidx.room.*
import app.ondune.music.core.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Entity(tableName = "preferences")
internal data class SettingsRow(
    @PrimaryKey val id: Int = 0,
    val mockMode: String = MockDataMode.AUTO.name,
    val quality: String = AudioQuality.STANDARD_128.name,
    val remember: Boolean = true,
) {
    fun settings() = UserSettings(
        MockDataMode.entries.firstOrNull { it.name == mockMode } ?: MockDataMode.AUTO,
        AudioQuality.entries.firstOrNull { it.name == quality } ?: AudioQuality.STANDARD_128,
        remember,
    )
}

@Entity(tableName = "recent_plays", primaryKeys = ["scope", "mid"])
internal data class RecentRow(
    val scope: String,
    val mid: String,
    val song: String,
    val atMs: Long,
    val positionMs: Long,
)

@Entity(tableName = "lyric_offsets")
internal data class OffsetRow(@PrimaryKey val mid: String, val offsetMs: Long)

@Entity(tableName = "downloads", indices = [Index("account")])
internal data class DownloadRow(
    @PrimaryKey val id: String,
    val account: String,
    val mid: String,
    val quality: String,
    val status: String,
    val downloaded: Long = 0,
    val total: Long? = null,
    val error: String? = null,
) {
    fun model() = DownloadTask(
        id, mid, AudioQuality.valueOf(quality), DownloadStatus.valueOf(status),
        downloaded, total, error?.let(FailureKind::valueOf),
    )
}

@Dao
internal interface OnduneDao {
    @Query("SELECT * FROM preferences WHERE id = 0")
    fun settings(): Flow<SettingsRow?>

    @Query("SELECT * FROM preferences WHERE id = 0")
    suspend fun currentSettings(): SettingsRow?

    @Upsert suspend fun putSettings(row: SettingsRow)

    @Query("SELECT * FROM recent_plays WHERE scope = :scope ORDER BY atMs DESC LIMIT 100")
    fun recent(scope: String): Flow<List<RecentRow>>

    @Query("SELECT positionMs FROM recent_plays WHERE scope = :scope AND mid = :mid")
    suspend fun position(scope: String, mid: String): Long?

    @Upsert suspend fun putRecent(row: RecentRow)

    @Query("DELETE FROM recent_plays WHERE scope = :scope AND mid NOT IN (SELECT mid FROM recent_plays WHERE scope = :scope ORDER BY atMs DESC LIMIT 100)")
    suspend fun trimHistory(scope: String)

    @Query("SELECT offsetMs FROM lyric_offsets WHERE mid = :mid")
    fun offset(mid: String): Flow<Long?>

    @Query("SELECT * FROM lyric_offsets")
    suspend fun allOffsets(): List<OffsetRow>

    @Upsert suspend fun putOffset(row: OffsetRow)

    @Query("SELECT * FROM downloads WHERE account = :account ORDER BY id")
    fun downloads(account: String): Flow<List<DownloadRow>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun download(id: String): DownloadRow?

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING')")
    suspend fun interruptedDownloads(): List<DownloadRow>

    @Upsert suspend fun putDownload(row: DownloadRow)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)
}

@Database(entities = [SettingsRow::class, RecentRow::class, OffsetRow::class, DownloadRow::class], version = 1)
internal abstract class OnduneDatabase : RoomDatabase() {
    abstract fun dao(): OnduneDao
}

interface PlaybackHistory {
    suspend fun position(songMid: String): Long
    suspend fun record(song: Song, positionMs: Long)
}

@Singleton
internal class RoomHistory @Inject constructor(
    private val database: OnduneDatabase,
    private val dao: OnduneDao,
    private val auth: AuthRepository,
    private val settings: SettingsRepository,
) : PlaybackHistory {
    private val storageJson = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun scope(): String = if (settings.useMockData.value) "mock"
        else (auth.state.value as? AuthState.SignedIn)?.user?.id ?: "guest"

    fun recent(scope: String): Flow<List<RecentPlay>> = dao.recent(scope).map { rows ->
        rows.map { RecentPlay(storageJson.decodeFromString<Song>(it.song), it.atMs, it.positionMs) }
    }

    override suspend fun position(songMid: String): Long =
        if (dao.currentSettings()?.remember == false || auth.state.value == AuthState.Loading) 0
        else dao.position(scope(), songMid) ?: 0

    override suspend fun record(song: Song, positionMs: Long) {
        val key = scope()
        database.withTransaction {
            val resumeAt = if (dao.currentSettings()?.remember == false) 0 else positionMs.coerceAtLeast(0)
            dao.putRecent(RecentRow(key, song.mid, storageJson.encodeToString(Song.serializer(), song), System.currentTimeMillis(), resumeAt))
            dao.trimHistory(key)
        }
    }
}
