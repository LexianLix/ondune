package app.ondune.music.ui.state

import android.content.Context
import app.ondune.music.ui.theme.UiPreferencesStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppUiModule {
    @Provides
    @Singleton
    fun provideUiPreferencesStore(@ApplicationContext context: Context): UiPreferencesStore =
        UiPreferencesStore(context)
}
