package com.lumina.chat.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * 首次启动新手引导状态。
 *
 * - 全新安装：首次启动显示引导，完成后写入 [KEY_COMPLETED]；
 * - 老版本升级：已有应用数据但没有引导状态文件时直接视为已完成，不打扰老用户；
 * - 引导中途被杀：已写入 [KEY_STATE_INITIALIZED]，下次仍从引导继续而不是误判为老用户。
 */
class OnboardingRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _completed = MutableStateFlow(readOrInitialize())
    val completed: StateFlow<Boolean> = _completed.asStateFlow()

    val isCompleted: Boolean
        get() = _completed.value

    fun complete() {
        if (!prefs.getBoolean(KEY_COMPLETED, false)) {
            prefs.edit()
                .putBoolean(KEY_STATE_INITIALIZED, true)
                .putBoolean(KEY_COMPLETED, true)
                .commit()
        }
        _completed.value = true
    }

    private fun readOrInitialize(): Boolean {
        if (prefs.contains(KEY_STATE_INITIALIZED)) {
            return prefs.getBoolean(KEY_COMPLETED, false)
        }
        val legacy = hasLegacyData()
        // 同步落盘：避免引导中途进程被杀后重复触发老用户判定
        prefs.edit()
            .putBoolean(KEY_STATE_INITIALIZED, true)
            .putBoolean(KEY_COMPLETED, legacy)
            .commit()
        return legacy
    }

    private fun hasLegacyData(): Boolean {
        val dataDir = appContext.applicationInfo.dataDir
        val sharedPrefsDir = File(dataDir, "shared_prefs")
        val hasOtherPrefs = sharedPrefsDir.listFiles()?.any { file ->
            file.isFile && file.name.endsWith(".xml") && file.name != "$PREFS_NAME.xml"
        } == true
        if (hasOtherPrefs) return true

        val filesDir = appContext.filesDir
        if (File(filesDir, "lumina_chat_store.json").exists()) return true
        val imageDir = File(filesDir, "chat_images")
        return imageDir.exists() && imageDir.list()?.isNotEmpty() == true
    }

    private companion object {
        const val PREFS_NAME = "lumina_onboarding"
        const val KEY_STATE_INITIALIZED = "state_initialized"
        const val KEY_COMPLETED = "completed"
    }
}