package com.lumina.chat.feature.messages

import com.lumina.chat.core.i18n.tr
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaActionDialog
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaConfirmDialog
import com.lumina.chat.core.designsystem.component.LuminaEditDialog
import com.lumina.chat.core.designsystem.component.LuminaGlassFab
import com.lumina.chat.core.designsystem.component.LuminaNewChatDialog
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.i18n.localizedSessionTitle
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.util.formatSessionTime
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.DEFAULT_SESSION_TITLE
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 消息页：会话列表。
 *
 * 分层：GlassPage 负责「采样层（壁纸 + 本页 LazyColumn）+ 玻璃顶栏 + 玻璃 FAB」，
 * 底部玻璃导航由外壳 [com.lumina.chat.feature.home.LuminaApp] 统一承载。
 */
@Composable
fun MessagesScreen(
    backdrop: LayerBackdrop,
    onOpenSession: (String) -> Unit,
) {
    val repository = AppGraph.chatRepository
    val engine = AppGraph.chatEngine
    val sessions by repository.sessions.collectAsState()
    val generating by engine.generating.collectAsState()
    val rolePrompts by AppGraph.rolePromptRepository.prompts.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    var showNewDialog by remember { mutableStateOf(false) }
    var selectedPromptId by remember { mutableStateOf<String?>(null) }
    val openNewDialog = {
        selectedPromptId = null
        showNewDialog = true
    }
    var menuTarget by remember { mutableStateOf<ChatSession?>(null) }
    var renameTarget by remember { mutableStateOf<ChatSession?>(null) }
    var deleteTarget by remember { mutableStateOf<ChatSession?>(null) }

    GlassPage(
        title = tr("消息"),
        subtitle = tr("与 AI 的对话"),
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        floatingActionButton = {
            LuminaGlassFab(
                onClick = openNewDialog,
                backdrop = backdrop,
                icon = MiuixIcons.Add,
                contentDescription = tr("新建对话"),
            )
        },
    ) { padding ->
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = LuminaTokens.Spacing.page,
                        end = LuminaTokens.Spacing.page,
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding(),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMessagesState()
            }
        } else {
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
                verticalArrangement = Arrangement.spacedBy(LuminaTokens.Size.ListGap),
            ) {
                items(items = sessions, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        isGenerating = generating.containsKey(session.id),
                        onClick = { onOpenSession(session.id) },
                        onMoreClick = { menuTarget = session },
                    )
                }
            }
        }

        // 注意：不要用 if(show) 包裹，GlassDialog 需要自行播完离场动画
        LuminaNewChatDialog(
            show = showNewDialog,
            onDismissRequest = { showNewDialog = false },
            backdrop = backdrop,
            prompts = rolePrompts,
            selectedPromptId = selectedPromptId,
            onSelect = { selectedPromptId = it },
            onConfirm = {
                val prompt = rolePrompts.firstOrNull { it.id == selectedPromptId }
                val session = repository.createSession(DEFAULT_SESSION_TITLE, prompt)
                onOpenSession(session.id)
            },
        )

        val target = menuTarget
        LuminaActionDialog(
            show = target != null,
            onDismissRequest = { menuTarget = null },
            backdrop = backdrop,
            title = target?.let { localizedSessionTitle(it.title) } ?: tr("会话操作"),
            actions = if (target == null) {
                emptyList()
            } else {
                listOf(
                    tr("重命名") to {
                        renameTarget = target
                        menuTarget = null
                    },
                    tr("删除会话") to {
                        deleteTarget = target
                        menuTarget = null
                    },
                )
            },
        )

        LuminaEditDialog(
            show = renameTarget != null,
            onDismissRequest = { renameTarget = null },
            backdrop = backdrop,
            title = tr("重命名会话"),
            label = tr("会话名称"),
            initialValue = renameTarget?.let { localizedSessionTitle(it.title) }.orEmpty(),
            confirmText = tr("保存"),
            onConfirm = { value ->
                val current = renameTarget
                if (current != null && value.isNotBlank()) {
                    repository.renameSession(current.id, value.trim())
                }
                renameTarget = null
            },
        )

        val deleting = deleteTarget
        LuminaConfirmDialog(
            show = deleting != null,
            onDismissRequest = { deleteTarget = null },
            backdrop = backdrop,
            title = tr("删除会话"),
            summary = tr("将删除「%1\$s」及全部消息，无法恢复。", deleting?.let { localizedSessionTitle(it.title) }.orEmpty()),
            confirmText = tr("删除"),
            destructive = true,
            onConfirm = {
                val current = deleteTarget
                if (current != null) {
                    engine.stop(current.id)
                    repository.deleteSession(current.id)
                    AppGraph.proactiveRepository.removeSession(current.id)
                    AppGraph.proactiveScheduler.syncSchedule()
                }
                deleteTarget = null
            },
        )
    }
}

@Composable
private fun SessionCard(
    session: ChatSession,
    isGenerating: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    Box(modifier = Modifier.fillMaxWidth()) {
        LuminaCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(
                start = LuminaTokens.Spacing.card,
                end = LuminaTokens.Spacing.card + LuminaTokens.Size.CardActionInset,
                top = LuminaTokens.Spacing.card,
                bottom = LuminaTokens.Spacing.card,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(LuminaTokens.Size.Avatar)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = localizedSessionTitle(session.title).take(1),
                        style = MiuixTheme.textStyles.title3,
                        color = colors.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
                    ) {
                        Text(
                            text = localizedSessionTitle(session.title),
                            style = MiuixTheme.textStyles.title3,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (session.unread > 0) {
                            Box(
                                modifier = Modifier
                                    .size(LuminaTokens.Size.UnreadDot)
                                    .clip(CircleShape)
                                    .background(colors.primary),
                            )
                        }
                        Text(
                            text = formatSessionTime(session.updatedAt),
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                    if (!session.rolePromptName.isNullOrBlank()) {
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = tr("角色 · %1\$s", session.rolePromptName),
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                    Text(
                        text = if (isGenerating) tr("正在回复…") else if (session.preview == "还没有消息") tr("还没有消息") else session.preview,
                        style = MiuixTheme.textStyles.body2,
                        color = if (isGenerating) colors.primary else colors.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // 更多按钮作为卡片上方的兄弟节点，避免在可点击 Card 内嵌套可点击子节点
        IconButton(
            onClick = {
                haptics.click()
                onMoreClick()
            },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = LuminaTokens.Spacing.xs)
                .size(LuminaTokens.Size.IconButtonCompact),
        ) {
            Icon(
                imageVector = MiuixIcons.More,
                contentDescription = tr("会话操作"),
                tint = colors.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun EmptyMessagesState() {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MiuixIcons.Messages,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(LuminaTokens.Spacing.lg))
        Text(
            text = tr("还没有对话"),
            style = MiuixTheme.textStyles.title4,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.sm))
        Text(
            text = tr("点击右下角 + 开始新对话"),
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
    }
}
