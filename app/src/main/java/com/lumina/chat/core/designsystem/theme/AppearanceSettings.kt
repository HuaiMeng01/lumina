package com.lumina.chat.core.designsystem.theme

/**
 * 应用个性化设置（持久化到 SharedPreferences）。
 *
 * 单独抽成不可变数据类，既作为 [AppThemeState] 的初始值 / 快照，
 * 也方便后续做设置迁移与单元测试。
 */
data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.Light,
    val autoDarkMode: Boolean = true,
    val dynamicColor: Boolean = false,
    val advancedMaterial: Boolean = true,
    val materialStyle: MaterialStyle = MaterialStyle.SoftGlass,
    val predictiveBack: Boolean = true,
    val hapticFeedback: Boolean = true,
)