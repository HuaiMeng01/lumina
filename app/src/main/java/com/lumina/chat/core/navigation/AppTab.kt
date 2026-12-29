package com.lumina.chat.core.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Settings

/**
 * 一级导航：只有「消息」「设置」两个入口。
 * 顺序即底部导航的展示顺序，也作为 rememberSaveable 的下标值。
 */
enum class AppTab(
    val label: String,
    val icon: ImageVector,
) {
    Messages("消息", MiuixIcons.Messages),
    Settings("设置", MiuixIcons.Settings),
}