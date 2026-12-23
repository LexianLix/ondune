package app.ondune.music.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class DspTelemetry(
    val presetId: Int? = null,
    val presetName: String = "原声直通",
    val loudnessLeveling: Boolean = false,
    val measuredLufs: Float = -14.0f,
    val targetLufs: Float = -14.0f,
    val appliedGainDb: Float = 0.0f,
    val bitPerfectPassthrough: Boolean = true,
    val audioEnergy: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val bassBoostDb: Float = 0f,
    val crossfeedEnabled: Boolean = false,
    val bypassPreview: Boolean = false,
    val sampleRateHz: Int = 48000,
    val processedFrames: Long = 0L,
)

/**
 * Pure software 32-bit Float / 16-bit PCM DSP processor mounted directly in ExoPlayer's
 * [androidx.media3.exoplayer.audio.DefaultAudioSink].
 *
 * Highlights:
 * 1. True Bit-Perfect zero-copy passthrough when EQ is flat/off and LUFS leveling is disabled.
 * 2. Mathematically click-free preset switching via 35ms dual-bank cosine crossfade.
 * 3. ITU-R BS.1770-4 K-weighted loudness metering + smooth bidirectional AGC targeting -14 LUFS.
 * 4. Transparent -0.3 dBFS soft-knee tanh peak limiter preventing digital clipping.
 */
@OptIn(UnstableApi::class)
class OnduneDspAudioProcessor : BaseAudioProcessor() {

    companion object {
        const val TARGET_LUFS = -14.0
        const val SPOKEN_TARGET_LUFS = -16.0
        private const val MIN_GAIN_DB = -12.0
        private const val MAX_GAIN_DB = 9.0
        private const val LIMITER_CEILING = 0.96605088 // -0.3 dBFS
        private const val LIMITER_KNEE = 0.85

        const val CUSTOM_EQ_PRESET_ID = 100
        val CUSTOM_BAND_FREQS_HZ: DoubleArray = doubleArrayOf(
            31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0
        )
        val CUSTOM_BAND_LABELS: List<String> = listOf(
            "31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"
        )

        val BUILTIN_PRESETS: List<EqualizerPreset> = listOf(
            EqualizerPreset(0, "深邃低音"),
            EqualizerPreset(1, "清澈人声"),
            EqualizerPreset(2, "黑胶暖声"),
            EqualizerPreset(3, "录音室监听"),
            EqualizerPreset(4, "现场沉浸"),
            EqualizerPreset(5, "夜间柔和"),
        )

        private data class BandSpec(
            val freqHz: Double,
            val gainDb: Double,
            val q: Double = 1.0,
            val type: BandType = BandType.PEAKING,
        )

        private enum class BandType { LOW_SHELF, PEAKING, HIGH_SHELF }

        private fun specsForPreset(id: Int?): List<BandSpec> = when (id) {
            0 -> listOf( // 深邃低音: punchy sub-bass & warm chest weight with clear sparkle
                BandSpec(75.0, 7.5, 0.80, BandType.LOW_SHELF),
                BandSpec(180.0, 3.5, 1.0),
                BandSpec(600.0, -1.5, 1.1),
                BandSpec(3500.0, 1.6, 1.0),
                BandSpec(12000.0, 2.5, 0.85, BandType.HIGH_SHELF),
            )
            1 -> listOf( // 清澈人声: forward crystalline midrange, tight low end
                BandSpec(95.0, -4.5, 0.80, BandType.LOW_SHELF),
                BandSpec(260.0, -1.5, 1.0),
                BandSpec(1450.0, 5.5, 1.05),
                BandSpec(3400.0, 5.0, 1.05),
                BandSpec(10500.0, 2.8, 0.85, BandType.HIGH_SHELF),
            )
            2 -> listOf( // 黑胶暖声: rich analog body + silky rolled-off highs
                BandSpec(110.0, 4.8, 0.80, BandType.LOW_SHELF),
                BandSpec(320.0, 3.2, 0.95),
                BandSpec(1100.0, 1.0, 1.0),
                BandSpec(4800.0, -3.2, 1.0),
                BandSpec(11000.0, -5.5, 0.80, BandType.HIGH_SHELF),
            )
            3 -> listOf( // 录音室监听: crisp air, sculpted low-mid clarity
                BandSpec(55.0, 2.5, 0.85, BandType.LOW_SHELF),
                BandSpec(350.0, -2.2, 1.15),
                BandSpec(2400.0, 2.0, 1.0),
                BandSpec(6500.0, 4.0, 1.05),
                BandSpec(13000.0, 5.0, 0.85, BandType.HIGH_SHELF),
            )
            4 -> listOf( // 现场沉浸: V-shaped concert hall presence & bass slam
                BandSpec(75.0, 5.2, 0.80, BandType.LOW_SHELF),
                BandSpec(380.0, -2.8, 1.05),
                BandSpec(1800.0, 2.8, 1.0),
                BandSpec(5200.0, 4.8, 1.0),
                BandSpec(12500.0, 5.8, 0.85, BandType.HIGH_SHELF),
            )
            5 -> listOf( // 夜间柔和: fatigue-free gentle mids, tamed bass & sibilance
                BandSpec(85.0, -5.5, 0.80, BandType.LOW_SHELF),
                BandSpec(320.0, 2.0, 1.0),
                BandSpec(1300.0, 2.8, 1.0),
                BandSpec(5000.0, -3.5, 1.0),
                BandSpec(10000.0, -6.0, 0.80, BandType.HIGH_SHELF),
            )
            else -> emptyList()
        }
    }

    private class Biquad {
        var b0 = 1.0
        var b1 = 0.0
        var b2 = 0.0
        var a1 = 0.0
        var a2 = 0.0

        fun setIdentity() {
            b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
        }

        fun copyFrom(o: Biquad) {
            b0 = o.b0; b1 = o.b1; b2 = o.b2; a1 = o.a1; a2 = o.a2
        }

        fun configurePeaking(fs: Double, freq: Double, gainDb: Double, q: Double) {
            val clampedFreq = freq.coerceIn(20.0, fs * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * clampedFreq / fs
            val alpha = sin(w0) / (2.0 * q)
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha / a
            b0 = (1.0 + alpha * a) / a0
            b1 = (-2.0 * cosW0) / a0
            b2 = (1.0 - alpha * a) / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha / a) / a0
        }

        fun configureLowShelf(fs: Double, freq: Double, gainDb: Double, q: Double) {
            val clampedFreq = freq.coerceIn(20.0, fs * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * clampedFreq / fs
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
            b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
            b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
            b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
            a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
            a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
        }

        fun configureHighShelf(fs: Double, freq: Double, gainDb: Double, q: Double) {
            val clampedFreq = freq.coerceIn(20.0, fs * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * clampedFreq / fs
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
            b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
            b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
            b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
            a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
            a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
        }

        fun configureHighPass(fs: Double, freq: Double, q: Double = 0.7071) {
            val w0 = 2.0 * PI * freq.coerceIn(20.0, fs * 0.45) / fs
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = ((1.0 + cosW0) / 2.0) / a0
            b1 = (-(1.0 + cosW0)) / a0
            b2 = ((1.0 + cosW0) / 2.0) / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha) / a0
        }
    }

    private class ChannelFilterBank(bandCount: Int) {
        val z1 = DoubleArray(bandCount)
        val z2 = DoubleArray(bandCount)

        fun reset() {
            z1.fill(0.0)
            z2.fill(0.0)
        }

        fun process(input: Double, coeffs: Array<Biquad>): Double {
            var x = input
            for (i in coeffs.indices) {
                val c = coeffs[i]
                val y = c.b0 * x + z1[i]
                z1[i] = c.b1 * x - c.a1 * y + z2[i]
                z2[i] = c.b2 * x - c.a2 * y
                x = y
            }
            return x
        }
    }

    @Volatile
    private var desiredPresetId: Int? = null

    @Volatile
    private var desiredCustomGains: FloatArray = FloatArray(10) { 0f }

    @Volatile
    private var customGainsRevision: Int = 0

    @Volatile
    private var desiredLeveling: Boolean = false

    @Volatile
    private var desiredTargetLufs: Double = TARGET_LUFS

    @Volatile
    private var desiredStereoWidth: Float = 1.0f

    @Volatile
    private var desiredBassBoostDb: Float = 0f

    @Volatile
    private var desiredCrossfeed: Boolean = false

    @Volatile
    private var desiredBypassPreview: Boolean = false

    @Volatile
    private var dspRevision: Int = 0

    @Volatile
    private var totalProcessedFrames: Long = 0L

    @Volatile
    private var latestTelemetry: DspTelemetry = DspTelemetry()

    @Volatile
    private var latestEnergy: Float = 0f

    private var activePresetId: Int? = null
    private var activeCustomRevision: Int = 0
    private var activeDspRevision: Int = 0
    private var activeLeveling: Boolean = false
    private var activeBassBoostDb: Float = 0f
    private var activeStereoWidth: Float = 1.0f
    private var activeCrossfeed: Boolean = false
    private var activeBypassPreview: Boolean = false

    private var sampleRate: Double = 48000.0
    private var channelCount: Int = 2
    private var isFloatEncoding: Boolean = false

    private val bandCount = 10
    private var curCoeffs = Array(bandCount) { Biquad() }
    private var prevCoeffs = Array(bandCount) { Biquad() }
    private var curBanks = Array(2) { ChannelFilterBank(bandCount) }
    private var prevBanks = Array(2) { ChannelFilterBank(bandCount) }
    private var curBassBoostCoeff = Biquad()
    private var curBassBoostBanks = Array(2) { ChannelFilterBank(1) }
    private var curPreampLinear: Double = 1.0
    private var prevPreampLinear: Double = 1.0
    // BS2B first-order 700Hz crossfeed state for L & R channels
    private var crossfeedLpL = 0.0
    private var crossfeedLpR = 0.0

    // 35ms cosine crossfade state
    private var fadeRemaining = 0
    private var fadeTotal = 1

    // K-weighting filter for ITU-R BS.1770-4 loudness metering (2 stages per channel)
    private var kCoeffs = Array(2) { Biquad() }
    private var kBanks = Array(2) { ChannelFilterBank(2) }
    private var meanSquarePower = 0.0398 // ~ -14 LUFS initial seed
    private var currentAgcGainDb = 0.0
    private var sampleCounter = 0

    // Real-time zero-overhead bass + RMS energy envelope for Audio-Reactive AGSL visuals
    private var bassLpState = 0.0
    private var smoothedEnergy = 0.0

    fun setPreset(presetId: Int?) {
        val normalized = when {
            presetId == CUSTOM_EQ_PRESET_ID -> CUSTOM_EQ_PRESET_ID
            presetId != null && BUILTIN_PRESETS.any { it.id == presetId } -> presetId
            else -> null
        }
        desiredPresetId = normalized
        publishTelemetry()
    }

    fun setCustomBandGains(gainsDb: List<Float>) {
        val next = FloatArray(10) { idx ->
            gainsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
        }
        desiredCustomGains = next
        customGainsRevision++
        desiredPresetId = CUSTOM_EQ_PRESET_ID
        publishTelemetry()
    }

    fun customBandGains(): List<Float> = desiredCustomGains.toList()

    fun setLoudnessLeveling(enabled: Boolean) {
        desiredLeveling = enabled
        publishTelemetry()
    }

    fun setTargetLufs(targetLufs: Double) {
        desiredTargetLufs = targetLufs.coerceIn(-23.0, -9.0)
        publishTelemetry()
    }

    fun setStereoWidth(width: Float) {
        desiredStereoWidth = width.coerceIn(0.5f, 1.65f)
        dspRevision++
        publishTelemetry()
    }

    fun setBassBoostDb(gainDb: Float) {
        desiredBassBoostDb = gainDb.coerceIn(0f, 10f)
        dspRevision++
        publishTelemetry()
    }

    fun setCrossfeedEnabled(enabled: Boolean) {
        desiredCrossfeed = enabled
        dspRevision++
        publishTelemetry()
    }

    fun setBypassPreview(bypass: Boolean) {
        if (desiredBypassPreview == bypass) return
        desiredBypassPreview = bypass
        dspRevision++
        publishTelemetry()
    }

    fun currentStereoWidth(): Float = desiredStereoWidth
    fun currentBassBoostDb(): Float = desiredBassBoostDb
    fun isCrossfeedEnabled(): Boolean = desiredCrossfeed
    fun currentTargetLufs(): Double = desiredTargetLufs

    fun currentPresetId(): Int? = desiredPresetId
    fun isLoudnessLevelingEnabled(): Boolean = desiredLeveling
    fun telemetry(): DspTelemetry = latestTelemetry
    fun reactiveEnergy(): Float = latestEnergy

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.toDouble()
        channelCount = inputAudioFormat.channelCount
        isFloatEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT

        curBanks = Array(channelCount) { ChannelFilterBank(bandCount) }
        prevBanks = Array(channelCount) { ChannelFilterBank(bandCount) }
        curBassBoostBanks = Array(channelCount) { ChannelFilterBank(1) }
        kBanks = Array(channelCount) { ChannelFilterBank(2) }
        crossfeedLpL = 0.0
        crossfeedLpR = 0.0

        // Configure ITU-R BS.1770-4 K-weighting approximation: +4dB high shelf @ 1500Hz + HPF @ 38Hz
        kCoeffs[0].configureHighShelf(sampleRate, 1500.0, 4.0, 0.7071)
        kCoeffs[1].configureHighPass(sampleRate, 38.0, 0.5)

        activePresetId = desiredPresetId
        activeCustomRevision = customGainsRevision
        activeDspRevision = dspRevision
        activeLeveling = desiredLeveling
        activeBassBoostDb = desiredBassBoostDb
        activeStereoWidth = desiredStereoWidth
        activeCrossfeed = desiredCrossfeed
        activeBypassPreview = desiredBypassPreview
        curPreampLinear = rebuildCoeffs(activePresetId, curCoeffs)
        prevPreampLinear = curPreampLinear
        rebuildBassBoostCoeff(activeBassBoostDb)
        for (i in 0 until bandCount) prevCoeffs[i].copyFrom(curCoeffs[i])
        fadeRemaining = 0
        fadeTotal = (sampleRate * 0.035).roundToInt().coerceAtLeast(1)
        publishTelemetry()
        return inputAudioFormat
    }

    override fun onFlush() {
        curBanks.forEach { it.reset() }
        prevBanks.forEach { it.reset() }
        curBassBoostBanks.forEach { it.reset() }
        kBanks.forEach { it.reset() }
        crossfeedLpL = 0.0
        crossfeedLpR = 0.0
        fadeRemaining = 0
        meanSquarePower = 0.0398
        currentAgcGainDb = 0.0
        bassLpState = 0.0
        smoothedEnergy = 0.0
        latestEnergy = 0f
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        // Detect parameter changes and trigger 35ms zero-pop dual-bank cosine crossfade
        val targetPreset = desiredPresetId
        val targetRev = customGainsRevision
        val targetDspRev = dspRevision
        val targetLeveling = desiredLeveling
        if (targetPreset != activePresetId || targetRev != activeCustomRevision || targetDspRev != activeDspRevision || targetLeveling != activeLeveling) {
            for (i in 0 until bandCount) prevCoeffs[i].copyFrom(curCoeffs[i])
            for (ch in 0 until channelCount) {
                System.arraycopy(curBanks[ch].z1, 0, prevBanks[ch].z1, 0, bandCount)
                System.arraycopy(curBanks[ch].z2, 0, prevBanks[ch].z2, 0, bandCount)
            }
            prevPreampLinear = curPreampLinear
            activePresetId = targetPreset
            activeCustomRevision = targetRev
            activeDspRevision = targetDspRev
            activeLeveling = targetLeveling
            activeBassBoostDb = desiredBassBoostDb
            activeStereoWidth = desiredStereoWidth
            activeCrossfeed = desiredCrossfeed
            activeBypassPreview = desiredBypassPreview
            curPreampLinear = rebuildCoeffs(activePresetId, curCoeffs)
            rebuildBassBoostCoeff(activeBassBoostDb)
            fadeTotal = (sampleRate * 0.035).roundToInt().coerceAtLeast(1)
            fadeRemaining = fadeTotal
        }

        val hasSpatial = abs(activeStereoWidth - 1.0f) > 0.02f || activeCrossfeed
        val hasBassBoost = activeBassBoostDb >= 0.25f
        val bitPerfect = (activeBypassPreview || (activePresetId == null && !activeLeveling && !hasSpatial && !hasBassBoost)) && fadeRemaining == 0
        if (bitPerfect) {
            // Read-only sparse energy peek so Audio-Reactive AGSL still pulses while keeping Bit-Perfect zero-mutation!
            measureReactiveEnergyReadOnly(inputBuffer)
            val bytesPerSample = if (isFloatEncoding) 4 else 2
            val frameSize = (bytesPerSample * channelCount).coerceAtLeast(1)
            totalProcessedFrames += (remaining / frameSize)
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val bytesPerSample = if (isFloatEncoding) 4 else 2
        val frameSize = bytesPerSample * channelCount
        val frames = remaining / frameSize
        var bufferSqSum = 0.0
        var bufferBassSqSum = 0.0
        val bassAlpha = (2.0 * PI * 145.0 / sampleRate).coerceIn(0.005, 0.35)
        val crossfeedAlpha = (1.0 - exp(-2.0 * PI * 700.0 / sampleRate)).coerceIn(0.02, 0.45)

        // Time constants for ITU-R BS.1770-4 short-term power & AGC smoothing
        val powerAlpha = 1.0 - exp(-1.0 / (sampleRate * 0.40))
        val attackAlpha = 1.0 - exp(-1.0 / (sampleRate * 0.025))
        val releaseAlpha = 1.0 - exp(-1.0 / (sampleRate * 1.80))

        val eqEnabled = !activeBypassPreview && activePresetId != null
        val bassArray = arrayOf(curBassBoostCoeff)
        val frameSamples = DoubleArray(channelCount)

        for (f in 0 until frames) {
            val crossfadeMix = if (fadeRemaining > 0) {
                val t = 1.0 - (fadeRemaining.toDouble() / fadeTotal.toDouble())
                fadeRemaining--
                0.5 * (1.0 - cos(PI * t))
            } else {
                1.0
            }

            var frameKPower = 0.0
            val agcLinear = if (!activeBypassPreview && activeLeveling) 10.0.pow(currentAgcGainDb / 20.0) else 1.0
            val preamp = if (activeBypassPreview) 1.0 else (prevPreampLinear * (1.0 - crossfadeMix) + curPreampLinear * crossfadeMix)

            for (ch in 0 until channelCount) {
                val raw = if (isFloatEncoding) {
                    inputBuffer.float.toDouble()
                } else {
                    inputBuffer.short.toDouble() / 32768.0
                }

                // K-weighted loudness metering on input
                if (!activeBypassPreview && activeLeveling) {
                    val kw = kBanks[ch].process(raw, kCoeffs)
                    frameKPower += kw * kw
                }

                // Dual-bank EQ with 35ms zero-pop cosine crossfade
                var eqOut = if (crossfadeMix < 1.0) {
                    val prevSample = prevBanks[ch].process(raw, prevCoeffs)
                    val curSample = if (eqEnabled) curBanks[ch].process(raw, curCoeffs) else raw
                    prevSample * (1.0 - crossfadeMix) + curSample * crossfadeMix
                } else if (eqEnabled) {
                    curBanks[ch].process(raw, curCoeffs)
                } else {
                    raw
                }

                if (!activeBypassPreview && hasBassBoost) {
                    eqOut = curBassBoostBanks[ch].process(eqOut, bassArray)
                }

                frameSamples[ch] = eqOut * preamp * agcLinear
            }

            // Stereo Soundstage Stage: BS2B Headphone Crossfeed + Mid/Side Stereo Widener
            if (!activeBypassPreview && channelCount >= 2) {
                var l = frameSamples[0]
                var r = frameSamples[1]
                if (activeCrossfeed) {
                    crossfeedLpL += crossfeedAlpha * (l - crossfeedLpL)
                    crossfeedLpR += crossfeedAlpha * (r - crossfeedLpR)
                    val nextL = l * 0.84 + crossfeedLpR * 0.24
                    val nextR = r * 0.84 + crossfeedLpL * 0.24
                    l = nextL
                    r = nextR
                }
                if (abs(activeStereoWidth - 1.0f) > 0.02f) {
                    val mid = (l + r) * 0.5
                    val side = (l - r) * 0.5 * activeStereoWidth.toDouble()
                    l = mid + side
                    r = mid - side
                }
                frameSamples[0] = l
                frameSamples[1] = r
            }

            for (ch in 0 until channelCount) {
                val limited = softLimit(frameSamples[ch])
                if (ch == 0) {
                    bufferSqSum += limited * limited
                    bassLpState += bassAlpha * (limited - bassLpState)
                    bufferBassSqSum += bassLpState * bassLpState
                }
                if (isFloatEncoding) {
                    out.putFloat(limited.toFloat())
                } else {
                    val s = (limited * 32767.0).roundToInt().coerceIn(-32768, 32767)
                    out.putShort(s.toShort())
                }
            }

            if (!activeBypassPreview && activeLeveling) {
                val avgChPower = frameKPower / channelCount.coerceAtLeast(1)
                meanSquarePower += powerAlpha * (avgChPower - meanSquarePower)
                if (meanSquarePower > 1e-6) {
                    val lufs = -0.691 + 10.0 * log10(meanSquarePower)
                    val desiredGain = (desiredTargetLufs - lufs).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
                    val alpha = if (desiredGain < currentAgcGainDb) attackAlpha else releaseAlpha
                    currentAgcGainDb += alpha * (desiredGain - currentAgcGainDb)
                }
            } else {
                currentAgcGainDb *= 0.9995
            }

            totalProcessedFrames++
            sampleCounter++
            if (sampleCounter >= 4800) { // ~10 Hz telemetry refresh
                sampleCounter = 0
                publishTelemetry()
            }
        }

        if (frames > 0) {
            val rms = sqrt(bufferSqSum / frames)
            val bassRms = sqrt(bufferBassSqSum / frames)
            updateReactiveEnvelope(rms * 0.45 + bassRms * 1.15)
        }

        // Copy any trailing partial bytes safely
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }

    private fun measureReactiveEnergyReadOnly(inputBuffer: ByteBuffer) {
        val bytesPerSample = if (isFloatEncoding) 4 else 2
        val frameSize = bytesPerSample * channelCount
        if (frameSize <= 0) return
        val start = inputBuffer.position()
        val limit = inputBuffer.limit()
        val frames = (limit - start) / frameSize
        if (frames <= 0) return
        val step = (frames / 64).coerceAtLeast(1)
        val bassAlpha = (2.0 * PI * 145.0 / (sampleRate / step)).coerceIn(0.05, 0.55)
        var sqSum = 0.0
        var bassSqSum = 0.0
        var count = 0
        var f = 0
        while (f < frames) {
            val pos = start + f * frameSize
            val sample = if (isFloatEncoding) {
                inputBuffer.getFloat(pos).toDouble()
            } else {
                inputBuffer.getShort(pos).toDouble() / 32768.0
            }
            sqSum += sample * sample
            bassLpState += bassAlpha * (sample - bassLpState)
            bassSqSum += bassLpState * bassLpState
            count++
            f += step
        }
        if (count > 0) {
            val rms = sqrt(sqSum / count)
            val bassRms = sqrt(bassSqSum / count)
            updateReactiveEnvelope(rms * 0.45 + bassRms * 1.15)
        }
    }

    private fun updateReactiveEnvelope(rawLevel: Double) {
        val normalized = (rawLevel * 2.4).coerceIn(0.0, 1.0)
        val alpha = if (normalized > smoothedEnergy) 0.42 else 0.14
        smoothedEnergy += alpha * (normalized - smoothedEnergy)
        latestEnergy = smoothedEnergy.toFloat().coerceIn(0f, 1f)
    }

    private fun softLimit(x: Double): Double {
        val ax = abs(x)
        if (ax <= LIMITER_KNEE) return x
        val sign = if (x >= 0.0) 1.0 else -1.0
        val head = LIMITER_CEILING - LIMITER_KNEE
        val excess = (ax - LIMITER_KNEE) / head
        return sign * (LIMITER_KNEE + head * tanh(excess))
    }

    private fun rebuildBassBoostCoeff(gainDb: Float) {
        if (gainDb < 0.25f) {
            curBassBoostCoeff.setIdentity()
        } else {
            // 125 Hz low-shelf puts full boost plateau squarely over 40-100 Hz kick/sub-bass!
            curBassBoostCoeff.configureLowShelf(sampleRate, 125.0, gainDb.toDouble(), 0.75)
        }
    }

    private fun rebuildCoeffs(presetId: Int?, target: Array<Biquad>): Double {
        var maxPositiveBoost = activeBassBoostDb.toDouble().coerceAtLeast(0.0)
        if (presetId == CUSTOM_EQ_PRESET_ID) {
            val gains = desiredCustomGains
            for (i in 0 until bandCount) {
                val freq = CUSTOM_BAND_FREQS_HZ[i]
                val gain = gains.getOrElse(i) { 0f }.toDouble()
                if (gain > maxPositiveBoost) maxPositiveBoost = gain
                if (abs(gain) < 0.05) {
                    target[i].setIdentity()
                } else {
                    when (i) {
                        0 -> target[i].configureLowShelf(sampleRate, freq, gain, 0.85)
                        bandCount - 1 -> target[i].configureHighShelf(sampleRate, freq, gain, 0.85)
                        else -> target[i].configurePeaking(sampleRate, freq, gain, 1.41)
                    }
                }
            }
            val headroomDb = -(maxPositiveBoost * 0.20).coerceIn(0.0, 3.0)
            return 10.0.pow(headroomDb / 20.0)
        }
        val specs = specsForPreset(presetId)
        for (i in 0 until bandCount) {
            if (i < specs.size) {
                val s = specs[i]
                if (s.gainDb > maxPositiveBoost) maxPositiveBoost = s.gainDb
                when (s.type) {
                    BandType.LOW_SHELF -> target[i].configureLowShelf(sampleRate, s.freqHz, s.gainDb, s.q)
                    BandType.PEAKING -> target[i].configurePeaking(sampleRate, s.freqHz, s.gainDb, s.q)
                    BandType.HIGH_SHELF -> target[i].configureHighShelf(sampleRate, s.freqHz, s.gainDb, s.q)
                }
            } else {
                target[i].setIdentity()
            }
        }
        val headroomDb = -(maxPositiveBoost * 0.20).coerceIn(0.0, 3.0)
        return 10.0.pow(headroomDb / 20.0)
    }

    private fun publishTelemetry() {
        val lufs = if (meanSquarePower > 1e-7) (-0.691 + 10.0 * log10(meanSquarePower)).toFloat() else -45f
        val pName = when (desiredPresetId) {
            CUSTOM_EQ_PRESET_ID -> "自定义 10 段"
            else -> BUILTIN_PRESETS.firstOrNull { it.id == desiredPresetId }?.name ?: "原声直通"
        }
        val spatialActive = abs(desiredStereoWidth - 1.0f) > 0.02f || desiredCrossfeed || desiredBassBoostDb >= 0.25f
        latestTelemetry = DspTelemetry(
            presetId = desiredPresetId,
            presetName = if (desiredBypassPreview) "A/B 原声对比中" else pName,
            loudnessLeveling = desiredLeveling,
            measuredLufs = lufs.coerceIn(-48f, 0f),
            targetLufs = desiredTargetLufs.toFloat(),
            appliedGainDb = if (desiredLeveling) currentAgcGainDb.toFloat() else 0f,
            bitPerfectPassthrough = desiredBypassPreview || (desiredPresetId == null && !desiredLeveling && !spatialActive),
            audioEnergy = latestEnergy,
            stereoWidth = desiredStereoWidth,
            bassBoostDb = desiredBassBoostDb,
            crossfeedEnabled = desiredCrossfeed,
            bypassPreview = desiredBypassPreview,
            sampleRateHz = sampleRate.roundToInt(),
            processedFrames = totalProcessedFrames,
        )
    }
}
