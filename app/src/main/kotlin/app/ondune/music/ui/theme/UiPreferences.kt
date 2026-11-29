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
    RICH("极致流光", "AGSL 折射玻璃、流体背景与 120Hz 弹簧动效"),
    BALANCED("轻盈省电", "保留透明液态玻璃与核心动效，降低背景帧率"),
}

enum class PlayerStyle(val label: String, val shortLabel: String, val subtitle: String) {
    AURORA_GLASS("极简流光", "流光", "Apple Music iOS 26 悬浮大封面与液态玻璃控制岛"),
    VINYL_TURNTABLE("黑胶唱机", "黑胶", "Salt Player 拟物旋转唱片与机械唱臂落针动画"),
    FULL_BLEED_POSTER("全屏海报", "海报", "专辑封面铺满整屏，叠加透明液态玻璃控制层"),
    SPLIT_LYRIC_STAGE("同屏歌词", "同屏", "精致微缩封面 + 中央实时逐字滚动歌词同屏共赏"),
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
    val playerStyle: PlayerStyle = PlayerStyle.AURORA_GLASS,
    val lyricAlign: LyricAlignMode = LyricAlignMode.START,
    val lyricFontScale: LyricFontScale = LyricFontScale.NORMAL,
    val iconStyle: AppIconStyle = AppIconStyle.AURORA,
    val showTranslation: Boolean = true,
    val showRomanization: Boolean = false,
    val searchHistory: List<String> = emptyList(),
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
        val playerStyle = prefs.getString("player_style", null)?.let { runCatching { PlayerStyle.valueOf(it) }.getOrNull() }
            ?: PlayerStyle.AURORA_GLASS
        val lyricAlign = prefs.getString("lyric_align", null)?.let { runCatching { LyricAlignMode.valueOf(it) }.getOrNull() }
            ?: LyricAlignMode.START
        val lyricFont = prefs.getString("lyric_font", null)?.let { runCatching { LyricFontScale.valueOf(it) }.getOrNull() }
            ?: LyricFontScale.NORMAL
        val icon = prefs.getString("icon", null)?.let { runCatching { AppIconStyle.valueOf(it) }.getOrNull() }
            ?: AppIconStyle.AURORA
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
            playerStyle = playerStyle,
            lyricAlign = lyricAlign,
            lyricFontScale = lyricFont,
            iconStyle = icon,
            showTranslation = prefs.getBoolean("show_translation", true),
            showRomanization = prefs.getBoolean("show_romanization", false),
            searchHistory = history,
        )
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme", mode.name).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setMotionQuality(quality: MotionQuality) {
        prefs.edit().putString("motion", quality.name).apply()
        _state.value = _state.value.copy(motionQuality = quality)
    }

    fun setPlayerStyle(style: PlayerStyle) {
        prefs.edit().putString("player_style", style.name).apply()
        _state.value = _state.value.copy(playerStyle = style)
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
