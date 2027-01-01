package com.lumina.chat.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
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
 * 传入 [progress]（0f..1f）时，胶囊内部自左向右以双层水波填充主色进度，文字仍居中显示。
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
    val wavePhase = remember { Animatable(0f) }
    LaunchedEffect(showProgress) {
        if (showProgress) {
            while (true) {
                wavePhase.snapTo(0f)
                wavePhase.animateTo(
                    targetValue = (2.0 * PI).toFloat(),
                    animationSpec = tween(
                        durationMillis = 1400,
                        easing = LinearEasing,
                    ),
                )
            }
        } else {
            wavePhase.snapTo(0f)
        }
    }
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
                            val currentProgress = animatedProgress.coerceIn(0f, 1f)
                            if (currentProgress <= 0.001f) return@drawBehind
                            val fillColor = colors.primary.copy(alpha = 0.42f)
                            if (currentProgress >= 0.999f) {
                                drawRect(color = fillColor, size = Size(size.width, size.height))
                                return@drawBehind
                            }
                            val waveHeight = 3.5.dp.toPx()
                            val amplitude = waveHeight * minOf(1f, currentProgress * 12f)
                            val frontEdge = size.width * currentProgress
                            val tau = (2.0 * PI).toFloat()
                            val cycles = 1.45f
                            val phase = wavePhase.value
                            fun wavePath(edgeX: Float, phaseOffset: Float, waveAmplitude: Float): Path {
                                val path = Path()
                                path.moveTo(0f, 0f)
                                val steps = 20
                                for (index in 0..steps) {
                                    val t = index / steps.toFloat()
                                    val y = size.height * t
                                    val wave = sin(t * tau * cycles + phase + phaseOffset)
                                    val x = (edgeX + wave * waveAmplitude).coerceIn(0f, size.width)
                                    path.lineTo(x, y)
                                }
                                path.lineTo(0f, size.height)
                                path.close()
                                return path
                            }
                            val trailEdge = (frontEdge + 7.dp.toPx()).coerceAtMost(size.width)
                            drawPath(
                                path = wavePath(trailEdge, 2.1f, amplitude * 0.9f),
                                color = colors.primary.copy(alpha = 0.20f),
                            )
                            drawPath(
                                path = wavePath(frontEdge, 0f, amplitude),
                                color = fillColor,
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