package app.ondune.music.core.model

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: UserProfile) : AuthState
    data object Expired : AuthState
}

data class PlatformAccountState(
    val source: AudioSource,
    val authState: AuthState = AuthState.SignedOut,
)

enum class LoginProvider { QQ, WECHAT }
enum class QrLoginStatus { WAITING_FOR_SCAN, WAITING_FOR_CONFIRMATION, COMPLETED, EXPIRED, CANCELLED }

enum class PhoneAuthCodeStatus { SENT, CAPTCHA_REQUIRED, RATE_LIMITED }
data class PhoneAuthCodeResult(
    val status: PhoneAuthCodeStatus,
    val securityUrl: String? = null,
)

data class QrLoginSession(
    val id: String,
    val provider: LoginProvider,
    val imageUrl: String? = null,
    val imageBase64: String? = null,
    val expiresAtMs: Long,
    val pollIntervalMs: Long = 3_000,
    val status: QrLoginStatus = QrLoginStatus.WAITING_FOR_SCAN,
) {
    override fun toString() = "QrLoginSession(provider=$provider, status=$status, expiresAtMs=$expiresAtMs)"
}

data class NetEaseQrSession(
    val unikey: String,
    val qrUrl: String,
    val status: QrLoginStatus = QrLoginStatus.WAITING_FOR_SCAN,
    val scannedNickname: String? = null,
)

data class SubsonicServerInfo(
    val serverUrl: String,
    val username: String,
    val displayName: String = "Navidrome 私有云",
)

enum class MockDataMode { AUTO, ENABLED, DISABLED }

data class UserSettings(
    val mockDataMode: MockDataMode = MockDataMode.AUTO,
    val preferredQuality: AudioQuality = AudioQuality.STANDARD_128,
    val rememberPlayback: Boolean = true,
)

data class RecentPlay(val song: Song, val playedAtMs: Long, val positionMs: Long)
enum class DownloadStatus { QUEUED, DOWNLOADING, COMPLETED, FAILED }
data class DownloadTask(
    val id: String,
    val songMid: String,
    val quality: AudioQuality,
    val status: DownloadStatus,
    val downloadedBytes: Long = 0,
    val totalBytes: Long? = null,
    val error: FailureKind? = null,
)
