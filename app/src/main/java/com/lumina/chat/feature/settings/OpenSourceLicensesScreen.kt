package com.lumina.chat.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCalloutBox
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class OpenSourceEntry(
    val name: String,
    val detail: String,
    val license: String,
)

private val openSourceGroups: List<Pair<String, List<OpenSourceEntry>>> = listOf(
    "界面与框架" to listOf(
        OpenSourceEntry(
            name = "Miuix",
            detail = "ui / glass / icons · 0.9.5-beta03",
            license = "Apache-2.0",
        ),
        OpenSourceEntry(
            name = "Jetpack Compose",
            detail = "BOM 2026.11.01",
            license = "Apache-2.0",
        ),
        OpenSourceEntry(
            name = "AndroidX",
            detail = "Core / Activity / Lifecycle",
            license = "Apache-2.0",
        ),
        OpenSourceEntry(
            name = "WorkManager",
            detail = "2.10.1 · 主动消息后台调度",
            license = "Apache-2.0",
        ),
        OpenSourceEntry(
            name = "Kotlin & Coroutines",
            detail = "2.4.21 · Coroutines 1.10.2",
            license = "Apache-2.0",
        ),
    ),
    "网络" to listOf(
        OpenSourceEntry(
            name = "OkHttp",
            detail = "4.12.0",
            license = "Apache-2.0",
        ),
        OpenSourceEntry(
            name = "Okio",
            detail = "随 OkHttp 引入",
            license = "Apache-2.0",
        ),
    ),
    "测试（不随应用分发）" to listOf(
        OpenSourceEntry(
            name = "JUnit 4",
            detail = "4.13.2 · 仅本地单元测试",
            license = "EPL-1.0",
        ),
    ),
)

/**
 * 开源许可（应用详情 → 开源许可）：列出应用中使用的第三方组件、版本与许可协议，
 * 并提供 Apache License 2.0 全文入口。
 */
@Composable
fun OpenSourceLicensesScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val uriHandler = LocalUriHandler.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme

    GlassPage(
        title = tr("开源许可"),
        subtitle = tr("第三方组件与许可协议"),
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = true,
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
                top = padding.calculateTopPadding() + LuminaTokens.Spacing.sm,
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "intro") {
                LuminaCalloutBox(
                    text = "Lumina 自身基于 Apache License 2.0 开源，详见「开源协议」。以下列出本应用使用的第三方开源组件及其许可，版权归各自作者所有。",
                )
            }

            openSourceGroups.forEachIndexed { groupIndex, (title, entries) ->
                item(key = "group_$groupIndex") {
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(
                            horizontal = LuminaTokens.Spacing.xl,
                            vertical = LuminaTokens.Spacing.lg,
                        ),
                    ) {
                        Text(
                            text = tr(title),
                            style = MiuixTheme.textStyles.title4,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        entries.forEachIndexed { index, entry ->
                            LicenseEntryRow(entry)
                            if (index < entries.lastIndex) {
                                HorizontalDivider(
                                    color = colors.onSurfaceVariantSummary.copy(alpha = 0.12f),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "license_link") {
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
            }

            item(key = "note") {
                Text(
                    text = tr("Miuix 项目地址：github.com/compose-miuix-ui/miuix"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun LicenseEntryRow(entry: OpenSourceEntry) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MiuixTheme.textStyles.title3,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tr(entry.detail),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(LuminaTokens.Spacing.md))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                .background(colors.primary.copy(alpha = 0.10f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = entry.license,
                style = MiuixTheme.textStyles.footnote2,
                color = colors.primary,
            )
        }
    }
}

private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
