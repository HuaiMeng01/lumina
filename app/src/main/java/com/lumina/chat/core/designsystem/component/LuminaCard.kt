package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 内容卡片（非玻璃）。
 *
 * 为什么内容不用玻璃：采样层里的玻璃会「自己采样自己」，既贵又错。
 * Miuix 的玻璃语言是「浮层玻璃」——顶栏、导航、按钮、弹窗、输入栏是玻璃，
 * 内容用半透明卡片 + Miuix 按压反馈（Sink）与玻璃拉开层级。
 */
@Composable
fun LuminaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    insideMargin: PaddingValues = PaddingValues(LuminaTokens.Spacing.card),
    cornerRadius: Dp = LuminaTokens.Radius.card,
    containerAlpha: Float = LuminaTokens.Alpha.CardSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.defaultColors(
        color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = containerAlpha),
    )
    if (onClick != null) {
        val haptics = LocalLuminaHaptics.current
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = colors,
            pressFeedbackType = PressFeedbackType.Sink,
            onClick = {
                haptics.click()
                onClick()
            },
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = colors,
            content = content,
        )
    }
}