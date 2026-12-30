package com.lumina.chat.feature.settings

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.core.i18n.tr
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaConfirmDialog
import com.lumina.chat.core.designsystem.component.LuminaGlassFab
import com.lumina.chat.core.designsystem.component.LuminaGlassFloatingActionBar
import com.lumina.chat.core.designsystem.component.LuminaGlassFloatingButton
import com.lumina.chat.core.designsystem.component.LuminaIconTile
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.mcp.MAX_MCP_SERVER_NAME_LENGTH
import com.lumina.chat.data.mcp.McpConnectionState
import com.lumina.chat.data.mcp.McpServerConfig
import com.lumina.chat.data.mcp.validateMcpAuthHeader
import com.lumina.chat.data.mcp.validateMcpEndpoint
import com.lumina.chat.data.mcp.validateMcpUrl
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * MCP 服务设置页（二级页）：服务器列表 + 新建/编辑同页切换。
 * 第一版支持安卓可用的 Streamable HTTP（IP/域名 + 端口 + 路径，识别 JSON 与 SSE 响应），允许局域网明文 http://。
 */
@Composable
fun McpServersScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val repository = AppGraph.mcpServerRepository
    val manager = AppGraph.mcpClientManager
    val servers by repository.servers.collectAsState()
    val states by manager.states.collectAsState()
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
        McpServerEditorScreen(
            existing = editing,
            backdrop = backdrop,
            onBack = closeEditor,
            onSaved = closeEditor,
            onDeleted = closeEditor,
        )
    } else {
        McpServersListScreen(
            servers = servers,
            states = states,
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
            onToggle = { server, enabled ->
                repository.setEnabled(server.id, enabled)
                if (enabled) manager.connectAsync(server.id) else manager.disconnect(server.id)
            },
        )
    }
}

@Composable
private fun McpServersListScreen(
    servers: List<McpServerConfig>,
    states: Map<String, McpConnectionState>,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
    onToggle: (McpServerConfig, Boolean) -> Unit,
) {
    val manager = AppGraph.mcpClientManager
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    // 首次进入列表时自动连接已启用但尚未连接（Disconnected）的服务器；失败状态不自动重试，避免反复请求
    LaunchedEffect(servers) {
        servers.filter { it.enabled }.forEach { server ->
            val state = manager.states.value[server.id]
            if (state == null || state is McpConnectionState.Disconnected) {
                launch { manager.connect(server.id) }
            }
        }
    }

    GlassPage(
        title = SettingsPage.McpServers.title,
        subtitle = SettingsPage.McpServers.subtitle,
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
                contentDescription = tr("新建 MCP 服务器"),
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
            if (servers.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillParentMaxHeight(0.72f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Link,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(Modifier.height(LuminaTokens.Spacing.lg))
                            Text(
                                text = tr("还没有 MCP 服务器"),
                                style = MiuixTheme.textStyles.title4,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                            Text(
                                text = tr("添加服务器后，即可在对话中调用它的工具。"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                            Text(
                                text = tr("支持局域网与远程地址；手机上的 127.0.0.1 指向手机自身。"),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(items = servers, key = { it.id }) { server ->
                    val state = states[server.id] ?: McpConnectionState.Disconnected
                    val colors = MiuixTheme.colorScheme
                    val statusColor: Color = when {
                        !server.enabled -> colors.onSurfaceVariantSummary
                        state is McpConnectionState.Connecting -> colors.primary
                        state is McpConnectionState.Connected -> LuminaTokens.Tint.Green
                        state is McpConnectionState.Failed -> colors.error
                        else -> colors.onSurfaceVariantSummary
                    }
                    val statusLabel: String = when {
                        !server.enabled -> tr("已停用")
                        state is McpConnectionState.Connecting -> tr("连接中…")
                        state is McpConnectionState.Connected -> tr("已连接")
                        state is McpConnectionState.Failed -> tr("连接失败")
                        else -> tr("未连接")
                    }
                    LuminaCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LuminaListRow(
                                modifier = Modifier.padding(horizontal = LuminaTokens.Spacing.card),
                                title = server.name,
                                subtitle = server.url,
                                leading = {
                                    LuminaIconTile(
                                        icon = MiuixIcons.Link,
                                        tint = LuminaTokens.Tint.Teal,
                                        size = 40.dp,
                                    )
                                },
                                showChevron = true,
                                onClick = { onEdit(server.id) },
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = LuminaTokens.Spacing.card,
                                        end = LuminaTokens.Spacing.card,
                                        bottom = LuminaTokens.Spacing.md,
                                    ),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusColor),
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = statusColor,
                                    )
                                    if (state is McpConnectionState.Connected && server.enabled) {
                                        Text(
                                            text = if (state.tools.isEmpty()) {
                                                tr("· 暂无工具")
                                            } else {
                                                tr("· %1\$d 个工具", state.tools.size)
                                            },
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = colors.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                when {
                                    !server.enabled -> {
                                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                                        Text(
                                            text = tr("对话中不会调用它的工具"),
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = colors.onSurfaceVariantSummary,
                                        )
                                    }
                                    state is McpConnectionState.Failed -> {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = state.message,
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = colors.error,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    state is McpConnectionState.Connected && state.tools.isNotEmpty() -> {
                                        val names = state.tools.take(6).joinToString(tr("、")) { it.name }
                                        val suffix = if (state.tools.size > 6) tr(" 等 %1\$d 个", state.tools.size) else ""
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = tr("工具 · %1\$s%2\$s", names, suffix),
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = colors.onSurfaceVariantSummary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(LuminaTokens.Radius.chip))
                                                .background(colors.surfaceContainerHigh)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = LuminaTokens.Spacing.card)
                                    .height(1.dp)
                                    .background(colors.onSurfaceVariantSummary.copy(alpha = 0.16f)),
                            )
                            McpEnableRow(
                                checked = server.enabled,
                                onCheckedChange = { enabled -> onToggle(server, enabled) },
                            )
                        }
                    }
                }
            }

            if (servers.isNotEmpty()) {
                item(key = "note") {
                    Text(
                        text = tr("支持局域网与远程地址；手机上的 127.0.0.1 指向手机自身。"),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = LuminaTokens.Spacing.xs),
                    )
                }
            }
        }
    }
}

/**
 * 服务器卡片底部的启用开关行：保持单行标题（body1），避免默认双行样式在卡片里显得过大。
 */
@Composable
private fun McpEnableRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = LocalLuminaHaptics.current
    val handleCheckedChange: (Boolean) -> Unit = { next ->
        haptics.toggle()
        onCheckedChange(next)
    }
    BasicComponent(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LuminaTokens.Spacing.card),
        title = tr("启用"),
        endActions = {
            Switch(
                checked = checked,
                onCheckedChange = handleCheckedChange,
            )
        },
        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
        onClick = { handleCheckedChange(!checked) },
    )
}

@Composable
private fun McpServerEditorScreen(
    existing: McpServerConfig?,
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val repository = AppGraph.mcpServerRepository
    val manager = AppGraph.mcpClientManager
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val haptics = LocalLuminaHaptics.current
    val scope = rememberCoroutineScope()

    val nameState = rememberTextFieldState(existing?.name.orEmpty())
    val urlState = rememberTextFieldState(existing?.url.orEmpty())
    val authState = rememberTextFieldState(existing?.authHeader.orEmpty())
    var enabled by rememberSaveable { mutableStateOf(existing?.enabled ?: true) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var diagnosis by remember { mutableStateOf<McpConnectionState?>(null) }
    var diagnosisError by remember { mutableStateOf<String?>(null) }

    val name = nameState.text.toString().trim()
    val url = urlState.text.toString().trim()
    val auth = authState.text.toString().trim()

    val nameError = when {
        name.isEmpty() -> tr("请填写服务器名称")
        name.length > MAX_MCP_SERVER_NAME_LENGTH -> tr("名称最多 %1\$d 个字", MAX_MCP_SERVER_NAME_LENGTH)
        else -> null
    }
    val urlError = validateMcpUrl(url)?.let { tr(it) }
    val authError = validateMcpAuthHeader(auth)?.let { tr(it) }
    val inputError = nameError ?: urlError ?: authError

    val runDiagnosis = {
        val endpointError = validateMcpEndpoint(url, auth)?.let { trAnywhere(it) }
        if (endpointError != null) {
            diagnosis = null
            diagnosisError = endpointError
        } else {
            diagnosis = null
            diagnosisError = null
            testing = true
            scope.launch {
                val result = manager.testConnection(
                    McpServerConfig(
                        id = existing?.id ?: "preview",
                        name = name.ifBlank { trAnywhere("MCP 服务器") },
                        url = url,
                        authHeader = auth,
                        enabled = true,
                    ),
                )
                diagnosis = result
                testing = false
            }
        }
    }

    val submit = {
        attempted = true
        if (inputError == null) {
            val id = if (existing == null) {
                repository.create(name = name, url = url, authHeader = auth, enabled = enabled).id
            } else {
                repository.update(
                    id = existing.id,
                    name = name,
                    url = url,
                    authHeader = auth,
                    enabled = enabled,
                )
                existing.id
            }
            if (enabled) manager.connectAsync(id) else manager.disconnect(id)
            onSaved()
        }
    }

    GlassPage(
        title = if (existing == null) tr("新建服务器") else tr("编辑服务器"),
        subtitle = SettingsPage.McpServers.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LuminaGlassFloatingButton(
                    text = if (testing) tr("检测中…") else tr("连接诊断"),
                    onClick = { runDiagnosis() },
                    backdrop = backdrop,
                    modifier = Modifier.weight(1f),
                    enabled = !testing,
                    outSidePadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                )
                LuminaGlassFloatingActionBar(
                    text = tr("保存并连接"),
                    onClick = submit,
                    backdrop = backdrop,
                    modifier = Modifier.weight(1f),
                    outSidePadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        },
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
                bottom = padding.calculateBottomPadding() +
                    LuminaTokens.Size.InputBar + LuminaTokens.Spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "server_title") {
                SmallTitle(text = tr("服务器"))
            }

            item(key = "server_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.card),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TextField(
                            state = nameState,
                            modifier = Modifier.fillMaxWidth(),
                            label = tr("名称"),
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = if (attempted && nameError != null) {
                                nameError
                            } else {
                                "${name.length}/$MAX_MCP_SERVER_NAME_LENGTH"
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
                            state = urlState,
                            modifier = Modifier.fillMaxWidth(),
                            label = tr("服务器地址"),
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = if (attempted && urlError != null) {
                                urlError
                            } else {
                                tr("例如 http://192.168.1.5:3000/mcp")
                            },
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (attempted && urlError != null) {
                                LuminaTokens.Tint.Red
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.lg))
                        TextField(
                            state = authState,
                            modifier = Modifier.fillMaxWidth(),
                            label = "Authorization: Bearer xxx",
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = if (attempted && authError != null) {
                                authError
                            } else {
                                tr("鉴权（可选）：例如 Authorization: Bearer xxx")
                            },
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (attempted && authError != null) {
                                LuminaTokens.Tint.Red
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            item(key = "status_title") {
                SmallTitle(text = tr("状态"))
            }

            item(key = "status_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(
                        horizontal = LuminaTokens.Spacing.card,
                        vertical = 6.dp,
                    ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LuminaSwitchRow(
                            title = tr("启用这个服务器"),
                            summary = tr("启用后可在对话中调用它的工具"),
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        val detailLine: String? = when {
                            testing -> tr("正在连接…")
                            diagnosisError != null -> diagnosisError
                            diagnosis is McpConnectionState.Connected -> {
                                val state = diagnosis as McpConnectionState.Connected
                                val toolsText = if (state.tools.isEmpty()) {
                                    tr("没有提供工具")
                                } else {
                                    tr("工具：") + state.tools.take(8).joinToString(tr("、")) { it.name } +
                                        if (state.tools.size > 8) tr(" 等 %1\$d 个", state.tools.size) else ""
                                }
                                buildString {
                                    append(tr("连接成功 · %1\$d ms", state.latencyMs))
                                    append("\n")
                                    append(toolsText)
                                }
                            }
                            diagnosis is McpConnectionState.Failed -> (diagnosis as McpConnectionState.Failed).message
                            else -> null
                        }
                        if (detailLine != null) {
                            val isError = diagnosisError != null || diagnosis is McpConnectionState.Failed
                            Text(
                                text = detailLine,
                                style = MiuixTheme.textStyles.footnote2,
                                color = if (isError) {
                                    LuminaTokens.Tint.Red
                                } else if (diagnosis is McpConnectionState.Connected) {
                                    LuminaTokens.Tint.Green
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (existing != null) {
                item(key = "delete") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(
                            text = tr("删除这个服务器"),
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
        title = tr("删除服务器"),
        summary = tr("删除「%1\$s」后无法恢复。", existing?.name.orEmpty()),
        confirmText = tr("删除"),
        destructive = true,
        onConfirm = {
            showDelete = false
            existing?.let { server ->
                repository.delete(server.id)
                manager.remove(server.id)
            }
            onDeleted()
        },
    )
}