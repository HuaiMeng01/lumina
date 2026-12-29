package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 玻璃弹窗：应用更新（展示版本、更新说明与下载进度）。
 */
@Composable
fun LuminaUpdateDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    summary: String,
    primaryText: String,
    onPrimary: () -> Unit,
    notes: String? = null,
    progress: Float? = null,
    primaryEnabled: Boolean = true,
    secondaryText: String? = tr("稍后"),
    onSecondary: (() -> Unit)? = null,
) {
    val spec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (spec.advanced) backdrop else null,
        title = title,
        material = spec.material,
        stroke = spec.stroke,
    ) {
        Column {
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body1,
                color = colors.onSurface,
            )
            if (!notes.isNullOrBlank()) {
                Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = notes.trim(),
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
            if (progress != null) {
                Spacer(Modifier.height(LuminaTokens.Spacing.md))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md)) {
                if (secondaryText != null) {
                    GlassDialogButton(
                        onClick = {
                            haptics.click()
                            (onSecondary ?: onDismissRequest).invoke()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = secondaryText, style = MiuixTheme.textStyles.button)
                    }
                }
                GlassDialogButton(
                    onClick = {
                        if (primaryEnabled) {
                            haptics.click()
                            onPrimary()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = primaryEnabled,
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = primaryText, style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}