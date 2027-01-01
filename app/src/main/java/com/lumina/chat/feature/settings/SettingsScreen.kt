package com.lumina.chat.feature.settings

import com.lumina.chat.core.designsystem.theme.label
import com.lumina.chat.data.label
import com.lumina.chat.core.i18n.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumina.chat.BuildConfig
import com.lumina.chat.core.designsystem.component.LuminaAvatar
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaGlassIconButton
import com.lumina.chat.core.designsystem.component.LuminaGlassSearchField
import com.lumina.chat.core.designsystem.component.LuminaGlassSearchLayer
import com.lumina.chat.core.designsystem.component.LuminaIconTile
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaScrollHeaderPage
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.designsystem.theme.AppThemeState
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.model.UserProfile
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.ContactsCircle
import top.yukonga.miuix.kmp.icon.extended.Create
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * 设置页（HyperOS 风格）：大标题 + 搜索框 + 个人资料卡 + 分组卡片。
 *
 * 搜索交互对齐 HyperOS 设置：
 * - 默认态大标题「设置」、玻璃搜索框与下方设置卡片一起滚动（不再先单独折叠顶栏），
 *   内容滚过后顶部才淡入紧凑标题与 Miuix 原生玻璃渐进模糊带；
 *   点击搜索框后同一枚搜索框平滑上移到页面顶部，
 *   右侧滑出关闭按钮，底层设置页淡出、搜索页淡入并自动聚焦弹出键盘；
 * - 搜索页空关键词时展示「搜索记录」流式胶囊 + 居中「清除搜索记录」；
 * - 历史词来自 [AppGraph.searchHistoryRepository]（SharedPreferences 持久化），点击历史词即搜索；
 * - 输入关键词后展示同一份 [SettingsCatalog] 的搜索结果，结果点击 / 键盘搜索 / 关闭时写入历史。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    backdrop: LayerBackdrop,
    themeState: AppThemeState,
    listState: LazyListState,
    onOpenPage: (SettingsPage) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val profile by AppGraph.profileRepository.profile.collectAsState()
    val history by AppGraph.searchHistoryRepository.history.collectAsState()
    val chatConfig by AppGraph.aiSettingsRepository.config.collectAsState()
    val rolePrompts by AppGraph.rolePromptRepository.prompts.collectAsState()
    val mcpServers by AppGraph.mcpServerRepository.servers.collectAsState()
    val liveNotificationsEnabled by AppGraph.liveNotificationController.enabled.collectAsState()
    val proactiveSettings by AppGraph.proactiveRepository.settings.collectAsState()
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString()
    val results = SettingsCatalog.search(query, context)
    val haptics = LocalLuminaHaptics.current
    val glassSpec = LocalLuminaGlassSpec.current
    val searchScrollState = rememberScrollState()

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var inlineRect by remember { mutableStateOf(Rect.Zero) }
    var inlineRestTopPx by remember { mutableFloatStateOf(0f) }

    // SoftGlass 采样：设置数据 / 主题变化时重录；列表滚动由 mustRecord 按像素检测
    val settingsSoftRecordKey = remember(
        profile,
        chatConfig,
        rolePrompts,
        mcpServers,
        liveNotificationsEnabled,
        proactiveSettings,
        glassSpec,
    ) { Any() }
    val settingsScrollSnapshot = remember { intArrayOf(Int.MIN_VALUE, Int.MIN_VALUE) }
    val settingsSoftMustRecord: () -> Boolean = remember(listState) {
        {
            val index = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            if (index != settingsScrollSnapshot[0] || offset != settingsScrollSnapshot[1]) {
                settingsScrollSnapshot[0] = index
                settingsScrollSnapshot[1] = offset
                true
            } else {
                false
            }
        }
    }
    val searchSoftRecordKey = remember(query, history, glassSpec) { Any() }
    val searchScrollSnapshot = remember { intArrayOf(Int.MIN_VALUE) }
    val searchSoftMustRecord: () -> Boolean = remember(searchScrollState) {
        {
            val value = searchScrollState.value
            if (value != searchScrollSnapshot[0]) {
                searchScrollSnapshot[0] = value
                true
            } else {
                false
            }
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (searchActive) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "settings-search-morph",
    )
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val fieldInteraction = remember { MutableInteractionSource() }
    val overlayInteraction = remember { MutableInteractionSource() }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val pagePaddingPx = with(density) { LuminaTokens.Spacing.page.toPx() }
    val activeYpx = with(density) { (statusTop + 12.dp).toPx() }
    val fallbackYpx = with(density) { (statusTop + 88.dp).toPx() }
    val fallbackHeightPx = with(density) { LuminaTokens.Size.SearchFieldHeight.toPx() }
    val fallbackWidthPx = (rootSize.width - pagePaddingPx * 2f).coerceAtLeast(0f)
    // 吸顶位置：紧凑玻璃顶栏（Miuix CollapsedHeight 52dp）下方留 12dp 间距
    val pinnedSearchTopPx = with(density) { (statusTop + LuminaTokens.Size.TopBarCollapsed).toPx() }
    val largeTitleFadeDistancePx = with(density) { 20.dp.toPx() }
    val compactBarStartPx = largeTitleFadeDistancePx
    val titleFadeDistancePx = with(density) { 24.dp.toPx() }
    val closeSizePx = with(density) { LuminaTokens.Size.CloseButton.toPx() }
    val closeGapPx = with(density) { 10.dp.toPx() }
    val targetWidthPx = (rootSize.width - pagePaddingPx * 2f - closeSizePx - closeGapPx)
        .coerceAtLeast(0f)

    fun scrolledPx(): Float = if (listState.firstVisibleItemIndex > 0) {
        Float.MAX_VALUE / 2f
    } else {
        listState.firstVisibleItemScrollOffset.toFloat()
    }

    fun currentInlineTopPx(): Float {
        val rest = inlineRestTopPx
        if (rest <= 0f) return fallbackYpx
        return maxOf(pinnedSearchTopPx, rest - scrolledPx())
    }

    val largeTitleAlpha: () -> Float = {
        val raw = if (listState.firstVisibleItemIndex > 0) {
            1f
        } else {
            (listState.firstVisibleItemScrollOffset.toFloat() / largeTitleFadeDistancePx).coerceIn(0f, 1f)
        }
        1f - raw * raw * (3f - 2f * raw)
    }
    val showCompactBar by remember(listState, compactBarStartPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
                listState.firstVisibleItemScrollOffset > compactBarStartPx
        }
    }
    val compactTitleAlpha: () -> Float = {
        val scrolled = if (listState.firstVisibleItemIndex > 0) {
            compactBarStartPx + titleFadeDistancePx
        } else {
            listState.firstVisibleItemScrollOffset.toFloat()
        }
        val raw = ((scrolled - compactBarStartPx) / titleFadeDistancePx).coerceIn(0f, 1f)
        raw * raw * (3f - 2f * raw)
    }

    val finishSearch: () -> Unit = {
        val term = searchState.text.toString().trim()
        if (term.isNotEmpty()) AppGraph.searchHistoryRepository.add(term)
        searchState.clearText()
        searchActive = false
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    BackHandler(enabled = searchActive) { finishSearch() }

    LaunchedEffect(searchActive) {
        onSearchActiveChange(searchActive)
        if (searchActive) {
            delay(180)
            focusRequester.requestFocus()
            delay(160)
            keyboardController?.show()
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onSearchActiveChange(false) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootSize = coords.size
                rootOrigin = coords.positionInRoot()
            },
    ) {
        // ① 普通设置页：搜索激活时淡出并保留布局，保证搜索框起点/终点坐标连续
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - progress },
        ) {
            LuminaScrollHeaderPage(
                title = SettingsPage.Main.title,
                titleAlpha = compactTitleAlpha,
                backdrop = backdrop,
                isContentScrolled = showCompactBar,
                softRecordKey = settingsSoftRecordKey,
                softMustRecord = settingsSoftMustRecord,
                overlay = { softBackdrop ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LuminaTokens.Spacing.page)
                            .offset {
                                IntOffset(0, currentInlineTopPx().roundToInt())
                            },
                    ) {
                        LuminaGlassSearchField(
                            state = searchState,
                            backdrop = backdrop,
                            softBackdrop = softBackdrop,
                            placeholder = tr("搜索设置"),
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        // 点击入口只负责触发位移动画，真正的 Miuix TextField 在顶层浮层里聚焦输入
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    haptics.click()
                                    searchActive = true
                                },
                        )
                    }
                },
            ) { padding ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = LuminaTokens.Spacing.page,
                        end = LuminaTokens.Spacing.page,
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.lg),
                ) {
                    item(key = "settings_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = LuminaTokens.Spacing.xxl),
                        ) {
                            Text(
                                text = SettingsPage.Main.title,
                                style = MiuixTheme.textStyles.title1,
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(
                                        start = LuminaTokens.Spacing.xs,
                                        bottom = LuminaTokens.Spacing.xxl,
                                    )
                                    .graphicsLayer { alpha = largeTitleAlpha() },
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(LuminaTokens.Size.SearchFieldHeight)
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInRoot()
                                        val x = pos.x - rootOrigin.x
                                        val y = pos.y - rootOrigin.y
                                        inlineRect = Rect(
                                            left = x,
                                            top = y,
                                            right = x + coords.size.width,
                                            bottom = y + coords.size.height,
                                        )
                                        // 列表滚动时也能反推静止位置：rest = 当前 y + 已滚动距离
                                        if (listState.firstVisibleItemIndex == 0) {
                                            inlineRestTopPx = y + listState.firstVisibleItemScrollOffset
                                        }
                                    },
                            )
                        }
                    }
                    SettingsCatalog.sections.forEach { section ->
                        val firstId = section.itemIds.first()
                        if (section.title != null) {
                            item(key = "title_$firstId") {
                                SmallTitle(text = section.title)
                            }
                        }
                        item(key = "card_$firstId") {
                            LuminaCard(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                            ) {
                                section.itemIds.forEachIndexed { index, id ->
                                    val item = SettingsCatalog.item(id)
                                    if (id == SettingsCatalog.ID_PROFILE) {
                                        ProfileRow(
                                            profile = profile,
                                            onClick = { onOpenPage(SettingsPage.Profile) },
                                        )
                                    } else {
                                        EntryRow(
                                            item = item,
                                            value = entryValue(
                                                id = id,
                                                themeState = themeState,
                                                chatSummary = chatConfig.provider.label,
                                                rolePromptCount = rolePrompts.size,
                                                mcpServerCount = mcpServers.size,
                                                liveNotificationsEnabled = liveNotificationsEnabled,
                                                proactiveSummary = when {
                                                    !proactiveSettings.enabled -> tr("已关闭")
                                                    proactiveSettings.enabledSessionIds.isEmpty() -> tr("未选会话")
                                                    else -> tr("%1\$d 个会话", proactiveSettings.enabledSessionIds.size)
                                                },
                                            ),
                                            onClick = { openItem(item, onOpenPage) },
                                        )
                                    }
                                    if (index < section.itemIds.lastIndex) {
                                        Spacer(Modifier.height(2.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ② 搜索页内容层 + 顶层悬浮玻璃控件：搜索页自带独立采样层，玻璃搜索框 / 关闭按钮实时折射壁纸与滚动内容
        if (searchActive || progress > 0.001f) {
            LuminaGlassSearchLayer(
                alpha = progress,
                softRecordKey = searchSoftRecordKey,
                softMustRecord = searchSoftMustRecord,
                content = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                enabled = searchActive,
                                interactionSource = overlayInteraction,
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        SearchBody(
                            query = query,
                            results = results,
                            history = history,
                            contentTop = statusTop + 12.dp + LuminaTokens.Size.SearchFieldHeight + 20.dp,
                            scrollState = searchScrollState,
                            onPickHistory = { term ->
                                AppGraph.searchHistoryRepository.add(term)
                                searchState.setTextAndPlaceCursorAtEnd(term)
                                focusRequester.requestFocus()
                            },
                            onClearHistory = {
                                AppGraph.searchHistoryRepository.clear()
                            },
                            onOpenItem = { item ->
                                val term = query.trim()
                                if (term.isNotEmpty()) AppGraph.searchHistoryRepository.add(term)
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                openItem(item, onOpenPage)
                            },
                        )
                    }
                },
            ) { searchBackdrop, searchSoftBackdrop ->
                // 起点来自当前列表内的搜索框位置（滚动后点击也保持连续）
                val startLeft = if (inlineRect.width > 0f) inlineRect.left else pagePaddingPx
                val startTop = if (inlineRestTopPx > 0f) currentInlineTopPx() else fallbackYpx
                val startWidth = if (inlineRect.width > 0f) inlineRect.width else fallbackWidthPx
                val fieldHeightPx = if (inlineRect.height > 0f) inlineRect.height else fallbackHeightPx
                val animatedLeft = startLeft + (pagePaddingPx - startLeft) * progress
                val animatedTop = startTop + (activeYpx - startTop) * progress
                val animatedWidth = (startWidth + (targetWidthPx - startWidth) * progress)
                    .coerceAtLeast(0f)

                // ③ 顶层形变玻璃搜索框：同一枚组件从列表内位置位移 + 收窄到顶部，激活态仍保持玻璃材质
                LuminaGlassSearchField(
                    state = searchState,
                    backdrop = searchBackdrop,
                    softBackdrop = searchSoftBackdrop,
                    placeholder = tr("搜索设置"),
                    interactionSource = fieldInteraction,
                    onKeyboardAction = {
                        val term = searchState.text.toString().trim()
                        if (term.isNotEmpty()) AppGraph.searchHistoryRepository.add(term)
                    },
                    modifier = Modifier
                        .offset { IntOffset(animatedLeft.roundToInt(), animatedTop.roundToInt()) }
                        .width(with(density) { animatedWidth.toDp() }),
                    fieldModifier = Modifier.focusRequester(focusRequester),
                )

                // ④ 关闭按钮：与搜索框同源的圆形玻璃按钮，从右侧滑入
                val slideOffset = (1f - progress) * (closeSizePx + closeGapPx)
                val closeLeft = rootSize.width - pagePaddingPx - closeSizePx + slideOffset
                val closeTop = activeYpx + (fieldHeightPx - closeSizePx) / 2f
                LuminaGlassIconButton(
                    onClick = { finishSearch() },
                    icon = MiuixIcons.Close,
                    contentDescription = tr("关闭搜索"),
                    backdrop = searchBackdrop,
                    size = LuminaTokens.Size.CloseButton,
                    modifier = Modifier.offset {
                        IntOffset(closeLeft.roundToInt(), closeTop.roundToInt())
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchBody(
    query: String,
    results: List<SettingItem>,
    history: List<String>,
    contentTop: androidx.compose.ui.unit.Dp,
    scrollState: ScrollState,
    onPickHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenItem: (SettingItem) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(scrollState)
            .padding(top = contentTop)
            .padding(horizontal = LuminaTokens.Spacing.page),
    ) {
        if (query.isBlank()) {
            Text(
                text = tr("搜索记录"),
                style = MiuixTheme.textStyles.body1,
                color = colors.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = LuminaTokens.Spacing.xs, bottom = LuminaTokens.Spacing.md),
            )
            if (history.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    history.forEach { term ->
                        HistoryChip(term = term, onClick = { onPickHistory(term) })
                    }
                }
                Spacer(Modifier.height(32.dp))
                TextButton(
                    text = tr("清除搜索记录"),
                    onClick = {
                        haptics.click()
                        onClearHistory()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        } else if (results.isEmpty()) {
            Spacer(Modifier.height(LuminaTokens.Spacing.sm))
            EmptySearchCard(query)
        } else {
            SmallTitle(
                text = tr("搜索结果 · %1\$d", results.size),
                insideMargin = PaddingValues(start = 4.dp, top = 4.dp, bottom = 4.dp),
            )
            LuminaCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
            ) {
                results.forEachIndexed { index, item ->
                    SearchResultRow(
                        item = item,
                        query = query,
                        onClick = { onOpenItem(item) },
                    )
                    if (index < results.lastIndex) {
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HistoryChip(
    term: String,
    onClick: () -> Unit,
) {
    LuminaCard(
        onClick = onClick,
        cornerRadius = LuminaTokens.Radius.card,
        insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.xl, vertical = 11.dp),
    ) {
        Text(
            text = term,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

private fun openItem(item: SettingItem, onOpenPage: (SettingsPage) -> Unit) {
    val target = item.targetPage ?: item.page
    if (target != SettingsPage.Main) onOpenPage(target)
}

/** 主页面入口右侧当前的动态值（固定值在目录说明里，这里只放会变化的摘要） */
@Composable
private fun entryValue(
    id: String,
    themeState: AppThemeState,
    chatSummary: String,
    rolePromptCount: Int,
    mcpServerCount: Int,
    liveNotificationsEnabled: Boolean,
    proactiveSummary: String?,
): String? = when (id) {
    SettingsCatalog.ID_PERSONALIZATION -> if (themeState.autoDarkMode) tr("跟随系统") else themeState.mode.label
    SettingsCatalog.ID_MODEL_SERVICE -> chatSummary
    SettingsCatalog.ID_MCP_SERVERS -> if (mcpServerCount > 0) tr("%1\$d 个", mcpServerCount) else tr("未添加")
    SettingsCatalog.ID_ROLE_PROMPTS -> if (rolePromptCount > 0) tr("%1\$d 个", rolePromptCount) else tr("未创建")
    SettingsCatalog.ID_PROACTIVE -> proactiveSummary
    SettingsCatalog.ID_LIVE_NOTIFICATION -> if (liveNotificationsEnabled) tr("已开启") else tr("已关闭")
    SettingsCatalog.ID_UPDATE -> BuildConfig.VERSION_NAME
    SettingsCatalog.ID_APP_DETAIL -> BuildConfig.VERSION_NAME
    else -> null
}

@Composable
private fun ProfileRow(
    profile: UserProfile,
    onClick: () -> Unit,
) {
    LuminaListRow(
        title = profile.nickname.ifBlank { tr("未设置") },
        subtitle = tr("账号、头像与个人资料"),
        leading = {
            LuminaAvatar(
                nickname = profile.nickname,
                presetIndex = profile.avatarPreset,
                photoPath = profile.avatarPhotoPath,
                size = LuminaTokens.Size.AvatarProfile,
            )
        },
        showChevron = true,
        onClick = onClick,
    )
}

@Composable
private fun EntryRow(
    item: SettingItem,
    value: String?,
    onClick: () -> Unit,
) {
    LuminaListRow(
        title = item.title,
        value = value,
        leading = {
            LuminaIconTile(
                icon = iconFor(item),
                tint = tintFor(item),
            )
        },
        showChevron = true,
        onClick = onClick,
    )
}

@Composable
private fun SearchResultRow(
    item: SettingItem,
    query: String,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    val highlight = SpanStyle(
        color = colors.primary,
        background = colors.primary.copy(alpha = 0.12f),
    )
    val path = if (item.page == SettingsPage.Main) {
        SettingsPage.Main.title
    } else {
        "${SettingsPage.Main.title} › ${item.page.title}"
    }
    val subtitle = buildString {
        append(path)
        if (item.summary.isNotBlank()) {
            append(" · ")
            append(item.summary)
        }
    }
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        startAction = { LuminaIconTile(icon = iconFor(item), tint = tintFor(item)) },
        endActions = {
            Icon(
                imageVector = MiuixIcons.ChevronForward,
                contentDescription = null,
                tint = colors.onSurfaceVariantActions,
                modifier = Modifier.size(LuminaTokens.Size.Chevron),
            )
        },
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
        onClick = {
            haptics.click()
            onClick()
        },
    ) {
        Text(
            text = highlightMatches(item.title, query, highlight),
            style = MiuixTheme.textStyles.title4,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptySearchCard(query: String) {
    LuminaCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
    ) {
        Text(
            text = tr("没有找到「%1\$s」相关设置", query),
            style = MiuixTheme.textStyles.title4,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.sm))
        Text(
            text = tr("试试「主题」「头像」「版本」等关键词。"),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

private fun iconFor(item: SettingItem): ImageVector {
    item.icon?.let { return it }
    return when (item.page) {
        SettingsPage.Profile -> MiuixIcons.ContactsCircle
        SettingsPage.Personalization -> MiuixIcons.Theme
        SettingsPage.ModelService -> MiuixIcons.Lock
        SettingsPage.McpServers -> MiuixIcons.Link
        SettingsPage.RolePrompts -> MiuixIcons.Create
        SettingsPage.Chat -> MiuixIcons.Messages
        SettingsPage.Proactive -> MiuixIcons.Messages
        SettingsPage.LiveNotification -> MiuixIcons.Update
        SettingsPage.Update -> MiuixIcons.Update
        SettingsPage.Feedback -> MiuixIcons.Messages
        SettingsPage.AppDetail -> MiuixIcons.Info
        SettingsPage.Main -> MiuixIcons.Search
    }
}

private fun tintFor(item: SettingItem): Color {
    if (item.icon != null) return item.iconTint
    return when (item.page) {
        SettingsPage.Profile -> LuminaTokens.Tint.Teal
        SettingsPage.Personalization -> LuminaTokens.Tint.Purple
        SettingsPage.ModelService -> LuminaTokens.Tint.Teal
        SettingsPage.McpServers -> LuminaTokens.Tint.Teal
        SettingsPage.RolePrompts -> LuminaTokens.Tint.Orange
        SettingsPage.Chat -> LuminaTokens.Tint.Blue
        SettingsPage.Proactive -> LuminaTokens.Tint.Purple
        SettingsPage.LiveNotification -> LuminaTokens.Tint.Green
        SettingsPage.Update -> LuminaTokens.Tint.Blue
        SettingsPage.Feedback -> LuminaTokens.Tint.Green
        SettingsPage.AppDetail -> LuminaTokens.Tint.Gray
        SettingsPage.Main -> LuminaTokens.Tint.Blue
    }
}

/** 把标题里命中的搜索词标成主色加粗 */
private fun highlightMatches(text: String, query: String, style: SpanStyle): AnnotatedString {
    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    return buildAnnotatedString {
        append(text)
        tokens.forEach { token ->
            var start = lower.indexOf(token)
            while (start >= 0) {
                addStyle(style, start, start + token.length)
                start = lower.indexOf(token, start + token.length)
            }
        }
    }
}