package app.ondune.music.core.data

import app.ondune.music.core.model.AuthState
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.NetEaseQrSession
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.QrLoginStatus
import app.ondune.music.core.model.UserProfile
import app.ondune.music.core.network.KuGouApi
import app.ondune.music.core.network.KuGouSession
import app.ondune.music.core.network.KuWoApi
import app.ondune.music.core.network.KuWoSession
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.NetEaseQrStatus
import app.ondune.music.core.network.NetEaseSession
import app.ondune.music.core.network.SubsonicApi
import app.ondune.music.core.network.SubsonicSession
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
    private val subsonicApi: SubsonicApi,
    @AppScope private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    private var cachedNetEase: NetEaseSession? = null
    private var cachedKuGou: KuGouSession? = null
    private var cachedKuWo: KuWoSession? = null
    private var cachedXimalaya: XimalayaSession? = null
    private var cachedSubsonic: SubsonicSession? = null

    private val _netEaseState = MutableStateFlow<AuthState>(AuthState.Loading)
    val netEaseState: StateFlow<AuthState> = _netEaseState.asStateFlow()

    private val _kuGouState = MutableStateFlow<AuthState>(AuthState.Loading)
    val kuGouState: StateFlow<AuthState> = _kuGouState.asStateFlow()

    private val _kuWoState = MutableStateFlow<AuthState>(AuthState.Loading)
    val kuWoState: StateFlow<AuthState> = _kuWoState.asStateFlow()

    private val _ximalayaState = MutableStateFlow<AuthState>(AuthState.Loading)
    val ximalayaState: StateFlow<AuthState> = _ximalayaState.asStateFlow()

    private val _subsonicState = MutableStateFlow<AuthState>(AuthState.Loading)
    val subsonicState: StateFlow<AuthState> = _subsonicState.asStateFlow()

    init {
        scope.launch { restoreAll() }
    }

    private suspend fun restoreAll() {
        val ne = runCatching { vault.loadRaw(SLOT_NETEASE)?.let { json.decodeFromString<NetEaseSession>(it) } }.getOrNull()
        val kg = runCatching { vault.loadRaw(SLOT_KUGOU)?.let { json.decodeFromString<KuGouSession>(it) } }.getOrNull()
        val kw = runCatching { vault.loadRaw(SLOT_KUWO)?.let { json.decodeFromString<KuWoSession>(it) } }.getOrNull()
        val xm = runCatching { vault.loadRaw(SLOT_XIMALAYA)?.let { json.decodeFromString<XimalayaSession>(it) } }.getOrNull()
        val sub = runCatching { vault.loadRaw(SLOT_SUBSONIC)?.let { json.decodeFromString<SubsonicSession>(it) } }.getOrNull()
        lock.withLock {
            cachedNetEase = ne
            cachedKuGou = kg
            cachedKuWo = kw
            cachedXimalaya = xm
            cachedSubsonic = sub
        }
        _netEaseState.value = ne?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _kuGouState.value = kg?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _kuWoState.value = kw?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _ximalayaState.value = xm?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut
        _subsonicState.value = sub?.let { AuthState.SignedIn(it.toUserProfile()) } ?: AuthState.SignedOut

        // Silent background keep-alive for NetEase token so MUSIC_U stays warm & never drops unexpectedly
        if (ne != null) {
            scope.launch { keepAliveNetEase() }
        }
    }

    suspend fun keepAliveNetEase() {
        val current = lock.withLock { cachedNetEase } ?: return
        val refreshedCookie = netEaseApi.refreshLogin(current.cookieHeader) ?: return
        val newMusicU = NetEaseApi.extractMusicU(refreshedCookie) ?: current.musicU
        val updated = current.copy(musicU = newMusicU, cookieHeader = refreshedCookie)
        lock.withLock {
            if (cachedNetEase?.userId == current.userId) {
                cachedNetEase = updated
                runCatching {
                    vault.storeRaw(SLOT_NETEASE, json.encodeToString(NetEaseSession.serializer(), updated))
                }
            }
        }
    }

    suspend fun currentNetEaseCookie(): String? = lock.withLock { cachedNetEase?.cookieHeader }
    suspend fun currentNetEaseSession(): NetEaseSession? = lock.withLock { cachedNetEase }
    suspend fun currentKuGouCookie(): String? = lock.withLock { cachedKuGou?.cookieHeader }
    suspend fun currentKuWoCookie(): String? = lock.withLock { cachedKuWo?.cookieHeader }
    suspend fun currentXimalayaCookie(): String? = lock.withLock { cachedXimalaya?.cookieHeader }
    suspend fun currentSubsonicSession(): SubsonicSession? = lock.withLock { cachedSubsonic }

    suspend fun beginNetEaseQr(): NetEaseQrSession {
        val key = netEaseApi.createQrKey()
        return NetEaseQrSession(
            unikey = key,
            qrUrl = netEaseApi.qrLoginUrl(key),
            status = QrLoginStatus.WAITING_FOR_SCAN,
        )
    }

    suspend fun pollNetEaseQr(session: NetEaseQrSession): NetEaseQrSession {
        val res = netEaseApi.pollQrStatus(session.unikey)
        return when (res.status) {
            NetEaseQrStatus.WAITING_SCAN -> session.copy(status = QrLoginStatus.WAITING_FOR_SCAN)
            NetEaseQrStatus.WAITING_CONFIRM -> session.copy(
                status = QrLoginStatus.WAITING_FOR_CONFIRMATION,
                scannedNickname = res.nickname ?: session.scannedNickname,
            )
            NetEaseQrStatus.EXPIRED -> session.copy(status = QrLoginStatus.EXPIRED)
            NetEaseQrStatus.COMPLETED -> {
                val verified = res.session
                    ?: throw OnduneException(FailureKind.INVALID_RESPONSE, "网易云扫码完成但未返回凭证")
                saveNetEaseSession(verified)
                session.copy(
                    status = QrLoginStatus.COMPLETED,
                    scannedNickname = verified.nickname,
                )
            }
        }
    }

    suspend fun sendNetEaseSmsCode(phone: String, ctcode: Int = 86) {
        netEaseApi.sendSmsCaptcha(phone, ctcode)
    }

    suspend fun loginNetEaseWithSms(phone: String, captcha: String, ctcode: Int = 86): UserProfile {
        val verified = netEaseApi.loginWithSmsCaptcha(phone, captcha, ctcode)
        return saveNetEaseSession(verified)
    }

    suspend fun loginNetEaseWithCookie(rawCookie: String): UserProfile {
        val verified = netEaseApi.verifyCookie(rawCookie)
        return saveNetEaseSession(verified)
    }

    private suspend fun saveNetEaseSession(verified: NetEaseSession): UserProfile {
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
            val refreshed = netEaseApi.refreshLogin(current.cookieHeader) ?: current.cookieHeader
            val verified = netEaseApi.verifyCookie(refreshed)
            saveNetEaseSession(verified)
        } catch (e: OnduneException) {
            // Only expire if server explicitly rejected MUSIC_U, never on network timeout!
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

    suspend fun loginSubsonic(serverUrl: String, username: String, password: String): UserProfile {
        val verified = subsonicApi.ping(serverUrl, username, password)
        lock.withLock {
            cachedSubsonic = verified
            vault.storeRaw(SLOT_SUBSONIC, json.encodeToString(SubsonicSession.serializer(), verified))
        }
        val profile = verified.toUserProfile()
        _subsonicState.value = AuthState.SignedIn(profile)
        return profile
    }

    suspend fun signOutSubsonic() {
        lock.withLock {
            cachedSubsonic = null
            vault.clearSlot(SLOT_SUBSONIC)
        }
        _subsonicState.value = AuthState.SignedOut
    }

    private companion object {
        const val SLOT_NETEASE = "session_netease_v1"
        const val SLOT_KUGOU = "session_kugou_v1"
        const val SLOT_KUWO = "session_kuwo_v1"
        const val SLOT_XIMALAYA = "session_ximalaya_v1"
        const val SLOT_SUBSONIC = "session_subsonic_v1"
    }
}
