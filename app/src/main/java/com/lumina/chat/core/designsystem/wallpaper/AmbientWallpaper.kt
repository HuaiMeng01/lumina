package com.lumina.chat.core.designsystem.wallpaper

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 环境壁纸（Ambient Wallpaper）。
 *
 * 玻璃必须有「可被折射的东西」才成立：纯色背景上的玻璃看起来只是白卡片。
 * 这层柔光壁纸就是所有玻璃表面的采样内容来源，也是应用的视觉底色。
 *
 * 规则：
 * - 必须不透明（玻璃采样要求不透明背景）；
 * - 绘制在采样层内、所有玻璃表面之下；
 * - 只随主题色变化，不随页面切换，保证切换页面时玻璃下的内容连续。
 */
@Composable
fun AmbientWallpaper(modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    // 底色取 surface：浅色为 HyperOS 的 #F7F7F7 浅灰，深色为 #000000
    val base = colors.surface
    val advancedMaterial = LocalLuminaGlassSpec.current.advanced

    val transition = rememberInfiniteTransition(label = "ambient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = LuminaTokens.Motion.Ambient,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minSide = minOf(w, h)
        val t = phase * 2f * PI.toFloat()
        // 克制一点：浅色只留一层很淡的蓝雾，深色透出一点蓝光，保证页面整体仍是中性灰白 / 黑
        val orbAlpha = if (isDark) 0.26f else 0.18f

        // 底色
        drawRect(color = base)

        // 高级材质关闭：全局不做模糊 / 折射，壁纸同步退化为纯色底，避免出现「只有壁纸有质感」的割裂
        if (!advancedMaterial) return@Canvas

        // 柔光球 1：品牌蓝，左上
        drawOrb(
            center = Offset(
                x = w * (0.18f + 0.05f * sin(t)),
                y = h * (0.14f + 0.03f * cos(t)),
            ),
            radius = minSide * 0.70f,
            color = colors.primary.copy(alpha = orbAlpha),
        )

        // 柔光球 2：蓝灰，右下
        drawOrb(
            center = Offset(
                x = w * (0.88f + 0.04f * cos(t * 0.8f)),
                y = h * (0.60f + 0.04f * sin(t)),
            ),
            radius = minSide * 0.64f,
            color = colors.onBackgroundVariant.copy(alpha = orbAlpha * 0.55f),
        )

        // 柔光球 3：淡蓝，底部
        drawOrb(
            center = Offset(
                x = w * (0.45f + 0.06f * sin(t + 1.3f)),
                y = h * (0.88f + 0.03f * cos(t + 0.7f)),
            ),
            radius = minSide * 0.58f,
            color = colors.primary.copy(alpha = orbAlpha * 0.45f),
        )

        // 底部轻纱：给底部浮动导航一点纵深
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    base.copy(alpha = if (isDark) 0.55f else 0.45f),
                ),
                startY = h * 0.62f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.62f),
            size = Size(w, h * 0.38f),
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