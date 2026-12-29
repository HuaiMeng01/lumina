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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.token.LuminaTokens
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class PrivacySection(
    val title: String,
    val body: String,
)

private val privacySections = listOf(
    PrivacySection(
        title = "概述",
        body = "Lumina 是一款本地优先的 AI 聊天客户端，不设账号体系，也不会上传或托管你的会话内容。本政策说明你在使用 Lumina 时，数据如何被保存、在什么情况下联网，以及你可以如何管理这些数据。",
    ),
    PrivacySection(
        title = "本地保存的数据",
        body = "会话消息、角色提示词、应用设置与 MCP 服务器配置保存在设备本机；你发送的图片会先压缩，再保存到应用私有目录。卸载应用或清除应用数据会一并删除这些本地内容。Lumina 不提供云同步。",
    ),
    PrivacySection(
        title = "API Key 与鉴权信息",
        body = "模型服务的 API Key 与 MCP 服务器的鉴权请求头，均通过 Android Keystore 的 AES-256-GCM 加密后保存在本机。密钥只用于向对应服务发起你所配置的请求，不会用于其他用途，也不会被发送给其他服务。",
    ),
    PrivacySection(
        title = "网络请求",
        body = "仅在你主动使用对应功能时联网：向所选模型服务发送对话内容与上下文以生成回复；调用已启用的 MCP 服务器工具；检查更新时访问 Gitee Releases 获取版本信息与安装包。模型服务、MCP 服务器与 Gitee 对数据的处理受其各自隐私政策约束。",
    ),
    PrivacySection(
        title = "权限说明",
        body = "网络权限用于模型对话、MCP 工具调用与版本检查；通知权限用于提醒 AI 回复进度与完成状态；安装未知应用权限仅在你确认应用内更新时由系统安装器使用；发送图片通过系统照片选择器进行，仅读取你本次选中的图片。",
    ),
    PrivacySection(
        title = "你的选择",
        body = "你可以随时在应用内删除会话、修改或移除模型服务与 MCP 配置；也可以卸载应用或清除应用数据，以移除保存在本机的全部数据。清除应用数据会同时清空 Keystore 密钥，已加密保存的 API Key 与鉴权信息将无法恢复。",
    ),
    PrivacySection(
        title = "政策更新",
        body = "本政策会随应用功能调整而更新，最新版本随应用发布并可在项目仓库查看。若后续版本引入云服务或新的数据用途，会在启用前以显著方式说明。",
    ),
)

/**
 * 隐私政策（应用详情 → 隐私政策）：说明 Lumina 的本地存储、加密与联网行为，内容与应用实际实现保持一致。
 */
@Composable
fun PrivacyPolicyScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    GlassPage(
        title = tr("隐私政策"),
        subtitle = tr("本地优先 · 数据由你掌控"),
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
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "intro") {
                Text(
                    text = tr("Lumina 重视你的隐私。以下内容说明应用如何处理与本机及网络相关的数据。"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }

            privacySections.forEachIndexed { index, section ->
                item(key = "title_$index") {
                    SmallTitle(text = tr(section.title))
                }
                item(key = "card_$index") {
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(
                            horizontal = LuminaTokens.Spacing.card,
                            vertical = LuminaTokens.Spacing.md,
                        ),
                    ) {
                        Text(
                            text = tr(section.body),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item(key = "updated") {
                Text(
                    text = tr("更新日期：2026 年 12 月 29 日"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}