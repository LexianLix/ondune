package app.ondune.music.core.player

import android.app.PendingIntent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

@AndroidEntryPoint
@OptIn(UnstableApi::class)
class OndunePlaybackService : MediaSessionService() {
    @Inject internal lateinit var controller: MediaPlayer
    private lateinit var session: MediaSession

    override fun onCreate() {
        super.onCreate()
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        session = MediaSession.Builder(this, controller.engine).apply {
            if (launch != null) setSessionActivity(
                PendingIntent.getActivity(this@OndunePlaybackService, 0, launch, PendingIntent.FLAG_IMMUTABLE)
            )
            setCallback(object : MediaSession.Callback {
                override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                    val available = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS).remove(Player.COMMAND_SET_MEDIA_ITEM).build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailablePlayerCommands(available).build()
                }
            })
        }.build()
        addSession(session)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onDestroy() {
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
