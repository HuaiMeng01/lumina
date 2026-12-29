package com.lumina.chat.feature.settings

import com.lumina.chat.data.model.summary
import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.data.model.label
import com.lumina.chat.core.i18n.tr
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaDropdownOption
import com.lumina.chat.core.designsystem.component.LuminaDropdownPopup
import com.lumina.chat.core.designsystem.component.LuminaInfoDialog
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaOptionDialog
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorRow
import com.lumina.chat.core.designsystem.component.luminaDropdownAnchorValue
import com.lumina.chat.core.designsystem.component.rememberLuminaDropdownState
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.model.ProactiveFrequency
import com.lumina.chat.data.model.ProactiveQuietPresets
import com.lumina.chat.data.model.ProactiveSettings
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 主动消息设置页：总开关、发送会话、频率、免打扰、系统通知与权限、
 * 后台运行提示、立即试一次及最近发送记录。
 */
@Composable
fun ProactiveSettingsScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val repository = AppGraph.proactiveRepository
    val scheduler = AppGraph.proactiveScheduler
    val runner = AppGraph.proactiveRunner
    val notifier = AppGraph.proactiveNotifier
    val settings by repository.settings.collectAsState()
    val runtime by repository.runtime.collectAsState()
    val sessions by AppGraph.chatRepository.sessions.collectAsState()
    val running by runner.running.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val scope = rememberCoroutineScope()
    val frequencyDropdown = rememberLuminaDropdownState()
    val haptics = LocalLuminaHaptics.current

    var runtimePermissionGranted by remember { mutableStateOf(notifier.hasNotificationPermission()) }
    var appNotificationsEnabled by remember { mutableStateOf(notifier.areAppNotificationsEnabled()) }
    var notificationsAllowed by remember { mutableStateOf(notifier.areNotificationsAllowed()) }
    var ignoringBatteryOptimizations by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var permissionRequested by remember { mutableStateOf(false) }
    var showQuietDialog by remember { mutableStateOf(false) }
    var lastRunMessage by remember { mutableStateOf<String?>(null) }
    var showTestResultDialog by remember { mutableStateOf(false) }
    var testResultMessage by remember { mutableStateOf("") }

    fun refreshStates() {
        runtimePermissionGranted = notifier.hasNotificationPermission()
        appNotificationsEnabled = notifier.areAppNotificationsEnabled()
        notificationsAllowed = notifier.areNotificationsAllowed()
        ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshStates()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        refreshStates()
    }

    val requestNotificationPermission = {
        if (!runtimePermissionGranted && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.openNotificationSettings()
        }
    }

    val selectedSessions = sessions.filter { it.id in settings.enabledSessionIds }
    val permissionValue = when {
        notificationsAllowed -> tr("已授权")
        !runtimePermissionGranted -> tr("未授权")
        !appNotificationsEnabled -> tr("总开关已关")
        else -> tr("渠道已关闭")
    }
    val permissionSubtitle = when {
        notificationsAllowed -> tr("点击前往系统通知设置")
        !runtimePermissionGranted -> tr("点击授权")
        !appNotificationsEnabled -> tr("点击前往系统设置")
        else -> tr("点击前往设置")
    }
    val batteryValue = if (ignoringBatteryOptimizations) tr("已允许") else tr("去设置")
    val nextTriggerText = runtime.nextTriggerAt
        .takeIf { settings.enabled && it > 0L }
        ?.let { tr("预计 %1\$s", formatProactiveTime(it)) }
        ?: tr("随机时间主动发消息")

    val enabledItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_ENABLED)
    val sessionsItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_SESSIONS)
    val frequencyItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_FREQUENCY)
    val quietItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_QUIET)
    val notifyItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_NOTIFY)
    val permissionItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_PERMISSION)
    val batteryItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_BATTERY)
    val testItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_TEST)
    val logsItem = SettingsCatalog.item(SettingsCatalog.ID_PROACTIVE_LOGS)

    val onMasterToggle: (Boolean) -> Unit = { checked ->
        repository.updateSettings { it.copy(enabled = checked) }
        if (checked) {
            scheduler.resetSchedule()
            if (settings.notifyEnabled && !runtimePermissionGranted && !permissionRequested) {
                permissionRequested = true
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            scheduler.cancel()
        }
        lastRunMessage = null
    }

    val onNotifyToggle: (Boolean) -> Unit = { checked ->
        repository.updateSettings { it.copy(notifyEnabled = checked) }
        if (checked && !runtimePermissionGranted && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    GlassPage(
        title = SettingsPage.Proactive.title,
        subtitle = SettingsPage.Proactive.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
        overlay = {
            LuminaDropdownPopup(
                state = frequencyDropdown,
                backdrop = backdrop,
                options = ProactiveFrequency.entries.map { frequency ->
                    LuminaDropdownOption(text = frequency.label, summary = frequency.summary)
                },
                selectedIndex = ProactiveFrequency.entries.indexOf(settings.frequency),
                onSelect = { index ->
                    val frequency = ProactiveFrequency.entries[index]
                    repository.updateSettings { it.copy(frequency = frequency) }
                    if (settings.enabled) scheduler.resetSchedule()
                },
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "proactive_master") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaSwitchRow(
                        title = enabledItem.title,
                        summary = nextTriggerText,
                        checked = settings.enabled,
                        onCheckedChange = onMasterToggle,
                    )
                    if (settings.enabled && selectedSessions.isEmpty()) {
                        Text(
                            text = tr("请先选择至少一个会话"),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (settings.enabled && selectedSessions.isNotEmpty()) {
                        Text(
                            text = tr("实际发送时间会有少量浮动"),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                }
            }

            item(key = "proactive_sessions_title") {
                SmallTitle(
                    text = tr("%1\$s · 已选 %2\$d", sessionsItem.title, selectedSessions.size),
                    insideMargin = PaddingValues(start = 4.dp, top = 2.dp, bottom = 2.dp),
                )
            }

            item(key = "proactive_sessions") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    if (sessions.isEmpty()) {
                        Text(
                            text = tr("还没有会话，先回到消息页新建一个对话。"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(vertical = LuminaTokens.Spacing.md),
                        )
                    } else {
                        sessions.forEachIndexed { index, session ->
                            val checked = session.id in settings.enabledSessionIds
                            LuminaSwitchRow(
                                title = session.title,
                                summary = if (session.preview.isBlank() || session.preview == "还没有消息") tr("还没有消息") else session.preview,
                                checked = checked,
                                onCheckedChange = { value ->
                                    repository.setEnabledSession(session.id, value)
                                    scheduler.resetSchedule()
                                    lastRunMessage = null
                                },
                            )
                            if (index < sessions.lastIndex) {
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }

            item(key = "proactive_options") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaListRow(
                        title = frequencyItem.title,
                        value = settings.frequency.label,
                        valueModifier = Modifier.luminaDropdownAnchorValue(frequencyDropdown),
                        showChevron = true,
                        modifier = Modifier.luminaDropdownAnchorRow(frequencyDropdown),
                        onClick = { frequencyDropdown.expanded = true },
                    )
                    Text(
                        text = settings.frequency.summary,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = LuminaTokens.Spacing.sm),
                    )
                    LuminaListRow(
                        title = quietItem.title,
                        subtitle = tr("这段时间不主动发送"),
                        value = if (!settings.quietEnabled) tr("不开启") else settings.quietLabel,
                        showChevron = true,
                        onClick = { showQuietDialog = true },
                    )
                    LuminaSwitchRow(
                        title = notifyItem.title,
                        summary = tr("新消息到达时提醒"),
                        checked = settings.notifyEnabled,
                        onCheckedChange = onNotifyToggle,
                    )
                    LuminaListRow(
                        title = permissionItem.title,
                        subtitle = permissionSubtitle,
                        value = permissionValue,
                        showChevron = true,
                        onClick = {
                            if (runtimePermissionGranted) {
                                context.openNotificationSettings()
                            } else {
                                requestNotificationPermission()
                            }
                        },
                    )
                }
            }

            item(key = "proactive_test") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = testItem.title,
                        subtitle = when {
                            running -> tr("正在生成…")
                            lastRunMessage != null -> lastRunMessage
                            else -> testItem.summary
                        },
                        value = if (running) tr("执行中") else tr("运行"),
                        showChevron = !running,
                        onClick = if (running) {
                            null
                        } else {
                            {
                                lastRunMessage = null
                                scope.launch {
                                    val result = runner.runManual()
                                    val message = result.message.ifBlank { trAnywhere("没有可发送的消息") }
                                    lastRunMessage = message
                                    testResultMessage = message
                                    showTestResultDialog = true
                                    refreshStates()
                                }
                            }
                        },
                    )
                }
            }

            item(key = "proactive_battery") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = batteryItem.title,
                        subtitle = tr("若消息经常延迟，将省电策略设为无限制"),
                        value = batteryValue,
                        showChevron = true,
                        onClick = { context.openAppDetails() },
                    )
                }
            }

            item(key = "proactive_logs_title") {
                SmallTitle(
                    text = logsItem.title,
                    insideMargin = PaddingValues(start = 4.dp, top = 2.dp, bottom = 2.dp),
                )
            }

            item(key = "proactive_logs") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    if (runtime.logs.isEmpty()) {
                        Text(
                            text = tr("还没有发送记录"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(vertical = LuminaTokens.Spacing.md),
                        )
                    } else {
                        runtime.logs.take(8).forEachIndexed { index, entry ->
                            LuminaListRow(
                                title = entry.sessionTitle.ifBlank { tr("主动消息") },
                                subtitle = buildString {
                                    append(formatProactiveTime(entry.timestamp))
                                    if (entry.detail.isNotBlank()) {
                                        append(" · ")
                                        append(entry.detail)
                                    }
                                },
                                value = entry.outcome.label,
                            )
                            if (index < runtime.logs.take(8).lastIndex) {
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                        TextButton(
                            text = tr("清空记录"),
                            onClick = {
                                haptics.click()
                                repository.clearLogs()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "proactive_footer_space") {
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    LuminaOptionDialog(
        show = showQuietDialog,
        onDismissRequest = { showQuietDialog = false },
        backdrop = backdrop,
        title = quietItem.title,
        options = ProactiveQuietPresets.map { tr(it.label) },
        selectedIndex = settings.selectedQuietPresetIndex,
        onSelect = { index ->
            val preset = ProactiveQuietPresets.getOrNull(index)
            if (preset != null) {
                repository.updateSettings {
                    it.copy(
                        quietEnabled = preset.enabled,
                        quietStartMinute = preset.startMinute,
                        quietEndMinute = preset.endMinute,
                    )
                }
                if (settings.enabled) scheduler.resetSchedule()
            }
        },
    )

    LuminaInfoDialog(
        show = showTestResultDialog,
        onDismissRequest = { showTestResultDialog = false },
        backdrop = backdrop,
        title = tr("测试结果"),
        summary = testResultMessage,
    )
}

@Composable
private fun formatProactiveTime(millis: Long): String {
    val english = com.lumina.chat.core.i18n.appLocaleIsEnglish(LocalConfiguration.current.locales)
    val pattern = if (english) "MMM d, HH:mm" else "M月d日 HH:mm"
    val locale = if (english) Locale.US else Locale.CHINA
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(pattern, locale))
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

private fun Context.openNotificationSettings() {
    val candidates = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
    startFirstAvailable(candidates)
}

private fun Context.openAppDetails() {
    startFirstAvailable(
        listOf(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        ),
    )
}

private fun Context.startFirstAvailable(intents: List<Intent>) {
    for (intent in intents) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // 尝试下一个候选页
        }
    }
}