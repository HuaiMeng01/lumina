package com.lumina.chat.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaDropdownOption
import com.lumina.chat.core.designsystem.component.LuminaDropdownPopup
import com.lumina.chat.core.designsystem.component.LuminaEditDialog
import com.lumina.chat.core.designsystem.component.LuminaGlassFloatingButton
import com.lumina.chat.core.designsystem.component.LuminaInfoDialog
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaOptionDialog
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorValue
import com.lumina.chat.core.designsystem.component.rememberLuminaDropdownState
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.data.AiProvider
import com.lumina.chat.data.AiSettingsRepository
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.ConnectionTestResult
import com.lumina.chat.data.label
import com.lumina.chat.data.validateAiConfig
import com.lumina.chat.data.validateAiEndpoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/**
 * 模型服务（二级页）：负责接入条件与模型配置，按「接入配置 / 模型配置 / 服务能力」分组。
 *
 * - 接入配置：服务商、API 地址、API Key（Keystore 密文）；
 * - 模型配置：主模型、获取模型、视图模型（识图）；
 * - 服务能力：需要服务商与模型配合的能力（如 DeepSeek 联网搜索），与「对话设置」共用状态；
 * - 底部玻璃悬浮「测试连接」按钮验证地址、Key 与主模型，不会触发真实联网搜索。
 */
@Composable
fun ModelServiceScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val settings = AppGraph.aiSettingsRepository
    val config by settings.config.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val scope = rememberCoroutineScope()

    val providerDropdown = rememberLuminaDropdownState()
    var editField by remember { mutableStateOf<EditField?>(null) }
    var testing by remember { mutableStateOf(false) }
    var showTestDialog by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf("") }
    var saveError by remember { mutableStateOf<String?>(null) }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var showModelPicker by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }

    val runFetchModels: () -> Unit = {
        if (!fetchingModels) {
            val snapshot = config
            val problem = validateAiEndpoint(snapshot)
            if (problem != null) {
                fetchError = problem
            } else {
                fetchingModels = true
                scope.launch {
                    try {
                        val models = AppGraph.aiService.listModels(snapshot)
                        fetchedModels = models
                        showModelPicker = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        fetchError = e.message?.takeIf { it.isNotBlank() } ?: trAnywhere("获取模型失败")
                    } finally {
                        fetchingModels = false
                    }
                }
            }
        }
    }

    val runConnectionTest: () -> Unit = {
        if (!testing) {
            val snapshot = config
            val problem = validateAiConfig(snapshot)
            if (problem != null) {
                testResult = problem
                showTestDialog = true
            } else {
                testing = true
                scope.launch {
                    val result = AppGraph.aiService.testConnection(snapshot)
                    testing = false
                    testResult = when (result) {
                        is ConnectionTestResult.Success ->
                            trAnywhere("连接成功\n延迟：%1\$d ms\n模型回复：%2\$s", result.latencyMs, result.replyPreview)
                        is ConnectionTestResult.Failure -> trAnywhere("连接失败\n%1\$s", result.message)
                    }
                    showTestDialog = true
                }
            }
        }
    }

    GlassPage(
        title = SettingsPage.ModelService.title,
        subtitle = SettingsPage.ModelService.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                LuminaGlassFloatingButton(
                    text = if (testing) tr("测试中…") else tr("测试连接"),
                    onClick = runConnectionTest,
                    backdrop = backdrop,
                    enabled = !testing,
                )
            }
        },
        overlay = {
            LuminaDropdownPopup(
                state = providerDropdown,
                backdrop = backdrop,
                options = AiProvider.entries.map { provider ->
                    LuminaDropdownOption(
                        text = provider.label,
                        summary = providerSummary(provider),
                    )
                },
                selectedIndex = AiProvider.entries.indexOf(config.provider),
                onSelect = { index -> settings.selectProvider(AiProvider.entries[index]) },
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
                bottom = padding.calculateBottomPadding() +
                    LuminaTokens.Size.InputBar + LuminaTokens.Spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "connection_title") {
                SmallTitle(
                    text = tr("接入配置"),
                    insideMargin = PaddingValues(start = 6.dp, top = 8.dp, bottom = 2.dp),
                )
            }
            item(key = "connection_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_PROVIDER).title,
                        modifier = Modifier.luminaDropdownAnchorRow(providerDropdown),
                        value = config.provider.label,
                        valueModifier = Modifier.luminaDropdownAnchorValue(providerDropdown),
                        showChevron = true,
                        onClick = { providerDropdown.expanded = true },
                    )
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_BASE_URL).title,
                        subtitle = config.baseUrl.ifBlank { tr("未填写") },
                        showChevron = true,
                        onClick = { editField = EditField.BaseUrl },
                    )
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_API_KEY).title,
                        value = AiSettingsRepository.maskedKey(config.apiKey),
                        showChevron = true,
                        onClick = { editField = EditField.ApiKey },
                    )
                }
            }

            item(key = "model_title") {
                SmallTitle(
                    text = tr("模型配置"),
                    insideMargin = PaddingValues(start = 6.dp, top = 10.dp, bottom = 2.dp),
                )
            }
            item(key = "model_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_MODEL).title,
                        subtitle = config.model.ifBlank { tr("未填写") },
                        showChevron = true,
                        onClick = { editField = EditField.Model },
                    )
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_FETCH_MODELS).title,
                        subtitle = tr("从服务商拉取可用模型列表"),
                        value = if (fetchingModels) tr("获取中…") else null,
                        showChevron = !fetchingModels,
                        onClick = runFetchModels,
                    )
                    LuminaSwitchRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_VISION_REUSE).title,
                        summary = tr("识图时使用主模型"),
                        checked = config.reusesMainModelForVision,
                        onCheckedChange = { settings.setReuseMainModelForVision(it) },
                    )
                    if (config.reusesMainModelForVision) {
                        LuminaListRow(
                            title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_VISION_MODEL).title,
                            subtitle = tr("主模型：%1\$s", config.model.ifBlank { tr("未设置") }),
                            value = tr("沿用主模型"),
                            showChevron = false,
                        )
                    } else {
                        LuminaListRow(
                            title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_VISION_MODEL).title,
                            subtitle = config.visionModel.ifBlank { tr("未设置") },
                            showChevron = true,
                            onClick = { editField = EditField.VisionModel },
                        )
                    }
                }
            }

            item(key = "capability_title") {
                SmallTitle(
                    text = tr("服务能力"),
                    insideMargin = PaddingValues(start = 6.dp, top = 10.dp, bottom = 2.dp),
                )
            }
            item(key = "capability_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    WebSearchSettingRows(
                        config = config,
                        settings = settings,
                        backdrop = backdrop,
                    )
                }
            }
        }
    }

    val field = editField
    val fieldTitle = when (field) {
        EditField.BaseUrl -> tr("API 地址")
        EditField.ApiKey -> tr("API Key")
        EditField.Model -> tr("主模型")
        EditField.VisionModel -> tr("视图模型")
        null -> ""
    }
    val fieldLabel = when (field) {
        EditField.BaseUrl -> tr("例如 https://api.deepseek.com/v1")
        EditField.ApiKey -> tr("留空则保持不变")
        EditField.Model -> tr("模型名称")
        EditField.VisionModel -> tr("支持图片的模型名称")
        null -> ""
    }
    val fieldInitial = when (field) {
        EditField.BaseUrl -> config.baseUrl
        EditField.ApiKey -> ""
        EditField.Model -> config.model
        EditField.VisionModel -> config.visionModel.ifBlank { config.provider.defaultVisionModel }
        null -> ""
    }
    LuminaEditDialog(
        show = field != null,
        onDismissRequest = { editField = null },
        backdrop = backdrop,
        title = fieldTitle,
        label = fieldLabel,
        initialValue = fieldInitial,
        confirmText = tr("保存"),
        onConfirm = { value ->
            when (field) {
                EditField.BaseUrl -> settings.setBaseUrl(value)
                EditField.ApiKey -> if (value.isNotBlank() && !settings.setApiKey(value)) {
                    saveError = trAnywhere("API Key 保存失败，请检查系统密钥存储后重试")
                }
                EditField.Model -> settings.setModel(value)
                EditField.VisionModel -> if (value.isNotBlank()) settings.setVisionModel(value)
                null -> Unit
            }
        },
    )

    LuminaOptionDialog(
        show = showModelPicker,
        onDismissRequest = { showModelPicker = false },
        backdrop = backdrop,
        title = tr("选择主模型"),
        options = fetchedModels,
        selectedIndex = fetchedModels.indexOf(config.model),
        searchable = true,
        searchPlaceholder = tr("搜索模型"),
        emptyText = tr("没有匹配的模型"),
        onSelect = { index -> fetchedModels.getOrNull(index)?.let { settings.setModel(it) } },
    )

    LuminaInfoDialog(
        show = fetchError != null,
        onDismissRequest = { fetchError = null },
        backdrop = backdrop,
        title = tr("获取模型失败"),
        summary = fetchError.orEmpty(),
    )

    LuminaInfoDialog(
        show = showTestDialog,
        onDismissRequest = { showTestDialog = false },
        backdrop = backdrop,
        title = tr("测试连接"),
        summary = testResult,
    )

    LuminaInfoDialog(
        show = saveError != null,
        onDismissRequest = { saveError = null },
        backdrop = backdrop,
        title = tr("保存失败"),
        summary = saveError.orEmpty(),
    )
}

private enum class EditField { BaseUrl, ApiKey, Model, VisionModel }

@Composable
private fun providerSummary(provider: AiProvider): String = when (provider) {
    AiProvider.DeepSeek -> tr("DeepSeek 官方接口")
    AiProvider.SiliconFlow -> tr("硅基流动开放平台")
    AiProvider.MiMo -> tr("小米 MiMo 开放平台")
    AiProvider.Custom -> tr("自定义接口")
}