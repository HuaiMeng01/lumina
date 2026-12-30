package com.lumina.chat.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.theme.MaterialStyle
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 底部悬浮主操作条：Miuix [GlassFloatingToolbar]（主色玻璃胶囊）+ Miuix [Button]。
 *
 * - 必须放在 [GlassPage] 的 `bottomBar` 插槽（采样层之外），不要放进页面 content 里；
 * - 调用方负责用 `windowInsetsPadding` 避让导航栏与输入法；
 * - 高级材质关闭时 GlassFloatingToolbar 自动退回纯色 `fill`（主色实心胶囊）；
 * - 主色层比圆形 FAB 更实（柔光玻璃 86% / 轻柔透砂 92%），保证主操作文字在浅色背景下的对比度。
 */
@Composable
fun LuminaGlassFloatingActionBar(
    text: String,
    onClick: () -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outSidePadding: PaddingValues = PaddingValues(
        horizontal = LuminaTokens.Spacing.page,
        vertical = LuminaTokens.Spacing.sm,
    ),
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val primary = MiuixTheme.colorScheme.primary
    val onPrimary = MiuixTheme.colorScheme.onPrimary
    val toolbarMaterial = remember(spec.material, spec.materialStyle, primary) {
        // 主操作文字需要足够对比度：柔光玻璃保留少量通透感，轻柔透砂模糊更重、主色层再加深一档。
        val tintAlpha = when (spec.materialStyle) {
            MaterialStyle.SoftGlass -> 0.86f
            MaterialStyle.SoftFrost -> 0.92f
        }
        spec.material.copy(
            third = GlassColorLayer(
                primary.copy(alpha = tintAlpha),
                GlassColorBlendMode.SrcOver,
            ),
        )
    }
    GlassFloatingToolbar(
        modifier = modifier.fillMaxWidth(),
        backdrop = if (spec.advanced) backdrop else null,
        cornerRadius = LuminaTokens.Radius.sheet,
        outSidePadding = outSidePadding,
        style = spec.style,
        material = toolbarMaterial,
        fill = primary,
        stroke = spec.stroke,
        shadow = GlassShadows.Regular,
    ) {
        Button(
            onClick = {
                if (enabled) {
                    haptics.click()
                    onClick()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            cornerRadius = LuminaTokens.Radius.sheet,
            colors = ButtonDefaults.buttonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                contentColor = onPrimary,
                disabledContentColor = onPrimary.copy(alpha = 0.45f),
            ),
            insideMargin = PaddingValues(vertical = 14.dp),
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    }
}

/**
 * 底部悬浮次级操作条：白色薄玻璃胶囊 + Miuix [Button]。
 * 用于「检查更新」这类不抢主操作色的悬浮按钮；高级材质关闭时退回 surfaceContainer 纯色胶囊。
 * 传入 [progress]（0f..1f）时，胶囊内部自左向右填充主色进度，文字仍居中显示。
 */
@Composable
fun LuminaGlassFloatingButton(
    text: String,
    onClick: () -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    progress: Float? = null,
    outSidePadding: PaddingValues = PaddingValues(
        horizontal = LuminaTokens.Spacing.page,
        vertical = LuminaTokens.Spacing.sm,
    ),
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme
    val buttonShape = RoundedCornerShape(LuminaTokens.Radius.sheet)
    val showProgress = progress != null
    val animatedProgress by animateFloatAsState(
        targetValue = progress?.coerceIn(0f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = LuminaTokens.Motion.Fast),
        label = "updateProgress",
    )
    val toolbarMaterial = remember(spec.material, showProgress, colors.primary) {
        if (showProgress) {
            spec.material.copy(
                third = GlassColorLayer(
                    colors.primary.copy(alpha = 0.12f),
                    GlassColorBlendMode.SrcOver,
                ),
            )
        } else {
            spec.material
        }
    }
    GlassFloatingToolbar(
        modifier = modifier.fillMaxWidth(),
        backdrop = if (spec.advanced) backdrop else null,
        cornerRadius = LuminaTokens.Radius.sheet,
        outSidePadding = outSidePadding,
        style = spec.style,
        material = toolbarMaterial,
        fill = colors.surfaceContainer,
        stroke = spec.stroke,
        shadow = GlassShadows.Regular,
    ) {
        Button(
            onClick = {
                if (enabled) {
                    haptics.click()
                    onClick()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(buttonShape)
                .then(
                    if (showProgress) {
                        Modifier.drawBehind {
                            drawRect(
                                color = colors.primary.copy(alpha = 0.45f),
                                size = Size(size.width * animatedProgress, size.height),
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
            enabled = enabled,
            cornerRadius = LuminaTokens.Radius.sheet,
            colors = ButtonDefaults.buttonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                contentColor = colors.onSurface,
                disabledContentColor = if (showProgress) {
                    colors.onSurface
                } else {
                    colors.onSurface.copy(alpha = 0.45f)
                },
            ),
            insideMargin = PaddingValues(vertical = 14.dp),
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    }
}