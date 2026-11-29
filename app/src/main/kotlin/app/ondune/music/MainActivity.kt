package app.ondune.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.ondune.music.core.data.AuthRepository
import app.ondune.music.core.data.SettingsRepository
import app.ondune.music.core.model.AuthState
import app.ondune.music.core.player.PlayerController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var player: PlayerController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val account by auth.state.collectAsState()
            val mock by settings.useMockData.collectAsState()
            val playback by player.state.collectAsState()
            val status = when {
                account == AuthState.Loading -> "正在初始化"
                mock -> "模拟数据就绪"
                account is AuthState.SignedIn -> "账号已连接"
                else -> "等待登录"
            }
            MaterialTheme {
                Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
                    Text("Ondune 音潋\n$status\n${playback.song?.title.orEmpty()}")
                }
            }
        }
    }
}
