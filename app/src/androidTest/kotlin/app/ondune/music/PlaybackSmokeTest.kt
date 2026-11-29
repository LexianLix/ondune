package app.ondune.music

import android.app.Application
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.runner.AndroidJUnitRunner
import app.ondune.music.core.data.HomeRepository
import app.ondune.music.core.data.SettingsRepository
import app.ondune.music.core.data.SongDetailRepository
import app.ondune.music.core.model.MockDataMode
import app.ondune.music.core.player.PlayerController
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

import javax.inject.Inject

class OnduneTestRunner : AndroidJUnitRunner() {
    override fun newApplication(loader: ClassLoader, className: String, context: Context): Application =
        super.newApplication(loader, HiltTestApplication::class.java.name, context)
}

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PlaybackSmokeTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var home: HomeRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var details: SongDetailRepository
    @Inject lateinit var controller: PlayerController

    @Test fun bundledMockTracksUseTheNormalMedia3QueueAndPositionFlow(): Unit = runBlocking {
        hilt.inject()
        ActivityScenario.launch(MainActivity::class.java).use {
            val before = settings.settings.first()
            try {
                withTimeout(20_000L) {
                    settings.setMockDataMode(MockDataMode.ENABLED)
                    settings.useMockData.first { it }
                    val tracks = home.home().daily
                    assertEquals(30, tracks.size)
                    assertTrue(details.lyrics(tracks.first()).isWordByWord)
                    controller.playQueue(tracks, resume = false)
                    controller.state.first { it.isPlaying }
                    controller.positionMs.first { it > 100 }
                    controller.seekTo(20_000)
                    controller.positionMs.first { it >= 20_000 }
                    controller.playNext(tracks.last())
                    controller.state.first { it.queue.getOrNull(1)?.mid == tracks.last().mid }
                    controller.skipNext()
                    controller.state.first { it.queueIndex == 1 && it.song?.mid == tracks.last().mid }
                    controller.pause()
                    controller.state.first { !it.isPlaying }
                }
            } finally {
                controller.pause()
                settings.setMockDataMode(before.mockDataMode)
            }
        }
    }
}
