package com.lumina.chat.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaLegalArticle
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.core.legal.LegalDocument
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 开源协议（应用详情 → 开源协议）：展示 Lumina 自身采用的 Apache License 2.0
 * 摘要、使用权利与分发义务，并提供许可全文入口。
 */
@Composable
fun OpenSourceAgreementScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val uriHandler = LocalUriHandler.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme

    GlassPage(
        title = tr("开源协议"),
        subtitle = tr("Lumina 开源协议"),
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = true,
        reserveBottomNav = false,
        onBack = onBack,
    ) { padding ->
        LuminaLegalArticle(
            article = LegalDocument.ApacheLicense.article,
            listState = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = LuminaTokens.Spacing.page,
                end = LuminaTokens.Spacing.page,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
            footer = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 0.dp),
                    ) {
                        LuminaListRow(
                            title = tr("查看 Apache License 2.0 许可全文"),
                            subtitle = "apache.org/licenses/LICENSE-2.0",
                            showChevron = true,
                            onClick = {
                                haptics.click()
                                runCatching { uriHandler.openUri(APACHE_LICENSE_URL) }
                            },
                        )
                    }
                    Text(
                        text = tr("Lumina 项目仓库：gitee.com/huaimenga/lumina"),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            },
        )
    }
}

private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
