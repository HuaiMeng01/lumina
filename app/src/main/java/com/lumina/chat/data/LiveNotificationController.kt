package com.lumina.chat.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.lumina.chat.core.i18n.appLocaleIsEnglish
import com.lumina.chat.core.i18n.trAnywhere
import androidx.core.content.ContextCompat
import com.lumina.chat.MainActivity
import com.lumina.chat.R
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Android 原生实况通知（Android 16 Live Updates）与兼容回退控制器。
 *
 * 行为：
 * - AI 生成回复期间发布进行中的实况通知：Android 16+ 通过 `POST_PROMOTED_NOTIFICATIONS` +
 *   `setRequestPromotedOngoing(true)` + `ProgressStyle` + `setShortCriticalText` 请求系统置顶为实况卡片，
 *   状态栏、锁屏与通知抽屉均可见；Android 13–15 自动回退为标准不确定进度通知。
 * - 通知正文随流式回复实时刷新（约 250ms 节流），自动重试时切换为「重试中」。
 * - 用户点击通知直接打开对应会话；点击「停止」通过广播取消生成。
 * - 生成结束：应用在前台时直接移除；在后台时把进行中的实况通知收敛为一条普通「回复完成 / 生成失败」通知，
 *   点击自动清除（符合 Live Updates「有明确起止」的使用规范）。
 * - 提供「测试实况通知」：约 12 秒的演示实况，便于在系统状态栏胶囊 / 锁屏 / 通知抽屉验证效果。
 */
class LiveNotificationController(
    context: Context,
    private val repository: ChatRepository,
    private val chatEngine: ChatEngine,
    private val isAppInForeground: () -> Boolean,
) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _demoActive = MutableStateFlow(false)
    val demoActive: StateFlow<Boolean> = _demoActive.asStateFlow()

    private val userStopped = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var currentKey: Pair<String, String>? = null
    @Volatile
    private var currentReplyTo: String? = null

    @Volatile
    private var demoToken = 0
    @Volatile
    private var demoJob: Job? = null

    init {
        ensureChannel()
        observeGenerations()
    }

    fun setEnabled(value: Boolean) {
        if (_enabled.value == value) return
        prefs.edit().putBoolean(KEY_ENABLED, value).apply()
        _enabled.value = value
        if (!value) {
            stopDemo()
            clearCurrent()
            manager.cancel(NOTIFICATION_ID_GENERATION)
        }
    }

    // ---- 权限 / 渠道状态（供设置页读取） ----

    fun hasNotificationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

    /** 运行时权限与系统应用通知总开关都开启 */
    fun areAppNotificationsEnabled(): Boolean =
        hasNotificationPermission() && manager.areNotificationsEnabled()

    fun areNotificationsAllowed(): Boolean =
        areAppNotificationsEnabled() && !isChannelBlocked()

    fun isPromotionSupported(): Boolean = Build.VERSION.SDK_INT >= ANDROID_16_API

    fun canPostPromoted(): Boolean =
        isPromotionSupported() && manager.canPostPromotedNotifications()

    private fun isChannelBlocked(): Boolean {
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return false
        return channel.importance == NotificationManager.IMPORTANCE_NONE
    }

    private fun canPostNotifications(): Boolean = areNotificationsAllowed()

    private fun canRequestPromotion(): Boolean = canPostPromoted()

    // ---- 应用前台回调 ----

    /** 回到前台时清掉后台遗留的「回复完成」通知 */
    fun onAppForeground() {
        manager.cancel(NOTIFICATION_ID_DONE)
    }

    // ---- 生成中实况通知 ----

    private sealed interface LiveState {
        data object Disabled : LiveState
        data object Idle : LiveState
        data object Suppressed : LiveState
        data class Active(
            val generation: ActiveGeneration,
            val session: ChatSession?,
            val replyText: String,
            val promptText: String,
        ) : LiveState
    }

    private fun observeGenerations() {
        scope.launch {
            combine(
                chatEngine.generating,
                repository.sessions,
                repository.messagesBySession,
                _enabled,
                _demoActive,
            ) { generating, sessions, messages, enabled, demoActive ->
                when {
                    !enabled -> LiveState.Disabled
                    demoActive -> LiveState.Suppressed
                    else -> {
                        val generation = generating.values.maxByOrNull { it.startedAt }
                        if (generation == null) {
                            LiveState.Idle
                        } else {
                            val sessionMessages = messages[generation.sessionId].orEmpty()
                            val replyText = sessionMessages.lastOrNull { message ->
                                message.role == MessageRole.Assistant &&
                                    message.replyTo == generation.replyTo &&
                                    message.content.isNotBlank()
                            }?.content.orEmpty()
                            val promptText = sessionMessages.firstOrNull { it.id == generation.replyTo }
                                ?.content.orEmpty()
                            LiveState.Active(
                                generation = generation,
                                session = sessions.firstOrNull { it.id == generation.sessionId },
                                replyText = replyText,
                                promptText = promptText,
                            )
                        }
                    }
                }
            }
                .conflate()
                .collect { state ->
                    when (state) {
                        LiveState.Disabled -> {
                            clearCurrent()
                            manager.cancel(NOTIFICATION_ID_GENERATION)
                        }

                        LiveState.Suppressed -> Unit

                        LiveState.Idle -> finishCurrent()

                        is LiveState.Active -> {
                            val key = state.generation.sessionId to state.generation.replyTo
                            val isNew = key != currentKey
                            if (isNew) {
                                currentKey = key
                                currentReplyTo = state.generation.replyTo
                                userStopped.remove(state.generation.sessionId)
                                postGeneration(state)
                            } else {
                                // 流式增量非常密集：conflate 只保留最新状态，这里做简单节流避免通知刷新风暴
                                delay(UPDATE_INTERVAL_MS)
                                postGeneration(state)
                            }
                        }
                    }
                }
        }
    }

    private fun clearCurrent() {
        currentKey = null
        currentReplyTo = null
    }

    private fun postGeneration(state: LiveState.Active) {
        if (!canPostNotifications()) return
        val generation = state.generation
        val title = state.session?.title?.trim().orEmpty().ifEmpty { "Lumina" }
        val english = appLocaleIsEnglish(appContext.resources.configuration.locales)
        val text = liveGenerationText(
            reply = state.replyText,
            userPrompt = state.promptText,
            retryCount = generation.retryCount,
            english = english,
        )
        val subText = if (generation.model.isNotBlank()) trAnywhere("AI 回复 · %1\$s", generation.model) else trAnywhere("AI 回复")
        val progressStyle = NotificationCompat.ProgressStyle()
            .setProgressIndeterminate(true)
            .setStyledByProgress(false)
        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_live_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(subText)
            .setShortCriticalText(liveGenerationChipText(generation.retryCount, english))
            .setStyle(progressStyle)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(false)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openSessionIntent(generation.sessionId))
            .addAction(0, trAnywhere("停止"), stopGenerationIntent(generation.sessionId))
        if (canRequestPromotion()) {
            builder.setRequestPromotedOngoing(true)
        }
        manager.notify(NOTIFICATION_ID_GENERATION, builder.build())
    }

    /** 生成结束：前台直接收起；后台收敛为普通完成 / 失败通知 */
    private fun finishCurrent() {
        val key = currentKey ?: return
        val sessionId = key.first
        val replyTo = currentReplyTo
        clearCurrent()
        manager.cancel(NOTIFICATION_ID_GENERATION)

        val stoppedByUser = userStopped.remove(sessionId)
        if (stoppedByUser || isAppInForeground()) return
        if (!canPostNotifications()) return
        val session = repository.sessions.value.firstOrNull { it.id == sessionId } ?: return
        val last = replyTo?.let { target ->
            repository.messagesBySession.value[sessionId].orEmpty().lastOrNull { message ->
                message.role == MessageRole.Assistant && message.replyTo == target
            }
        }
        val subText: String
        val body: String
        when (last?.status) {
            MessageStatus.FAILED -> {
                subText = trAnywhere("生成失败")
                body = last.error?.takeIf { it.isNotBlank() }?.let { trAnywhere("生成失败：%1\$s", it) } ?: trAnywhere("回复生成失败")
            }

            MessageStatus.STOPPED -> return

            else -> {
                subText = trAnywhere("回复完成")
                body = session.preview.takeIf { it.isNotBlank() } ?: trAnywhere("AI 回复已生成")
            }
        }
        postCompletion(sessionId, session.title, subText, body)
    }

    private fun postCompletion(
        sessionId: String,
        title: String,
        subText: String,
        body: String,
    ) {
        val compactBody = body.replace(Regex("\\s+"), " ").trim().let { text ->
            if (text.length <= 100) text else text.take(99) + "…"
        }
        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_live_notification)
            .setContentTitle(title.ifBlank { "Lumina" })
            .setContentText(compactBody)
            .setSubText(subText)
            .setContentIntent(openSessionIntent(sessionId))
            .setAutoCancel(true)
            .setOngoing(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        manager.notify(NOTIFICATION_ID_DONE, builder.build())
    }

    // ---- 操作 ----

    fun stopGeneration(sessionId: String) {
        if (sessionId.isBlank()) return
        userStopped.add(sessionId)
        chatEngine.stop(sessionId)
        manager.cancel(NOTIFICATION_ID_GENERATION)
    }

    // ---- 测试实况通知 ----

    fun startDemo() {
        if (_demoActive.value) return
        if (!manager.areNotificationsEnabled()) return
        val token = ++demoToken
        _demoActive.value = true
        demoJob = scope.launch {
            try {
                postDemo(trAnywhere("正在展示实况通知…"))
                delay(1_600)
                postDemo(trAnywhere("正在刷新通知内容，状态栏胶囊会保持可见…"))
                delay(2_400)
                postDemo(trAnywhere("实况通知可用于查看 AI 回复生成进度…"))
                delay(DEMO_DURATION_MS - 4_000)
            } catch (_: CancellationException) {
                // 用户点击「结束测试」或关闭开关，由 stopDemo / finally 清理
            } finally {
                withContext(NonCancellable) {
                    if (demoToken == token) {
                        manager.cancel(NOTIFICATION_ID_DEMO)
                        _demoActive.value = false
                        demoJob = null
                    }
                }
            }
        }
    }

    fun stopDemo() {
        demoToken++
        demoJob?.cancel()
        demoJob = null
        manager.cancel(NOTIFICATION_ID_DEMO)
        _demoActive.value = false
    }

    private fun postDemo(text: String) {
        if (!manager.areNotificationsEnabled()) return
        val progressStyle = NotificationCompat.ProgressStyle()
            .setProgressIndeterminate(true)
            .setStyledByProgress(false)
        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_live_notification)
            .setContentTitle(trAnywhere("Lumina 实况通知"))
            .setContentText(text)
            .setSubText(trAnywhere("实况通知测试"))
            .setShortCriticalText(trAnywhere("测试中"))
            .setStyle(progressStyle)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(false)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .addAction(0, trAnywhere("结束测试"), stopDemoIntent())
        if (canRequestPromotion()) {
            builder.setRequestPromotedOngoing(true)
        }
        manager.notify(NOTIFICATION_ID_DEMO, builder.build())
    }

    // ---- 通知渠道与 PendingIntent ----

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            trAnywhere("AI 回复实况"),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = trAnywhere("在状态栏、锁屏与通知抽屉显示 AI 回复生成进度")
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun openSessionIntent(sessionId: String): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            action = ACTION_OPEN_SESSION
            putExtra(EXTRA_OPEN_SESSION_ID, sessionId)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            appContext,
            sessionId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            appContext,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopGenerationIntent(sessionId: String): PendingIntent {
        val intent = Intent(appContext, LiveNotificationActionReceiver::class.java).apply {
            action = ACTION_STOP_GENERATION
            putExtra(EXTRA_SESSION_ID, sessionId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_STOP_GENERATION + sessionId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopDemoIntent(): PendingIntent {
        val intent = Intent(appContext, LiveNotificationActionReceiver::class.java).apply {
            action = ACTION_STOP_DEMO
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_STOP_DEMO,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "lumina_live_reply"
        const val NOTIFICATION_ID_GENERATION = 4101
        const val NOTIFICATION_ID_DEMO = 4102
        const val NOTIFICATION_ID_DONE = 4103

        const val ACTION_OPEN_SESSION = "com.lumina.chat.action.OPEN_SESSION"
        const val ACTION_STOP_GENERATION = "com.lumina.chat.action.STOP_GENERATION"
        const val ACTION_STOP_DEMO = "com.lumina.chat.action.STOP_DEMO"
        const val EXTRA_OPEN_SESSION_ID = "com.lumina.chat.extra.OPEN_SESSION_ID"
        const val EXTRA_SESSION_ID = "com.lumina.chat.extra.SESSION_ID"

        private const val PREFS_NAME = "lumina_live_notifications"
        private const val KEY_ENABLED = "enabled"
        private const val UPDATE_INTERVAL_MS = 250L
        private const val DEMO_DURATION_MS = 12_000L
        private const val REQUEST_CODE_OPEN_APP = 4100
        private const val REQUEST_CODE_STOP_DEMO = 4102
        private const val REQUEST_CODE_STOP_GENERATION = 5100
        private const val ANDROID_16_API = 36
    }
}