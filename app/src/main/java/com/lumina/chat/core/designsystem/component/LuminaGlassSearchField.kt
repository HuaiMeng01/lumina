package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haooz.softglass.GlassMaterialLevel
import com.haooz.softglass.GlassPreset
import com.haooz.softglass.chromeStyle
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.tuning
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.theme.MaterialStyle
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

private val SearchFieldHeight = LuminaTokens.Size.SearchFieldHeight
private val SearchFieldCornerRadius = LuminaTokens.Size.SearchFieldHeight / 2
private const val SOFT_GLASS_SEARCH_KEY = "LuminaSoftGlassSearchField"

/**
 * 悬浮在内容之上的玻璃搜索框：外层用 SoftGlass 采样背景并绘制折射 / 边光，
 * 内层保留 Miuix [GlassTextField] 的输入、焦点与清除逻辑。
 * 放在采样层之外（如 [LuminaScrollHeaderPage] 的 `overlay` 或搜索激活态的 [LuminaGlassSearchLayer]），
 * 列表滚动时内容从搜索框下方穿过并被实时折射。
 *
 * @param backdrop Miuix 采样背板，仅高级材质关闭时的纯色回退路径使用
 * @param softBackdrop SoftGlass 采样背板；为空时回退到 Miuix [LuminaGlassContainer]
 */
@Composable
fun LuminaGlassSearchField(
    state: TextFieldState,
    backdrop: LayerBackdrop,
    softBackdrop: GlassBackdrop? = null,
    modifier: Modifier = Modifier,
    placeholder: String = tr("搜索"),
    readOnly: Boolean = false,
    onKeyboardAction: KeyboardActionHandler? = null,
    interactionSource: MutableInteractionSource? = null,
    fieldModifier: Modifier = Modifier,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val softGlassBackdrop = if (glassSpec.advanced) softBackdrop else null

    if (softGlassBackdrop != null) {
        val level = remember(glassSpec.materialStyle) {
            when (glassSpec.materialStyle) {
                MaterialStyle.SoftGlass -> GlassMaterialLevel.SOFT
                MaterialStyle.SoftFrost -> GlassMaterialLevel.FROSTED
            }
        }
        val blurDp = remember(level) { level.tuning().blurDp }
        val glassStyle = remember(glassSpec.materialStyle, glassSpec.isDark) {
            GlassPreset.Default.chromeStyle(
                level = level,
                isDark = glassSpec.isDark,
                fill = ThemeFill,
                tone = BrightTone,
            )
        }
        // drawBackdrop 按引用比较 effects：每帧新建会重新录制采样层
        val effects: GlassEffectScope.() -> Unit = remember(blurDp, glassStyle) {
            {
                blur(blurDp.dp.toPx())
                runtimeShaderEffect(
                    key = SOFT_GLASS_SEARCH_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
        val searchShape = remember { ContinuousCapsule() }
        val shape: () -> androidx.compose.ui.graphics.Shape = remember(searchShape) { { searchShape } }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(SearchFieldHeight)
                .drawBackdrop(
                    backdrop = softGlassBackdrop,
                    shape = shape,
                    effects = effects,
                    shadow = null,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            SearchFieldContent(
                state = state,
                placeholder = placeholder,
                readOnly = readOnly,
                onKeyboardAction = onKeyboardAction,
                interactionSource = interactionSource,
                fieldModifier = fieldModifier,
            )
        }
    } else {
        LuminaGlassContainer(
            backdrop = backdrop,
            modifier = modifier
                .fillMaxWidth()
                .height(SearchFieldHeight),
            cornerRadius = SearchFieldCornerRadius,
        ) {
            SearchFieldContent(
                state = state,
                placeholder = placeholder,
                readOnly = readOnly,
                onKeyboardAction = onKeyboardAction,
                interactionSource = interactionSource,
                fieldModifier = fieldModifier,
            )
        }
    }
}

@Composable
private fun SearchFieldContent(
    state: TextFieldState,
    placeholder: String,
    readOnly: Boolean,
    onKeyboardAction: KeyboardActionHandler?,
    interactionSource: MutableInteractionSource?,
    fieldModifier: Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val hasText = state.text.isNotEmpty()
    GlassTextField(
        state = state,
        modifier = Modifier.fillMaxSize().then(fieldModifier),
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
