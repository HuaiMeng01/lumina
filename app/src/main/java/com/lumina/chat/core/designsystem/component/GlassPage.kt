package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.theme.MaterialStyle
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.designsystem.wallpaper.AmbientWallpaper
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 玻璃页面骨架。
 *
 * 布局分层（自上而下）：
 * 1. 采样层：`AmbientWallpaper` + 页面 `content` —— 不透明、绝不包含任何玻璃表面；
 * 2. 玻璃层：`GlassTopAppBar`（顶栏）、可选的 FAB、可选的 `bottomBar`（如聊天输入条）。
 *    它们作为采样层的兄弟节点浮在其上，玻璃才能正确采样到下面的内容并产生模糊 / 折射。
 *
 * 页面内容通过 [content] 拿到 [PaddingValues]：
 * - top：状态栏 + 顶栏（+ 展开态大标题额外高度），列表首项从这里开始，滚动时会滑到顶栏下方被玻璃折射；
 * - bottom：导航栏安全区 + 底部悬浮导航 + 留白，保证最后一项不被悬浮导航挡住。
 */
@Composable
fun GlassPage(
    title: String,
    subtitle: String,
    backdrop: LayerBackdrop,
    scrollBehavior: ScrollBehavior,
    isContentScrolled: Boolean,
    modifier: Modifier = Modifier,
    expandable: Boolean = true,
    /** 是否在内容底部为悬浮底部导航（消息 / 设置）预留高度；二级页隐藏底部导航时传 false */
    reserveBottomNav: Boolean = true,
    /** 顶栏下方的底色遮罩不透明度（0 表示不加）。用于长内容滚到顶栏下方时保证标题可读 */
    topBarScrim: Float = 0f,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    /** 顶栏下方固定内容（如设置页悬浮搜索框）：独立于顶栏玻璃之外，跟随顶栏展开/收起，始终贴在顶栏底部 */
    topContent: (@Composable () -> Unit)? = null,
    /** [topContent] 的高度，用于为滚动内容预留顶部空间，避免首项被遮挡 */
    topContentHeight: Dp = 0.dp,
    floatingActionButton: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    /** 页面最上层浮层（如下拉菜单弹层），位于玻璃层之上，不被内容列表裁剪 */
    overlay: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val insets = rememberInsets()
    val topExtra = if (expandable) LuminaTokens.Size.TopBarLargeExtra else 0.dp
    val navReserve = if (reserveBottomNav) {
        LuminaTokens.Size.NavBarHeight + LuminaTokens.Size.NavBarBottomGap
    } else {
        0.dp
    }
    val contentPadding = PaddingValues(
        top = insets.statusTop + LuminaTokens.Size.TopBarCollapsed + topExtra + topContentHeight,
        bottom = insets.navBottom + navReserve + LuminaTokens.Size.NavClearance,
    )
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val fallbackTopBarHeightPx = with(LocalDensity.current) {
        (insets.statusTop + LuminaTokens.Size.TopBarCollapsed + topExtra).roundToPx()
    }

    Box(modifier.fillMaxSize()) {
        // ① 采样层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            AmbientWallpaper(Modifier.matchParentSize())
            content(contentPadding)
        }

        // ①.5 顶栏可读性遮罩：在采样层之上、顶栏玻璃之下
        if (topBarScrim > 0.001f) {
            val scrimColor = MiuixTheme.colorScheme.surfaceContainer
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(insets.statusTop + LuminaTokens.Size.TopBarCollapsed + 30.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to scrimColor.copy(alpha = topBarScrim.coerceIn(0f, 1f)),
                                0.74f to scrimColor.copy(alpha = topBarScrim.coerceIn(0f, 1f)),
                                1f to scrimColor.copy(alpha = 0f),
                            ),
                        ),
                    ),
            )
        }

        // ② 玻璃层：顶栏（高级材质关闭时传 null backdrop，退化为纯色）
        val glassSpec = LocalLuminaGlassSpec.current
        GlassTopAppBar(
            title = title,
            largeTitle = title,
            subtitle = subtitle,
            isContentScrolled = isContentScrolled,
            backdrop = if (glassSpec.advanced) backdrop else null,
            scrollBehavior = scrollBehavior,
            expandable = expandable,
            progressiveBlur = glassSpec.advanced,
            style = glassSpec.style,
            material = glassSpec.material,
            stroke = glassSpec.stroke,
            navigationIcon = {
                if (onBack != null) {
                    LuminaGlassIconButton(
                        onClick = onBack,
                        icon = MiuixIcons.Back,
                        contentDescription = tr("返回"),
                    )
                }
            },
            actions = actions,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { topBarHeightPx = it.height },
        )

        // ②.5 玻璃层：顶栏下方独立固定内容（避免嵌套在顶栏玻璃里形成双层玻璃），随顶栏高度变化贴附在底部
        if (topContent != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset {
                        val y = if (topBarHeightPx > 0) topBarHeightPx else fallbackTopBarHeightPx
                        IntOffset(0, y)
                    },
            ) {
                topContent()
            }
        }

        // ③ 玻璃层：悬浮主操作
        if (floatingActionButton != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = LuminaTokens.Spacing.lg,
                        bottom = insets.navBottom + LuminaTokens.Size.NavBarHeight +
                            LuminaTokens.Size.NavBarBottomGap + LuminaTokens.Spacing.md,
                    ),
            ) {
                floatingActionButton()
            }
        }

        // ④ 玻璃层：底部自定义条（聊天输入栏等）
        if (bottomBar != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                bottomBar()
            }
        }

        // ⑤ 页面浮层：下拉菜单等（位于所有玻璃层之上）
        overlay?.invoke()
    }
}

/** 读取系统栏高度，供不涉及玻璃的普通布局使用 */
@Composable
internal fun rememberInsets(): Insets {
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return Insets(status, nav)
}

internal data class Insets(val statusTop: Dp, val navBottom: Dp)

/** 玻璃顶栏里的圆角图标按钮（在顶栏的 actions / navigationIcon 插槽中使用，自动继承顶栏采样） */
@Composable
fun LuminaGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    size: Dp = 44.dp,
    enabled: Boolean = true,
    iconTint: Color? = null,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    GlassIconButton(
        onClick = {
            if (enabled) {
                haptics.click()
                onClick()
            }
        },
        modifier = modifier,
        backdrop = if (spec.advanced) backdrop else null,
        style = spec.style,
        material = spec.material,
        size = size,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint ?: MiuixTheme.colorScheme.onSurface,
            modifier = iconModifier
                .size(22.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.38f },
        )
    }
}

/** 玻璃悬浮主按钮（主色玻璃，按下回弹）：按当前材质风格调整主色层透明度，高级材质关闭时退回主色实心圆 */
@Composable
fun LuminaGlassFab(
    onClick: () -> Unit,
    backdrop: LayerBackdrop,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val primary = MiuixTheme.colorScheme.primary
    val fabMaterial = remember(spec.material, spec.materialStyle, primary) {
        // 柔光玻璃保留更多通透感；轻柔透砂本身模糊更重，主色层略加深以维持图标对比度。
        val tintAlpha = when (spec.materialStyle) {
            MaterialStyle.SoftGlass -> 0.55f
            MaterialStyle.SoftFrost -> 0.72f
        }
        spec.material.copy(
            third = GlassColorLayer(
                primary.copy(alpha = tintAlpha),
                GlassColorBlendMode.SrcOver,
            ),
        )
    }
    GlassFloatingActionButton(
        onClick = {
            haptics.click()
            onClick()
        },
        backdrop = if (spec.advanced) backdrop else null,
        style = spec.style,
        material = fabMaterial,
        fill = primary,
        stroke = spec.stroke,
        modifier = modifier,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MiuixTheme.colorScheme.onPrimary,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * 通用玻璃容器（输入栏、自定义悬浮面板等）。
 * 用 PuredThinGlass 材质 + 主题描边 + Regular 投影，是最常用的「薄玻璃」。
 */
@Composable
fun LuminaGlassContainer(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LuminaTokens.Radius.input,
    content: @Composable BoxScope.() -> Unit,
) {
    val spec = LocalLuminaGlassSpec.current
    val shape = GlassShape(cornerRadius = cornerRadius)
    val fallback = Modifier
        .clip(RoundedCornerShape(cornerRadius))
        .background(MiuixTheme.colorScheme.surfaceContainer)
    val surfaceModifier = if (spec.advanced) {
        modifier.glassPanel(
            backdrop = backdrop,
            shape = shape,
            style = spec.style,
            material = spec.material,
            stroke = spec.stroke,
            shadow = GlassShadows.Regular,
            fallback = fallback,
        )
    } else {
        modifier.then(fallback)
    }
    Box(
        modifier = surfaceModifier,
        content = content,
    )
}

/** 底部导航项描述（消息 / 设置） */
data class LuminaNavItem(
    val label: String,
    val icon: ImageVector,
)

/** 底部玻璃胶囊导航栏 */
@Composable
fun LuminaBottomBar(
    backdrop: LayerBackdrop,
    items: List<LuminaNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    var barWidth by remember { mutableIntStateOf(0) }
    var dragIndex by remember { mutableIntStateOf(-1) }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    fun indexAt(x: Float): Int =
        if (barWidth <= 0 || items.isEmpty()) {
            0
        } else {
            ((x / barWidth) * items.size).toInt().coerceIn(0, items.lastIndex)
        }

    GlassNavigationBar(
        items = items.map { item ->
            GlassNavigationItem(
                icon = item.icon,
                label = item.label,
                contentDescription = item.label,
            )
        },
        selectedIndex = selectedIndex,
        onSelect = { index ->
            if (index != selectedIndex) haptics.click()
            onSelect(index)
        },
        backdrop = if (spec.advanced) backdrop else null,
        style = spec.style,
        material = if (spec.advanced) spec.material else null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LuminaTokens.Size.NavBarHorizontal)
            .onSizeChanged { barWidth = it.width }
            .pointerInput(items.size, barWidth) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val index = indexAt(offset.x)
                        dragIndex = index
                        if (index != currentSelected) {
                            haptics.swipeTick()
                            currentOnSelect(index)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val index = indexAt(change.position.x)
                        if (index != dragIndex) {
                            dragIndex = index
                            if (index != currentSelected) {
                                haptics.swipeTick()
                                currentOnSelect(index)
                            }
                        }
                    },
                    onDragEnd = { dragIndex = -1 },
                    onDragCancel = { dragIndex = -1 },
                )
            },
    )
}

/**
 * 玻璃确认对话框。
 *
 * 注意：关闭时必须保留组合直到离场动画结束，所以调用方不要用 `if (show)` 包裹本组件。
 */
@Composable
fun LuminaConfirmDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    summary: String,
    confirmText: String = tr("确定"),
    dismissText: String = tr("取消"),
    destructive: Boolean = false,
    onConfirm: () -> Unit,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (spec.advanced) backdrop else null,
        title = title,
        summary = summary,
        material = spec.material,
        stroke = spec.stroke,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md)) {
            GlassDialogButton(
                onClick = {
                    haptics.click()
                    onDismissRequest()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(text = dismissText, style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    haptics.click()
                    onConfirm()
                },
                modifier = Modifier.weight(1f),
                role = if (destructive) {
                    GlassDialogButtonRole.Destructive
                } else {
                    GlassDialogButtonRole.Primary
                },
            ) {
                Text(text = confirmText, style = MiuixTheme.textStyles.button)
            }
        }
    }
}

/** 单按钮信息弹窗（应用详情等只读说明），样式与 [LuminaConfirmDialog] 一致 */
@Composable
fun LuminaInfoDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    summary: String,
    confirmText: String = tr("知道了"),
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (spec.advanced) backdrop else null,
        title = title,
        summary = summary,
        material = spec.material,
        stroke = spec.stroke,
    ) {
        GlassDialogButton(
            onClick = {
                haptics.click()
                onDismissRequest()
            },
            modifier = Modifier.fillMaxWidth(),
            role = GlassDialogButtonRole.Primary,
        ) {
            Text(text = confirmText, style = MiuixTheme.textStyles.button)
        }
    }
}