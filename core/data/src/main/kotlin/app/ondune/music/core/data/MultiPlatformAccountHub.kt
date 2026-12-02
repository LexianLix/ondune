package app.ondune.music.core.data

import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.UserProfile
import app.ondune.music.core.network.KuGouApi
import app.ondune.music.core.network.KuGouSession
import app.ondune.music.core.network.KuWoApi
import app.ondune.music.core.network.KuWoSession
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.NetEaseSession
import app.ondune.music.core.network.XimalayaApi
import app.ondune.music.core.network.XimalayaSession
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
    private val kuGouApi: KuGouApi,
    private val kuWoApi: KuWoApi,
    private val ximalayaApi: XimalayaApi,
    @AppScope scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    private var cachedNetEase: NetEaseSession? = null
    private var cachedKuGou: KuGouSession? = null
    private var cachedKuWo: KuWoSession? = null
    private var cachedXimalaya: XimalayaSession? = null

    private val _netEaseState = MutableStateFlow<AuthState>(AuthState.Loading)
    val netEaseState: StateFlow<AuthState> = _netEaseState.asStateFlow()

    private val _kuGouState = MutableStateFlow<AuthState>(AuthState.Loading)
    val kuGouState: StateFlow<AuthState> = _kuGouState.asStateFlow()

    private val _kuWoState = MutableStateFlow<AuthState>(AuthState.Loading)
    val kuWoState: StateFlow<AuthState> = _kuWoState.asStateFlow()

    private val _ximalayaState = MutableStateFlow<AuthState>(AuthState.Loading)
    val ximalayaState: StateFlow<AuthState> = _ximalayaState.asStateFlow()

    init {
        scope.launch { restoreAll() }
    }

    private suspend fun restoreAll() {
        val ne = runCatching { vault.loadRaw(SLOT_NETEASE)?.let { json.decodeFromString<NetEaseSession>(it) } }.getOrNull()
        val kg = runCatching { vault.loadRaw(SLOT_KUGOU)?.let { json.decodeFromString<KuGouSession>(it) } }.getOrNull()
        val kw = runCatching { vault.loadRaw(SLOT_KUWO)?.let { json.decodeFromString<KuWoSession>(it) } }.getOrNull()
        val xm = runCatching { vault.loadRaw(SLOT_XIMALAYA)?.let { json.decodeFromString<XimalayaSession>(it) } }.getOrNull()
        lock.withLock {
            cachedNetEase = ne
            cachedKuGou = kg
            cachedKuWo = kw
            cachedXimalaya = xm
        }
        _netEaseState.value = ne?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _kuGouState.value = kg?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _kuWoState.value = kw?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _ximalayaState.value = xm?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
    }

    suspend fun currentNetEaseCookie(): String? = lock.withLock { cachedNetEase?.cookieHeader }
    suspend fun currentNetEaseSession(): NetEaseSession? = lock.withLock { cachedNetEase }
    suspend fun currentKuGouCookie(): String? = lock.withLock { cachedKuGou?.cookieHeader }
    suspend fun currentKuWoCookie(): String? = lock.withLock { cachedKuWo?.cookieHeader }
    suspend fun currentXimalayaCookie(): String? = lock.withLock { cachedXimalaya?.cookieHeader }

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
            if (e.kind == FailureKind.SESSION_EXPIRED) _netEaseState.value = AuthState.Expired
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

    suspend fun loginKuGouWithCookie(rawCookie: String): UserProfile {
        val verified = kuGouApi.verifyCookie(rawCookie)
        lock.withLock {
            cachedKuGou = verified
            vault.storeRaw(SLOT_KUGOU, json.encodeToString(KuGouSession.serializer(), verified))
        }
        val profile = verified.toUserProfile()
        _kuGouState.value = AuthState.SignedIn(profile)
        return profile
    }

    suspend fun signOutKuGou() {
        lock.withLock {
            cachedKuGou = null
            vault.clearSlot(SLOT_KUGOU)
        }
        _kuGouState.value = AuthState.SignedOut
    }

    suspend fun loginKuWoWithCookie(rawCookie: String): UserProfile {
        val verified = kuWoApi.verifyCookie(rawCookie)
        lock.withLock {
            cachedKuWo = verified
            vault.storeRaw(SLOT_KUWO, json.encodeToString(KuWoSession.serializer(), verified))
        }
        val profile = verified.toUserProfile()
        _kuWoState.value = AuthState.SignedIn(profile)
        return profile
    }

    suspend fun signOutKuWo() {
        lock.withLock {
            cachedKuWo = null
            vault.clearSlot(SLOT_KUWO)
        }
        _kuWoState.value = AuthState.SignedOut
    }

    suspend fun loginXimalayaWithCookie(rawCookie: String): UserProfile {
        val verified = ximalayaApi.verifyCookie(rawCookie)
        lock.withLock {
            cachedXimalaya = verified
            vault.storeRaw(SLOT_XIMALAYA, json.encodeToString(XimalayaSession.serializer(), verified))
        }
        val profile = verified.toUserProfile()
        _ximalayaState.value = AuthState.SignedIn(profile)
        return profile
    }

    suspend fun signOutXimalaya() {
        lock.withLock {
            cachedXimalaya = null
            vault.clearSlot(SLOT_XIMALAYA)
        }
        _ximalayaState.value = AuthState.SignedOut
    }

    private companion object {
        const val SLOT_NETEASE = "session_netease_v1"
        const val SLOT_KUGOU = "session_kugou_v1"
        const val SLOT_KUWO = "session_kuwo_v1"
        const val SLOT_XIMALAYA = "session_ximalaya_v1"
    }
}
