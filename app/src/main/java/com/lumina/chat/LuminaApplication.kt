package com.lumina.chat

import android.app.Application
import com.lumina.chat.data.AppGraph

/**
 * 应用入口：在任何 Activity / WorkManager Worker 启动前完成 [AppGraph] 初始化，
 * 并在进程启动时恢复主动消息排程（例如被强制停止后重新打开、系统重启后）。
 */
class LuminaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        AppGraph.proactiveScheduler.syncSchedule()
    }
}