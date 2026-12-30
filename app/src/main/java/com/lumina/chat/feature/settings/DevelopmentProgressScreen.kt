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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.feedback.DevelopmentProgressItem
import com.lumina.chat.data.feedback.ProgressCategory
import com.lumina.chat.data.feedback.ProgressStatus
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private enum class ProgressFilter(val label: String) {
    All("全部"),
    Feature("新功能"),
    Bug("Bug 修复"),
}

@Composable
fun DevelopmentProgressScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val repository = AppGraph.developmentProgressRepository
    val items by repository.items.collectAsState()
    val loading by repository.loading.collectAsState()
    val error by repository.error.collectAsState()
    var filterName by rememberSaveable { mutableStateOf(ProgressFilter.All.name) }
    val filter = ProgressFilter.entries.firstOrNull { it.name == filterName } ?: ProgressFilter.All
    val filtered = remember(items, filter) {
        when (filter) {
            ProgressFilter.All -> items
            ProgressFilter.Feature -> items.filter { it.category == ProgressCategory.Feature }
            ProgressFilter.Bug -> items.filter { it.category == ProgressCategory.Bug }
        }
    }

    LaunchedEffect(Unit) {
        repository.refresh()
    }

    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val haptics = LocalLuminaHaptics.current

    GlassPage(
        title = tr("开发进度"),
        subtitle = tr("新功能与问题修复进展"),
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "progress_filter") {
                ProgressFilterBar(
                    selected = filter,
                    onSelect = { next ->
                        haptics.click()
                        filterName = next.name
                    },
                )
            }

            when {
                loading && items.isEmpty() -> {
                    item(key = "progress_loading") {
                        StateCard(
                            title = tr("正在加载开发进度…"),
                            message = null,
                        )
                    }
                }

                error && items.isEmpty() -> {
                    item(key = "progress_error") {
                        StateCard(
                            title = tr("加载失败"),
                            message = tr("无法连接 Gitee，请检查网络后重试。"),
                            actionText = tr("重试"),
                            onAction = {
                                haptics.click()
                                repository.refresh(force = true)
                            },
                        )
                    }
                }

                items.isEmpty() -> {
                    item(key = "progress_empty") {
                        StateCard(
                            title = tr("暂无开发进度"),
                            message = tr("新功能与问题修复会在这里更新，欢迎前往 Gitee 反馈问题。"),
                            actionText = tr("刷新"),
                            onAction = {
                                haptics.click()
                                repository.refresh(force = true)
                            },
                        )
                    }
                }

                else -> {
                    item(key = "progress_meta") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = LuminaTokens.Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("共 %1\$d 项", filtered.size),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                text = if (loading) tr("刷新中…") else tr("刷新"),
                                onClick = {
                                    haptics.click()
                                    repository.refresh(force = true)
                                },
                                enabled = !loading,
                            )
                        }
                    }

                    if (error) {
                        item(key = "progress_stale") {
                            Text(
                                text = tr("刷新失败，当前显示上次加载的内容。"),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = LuminaTokens.Spacing.xs),
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "progress_filter_empty") {
                            StateCard(
                                title = tr("暂无相关内容"),
                                message = null,
                            )
                        }
                    } else {
                        items(filtered, key = { it.number }) { item ->
                            DevelopmentProgressCard(item = item)
                        }
                        item(key = "progress_tip") {
                            Text(
                                text = tr("点击卡片可在 Gitee 查看详情。"),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(horizontal = LuminaTokens.Spacing.xs),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressFilterBar(
    selected: ProgressFilter,
    onSelect: (ProgressFilter) -> Unit,
) {
    val haptics = LocalLuminaHaptics.current
    val primary = MiuixTheme.colorScheme.primary
    LuminaCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(LuminaTokens.Spacing.xs),
        cornerRadius = LuminaTokens.Radius.card,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
        ) {
            ProgressFilter.entries.forEach { filter ->
                val isSelected = filter == selected
                Card(
                    modifier = Modifier.weight(1f),
                    cornerRadius = LuminaTokens.Radius.chip,
                    insideMargin = PaddingValues(vertical = 9.dp),
                    colors = CardDefaults.defaultColors(
                        color = if (isSelected) primary.copy(alpha = 0.12f) else Color.Transparent,
                    ),
                    pressFeedbackType = PressFeedbackType.Sink,
                    onClick = { onSelect(filter) },
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tr(filter.label),
                            style = MiuixTheme.textStyles.body2,
                            color = if (isSelected) primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DevelopmentProgressCard(item: DevelopmentProgressItem) {
    val uriHandler = LocalUriHandler.current
    val haptics = LocalLuminaHaptics.current
    val primary = MiuixTheme.colorScheme.primary
    val track = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.18f)

    LuminaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            haptics.click()
            runCatching { uriHandler.openUri(item.htmlUrl) }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tr(item.category.label),
                    style = MiuixTheme.textStyles.footnote2,
                    color = primary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = item.dateText,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.title,
                style = MiuixTheme.textStyles.title4,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            item.officialReply?.let { reply ->
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                        .background(primary.copy(alpha = 0.08f))
                        .padding(horizontal = LuminaTokens.Spacing.md, vertical = 10.dp),
                ) {
                    Text(
                        text = tr("官方回复"),
                        style = MiuixTheme.textStyles.footnote2,
                        color = primary,
                    )
                    Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                    Text(
                        text = reply,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
                ) {
                    repeat(5) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (index < item.status.step) primary else track),
                        )
                    }
                }
                Spacer(Modifier.width(LuminaTokens.Spacing.md))
                Text(
                    text = tr(item.status.label),
                    style = MiuixTheme.textStyles.footnote2,
                    color = if (item.status == ProgressStatus.Pending) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        primary
                    },
                )
            }
        }
    }
}

@Composable
private fun StateCard(
    title: String,
    message: String?,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    LuminaCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = LuminaTokens.Spacing.xl),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.title4,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                Text(
                    text = message,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(LuminaTokens.Spacing.lg))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = actionText,
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }
        }
    }
}
