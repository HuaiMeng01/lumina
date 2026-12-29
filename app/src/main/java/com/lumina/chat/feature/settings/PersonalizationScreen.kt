package com.lumina.chat.feature.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaDropdownOption
import com.lumina.chat.core.designsystem.component.LuminaDropdownPopup
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.component.LuminaThemePreviewCard
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorValue
import com.lumina.chat.core.designsystem.component.rememberLuminaDropdownState
import com.lumina.chat.core.designsystem.theme.AppThemeState
import com.lumina.chat.core.designsystem.theme.MaterialStyle
import com.lumina.chat.core.designsystem.theme.ThemeMode
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.AppLanguage
import com.lumina.chat.core.i18n.tr
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 应用个性化（二级页）：按「外观 / 材质与色彩 / 交互」分区。
 *
 * - 外观：浅色 / 深色预览卡 + 自动切换深色模式开关（开启后跟随系统，手动点预览卡会关闭自动）；
 * - 材质与色彩：高级材质、材质风格、动态取色；
 * - 交互：预测性返回、触感反馈开关；
 * 所有选项均写入 AppGraph.appearanceRepository，重启后保持。
 * 标题与说明来自 SettingsCatalog，保证设置页搜索的结果与页面一致。
 */
@Composable
fun PersonalizationScreen(
    backdrop: LayerBackdrop,
    themeState: AppThemeState,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val context = LocalContext.current
    val currentLanguage = AppLanguage.current(context)
    val languages = AppLanguage.entries
    val languageItem = SettingsCatalog.item(SettingsCatalog.ID_LANGUAGE)
    val languageDropdown = rememberLuminaDropdownState()
    val autoDarkItem = SettingsCatalog.item(SettingsCatalog.ID_AUTO_DARK)
    val advancedItem = SettingsCatalog.item(SettingsCatalog.ID_ADVANCED_MATERIAL)
    val materialItem = SettingsCatalog.item(SettingsCatalog.ID_MATERIAL_STYLE)
    val dynamicItem = SettingsCatalog.item(SettingsCatalog.ID_DYNAMIC_COLOR)
    val predictiveBackItem = SettingsCatalog.item(SettingsCatalog.ID_PREDICTIVE_BACK)
    val hapticItem = SettingsCatalog.item(SettingsCatalog.ID_HAPTIC_FEEDBACK)
    val modes = ThemeMode.entries
    val materialStyles = MaterialStyle.entries
    val materialDropdown = rememberLuminaDropdownState()
    val systemDark = isSystemInDarkTheme()
    val activeMode = themeState.effectiveMode(systemDark)

    GlassPage(
        title = SettingsPage.Personalization.title,
        subtitle = SettingsPage.Personalization.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
        overlay = {
            LuminaDropdownPopup(
                state = languageDropdown,
                backdrop = backdrop,
                options = languages.map { language ->
                    LuminaDropdownOption(
                        text = tr(language.labelZh),
                        summary = tr(language.summaryZh),
                    )
                },
                selectedIndex = languages.indexOf(currentLanguage),
                onSelect = { index -> AppLanguage.apply(context, languages[index]) },
            )
            LuminaDropdownPopup(
                state = materialDropdown,
                backdrop = backdrop,
                options = materialStyles.map { style ->
                    LuminaDropdownOption(
                        text = tr(style.labelZh),
                        summary = materialStyleSummary(style),
                    )
                },
                selectedIndex = materialStyles.indexOf(themeState.materialStyle),
                onSelect = { index -> themeState.materialStyle = materialStyles[index] },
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
            verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.sm),
        ) {
            item(key = "section_appearance") {
                SmallTitle(
                    text = tr("外观"),
                    insideMargin = PaddingValues(start = 4.dp, top = 4.dp, bottom = 2.dp),
                )
            }

            item(key = SettingsCatalog.ID_THEME_MODE) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LuminaTokens.Spacing.md),
                    ) {
                        modes.forEach { mode ->
                            LuminaThemePreviewCard(
                                mode = mode,
                                selected = activeMode == mode,
                                onClick = { themeState.selectManualMode(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (themeState.autoDarkMode) {
                        Text(
                            text = if (systemDark) tr("跟随系统：深色") else tr("跟随系统：浅色"),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = SettingsCatalog.ID_LANGUAGE) {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaListRow(
                        title = languageItem.title,
                        value = tr(currentLanguage.labelZh),
                        valueModifier = Modifier.luminaDropdownAnchorValue(languageDropdown),
                        showChevron = true,
                        modifier = Modifier.luminaDropdownAnchorRow(languageDropdown),
                        onClick = { languageDropdown.expanded = true },
                    )
                }
            }

            item(key = SettingsCatalog.ID_AUTO_DARK) {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = autoDarkItem.title,
                        summary = autoDarkItem.summary,
                        checked = themeState.autoDarkMode,
                        onCheckedChange = { themeState.autoDarkMode = it },
                    )
                }
            }

            item(key = "section_material") {
                SmallTitle(
                    text = tr("材质与色彩"),
                    insideMargin = PaddingValues(start = 4.dp, top = 8.dp, bottom = 2.dp),
                )
            }

            item(key = SettingsCatalog.ID_ADVANCED_MATERIAL) {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = advancedItem.title,
                        summary = advancedItem.summary,
                        checked = themeState.advancedMaterial,
                        onCheckedChange = { themeState.advancedMaterial = it },
                    )
                    LuminaListRow(
                        title = materialItem.title,
                        value = tr(themeState.materialStyle.labelZh),
                        valueModifier = Modifier.luminaDropdownAnchorValue(materialDropdown),
                        showChevron = true,
                        modifier = Modifier.luminaDropdownAnchorRow(materialDropdown),
                        onClick = { materialDropdown.expanded = true },
                    )
                }
            }

            item(key = SettingsCatalog.ID_DYNAMIC_COLOR) {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = dynamicItem.title,
                        summary = dynamicItem.summary,
                        checked = themeState.dynamicColor,
                        onCheckedChange = { themeState.dynamicColor = it },
                    )
                }
            }

            item(key = "section_interaction") {
                SmallTitle(
                    text = tr("交互"),
                    insideMargin = PaddingValues(start = 4.dp, top = 8.dp, bottom = 2.dp),
                )
            }

            item(key = "interaction_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = predictiveBackItem.title,
                        summary = predictiveBackItem.summary,
                        checked = themeState.predictiveBack,
                        onCheckedChange = { themeState.predictiveBack = it },
                    )
                    LuminaSwitchRow(
                        title = hapticItem.title,
                        summary = hapticItem.summary,
                        checked = themeState.hapticFeedback,
                        onCheckedChange = { themeState.hapticFeedback = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun materialStyleSummary(style: MaterialStyle): String = when (style) {
    MaterialStyle.SoftGlass -> tr("通透玻璃质感")
    MaterialStyle.SoftFrost -> tr("柔和磨砂质感")
}