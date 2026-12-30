package com.lumina.chat.feature.settings

import com.lumina.chat.core.i18n.tr
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaGlassFloatingButton
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.component.LuminaSwitchRow
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/**
 * 实况通知（二级页）：AI 回复实况开关、通知权限、Android 16 实况通知权限与底部悬浮演示测试。
 *
 * - Android 16（API 36）及以上：使用原生 Live Updates（`POST_PROMOTED_NOTIFICATIONS` +
 *   `ProgressStyle` + `setShortCriticalText` + `setRequestPromotedOngoing`）；
 * - Android 13–15：同一份通知自动回退为标准不确定进度通知；
 * - 状态在每次回到页面时重新读取，保证从系统设置授权后立即刷新。
 */
@Composable
fun LiveNotificationScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val controller = AppGraph.liveNotificationController
    val enabled by controller.enabled.collectAsState()
    val demoActive by controller.demoActive.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    val enabledItem = SettingsCatalog.item(SettingsCatalog.ID_LIVE_ENABLED)
    val permissionItem = SettingsCatalog.item(SettingsCatalog.ID_LIVE_PERMISSION)
    val promotionItem = SettingsCatalog.item(SettingsCatalog.ID_LIVE_PROMOTION)

    var runtimePermissionGranted by remember { mutableStateOf(controller.hasNotificationPermission()) }
    var appNotificationsEnabled by remember { mutableStateOf(controller.areAppNotificationsEnabled()) }
    var notificationsAllowed by remember { mutableStateOf(controller.areNotificationsAllowed()) }
    var promotionSupported by remember { mutableStateOf(controller.isPromotionSupported()) }
    var promotionAllowed by remember { mutableStateOf(controller.canPostPromoted()) }
    var permissionRequested by remember { mutableStateOf(false) }
    var pendingDemo by remember { mutableStateOf(false) }

    fun refreshStates() {
        runtimePermissionGranted = controller.hasNotificationPermission()
        appNotificationsEnabled = controller.areAppNotificationsEnabled()
        notificationsAllowed = controller.areNotificationsAllowed()
        promotionSupported = controller.isPromotionSupported()
        promotionAllowed = controller.canPostPromoted()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshStates()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshStates()
        if (granted && pendingDemo) {
            pendingDemo = false
            controller.startDemo()
        } else {
            pendingDemo = false
        }
    }

    val requestNotificationPermission = {
        if (!runtimePermissionGranted && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.openSystemNotificationSettings()
        }
    }

    val onPermissionClick: () -> Unit = {
        if (runtimePermissionGranted) {
            context.openSystemNotificationSettings()
        } else {
            requestNotificationPermission()
        }
    }

    val onPromotionClick: (() -> Unit)? = if (!promotionSupported) {
        null
    } else {
        {
            if (notificationsAllowed) {
                context.openSystemPromotionSettings()
            } else {
                requestNotificationPermission()
            }
        }
    }

    val onTestClick: () -> Unit = {
        when {
            demoActive -> controller.stopDemo()
            notificationsAllowed -> controller.startDemo()
            !runtimePermissionGranted -> {
                pendingDemo = true
                requestNotificationPermission()
            }

            else -> context.openSystemNotificationSettings()
        }
    }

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
    val promotionValue = when {
        !promotionSupported -> tr("需 Android 16")
        !notificationsAllowed -> tr("待开启通知")
        promotionAllowed -> tr("已允许")
        else -> tr("未允许")
    }
    val promotionSubtitle = when {
        !promotionSupported -> tr("当前系统使用标准通知")
        promotionAllowed -> tr("点击可调整")
        else -> tr("点击前往设置")
    }
    val testButtonText = if (demoActive) tr("结束测试") else tr("开始测试")

    GlassPage(
        title = SettingsPage.LiveNotification.title,
        subtitle = SettingsPage.LiveNotification.subtitle,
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
                    text = testButtonText,
                    onClick = onTestClick,
                    backdrop = backdrop,
                )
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
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() +
                    LuminaTokens.Size.InputBar + LuminaTokens.Spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = SettingsCatalog.ID_LIVE_ENABLED) {
                LuminaCard(modifier = Modifier.fillMaxWidth()) {
                    LuminaSwitchRow(
                        title = enabledItem.title,
                        summary = enabledItem.summary,
                        checked = enabled,
                        onCheckedChange = { controller.setEnabled(it) },
                    )
                }
            }

            item(key = "live_permissions") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 6.dp),
                ) {
                    LuminaListRow(
                        title = permissionItem.title,
                        subtitle = permissionSubtitle,
                        value = permissionValue,
                        showChevron = true,
                        onClick = onPermissionClick,
                    )
                    Spacer(Modifier.height(2.dp))
                    LuminaListRow(
                        title = promotionItem.title,
                        subtitle = promotionSubtitle,
                        value = promotionValue,
                        showChevron = promotionSupported,
                        onClick = onPromotionClick,
                    )
                }
            }
        }
    }
}

private fun Context.openSystemNotificationSettings() {
    openSystemSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
}

private fun Context.openSystemPromotionSettings() {
    openSystemSettings(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
}

/** 依次尝试目标系统设置页 → 应用通知设置 → 应用详情，避免厂商裁剪导致点击无响应 */
private fun Context.openSystemSettings(action: String) {
    val candidates = listOf(
        Intent(action).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
    for (intent in candidates) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // 尝试下一个候选页
        }
    }
}