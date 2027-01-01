package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop as softLayerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop as rememberSoftGlassBackdrop
import com.lumina.chat.core.designsystem.wallpaper.AmbientWallpaper
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 搜索页玻璃壳：专给设置搜索等「激活态全屏搜索页」使用。
 *
 * 结构：
 * - 底层采样层：AmbientWallpaper + [content]（搜索页列表），分别录进 Miuix 背板 [backdrop]
 *   与 SoftGlass 背板（供搜索框折射），该层按 [alpha] 淡入，用于从普通页过渡到搜索页。
 * - 上层 [overlay]：固定浮在采样层之上的玻璃搜索框 / 玻璃按钮；
 *   搜索框通过 SoftGlass 背板实时折射壁纸与从下方滚过的搜索结果，关闭按钮继续走 Miuix 玻璃。
 *
 * feature 层只负责传入内容与悬浮玻璃控件，背板的创建与录制都封装在这里。
 *
 * @param softRecordKey 搜索内容指纹（查询词、历史、主题等变化时更新）
 * @param softMustRecord 滚动等无指纹变化时的重录谓词
 */
@Composable
fun LuminaGlassSearchLayer(
    alpha: Float = 1f,
    softRecordKey: Any? = null,
    softMustRecord: (() -> Boolean)? = null,
    content: @Composable () -> Unit,
    overlay: @Composable (LayerBackdrop, GlassBackdrop) -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val softBackdrop = rememberSoftGlassBackdrop()
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
                .layerBackdrop(backdrop)
                .softLayerBackdrop(
                    backdrop = softBackdrop,
                    recordKey = softRecordKey,
                    mustRecord = softMustRecord,
                ),
        ) {
            AmbientWallpaper(Modifier.matchParentSize())
            content()
        }
        overlay(backdrop, softBackdrop)
    }
}
