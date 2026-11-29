package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.StreamProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
internal class EncryptedDownloads @Inject constructor(
    private val dao: OnduneDao,
    private val media: MediaAccess,
    private val auth: AuthRepository,
    private val settings: SettingsRepository,
    client: OkHttpClient,
    @AppScope private val scope: CoroutineScope,
) : DownloadRepository {
    private val http = client.newBuilder().followRedirects(false).followSslRedirects(false).build()
    private val mutex = Mutex()
    private val jobs = HashMap<String, Job>()
    private val ready = scope.launch(Dispatchers.IO) {
        dao.interruptedDownloads().forEach { previous ->
            media.cacheFile(previous.id).delete()
            partial(previous.id).delete()
            dao.putDownload(previous.copy(status = DownloadStatus.FAILED.name, error = FailureKind.DEVICE.name))
        }
    }

    override val tasks: Flow<List<DownloadTask>> = combine(auth.state, settings.useMockData) { account, mock ->
        (account as? AuthState.SignedIn)?.user?.id?.takeUnless { mock }
    }.distinctUntilChanged().flatMapLatest { id ->
        id?.let { dao.downloads(it).map { rows -> rows.map(DownloadRow::model) } } ?: flowOf(emptyList())
    }

    override suspend fun enqueue(song: Song, quality: AudioQuality): String {
        ready.join()
        val owner = owner()
        if (settings.useMockData.value || quality !in ENCRYPTED_QUALITIES) {
            fail(FailureKind.UNAVAILABLE, "当前曲目或音质没有可保存的加密缓存")
        }
        val id = media.id(owner, song.mid, quality)
        return mutex.withLock {
            val existing = dao.download(id)
            if (jobs[id]?.isActive == true || existing?.status == DownloadStatus.COMPLETED.name &&
                media.cacheFile(id).length() == existing.downloaded) return@withLock id
            val row = DownloadRow(id, owner, song.mid, quality.name, DownloadStatus.QUEUED.name)
            dao.putDownload(row)
            jobs[id] = scope.launch(Dispatchers.IO) { run(row, song, quality) }
            id
        }
    }

    override suspend fun remove(taskId: String) {
        ready.join()
        val owner = owner()
        mutex.withLock {
            val row = dao.download(taskId) ?: return
            if (row.account != owner) fail(FailureKind.FORBIDDEN, "此缓存属于其他账号")
            jobs.remove(taskId)?.cancelAndJoin()
            withContext(Dispatchers.IO) {
                Files.deleteIfExists(partial(taskId).toPath())
                Files.deleteIfExists(media.cacheFile(taskId).toPath())
            }
            dao.deleteDownload(taskId)
        }
    }

    private suspend fun run(row: DownloadRow, song: Song, quality: AudioQuality) {
        val temporary = partial(row.id)
        val final = media.cacheFile(row.id)
        try {
            val grant = media.download(song, quality)
            val url = grant.location.toHttpUrl()
            if (grant.encryptedKey == null || !StreamProtocol.allowedMediaUrl(url)) {
                fail(FailureKind.FORBIDDEN, "QQ 音乐未提供加密下载流")
            }
            val request = Request.Builder().url(url).header("Accept-Encoding", "identity").build()
            val call = http.newCall(request)
            val response = open(call)
            response.use {
                if (it.code != 200) fail(FailureKind.NETWORK, "缓存服务返回 HTTP ${it.code}")
                val body = it.body ?: fail(FailureKind.INVALID_RESPONSE, "缓存流为空")
                val size = body.contentLength().takeIf { length -> length >= 0 }
                if (size != null && size > MAX_BYTES) fail(FailureKind.DEVICE, "单首加密缓存超出大小上限")
                Files.createDirectories(temporary.toPath().parent)
                var progress = row.copy(status = DownloadStatus.DOWNLOADING.name, total = size)
                dao.putDownload(progress)
                var copied = 0L
                temporary.outputStream().buffered().use { output ->
                    val input = body.byteStream()
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (owner() != row.account || settings.useMockData.value) fail(FailureKind.FORBIDDEN, "当前账号已改变")
                        val read = input.read(buffer)
                        if (read < 0) break
                        copied += read
                        if (copied > MAX_BYTES) fail(FailureKind.DEVICE, "单首加密缓存超出大小上限")
                        output.write(buffer, 0, read)
                        if (copied - progress.downloaded >= 256 * 1024) {
                            progress = progress.copy(downloaded = copied)
                            dao.putDownload(progress)
                        }
                    }
                }
                if (copied == 0L || size != null && copied != size) fail(FailureKind.NETWORK, "加密缓存下载不完整")
                currentCoroutineContext().ensureActive()
                withContext(NonCancellable) {
                    Files.move(temporary.toPath(), final.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                    try {
                        dao.putDownload(progress.copy(status = DownloadStatus.COMPLETED.name, downloaded = copied, total = copied))
                    } catch (e: Exception) {
                        Files.deleteIfExists(final.toPath())
                        throw e
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            dao.putDownload(row.copy(status = DownloadStatus.FAILED.name,
                error = ((e as? OnduneException)?.kind ?: FailureKind.NETWORK).name))
        } finally {
            temporary.delete()
        }
    }

    private suspend fun open(call: Call): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { continuation.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response) { _, unused, _ -> unused.close() }
            }
        })
    }

    private fun owner() = (auth.state.value as? AuthState.SignedIn)?.user?.id
        ?: fail(FailureKind.SIGN_IN_REQUIRED, "请先登录 QQ 音乐")

    private fun partial(id: String) = media.cacheFile(id).let { java.io.File(it.parentFile, "${it.name}.part") }

    private companion object {
        const val MAX_BYTES = 128L * 1024 * 1024
        val ENCRYPTED_QUALITIES = setOf(AudioQuality.HQ_320, AudioQuality.SQ_FLAC, AudioQuality.MASTER)
    }
}
