package com.lumina.chat.data.proactive

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.ProactiveSettings
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * 主动消息排程：WorkManager 唯一单次任务 + 每次执行结束后链式重排。
 *
 * - 不申请精确闹钟，使用 NetworkType.CONNECTED 等待网络可用；
 * - WorkManager 可能被系统省电策略延迟，因此只保证「约在预计时间附近」；
 * - [syncSchedule] 在 App 启动时复用已保存的下次触发时间，避免频繁打开 App 不断重置倒计时；
 * - [resetSchedule] 在用户修改开关/频率/会话/免打扰后重新随机一个间隔。
 */
class ProactiveScheduler(
    context: Context,
    private val repository: ProactiveMessageRepository,
    private val sessionsProvider: () -> List<ChatSession>,
) {
    private val appContext = context.applicationContext

    fun syncSchedule(now: Long = System.currentTimeMillis()): Long? {
        val validIds = sessionsProvider().map { it.id }.toSet()
        val hasValidSessions = repository.pruneSessions(validIds)
        val settings = repository.settings.value
        if (!settings.enabled || !hasValidSessions) {
            cancelWorkOnly()
            return null
        }
        val runtime = repository.runtime.value
        val existing = runtime.nextTriggerAt
        val next = when {
            existing > now -> existing
            // 已到触发时间：保留系统里已有的排队任务（KEEP），没有任务时才在 1 秒后补排
            existing > 0L -> now + 1_000L
            else -> {
                val delay = ProactivePlanner.randomDelayMinutes(settings)
                ProactivePlanner.computeNextTriggerAt(now, delay, settings)
            }
        }
        scheduleAt(next, now, ExistingWorkPolicy.KEEP)
        return next
    }

    /** 设置变化后从当前时间重新随机一个间隔 */
    fun resetSchedule(now: Long = System.currentTimeMillis()): Long? {
        val validIds = sessionsProvider().map { it.id }.toSet()
        val hasValidSessions = repository.pruneSessions(validIds)
        val settings = repository.settings.value
        if (!settings.enabled || !hasValidSessions) {
            cancel()
            return null
        }
        val delay = ProactivePlanner.randomDelayMinutes(settings)
        val next = ProactivePlanner.computeNextTriggerAt(now, delay, settings)
        scheduleAt(next, now, ExistingWorkPolicy.REPLACE)
        return next
    }

    /** Worker 执行结束后按给定延迟排下一次 */
    fun scheduleAfter(
        now: Long,
        delayMinutes: Long,
        settings: ProactiveSettings,
    ): Long? {
        val validIds = sessionsProvider().map { it.id }.toSet()
        val hasValidSessions = repository.pruneSessions(validIds)
        if (!settings.enabled || !hasValidSessions) {
            repository.setNextTriggerAt(0L)
            return null
        }
        val next = ProactivePlanner.computeNextTriggerAt(now, delayMinutes, settings)
        scheduleAt(next, now, ExistingWorkPolicy.REPLACE)
        return next
    }

    fun cancel() {
        cancelWorkOnly()
    }

    private fun cancelWorkOnly() {
        WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        repository.setNextTriggerAt(0L)
    }

    private fun scheduleAt(
        nextTriggerAt: Long,
        now: Long,
        policy: ExistingWorkPolicy,
    ) {
        val initialDelay = (nextTriggerAt - now).coerceAtLeast(1_000L)
        repository.setNextTriggerAt(nextTriggerAt)
        val request = OneTimeWorkRequestBuilder<ProactiveMessageWorker>()
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(TAG)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            policy,
            request,
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "lumina_proactive_message"
        const val TAG = "lumina_proactive"
    }
}