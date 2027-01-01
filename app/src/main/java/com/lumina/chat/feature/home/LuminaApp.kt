package com.lumina.chat.feature.home

import com.lumina.chat.core.navigation.label
import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.lumina.chat.core.designsystem.component.LuminaBottomBar
import com.lumina.chat.core.designsystem.component.LuminaNavItem
import com.lumina.chat.core.designsystem.theme.AppThemeState
import com.lumina.chat.core.designsystem.theme.LuminaTheme
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.navigation.AppTab
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.AppShortcuts
import com.lumina.chat.data.model.DEFAULT_SESSION_TITLE
import com.lumina.chat.feature.chat.ChatScreen
import com.lumina.chat.feature.messages.MessagesScreen
import com.lumina.chat.feature.onboarding.OnboardingFlow
import com.lumina.chat.feature.settings.AppDetailScreen
import com.lumina.chat.feature.settings.ChatSettingsScreen
import com.lumina.chat.feature.settings.FeedbackScreen
import com.lumina.chat.feature.settings.LiveNotificationScreen
import com.lumina.chat.feature.settings.McpServersScreen
import com.lumina.chat.feature.settings.ModelServiceScreen
import com.lumina.chat.feature.settings.PersonalizationScreen
import com.lumina.chat.feature.settings.ProactiveSettingsScreen
import com.lumina.chat.feature.settings.ProfileScreen
import com.lumina.chat.feature.settings.RolePromptsScreen
import com.lumina.chat.feature.settings.SettingsPage
import com.lumina.chat.feature.settings.SettingsScreen
import com.lumina.chat.feature.update.UpdateDialogHost
import com.lumina.chat.feature.update.UpdateScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 当前展示的导航目的地；depth 用于判断前进 / 返回方向，驱动滑动转场 */
private sealed interface AppDestination {
    val depth: Int
    val key: String
    data class Tab(val tab: Int) : AppDestination {
        override val depth: Int = 0
        override val key: String get() = "tab-$tab"
    }

    data class Chat(val sessionId: String) : AppDestination {
        override val depth: Int = 1
        override val key: String get() = "chat-$sessionId"
    }

    data class SettingsSub(val page: SettingsPage) : AppDestination {
        override val depth: Int = 1
        override val key: String get() = "settings-${page.name}"
    }
}

/**
 * 应用外壳：主题 → Scaffold（弹层宿主）→ 页面 + 底部玻璃导航。
 *
 * 导航结构（单 Activity，不引 navigation-compose）：
 * - 一级：消息 / 设置（底部玻璃胶囊切换，淡入 + 轻微缩放 + 轻微横移）；
 * - 二级：消息 → 会话页、设置 → 设置二级页（右侧柔和推入，返回时反向滑出 + 视差）；
 * - 底部导航随二级页 / 搜索态淡入淡出上移。
 *
 * 预测性返回：开启「应用个性化 › 预测性返回」后，系统边缘返回手势会通过
 * [PredictiveBackHandler] 逐帧驱动返回进度——当前页跟手右移缩小并露出上一页，
 * 松手完成返回，中途取消则回弹；关闭时退回普通 [BackHandler]。
 *
 * 为什么每个页面一块独立背板（backdrop）：
 * 页面切换动画期间新旧两页会同时存在，共用一块背板会互相覆盖采样结果。
 */
@Composable
fun LuminaApp(
    openSessionRequest: String? = null,
    onOpenSessionHandled: () -> Unit = {},
    shortcutRequest: AppShortcuts.Request? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val themeState = remember {
        val repository = AppGraph.appearanceRepository
        AppThemeState(repository.current, repository::update)
    }
    val onboardingCompleted by AppGraph.onboardingRepository.completed.collectAsState()

    LuminaTheme(state = themeState) {
        // 应用内主题可以先于系统切换，系统栏图标与窗口底色必须跟着应用配色走
        val view = LocalView.current
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val surfaceColor = MiuixTheme.colorScheme.surface
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // 手动深色而系统仍为浅色时，Activity 的 windowBackground 仍是浅色；
            // 换页淡入淡出 / 预测性返回缩放时会透出白底，这里同步成当前主题底色
            window.setBackgroundDrawable(ColorDrawable(surfaceColor.toArgb()))
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }

        if (!onboardingCompleted) {
            OnboardingFlow(
                themeState = themeState,
                onFinished = {
                    AppGraph.onboardingRepository.complete()
                    AppGraph.updateManager.autoCheck()
                },
            )
            return@LuminaTheme
        }

        val messagesBackdrop = rememberLayerBackdrop()
        val settingsBackdrop = rememberLayerBackdrop()
        val settingsSubBackdrop = rememberLayerBackdrop()
        val chatBackdrop = rememberLayerBackdrop()
        // 设置首页的滚动位置提升到这一层：进入二级页时首页会离开组合树，状态仍保留，返回后停回原位置
        val settingsListState = rememberLazyListState()

        var selectedTab by rememberSaveable { mutableIntStateOf(AppTab.Messages.ordinal) }
        var openSessionId by rememberSaveable { mutableStateOf<String?>(null) }
        // 设置 Tab 内的二级页（Main = 设置首页）；只存枚举名，保证 rememberSaveable 可恢复
        var settingsPageName by rememberSaveable { mutableStateOf(SettingsPage.Main.name) }
        var settingsSearchActive by rememberSaveable { mutableStateOf(false) }
        val settingsPage = SettingsPage.entries.firstOrNull { it.name == settingsPageName } ?: SettingsPage.Main
        val isSettingsSubpage = selectedTab == AppTab.Settings.ordinal && settingsPage != SettingsPage.Main

        val tabs = AppTab.entries
        val sessionId = openSessionId
        val destination: AppDestination = when {
            sessionId != null -> AppDestination.Chat(sessionId)
            isSettingsSubpage -> AppDestination.SettingsSub(settingsPage)
            else -> AppDestination.Tab(selectedTab)
        }

        // 打开会话时清除主动消息未读并移除对应通知
        LaunchedEffect(sessionId) {
            val target = sessionId ?: return@LaunchedEffect
            AppGraph.chatRepository.markSessionRead(target)
            AppGraph.proactiveNotifier.cancelSession(target)
        }

        // 点击实况通知 / 回复完成通知进入指定会话；消费后清空，避免返回后再次触发
        LaunchedEffect(openSessionRequest) {
            val target = openSessionRequest ?: return@LaunchedEffect
            selectedTab = AppTab.Messages.ordinal
            settingsPageName = SettingsPage.Main.name
            if (AppGraph.chatRepository.sessions.value.any { it.id == target }) {
                openSessionId = target
            }
            onOpenSessionHandled()
        }

        // 处理桌面长按快捷方式：新建对话 / 继续最近对话 / 模型服务
        LaunchedEffect(shortcutRequest) {
            val request = shortcutRequest ?: return@LaunchedEffect
            when (request.action) {
                AppShortcuts.Action.NewChat -> {
                    selectedTab = AppTab.Messages.ordinal
                    settingsPageName = SettingsPage.Main.name
                    settingsSearchActive = false
                    val session = AppGraph.chatRepository.createSession(DEFAULT_SESSION_TITLE, null)
                    openSessionId = session.id
                }

                AppShortcuts.Action.RecentChat -> {
                    selectedTab = AppTab.Messages.ordinal
                    settingsPageName = SettingsPage.Main.name
                    settingsSearchActive = false
                    val sessions = AppGraph.chatRepository.sessions.value
                    val target = request.sessionId?.takeIf { id -> sessions.any { it.id == id } }
                        ?: sessions.firstOrNull()?.id
                    openSessionId = target
                }

                AppShortcuts.Action.ModelService -> {
                    openSessionId = null
                    selectedTab = AppTab.Settings.ordinal
                    settingsPageName = SettingsPage.ModelService.name
                    settingsSearchActive = false
                }
            }
            onShortcutHandled()
        }

        val settingsSearchOpen = selectedTab == AppTab.Settings.ordinal &&
            settingsPage == SettingsPage.Main && settingsSearchActive
        val canNavigateBack = openSessionId != null ||
            (openSessionId == null && isSettingsSubpage) ||
            (openSessionId == null && !isSettingsSubpage &&
                selectedTab != AppTab.Messages.ordinal)

        val navigateBack: () -> Unit = {
            when {
                openSessionId != null -> openSessionId = null
                isSettingsSubpage -> settingsPageName = SettingsPage.Main.name
                selectedTab != AppTab.Messages.ordinal -> selectedTab = AppTab.Messages.ordinal
            }
        }

        // 预测性返回手势状态：backProgress 0..1 驱动当前页位移 / 缩放与上一页预览
        var backProgress by remember { mutableFloatStateOf(0f) }
        var backPreview by remember { mutableStateOf<AppDestination?>(null) }
        var backResetJob by remember { mutableStateOf<Job?>(null) }
        val settleScope = rememberCoroutineScope()
        val predictiveBackEnabled = themeState.predictiveBack
        val canPredictiveBack = predictiveBackEnabled && canNavigateBack && !settingsSearchOpen

        PredictiveBackHandler(enabled = canPredictiveBack) { progress ->
            backResetJob?.cancel()
            backResetJob = null
            backPreview = when (destination) {
                is AppDestination.Chat -> AppDestination.Tab(AppTab.Messages.ordinal)
                is AppDestination.SettingsSub -> AppDestination.Tab(AppTab.Settings.ordinal)
                is AppDestination.Tab -> AppDestination.Tab(AppTab.Messages.ordinal)
            }
            var completed = false
            try {
                progress.collect { event ->
                    backProgress = event.progress.coerceIn(0f, 1f)
                }
                completed = true
                navigateBack()
            } finally {
                if (completed) {
                    backPreview = null
                    backProgress = 0f
                } else {
                    // 中途取消：上一页仍垫在下面，等当前页回弹到位再收起预览
                    val from = backProgress
                    backResetJob = settleScope.launch {
                        animate(
                            initialValue = from,
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = LuminaTokens.Motion.Medium,
                                easing = FastOutSlowInEasing,
                            ),
                        ) { value, _ -> backProgress = value }
                        backPreview = null
                        backResetJob = null
                    }
                }
            }
        }

        // 关闭预测性返回时使用普通返回（含设置搜索态等由页面内部自行接管的情况）
        BackHandler(enabled = !predictiveBackEnabled && canNavigateBack) { navigateBack() }

        val closeSettingsSubpage = { settingsPageName = SettingsPage.Main.name }
        val destinationContent: @Composable (AppDestination) -> Unit = { dest ->
            DestinationContent(
                dest = dest,
                messagesBackdrop = messagesBackdrop,
                settingsBackdrop = settingsBackdrop,
                settingsSubBackdrop = settingsSubBackdrop,
                chatBackdrop = chatBackdrop,
                themeState = themeState,
                settingsListState = settingsListState,
                onOpenSession = { openSessionId = it },
                onOpenSettingsPage = { settingsPageName = it.name },
                onBackFromSubpage = closeSettingsSubpage,
                onSearchActiveChange = { settingsSearchActive = it },
                onBackFromChat = { openSessionId = null },
            )
        }

        Scaffold(
            containerColor = MiuixTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { _ ->
            // 页面转场期间新旧两页都会短暂半透明；根布局必须铺一层不透明主题底色，
            // 否则会露出 Activity 窗口底色（应用内深色 + 系统浅色时就是白闪）
            Box(modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                val previewDestination = backPreview
                if (previewDestination != null) {
                    // 上一页预览：随返回进度从略微缩小 / 半透明恢复到全尺寸
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = backProgress
                                val s = 0.94f + 0.06f * p
                                scaleX = s
                                scaleY = s
                                alpha = 0.65f + 0.35f * p
                            },
                    ) {
                        destinationContent(previewDestination)
                    }
                    // 上一页上的轻微压暗遮罩，随进度淡出
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.18f * (1f - backProgress) }
                            .background(Color.Black),
                    )
                }

                // 当前页：预测性返回中跟手右移 + 轻微缩小 + 圆角裁切
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = backProgress.coerceIn(0f, 1f)
                            if (p > 0.001f) {
                                translationX = p * size.width * 0.28f
                                val s = 1f - 0.04f * p
                                scaleX = s
                                scaleY = s
                                shape = RoundedCornerShape(26.dp * p)
                                clip = true
                            } else {
                                translationX = 0f
                                scaleX = 1f
                                scaleY = 1f
                                clip = false
                            }
                        },
                ) {
                    AnimatedContent(
                        targetState = destination,
                        modifier = Modifier.fillMaxSize(),
                        contentKey = { it.key },
                        transitionSpec = {
                            val from = initialState
                            val to = targetState
                            when {
                                // 一级 Tab 切换：跟手方向的轻微横移 + 淡入 + 极轻缩放
                                from is AppDestination.Tab && to is AppDestination.Tab -> {
                                    val direction = to.tab - from.tab
                                    val enterOffset: (Int) -> Int = { width ->
                                        if (direction >= 0) width / 14 else -width / 14
                                    }
                                    val exitOffset: (Int) -> Int = { width ->
                                        if (direction >= 0) -width / 28 else width / 28
                                    }
                                    (
                                        slideInHorizontally(
                                            animationSpec = tween(
                                                durationMillis = LuminaTokens.Motion.Medium,
                                                easing = FastOutSlowInEasing,
                                            ),
                                            initialOffsetX = enterOffset,
                                        ) +
                                            fadeIn(
                                                animationSpec = tween(
                                                    durationMillis = LuminaTokens.Motion.Medium,
                                                    easing = LinearOutSlowInEasing,
                                                ),
                                            ) +
                                            scaleIn(
                                                initialScale = 0.988f,
                                                animationSpec = tween(
                                                    durationMillis = LuminaTokens.Motion.Medium + 40,
                                                    easing = FastOutSlowInEasing,
                                                ),
                                            )
                                        ).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = tween(
                                                durationMillis = LuminaTokens.Motion.Fast,
                                                easing = FastOutSlowInEasing,
                                            ),
                                            targetOffsetX = exitOffset,
                                        ) + fadeOut(
                                            animationSpec = tween(durationMillis = LuminaTokens.Motion.Fast),
                                        ),
                                    )
                                }

                                // 进入二级页：新页面从右侧约 22% 处柔和推入，旧页面轻微左移视差
                                to.depth > from.depth -> {
                                    (
                                        slideInHorizontally(
                                            animationSpec = tween(
                                                durationMillis = LuminaTokens.Motion.Slow,
                                                easing = FastOutSlowInEasing,
                                            ),
                                            initialOffsetX = { width -> (width * 0.22f).toInt() },
                                        ) +
                                            fadeIn(
                                                animationSpec = tween(
                                                    durationMillis = LuminaTokens.Motion.Slow - 80,
                                                    delayMillis = 20,
                                                    easing = LinearOutSlowInEasing,
                                                ),
                                            )
                                        ).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = tween(
                                                durationMillis = LuminaTokens.Motion.Medium + 20,
                                                easing = FastOutSlowInEasing,
                                            ),
                                            targetOffsetX = { width -> -(width * 0.06f).toInt() },
                                        ) + fadeOut(
                                            animationSpec = tween(durationMillis = LuminaTokens.Motion.Fast),
                                        ),
                                    )
                                }

                                // 返回上一级：当前页向右滑出，下层页面从左侧轻微回位 + 淡入
                                to.depth < from.depth -> {
                                    (
                                        slideInHorizontally(
                                            animationSpec = tween(
                                                durationMillis = LuminaTokens.Motion.Slow,
                                                easing = FastOutSlowInEasing,
                                            ),
                                            initialOffsetX = { width -> -(width * 0.08f).toInt() },
                                        ) +
                                            fadeIn(
                                                animationSpec = tween(
                                                    durationMillis = LuminaTokens.Motion.Medium,
                                                    delayMillis = 20,
                                                    easing = LinearOutSlowInEasing,
                                                ),
                                            )
                                        ).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = tween(
                                                durationMillis = LuminaTokens.Motion.Slow - 20,
                                                easing = FastOutSlowInEasing,
                                            ),
                                            targetOffsetX = { width -> (width * 0.24f).toInt() },
                                        ) + fadeOut(
                                            animationSpec = tween(durationMillis = LuminaTokens.Motion.Medium - 40),
                                        ),
                                    )
                                }

                                else -> fadeIn(tween(LuminaTokens.Motion.Medium))
                                    .togetherWith(fadeOut(tween(LuminaTokens.Motion.Fast)))
                            }
                        },
                        label = "page-transition",
                    ) { dest ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            destinationContent(dest)
                        }
                    }
                }

                // 底部玻璃导航：浮在采样层之上（GlassPage 已把页面内容与壁纸录进对应背板）
                // 设置搜索激活或进入二级页时平滑淡出下移；预测性返回预览上一级页面时随预览显示
                val barIndex = (previewDestination as? AppDestination.Tab)?.tab ?: selectedTab
                val bottomBarVisible = previewDestination != null ||
                    (destination is AppDestination.Tab && !settingsSearchOpen)
                AnimatedVisibility(
                    visible = bottomBarVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(durationMillis = LuminaTokens.Motion.Medium, easing = LinearOutSlowInEasing)) +
                        slideInVertically(
                            animationSpec = tween(
                                durationMillis = LuminaTokens.Motion.Slow - 40,
                                easing = FastOutSlowInEasing,
                            ),
                            initialOffsetY = { height -> height / 2 },
                        ),
                    exit = fadeOut(tween(durationMillis = LuminaTokens.Motion.Fast)) +
                        slideOutVertically(
                            animationSpec = tween(
                                durationMillis = LuminaTokens.Motion.Fast + 20,
                                easing = FastOutSlowInEasing,
                            ),
                            targetOffsetY = { height -> height / 3 },
                        ),
                ) {
                    if (bottomBarVisible) {
                        val activeBackdrop = if (barIndex == AppTab.Messages.ordinal) {
                            messagesBackdrop
                        } else {
                            settingsBackdrop
                        }
                        LuminaBottomBar(
                            backdrop = activeBackdrop,
                            items = tabs.map { LuminaNavItem(label = it.label, icon = it.icon) },
                            selectedIndex = barIndex,
                            onSelect = { index ->
                                selectedTab = index
                                settingsSearchActive = false
                                if (index == AppTab.Settings.ordinal) {
                                    settingsPageName = SettingsPage.Main.name
                                }
                            },
                        )
                    }
                }

                val updateBackdrop = when (destination) {
                    is AppDestination.Chat -> chatBackdrop
                    is AppDestination.SettingsSub -> settingsSubBackdrop
                    is AppDestination.Tab -> if (destination.tab == AppTab.Messages.ordinal) {
                        messagesBackdrop
                    } else {
                        settingsBackdrop
                    }
                }
                UpdateDialogHost(
                    backdrop = updateBackdrop,
                    suppressDownloadDialog = destination is AppDestination.SettingsSub &&
                        destination.page == SettingsPage.Update,
                )
            }
        }
    }
}

/**
 * 导航目的地 → 页面内容。既用于 AnimatedContent 当前页，也用于预测性返回时垫在下层的上一页预览。
 * 预览与当前页始终使用不同背板（页面 / 二级页 / 会话页各一块），不会互相覆盖采样结果。
 */
@Composable
private fun DestinationContent(
    dest: AppDestination,
    messagesBackdrop: LayerBackdrop,
    settingsBackdrop: LayerBackdrop,
    settingsSubBackdrop: LayerBackdrop,
    chatBackdrop: LayerBackdrop,
    themeState: AppThemeState,
    settingsListState: LazyListState,
    onOpenSession: (String) -> Unit,
    onOpenSettingsPage: (SettingsPage) -> Unit,
    onBackFromSubpage: () -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onBackFromChat: () -> Unit,
) {
    when (dest) {
        is AppDestination.Chat -> ChatScreen(
            sessionId = dest.sessionId,
            backdrop = chatBackdrop,
            onBack = onBackFromChat,
        )

        is AppDestination.SettingsSub -> when (dest.page) {
            SettingsPage.Profile -> ProfileScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.Personalization -> PersonalizationScreen(
                backdrop = settingsSubBackdrop,
                themeState = themeState,
                onBack = onBackFromSubpage,
            )

            SettingsPage.ModelService -> ModelServiceScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.McpServers -> McpServersScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.RolePrompts -> RolePromptsScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.Chat -> ChatSettingsScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
                onOpenModelService = { onOpenSettingsPage(SettingsPage.ModelService) },
            )

            SettingsPage.Proactive -> ProactiveSettingsScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.LiveNotification -> LiveNotificationScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.Update -> UpdateScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.Feedback -> FeedbackScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.AppDetail -> AppDetailScreen(
                backdrop = settingsSubBackdrop,
                onBack = onBackFromSubpage,
            )

            SettingsPage.Main -> Unit
        }

        is AppDestination.Tab -> when (dest.tab) {
            AppTab.Messages.ordinal -> MessagesScreen(
                backdrop = messagesBackdrop,
                onOpenSession = onOpenSession,
            )

            else -> SettingsScreen(
                backdrop = settingsBackdrop,
                themeState = themeState,
                listState = settingsListState,
                onOpenPage = onOpenSettingsPage,
                onSearchActiveChange = onSearchActiveChange,
            )
        }
    }
}