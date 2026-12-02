package app.ondune.music.core.data

import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.UserProfile
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.NetEaseSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class MultiPlatformAccountHub @Inject constructor(
    private val vault: CredentialVault,
    private val netEaseApi: NetEaseApi,
    @AppScope scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private var cachedNetEase: NetEaseSession? = null

    private val _netEaseState = MutableStateFlow<AuthState>(AuthState.Loading)
    val netEaseState: StateFlow<AuthState> = _netEaseState.asStateFlow()

    init {
        scope.launch { restoreNetEase() }
    }

    private suspend fun restoreNetEase() {
        val loaded = runCatching {
            vault.loadRaw(SLOT_NETEASE)?.let { json.decodeFromString<NetEaseSession>(it) }
        }.getOrNull()
        if (loaded == null) {
            _netEaseState.value = AuthState.SignedOut
            return
        }
        lock.withLock { cachedNetEase = loaded }
        _netEaseState.value = AuthState.SignedIn(loaded.toUserProfile())
    }

    suspend fun currentNetEaseCookie(): String? = lock.withLock { cachedNetEase?.cookieHeader }

    suspend fun currentNetEaseSession(): NetEaseSession? = lock.withLock { cachedNetEase }

    suspend fun loginNetEaseWithCookie(rawCookie: String): UserProfile {
        val verified = netEaseApi.verifyCookie(rawCookie)
        lock.withLock {
            cachedNetEase = verified
            vault.storeRaw(SLOT_NETEASE, json.encodeToString(NetEaseSession.serializer(), verified))
        }
        val profile = verified.toUserProfile()
        _netEaseState.value = AuthState.SignedIn(profile)
        return profile
    }

    suspend fun refreshNetEase(): UserProfile {
        val current = lock.withLock { cachedNetEase }
            ?: throw OnduneException(FailureKind.SIGN_IN_REQUIRED, "尚未登录网易云音乐账号")
        return try {
            val verified = netEaseApi.verifyCookie(current.cookieHeader)
            lock.withLock {
                cachedNetEase = verified
                vault.storeRaw(SLOT_NETEASE, json.encodeToString(NetEaseSession.serializer(), verified))
            }
            val profile = verified.toUserProfile()
            _netEaseState.value = AuthState.SignedIn(profile)
            profile
        } catch (e: OnduneException) {
            if (e.kind == FailureKind.SESSION_EXPIRED) {
                _netEaseState.value = AuthState.Expired
            }
            throw e
        }
    }

    suspend fun signOutNetEase() {
        lock.withLock {
            cachedNetEase = null
            vault.clearSlot(SLOT_NETEASE)
        }
        _netEaseState.value = AuthState.SignedOut
    }

    private companion object {
        const val SLOT_NETEASE = "session_netease_v1"
    }
}
