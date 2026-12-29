package com.lumina.chat.feature.settings

import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 对话设置（二级页）：只放与聊天体验相关的选项——分段回复、时间感知、
 * 消息与照片存储说明。服务商 / API Key / 模型等接入配置已移至独立的「模型服务」页。
 */
@Composable
fun ChatSettingsScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val settings = AppGraph.aiSettingsRepository
    val config by settings.config.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    GlassPage(
        title = SettingsPage.Chat.title,
        subtitle = SettingsPage.Chat.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = LuminaTokens.Spacing.page,
                end = LuminaTokens.Spacing.page,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.lg,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "reply_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_SEGMENT).title,
                        summary = tr("长回复拆成多条消息逐条发送"),
                        checked = config.segmentedReply,
                        onCheckedChange = { settings.setSegmentedReply(it) },
                    )
                }
            }

            item(key = "time_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_TIME_AWARENESS).title,
                        summary = SettingsCatalog.item(SettingsCatalog.ID_CHAT_TIME_AWARENESS).summary,
                        checked = config.timeAwareness,
                        onCheckedChange = { settings.setTimeAwareness(it) },
                    )
                }
            }

            item(key = "storage_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_STORAGE).title,
                        value = tr("保存在本机"),
                    )
                    Text(
                        text = tr("会话、消息和照片保存在本机，清空或删除会话时会一并删除。"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = LuminaTokens.Spacing.md),
                    )
                }
            }
        }
    }
}