package app.ondune.music.core.player

import androidx.annotation.OptIn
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
import kotlin.math.sin

@OptIn(UnstableApi::class)
class V090DspUpgradesTest {

    @Test
    fun bitPerfectPassthroughStillMeasuresReactiveEnergyWithoutMutatingBytes() {
        val processor = OnduneDspAudioProcessor()
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()

        val frames = 1024
        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        val original = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val v = (sin(2.0 * PI * 80.0 * i / 48_000.0) * 18_000.0).toInt().toShort()
            original[i * 2] = v
            original[i * 2 + 1] = v
            input.putShort(v)
            input.putShort(v)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.output
        assertEquals(frames * 4, out.remaining())
        for (i in original.indices) {
            assertEquals("Bit-perfect sample $i mutated!", original[i], out.short)
        }
        assertTrue("Reactive energy should rise above 0 on 80Hz sine", processor.reactiveEnergy() > 0.05f)
    }

    @Test
    fun custom10BandEqAppliesGainAndUpdatesTelemetry() {
        val processor = OnduneDspAudioProcessor()
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()

        processor.setCustomBandGains(listOf(6f, 4f, 2f, 0f, 0f, 0f, 2f, 4f, 3f, 2f))
        val t = processor.telemetry()
        assertEquals(OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID, t.presetId)
        assertEquals("自定义 10 段", t.presetName)
        assertFalse(t.bitPerfectPassthrough)

        val frames = 2048
        val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 62.0 * i / 48_000.0) * 0.25).toFloat()
            input.putFloat(s)
            input.putFloat(s)
        }
        input.flip()
        processor.queueInput(input)
        val out = processor.output
        assertEquals(frames * 8, out.remaining())
        var peak = 0f
        while (out.hasRemaining()) {
            val v = kotlin.math.abs(out.float)
            if (v > peak) peak = v
        }
        assertTrue("62Hz boost (+4dB/+6dB) should raise peak above 0.25, got $peak", peak > 0.28f)
    }
}
