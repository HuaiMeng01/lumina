package com.lumina.chat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.LiveNotificationController
import com.lumina.chat.feature.home.LuminaApp

class MainActivity : ComponentActivity() {
    /** 点击实况通知 / 完成通知带过来的会话 id；消费后由 LuminaApp 回调清空 */
    private val pendingSessionId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppGraph.init(applicationContext)
        AppGraph.updateManager.autoCheck()
        pendingSessionId.value = intent.openSessionId()
        enableEdgeToEdge()
        setContent {
            LuminaApp(
                openSessionRequest = pendingSessionId.value,
                onOpenSessionHandled = { pendingSessionId.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.openSessionId()?.let { pendingSessionId.value = it }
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