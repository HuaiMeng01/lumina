package com.lumina.chat.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 带动态极光背景的详情页骨架（应用详情等品牌展示页）。
 *
 * 为什么单独做一层：页面需要「顶部彩色流动背景 + 滚动后收起成居中标题的简洁顶栏」，
 * 与 GlassPage 的大标题列表骨架不同；但采样层录制、玻璃返回键仍必须放在 designsystem 内，
 * feature 只负责内容与滚动进度。
 *
 * @param topBarProgress 0 = 顶部展开态（仅有裸返回键），1 = 滚动收起态（标题淡入）
 * @param topBarScrim 顶栏底色不透明度，可晚于标题出现，避免刚上滑就盖住极光背景
 * @param heroAlpha 极光背景透明度，随滚动由 1 衰减到 0，滚到底部时恢复纯色页面底
 */
@Composable
fun LuminaHeroDetailPage(
    title: String,
    backdrop: LayerBackdrop,
    topBarProgress: Float,
    topBarScrim: Float,
    heroAlpha: Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    // 页面底色取 surface（浅色 #F7F7F7 / 深色 #000），与白色内容卡片拉开层级
    val base = colors.surface
    Box(modifier.fillMaxSize()) {
        // ① 采样层：纯色底 + 动态极光 + 页面内容，全部记录进 backdrop 供玻璃返回键采样
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(base),
            )
            HeroAurora(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = heroAlpha },
            )
            content()
        }

        // ② 玻璃层：自定义顶栏（收起后居中标题 + 底色；返回键始终为玻璃圆钮）
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(base.copy(alpha = topBarScrim.coerceIn(0f, 1f))),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(LuminaTokens.Size.TopBarCollapsed),
            ) {
                LuminaGlassIconButton(
                    onClick = onBack,
                    icon = MiuixIcons.Back,
                    contentDescription = "返回",
                    backdrop = backdrop,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = LuminaTokens.Spacing.page),
                )
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.title2,
                    color = colors.onSurface,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = topBarProgress },
                )
            }
        }
    }
}

/** 渐变品牌字（HyperOS 设备页那种紫粉渐变字），配色在 designsystem 内固定，feature 不写色值 */
@Composable
fun LuminaHeroWordmark(
    text: String,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val gradient = if (isDark) {
        listOf(Color(0xFFD9B8FF), Color(0xFFFFB3D1), Color(0xFFB8C8FF))
    } else {
        listOf(Color(0xFF8A4FC7), Color(0xFFC2478E), Color(0xFF6C42B8))
    }
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            brush = Brush.linearGradient(colors = gradient),
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1).sp,
            textAlign = TextAlign.Center,
        ),
    )
}

/**
 * 动态极光背景：多层柔和径向色团沿椭圆轨迹缓慢漂移，
 * 底部渐隐到页面底色，让卡片自然浮在背景之上。深浅色各用一套低饱和色板。
 */
@Composable
private fun HeroAurora(modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val base = colors.surface
    val isDark = base.luminance() < 0.5f
    val baseTop = if (isDark) Color(0xFF241E38) else Color(0xFFF2ECFB)
    val blobs = if (isDark) {
        listOf(
            Color(0xFF6B42B8),
            Color(0xFFB04680),
            Color(0xFF3F62B8),
            Color(0xFF7E4AA8),
        )
    } else {
        listOf(
            Color(0xFFC5B0F4),
            Color(0xFFF5C3D9),
            Color(0xFFBCD2F9),
            Color(0xFFE6D0FA),
        )
    }
    val transition = rememberInfiniteTransition(label = "hero-aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LuminaTokens.Motion.Ambient, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero-aurora-phase",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(baseTop, base),
                startY = 0f,
                endY = h * 0.82f,
            ),
        )
        val t = phase * 2f * PI.toFloat()
        fun blob(color: Color, cx: Float, cy: Float, radiusFraction: Float, alpha: Float) {
            val center = Offset(cx * w, cy * h)
            val radius = radiusFraction * w
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        blob(blobs[0], 0.18f + 0.07f * sin(t), 0.16f + 0.05f * cos(t), 0.78f, 0.88f)
        blob(blobs[1], 0.38f + 0.10f * cos(t * 0.8f), 0.42f + 0.08f * sin(t), 0.80f, 0.84f)
        blob(blobs[2], 0.84f + 0.07f * cos(t * 0.8f), 0.22f + 0.06f * sin(t), 0.76f, 0.78f)
        blob(blobs[3], 0.70f + 0.10f * sin(t + 0.5f), 0.52f + 0.08f * cos(t * 0.7f), 0.92f, 0.62f)
        // 底部向页面底色渐隐
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(base.copy(alpha = 0f), base),
                startY = h * 0.46f,
                endY = h,
            ),
        )
    }
}