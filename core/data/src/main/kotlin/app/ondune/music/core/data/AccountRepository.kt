package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.LoginProtocol
import app.ondune.music.core.network.MusicSession
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class AccountRepository @Inject constructor(
    private val vault: CredentialVault,
    private val login: LoginProtocol,
    @AppScope scope: CoroutineScope,
) : AuthRepository {
    private val mutableState = MutableStateFlow<AuthState>(AuthState.Loading)
    override val state = mutableState.asStateFlow()
    private val mutex = Mutex()
    private var credentials: MusicSession? = null
    private var attempt: LoginProtocol.Attempt? = null
    private var displayed: QrLoginSession? = null
    private var lastPollAt = 0L

    private val started = scope.launch {
        try {
            credentials = vault.load()
            val loaded = credentials
            mutableState.value = loaded?.let {
                if (it.expiresAtMs?.let { expiry -> expiry <= System.currentTimeMillis() } == true)
                    AuthState.Expired else AuthState.SignedIn(it.profile())
            } ?: AuthState.SignedOut

            // Auto-hydrate missing real nickname & avatar for already-signed-in sessions
            if (loaded != null && mutableState.value is AuthState.SignedIn &&
                (loaded.nickName.isNullOrBlank() || loaded.avatarUrl.isNullOrBlank())
            ) {
                scope.launch {
                    runCatching { login.resolveProfileWithEuin(loaded) }.onSuccess { (profile, euin) ->
                        val enriched = loaded.withProfile(profile, euin)
                        mutex.withLock {
                            if (credentials?.id == loaded.id) {
                                save(enriched, enriched.profile())
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.value = AuthState.Expired
        }
    }

    override suspend fun beginQrLogin(provider: LoginProvider): QrLoginSession = locked {
        val created = login.begin(provider)
        attempt = created
        lastPollAt = 0L
        created.session.also { displayed = it }
    }

    override suspend fun pollQrLogin(sessionId: String): QrLoginSession = locked {
        val present = displayed?.takeIf { it.id == sessionId } ?: fail(FailureKind.UNAVAILABLE, "二维码会话已结束")
        val active = attempt ?: return@locked present
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastPollAt > 0 && now - lastPollAt < present.pollIntervalMs) return@locked present
        lastPollAt = now
        val result = login.poll(active)
        if (result.credentials != null) {
            val session = checkNotNull(result.credentials)
            val (resolvedProfile, euin) = runCatching { login.resolveProfileWithEuin(session) }
                .getOrElse { session.profile() to session.encryptedId }
            val enriched = session.withProfile(resolvedProfile, euin)
            save(enriched, enriched.profile())
        }
        if (result.status in setOf(QrLoginStatus.COMPLETED, QrLoginStatus.EXPIRED, QrLoginStatus.CANCELLED)) attempt = null
        present.copy(status = result.status).also { displayed = it }
    }

    override suspend fun cancelQrLogin(sessionId: String) = locked {
        val previous = displayed?.takeIf { it.id == sessionId }
        if (previous != null && attempt != null) {
            attempt = null
            displayed = previous.copy(status = QrLoginStatus.CANCELLED)
        }
    }

    override suspend fun sendPhoneCode(phone: String, countryCode: Int): PhoneAuthCodeResult = locked {
        try {
            login.sendPhoneCode(phone, countryCode)
        } catch (e: IllegalArgumentException) {
            fail(FailureKind.SIGN_IN_REQUIRED, e.message ?: "请输入有效的手机号")
        }
    }

    override suspend fun loginWithPhone(phone: String, authCode: String): UserProfile = locked {
        val session = try {
            login.loginWithPhone(phone, authCode)
        } catch (e: IllegalArgumentException) {
            fail(FailureKind.SIGN_IN_REQUIRED, e.message ?: "请输入有效的手机号与验证码")
        }
        val (profile, euin) = runCatching { login.resolveProfileWithEuin(session) }
            .getOrElse { session.profile() to session.encryptedId }
        val enriched = session.withProfile(profile, euin)
        save(enriched, enriched.profile())
        attempt = null
        displayed = null
        enriched.profile()
    }

    override suspend fun importCookie(cookie: String): UserProfile = locked {
        val session = try {
            MusicSession.fromCookie(cookie)
        } catch (_: IllegalArgumentException) {
            fail(FailureKind.SIGN_IN_REQUIRED, "Cookie 缺少有效的账号 ID 或 musickey")
        }
        val (profile, euin) = runCatching { login.resolveProfileWithEuin(session) }
            .getOrElse { session.profile() to session.encryptedId }
        val enriched = session.withProfile(profile, euin)
        save(enriched, enriched.profile())
        attempt = null
        displayed = null
        enriched.profile()
    }

    override suspend fun refresh(): UserProfile = locked {
        val current = credentials ?: fail(FailureKind.SIGN_IN_REQUIRED, "请先登录 QQ 音乐")
        val renewed = runCatching { renew(current) }.getOrElse { current }
        val (profile, euin) = runCatching { login.resolveProfileWithEuin(renewed) }
            .getOrElse { renewed.profile() to renewed.encryptedId }
        val enriched = renewed.withProfile(profile, euin)
        save(enriched, enriched.profile())
        enriched.profile()
    }

    override suspend fun signOut() = locked {
        vault.clear()
        attempt = null
        displayed = null
        credentials = null
        mutableState.value = AuthState.SignedOut
    }

    suspend fun <T> authorized(readOnly: Boolean = true, block: suspend (MusicSession) -> T): T {
        val current = locked {
            val stored = credentials ?: fail(FailureKind.SIGN_IN_REQUIRED, "请先登录 QQ 音乐")
            if (stored.expiresAtMs?.let { it <= System.currentTimeMillis() + 60_000 } == true ||
                state.value == AuthState.Expired) renew(stored) else stored
        }
        try {
            return block(current)
        } catch (e: OnduneException) {
            if (e.kind != FailureKind.SESSION_EXPIRED) throw e
            val updated = locked {
                val latest = credentials ?: fail(FailureKind.SIGN_IN_REQUIRED, "请重新登录")
                if (latest.id != current.id) fail(FailureKind.SIGN_IN_REQUIRED, "账号已变更")
                if (!readOnly) {
                    if (latest === current) mutableState.value = AuthState.Expired
                    throw e
                }
                if (latest === current) renew(current) else latest
            }
            return block(updated)
        }
    }

    private suspend fun renew(session: MusicSession): MusicSession {
        val updated = try {
            login.refresh(session)
        } catch (error: OnduneException) {
            if (error.kind != FailureKind.NETWORK) mutableState.value = AuthState.Expired
            throw error
        }
        save(updated, (state.value as? AuthState.SignedIn)?.user ?: updated.profile())
        return updated
    }

    private suspend fun save(session: MusicSession, profile: UserProfile) = withContext(NonCancellable) {
        vault.store(session)
        credentials = session
        mutableState.value = AuthState.SignedIn(profile)
    }

    private suspend fun <T> locked(block: suspend () -> T): T {
        started.join()
        return mutex.withLock { block() }
    }
}

internal fun fail(kind: FailureKind, detail: String): Nothing = throw OnduneException(kind, detail)
