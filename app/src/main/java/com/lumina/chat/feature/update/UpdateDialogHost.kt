package com.lumina.chat.feature.update

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.core.i18n.tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.lumina.chat.core.designsystem.component.LuminaInfoDialog
import com.lumina.chat.core.designsystem.component.LuminaUpdateDialog
import com.lumina.chat.core.util.VersionCompare
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.update.UpdateState
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import java.util.Locale

/** 全局更新弹窗宿主：负责自动检查、手动检查、下载进度与安装入口。 */
@Composable
fun UpdateDialogHost(
    backdrop: LayerBackdrop,
    suppressDownloadDialog: Boolean = false,
) {
    val manager = AppGraph.updateManager
    val state by manager.state.collectAsState()
    val promptVisible by manager.promptVisible.collectAsState()
    val installLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        if (manager.hasInstallPermission()) {
            manager.installCurrent()
        }
    }

    when (val current = state) {
        is UpdateState.Available -> {
            val sizeText = formatApkSize(current.info.apkSizeBytes)
            val summary = buildString {
                append("v${current.info.versionName}")
                if (!sizeText.isNullOrBlank()) {
                    append(" · ")
                    append(sizeText)
                }
            }
            LuminaUpdateDialog(
                show = promptVisible,
                onDismissRequest = manager::dismissPrompt,
                backdrop = backdrop,
                title = if (VersionCompare.isBetaVersion(current.info.versionName)) {
                    tr("发现测试版")
                } else {
                    tr("发现新版本")
                },
                summary = summary,
                notes = current.info.changelog,
                primaryText = tr("立即更新"),
                onPrimary = manager::startDownload,
                secondaryText = tr("稍后"),
                onSecondary = manager::dismissPrompt,
            )
        }

        is UpdateState.Downloading -> {
            // 更新页内由底部「检查更新」胶囊直接显示下载进度，不再叠加进度弹窗
            if (!suppressDownloadDialog) {
                val progress = current.progress.takeIf { it >= 0f }
                val percent = (current.progress.coerceAtLeast(0f) * 100).toInt()
                LuminaUpdateDialog(
                    show = true,
                    onDismissRequest = {},
                    backdrop = backdrop,
                    title = tr("正在下载更新"),
                    summary = if (progress != null) {
                        "v${current.info.versionName} · $percent%"
                    } else {
                        "v${current.info.versionName}"
                    },
                    progress = progress,
                    primaryText = tr("下载中"),
                    primaryEnabled = false,
                    onPrimary = {},
                    secondaryText = null,
                )
            }
        }

        is UpdateState.Ready -> {
            LuminaUpdateDialog(
                show = promptVisible,
                onDismissRequest = manager::dismissPrompt,
                backdrop = backdrop,
                title = tr("更新已下载"),
                summary = "v${current.info.versionName}",
                notes = tr("点击安装后将交由系统完成更新"),
                primaryText = tr("安装更新"),
                onPrimary = {
                    if (manager.hasInstallPermission()) {
                        manager.installCurrent()
                    } else {
                        try {
                            installLauncher.launch(manager.installPermissionIntent())
                        } catch (_: Exception) {
                            manager.reportInstallError(trAnywhere("无法打开系统设置"))
                        }
                    }
                },
                secondaryText = tr("稍后"),
                onSecondary = manager::dismissPrompt,
            )
        }

        UpdateState.UpToDate -> LuminaInfoDialog(
            show = promptVisible,
            onDismissRequest = manager::dismissPrompt,
            backdrop = backdrop,
            title = tr("检查更新"),
            summary = tr("当前已是最新版本"),
        )

        is UpdateState.Failed -> LuminaInfoDialog(
            show = promptVisible,
            onDismissRequest = manager::dismissPrompt,
            backdrop = backdrop,
            title = tr("更新提示"),
            summary = current.message,
        )

        else -> Unit
    }
}

private fun formatApkSize(bytes: Long?): String? {
    val value = bytes?.takeIf { it > 0L } ?: return null
    val mb = value / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${(value / 1024L).coerceAtLeast(1L)} KB"
    }
}