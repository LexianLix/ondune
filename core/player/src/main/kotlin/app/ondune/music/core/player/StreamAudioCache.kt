package app.ondune.music.core.player

import app.ondune.music.core.model.AudioQuality
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos

/**
 * Pure cosine fade-out envelope for the final 15 seconds of a sleep timer
 * (timed countdown or end-of-track/episode stop) so music fades out gently instead of cutting abruptly.
 */
object SleepFadeCurve {
    const val DEFAULT_FADE_WINDOW_MS = 15_000L

    fun volumeMultiplier(remainingMs: Long, fadeWindowMs: Long = DEFAULT_FADE_WINDOW_MS): Float {
        if (fadeWindowMs <= 0L || remainingMs >= fadeWindowMs) return 1f
        if (remainingMs <= 0L) return 0.02f
        val progress = 1.0 - (remainingMs.toDouble() / fadeWindowMs.toDouble())
        val cosine = 0.5 * (1.0 + cos(PI * progress))
        return cosine.toFloat().coerceIn(0.02f, 1f)
    }
}

/**
 * Atomic, LRU-evicting disk cache for decrypted stream-while-playing audio.
 *
 * - Stores completed sequential stream reads as `<safeMid>_<quality>.bin`.
 * - Partial downloads go to `.part` files and are atomically promoted only on clean EOF.
 * - Touches `lastModified` on cache hits so least-recently-played files are evicted first.
 */
class StreamAudioCache(
    private val cacheDir: File,
    private val maxBytesProvider: () -> Long,
) {
    private val lock = Any()

    init {
        cacheDir.mkdirs()
        cleanupOrphanParts()
    }

    fun isEnabled(): Boolean = maxBytesProvider() > 0L

    fun getCachedFile(mid: String, quality: AudioQuality): File? {
        if (!isEnabled()) return null
        val file = targetFile(mid, quality)
        if (!file.isFile || file.length() <= 0L) return null
        file.setLastModified(System.currentTimeMillis())
        return file
    }

    fun beginWrite(mid: String, quality: AudioQuality): WriteSession? {
        if (!isEnabled()) return null
        return runCatching {
            cacheDir.mkdirs()
            val part = File(cacheDir, "${safeKey(mid, quality)}_${UUID.randomUUID().toString().take(6)}.part")
            val out = BufferedOutputStream(FileOutputStream(part), 32 * 1024)
            WriteSession(mid, quality, part, out)
        }.getOrNull()
    }

    fun stats(): StreamCacheStats = synchronized(lock) {
        val files = cacheFiles()
        StreamCacheStats(
            usedBytes = files.sumOf { it.length() },
            fileCount = files.size,
            limitBytes = maxBytesProvider().coerceAtLeast(0L),
        )
    }

    fun evictIfNeeded(): StreamCacheStats = synchronized(lock) {
        val limit = maxBytesProvider().coerceAtLeast(0L)
        val files = cacheFiles().sortedBy { it.lastModified() }.toMutableList()
        var total = files.sumOf { it.length() }
        if (limit == 0L) {
            files.forEach { it.delete() }
            return StreamCacheStats(usedBytes = 0L, fileCount = 0, limitBytes = 0L)
        }
        val iter = files.iterator()
        while (total > limit && iter.hasNext()) {
            val oldest = iter.next()
            val len = oldest.length()
            if (oldest.delete()) {
                total -= len
                iter.remove()
            }
        }
        StreamCacheStats(usedBytes = total.coerceAtLeast(0L), fileCount = files.size, limitBytes = limit)
    }

    fun clear(): StreamCacheStats = synchronized(lock) {
        cacheDir.listFiles()?.forEach { it.delete() }
        StreamCacheStats(usedBytes = 0L, fileCount = 0, limitBytes = maxBytesProvider().coerceAtLeast(0L))
    }

    inner class WriteSession internal constructor(
        private val mid: String,
        private val quality: AudioQuality,
        private val partFile: File,
        private val output: BufferedOutputStream,
    ) {
        private var closed = false
        private var writtenBytes = 0L

        fun write(buffer: ByteArray, offset: Int, length: Int) {
            if (closed || length <= 0) return
            runCatching {
                output.write(buffer, offset, length)
                writtenBytes += length
            }.onFailure {
                abort()
            }
        }

        fun commit(): File? {
            if (closed) return null
            closed = true
            return runCatching {
                output.flush()
                output.close()
                if (writtenBytes < MIN_VALID_AUDIO_BYTES) {
                    partFile.delete()
                    return null
                }
                synchronized(lock) {
                    val dest = targetFile(mid, quality)
                    if (dest.exists()) dest.delete()
                    val promoted = if (partFile.renameTo(dest)) {
                        dest
                    } else {
                        partFile.copyTo(dest, overwrite = true)
                        partFile.delete()
                        dest
                    }
                    promoted.setLastModified(System.currentTimeMillis())
                    evictIfNeeded()
                    promoted
                }
            }.getOrElse {
                runCatching { output.close() }
                partFile.delete()
                null
            }
        }

        fun abort() {
            if (closed) return
            closed = true
            runCatching { output.close() }
            partFile.delete()
        }
    }

    private fun cleanupOrphanParts() {
        runCatching {
            cacheDir.listFiles { _, name -> name.endsWith(".part") }?.forEach { it.delete() }
        }
    }

    private fun cacheFiles(): List<File> =
        cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".bin") }?.toList().orEmpty()

    private fun targetFile(mid: String, quality: AudioQuality): File =
        File(cacheDir, "${safeKey(mid, quality)}.bin")

    private fun safeKey(mid: String, quality: AudioQuality): String {
        val sanitized = mid.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        return "${sanitized}_${quality.name}"
    }

    companion object {
        private const val MIN_VALID_AUDIO_BYTES = 8 * 1024L
        const val DEFAULT_LIMIT_MB = 1024
    }
}
