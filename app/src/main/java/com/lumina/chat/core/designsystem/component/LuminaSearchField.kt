package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Clear
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置页搜索框（内容层组件，非玻璃）。
 * Miuix TextField 的圆角胶囊样式，始终放在采样层里，作为内容的一部分被顶栏玻璃折射。
 * 传入 [TextFieldState]，输入时由调用方读取 `state.text` 实时过滤；
 * 搜索激活态可传 [onKeyboardAction]（键盘搜索键提交）与 [interactionSource]。
 */
@Composable
fun LuminaSearchField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = tr("搜索系统设置项"),
    readOnly: Boolean = false,
    onKeyboardAction: KeyboardActionHandler? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = MiuixTheme.colorScheme
    val hasText = state.text.isNotEmpty()
    TextField(
        state = state,
        modifier = modifier,
        insideMargin = DpSize(14.dp, 11.dp),
        colors = TextFieldDefaults.textFieldColors(
            backgroundColor = colors.secondaryContainer,
            labelColor = colors.onSurfaceVariantSummary,
            borderColor = colors.primary,
        ),
        cornerRadius = 23.dp,
        label = placeholder,
        useLabelAsPlaceholder = true,
        readOnly = readOnly,
        textStyle = MiuixTheme.textStyles.body1,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = onKeyboardAction,
        interactionSource = interactionSource,
        lineLimits = TextFieldLineLimits.SingleLine,
        leadingIcon = {
            Box(modifier = Modifier.padding(start = 14.dp, end = 8.dp)) {
                Icon(
                    imageVector = MiuixIcons.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariantSummary,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        trailingIcon = if (hasText && !readOnly) {
            {
                IconButton(
                    onClick = { state.clearText() },
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(34.dp),
                ) {
                    Icon(
                        imageVector = MiuixIcons.Clear,
                        contentDescription = tr("清除搜索"),
                        tint = colors.onSurfaceVariantSummary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
    )
}