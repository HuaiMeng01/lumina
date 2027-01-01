package com.lumina.chat.feature.chat

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.core.i18n.localizedSessionTitle
import com.lumina.chat.core.i18n.tr
import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaActionDialog
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaConfirmDialog
import com.lumina.chat.core.designsystem.component.LuminaGlassIconButton
import com.lumina.chat.core.designsystem.component.LuminaGlassInputBar
import com.lumina.chat.core.designsystem.component.LuminaMarkdown
import com.lumina.chat.core.designsystem.component.LuminaSearchField
import com.lumina.chat.core.designsystem.component.copyText
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.util.formatMessageDateTime
import com.lumina.chat.core.util.formatMessageTime
import com.lumina.chat.core.util.shouldShowMessageTime
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.ChatImageStore
import com.lumina.chat.data.MessageSearchResult
import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import com.lumina.chat.data.model.ToolCallRecord
import com.lumina.chat.data.model.ToolCallStatus
import com.lumina.chat.data.searchMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin

/**
 * 会话页：消息流（流式 / 分段气泡 / 重试 / 复制）+ 玻璃输入栏。
 *
 * 生成任务由应用级 [com.lumina.chat.data.ChatEngine] 持有，离开页面不会中断；
 * 页面只观察仓库消息与生成状态。输入栏放在 `bottomBar`（采样层之外）避免自我采样。
 */
@Composable
fun ChatScreen(
    sessionId: String,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val repository = AppGraph.chatRepository
    val engine = AppGraph.chatEngine
    val settingsRepository = AppGraph.aiSettingsRepository

    val sessions by repository.sessions.collectAsState()
    val session = sessions.firstOrNull { it.id == sessionId }
    val allMessages by repository.messagesBySession.collectAsState()
    val messages = allMessages[sessionId].orEmpty()
    val generatingMap by engine.generating.collectAsState()
    val config by settingsRepository.config.collectAsState()
    val isGenerating = generatingMap.containsKey(sessionId)
    val roleName = session?.rolePromptName?.takeIf { it.isNotBlank() }
    // 顶栏副标题保持单行：角色会话展示「角色 · 模型」，普通会话只展示模型名；
    // 过长的模型名只保留尾部型号，避免 GlassTopAppBar 副标题折行撑高顶栏。
    val modelLabel = config.model.trim().let { name ->
        if (name.length <= 16) name else "…" + name.takeLast(15)
    }
    val chatSubtitle = when {
        roleName != null && modelLabel.isNotEmpty() -> "$roleName · $modelLabel"
        roleName != null -> roleName
        modelLabel.isNotEmpty() -> modelLabel
        else -> config.displayName
    }
    val inputPlaceholder = if (roleName != null) tr("给%1\$s发消息…", roleName) else tr("给 Lumina 发消息…")

    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable(sessionId) { mutableStateOf("") }
    var pendingImagePath by rememberSaveable(sessionId) { mutableStateOf<String?>(null) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showChatMenu by rememberSaveable { mutableStateOf(false) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var didInitialScroll by rememberSaveable(sessionId) { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var pendingScrollMessageId by remember { mutableStateOf<String?>(null) }
    val searchState = rememberTextFieldState()
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val appContext = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uiNotices = remember { MutableSharedFlow<String>(extraBufferCapacity = 8) }
    var copyHintVersion by remember { mutableStateOf(0) }
    var copyHintVisible by remember { mutableStateOf(false) }
    val contentScrolled = if (searchActive) searchListState.canScrollBackward else listState.canScrollBackward
    val topBarScrim by animateFloatAsState(
        targetValue = if (contentScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "chat-top-scrim",
    )

    val closeSearch: () -> Unit = {
        searchState.clearText()
        searchActive = false
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    BackHandler(enabled = searchActive) { closeSearch() }

    LaunchedEffect(searchActive) {
        if (searchActive) {
            delay(180)
            searchFocusRequester.requestFocus()
            delay(120)
            keyboardController?.show()
        }
    }

    LaunchedEffect(highlightedMessageId) {
        val id = highlightedMessageId ?: return@LaunchedEffect
        delay(1800)
        if (highlightedMessageId == id) highlightedMessageId = null
    }

    // 长按消息复制后的顶部轻提示：不依赖 Snackbar 队列，也不会被系统剪贴板浮层挡住
    LaunchedEffect(copyHintVersion) {
        if (copyHintVersion > 0) {
            copyHintVisible = true
            delay(1600)
            copyHintVisible = false
        }
    }

    // 自动重试 / 重试成功 / 本地存储异常等短暂提示（Miuix Snackbar）：只展示当前会话的，新提示立即替换上一条
    LaunchedEffect(sessionId, engine) {
        launch {
            AppGraph.chatRepository.storageError.collect { error ->
                if (!error.isNullOrBlank()) {
                    uiNotices.emit(error)
                    AppGraph.chatRepository.clearStorageError()
                }
            }
        }
        launch {
            engine.notices.collect { notice ->
                if (notice.sessionId == sessionId) uiNotices.emit(notice.text)
            }
        }
        uiNotices.collectLatest { text ->
            snackbarHostState.showSnackbar(
                message = text,
                duration = SnackbarDuration.Short,
            )
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = ChatImageStore.saveFromUri(appContext, uri)
                if (saved != null) {
                    pendingImagePath?.takeIf { it != saved }?.let(ChatImageStore::deleteFile)
                    pendingImagePath = saved
                }
            }
        }
    }

    // 带着未发送的草稿图离开会话页时清理临时文件；旋转屏幕等配置变更不清理
    val latestPendingImagePath by rememberUpdatedState(pendingImagePath)
    val hostActivity = appContext.findActivity()
    DisposableEffect(sessionId) {
        onDispose {
            if (hostActivity?.isChangingConfigurations != true) {
                latestPendingImagePath?.let(ChatImageStore::deleteFile)
            }
        }
    }

    val lastMessage = messages.lastOrNull()
    val showTyping = isGenerating && lastMessage?.status != MessageStatus.STREAMING
    val hasTrailingBubble = showTyping
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // 用户停在底部附近时才自动跟随新内容；上滑查看历史时不打断
    val isAtBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) {
                true
            } else {
                (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= total - 2
            }
        }
    }

    LaunchedEffect(
        messages.size,
        lastMessage?.id,
        lastMessage?.content?.length,
        lastMessage?.toolCalls,
        lastMessage?.webSearchRunning,
        lastMessage?.webSources,
        lastMessage?.status,
        showTyping,
        imeVisible,
        searchActive,
        pendingScrollMessageId,
    ) {
        if (searchActive) return@LaunchedEffect
        val pendingId = pendingScrollMessageId
        if (pendingId != null) {
            val index = messages.indexOfFirst { it.id == pendingId }
            if (index >= 0) {
                didInitialScroll = true
                listState.scrollToItem(index)
            }
            pendingScrollMessageId = null
            return@LaunchedEffect
        }
        if (messages.isNotEmpty()) {
            val target = if (hasTrailingBubble) messages.size else messages.lastIndex
            val justSentByUser = lastMessage?.role == MessageRole.User
            if (!didInitialScroll || justSentByUser || isAtBottom) {
                didInitialScroll = true
                // 末项排到视口顶部会被底部边界夹住，最终停在最底部
                listState.scrollToItem(target.coerceAtLeast(0))
            }
        }
    }

    val inputBottomBar: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = LuminaTokens.Spacing.page, vertical = LuminaTokens.Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!isAtBottom && messages.isNotEmpty()) {
                LuminaGlassIconButton(
                    onClick = {
                        scope.launch {
                            val target = if (hasTrailingBubble) messages.size else messages.lastIndex
                            listState.animateScrollToItem(target.coerceAtLeast(0))
                        }
                    },
                    icon = MiuixIcons.ChevronForward,
                    contentDescription = tr("回到底部"),
                    backdrop = backdrop,
                    iconModifier = Modifier.rotate(90f),
                    size = 38.dp,
                    modifier = Modifier.padding(bottom = LuminaTokens.Spacing.sm),
                )
            }
            LuminaGlassInputBar(
                backdrop = backdrop,
                value = draft,
                onValueChange = { draft = it },
                onSend = {
                    val text = draft.trim()
                    val image = pendingImagePath
                    if ((text.isNotEmpty() || image != null) && !isGenerating) {
                        draft = ""
                        pendingImagePath = null
                        engine.sendMessage(sessionId, text, image)
                    }
                },
                isGenerating = isGenerating,
                sendOnEnter = config.sendOnEnter,
                onStop = { engine.stop(sessionId) },
                placeholder = inputPlaceholder,
                attachmentPath = pendingImagePath,
                onPickPhoto = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onClearAttachment = {
                    ChatImageStore.deleteFile(pendingImagePath)
                    pendingImagePath = null
                },
            )
        }
    }

    GlassPage(
        title = if (searchActive) tr("搜索消息") else session?.let { localizedSessionTitle(it.title) } ?: tr("对话"),
        subtitle = if (searchActive) tr("当前对话") else chatSubtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = contentScrolled,
        expandable = false,
        reserveBottomNav = false,
        topBarScrim = topBarScrim,
        onBack = if (searchActive) closeSearch else onBack,
        actions = {
            if (!searchActive) {
                LuminaGlassIconButton(
                    onClick = { showChatMenu = true },
                    icon = MiuixIcons.More,
                    contentDescription = tr("对话操作"),
                )
            }
        },
        bottomBar = if (searchActive) null else inputBottomBar,
    ) { padding ->
        if (searchActive) {
            ChatSearchContent(
                messages = messages,
                queryState = searchState,
                listState = searchListState,
                contentPadding = padding,
                focusRequester = searchFocusRequester,
                onSearchAction = { keyboardController?.hide() },
                onOpenResult = { result ->
                    closeSearch()
                    highlightedMessageId = result.messageId
                    pendingScrollMessageId = result.messageId
                },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = LuminaTokens.Spacing.page,
                        end = LuminaTokens.Spacing.page,
                        top = padding.calculateTopPadding() + LuminaTokens.Spacing.xs,
                        bottom = padding.calculateBottomPadding() + LuminaTokens.Size.InputBar + LuminaTokens.Spacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
                ) {
                    if (messages.isEmpty()) {
                        item(key = "empty") { EmptyChatHint(configured = config.isConfigured) }
                    }
                    itemsIndexed(items = messages, key = { _, message -> message.id }) { index, message ->
                        val prev = messages.getOrNull(index - 1)
                        // 时间按“与上一条消息相隔 ≥5 分钟”分组显示
                        val showTime = shouldShowMessageTime(prev?.timestamp, message.timestamp)
                        MessageBubble(
                            message = message,
                            showTime = showTime,
                            highlighted = message.id == highlightedMessageId,
                            onCopied = { copyHintVersion += 1 },
                        )
                    }
                    if (showTyping) {
                        item(key = "typing") { TypingBubble() }
                    }
                }
                AnimatedVisibility(
                    visible = copyHintVisible,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = padding.calculateTopPadding() + LuminaTokens.Spacing.xl),
                    enter = fadeIn(tween(LuminaTokens.Motion.Fast)) +
                        slideInVertically(tween(LuminaTokens.Motion.Fast)) { -it / 2 },
                    exit = fadeOut(tween(LuminaTokens.Motion.Medium)) +
                        slideOutVertically(tween(LuminaTokens.Motion.Medium)) { -it / 2 },
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MiuixTheme.colorScheme.primary)
                            .padding(
                                horizontal = LuminaTokens.Spacing.lg,
                                vertical = LuminaTokens.Spacing.sm,
                            ),
                    ) {
                        Text(
                            text = tr("已复制到剪贴板"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
                SnackbarHost(
                    state = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .padding(
                            start = LuminaTokens.Spacing.page,
                            end = LuminaTokens.Spacing.page,
                            bottom = LuminaTokens.Size.InputBar + LuminaTokens.Spacing.xl,
                        ),
                )
            }
        }
    }

    LuminaActionDialog(
        show = showChatMenu,
        onDismissRequest = { showChatMenu = false },
        backdrop = backdrop,
        title = tr("对话操作"),
        actions = listOf(
            tr("搜索消息") to { searchActive = true },
            tr("清空对话") to { showClearDialog = true },
        ),
    )

    LuminaConfirmDialog(
        show = showClearDialog,
        onDismissRequest = { showClearDialog = false },
        backdrop = backdrop,
        title = tr("清空对话"),
        summary = tr("将删除本会话内的全部消息，且无法恢复。"),
        confirmText = tr("清空"),
        destructive = true,
        onConfirm = {
            showClearDialog = false
            highlightedMessageId = null
            pendingScrollMessageId = null
            engine.stop(sessionId)
            ChatImageStore.deleteFile(pendingImagePath)
            pendingImagePath = null
            repository.clearMessages(sessionId)
        },
    )
}

@Composable
private fun ChatSearchContent(
    messages: List<ChatMessage>,
    queryState: TextFieldState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    focusRequester: FocusRequester,
    onSearchAction: () -> Unit,
    onOpenResult: (MessageSearchResult) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val query = queryState.text.toString()
    val results = remember(messages, query) { searchMessages(messages, query) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(top = contentPadding.calculateTopPadding() + LuminaTokens.Spacing.xs),
    ) {
        LuminaSearchField(
            state = queryState,
            placeholder = tr("搜索当前对话"),
            onKeyboardAction = { onSearchAction() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LuminaTokens.Spacing.page)
                .focusRequester(focusRequester),
        )
        Spacer(Modifier.size(LuminaTokens.Spacing.sm))
        when {
            query.isBlank() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("输入关键词搜索当前对话"),
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
            results.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = tr("没有找到相关消息"),
                            style = MiuixTheme.textStyles.title4,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.size(LuminaTokens.Spacing.xs))
                        Text(
                            text = tr("换个关键词试试"),
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                }
            }
            else -> {
                Text(
                    text = tr("找到 %1\$d 条消息", results.size),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary,
                    modifier = Modifier.padding(
                        start = LuminaTokens.Spacing.page + 4.dp,
                        end = LuminaTokens.Spacing.page,
                        top = LuminaTokens.Spacing.xs,
                        bottom = LuminaTokens.Spacing.xs,
                    ),
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = LuminaTokens.Spacing.page,
                        end = LuminaTokens.Spacing.page,
                        top = LuminaTokens.Spacing.xs,
                        bottom = contentPadding.calculateBottomPadding() + LuminaTokens.Spacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
                ) {
                    items(items = results, key = { it.messageId }) { result ->
                        SearchResultCard(
                            result = result,
                            onClick = { onOpenResult(result) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    result: MessageSearchResult,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val highlightStyle = SpanStyle(
        color = colors.primary,
        background = colors.primary.copy(alpha = 0.12f),
    )
    val start = result.matchStart.coerceIn(0, result.snippet.length)
    val end = result.matchEnd.coerceIn(start, result.snippet.length)
    val snippet = buildAnnotatedString {
        append(result.snippet)
        if (end > start) addStyle(highlightStyle, start, end)
    }
    LuminaCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = LuminaTokens.Spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (result.role == MessageRole.User) tr("你") else "AI",
                style = MiuixTheme.textStyles.footnote2,
                color = if (result.role == MessageRole.User) colors.primary else colors.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatMessageDateTime(result.timestamp),
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.size(LuminaTokens.Spacing.xs))
        Text(
            text = snippet,
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    showTime: Boolean,
    highlighted: Boolean,
    onCopied: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalLuminaHaptics.current
    val highlightColor by animateColorAsState(
        targetValue = if (highlighted) colors.primary.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(durationMillis = LuminaTokens.Motion.Medium),
        label = "chat-message-highlight",
    )
    val isUser = message.role == MessageRole.User
    val canLongPressCopy = message.content.isNotBlank() && message.status != MessageStatus.STREAMING
    val hasToolCalls = message.toolCalls.isNotEmpty()
    val hasWebSearch = message.webSearchUsed
    val isErrorOnly = !isUser &&
        message.status == MessageStatus.FAILED &&
        message.content.isBlank() &&
        message.imagePath == null &&
        !message.error.isNullOrBlank() &&
        !hasToolCalls &&
        !hasWebSearch
    val bubbleColor = when {
        isUser -> colors.primary
        isErrorOnly -> colors.error.copy(alpha = 0.09f)
        else -> colors.surfaceContainer
    }
    val textColor = if (isUser) colors.onPrimary else colors.onSurface
    val shape = RoundedCornerShape(
        topStart = LuminaTokens.Radius.card,
        topEnd = LuminaTokens.Radius.card,
        bottomEnd = if (isUser) LuminaTokens.Spacing.xs else LuminaTokens.Radius.card,
        bottomStart = if (isUser) LuminaTokens.Radius.card else LuminaTokens.Spacing.xs,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LuminaTokens.Radius.card))
            .background(highlightColor),
    ) {
        // 时间戳置于每组消息上方居中，减少气泡之间的视觉噪音，分组更清晰
        if (showTime) {
            Text(
                text = formatMessageTime(message.timestamp),
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = LuminaTokens.Spacing.xs, bottom = LuminaTokens.Spacing.xs),
            )
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .align(if (isUser) Alignment.TopEnd else Alignment.TopStart)
                    .fillMaxWidth(LuminaTokens.Size.BubbleMaxWidthFraction),
                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            ) {
                if (message.content.isNotBlank() || message.imagePath != null || hasToolCalls || hasWebSearch ||
                    (message.status == MessageStatus.FAILED && !message.error.isNullOrBlank())
                ) {
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(bubbleColor)
                            .then(
                                if (canLongPressCopy) {
                                    // 长按整条消息直接复制，并配合震动与系统剪贴板提示；
                                    // 含围栏代码块时保留代码块自带的复制按钮。
                                    Modifier.combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                        onLongClick = {
                                            haptics.longPress()
                                            copyText(context, message.content)
                                            onCopied()
                                        },
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = LuminaTokens.Spacing.lg,
                                vertical = LuminaTokens.Spacing.md,
                            ),
                        ) {
                            if (hasToolCalls) {
                                ToolCallList(message.toolCalls)
                            }
                            if (hasWebSearch) {
                                if (hasToolCalls) {
                                    Spacer(Modifier.size(LuminaTokens.Spacing.sm))
                                }
                                WebSearchSection(message)
                            }
                            if (message.content.isNotBlank() || message.imagePath != null) {
                                if (hasToolCalls || hasWebSearch) {
                                    Spacer(Modifier.size(LuminaTokens.Spacing.md))
                                }
                            }
                            if (message.imagePath != null) {
                                MessagePhoto(path = message.imagePath)
                            }
                            if (message.content.isNotBlank()) {
                                if (message.imagePath != null) {
                                    Spacer(Modifier.size(LuminaTokens.Spacing.sm))
                                }
                                if (isUser) {
                                    Text(
                                        text = message.content,
                                        style = MiuixTheme.textStyles.body1,
                                        color = textColor,
                                    )
                                } else {
                                    LuminaMarkdown(
                                        text = message.content,
                                        textColor = textColor,
                                    )
                                }
                            }
                            if (message.status == MessageStatus.FAILED && !message.error.isNullOrBlank()) {
                                if (message.content.isNotBlank() || message.imagePath != null || hasToolCalls || hasWebSearch) {
                                    Spacer(Modifier.size(LuminaTokens.Spacing.sm))
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Info,
                                        contentDescription = null,
                                        tint = colors.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = message.error,
                                        style = MiuixTheme.textStyles.body2,
                                        color = colors.error,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isUser && message.status == MessageStatus.STOPPED) {
                    AssistantFooter()
                }
            }
        }
    }
}

@Composable
private fun MessagePhoto(path: String) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    val image = bitmap ?: return
    Image(
        bitmap = image,
        contentDescription = tr("发送的照片"),
        modifier = Modifier
            .widthIn(max = 220.dp)
            .heightIn(max = 260.dp)
            .clip(RoundedCornerShape(LuminaTokens.Radius.chip)),
        contentScale = ContentScale.Fit,
    )
}

/** 仅保留「已停止生成」这类静态脚注；复制通过长按气泡触发，重试自动进行 */
@Composable
private fun AssistantFooter() {
    val colors = MiuixTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
    ) {
        Text(
            text = tr("已停止生成"),
            style = MiuixTheme.textStyles.footnote2,
            color = colors.onSurfaceVariantSummary,
            modifier = Modifier.padding(vertical = LuminaTokens.Spacing.xs),
        )
    }
}

/** AI 气泡内的联网搜索区：显示搜索进度与可点击来源，跟随消息持久化 */
@Composable
private fun WebSearchSection(message: ChatMessage) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val statusText = when {
        message.webSearchRunning -> tr("正在联网搜索…")
        message.webSearchFailed && message.webSources.isEmpty() -> tr("联网搜索失败")
        message.webSources.isEmpty() -> tr("已联网搜索")
        else -> tr("已联网搜索 · %1\$d 个来源", message.webSources.size)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                .background(colors.primary.copy(alpha = 0.10f))
                .padding(horizontal = LuminaTokens.Spacing.sm, vertical = LuminaTokens.Spacing.xs),
        ) {
            Text(
                text = statusText,
                style = MiuixTheme.textStyles.body2,
                color = colors.primary,
            )
        }
        if (message.webSources.isNotEmpty()) {
            Spacer(Modifier.size(LuminaTokens.Spacing.sm))
            Text(
                text = tr("来源"),
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onSurfaceVariantSummary,
            )
            Spacer(Modifier.size(LuminaTokens.Spacing.xs))
            message.webSources.forEachIndexed { index, source ->
                Text(
                    text = "${index + 1}. ${source.displayTitle}",
                    style = MiuixTheme.textStyles.body2,
                    color = colors.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url)))
                            }
                        }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

/** AI 气泡内的 MCP 工具调用区：每个工具是一张可展开的小卡片，实时显示调用中 / 成功 / 失败 */
@Composable
private fun ToolCallList(calls: List<ToolCallRecord>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
    ) {
        calls.forEach { call ->
            ToolCallCard(call = call)
        }
    }
}

@Composable
private fun ToolCallCard(call: ToolCallRecord) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    var expanded by rememberSaveable(call.id) { mutableStateOf(false) }
    val isError = call.status == ToolCallStatus.ERROR
    val statusColor = when (call.status) {
        ToolCallStatus.RUNNING -> colors.primary
        ToolCallStatus.SUCCESS -> LuminaTokens.Tint.Green
        ToolCallStatus.ERROR -> colors.error
    }
    val statusText = when (call.status) {
        ToolCallStatus.RUNNING -> tr("调用中…")
        ToolCallStatus.SUCCESS -> if (call.durationMs != null) {
            tr("已完成 · %1\$s", formatToolDuration(call.durationMs))
        } else {
            tr("已完成")
        }
        ToolCallStatus.ERROR -> tr("调用失败")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
            .background(colors.surfaceContainerHigh)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics.click()
                    expanded = !expanded
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = LuminaTokens.Spacing.md,
                vertical = 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
        ) {
            ToolStatusGlyph(status = call.status)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call.displayTitle,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
                ) {
                    Text(
                        text = statusText,
                        style = MiuixTheme.textStyles.footnote2,
                        color = statusColor,
                        maxLines = 1,
                    )
                    if (call.serverName.isNotBlank()) {
                        Text(
                            text = "· ${call.serverName}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Icon(
                imageVector = MiuixIcons.ChevronForward,
                contentDescription = if (expanded) tr("收起工具详情") else tr("查看工具详情"),
                tint = colors.onSurfaceVariantActions,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(if (expanded) 270f else 90f),
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(
                    start = LuminaTokens.Spacing.md,
                    end = LuminaTokens.Spacing.md,
                    bottom = LuminaTokens.Spacing.md,
                ),
            ) {
                HorizontalDivider(color = colors.onSurfaceVariantSummary.copy(alpha = 0.16f))
                Spacer(Modifier.size(LuminaTokens.Spacing.sm))
                ToolDetailSection(
                    label = tr("工具"),
                    value = call.displaySubtitle,
                    valueColor = colors.onSurface,
                )
                Spacer(Modifier.size(LuminaTokens.Spacing.sm))
                ToolDetailSection(
                    label = tr("参数"),
                    value = formatToolArguments(call.arguments),
                    valueColor = colors.onSurface,
                )
                Spacer(Modifier.size(LuminaTokens.Spacing.sm))
                ToolDetailSection(
                    label = if (isError) tr("错误信息") else tr("返回结果"),
                    value = formatToolResult(call),
                    valueColor = if (isError) colors.error else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ToolStatusGlyph(status: ToolCallStatus) {
    val colors = MiuixTheme.colorScheme
    when (status) {
        ToolCallStatus.RUNNING -> {
            val transition = rememberInfiniteTransition(label = "tool-running")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "tool-angle",
            )
            Canvas(
                modifier = Modifier
                    .size(16.dp)
                    .rotate(angle),
            ) {
                val stroke = 1.8.dp.toPx()
                drawArc(
                    color = colors.primary,
                    startAngle = -90f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke),
                )
            }
        }
        ToolCallStatus.SUCCESS -> Icon(
            imageVector = MiuixIcons.Ok,
            contentDescription = tr("工具调用成功"),
            tint = LuminaTokens.Tint.Green,
            modifier = Modifier.size(16.dp),
        )
        ToolCallStatus.ERROR -> Icon(
            imageVector = MiuixIcons.Info,
            contentDescription = tr("工具调用失败"),
            tint = colors.error,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ToolDetailSection(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    val colors = MiuixTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = colors.onSurfaceVariantSummary,
        )
        Spacer(Modifier.size(LuminaTokens.Spacing.xs))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                .background(colors.surfaceContainer)
                .padding(horizontal = LuminaTokens.Spacing.md, vertical = LuminaTokens.Spacing.sm),
        ) {
            Text(
                text = value,
                style = MiuixTheme.textStyles.body2,
                color = valueColor,
            )
        }
    }
}

private fun formatToolDuration(durationMs: Long): String =
    if (durationMs < 1000) "${durationMs}ms" else String.format(java.util.Locale.ROOT, "%.1fs", durationMs / 1000.0)

private fun formatToolArguments(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed == "{}") return trAnywhere("无参数")
    val formatted = runCatching {
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
            else -> trimmed
        }
    }.getOrDefault(trimmed)
    return truncateToolText(formatted)
}

private fun formatToolResult(call: ToolCallRecord): String {
    val raw = call.result?.trim().orEmpty()
    if (raw.isEmpty()) {
        return when (call.status) {
            ToolCallStatus.RUNNING -> trAnywhere("正在等待工具返回…")
            ToolCallStatus.ERROR -> trAnywhere("工具返回错误")
            ToolCallStatus.SUCCESS -> trAnywhere("（无返回内容）")
        }
    }
    return truncateToolText(raw)
}

private fun truncateToolText(text: String): String =
    if (text.length <= TOOL_DETAIL_MAX_CHARS) {
        text
    } else {
        text.take(TOOL_DETAIL_MAX_CHARS) + trAnywhere("\n…（仅展示前 %1\$d 字）", TOOL_DETAIL_MAX_CHARS)
    }

private const val TOOL_DETAIL_MAX_CHARS = 1_600

/** 「正在思考」三点气泡：纯绘制动画，不触发布局与重组 */
@Composable
private fun TypingBubble() {
    val colors = MiuixTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(LuminaTokens.Radius.card))
            .background(colors.surfaceContainer)
            .padding(horizontal = LuminaTokens.Spacing.lg, vertical = LuminaTokens.Spacing.md),
    ) {
        repeat(3) { index ->
            val wave = (sin((phase + index * 0.2f) * 2f * PI).toFloat() + 1f) / 2f
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.onSurfaceVariantSummary.copy(alpha = 0.25f + 0.75f * wave)),
            )
        }
    }
}

@Composable
private fun EmptyChatHint(configured: Boolean) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LuminaTokens.Spacing.xxl),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (configured) tr("发送第一条消息，开始对话") else tr("尚未配置模型"),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            if (!configured) {
                Spacer(Modifier.size(LuminaTokens.Spacing.xs))
                Text(
                    text = tr("请先到「设置 → 模型服务」完成配置"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun android.content.Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}