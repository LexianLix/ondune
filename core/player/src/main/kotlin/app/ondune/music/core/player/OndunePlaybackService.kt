package app.ondune.music.core.player

import android.app.PendingIntent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.ondune.music.core.data.LibraryRepository
import app.ondune.music.core.model.RepeatMode
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
@OptIn(UnstableApi::class)
class OndunePlaybackService : MediaSessionService() {
    companion object {
        private const val CMD_CYCLE_MODE = "app.ondune.music.cmd.CYCLE_PLAY_MODE"
        private const val CMD_TOGGLE_LIKE = "app.ondune.music.cmd.TOGGLE_LIKE"
    }

    @Inject internal lateinit var controller: MediaPlayer
    @Inject lateinit var libraryRepository: LibraryRepository

    private lateinit var session: MediaSession
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var localLikedMap = mutableMapOf<String, Boolean>()

    override fun onCreate() {
        super.onCreate()
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val modeCmd = SessionCommand(CMD_CYCLE_MODE, Bundle.EMPTY)
        val likeCmd = SessionCommand(CMD_TOGGLE_LIKE, Bundle.EMPTY)

        session = MediaSession.Builder(this, controller.engine).apply {
            if (launch != null) setSessionActivity(
                PendingIntent.getActivity(this@OndunePlaybackService, 0, launch, PendingIntent.FLAG_IMMUTABLE)
            )
            setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controllerInfo: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val availablePlayer = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                        .remove(Player.COMMAND_SET_MEDIA_ITEM)
                        .build()
                    val availableSession = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(modeCmd)
                        .add(likeCmd)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailablePlayerCommands(availablePlayer)
                        .setAvailableSessionCommands(availableSession)
                        .setCustomLayout(buildCustomButtons())
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controllerInfo: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        CMD_CYCLE_MODE -> {
                            serviceScope.launch {
                                val st = controller.state.value
                                when {
                                    st.shuffle -> {
                                        controller.setShuffle(false)
                                        controller.setRepeat(RepeatMode.ALL)
                                    }
                                    st.repeatMode == RepeatMode.ONE -> {
                                        controller.setRepeat(RepeatMode.OFF)
                                        controller.setShuffle(true)
                                    }
                                    else -> {
                                        controller.setRepeat(RepeatMode.ONE)
                                    }
                                }
                                refreshCustomLayout()
                            }
                        }
                        CMD_TOGGLE_LIKE -> {
                            val song = controller.state.value.song
                            if (song != null) {
                                val currentlyLiked = localLikedMap[song.mid] ?: song.isLiked
                                val nextLiked = !currentlyLiked
                                localLikedMap[song.mid] = nextLiked
                                refreshCustomLayout()
                                serviceScope.launch {
                                    runCatching { libraryRepository.setLiked(song, nextLiked) }
                                        .onFailure {
                                            localLikedMap[song.mid] = currentlyLiked
                                            refreshCustomLayout()
                                        }
                                }
                            }
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
        }.build()
        addSession(session)

        serviceScope.launch {
            controller.state
                .map { Triple(it.song?.mid, it.repeatMode, it.shuffle) }
                .distinctUntilChanged()
                .collect { refreshCustomLayout() }
        }
    }

    private fun buildCustomButtons(): List<CommandButton> {
        val st = controller.state.value
        val song = st.song
        val liked = song?.let { localLikedMap[it.mid] ?: it.isLiked } ?: false

        val modeIcon = when {
            st.shuffle -> R.drawable.ic_media_shuffle
            st.repeatMode == RepeatMode.ONE -> R.drawable.ic_media_repeat_one
            else -> R.drawable.ic_media_repeat
        }
        val modeLabel = when {
            st.shuffle -> "随机播放"
            st.repeatMode == RepeatMode.ONE -> "单曲循环"
            else -> "列表循环"
        }

        val modeButton = CommandButton.Builder()
            .setDisplayName(modeLabel)
            .setIconResId(modeIcon)
            .setSessionCommand(SessionCommand(CMD_CYCLE_MODE, Bundle.EMPTY))
            .build()

        val likeButton = CommandButton.Builder()
            .setDisplayName(if (liked) "取消喜欢" else "喜欢")
            .setIconResId(if (liked) R.drawable.ic_media_heart_filled else R.drawable.ic_media_heart_outline)
            .setSessionCommand(SessionCommand(CMD_TOGGLE_LIKE, Bundle.EMPTY))
            .build()

        return listOf(modeButton, likeButton)
    }

    private fun refreshCustomLayout() {
        if (::session.isInitialized) {
            runCatching { session.setCustomLayout(buildCustomButtons()) }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onDestroy() {
        serviceScope.cancel()
        if (::session.isInitialized) {
            removeSession(session)
            session.release()
        }
        super.onDestroy()
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal interface PlayerBindings {
    @Binds fun playback(player: MediaPlayer): PlayerController
}
