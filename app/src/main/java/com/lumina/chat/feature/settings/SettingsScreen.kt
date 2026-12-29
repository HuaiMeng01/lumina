package com.lumina.chat.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaAvatar
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaGlassSearchField
import com.lumina.chat.core.designsystem.component.LuminaIconTile
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSearchField
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.designsystem.theme.AppThemeState
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.model.UserProfile
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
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
 * - 默认态搜索框固定在顶栏下方（玻璃材质，内容从下方滚过并被模糊）；
 *   点击后同一枚搜索框平滑上移到页面顶部，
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
    onOpenPage: (SettingsPage) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit = {},
) {
    val profile by AppGraph.profileRepository.profile.collectAsState()
    val history by AppGraph.searchHistoryRepository.history.collectAsState()
    val chatConfig by AppGraph.aiSettingsRepository.config.collectAsState()
    val rolePrompts by AppGraph.rolePromptRepository.prompts.collectAsState()
    val mcpServers by AppGraph.mcpServerRepository.servers.collectAsState()
    val liveNotificationsEnabled by AppGraph.liveNotificationController.enabled.collectAsState()
    val proactiveSettings by AppGraph.proactiveRepository.settings.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString()
    val results = remember(query) { SettingsCatalog.search(query) }
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var inlineRect by remember { mutableStateOf(Rect.Zero) }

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
    val fallbackYpx = with(density) { (statusTop + 120.dp).toPx() }
    val fallbackHeightPx = with(density) { LuminaTokens.Size.SearchFieldHeight.toPx() }
    val fallbackWidthPx = (rootSize.width - pagePaddingPx * 2f).coerceAtLeast(0f)
    val startLeft = if (inlineRect.width > 0f) inlineRect.left else pagePaddingPx
    val startTop = if (inlineRect.height > 0f) inlineRect.top else fallbackYpx
    val startWidth = if (inlineRect.width > 0f) inlineRect.width else fallbackWidthPx
    val fieldHeightPx = if (inlineRect.height > 0f) inlineRect.height else fallbackHeightPx
    val closeSizePx = with(density) { LuminaTokens.Size.CloseButton.toPx() }
    val closeGapPx = with(density) { 10.dp.toPx() }
    val targetWidthPx = (rootSize.width - pagePaddingPx * 2f - closeSizePx - closeGapPx)
        .coerceAtLeast(0f)
    val animatedLeft = startLeft + (pagePaddingPx - startLeft) * progress
    val animatedTop = startTop + (activeYpx - startTop) * progress
    val animatedWidth = (startWidth + (targetWidthPx - startWidth) * progress).coerceAtLeast(0f)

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
            GlassPage(
                title = SettingsPage.Main.title,
                subtitle = SettingsPage.Main.subtitle,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                isContentScrolled = listState.canScrollBackward,
                topContentHeight = LuminaTokens.Size.SettingsSearchBarArea,
                topContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LuminaTokens.Spacing.page, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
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
                                },
                        ) {
                            LuminaGlassSearchField(
                                state = searchState,
                                backdrop = backdrop,
                                placeholder = "搜索设置",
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
                    }
                },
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
                        bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.lg),
                ) {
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
                                                    !proactiveSettings.enabled -> "已关闭"
                                                    proactiveSettings.enabledSessionIds.isEmpty() -> "未选会话"
                                                    else -> "${proactiveSettings.enabledSessionIds.size} 个会话"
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

        // ② 搜索页内容层：淡入覆盖普通设置页
        if (searchActive || progress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress }
                    .background(colors.surface)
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
        }

        // ③ 顶层形变搜索框：同一枚组件从列表内位置位移 + 收窄到顶部
        if (searchActive || progress > 0.001f) {
            LuminaSearchField(
                state = searchState,
                placeholder = "搜索设置",
                interactionSource = fieldInteraction,
                onKeyboardAction = {
                    val term = searchState.text.toString().trim()
                    if (term.isNotEmpty()) AppGraph.searchHistoryRepository.add(term)
                },
                modifier = Modifier
                    .offset { IntOffset(animatedLeft.roundToInt(), animatedTop.roundToInt()) }
                    .width(with(density) { animatedWidth.toDp() })
                    .focusRequester(focusRequester),
            )
        }

        // ④ 关闭按钮：Miuix IconButton 提供按压反馈，外层仅负责圆形底色与定位
        if (searchActive || progress > 0.001f) {
            val closeLeft = rootSize.width - pagePaddingPx - closeSizePx
            val closeTop = activeYpx + (fieldHeightPx - closeSizePx) / 2f
            IconButton(
                onClick = {
                    haptics.click()
                    finishSearch()
                },
                modifier = Modifier
                    .offset { IntOffset(closeLeft.roundToInt(), closeTop.roundToInt()) }
                    .size(LuminaTokens.Size.CloseButton)
                    .graphicsLayer { alpha = progress }
                    .clip(CircleShape)
                    .background(colors.secondaryContainer),
            ) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = "关闭搜索",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp),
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
            .verticalScroll(rememberScrollState())
            .padding(top = contentTop)
            .padding(horizontal = LuminaTokens.Spacing.page),
    ) {
        if (query.isBlank()) {
            Text(
                text = "搜索记录",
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
                    text = "清除搜索记录",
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
                text = "搜索结果 · ${results.size}",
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
private fun entryValue(
    id: String,
    themeState: AppThemeState,
    chatSummary: String,
    rolePromptCount: Int,
    mcpServerCount: Int,
    liveNotificationsEnabled: Boolean,
    proactiveSummary: String?,
): String? = when (id) {
    SettingsCatalog.ID_PERSONALIZATION -> if (themeState.autoDarkMode) "跟随系统" else themeState.mode.label
    SettingsCatalog.ID_MODEL_SERVICE -> chatSummary
    SettingsCatalog.ID_MCP_SERVERS -> if (mcpServerCount > 0) "$mcpServerCount 个" else "未添加"
    SettingsCatalog.ID_ROLE_PROMPTS -> if (rolePromptCount > 0) "$rolePromptCount 个" else "未创建"
    SettingsCatalog.ID_PROACTIVE -> proactiveSummary
    SettingsCatalog.ID_LIVE_NOTIFICATION -> if (liveNotificationsEnabled) "已开启" else "已关闭"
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
        title = profile.nickname,
        subtitle = "账号、头像与个人资料",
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
            text = "没有找到「$query」相关设置",
            style = MiuixTheme.textStyles.title4,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.sm))
        Text(
            text = "试试「主题」「头像」「版本」等关键词。",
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