package com.lumina.chat.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.lumina.chat.core.designsystem.component.LuminaConfirmDialog
import com.lumina.chat.core.designsystem.component.LuminaInfoDialog
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.i18n.tr
import com.lumina.chat.data.AiConfig
import com.lumina.chat.data.AiSettingsRepository
import com.lumina.chat.data.DEEPSEEK_WEB_SEARCH_MODEL
import top.yukonga.miuix.kmp.blur.LayerBackdrop

private enum class WebSearchDialog { None, UnsupportedProvider, SwitchModel }

/**
 * 「对话设置」与「模型服务」共用的联网搜索控件：
 * 两页读写同一份仓库状态，只在 DeepSeek 官方接口 + deepseek-flash 时真正生效。
 */
@Composable
internal fun WebSearchSettingRows(
    config: AiConfig,
    settings: AiSettingsRepository,
    backdrop: LayerBackdrop,
    onOpenModelService: (() -> Unit)? = null,
) {
    var dialog by remember { mutableStateOf(WebSearchDialog.None) }
    val statusSummary = when {
        !config.supportsWebSearch -> tr("仅 DeepSeek 官方接口支持")
        !config.isWebSearchModelCompatible -> {
            if (config.webSearchEnabled) {
                tr("已开启，需将主模型切换为 deepseek-flash")
            } else {
                tr("需使用 deepseek-flash 模型")
            }
        }
        !config.webSearchEnabled -> tr("开启后由模型按需联网搜索")
        !config.isConfigured -> tr("已开启，请先完成模型服务配置")
        else -> tr("已开启，回答时会按需联网搜索")
    }

    LuminaSwitchRow(
        title = SettingsCatalog.item(SettingsCatalog.ID_CHAT_WEB_SEARCH).title,
        summary = statusSummary,
        checked = config.webSearchEnabled,
        onCheckedChange = { enabled ->
            when {
                !enabled -> settings.setWebSearchEnabled(false)
                !config.supportsWebSearch -> dialog = WebSearchDialog.UnsupportedProvider
                !config.isWebSearchModelCompatible -> dialog = WebSearchDialog.SwitchModel
                else -> settings.setWebSearchEnabled(true)
            }
        },
    )

    if (config.webSearchEnabled && config.supportsWebSearch && !config.isWebSearchModelCompatible) {
        LuminaListRow(
            title = tr("切换为 %1\$s", DEEPSEEK_WEB_SEARCH_MODEL),
            subtitle = tr("联网搜索需要该模型"),
            value = tr("切换"),
            showChevron = true,
            onClick = { settings.setModel(DEEPSEEK_WEB_SEARCH_MODEL) },
        )
    }

    if (onOpenModelService != null) {
        LuminaListRow(
            title = tr("模型服务"),
            subtitle = config.displayName,
            value = tr("查看"),
            showChevron = true,
            onClick = onOpenModelService,
        )
    }

    when (dialog) {
        WebSearchDialog.UnsupportedProvider -> {
            val summary = tr("仅 DeepSeek 官方服务商支持联网搜索，请先在模型服务中将服务商切换为 DeepSeek 官方接口。")
            if (onOpenModelService != null) {
                LuminaConfirmDialog(
                    show = true,
                    onDismissRequest = { dialog = WebSearchDialog.None },
                    backdrop = backdrop,
                    title = tr("需要 DeepSeek 官方接口"),
                    summary = summary,
                    confirmText = tr("前往模型服务"),
                    dismissText = tr("取消"),
                    onConfirm = {
                        dialog = WebSearchDialog.None
                        onOpenModelService()
                    },
                )
            } else {
                LuminaInfoDialog(
                    show = true,
                    onDismissRequest = { dialog = WebSearchDialog.None },
                    backdrop = backdrop,
                    title = tr("需要 DeepSeek 官方接口"),
                    summary = summary,
                )
            }
        }

        WebSearchDialog.SwitchModel -> {
            LuminaConfirmDialog(
                show = true,
                onDismissRequest = { dialog = WebSearchDialog.None },
                backdrop = backdrop,
                title = tr("切换主模型"),
                summary = tr("联网搜索需要使用 %1\$s 模型，是否将主模型切换为 %1\$s 并开启？", DEEPSEEK_WEB_SEARCH_MODEL, DEEPSEEK_WEB_SEARCH_MODEL),
                confirmText = tr("切换并开启"),
                dismissText = tr("取消"),
                onConfirm = {
                    dialog = WebSearchDialog.None
                    settings.setModel(DEEPSEEK_WEB_SEARCH_MODEL)
                    settings.setWebSearchEnabled(true)
                },
            )
        }

        WebSearchDialog.None -> Unit
    }
}