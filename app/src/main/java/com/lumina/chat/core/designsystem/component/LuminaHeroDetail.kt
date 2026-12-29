package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 带动态极光背景的详情页骨架（应用详情等品牌展示页）。
 *
 * 为什么单独做一层：页面需要「顶部全屏流动极光，随滚动过渡到页面底色 + Miuix 玻璃顶栏」，
 * 与 GlassPage 的大标题列表骨架不同；背板录制与玻璃顶栏仍必须放在 designsystem 内，
 * feature 只负责内容与滚动进度。
 *
 * 顶栏完全使用 Miuix 原生 [GlassTopAppBar]：圆形玻璃返回键、居中标题、滚动后的渐进模糊带
 * 都由 Miuix 负责，材质样式（柔光玻璃 / 轻柔透砂）与描边按全局玻璃配置透传。
 *
 * @param title 居中顶栏标题
 * @param titleAlpha 顶栏标题透明度（0 = 顶部仅显示圆形玻璃返回键，滚动后淡入）
 * @param auroraAlpha 极光背景透明度（1 = 顶部粉紫/蓝紫极光，0 = 底部纯页面底色）
 * @param backdrop 页面内容录制的采样背板，供玻璃顶栏与底部弹层采样
 */
@Composable
fun LuminaHeroDetailPage(
    title: String,
    titleAlpha: Float,
    auroraAlpha: Float,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val glassSpec = LocalLuminaGlassSpec.current
    val base = colors.surface
    Box(modifier.fillMaxSize()) {
        // ① 采样层：纯色兜底 + 极光（可随滚动淡出为页面底色）+ 页面内容，整层录制进背板供玻璃采样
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
                    .graphicsLayer { alpha = auroraAlpha.coerceIn(0f, 1f) },
            )
            content()
        }

        // ② Miuix 原生玻璃顶栏：圆形玻璃返回键 + 居中标题 + 滚动后渐进模糊带
        GlassTopAppBar(
            title = title,
            largeTitle = title,
            subtitle = "",
            isContentScrolled = true,
            backdrop = if (glassSpec.advanced) backdrop else null,
            expandable = false,
            progressiveBlur = glassSpec.advanced,
            titleAlpha = { titleAlpha.coerceIn(0f, 1f) },
            style = glassSpec.style,
            material = glassSpec.material,
            stroke = glassSpec.stroke,
            navigationIcon = {
                LuminaGlassIconButton(
                    onClick = onBack,
                    icon = MiuixIcons.Back,
                    contentDescription = tr("返回"),
                )
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        )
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
 * 动态极光背景：
 * - 两层无限动画：色板在「粉紫暖色」与「蓝紫冷色」间较快往返（[LuminaTokens.Motion.AuroraColor] 半周期），
 *   同时色团沿椭圆轨迹漂移（[LuminaTokens.Motion.AuroraDrift] 半周期）；
 * - 深浅色各用一套低饱和色板；是否随滚动淡出由外层 [auroraAlpha] 控制。
 */
@Composable
private fun HeroAurora(modifier: Modifier = Modifier) {
    val base = MiuixTheme.colorScheme.surface
    val isDark = base.luminance() < 0.5f
    val warmTop = if (isDark) {
        listOf(Color(0xFF301B35), Color(0xFF24183A), Color(0xFF2A1F45))
    } else {
        listOf(Color(0xFFF8DDF0), Color(0xFFF0E4FF), Color(0xFFF6D9EE))
    }
    val coolTop = if (isDark) {
        listOf(Color(0xFF1A2442), Color(0xFF191C38), Color(0xFF1C2B4A))
    } else {
        listOf(Color(0xFFDDE7FF), Color(0xFFE4E4FF), Color(0xFFD6E9FF))
    }
    val warmBlobs = if (isDark) {
        listOf(
            Color(0xFF7A3C8E),
            Color(0xFFB34680),
            Color(0xFF5C3AA6),
            Color(0xFF8B3F86),
            Color(0xFF6A3CA8),
        )
    } else {
        listOf(
            Color(0xFFF7B0D6),
            Color(0xFFC9B0FA),
            Color(0xFFFFC7E5),
            Color(0xFFD8BCFF),
            Color(0xFFF3C5EA),
        )
    }
    val coolBlobs = if (isDark) {
        listOf(
            Color(0xFF355EBA),
            Color(0xFF4A4AC2),
            Color(0xFF2F73B8),
            Color(0xFF5A4BC2),
            Color(0xFF3B58C4),
        )
    } else {
        listOf(
            Color(0xFFAFCBFF),
            Color(0xFFB9B0FF),
            Color(0xFFB7DBFF),
            Color(0xFFC4B8FF),
            Color(0xFFD6C8FF),
        )
    }

    val transition = rememberInfiniteTransition(label = "hero-aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LuminaTokens.Motion.AuroraDrift, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero-aurora-phase",
    )
    val colorShift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = LuminaTokens.Motion.AuroraColor,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hero-aurora-color",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topColors = List(warmTop.size) { index -> lerp(warmTop[index], coolTop[index], colorShift) }
        val blobs = List(warmBlobs.size) { index -> lerp(warmBlobs[index], coolBlobs[index], colorShift) }
        drawRect(
            brush = Brush.verticalGradient(
                colors = topColors,
                startY = 0f,
                endY = h,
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
        blob(blobs[0], 0.26f + 0.16f * sin(t), 0.14f + 0.09f * cos(t), 0.86f, 0.92f)
        blob(blobs[1], 0.40f + 0.18f * cos(t * 0.8f), 0.38f + 0.13f * sin(t), 0.90f, 0.82f)
        blob(blobs[2], 0.82f + 0.14f * cos(t * 0.8f), 0.22f + 0.11f * sin(t), 0.84f, 0.84f)
        blob(blobs[3], 0.74f + 0.16f * sin(t + 0.5f), 0.56f + 0.13f * cos(t * 0.7f), 0.98f, 0.66f)
        blob(blobs[4], 0.22f + 0.14f * cos(t * 0.7f), 0.74f + 0.11f * sin(t + 0.8f), 1.00f, 0.72f)
    }
}