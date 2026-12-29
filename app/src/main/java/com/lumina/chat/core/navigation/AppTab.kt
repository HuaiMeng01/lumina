package com.lumina.chat.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.lumina.chat.core.i18n.tr
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Settings

/**
 * 一级导航：只有「消息」「设置」两个入口。
 * 顺序即底部导航的展示顺序，也作为 rememberSaveable 的下标值。
 */
enum class AppTab(
    val labelZh: String,
    val icon: ImageVector,
) {
    Messages("消息", MiuixIcons.Messages),
    Settings("设置", MiuixIcons.Settings),
}

val AppTab.label: String
    @Composable get() = tr(labelZh)