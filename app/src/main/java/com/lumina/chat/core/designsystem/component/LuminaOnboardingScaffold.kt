package com.lumina.chat.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 首次引导骨架：
 * - 采样层：极光渐变背景 + 引导内容（透明背景）；
 * - 玻璃层：左上圆形返回按钮、底部主操作胶囊、欢迎页圆形箭头按钮。
 * 与 [GlassPage] 的分层约定一致，玻璃只浮在采样层之外。
 */
@Composable
fun LuminaOnboardingScaffold(
    modifier: Modifier = Modifier,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    primaryText: String? = null,
    primaryEnabled: Boolean = true,
    onPrimaryClick: () -> Unit = {},
    showArrow: Boolean = false,
    arrowEnabled: Boolean = true,
    arrowAlpha: Float = 1f,
    onArrowClick: () -> Unit = {},
    dimOverlay: Float = 0f,
    content: @Composable () -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f

    Box(modifier.fillMaxSize()) {
        // ① 采样层：背景 + 页面内容 + 启动过渡暗幕
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            OnboardingAuroraBackground(
                modifier = Modifier.matchParentSize(),
                isDark = isDark,
            )
            content()
            if (dimOverlay > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF221A3F).copy(alpha = dimOverlay.coerceIn(0f, 1f))),
                )
            }
        }

        // ② 玻璃层：左上返回按钮
        if (showBack) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = LuminaTokens.Spacing.page, top = LuminaTokens.Spacing.sm),
            ) {
                LuminaGlassIconButton(
                    onClick = {
                        haptics.click()
                        onBack()
                    },
                    icon = MiuixIcons.Back,
                    contentDescription = tr("返回"),
                    backdrop = backdrop,
                )
            }
        }

        // ② 玻璃层：底部主操作胶囊
        if (primaryText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = LuminaTokens.Spacing.sm),
            ) {
                LuminaGlassFloatingActionBar(
                    text = primaryText,
                    onClick = onPrimaryClick,
                    backdrop = backdrop,
                    enabled = primaryEnabled,
                    outSidePadding = PaddingValues(
                        horizontal = LuminaTokens.Spacing.page,
                        vertical = LuminaTokens.Spacing.md,
                    ),
                )
            }
        }

        // ② 玻璃层：欢迎页圆形箭头
        if (showArrow) {
            val alpha = arrowAlpha.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 88.dp)
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = 0.92f + 0.08f * alpha
                        scaleY = 0.92f + 0.08f * alpha
                    },
            ) {
                OnboardingRoundArrowButton(
                    onClick = onArrowClick,
                    enabled = arrowEnabled && alpha > 0.75f,
                    backdrop = backdrop,
                )
            }
        }
    }
}

/**
 * 欢迎页品牌字：大号蓝紫粉渐变 "Lumina" + 呼吸柔光 + 小字副标题。
 * 保留浅色极光背景，深浅色主题各用一套高可读的渐变字色（色值仅允许在 designsystem 内）。
 */
@Composable
fun LuminaOnboardingWelcomeHero(
    title: String,
    subtitle: String,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val gradient = if (isDark) {
        listOf(Color(0xFFD9B8FF), Color(0xFFFFB3D1), Color(0xFFB8C8FF))
    } else {
        listOf(Color(0xFF3D6BFF), Color(0xFF7A52E8), Color(0xFFC94BA6), Color(0xFF6A49D8))
    }
    val glowColors = if (isDark) {
        listOf(
            Color(0xFFD0B8FF).copy(alpha = 0.30f),
            Color(0xFFFFB3D1).copy(alpha = 0.14f),
            Color.Transparent,
        )
    } else {
        listOf(
            Color(0xFF9BB8FF).copy(alpha = 0.36f),
            Color(0xFFD2B8FF).copy(alpha = 0.20f),
            Color.Transparent,
        )
    }
    val glowTransition = rememberInfiniteTransition(label = "onboarding-wordmark-glow")
    val glowPulse by glowTransition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow-pulse",
    )
    val progress = alpha.coerceIn(0f, 1f)
    val subtitleProgress = ((progress - 0.42f) / 0.58f).coerceIn(0f, 1f)
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = 0.25f + 0.75f * progress
            translationY = (1f - progress) * 22f
            val scale = 0.94f + 0.06f * progress
            scaleX = scale
            scaleY = scale
        },
        contentAlignment = Alignment.Center,
    ) {
        // 标题后方的柔光随极光缓慢呼吸，不抢底部箭头
        Canvas(
            modifier = Modifier
                .width(320.dp)
                .height(180.dp)
                .graphicsLayer { this.alpha = glowPulse },
        ) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = glowColors,
                    center = center,
                    radius = size.minDimension * 0.48f,
                ),
                topLeft = Offset.Zero,
                size = size,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                text = title,
                style = TextStyle(
                    brush = Brush.linearGradient(colors = gradient),
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    textAlign = TextAlign.Center,
                    shadow = if (isDark) {
                        Shadow(
                            color = Color(0x55C7A6FF),
                            offset = Offset(0f, 8f),
                            blurRadius = 24f,
                        )
                    } else {
                        Shadow(
                            color = Color(0x447B5CE6),
                            offset = Offset(0f, 8f),
                            blurRadius = 22f,
                        )
                    },
                ),
            )
            Spacer(Modifier.height(14.dp))
            BasicText(
                text = subtitle,
                modifier = Modifier.graphicsLayer {
                    this.alpha = subtitleProgress
                    translationY = (1f - subtitleProgress) * 10f
                },
                style = TextStyle(
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

@Composable
private fun OnboardingRoundArrowButton(
    onClick: () -> Unit,
    enabled: Boolean,
    backdrop: LayerBackdrop,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val arrowColor = MiuixTheme.colorScheme.onSurface
    val arrowLabel = tr("开始设置")
    GlassIconButton(
        onClick = {
            if (enabled) {
                haptics.click()
                onClick()
            }
        },
        modifier = Modifier,
        backdrop = if (spec.advanced) backdrop else null,
        style = spec.style,
        material = spec.material,
        size = 76.dp,
    ) {
        Canvas(
            modifier = Modifier
                .size(30.dp)
                .semantics { contentDescription = arrowLabel },
        ) {
            val stroke = 2.6.dp.toPx()
            val y = size.height / 2f
            val startX = size.width * 0.10f
            val endX = size.width * 0.90f
            drawLine(
                color = arrowColor,
                start = Offset(startX, y),
                end = Offset(endX, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(endX - size.width * 0.28f, y - size.height * 0.26f),
                end = Offset(endX, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = arrowColor,
                start = Offset(endX - size.width * 0.28f, y + size.height * 0.26f),
                end = Offset(endX, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 首次引导的柔光极光背景：不透明底 + 多团缓慢漂移的蓝紫色光雾 */
@Composable
private fun OnboardingAuroraBackground(
    modifier: Modifier = Modifier,
    isDark: Boolean,
) {
    val transition = rememberInfiniteTransition(label = "onboarding-aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "phase",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minSide = minOf(w, h)
        val t = phase * 2f * PI.toFloat()
        val base = if (isDark) Color(0xFF0C0F22) else Color(0xFFF7F8FF)
        drawRect(color = base)

        if (isDark) {
            drawOrb(Offset(w * (0.16f + 0.05f * sin(t)), h * (0.12f + 0.03f * cos(t))), minSide * 0.78f, Color(0xFF5568FF).copy(alpha = 0.42f))
            drawOrb(Offset(w * (0.86f + 0.04f * cos(t * 0.8f)), h * (0.20f + 0.04f * sin(t))), minSide * 0.68f, Color(0xFF3B8CFF).copy(alpha = 0.34f))
            drawOrb(Offset(w * (0.80f + 0.05f * sin(t + 1.1f)), h * (0.66f + 0.04f * cos(t))), minSide * 0.72f, Color(0xFF8155FF).copy(alpha = 0.28f))
            drawOrb(Offset(w * (0.24f + 0.04f * sin(t + 1.7f)), h * (0.90f + 0.03f * cos(t))), minSide * 0.66f, Color(0xFF265DFF).copy(alpha = 0.26f))
        } else {
            drawOrb(Offset(w * (0.16f + 0.05f * sin(t)), h * (0.10f + 0.03f * cos(t))), minSide * 0.78f, Color(0xFF98A4FF).copy(alpha = 0.50f))
            drawOrb(Offset(w * (0.88f + 0.04f * cos(t * 0.8f)), h * (0.18f + 0.04f * sin(t))), minSide * 0.70f, Color(0xFF8BC6FF).copy(alpha = 0.50f))
            drawOrb(Offset(w * (0.82f + 0.05f * sin(t + 1.1f)), h * (0.66f + 0.04f * cos(t))), minSide * 0.72f, Color(0xFFC5A8FF).copy(alpha = 0.34f))
            drawOrb(Offset(w * (0.28f + 0.04f * sin(t + 1.7f)), h * (0.92f + 0.03f * cos(t))), minSide * 0.68f, Color(0xFFB5D3FF).copy(alpha = 0.42f))
        }

        // 底部轻纱：托住玻璃按钮，让底部颜色更柔和
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    base.copy(alpha = if (isDark) 0.55f else 0.42f),
                ),
                startY = h * 0.68f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.68f),
            size = Size(w, h * 0.32f),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOrb(
    center: Offset,
    radius: Float,
    color: Color,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, color.copy(alpha = color.alpha * 0.45f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}