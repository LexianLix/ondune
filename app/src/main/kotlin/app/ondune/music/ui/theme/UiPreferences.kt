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
    RICH("极致流光", "AGSL 流体背景、景深模糊歌词与全套弹簧动效"),
    BALANCED("轻盈省电", "保留核心转场与毛玻璃，降低动态背景帧率"),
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
    val iconStyle: AppIconStyle = AppIconStyle.AURORA,
    val showTranslation: Boolean = true,
    val showRomanization: Boolean = false,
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
        val icon = prefs.getString("icon", null)?.let { runCatching { AppIconStyle.valueOf(it) }.getOrNull() }
            ?: AppIconStyle.AURORA
        return UiPreferencesState(
            themeMode = theme,
            motionQuality = motion,
            iconStyle = icon,
            showTranslation = prefs.getBoolean("show_translation", true),
            showRomanization = prefs.getBoolean("show_romanization", false),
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

    fun setShowTranslation(show: Boolean) {
        prefs.edit().putBoolean("show_translation", show).apply()
        _state.value = _state.value.copy(showTranslation = show)
    }

    fun setShowRomanization(show: Boolean) {
        prefs.edit().putBoolean("show_romanization", show).apply()
        _state.value = _state.value.copy(showRomanization = show)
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
