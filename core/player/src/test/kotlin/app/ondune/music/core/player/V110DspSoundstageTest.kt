package app.ondune.music.core.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class V110DspSoundstageTest {

    private fun makeStereoFloatSine(
        freqHz: Double,
        frames: Int = 4096,
        sampleRate: Int = 48000,
        leftAmp: Double = 0.35,
        rightAmp: Double = 0.35,
    ): ByteBuffer {
        val buf = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val phase = 2.0 * PI * freqHz * i / sampleRate
            buf.putFloat((sin(phase) * leftAmp).toFloat())
            buf.putFloat((sin(phase) * rightAmp).toFloat())
        }
        buf.flip()
        return buf
    }

    private fun readStereoRms(out: ByteBuffer): Pair<Double, Double> {
        val dup = out.duplicate().order(ByteOrder.nativeOrder())
        var sumL = 0.0
        var sumR = 0.0
        var count = 0
        // Skip initial 2048 frames (> 35ms crossfade @ 48kHz = 1680 frames) for steady-state RMS
        val skipBytes = (2048 * 8).coerceAtMost(dup.remaining())
        dup.position(dup.position() + skipBytes)
        while (dup.remaining() >= 8) {
            val l = dup.float.toDouble()
            val r = dup.float.toDouble()
            sumL += l * l
            sumR += r * r
            count++
        }
        return if (count > 0) sqrt(sumL / count) to sqrt(sumR / count) else 0.0 to 0.0
    }

    @Test
    fun stereoWidenerExpandsSideEnergyAndCrossfeedBleedsBassToOppositeEar() {
        val dsp = OnduneDspAudioProcessor()
        dsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        dsp.flush()

        // Left-only 200Hz signal: with Crossfeed ON, Right channel must receive gentle low-passed bleed
        dsp.setCrossfeedEnabled(true)
        assertFalse(dsp.telemetry().bitPerfectPassthrough)
        dsp.queueInput(makeStereoFloatSine(freqHz = 200.0, leftAmp = 0.4, rightAmp = 0.0))
        val cfOut = dsp.output
        val (cfL, cfR) = readStereoRms(cfOut)
        assertTrue("Expected Left signal to stay strong ($cfL)", cfL > 0.15)
        assertTrue("Expected BS2B Crossfeed to bleed low-end into Right ear ($cfR)", cfR > 0.03)

        // Stereo Widener: wider setting increases L-R difference cleanly
        val dspWide = OnduneDspAudioProcessor()
        dspWide.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        dspWide.flush()
        dspWide.setStereoWidth(1.60f)
        dspWide.queueInput(makeStereoFloatSine(freqHz = 800.0, leftAmp = 0.4, rightAmp = 0.1))
        val outWide = dspWide.output
        val dup = outWide.duplicate().order(ByteOrder.nativeOrder())
        dup.position(dup.position() + 1024 * 8)
        var diffSq = 0.0
        var n = 0
        while (dup.remaining() >= 8) {
            val l = dup.float.toDouble()
            val r = dup.float.toDouble()
            val d = l - r
            diffSq += d * d
            n++
        }
        val widenedDiffRms = sqrt(diffSq / n)
        // Original L-R amplitude = 0.30 -> RMS ~ 0.212; 1.6x widened -> RMS ~ 0.339
        assertTrue("Expected stereo widener to expand L-R RMS above 0.28, got $widenedDiffRms", widenedDiffRms > 0.28)
    }

    @Test
    fun subBassBoostAndPresetGainProduceUnmistakableAudibleDifferenceAndInstantBypassRestoresRaw() {
        val dsp = OnduneDspAudioProcessor()
        dsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        dsp.flush()

        // Baseline raw 65Hz sine RMS
        dsp.queueInput(makeStereoFloatSine(freqHz = 65.0, leftAmp = 0.22, rightAmp = 0.22))
        val (rawRms, _) = readStereoRms(dsp.output)

        // Turn on +8 dB Sub-Bass Boost -> RMS must jump substantially!
        dsp.setBassBoostDb(8.0f)
        dsp.queueInput(makeStereoFloatSine(freqHz = 65.0, leftAmp = 0.22, rightAmp = 0.22))
        val (boostedRms, _) = readStereoRms(dsp.output)
        assertTrue(
            "Expected +8dB sub-bass boost ($boostedRms) to clearly exceed raw ($rawRms)",
            boostedRms > rawRms * 1.45,
        )

        // Hold A/B Bypass Preview -> immediately returns to raw RMS (bit-perfect passthrough after fade!)
        dsp.setBypassPreview(true)
        assertTrue(dsp.telemetry().bypassPreview)
        assertTrue(dsp.telemetry().bitPerfectPassthrough)
        dsp.queueInput(makeStereoFloatSine(freqHz = 65.0, leftAmp = 0.22, rightAmp = 0.22))
        val (bypassRms, _) = readStereoRms(dsp.output)
        assertEquals(rawRms, bypassRms, 0.02)
        assertTrue("Processed frame telemetry must increment", dsp.telemetry().processedFrames > 0L)
    }

    @Test
    fun deepBassVsCrystalVocalPresetsShowStrongLowEndContrast() {
        val bassDsp = OnduneDspAudioProcessor()
        bassDsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        bassDsp.flush()
        bassDsp.setPreset(0) // 深邃低音
        bassDsp.queueInput(makeStereoFloatSine(freqHz = 70.0, leftAmp = 0.22, rightAmp = 0.22))
        val (deepBassLowRms, _) = readStereoRms(bassDsp.output)

        val vocalDsp = OnduneDspAudioProcessor()
        vocalDsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        vocalDsp.flush()
        vocalDsp.setPreset(1) // 清澈人声
        vocalDsp.queueInput(makeStereoFloatSine(freqHz = 70.0, leftAmp = 0.22, rightAmp = 0.22))
        val (vocalLowRms, _) = readStereoRms(vocalDsp.output)

        val ratio = deepBassLowRms / vocalLowRms.coerceAtLeast(1e-6)
        assertTrue(
            "Deep Bass 70Hz output ($deepBassLowRms) should be >2x stronger than Crystal Vocal ($vocalLowRms), ratio=$ratio",
            ratio > 2.0,
        )
    }
}
