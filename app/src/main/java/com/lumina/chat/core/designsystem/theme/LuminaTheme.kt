package com.lumina.chat.core.designsystem.theme

import com.lumina.chat.core.i18n.tr

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.feedback.ViewLuminaHaptics
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 应用级主题状态。
 *
 * 为什么自己包一层：Miuix 的 [ThemeController] 属性是只读的，
 * 切换深浅色 / 动态取色需要重建 controller。这里把「用户意图」收在一个稳定状态对象里，
 * 由 [LuminaTheme] 负责把它翻译成 Miuix 的配色模式与全局玻璃配置。
 *
 * 所有字段都落在同一个 [AppearanceSettings] 快照里，每次修改同步写回仓库，
 * 应用重启后自动恢复；自动深色开启时由系统深浅色决定实际外观。
 */
@Stable
class AppThemeState(
    initial: AppearanceSettings = AppearanceSettings(),
    private val onChanged: (AppearanceSettings) -> Unit = {},
) {
    var settings by mutableStateOf(initial)
        private set

    private fun update(transform: (AppearanceSettings) -> AppearanceSettings) {
        val next = transform(settings)
        if (next != settings) {
            settings = next
            onChanged(next)
        }
    }

    var mode: ThemeMode
        get() = settings.themeMode
        set(value) = update { it.copy(themeMode = value) }

    var autoDarkMode: Boolean
        get() = settings.autoDarkMode
        set(value) = update { it.copy(autoDarkMode = value) }

    var dynamicColor: Boolean
        get() = settings.dynamicColor
        set(value) = update { it.copy(dynamicColor = value) }

    var advancedMaterial: Boolean
        get() = settings.advancedMaterial
        set(value) = update { it.copy(advancedMaterial = value) }

    var materialStyle: MaterialStyle
        get() = settings.materialStyle
        set(value) = update { it.copy(materialStyle = value) }

    var predictiveBack: Boolean
        get() = settings.predictiveBack
        set(value) = update { it.copy(predictiveBack = value) }

    var hapticFeedback: Boolean
        get() = settings.hapticFeedback
        set(value) = update { it.copy(hapticFeedback = value) }

    /** 手动点选浅色 / 深色预览卡时同时关闭自动切换，保证手动选择立即生效 */
    fun selectManualMode(value: ThemeMode) {
        update { it.copy(autoDarkMode = false, themeMode = value) }
    }

    fun effectiveDark(systemDark: Boolean): Boolean =
        if (settings.autoDarkMode) systemDark else settings.themeMode == ThemeMode.Dark

    fun effectiveMode(systemDark: Boolean): ThemeMode =
        if (effectiveDark(systemDark)) ThemeMode.Dark else ThemeMode.Light
}

enum class ThemeMode(val labelZh: String) {
    Light("浅色模式"),
    Dark("深色模式"),
}

val ThemeMode.label: String
    @Composable get() = tr(labelZh)

val LocalAppThemeState = staticCompositionLocalOf { AppThemeState() }

/** 动态取色的品牌种子色：与 Miuix 默认主色一致的 HyperOS 蓝 */
private val BrandSeed = Color(0xFF3482FF)

/**
 * 配色策略：
 * - 默认（dynamicColor = false）：直接使用 Miuix 的官方 [lightColorScheme] / [darkColorScheme]，
 *   即 HyperOS 配色（#F7F7F7 背景、纯白卡片、#3482FF 主色），不经过莫奈调色板，避免整体偏紫；
 * - 动态取色（dynamicColor = true）：用 [ThemeController] 的 Monet* 模式按品牌蓝生成整套配色。
 * 同时把当前「高级材质 / 材质风格」推导出的 [LuminaGlassSpec] 提供给全局玻璃组件，
 * 并把受「触感反馈」开关控制的 [LuminaHaptics] 提供给所有交互组件。
 */
@Composable
fun LuminaTheme(
    state: AppThemeState,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val haptics = remember(view) {
        ViewLuminaHaptics(view) { state.hapticFeedback }
    }
    val systemDark = isSystemInDarkTheme()
    val isDark = state.effectiveDark(systemDark)
    val glassSpec = remember(isDark, state.advancedMaterial, state.materialStyle) {
        buildLuminaGlassSpec(
            isDark = isDark,
            advanced = state.advancedMaterial,
            materialStyle = state.materialStyle,
        )
    }
    CompositionLocalProvider(
        LocalAppThemeState provides state,
        LocalLuminaGlassSpec provides glassSpec,
        LocalLuminaHaptics provides haptics,
    ) {
        if (state.dynamicColor) {
            val controller = remember(isDark) {
                ThemeController(
                    colorSchemeMode = resolveMonetMode(isDark),
                    keyColor = BrandSeed,
                )
            }
            MiuixTheme(controller = controller, content = content)
        } else {
            val colors = remember(isDark) {
                if (isDark) darkColorScheme() else lightColorScheme()
            }
            MiuixTheme(colors = colors, content = content)
        }
    }
}

private fun resolveMonetMode(isDark: Boolean): ColorSchemeMode {
    return if (isDark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
}