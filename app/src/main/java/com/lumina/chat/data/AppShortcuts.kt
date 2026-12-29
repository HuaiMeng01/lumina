package com.lumina.chat.data

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.lumina.chat.MainActivity
import com.lumina.chat.R
import com.lumina.chat.core.i18n.AppText
import com.lumina.chat.core.i18n.appLocaleIsEnglish

/**
 * 桌面长按应用图标快捷方式（dynamic shortcuts）。
 *
 * - 新建对话：直接创建新会话并进入聊天页；
 * - 继续最近对话：动态指向最近更新的会话（会话列表变化时由 [LuminaApplication] 刷新）；
 * - 模型服务：直接打开设置 › 模型服务。
 */
object AppShortcuts {

    private const val ID_NEW_CHAT = "shortcut_new_chat"
    private const val ID_RECENT_CHAT = "shortcut_recent_chat"
    private const val ID_MODEL_SERVICE = "shortcut_model_service"

    const val ACTION_NEW_CHAT = "com.lumina.chat.action.SHORTCUT_NEW_CHAT"
    const val ACTION_RECENT_CHAT = "com.lumina.chat.action.SHORTCUT_RECENT_CHAT"
    const val ACTION_MODEL_SERVICE = "com.lumina.chat.action.SHORTCUT_MODEL_SERVICE"
    const val EXTRA_SESSION_ID = "com.lumina.chat.extra.SHORTCUT_SESSION_ID"

    enum class Action {
        NewChat,
        RecentChat,
        ModelService,
    }

    data class Request(
        val action: Action,
        val sessionId: String? = null,
    )

    /** 发布/刷新三个动态快捷方式；[latestSessionId] 为空时最近对话仍保留，点击进入消息页 */
    fun sync(context: Context, latestSessionId: String?) {
        val shortcuts = listOf(
            build(
                context = context,
                id = ID_NEW_CHAT,
                labelTemplate = "新建对话",
                iconRes = R.drawable.ic_shortcut_new_chat,
                action = ACTION_NEW_CHAT,
                sessionId = null,
            ),
            build(
                context = context,
                id = ID_RECENT_CHAT,
                labelTemplate = "继续最近对话",
                iconRes = R.drawable.ic_shortcut_recent_chat,
                action = ACTION_RECENT_CHAT,
                sessionId = latestSessionId,
            ),
            build(
                context = context,
                id = ID_MODEL_SERVICE,
                labelTemplate = "模型服务",
                iconRes = R.drawable.ic_shortcut_model_service,
                action = ACTION_MODEL_SERVICE,
                sessionId = null,
            ),
        )
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }

    /** 从 Activity Intent 解析快捷方式请求；普通启动/通知启动返回 null */
    fun requestFromIntent(intent: Intent?): Request? {
        val action = intent?.action ?: return null
        return when (action) {
            ACTION_NEW_CHAT -> Request(Action.NewChat)
            ACTION_RECENT_CHAT -> Request(
                action = Action.RecentChat,
                sessionId = intent.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() },
            )
            ACTION_MODEL_SERVICE -> Request(Action.ModelService)
            else -> null
        }
    }

    private fun build(
        context: Context,
        id: String,
        labelTemplate: String,
        iconRes: Int,
        action: String,
        sessionId: String?,
    ): ShortcutInfoCompat {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (sessionId != null) putExtra(EXTRA_SESSION_ID, sessionId)
        }
        val english = appLocaleIsEnglish(
            context.getSystemService(LocaleManager::class.java)?.applicationLocales,
        )
        val label = AppText.format(english, labelTemplate)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(context, iconRes))
            .setIntent(intent)
            .build()
    }
}