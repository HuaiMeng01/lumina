package com.lumina.chat.data.proactive

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.data.AiSettingsRepository
import com.lumina.chat.data.ChatEngine
import com.lumina.chat.data.ChatRepository
import com.lumina.chat.data.ReplySegmenter
import com.lumina.chat.data.validateAiConfig
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.ProactiveLogEntry
import com.lumina.chat.data.model.ProactiveOutcome
import com.lumina.chat.data.model.ProactiveReplyResult
import com.lumina.chat.data.model.ProactiveSettings
import com.lumina.chat.data.model.MAX_UNANSWERED_PROACTIVE
import com.lumina.chat.data.model.isSessionPaused
import com.lumina.chat.data.model.proactiveDateKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import java.util.UUID
import kotlin.random.Random

/** 主动消息一次执行的结果；[delayMinutes] 为 null 表示不排下一次（功能关闭或没有有效会话） */
data class ProactiveRunResult(
    val delayMinutes: Long?,
    val outcome: ProactiveOutcome? = null,
    val message: String = "",
)

/**
 * 主动消息执行器：本地规则判断 -> 选会话 -> 调模型 -> 校验会话未变化后写入并通知。
 *
 * 自动执行由 [ProactiveMessageWorker] 触发；设置页的「立即试一次」直接调用 [runManual]，
 * 仍要求已开启功能且至少选择一个会话，但跳过免打扰/每日上限与随机间隔，并会检查模型配置、会话是否正在生成及通知权限。
 */
class ProactiveRunner(
    private val proactiveRepository: ProactiveMessageRepository,
    private val chatRepository: ChatRepository,
    private val chatEngine: ChatEngine,
    private val aiSettingsRepository: AiSettingsRepository,
    private val notifier: ProactiveNotifier,
    private val isAppInForeground: () -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val random: Random = Random.Default,
) {
    private val runMutex = Mutex()
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    suspend fun runAutomatic(): ProactiveRunResult = runInternal(manual = false)

    suspend fun runManual(): ProactiveRunResult = runInternal(manual = true)

    private suspend fun runInternal(manual: Boolean): ProactiveRunResult {
        if (!runMutex.tryLock()) {
            return if (manual) {
                ProactiveRunResult(null, ProactiveOutcome.SKIPPED, trAnywhere("上一次发送还没结束"))
            } else {
                ProactiveRunResult(15L + random.nextInt(0, 16), null, "")
            }
        }
        _running.value = true
        return try {
            if (manual) runManualLocked() else runAutomaticLocked()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val message = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            val now = clock()
            log("", GLOBAL_TITLE, ProactiveOutcome.FAILED, trAnywhere("执行出错：%1\$s", message.take(40)), now)
            ProactiveRunResult(45L, ProactiveOutcome.FAILED, trAnywhere("执行出错：%1\$s", message))
        } finally {
            _running.value = false
            runMutex.unlock()
        }
    }

    private suspend fun runManualLocked(): ProactiveRunResult {
        val now = clock()
        val settings = proactiveRepository.settings.value
        if (!settings.enabled) {
            return ProactiveRunResult(null, ProactiveOutcome.SKIPPED, trAnywhere("请先开启主动消息"))
        }
        val sessions = chatRepository.sessions.value.associateBy { it.id }
        val enabled = settings.enabledSessionIds.mapNotNull { sessions[it] }
        if (enabled.isEmpty()) {
            return ProactiveRunResult(null, ProactiveOutcome.SKIPPED, trAnywhere("请先选择至少一个会话"))
        }
        validateAiConfig(aiSettingsRepository.config.value)?.let { problem ->
            log("", GLOBAL_TITLE, ProactiveOutcome.FAILED, problem, now)
            return ProactiveRunResult(null, ProactiveOutcome.FAILED, problem)
        }
        val candidates = enabled.filter { !chatEngine.isGenerating(it.id) }
        if (candidates.isEmpty()) {
            return ProactiveRunResult(null, ProactiveOutcome.SKIPPED, trAnywhere("会话正在回复中，稍后再试"))
        }
        val session = pickCandidate(candidates, proactiveRepository.runtime.value)
        val snapshot = chatRepository.messagesBySession.value[session.id].orEmpty()
        return executeGeneration(
            session = session,
            expectedMessageCount = snapshot.size,
            expectedLastMessageId = snapshot.lastOrNull()?.id,
            settings = settings,
            manual = true,
            now = now,
        )
    }

    private suspend fun runAutomaticLocked(): ProactiveRunResult {
        val now = clock()
        val validSessions = chatRepository.sessions.value
        val validIds = validSessions.map { it.id }.toSet()
        val hasValidSessions = proactiveRepository.pruneSessions(validIds)
        val settings = proactiveRepository.settings.value
        if (!settings.enabled || !hasValidSessions) {
            proactiveRepository.setNextTriggerAt(0L)
            return ProactiveRunResult(null, null, "")
        }
        if (isAppInForeground()) {
            return ProactiveRunResult(15L + random.nextInt(0, 16), null, "")
        }
        if (ProactivePlanner.isInQuietHours(now, settings)) {
            log("", GLOBAL_TITLE, ProactiveOutcome.SKIPPED, trAnywhere("当前在免打扰时段"), now)
            return ProactiveRunResult(
                ProactivePlanner.minutesUntilQuietEnd(now, settings, random),
                ProactiveOutcome.SKIPPED,
                trAnywhere("当前在免打扰时段"),
            )
        }
        val runtime = proactiveRepository.runtime.value
        val today = proactiveDateKey(now)
        if (runtime.sentCountOn(today) >= settings.frequency.dailyLimit) {
            log("", GLOBAL_TITLE, ProactiveOutcome.SKIPPED, trAnywhere("今天已达上限"), now)
            return ProactiveRunResult(
                ProactivePlanner.minutesUntilNextDayStart(now, settings, random),
                ProactiveOutcome.SKIPPED,
                trAnywhere("今天已达上限"),
            )
        }
        validateAiConfig(aiSettingsRepository.config.value)?.let { problem ->
            log("", GLOBAL_TITLE, ProactiveOutcome.FAILED, trAnywhere("模型服务未配置"), now)
            return ProactiveRunResult(
                60L + random.nextInt(0, 31),
                ProactiveOutcome.FAILED,
                problem,
            )
        }

        val enabledSessions = validSessions.filter { it.id in settings.enabledSessionIds }
        if (enabledSessions.isEmpty()) {
            return ProactiveRunResult(null, null, "")
        }
        val messagesBySession = chatRepository.messagesBySession.value
        var skippedForActive = false
        val candidates = enabledSessions.filter { session ->
            if (chatEngine.isGenerating(session.id)) {
                skippedForActive = true
                return@filter false
            }
            if (runtime.isSessionPaused(session.id, MAX_UNANSWERED_PROACTIVE)) {
                return@filter false
            }
            val messages = messagesBySession[session.id].orEmpty()
            val last = messages.lastOrNull()
            if (last != null && last.role == MessageRole.User) {
                skippedForActive = true
                return@filter false
            }
            if (last != null && now - last.timestamp < RECENT_ACTIVE_WINDOW_MS) {
                skippedForActive = true
                return@filter false
            }
            true
        }
        if (candidates.isEmpty()) {
            if (skippedForActive) {
                log("", GLOBAL_TITLE, ProactiveOutcome.SKIPPED, trAnywhere("会话正在使用中"), now)
                return ProactiveRunResult(
                    15L + random.nextInt(0, 16),
                    ProactiveOutcome.SKIPPED,
                    trAnywhere("会话正在使用中"),
                )
            }
            // 所有已选会话都因连续未回复暂停：不写日志，定时再检查
            return ProactiveRunResult(
                60L + random.nextInt(0, 61),
                null,
                "",
            )
        }
        val session = pickCandidate(candidates, runtime)
        val snapshot = messagesBySession[session.id].orEmpty()
        return executeGeneration(
            session = session,
            expectedMessageCount = snapshot.size,
            expectedLastMessageId = snapshot.lastOrNull()?.id,
            settings = settings,
            manual = false,
            now = now,
        )
    }

    private suspend fun executeGeneration(
        session: ChatSession,
        expectedMessageCount: Int,
        expectedLastMessageId: String?,
        settings: ProactiveSettings,
        manual: Boolean,
        now: Long,
    ): ProactiveRunResult {
        return when (val result = chatEngine.generateProactiveReply(session.id)) {
            is ProactiveReplyResult.Silent -> {
                val timestamp = clock()
                if (!manual) proactiveRepository.markPassed(timestamp)
                log(session.id, session.title, ProactiveOutcome.PASSED, trAnywhere("模型判断暂时不用发"), timestamp)
                ProactiveRunResult(
                    if (manual) null else randomDelay(settings),
                    ProactiveOutcome.PASSED,
                    trAnywhere("模型觉得暂时不用发"),
                )
            }

            is ProactiveReplyResult.Failure -> {
                val timestamp = clock()
                if (!manual) proactiveRepository.markAttempt(timestamp)
                log(
                    session.id,
                    session.title,
                    ProactiveOutcome.FAILED,
                    result.message.take(48),
                    timestamp,
                )
                ProactiveRunResult(
                    if (manual) null else FAILURE_RETRY_MINUTES + random.nextInt(0, 31),
                    ProactiveOutcome.FAILED,
                    trAnywhere("发送失败：%1\$s", result.message),
                )
            }

            is ProactiveReplyResult.Reply -> {
                val latestSettings = proactiveRepository.settings.value
                if (!manual && (!latestSettings.enabled || session.id !in latestSettings.enabledSessionIds)) {
                    log(session.id, session.title, ProactiveOutcome.SKIPPED, trAnywhere("主动消息已关闭"), clock())
                    return ProactiveRunResult(null, ProactiveOutcome.SKIPPED, "")
                }
                if (!manual && isAppInForeground()) {
                    log(session.id, session.title, ProactiveOutcome.SKIPPED, trAnywhere("应用正在使用中"), clock())
                    return ProactiveRunResult(
                        15L + random.nextInt(0, 16),
                        ProactiveOutcome.SKIPPED,
                        trAnywhere("应用正在使用中"),
                    )
                }
                val config = aiSettingsRepository.config.value
                val segments = splitProactiveContent(result.content, config.segmentedReply)
                val appended = chatRepository.appendProactiveMessages(
                    sessionId = session.id,
                    contents = segments,
                    model = config.model.trim(),
                    expectedMessageCount = expectedMessageCount,
                    expectedLastMessageId = expectedLastMessageId,
                )
                if (!appended) {
                    log(
                        session.id,
                        session.title,
                        ProactiveOutcome.SKIPPED,
                        trAnywhere("会话有新消息，本次不发送"),
                        clock(),
                    )
                    return ProactiveRunResult(
                        if (manual) null else 15L + random.nextInt(0, 16),
                        ProactiveOutcome.SKIPPED,
                        trAnywhere("会话有新消息，本次已取消"),
                    )
                }
                val timestamp = clock()
                if (!manual) {
                    proactiveRepository.markSent(session.id, timestamp)
                } else {
                    proactiveRepository.markAttempt(timestamp)
                }
                val notified = latestSettings.notifyEnabled &&
                    notifier.post(session.id, session.title, result.content)
                val preview = result.content.replace('\n', ' ').trim().take(32)
                log(session.id, session.title, ProactiveOutcome.SENT, preview, timestamp)
                val message = when {
                    manual && !latestSettings.notifyEnabled -> trAnywhere("已写入会话，系统通知未开启")
                    manual && !notified -> trAnywhere("已写入会话，但系统通知未授权")
                    else -> trAnywhere("已发送到「%1\$s」", session.title)
                }
                ProactiveRunResult(
                    if (manual) null else randomDelay(latestSettings),
                    ProactiveOutcome.SENT,
                    message,
                )
            }
        }
    }

    /** 优先避开上一次刚发过的会话，多会话时轮换更自然 */
    private fun pickCandidate(
        candidates: List<ChatSession>,
        runtime: com.lumina.chat.data.model.ProactiveRuntime,
    ): ChatSession {
        val lastSessionId = runtime.sessionStates
            .maxByOrNull { it.value.lastSentAt }
            ?.takeIf { it.value.lastSentAt > 0L }
            ?.key
        val pool = if (candidates.size > 1 && lastSessionId != null) {
            candidates.filter { it.id != lastSessionId }.ifEmpty { candidates }
        } else {
            candidates
        }
        return pool[random.nextInt(pool.size)]
    }

    private fun randomDelay(settings: ProactiveSettings): Long =
        ProactivePlanner.randomDelayMinutes(settings, random)

    private fun log(
        sessionId: String,
        sessionTitle: String,
        outcome: ProactiveOutcome,
        detail: String,
        timestamp: Long,
    ) {
        proactiveRepository.appendLog(
            ProactiveLogEntry(
                id = "plog-$timestamp-${UUID.randomUUID()}",
                timestamp = timestamp,
                sessionId = sessionId,
                sessionTitle = sessionTitle.ifBlank { GLOBAL_TITLE },
                outcome = outcome,
                detail = detail,
            ),
        )
    }

    companion object {
        const val GLOBAL_TITLE = "主动消息"
        const val RECENT_ACTIVE_WINDOW_MS = 3 * 60_000L
        const val FAILURE_RETRY_MINUTES = 30L
    }
}

/** 主动回复按用户的分段设置拆成多条消息，与普通回复保持一致的阅读节奏 */
internal fun splitProactiveContent(content: String, segmented: Boolean): List<String> {
    val trimmed = content.trim()
    if (trimmed.isEmpty()) return emptyList()
    if (!segmented) return listOf(trimmed)
    val segmenter = ReplySegmenter()
    segmenter.append(trimmed)
    val result = mutableListOf<String>()
    while (true) {
        val ready = segmenter.extractReady() ?: break
        if (ready.isNotBlank()) result += ready
    }
    segmenter.flush()?.takeIf { it.isNotBlank() }?.let { result += it }
    return result.ifEmpty { listOf(trimmed) }
}