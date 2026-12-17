package app.ondune.music.core.data

import android.content.Context
import androidx.room.Room
import app.ondune.music.core.network.Gateway
import app.ondune.music.core.network.KuGouApi
import app.ondune.music.core.network.KuWoApi
import app.ondune.music.core.network.LoginProtocol
import app.ondune.music.core.network.NetEaseApi
import app.ondune.music.core.network.PodcastRssApi
import app.ondune.music.core.network.PublicWebApi
import app.ondune.music.core.network.ShareLinkParser
import app.ondune.music.core.network.StreamProtocol
import app.ondune.music.core.network.SubsonicApi
import app.ondune.music.core.network.XimalayaApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    @Provides @Singleton @AppScope
    fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides @Singleton
    fun http(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(true)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val original = chain.request()
            val req = if (original.header("User-Agent") == null) {
                original.newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    )
                    .build()
            } else original
            chain.proceed(req)
        }
        .build()

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): OnduneDatabase =
        Room.databaseBuilder(context, OnduneDatabase::class.java, "ondune.db").build()

    @Provides fun dao(database: OnduneDatabase) = database.dao()
    @Provides @Singleton fun gateway(http: OkHttpClient) = Gateway(http)
    @Provides @Singleton fun web(http: OkHttpClient) = PublicWebApi(http)
    @Provides @Singleton fun login(http: OkHttpClient, gateway: Gateway) = LoginProtocol(http, gateway)
    @Provides @Singleton fun audio(gateway: Gateway) = StreamProtocol(gateway)
    @Provides @Singleton fun netEase(http: OkHttpClient) = NetEaseApi(http)
    @Provides @Singleton fun kuGou(http: OkHttpClient) = KuGouApi(http)
    @Provides @Singleton fun kuWo(http: OkHttpClient) = KuWoApi(http)
    @Provides @Singleton fun podcastRss(http: OkHttpClient) = PodcastRssApi(http)
    @Provides @Singleton fun ximalaya(http: OkHttpClient) = XimalayaApi(http)
    @Provides @Singleton fun subsonic(http: OkHttpClient) = SubsonicApi(http)
    @Provides @Singleton fun shareParser(http: OkHttpClient) = ShareLinkParser(http)
}

@Module
@InstallIn(SingletonComponent::class)
internal interface RepositoryBindings {
    @Binds fun auth(repository: AccountRepository): AuthRepository
    @Binds fun multiPlatform(repository: MultiPlatformCoordinator): MultiPlatformRepository
    @Binds fun home(repository: CatalogRepositories): HomeRepository
    @Binds fun browse(repository: CatalogRepositories): BrowseRepository
    @Binds fun search(repository: CatalogRepositories): SearchRepository
    @Binds fun library(repository: CatalogRepositories): LibraryRepository
    @Binds fun details(repository: CatalogRepositories): SongDetailRepository
    @Binds fun settings(repository: RoomSettings): SettingsRepository
    @Binds fun history(repository: RoomHistory): PlaybackHistory
    @Binds fun downloads(repository: EncryptedDownloads): DownloadRepository
    @Binds fun streams(resolver: MediaAccess): PlaybackStreamResolver
    @Binds fun backup(manager: OnduneBackupManager): BackupRepository
}
