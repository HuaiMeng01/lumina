package com.lumina.chat

import android.app.Application
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.AppShortcuts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 应用入口：在任何 Activity / WorkManager Worker 启动前完成 [AppGraph] 初始化，
 * 并在进程启动时恢复主动消息排程（例如被强制停止后重新打开、系统重启后）。
 */
class LuminaApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        AppGraph.proactiveScheduler.syncSchedule()
        appScope.launch {
            var lastLatestSessionId: String? = UNSET
            AppGraph.chatRepository.sessions.collect { sessions ->
                val latestSessionId = sessions.firstOrNull()?.id
                if (latestSessionId != lastLatestSessionId) {
                    lastLatestSessionId = latestSessionId
                    AppShortcuts.sync(applicationContext, latestSessionId)
                }
            }
        }
    }

    private companion object {
        const val UNSET = "__unset__"
    }
}