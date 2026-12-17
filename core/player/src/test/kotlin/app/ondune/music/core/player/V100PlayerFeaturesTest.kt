package app.ondune.music.core.player

import app.ondune.music.core.model.AudioQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class V100PlayerFeaturesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun autoEqCatalogHasValidTenBandCurvesAndDeviceMatching() {
        assertTrue(AutoEqCatalog.profiles.size >= 20)
        for (profile in AutoEqCatalog.profiles) {
            assertEquals("Profile ${profile.id} must have 10 bands", 10, profile.gainsDb.size)
            assertTrue("Profile ${profile.id} gain out of range", profile.gainsDb.all { it in -12f..12f })
        }
        assertEquals("airpods_pro_2", AutoEqCatalog.autoMatchDeviceName("AirPods Pro (2nd Gen)")?.id)
        assertEquals("sony_wh1000xm5", AutoEqCatalog.autoMatchDeviceName("WH-1000XM5")?.id)
        assertEquals("moondrop_aria_2", AutoEqCatalog.autoMatchDeviceName("Moondrop Aria 2")?.id)
        assertEquals("bose_qc_ultra", AutoEqCatalog.autoMatchDeviceName("Bose QC Ultra Headphones")?.id)
        assertTrue(AutoEqCatalog.search("水月雨").size >= 3)
    }

    @Test
    fun dspProcessorSupportsDynamicSpokenAndMusicLufsTargets() {
        val dsp = OnduneDspAudioProcessor()
        assertEquals(-14.0, dsp.currentTargetLufs(), 0.01)
        assertTrue(dsp.telemetry().bitPerfectPassthrough)

        dsp.setTargetLufs(OnduneDspAudioProcessor.SPOKEN_TARGET_LUFS)
        assertEquals(-16.0, dsp.currentTargetLufs(), 0.01)
        assertEquals(-16.0f, dsp.telemetry().targetLufs, 0.01f)

        dsp.setLoudnessLeveling(true)
        assertEquals(false, dsp.telemetry().bitPerfectPassthrough)

        dsp.setTargetLufs(-40.0) // clamped to [-23, -9]
        assertEquals(-23.0, dsp.currentTargetLufs(), 0.01)
    }

    @Test
    fun sleepFadeCurveMonotonicallyFadesOverFinal15Seconds() {
        assertEquals(1f, SleepFadeCurve.volumeMultiplier(20_000L), 0.001f)
        assertEquals(1f, SleepFadeCurve.volumeMultiplier(15_000L), 0.001f)
        val mid = SleepFadeCurve.volumeMultiplier(7_500L)
        assertEquals(0.5f, mid, 0.02f)
        val nearEnd = SleepFadeCurve.volumeMultiplier(3_000L)
        assertTrue(nearEnd < mid && nearEnd > 0.02f)
        assertEquals(0.02f, SleepFadeCurve.volumeMultiplier(0L), 0.001f)
    }

    @Test
    fun streamAudioCacheCommitsAndEvictsLeastRecentlyUsed() {
        val dir = tempFolder.newFolder("stream_cache")
        var maxBytes = 25 * 1024L // 25 KB cap
        val cache = StreamAudioCache(dir) { maxBytes }

        // Write track A (10 KB)
        val payloadA = ByteArray(10 * 1024) { 0x11 }
        val sessionA = cache.beginWrite("track_a", AudioQuality.HQ_320)
        assertNotNull(sessionA)
        sessionA!!.write(payloadA, 0, payloadA.size)
        val fileA = sessionA.commit()
        assertNotNull(fileA)
        fileA!!.setLastModified(1_000L)

        // Write track B (10 KB)
        val payloadB = ByteArray(10 * 1024) { 0x22 }
        val sessionB = cache.beginWrite("track_b", AudioQuality.HQ_320)
        sessionB!!.write(payloadB, 0, payloadB.size)
        val fileB = sessionB.commit()
        assertNotNull(fileB)
        fileB!!.setLastModified(2_000L)

        // Touch track A so B becomes oldest LRU
        assertNotNull(cache.getCachedFile("track_a", AudioQuality.HQ_320))
        fileA.setLastModified(5_000L)

        // Write track C (10 KB) -> total 30 KB > 25 KB cap -> should evict track B!
        val payloadC = ByteArray(10 * 1024) { 0x33 }
        val sessionC = cache.beginWrite("track_c", AudioQuality.HQ_320)
        sessionC!!.write(payloadC, 0, payloadC.size)
        assertNotNull(sessionC.commit())

        assertNull("Oldest LRU track_b should have been evicted", cache.getCachedFile("track_b", AudioQuality.HQ_320))
        assertNotNull("Recently accessed track_a should remain", cache.getCachedFile("track_a", AudioQuality.HQ_320))
        assertNotNull("Newly written track_c should exist", cache.getCachedFile("track_c", AudioQuality.HQ_320))
        assertEquals(2, cache.stats().fileCount)

        // Abort cleans up .part file
        val aborted = cache.beginWrite("track_d", AudioQuality.SQ_FLAC)
        aborted!!.write(payloadA, 0, payloadA.size)
        aborted.abort()
        assertNull(cache.getCachedFile("track_d", AudioQuality.SQ_FLAC))

        // Clear wipes all
        val afterClear = cache.clear()
        assertEquals(0, afterClear.fileCount)
        assertEquals(0L, afterClear.usedBytes)
    }

    @Test
    fun audioDeviceProfileJsonRoundTripPreservesAllFields() {
        val original = mapOf(
            "bt:airpods pro" to AudioDeviceEqProfile(
                deviceKey = "bt:airpods pro",
                deviceName = "AirPods Pro",
                presetId = OnduneDspAudioProcessor.CUSTOM_EQ_PRESET_ID,
                customGains = listOf(1.8f, 1.4f, 0.4f, -0.6f, -0.5f, 0.4f, 1.3f, 2.2f, 1.6f, 1.1f),
                autoEqId = "airpods_pro_2",
                loudnessLeveling = true,
            ),
        )
        val encoded = AudioDeviceProfileStore.encodeJson(original)
        val decoded = AudioDeviceProfileStore.parseJson(encoded)
        assertEquals(original, decoded)
    }
}
