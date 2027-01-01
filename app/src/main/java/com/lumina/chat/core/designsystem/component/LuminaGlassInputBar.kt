package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Photos
import top.yukonga.miuix.kmp.icon.extended.Send
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 玻璃输入条：外层 [LuminaGlassContainer]（PuredThinGlass），内层 [GlassTextField] 适配玻璃表面。
 *
 * - 左侧相册按钮选择照片，选中的照片以缩略图显示在输入框上方，可移除后再发送；
 * - 生成中右侧按钮切换为「停止」，点击调用 [onStop]；空闲时为发送键；
 * - [sendOnEnter] 开启后回车直接发送，关闭时回车在输入框内换行；
 * - 必须放在 [GlassPage] 的 `bottomBar` 插槽（采样层之外），不要放进页面 content 里。
 */
@Composable
fun LuminaGlassInputBar(
    backdrop: LayerBackdrop,
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = tr("给 Lumina 发消息…"),
    isGenerating: Boolean = false,
    sendOnEnter: Boolean = false,
    onStop: () -> Unit = {},
    attachmentPath: String? = null,
    onPickPhoto: () -> Unit = {},
    onClearAttachment: () -> Unit = {},
) {
    val canSend = (value.isNotBlank() || attachmentPath != null) && !isGenerating
    LuminaGlassContainer(
        backdrop = backdrop,
        modifier = modifier.fillMaxWidth(),
        cornerRadius = LuminaTokens.Radius.input,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (attachmentPath != null) {
                val bitmap = remember(attachmentPath) {
                    runCatching { BitmapFactory.decodeFile(attachmentPath)?.asImageBitmap() }.getOrNull()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = LuminaTokens.Spacing.md,
                            end = LuminaTokens.Spacing.xs,
                            top = LuminaTokens.Spacing.sm,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = tr("待发送照片"),
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(LuminaTokens.Radius.chip)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    LuminaGlassIconButton(
                        onClick = onClearAttachment,
                        icon = MiuixIcons.Close,
                        contentDescription = tr("移除照片"),
                        backdrop = backdrop,
                        size = 34.dp,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = LuminaTokens.Spacing.xs,
                        end = LuminaTokens.Spacing.xs,
                        top = LuminaTokens.Spacing.xs,
                        bottom = LuminaTokens.Spacing.xs,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
            ) {
                if (!isGenerating) {
                    LuminaGlassIconButton(
                        onClick = onPickPhoto,
                        icon = MiuixIcons.Photos,
                        contentDescription = tr("发送照片"),
                        backdrop = backdrop,
                        size = 40.dp,
                    )
                }
                GlassTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .weight(1f)
                        .onPreviewKeyEvent { event ->
                            val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                            if (sendOnEnter && event.type == KeyEventType.KeyDown && isEnter) {
                                if (canSend) onSend()
                                true
                            } else {
                                false
                            }
                        },
                    label = placeholder,
                    useLabelAsPlaceholder = true,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (sendOnEnter) ImeAction.Send else ImeAction.Default,
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (sendOnEnter && canSend) onSend()
                        },
                    ),
                )
                LuminaGlassIconButton(
                    onClick = {
                        if (isGenerating) onStop() else if (canSend) onSend()
                    },
                    icon = if (isGenerating) MiuixIcons.Close else MiuixIcons.Send,
                    contentDescription = if (isGenerating) tr("停止生成") else tr("发送"),
                    backdrop = backdrop,
                    enabled = isGenerating || canSend,
                    iconTint = when {
                        isGenerating -> MiuixTheme.colorScheme.error
                        canSend -> MiuixTheme.colorScheme.primary
                        else -> null
                    },
                    size = 42.dp,
                )
            }
        }
    }
}