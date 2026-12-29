package com.lumina.chat.feature.settings

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.data.label
import com.lumina.chat.core.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaDropdownOption
import com.lumina.chat.core.designsystem.component.LuminaDropdownPopup
import com.lumina.chat.core.designsystem.component.LuminaEditDialog
import com.lumina.chat.core.designsystem.component.LuminaInfoDialog
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorValue
import com.lumina.chat.core.designsystem.component.rememberLuminaDropdownState
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AiProvider
import com.lumina.chat.data.AiSettingsRepository
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.ConnectionTestResult
import com.lumina.chat.data.validateAiConfig
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/**
 * 模型服务（二级页）：
 * 1. 模型配置：服务商 / API 地址 / API Key（Keystore 密文）/ 主模型；
 * 2. 视图模型（识图）：可沿用主模型，也可单独指定一个支持图片输入的模型；
 * 3. 连接测试：验证地址、Key 与主模型。
 * 全部使用 Miuix 列表行、SmallTitle、Switch 与 GlassDialog 弹窗。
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
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.lg,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "config_title") {
                SmallTitle(
                    text = tr("模型配置"),
                    insideMargin = PaddingValues(start = 6.dp, top = 8.dp, bottom = 2.dp),
                )
            }
            item(key = "config_card") {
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
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_MODEL).title,
                        subtitle = config.model.ifBlank { tr("未填写") },
                        showChevron = true,
                        onClick = { editField = EditField.Model },
                    )
                }
            }

            item(key = "vision_title") {
                SmallTitle(
                    text = tr("视图模型（识图）"),
                    insideMargin = PaddingValues(start = 6.dp, top = 10.dp, bottom = 2.dp),
                )
            }
            item(key = "vision_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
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

            item(key = "test_title") {
                SmallTitle(
                    text = tr("连接"),
                    insideMargin = PaddingValues(start = 6.dp, top = 10.dp, bottom = 2.dp),
                )
            }
            item(key = "test_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_TEST).title,
                        subtitle = tr("验证当前配置是否可用"),
                        value = when {
                            testing -> tr("测试中…")
                            config.isConfigured -> tr("验证配置")
                            else -> tr("未配置完整")
                        },
                        showChevron = true,
                        onClick = runConnectionTest,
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