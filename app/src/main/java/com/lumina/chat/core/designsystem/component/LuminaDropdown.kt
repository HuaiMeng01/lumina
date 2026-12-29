package com.lumina.chat.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor

/** 玻璃下拉菜单的选项：主文案 + 可选副说明（对应 Miuix GlassPopupItem）。 */
data class LuminaDropdownOption(
    val text: String,
    val summary: String? = null,
)

/**
 * 设置行下拉菜单状态：记录锚点位置与展开状态。
 * 由 [rememberLuminaDropdownState] 创建，配合 [LuminaDropdownPopup] 使用。
 */
@Stable
class LuminaDropdownState internal constructor(
    internal val anchor: GlassPopupAnchor,
) {
    var expanded by mutableStateOf(false)
    internal var anchorBounds by mutableStateOf(Rect.Zero)
}

@Composable
fun rememberLuminaDropdownState(): LuminaDropdownState {
    val anchor = rememberGlassPopupAnchor()
    return remember(anchor) { LuminaDropdownState(anchor) }
}

/**
 * 把设置行注册为 Miuix 玻璃下拉菜单的锚点，并记录窗口坐标范围。
 * 行内右侧选中值配合 [luminaDropdownAnchorValue] 让弹窗对齐值区域。
 */
fun Modifier.luminaDropdownAnchorRow(state: LuminaDropdownState): Modifier =
    this
        .glassPopupAnchorRow(state.anchor)
        .onGloballyPositioned { state.anchorBounds = it.boundsInWindow() }

@Composable
fun Modifier.luminaDropdownAnchorValue(state: LuminaDropdownState): Modifier =
    this.glassPopupAnchorValue(state.anchor)

/**
 * Miuix 玻璃下拉弹窗（GlassDropdownPopup + GlassPopupItem）。
 *
 * 必须放在页面根 Box 的最后，避免被列表 / 卡片裁剪；用 [show] 控制显隐，
 * 关闭后仍保留组合，让 Miuix 的收起动画自然完成。
 */
@Composable
fun LuminaDropdownPopup(
    state: LuminaDropdownState,
    backdrop: LayerBackdrop,
    options: List<LuminaDropdownOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    Box(modifier = modifier.fillMaxSize()) {
        GlassDropdownPopup(
            show = state.expanded,
            onDismissRequest = { state.expanded = false },
            anchorBounds = state.anchorBounds,
            backdrop = if (glassSpec.advanced) backdrop else null,
            anchor = state.anchor,
            visuals = GlassPopupDefaults.visuals(
                style = glassSpec.style,
                stroke = glassSpec.stroke,
                material = if (glassSpec.advanced) glassSpec.material else null,
            ),
        ) {
            options.forEachIndexed { index, option ->
                GlassPopupItem(
                    text = option.text,
                    summary = option.summary,
                    selected = index == selectedIndex,
                    onClick = {
                        if (index == selectedIndex) haptics.click() else haptics.toggle()
                        state.expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}