package app.ondune.music.core.player

import android.content.Context
import android.media.AudioDeviceInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Per-audio-output-device DSP profile remembered automatically whenever the user
 * switches between Bluetooth headphones, wired headsets, USB DACs, or phone speakers.
 */
@Serializable
data class AudioDeviceEqProfile(
    val deviceKey: String,
    val deviceName: String,
    val presetId: Int? = null,
    val customGains: List<Float> = List(10) { 0f },
    val autoEqId: String? = null,
    val loudnessLeveling: Boolean = false,
)

internal class AudioDeviceProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoMemoryEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    fun setAutoMemoryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun get(deviceKey: String): AudioDeviceEqProfile? = loadAll()[deviceKey]

    fun save(profile: AudioDeviceEqProfile) {
        val all = loadAll().toMutableMap()
        all[profile.deviceKey] = profile
        persistAll(all)
    }

    fun allProfiles(): List<AudioDeviceEqProfile> = loadAll().values.toList()

    fun exportJson(): String = prefs.getString(KEY_PROFILES_JSON, "{}") ?: "{}"

    fun importJson(raw: String) {
        val incoming = parseJson(raw)
        if (incoming.isEmpty()) return
        val merged = loadAll().toMutableMap()
        merged.putAll(incoming)
        persistAll(merged)
    }

    private fun loadAll(): Map<String, AudioDeviceEqProfile> {
        val raw = prefs.getString(KEY_PROFILES_JSON, null) ?: return emptyMap()
        return parseJson(raw)
    }

    private fun persistAll(map: Map<String, AudioDeviceEqProfile>) {
        prefs.edit().putString(KEY_PROFILES_JSON, encodeJson(map)).apply()
    }

    companion object {
        private const val PREFS_NAME = "ondune_device_eq_profiles_v1"
        private const val KEY_PROFILES_JSON = "profiles_json"
        private const val KEY_ENABLED = "auto_memory_enabled"
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        private val mapSerializer = MapSerializer(String.serializer(), AudioDeviceEqProfile.serializer())

        fun deviceKeyFor(device: AudioDeviceInfo?): Pair<String, String> {
            if (device == null) return "speaker" to "扬声器"
            val rawName = device.productName?.toString()?.trim().orEmpty()
            return when (device.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_HEARING_AID -> {
                    val label = rawName.ifBlank { "蓝牙耳机" }
                    "bt:${label.lowercase()}" to label
                }
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> {
                    val label = rawName.ifBlank { "USB 音频设备" }
                    "usb:${label.lowercase()}" to label
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> {
                    val label = rawName.ifBlank { "有线耳机" }
                    "wired:${label.lowercase()}" to label
                }
                else -> "speaker" to "扬声器"
            }
        }

        internal fun encodeJson(map: Map<String, AudioDeviceEqProfile>): String =
            json.encodeToString(mapSerializer, map)

        internal fun parseJson(raw: String): Map<String, AudioDeviceEqProfile> = runCatching {
            json.decodeFromString(mapSerializer, raw).mapValues { (_, p) ->
                p.copy(customGains = List(10) { i -> p.customGains.getOrElse(i) { 0f }.coerceIn(-12f, 12f) })
            }
        }.getOrDefault(emptyMap())
    }
}
