package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.theme.LocalLuminaGlassSpec
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.model.RolePrompt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

/**
 * 玻璃弹窗：单行文本编辑（昵称 / 邮箱等）。
 * 弹窗本体与按钮走 Miuix GlassDialog，输入框走 Miuix TextField；
 * 每次打开时用 [initialValue] 重置输入内容，关闭动画结束后状态自动丢弃。
 * 传入 [validate] 时，校验不通过会显示错误提示并阻止弹窗关闭。
 */
@Composable
fun LuminaEditDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    label: String,
    initialValue: String,
    confirmText: String = tr("确定"),
    validate: ((String) -> String?)? = null,
    onConfirm: (String) -> Unit,
) {
    val state = rememberTextFieldState(initialValue)
    var errorMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(show) {
        if (show) {
            state.setTextAndPlaceCursorAtEnd(initialValue)
            errorMessage = null
        }
    }
    LaunchedEffect(state.text.toString()) {
        if (errorMessage != null) errorMessage = null
    }
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme
    val hasError = errorMessage != null
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (glassSpec.advanced) backdrop else null,
        title = title,
        material = glassSpec.material,
        stroke = glassSpec.stroke,
    ) {
        Column {
            TextField(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                label = label,
                useLabelAsPlaceholder = true,
                colors = TextFieldDefaults.textFieldColors(
                    borderColor = if (hasError) colors.error else colors.primary,
                ),
                textStyle = MiuixTheme.textStyles.body1,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            if (hasError) {
                Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                Text(
                    text = errorMessage.orEmpty(),
                    style = MiuixTheme.textStyles.body2,
                    color = colors.error,
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md)) {
                GlassDialogButton(
                    onClick = {
                        haptics.click()
                        state.clearText()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = tr("取消"), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        val value = state.text.toString()
                        val error = validate?.invoke(value)
                        if (error != null) {
                            errorMessage = error
                        } else {
                            haptics.click()
                            onConfirm(value)
                            onDismissRequest()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = confirmText, style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

/**
 * 玻璃弹窗：单选列表（性别 / 国家或地区等）。
 * 选项行与单选框使用 Miuix 原生 BasicComponent + RadioButton，不另写选择控件。
 */
@Composable
fun LuminaOptionDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    searchable: Boolean = false,
    searchPlaceholder: String = tr("搜索"),
    emptyText: String = tr("没有匹配项"),
    onSelect: (Int) -> Unit,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme
    val queryState = rememberTextFieldState("")
    val query = if (searchable) queryState.text.toString().trim() else ""
    val scrollState = rememberScrollState()
    val visibleOptions = if (query.isEmpty()) {
        options.withIndex().toList()
    } else {
        options.withIndex().filter { it.value.contains(query, ignoreCase = true) }
    }
    LaunchedEffect(show) {
        if (show && searchable) queryState.clearText()
    }
    LaunchedEffect(show, query) {
        if (show) scrollState.scrollTo(0)
    }
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (glassSpec.advanced) backdrop else null,
        title = title,
        material = glassSpec.material,
        stroke = glassSpec.stroke,
    ) {
        Column(
            modifier = Modifier.heightIn(max = 420.dp),
        ) {
            if (searchable) {
                TextField(
                    state = queryState,
                    modifier = Modifier.fillMaxWidth(),
                    label = searchPlaceholder,
                    useLabelAsPlaceholder = true,
                    colors = TextFieldDefaults.textFieldColors(),
                    textStyle = MiuixTheme.textStyles.body1,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Spacer(Modifier.height(LuminaTokens.Spacing.sm))
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState),
            ) {
                if (visibleOptions.isEmpty()) {
                    Text(
                        text = emptyText,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.padding(vertical = LuminaTokens.Spacing.md),
                    )
                }
                visibleOptions.forEach { (index, option) ->
                    val select = {
                        haptics.toggle()
                        onSelect(index)
                        onDismissRequest()
                    }
                    BasicComponent(
                        title = option,
                        onClick = select,
                        endActions = {
                            RadioButton(
                                selected = index == selectedIndex,
                                onClick = select,
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * 玻璃弹窗：操作列表（会话重命名 / 删除等）。每项用 Miuix BasicComponent，底部为取消按钮。
 */
@Composable
fun LuminaActionDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    actions: List<Pair<String, () -> Unit>>,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (glassSpec.advanced) backdrop else null,
        title = title,
        material = glassSpec.material,
        stroke = glassSpec.stroke,
    ) {
        Column {
            actions.forEach { (label, action) ->
                BasicComponent(
                    title = label,
                    onClick = {
                        haptics.click()
                        onDismissRequest()
                        action()
                    },
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.md))
            GlassDialogButton(
                onClick = {
                    haptics.click()
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = tr("取消"), style = MiuixTheme.textStyles.button)
            }
        }
    }
}

/**
 * 玻璃弹窗：新建对话时选择角色提示词。
 * 第一项固定为「普通对话」（[selectedPromptId] == null）；下方列出设置里保存的角色提示词。
 */
@Composable
fun LuminaNewChatDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    prompts: List<RolePrompt>,
    selectedPromptId: String?,
    onSelect: (String?) -> Unit,
    onConfirm: () -> Unit,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (glassSpec.advanced) backdrop else null,
        title = tr("新建对话"),
        material = glassSpec.material,
        stroke = glassSpec.stroke,
    ) {
        Column {
            Text(
                text = tr("选择本次对话使用的提示词"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(bottom = LuminaTokens.Spacing.sm),
            )
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                val selectNormal = {
                    haptics.toggle()
                    onSelect(null)
                }
                BasicComponent(
                    title = tr("普通对话"),
                    summary = tr("使用 Lumina 默认助手"),
                    onClick = selectNormal,
                    endActions = {
                        RadioButton(
                            selected = selectedPromptId == null,
                            onClick = selectNormal,
                        )
                    },
                )
                prompts.forEach { prompt ->
                    val preview = prompt.prompt.replace('\n', ' ').trim().take(40)
                    val selectPrompt = {
                        haptics.toggle()
                        onSelect(prompt.id)
                    }
                    BasicComponent(
                        title = prompt.name,
                        summary = preview + if (prompt.prompt.length > 40) "…" else "",
                        onClick = selectPrompt,
                        endActions = {
                            RadioButton(
                                selected = selectedPromptId == prompt.id,
                                onClick = selectPrompt,
                            )
                        },
                    )
                }
            }
            if (prompts.isEmpty()) {
                Text(
                    text = tr("还没有角色提示词"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = LuminaTokens.Spacing.sm),
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md)) {
                GlassDialogButton(
                    onClick = {
                        haptics.click()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = tr("取消"), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        haptics.click()
                        onDismissRequest()
                        onConfirm()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = tr("开始对话"), style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

/**
 * 玻璃弹窗：更换头像（6 个默认预设 + 从相册选择 + 恢复默认）。
 */
@Composable
fun LuminaAvatarPickerDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    nickname: String,
    presetIndex: Int,
    photoPath: String?,
    onSelectPreset: (Int) -> Unit,
    onPickPhoto: () -> Unit,
    onReset: () -> Unit,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (glassSpec.advanced) backdrop else null,
        title = title,
        material = glassSpec.material,
        stroke = glassSpec.stroke,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LuminaAvatarPresets.forEachIndexed { index, _ ->
                    val selected = photoPath == null && presetIndex == index
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, MiuixTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(
                            onClick = {
                                haptics.toggle()
                                onSelectPreset(index)
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LuminaAvatar(
                                nickname = nickname,
                                presetIndex = index,
                                photoPath = null,
                                size = 40.dp,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
            Row(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
            ) {
                TextButton(
                    text = tr("从相册选择"),
                    onClick = {
                        haptics.click()
                        onPickPhoto()
                    },
                )
                TextButton(
                    text = tr("恢复默认"),
                    onClick = {
                        haptics.click()
                        onReset()
                    },
                )
            }
        }
    }
}

/**
 * 玻璃弹窗：选择免打扰时间段。
 * 开关、小时与分钟滚轮均使用 Miuix 原生 Switch 与 NumberPicker，支持跨午夜。
 */
@Composable
fun LuminaTimeRangeDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    backdrop: LayerBackdrop,
    title: String,
    enabled: Boolean,
    startMinute: Int,
    endMinute: Int,
    onConfirm: (enabled: Boolean, startMinute: Int, endMinute: Int) -> Unit,
) {
    val glassSpec = LocalLuminaGlassSpec.current
    val haptics = LocalLuminaHaptics.current
    val colors = MiuixTheme.colorScheme

    var draftEnabled by remember { mutableStateOf(enabled) }
    var draftStart by remember { mutableIntStateOf(startMinute) }
    var draftEnd by remember { mutableIntStateOf(endMinute) }

    LaunchedEffect(show) {
        if (show) {
            draftEnabled = enabled
            draftStart = startMinute
            draftEnd = endMinute
        }
    }

    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = if (glassSpec.advanced) backdrop else null,
        title = title,
        material = glassSpec.material,
        stroke = glassSpec.stroke,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("开启免打扰"),
                        style = MiuixTheme.textStyles.title3,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tr("这段时间不主动发送"),
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
                Switch(
                    checked = draftEnabled,
                    onCheckedChange = { checked ->
                        haptics.toggle()
                        draftEnabled = checked
                    },
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md),
            ) {
                TimeWheelColumn(
                    modifier = Modifier.weight(1f),
                    label = tr("开始"),
                    minuteOfDay = draftStart,
                    enabled = draftEnabled,
                    onChange = { draftStart = it },
                )
                TimeWheelColumn(
                    modifier = Modifier.weight(1f),
                    label = tr("结束"),
                    minuteOfDay = draftEnd,
                    enabled = draftEnabled,
                    onChange = { draftEnd = it },
                )
            }
            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md)) {
                GlassDialogButton(
                    onClick = {
                        haptics.click()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = tr("取消"), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        haptics.click()
                        onConfirm(draftEnabled, draftStart, draftEnd)
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = tr("确定"), style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
private fun TimeWheelColumn(
    modifier: Modifier,
    label: String,
    minuteOfDay: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit,
) {
    val hour = minuteOfDay / 60
    val minute = minuteOfDay % 60
    val colors = MiuixTheme.colorScheme

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = colors.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberPicker(
                value = hour,
                onValueChange = { onChange(it * 60 + minute) },
                modifier = Modifier.weight(1f),
                enabled = enabled,
                range = 0..23,
                label = { String.format(Locale.US, "%02d", it) },
                visibleItemCount = 3,
                wrapAround = true,
                textStyle = MiuixTheme.textStyles.title3,
            )
            Text(
                text = ":",
                style = MiuixTheme.textStyles.title3,
                color = colors.onSurface,
            )
            NumberPicker(
                value = minute,
                onValueChange = { onChange(hour * 60 + it) },
                modifier = Modifier.weight(1f),
                enabled = enabled,
                range = 0..59,
                label = { String.format(Locale.US, "%02d", it) },
                visibleItemCount = 3,
                wrapAround = true,
                textStyle = MiuixTheme.textStyles.title3,
            )
        }
    }
}