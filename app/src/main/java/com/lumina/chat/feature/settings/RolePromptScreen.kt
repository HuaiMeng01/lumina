package com.lumina.chat.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaConfirmDialog
import com.lumina.chat.core.designsystem.component.LuminaGlassFab
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.model.MAX_ROLE_COGNITION_LENGTH
import com.lumina.chat.data.model.MAX_ROLE_PROMPT_NAME_LENGTH
import com.lumina.chat.data.model.MAX_ROLE_PROMPT_TEXT_LENGTH
import com.lumina.chat.data.model.RolePrompt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 角色提示词设置页（二级页）：列表 + 新建/编辑同页切换。
 * 新建对话时可在消息页的「新建对话」弹窗里选择这里保存的提示词。
 */
@Composable
fun RolePromptsScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val repository = AppGraph.rolePromptRepository
    val prompts by repository.prompts.collectAsState()
    var editorId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }

    val editing = if (creating) null else repository.find(editorId)
    val editorOpen = creating || (editorId != null && editing != null)

    if (editorOpen) {
        val closeEditor = {
            creating = false
            editorId = null
        }
        BackHandler(onBack = closeEditor)
        RolePromptEditorScreen(
            existing = editing,
            backdrop = backdrop,
            onBack = closeEditor,
            onSaved = closeEditor,
            onDeleted = closeEditor,
        )
    } else {
        RolePromptsListScreen(
            prompts = prompts,
            backdrop = backdrop,
            onBack = onBack,
            onCreate = {
                editorId = null
                creating = true
            },
            onEdit = { id ->
                creating = false
                editorId = id
            },
        )
    }
}

@Composable
private fun RolePromptsListScreen(
    prompts: List<RolePrompt>,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val haptics = LocalLuminaHaptics.current

    GlassPage(
        title = SettingsPage.RolePrompts.title,
        subtitle = SettingsPage.RolePrompts.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
        floatingActionButton = {
            LuminaGlassFab(
                onClick = onCreate,
                backdrop = backdrop,
                icon = MiuixIcons.Add,
                contentDescription = "新建提示词",
            )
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
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (prompts.isEmpty()) {
                item(key = "empty") {
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "还没有角色提示词",
                                style = MiuixTheme.textStyles.title3,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                            Text(
                                text = "创建后，在新建对话时即可选用。",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
                            Button(
                                onClick = {
                                    haptics.click()
                                    onCreate()
                                },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(text = "新建提示词", style = MiuixTheme.textStyles.button)
                            }
                        }
                    }
                }
            } else {
                items(items = prompts, key = { it.id }) { prompt ->
                    val preview = prompt.prompt.replace('\n', ' ').trim().take(48)
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(
                            horizontal = LuminaTokens.Spacing.card,
                            vertical = 6.dp,
                        ),
                    ) {
                        LuminaListRow(
                            title = prompt.name,
                            subtitle = "$preview${if (prompt.prompt.length > 48) "…" else ""}",
                            value = if (prompt.useProfileCognition) "沿用我的信息" else "单独填写",
                            showChevron = true,
                            onClick = { onEdit(prompt.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RolePromptEditorScreen(
    existing: RolePrompt?,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val repository = AppGraph.rolePromptRepository
    val profile by AppGraph.profileRepository.profile.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val haptics = LocalLuminaHaptics.current

    val nameState = rememberTextFieldState(existing?.name.orEmpty())
    val promptState = rememberTextFieldState(existing?.prompt.orEmpty())
    val customState = rememberTextFieldState(existing?.customCognition.orEmpty())
    var useProfile by rememberSaveable { mutableStateOf(existing?.useProfileCognition ?: true) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }

    val name = nameState.text.toString().trim()
    val promptText = promptState.text.toString().trim()
    val customText = customState.text.toString().trim()

    val nameError = when {
        name.isEmpty() -> "请填写名称"
        name.length > MAX_ROLE_PROMPT_NAME_LENGTH -> "名称最多 $MAX_ROLE_PROMPT_NAME_LENGTH 个字"
        else -> null
    }
    val promptError = when {
        promptText.isEmpty() -> "请填写角色提示词"
        promptText.length > MAX_ROLE_PROMPT_TEXT_LENGTH -> "角色提示词最多 $MAX_ROLE_PROMPT_TEXT_LENGTH 个字"
        else -> null
    }
    val customError = when {
        useProfile -> null
        customText.isEmpty() -> "请填写对角色的用户认知"
        customText.length > MAX_ROLE_COGNITION_LENGTH -> "最多 $MAX_ROLE_COGNITION_LENGTH 个字"
        else -> null
    }

    val submit = {
        attempted = true
        if (nameError == null && promptError == null && customError == null) {
            if (existing == null) {
                repository.create(
                    name = name,
                    prompt = promptText,
                    useProfileCognition = useProfile,
                    customCognition = customText,
                )
            } else {
                repository.update(
                    id = existing.id,
                    name = name,
                    prompt = promptText,
                    useProfileCognition = useProfile,
                    customCognition = customText,
                )
            }
            onSaved()
        }
    }

    GlassPage(
        title = if (existing == null) "新建提示词" else "编辑提示词",
        subtitle = SettingsPage.RolePrompts.subtitle,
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
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .imePadding(),
            contentPadding = PaddingValues(
                start = LuminaTokens.Spacing.page,
                end = LuminaTokens.Spacing.page,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "role_title") {
                SmallTitle(text = "角色设定")
            }

            item(key = "role_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.card),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TextField(
                            state = nameState,
                            modifier = Modifier.fillMaxWidth(),
                            label = "名称",
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = if (attempted && nameError != null) {
                                nameError
                            } else {
                                "${name.length}/$MAX_ROLE_PROMPT_NAME_LENGTH"
                            },
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (attempted && nameError != null) {
                                LuminaTokens.Tint.Red
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.lg))
                        TextField(
                            state = promptState,
                            modifier = Modifier.fillMaxWidth(),
                            label = "角色提示词",
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.MultiLine(
                                minHeightInLines = 7,
                                maxHeightInLines = 12,
                            ),
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = if (attempted && promptError != null) {
                                promptError
                            } else {
                                "${promptText.length}/${MAX_ROLE_PROMPT_TEXT_LENGTH}"
                            },
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (attempted && promptError != null) {
                                LuminaTokens.Tint.Red
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            item(key = "cognition_title") {
                SmallTitle(text = "对角色的用户认知")
            }

            item(key = "cognition_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.card),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LuminaSwitchRow(
                            title = "沿用我的信息",
                            summary = "沿用「我的信息」中的资料",
                            checked = useProfile,
                            onCheckedChange = { useProfile = it },
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                        if (useProfile) {
                            Text(
                                text = "将使用：${profile.nickname} · ${profile.gender} · ${profile.country}",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        } else {
                            TextField(
                                state = customState,
                                modifier = Modifier.fillMaxWidth(),
                                label = "对角色的用户认知",
                                useLabelAsPlaceholder = true,
                                textStyle = MiuixTheme.textStyles.body1,
                                lineLimits = TextFieldLineLimits.MultiLine(
                                    minHeightInLines = 3,
                                    maxHeightInLines = 7,
                                ),
                            )
                            Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                            Text(
                                text = if (attempted && customError != null) {
                                    customError
                                } else {
                                    "${customText.length}/${MAX_ROLE_COGNITION_LENGTH} · 例如：我叫小林，是你的高中同桌"
                                },
                                style = MiuixTheme.textStyles.footnote2,
                                color = if (attempted && customError != null) {
                                    LuminaTokens.Tint.Red
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }

            item(key = "save") {
                Button(
                    onClick = {
                        haptics.click()
                        submit()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = if (existing == null) "保存提示词" else "保存修改",
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }

            if (existing != null) {
                item(key = "delete") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(
                            text = "删除提示词",
                            onClick = {
                                haptics.click()
                                showDelete = true
                            },
                        )
                    }
                }
            }
        }
    }

    LuminaConfirmDialog(
        show = showDelete,
        onDismissRequest = { showDelete = false },
        backdrop = backdrop,
        title = "删除提示词",
        summary = "删除「${existing?.name.orEmpty()}」后无法恢复；已创建的会话不受影响。",
        confirmText = "删除",
        destructive = true,
        onConfirm = {
            showDelete = false
            existing?.let { repository.delete(it.id) }
            onDeleted()
        },
    )
}