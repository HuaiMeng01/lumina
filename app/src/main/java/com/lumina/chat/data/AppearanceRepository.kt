package com.lumina.chat.data

import android.content.Context
import com.lumina.chat.core.designsystem.theme.AppearanceSettings
import com.lumina.chat.core.designsystem.theme.MaterialStyle
import com.lumina.chat.core.designsystem.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 应用个性化设置仓库：内存状态 + SharedPreferences 持久化。
 * 负责主题模式、自动深色、动态取色、材质、预测性返回与触感反馈开关的读写。
 */
class AppearanceRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppearanceSettings> = _settings.asStateFlow()

    val current: AppearanceSettings
        get() = _settings.value

    fun update(settings: AppearanceSettings) {
        val normalized = settings.copy(
            materialStyle = settings.materialStyle.takeIf { it in MaterialStyle.entries }
                ?: AppearanceSettings().materialStyle,
            themeMode = settings.themeMode.takeIf { it in ThemeMode.entries }
                ?: AppearanceSettings().themeMode,
        )
        prefs.edit()
            .putString(KEY_THEME_MODE, normalized.themeMode.name)
            .putBoolean(KEY_AUTO_DARK, normalized.autoDarkMode)
            .putBoolean(KEY_DYNAMIC_COLOR, normalized.dynamicColor)
            .putBoolean(KEY_ADVANCED_MATERIAL, normalized.advancedMaterial)
            .putString(KEY_MATERIAL_STYLE, normalized.materialStyle.name)
            .putBoolean(KEY_PREDICTIVE_BACK, normalized.predictiveBack)
            .putBoolean(KEY_HAPTIC_FEEDBACK, normalized.hapticFeedback)
            .apply()
        _settings.value = normalized
    }

    private fun read(): AppearanceSettings {
        val defaults = AppearanceSettings()
        val themeMode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: defaults.themeMode
        val materialStyle = prefs.getString(KEY_MATERIAL_STYLE, null)
            ?.let { name -> MaterialStyle.entries.firstOrNull { it.name == name } }
            ?: defaults.materialStyle
        return AppearanceSettings(
            themeMode = themeMode,
            autoDarkMode = prefs.getBoolean(KEY_AUTO_DARK, defaults.autoDarkMode),
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, defaults.dynamicColor),
            advancedMaterial = prefs.getBoolean(KEY_ADVANCED_MATERIAL, defaults.advancedMaterial),
            materialStyle = materialStyle,
            predictiveBack = prefs.getBoolean(KEY_PREDICTIVE_BACK, defaults.predictiveBack),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, defaults.hapticFeedback),
        )
    }

    private companion object {
        const val PREFS_NAME = "lumina_appearance"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_AUTO_DARK = "auto_dark_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_ADVANCED_MATERIAL = "advanced_material"
        const val KEY_MATERIAL_STYLE = "material_style"
        const val KEY_PREDICTIVE_BACK = "predictive_back"
        const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
    }
}