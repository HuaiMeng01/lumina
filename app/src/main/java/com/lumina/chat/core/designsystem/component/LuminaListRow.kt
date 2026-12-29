package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置行左侧的彩色圆角图标底板（HyperOS 设置项样式）。
 * 纯色方块 + 白色图标，颜色取 [LuminaTokens.Tint]。
 */
@Composable
fun LuminaIconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.58f),
        )
    }
}

/**
 * 通用列表行：左图标 / 头像 + 标题（可选副标题）+ 右侧值 + 可选箭头。
 * 设置首页、搜索结果、子页信息行共用，保证行高与间距一致。
 *
 * 可点击行使用 Miuix 原生 [BasicComponent]，获得统一的按压反馈与无障碍语义；
 * 纯展示行（如应用详情里的版本信息）保持静态布局，不消费点击事件。
 */
@Composable
fun LuminaListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    valueModifier: Modifier = Modifier,
    titleColor: Color? = null,
    valueColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val endActions: @Composable RowScope.() -> Unit = {
        if (!value.isNullOrEmpty()) {
            Text(
                text = value,
                style = MiuixTheme.textStyles.body2,
                color = valueColor ?: colors.onSurfaceVariantSummary,
                maxLines = 1,
                modifier = valueModifier,
            )
        }
        if (showChevron) {
            if (!value.isNullOrEmpty()) {
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = MiuixIcons.ChevronForward,
                contentDescription = null,
                tint = colors.onSurfaceVariantActions,
                modifier = Modifier.size(LuminaTokens.Size.Chevron),
            )
        }
    }

    if (onClick != null) {
        val haptics = LocalLuminaHaptics.current
        BasicComponent(
            modifier = modifier.fillMaxWidth(),
            title = title,
            summary = subtitle?.takeIf { it.isNotEmpty() },
            startAction = leading,
            endActions = endActions,
            insideMargin = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
            onClick = {
                haptics.click()
                onClick()
            },
        )
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (subtitle != null) MiuixTheme.textStyles.title3 else MiuixTheme.textStyles.body1,
                    color = titleColor ?: colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            endActions()
        }
    }
}

/**
 * 开关设置行：整行可点、按压反馈由 Miuix [BasicComponent] 提供，
 * 右侧在 endActions 中放 Miuix [Switch]。用于替代各页面手写的 Row + Switch。
 */
@Composable
fun LuminaSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalLuminaHaptics.current
    val handleCheckedChange: (Boolean) -> Unit = { checked ->
        haptics.toggle()
        onCheckedChange(checked)
    }
    BasicComponent(
        modifier = modifier.fillMaxWidth(),
        title = title,
        summary = summary,
        endActions = {
            Switch(
                checked = checked,
                onCheckedChange = handleCheckedChange,
            )
        },
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
        onClick = { handleCheckedChange(!checked) },
    )
}