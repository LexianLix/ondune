package app.ondune.music.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.ContentDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import app.ondune.music.core.data.PlaybackStreamResolver
import app.ondune.music.core.model.AudioQuality
import app.ondune.music.core.model.AudioSource
import app.ondune.music.core.model.FailureKind
import app.ondune.music.core.model.OnduneException
import app.ondune.music.core.model.Song
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.IOException
import java.io.InterruptedIOException

@OptIn(UnstableApi::class)
internal class StreamDataSource(
    private val context: Context,
    private val song: Song,
    private val quality: AudioQuality,
    private val resolver: PlaybackStreamResolver,
    private val client: OkHttpClient,
    private val onFallbackResolved: (String, AudioSource?) -> Unit = { _, _ -> },
) : BaseDataSource(true) {
    private var source: DataSource? = null
    private var cipher: StreamCipher? = null
    private var opened = false
    private var position = 0L
    private var exposedUri: Uri? = null

    override fun open(dataSpec: DataSpec): Long {
        check(source == null)
        transferInitializing(dataSpec)
        val grant = try {
            runBlocking { resolver.resolve(song, quality) }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Media request interrupted")
        } catch (e: OnduneException) {
            throw IOException(e)
        }
        onFallbackResolved(song.mid, grant.fallbackSource)
        cipher = try {
            grant.encryptedKey?.let(Qmc2::cipher)
        } catch (_: IllegalArgumentException) {
            throw IOException(OnduneException(FailureKind.INVALID_RESPONSE, "QQ 音乐返回了不支持的流密钥"))
        }
        val endpoint = grant.cacheFile?.let(Uri::fromFile) ?: Uri.parse(grant.location)
        val origin = when {
            grant.cacheFile != null -> FileDataSource()
            endpoint.scheme.equals("content", ignoreCase = true) -> ContentDataSource(context)
            endpoint.scheme.equals("file", ignoreCase = true) -> FileDataSource()
            else -> OkHttpDataSource.Factory(client)
                .setUserAgent(grant.headers["User-Agent"] ?: "Ondune/0.9")
                .apply {
                    if (grant.headers.isNotEmpty()) setDefaultRequestProperties(grant.headers)
                }
                .createDataSource()
        }
        source = origin
        try {
            val spec = dataSpec.buildUpon().setUri(endpoint).build()
            val size = origin.open(spec)
            if (origin is HttpDataSource && dataSpec.position > 0 && origin.responseCode != 206) {
                throw IOException("The CDN did not honor the media range request")
            }
            position = dataSpec.position
            exposedUri = dataSpec.uri
            opened = true
            transferStarted(dataSpec)
            return size
        } catch (e: IOException) {
            close()
            throw e
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = checkNotNull(source).read(buffer, offset, length)
        if (read == C.RESULT_END_OF_INPUT || read == 0) return read
        cipher?.apply(position, buffer, offset, read)
        position += read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = exposedUri

    override fun close() {
        val origin = source
        source = null
        cipher = null
        exposedUri = null
        try {
            origin?.close()
        } finally {
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}
