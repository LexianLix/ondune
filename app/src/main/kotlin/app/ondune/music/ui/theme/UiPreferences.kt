package app.ondune.music.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    DARK("深色模式"),
    LIGHT("浅色模式"),
}

enum class MotionQuality(val label: String, val subtitle: String) {
    RICH("极致流光", "AGSL 折射玻璃、流体黑胶与 120Hz 弹簧动效"),
    BALANCED("轻盈省电", "保留透明液态玻璃与核心动效，降低背景帧率"),
}

enum class AudioReactiveMode(val label: String, val multiplier: Float) {
    OFF("关闭", 0f),
    SUBTLE("柔和", 0.55f),
    VIVID("律动", 1.0f),
}

enum class DesktopLyricsStyle(val label: String, val subtitle: String) {
    LIQUID_GLASS("液态玻璃", "半透晶感胶囊衬底，任意壁纸清晰易读"),
    MINIMAL("极简悬浮", "无框柔光描边悬浮字，轻盈无遮挡"),
}

enum class LyricAlignMode(val label: String) {
    START("左对齐"),
    CENTER("居中"),
}

enum class LyricFontScale(val label: String, val sp: Float) {
    COMPACT("小", 23f),
    NORMAL("中", 27f),
    LARGE("大", 31f),
}

enum class AppIconStyle(
    val label: String,
    val subtitle: String,
    val aliasClassName: String,
) {
    AURORA("流光绯红", "极光渐变与月牙声波", "app.ondune.music.LauncherAurora"),
    OBSIDIAN("黑曜琉璃", "深邃暗夜与液态玻璃", "app.ondune.music.LauncherObsidian"),
    OPAL("晨曦晶透", "珍珠冷瓷与折射棱光", "app.ondune.music.LauncherOpal"),
}

data class UiPreferencesState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val motionQuality: MotionQuality = MotionQuality.RICH,
    val audioReactiveMode: AudioReactiveMode = AudioReactiveMode.SUBTLE,
    val lyricAlign: LyricAlignMode = LyricAlignMode.START,
    val lyricFontScale: LyricFontScale = LyricFontScale.NORMAL,
    val iconStyle: AppIconStyle = AppIconStyle.AURORA,
    val showTranslation: Boolean = true,
    val showRomanization: Boolean = false,
    val searchHistory: List<String> = emptyList(),
    // Native Desktop Floating Lyrics preferences
    val desktopLyricsEnabled: Boolean = false,
    val desktopLyricsLocked: Boolean = false,
    val desktopLyricsDualLine: Boolean = true,
    val desktopLyricsShowInApp: Boolean = false,
    val desktopLyricsStyle: DesktopLyricsStyle = DesktopLyricsStyle.LIQUID_GLASS,
    val desktopLyricsFontSp: Float = 16.5f,
    val desktopLyricsPosY: Float = 0.14f,
    val bluetoothLyricsEnabled: Boolean = false,
)

class UiPreferencesStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("ondune_ui_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<UiPreferencesState> = _state.asStateFlow()

    private fun load(): UiPreferencesState {
        val theme = prefs.getString("theme", null)?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.SYSTEM
        val motion = prefs.getString("motion", null)?.let { runCatching { MotionQuality.valueOf(it) }.getOrNull() }
            ?: MotionQuality.RICH
        val reactive = prefs.getString("audio_reactive", null)?.let { runCatching { AudioReactiveMode.valueOf(it) }.getOrNull() }
            ?: AudioReactiveMode.SUBTLE
        val lyricAlign = prefs.getString("lyric_align", null)?.let { runCatching { LyricAlignMode.valueOf(it) }.getOrNull() }
            ?: LyricAlignMode.START
        val lyricFont = prefs.getString("lyric_font", null)?.let { runCatching { LyricFontScale.valueOf(it) }.getOrNull() }
            ?: LyricFontScale.NORMAL
        val icon = prefs.getString("icon", null)?.let { runCatching { AppIconStyle.valueOf(it) }.getOrNull() }
            ?: AppIconStyle.AURORA
        val dlStyle = prefs.getString("dl_style", null)?.let { runCatching { DesktopLyricsStyle.valueOf(it) }.getOrNull() }
            ?: DesktopLyricsStyle.LIQUID_GLASS
        val history = prefs.getString("search_history_v1", "")
            ?.split('\u001F')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.take(16)
            .orEmpty()
        return UiPreferencesState(
            themeMode = theme,
            motionQuality = motion,
            audioReactiveMode = reactive,
            lyricAlign = lyricAlign,
            lyricFontScale = lyricFont,
            iconStyle = icon,
            showTranslation = prefs.getBoolean("show_translation", true),
            showRomanization = prefs.getBoolean("show_romanization", false),
            searchHistory = history,
            desktopLyricsEnabled = prefs.getBoolean("dl_enabled", false),
            desktopLyricsLocked = prefs.getBoolean("dl_locked", false),
            desktopLyricsDualLine = prefs.getBoolean("dl_dual", true),
            desktopLyricsShowInApp = prefs.getBoolean("dl_show_in_app", false),
            desktopLyricsStyle = dlStyle,
            desktopLyricsFontSp = prefs.getFloat("dl_font_sp", 16.5f).coerceIn(13f, 22f),
            desktopLyricsPosY = prefs.getFloat("dl_pos_y", 0.14f).coerceIn(0.06f, 0.86f),
            bluetoothLyricsEnabled = prefs.getBoolean("bt_lyrics_enabled", false),
        )
    }

    fun reload() {
        _state.value = load()
    }

    fun setBluetoothLyricsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("bt_lyrics_enabled", enabled).apply()
        _state.value = _state.value.copy(bluetoothLyricsEnabled = enabled)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme", mode.name).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setMotionQuality(quality: MotionQuality) {
        prefs.edit().putString("motion", quality.name).apply()
        _state.value = _state.value.copy(motionQuality = quality)
    }

    fun setAudioReactiveMode(mode: AudioReactiveMode) {
        prefs.edit().putString("audio_reactive", mode.name).apply()
        _state.value = _state.value.copy(audioReactiveMode = mode)
    }

    fun setLyricAlign(align: LyricAlignMode) {
        prefs.edit().putString("lyric_align", align.name).apply()
        _state.value = _state.value.copy(lyricAlign = align)
    }

    fun setLyricFontScale(scale: LyricFontScale) {
        prefs.edit().putString("lyric_font", scale.name).apply()
        _state.value = _state.value.copy(lyricFontScale = scale)
    }

    fun setShowTranslation(show: Boolean) {
        prefs.edit().putBoolean("show_translation", show).apply()
        _state.value = _state.value.copy(showTranslation = show)
    }

    fun setShowRomanization(show: Boolean) {
        prefs.edit().putBoolean("show_romanization", show).apply()
        _state.value = _state.value.copy(showRomanization = show)
    }

    fun setDesktopLyricsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("dl_enabled", enabled).apply()
        _state.value = _state.value.copy(desktopLyricsEnabled = enabled)
    }

    fun setDesktopLyricsLocked(locked: Boolean) {
        prefs.edit().putBoolean("dl_locked", locked).apply()
        _state.value = _state.value.copy(desktopLyricsLocked = locked)
    }

    fun setDesktopLyricsDualLine(dual: Boolean) {
        prefs.edit().putBoolean("dl_dual", dual).apply()
        _state.value = _state.value.copy(desktopLyricsDualLine = dual)
    }

    fun setDesktopLyricsShowInApp(show: Boolean) {
        prefs.edit().putBoolean("dl_show_in_app", show).apply()
        _state.value = _state.value.copy(desktopLyricsShowInApp = show)
    }

    fun setDesktopLyricsStyle(style: DesktopLyricsStyle) {
        prefs.edit().putString("dl_style", style.name).apply()
        _state.value = _state.value.copy(desktopLyricsStyle = style)
    }

    fun setDesktopLyricsFontSp(sp: Float) {
        val clamped = sp.coerceIn(13f, 22f)
        prefs.edit().putFloat("dl_font_sp", clamped).apply()
        _state.value = _state.value.copy(desktopLyricsFontSp = clamped)
    }

    fun setDesktopLyricsPosY(fraction: Float) {
        val clamped = fraction.coerceIn(0.06f, 0.86f)
        prefs.edit().putFloat("dl_pos_y", clamped).apply()
        _state.value = _state.value.copy(desktopLyricsPosY = clamped)
    }

    fun recordSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _state.value.searchHistory.filterNot { it == clean }).take(16)
        prefs.edit().putString("search_history_v1", updated.joinToString("\u001F")).apply()
        _state.value = _state.value.copy(searchHistory = updated)
    }

    fun removeSearchQuery(query: String) {
        val updated = _state.value.searchHistory.filterNot { it == query }
        prefs.edit().putString("search_history_v1", updated.joinToString("\u001F")).apply()
        _state.value = _state.value.copy(searchHistory = updated)
    }

    fun clearSearchHistory() {
        prefs.edit().remove("search_history_v1").apply()
        _state.value = _state.value.copy(searchHistory = emptyList())
    }

    fun setIconStyle(style: AppIconStyle) {
        if (_state.value.iconStyle == style) return
        prefs.edit().putString("icon", style.name).apply()
        _state.value = _state.value.copy(iconStyle = style)
        val pm = context.packageManager
        AppIconStyle.entries.forEach { candidate ->
            val component = ComponentName(context.packageName, candidate.aliasClassName)
            val newState = if (candidate == style) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                pm.setComponentEnabledSetting(component, newState, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
