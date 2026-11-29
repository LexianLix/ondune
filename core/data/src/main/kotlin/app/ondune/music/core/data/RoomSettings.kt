package app.ondune.music.core.data

import androidx.room.withTransaction
import app.ondune.music.core.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RoomSettings @Inject constructor(
    private val database: OnduneDatabase,
    private val dao: OnduneDao,
    auth: AuthRepository,
    @AppScope scope: CoroutineScope,
) : SettingsRepository {
    override val settings = dao.settings().map { it?.settings() ?: UserSettings() }.distinctUntilChanged()
    override val useMockData = combine(settings, auth.state) { preferences, state ->
        when (preferences.mockDataMode) {
            MockDataMode.AUTO -> state !is AuthState.SignedIn
            MockDataMode.ENABLED -> true
            MockDataMode.DISABLED -> false
        }
    }.stateIn(scope, SharingStarted.Eagerly, true)

    override suspend fun setMockDataMode(mode: MockDataMode) = change { copy(mockMode = mode.name) }
    override suspend fun setPreferredQuality(quality: AudioQuality) = change { copy(quality = quality.name) }
    override suspend fun setRememberPlayback(enabled: Boolean) = change { copy(remember = enabled) }

    private suspend fun change(update: SettingsRow.() -> SettingsRow) = database.withTransaction {
        val previous = dao.currentSettings() ?: SettingsRow()
        dao.putSettings(previous.update())
    }
}
