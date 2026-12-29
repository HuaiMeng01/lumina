package com.lumina.chat.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 实况通知操作按钮接收器：
 * - 「停止」：取消对应会话的生成；
 * - 「结束测试」：立即收起演示实况通知。
 *
 * 接收器不导出，只能由应用自己创建的 PendingIntent 触发。
 */
class LiveNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppGraph.init(context.applicationContext)
        when (intent.action) {
            LiveNotificationController.ACTION_STOP_GENERATION -> {
                val sessionId = intent.getStringExtra(LiveNotificationController.EXTRA_SESSION_ID)
                    ?: return
                AppGraph.liveNotificationController.stopGeneration(sessionId)
            }

            LiveNotificationController.ACTION_STOP_DEMO -> {
                AppGraph.liveNotificationController.stopDemo()
            }
        }
    }
}