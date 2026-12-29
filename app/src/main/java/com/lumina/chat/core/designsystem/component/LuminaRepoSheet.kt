package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumina.chat.R
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 项目仓库选择弹层（应用详情 → 项目仓库）：
 * 底部玻璃弹层，居中标题，下方并排 GitHub / Gitee 两个圆形入口，底部「完成」关闭。
 * 与 GlassDialog 一样，组件需要常驻组合树，不能包在 if(show) 里，否则离场动画会被截断。
 */
@Composable
fun LuminaRepoSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    onOpenGithub: () -> Unit,
    onOpenGitee: () -> Unit,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (spec.advanced) backdrop else null,
        material = spec.material,
        stroke = spec.stroke,
        cornerRadius = LuminaTokens.Radius.sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = LuminaTokens.Spacing.sm, vertical = LuminaTokens.Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = tr("项目仓库"),
                style = MiuixTheme.textStyles.title2,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(LuminaTokens.Spacing.xl))
            Row(
                horizontalArrangement = Arrangement.spacedBy(48.dp),
                verticalAlignment = Alignment.Top,
            ) {
                RepoOption(
                    label = "GitHub",
                    iconRes = R.drawable.ic_github,
                    iconTint = colors.onSurface,
                    onClick = {
                        haptics.click()
                        onOpenGithub()
                    },
                )
                RepoOption(
                    label = "Gitee",
                    iconRes = R.drawable.ic_gitee,
                    iconTint = colors.error,
                    onClick = {
                        haptics.click()
                        onOpenGitee()
                    },
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.xl))
            Button(
                onClick = {
                    haptics.click()
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = LuminaTokens.Radius.sheet,
                colors = ButtonDefaults.buttonColors(
                    color = colors.secondaryContainer,
                    contentColor = colors.onSurface,
                ),
                insideMargin = PaddingValues(vertical = 14.dp),
            ) {
                Text(text = tr("完成"), style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun RepoOption(
    label: String,
    iconRes: Int,
    iconTint: Color,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(LuminaTokens.Radius.card))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = LuminaTokens.Spacing.xs, vertical = LuminaTokens.Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.sm))
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurface,
        )
    }
}
