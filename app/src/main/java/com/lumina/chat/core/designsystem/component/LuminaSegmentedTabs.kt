package com.lumina.chat.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 分段选择器（白色外框 + 浅灰选中胶囊）。
 *
 * 与首页底部「消息 / 设置」导航一致：所有分段等宽铺满，点击或左右拖动时滑动的是
 * 灰色选中胶囊本身，文字不滚动、不换行。
 */
@Composable
fun LuminaSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = tabs.size
    if (count == 0) return
    val safeSelected = selectedIndex.coerceIn(0, count - 1)
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    val currentSelected by rememberUpdatedState(safeSelected)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    var contentWidthPx by remember { mutableStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragIndicatorX by remember { mutableFloatStateOf(0f) }
    val segmentWidthPx = if (contentWidthPx > 0) contentWidthPx.toFloat() / count else 0f

    fun selectByDrag(index: Int) {
        if (index != currentSelected) {
            haptics.swipeTick()
            currentOnTabSelected(index)
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = LuminaTokens.Radius.segment,
        insideMargin = PaddingValues(LuminaTokens.Size.SegmentedInset),
        colors = CardDefaults.defaultColors(color = colors.surfaceVariant),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(LuminaTokens.Size.SegmentedHeight - LuminaTokens.Size.SegmentedInset * 2)
                .onSizeChanged { contentWidthPx = it.width },
        ) {
            val segmentWidth = maxWidth / count
            val targetOffsetPx = if (dragging) {
                dragIndicatorX
            } else if (contentWidthPx > 0) {
                segmentWidthPx * safeSelected
            } else {
                0f
            }
            val indicatorOffset by animateFloatAsState(
                targetValue = targetOffsetPx,
                animationSpec = tween(
                    durationMillis = if (dragging) 0 else LuminaTokens.Motion.Medium,
                    easing = FastOutSlowInEasing,
                ),
                label = "segmentedIndicator",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count, contentWidthPx) {
                        if (contentWidthPx <= 0) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragging = true
                                val index = ((offset.x / contentWidthPx) * count)
                                    .toInt()
                                    .coerceIn(0, count - 1)
                                dragIndicatorX = (offset.x - segmentWidthPx / 2f)
                                    .coerceIn(0f, contentWidthPx - segmentWidthPx)
                                selectByDrag(index)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val index = ((change.position.x / contentWidthPx) * count)
                                    .toInt()
                                    .coerceIn(0, count - 1)
                                dragIndicatorX = (change.position.x - segmentWidthPx / 2f)
                                    .coerceIn(0f, contentWidthPx - segmentWidthPx)
                                selectByDrag(index)
                            },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        )
                    },
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorOffset.roundToInt(), 0) }
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                        .background(colors.surface),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { index, label ->
                        val selected = index == safeSelected
                        val interactionSource = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) {
                                    if (!selected) {
                                        haptics.click()
                                        currentOnTabSelected(index)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MiuixTheme.textStyles.body1,
                                color = if (selected) colors.onSurface else colors.onSurfaceVariantSummary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
