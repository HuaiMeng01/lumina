package com.lumina.chat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.AppShortcuts
import com.lumina.chat.data.LiveNotificationController
import com.lumina.chat.feature.home.LuminaApp

class MainActivity : ComponentActivity() {
    /** 点击实况通知 / 完成通知带过来的会话 id；消费后由 LuminaApp 回调清空 */
    private val pendingSessionId = mutableStateOf<String?>(null)

    /** 桌面长按快捷方式请求；消费后由 LuminaApp 回调清空 */
    private val pendingShortcut = mutableStateOf<AppShortcuts.Request?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppGraph.init(applicationContext)
        if (AppGraph.onboardingRepository.isCompleted) {
            AppGraph.updateManager.autoCheck()
        }
        pendingSessionId.value = intent.openSessionId()
        // 重建（旋转等）时不重复触发「新建对话」，避免重复创建会话
        if (savedInstanceState == null) {
            pendingShortcut.value = AppShortcuts.requestFromIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            LuminaApp(
                openSessionRequest = pendingSessionId.value,
                onOpenSessionHandled = { pendingSessionId.value = null },
                shortcutRequest = pendingShortcut.value,
                onShortcutHandled = { pendingShortcut.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.openSessionId()?.let { pendingSessionId.value = it }
        AppShortcuts.requestFromIntent(intent)?.let { pendingShortcut.value = it }
    }

    override fun onResume() {
        super.onResume()
        AppGraph.setAppForeground(true)
    }

    override fun onPause() {
        AppGraph.setAppForeground(false)
        super.onPause()
    }

    private fun Intent.openSessionId(): String? =
        getStringExtra(LiveNotificationController.EXTRA_OPEN_SESSION_ID)
            ?.takeIf { it.isNotBlank() }
}