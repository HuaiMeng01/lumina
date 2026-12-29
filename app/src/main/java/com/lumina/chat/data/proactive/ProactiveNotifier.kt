package com.lumina.chat.data.proactive

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lumina.chat.MainActivity
import com.lumina.chat.R
import com.lumina.chat.data.LiveNotificationController
import com.lumina.chat.core.i18n.trAnywhere

/**
 * 主动消息系统通知。
 *
 * 使用独立渠道 [CHANNEL_ID]（高重要性、带正常提示音），不复用实况通知的低重要性静音渠道；
 * 用户未授权通知或关闭渠道时 [post] 返回 false，调用方仍然把消息写入会话。
 */
class ProactiveNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)
    private val idPrefs = appContext.getSharedPreferences("lumina_proactive_notifications", Context.MODE_PRIVATE)

    init {
        ensureChannel()
    }

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            trAnywhere("主动消息"),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = trAnywhere("AI 主动发来的消息")
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    /** 仅检查运行时通知权限是否已授予 */
    fun hasNotificationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

    /** 运行时权限与系统应用通知总开关都开启 */
    fun areAppNotificationsEnabled(): Boolean =
        hasNotificationPermission() && manager.areNotificationsEnabled()

    fun isChannelBlocked(): Boolean {
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return false
        return channel.importance == NotificationManager.IMPORTANCE_NONE
    }

    fun areNotificationsAllowed(): Boolean =
        areAppNotificationsEnabled() && !isChannelBlocked()

    /** 发送主动消息通知；成功返回 true，权限/渠道不可用返回 false */
    fun post(sessionId: String, sessionTitle: String, content: String): Boolean {
        if (!areNotificationsAllowed()) return false
        ensureChannel()
        val preview = content.replace('\n', ' ').trim().take(120)
        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_live_notification)
            .setContentTitle(sessionTitle.ifBlank { "Lumina" })
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openSessionIntent(sessionId))
        return try {
            manager.notify(notificationId(sessionId), builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelSession(sessionId: String) {
        manager.cancel(notificationId(sessionId))
    }

    @Synchronized
    private fun notificationId(sessionId: String): Int {
        val key = "id:$sessionId"
        val existing = idPrefs.getInt(key, -1)
        if (existing >= NOTIFICATION_ID_BASE) return existing
        val next = idPrefs.getInt(KEY_NEXT_ID, NOTIFICATION_ID_BASE)
        idPrefs.edit()
            .putInt(key, next)
            .putInt(KEY_NEXT_ID, next + 1)
            .apply()
        return next
    }

    private fun openSessionIntent(sessionId: String): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            action = LiveNotificationController.ACTION_OPEN_SESSION
            putExtra(LiveNotificationController.EXTRA_OPEN_SESSION_ID, sessionId)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            appContext,
            sessionId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "lumina_proactive_message"
        const val ACTION_OPEN_SESSION = LiveNotificationController.ACTION_OPEN_SESSION
        const val EXTRA_OPEN_SESSION_ID = LiveNotificationController.EXTRA_OPEN_SESSION_ID

        private const val NOTIFICATION_ID_BASE = 4200
        private const val KEY_NEXT_ID = "next_id"
    }
}