package app.ondune.music

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OnduneApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }
}
