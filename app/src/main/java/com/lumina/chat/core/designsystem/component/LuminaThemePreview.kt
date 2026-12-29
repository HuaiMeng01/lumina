package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.designsystem.theme.label
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.ThemeMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 主题模式预览卡（对齐 HyperOS「显示与亮度」页的浅色 / 深色双卡）。
 *
 * 选中态：主色描边 + 留白内边距 + 主色标签；未选中只保留卡片本身与普通文字色。
 * 纯展示组件，不参与真实玻璃采样（位于内容层）。
 */
@Composable
fun LuminaThemePreviewCard(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    val isDark = mode == ThemeMode.Dark
    val cardShape = RoundedCornerShape(24.dp)
    val ringShape = RoundedCornerShape(28.dp)
    val gradient = if (isDark) {
        Brush.linearGradient(listOf(Color(0xFF2457DB), Color(0xFF28A9E8)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF5C9DFF), Color(0xFF3FD0F7)))
    }
    val panelColor = if (isDark) Color(0xFF0B2F8A).copy(alpha = 0.52f) else Color.White.copy(alpha = 0.26f)
    val tileColor = if (isDark) Color(0xFF8FD3FF).copy(alpha = 0.42f) else Color.White.copy(alpha = 0.58f)
    val tileSoft = if (isDark) Color(0xFF8FD3FF).copy(alpha = 0.26f) else Color.White.copy(alpha = 0.36f)
    val barColor = if (isDark) Color(0xFFB9E2FF).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)

    Column(
        modifier = modifier.selectable(
            selected = selected,
            onClick = {
                haptics.click()
                onClick()
            },
            role = Role.RadioButton,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.96f)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, colors.primary, ringShape)
                    } else {
                        Modifier
                    },
                )
                .padding(if (selected) 5.dp else 7.dp)
                .clip(cardShape)
                .background(gradient),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 顶部迷你卡片
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(tileColor),
                    )
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(barColor),
                    )
                }

                // 中部半透明面板 + 四宫格
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(panelColor),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PreviewTile(tileColor, Modifier.weight(1f).fillMaxSize())
                            PreviewTile(tileSoft, Modifier.weight(1f).fillMaxSize())
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PreviewTile(tileSoft, Modifier.weight(1f).fillMaxSize())
                            PreviewTile(tileColor, Modifier.weight(1f).fillMaxSize())
                        }
                    }
                }

                // 底部迷你栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(panelColor)
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(barColor),
                    )
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(barColor),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = mode.label,
            style = MiuixTheme.textStyles.title4,
            color = if (selected) colors.primary else colors.onSurface,
        )
    }
}

@Composable
private fun RowScope.PreviewTile(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(color),
    )
}