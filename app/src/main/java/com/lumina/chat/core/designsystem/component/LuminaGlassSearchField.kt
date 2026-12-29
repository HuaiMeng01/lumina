package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Clear
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val SearchFieldHeight = 46.dp
private val SearchFieldCornerRadius = 23.dp

/**
 * 悬浮在内容之上的玻璃搜索框：外层 [LuminaGlassContainer] 采背景模糊，内层 Miuix [GlassTextField]。
 * 放在 [GlassPage] 的 `topContent` 固定槽位（独立玻璃层），列表滚动时能从搜索框下方穿透并被模糊。
 */
@Composable
fun LuminaGlassSearchField(
    state: TextFieldState,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索",
    readOnly: Boolean = false,
    onKeyboardAction: KeyboardActionHandler? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = MiuixTheme.colorScheme
    val hasText = state.text.isNotEmpty()
    LuminaGlassContainer(
        backdrop = backdrop,
        modifier = modifier
            .fillMaxWidth()
            .height(SearchFieldHeight),
        cornerRadius = SearchFieldCornerRadius,
    ) {
        GlassTextField(
            state = state,
            modifier = Modifier.fillMaxSize(),
            insideMargin = DpSize(15.dp, 12.dp),
            colors = GlassTextFieldDefaults.textFieldColors(backgroundColor = Color.Transparent),
            cornerRadius = SearchFieldCornerRadius,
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
                            contentDescription = "清除搜索",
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
}