package com.lumina.chat.data.proactive

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lumina.chat.data.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * 主动消息后台任务：每次只执行一轮，结束后无论成功、跳过还是失败都重新排下一次。
 *
 * 使用 WorkManager 直接执行（不启动前台服务）；Worker 进程可能没有 Activity，
 * 因此先调用 [AppGraph.init] 保证仓库、模型服务和通知渠道都已就绪。
 */
class ProactiveMessageWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        AppGraph.init(applicationContext)
        return try {
            val result = AppGraph.proactiveRunner.runAutomatic()
            if (!isStopped) {
                withContext(NonCancellable) {
                    val delay = result.delayMinutes
                    if (delay == null) {
                        AppGraph.proactiveRepository.setNextTriggerAt(0L)
                    } else {
                        val settings = AppGraph.proactiveRepository.settings.value
                        AppGraph.proactiveScheduler.scheduleAfter(
                            now = System.currentTimeMillis(),
                            delayMinutes = delay,
                            settings = settings,
                        )
                    }
                }
            }
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            if (!isStopped) {
                withContext(NonCancellable) {
                    val settings = AppGraph.proactiveRepository.settings.value
                    AppGraph.proactiveScheduler.scheduleAfter(
                        now = System.currentTimeMillis(),
                        delayMinutes = 60L,
                        settings = settings,
                    )
                }
            }
            Result.success()
        }
    }
}