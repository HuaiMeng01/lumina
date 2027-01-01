package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop as softLayerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop as rememberSoftGlassBackdrop
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.designsystem.wallpaper.AmbientWallpaper
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

/**
 * 可滚动大标题页面骨架（设置首页等「大标题 + 搜索栏 + 卡片」一起滚动的页面）。
 *
 * 与 [GlassPage] 的 `expandable=true` 不同，这里不使用 `ExitUntilCollapsedScrollBehavior`
 * 先折叠顶栏：大标题与搜索栏放在滚动内容里，和列表卡片同步移动；只有在内容滚动后，
 * 顶部才淡入紧凑标题与 Miuix 原生 [GlassTopAppBar] 的玻璃带。
 *
 * 分层：
 * 1. 采样层：`AmbientWallpaper` + 页面 `content`，整层录制进 `backdrop`；
 * 2. Miuix 原生 `GlassTopAppBar`（`expandable=false`，保留 `progressiveBlur`）：滚动后由
 *    `isContentScrolled` 驱动渐进模糊带，`titleAlpha` 控制居中紧凑标题淡入；
 * 3. `overlay`：可选的悬浮玻璃控件（例如设置搜索框），绘制在顶栏之上，不参与录制，
 *    吸顶时不会被顶栏模糊带裁切。
 *
 * @param title 紧凑顶栏标题
 * @param titleAlpha 紧凑顶栏标题透明度（顶部为 0，滚动后淡入）
 * @param backdrop Miuix 页面采样背板
 * @param isContentScrolled 内容是否已滚动到顶栏下方（控制顶栏模糊带显隐）
 * @param softRecordKey 页面内容指纹（主题、列表数据变化时更新 SoftGlass 采样）
 * @param softMustRecord 列表滚动等无指纹变化时强制重录 SoftGlass 采样
 * @param content 页面内容；传入的 [PaddingValues] 顶部为状态栏，底部已预留悬浮导航高度
 * @param overlay 采样层之上的悬浮层（玻璃搜索框等），接收 SoftGlass 采样背板
 */
@Composable
fun LuminaScrollHeaderPage(
    title: String,
    titleAlpha: () -> Float,
    backdrop: LayerBackdrop,
    isContentScrolled: Boolean,
    modifier: Modifier = Modifier,
    reserveBottomNav: Boolean = true,
    softRecordKey: Any? = null,
    softMustRecord: (() -> Boolean)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    overlay: @Composable (GlassBackdrop) -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val insets = rememberInsets()
    val navReserve = if (reserveBottomNav) {
        LuminaTokens.Size.NavBarHeight + LuminaTokens.Size.NavBarBottomGap
    } else {
        0.dp
    }
    val contentPadding = PaddingValues(
        top = insets.statusTop,
        bottom = insets.navBottom + navReserve + LuminaTokens.Size.NavClearance,
    )
    val glassSpec = LocalLuminaGlassSpec.current
    val softBackdrop = rememberSoftGlassBackdrop()

    Box(modifier.fillMaxSize()) {
        // ① 采样层：壁纸 + 页面内容，供悬浮玻璃与顶栏采样
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .softLayerBackdrop(
                    backdrop = softBackdrop,
                    recordKey = softRecordKey,
                    mustRecord = softMustRecord,
                ),
        ) {
            AmbientWallpaper(Modifier.matchParentSize())
            content(contentPadding)
        }

        // ② Miuix 原生玻璃顶栏：滚动后淡入紧凑标题与渐进模糊带
        GlassTopAppBar(
            title = title,
            // 紧凑顶栏不承载大标题：大标题由页面内容随列表滚动绘制，
            // 传空字符串避免展开态标题参与顶栏高度测量。
            largeTitle = "",
            subtitle = "",
            isContentScrolled = isContentScrolled,
            backdrop = if (glassSpec.advanced) backdrop else null,
            expandable = false,
            progressiveBlur = glassSpec.advanced,
            titleAlpha = { titleAlpha().coerceIn(0f, 1f) },
            style = glassSpec.style,
            material = glassSpec.material,
            stroke = glassSpec.stroke,
            navigationIcon = navigationIcon,
            actions = actions,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        )

        // ③ 悬浮玻璃控件（如搜索框）：位于顶栏之上，吸顶时不会被渐进模糊带遮挡
        overlay(softBackdrop)
    }
}