package com.lumina.chat.data.update

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val changelog: String,
    val apkUrl: String?,
    val apkSizeBytes: Long?,
    val publishedAt: String = "",
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val info: AppUpdateInfo) : UpdateState
    data class Downloading(val info: AppUpdateInfo, val progress: Float) : UpdateState
    data class Ready(val info: AppUpdateInfo, val apkPath: String) : UpdateState
    data object UpToDate : UpdateState
    data class Failed(val message: String) : UpdateState
}
