package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.lumina.chat.core.designsystem.wallpaper.AmbientWallpaper
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 搜索页玻璃壳：专给设置搜索等「激活态全屏搜索页」使用。
 *
 * 结构：
 * - 底层采样层：AmbientWallpaper + [content]（搜索页列表），整层录进独立背板 [backdrop]；
 *   该层按 [alpha] 淡入，用于从普通页过渡到搜索页。
 * - 上层 [overlay]：固定浮在采样层之上的玻璃搜索框 / 玻璃按钮；
 *   通过传入的背板实时模糊折射壁纸与从下方滚过的搜索结果，避免激活后玻璃退化成纯色块。
 *
 * feature 层只负责传入内容与悬浮玻璃控件，背板的创建与录制都封装在这里。
 */
@Composable
fun LuminaGlassSearchLayer(
    alpha: Float = 1f,
    content: @Composable () -> Unit,
    overlay: @Composable (LayerBackdrop) -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
                .layerBackdrop(backdrop),
        ) {
            AmbientWallpaper(Modifier.matchParentSize())
            content()
        }
        overlay(backdrop)
    }
}