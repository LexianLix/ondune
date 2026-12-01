package app.ondune.music.core.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class OnduneDspAudioProcessorTest {

    @Test
    @Suppress("UnsafeOptInUsageError")
    fun bitPerfectPassthroughPreservesSamplesExactly() {
        val dsp = OnduneDspAudioProcessor()
        dsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        dsp.flush()

        val frames = 128
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        val expected = FloatArray(frames * 2) { i -> sin(2.0 * PI * 440.0 * (i / 2) / 48000.0).toFloat() * 0.5f }
        expected.forEach { input.putFloat(it) }
        input.flip()

        dsp.queueInput(input)
        val output = dsp.output
        assertEquals(frames * 2 * 4, output.remaining())
        for (i in expected.indices) {
            assertEquals(expected[i], output.float, 0.0f)
        }
        assertTrue(dsp.telemetry().bitPerfectPassthrough)
    }

    @Test
    @Suppress("UnsafeOptInUsageError")
    fun eqAndSoftLimiterNeverClipOrProduceNaN() {
        val dsp = OnduneDspAudioProcessor()
        dsp.setPreset(0) // 深邃低音
        dsp.setLoudnessLeveling(true)
        dsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        dsp.flush()

        val frames = 1024
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        for (f in 0 until frames) {
            val s = (sin(2.0 * PI * 65.0 * f / 48000.0) * 0.95).toFloat()
            input.putFloat(s)
            input.putFloat(s)
        }
        input.flip()

        dsp.queueInput(input)
        val output = dsp.output
        assertEquals(frames * 2 * 4, output.remaining())
        var maxPeak = 0f
        while (output.hasRemaining()) {
            val sample = output.float
            assertFalse("Sample should be finite", sample.isNaN() || sample.isInfinite())
            maxPeak = maxOf(maxPeak, abs(sample))
        }
        assertTrue("Soft limiter should keep peak <= 0.97", maxPeak <= 0.97f)
        assertFalse(dsp.telemetry().bitPerfectPassthrough)
    }
}
