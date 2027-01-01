package com.lumina.chat.data

import com.lumina.chat.core.i18n.isEnglishNow
import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.data.mcp.McpClientManager
import com.lumina.chat.data.mcp.McpToolBinding
import com.lumina.chat.data.mcp.McpToolCallResult
import com.lumina.chat.data.mcp.McpToolCodec
import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.MAX_REPLY_RETRIES
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import com.lumina.chat.data.model.ProactiveReplyResult
import com.lumina.chat.data.model.SessionMemory
import com.lumina.chat.data.model.ToolCallRecord
import com.lumina.chat.data.model.ToolCallStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** 某会话正在进行的 AI 生成 */
data class ActiveGeneration(
    val sessionId: String,
    val replyTo: String,
    val retryCount: Int,
    val model: String,
    /** 开始时间，用于多会话同时生成时确定哪一条是最近发起的（实况通知优先展示） */
    val startedAt: Long = 0L,
)

/** 聊天页短暂提示（用于 Miuix Snackbar 展示自动重试、重试成功等状态） */
data class ChatNotice(
    val sessionId: String,
    val text: String,
)

/** 单次生成失败（内部流转用） */
private class GenerationFailure(
    val error: String,
    val retryable: Boolean,
) : Exception(error)

/**
 * 应用级会话生成引擎：生成任务不绑定页面生命周期，离开会话页仍会继续；
 * 负责流式接收、分段回复、停止生成、失败自动重试（最多 [MAX_REPLY_RETRIES] 次）、
 * 按是否含图片在「主模型 / 视图模型」间切换与上下文组装。
 */
class ChatEngine(
    private val repository: ChatRepository,
    private val settingsRepository: AiSettingsRepository,
    private val aiService: AiService,
    private val profileRepository: UserProfileRepository,
    private val mcpClientManager: McpClientManager? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    /** 用户在任何会话发出消息后的回调：主动消息据此清零该会话的连续未回复计数 */
    private val onUserMessage: (String) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()

    /** 串行化各会话的记忆整理请求，避免同一时刻多次压缩互相覆盖 */
    private val memoryUpdateMutex = Mutex()

    private val _generating = MutableStateFlow<Map<String, ActiveGeneration>>(emptyMap())
    val generating: StateFlow<Map<String, ActiveGeneration>> = _generating.asStateFlow()

    private val _notices = MutableSharedFlow<ChatNotice>(extraBufferCapacity = 16)
    val notices: SharedFlow<ChatNotice> = _notices.asSharedFlow()

    private fun notify(sessionId: String, text: String) {
        _notices.tryEmit(ChatNotice(sessionId, text))
    }

    /** 发送用户消息并开始生成回复；[imagePath] 为用户附带照片的本地路径 */
    fun sendMessage(sessionId: String, text: String, imagePath: String? = null) {
        val content = text.trim()
        if (content.isEmpty() && imagePath == null) return
        if (_generating.value.containsKey(sessionId)) return
        val userMessage = repository.appendMessage(
            sessionId = sessionId,
            role = MessageRole.User,
            content = content,
            imagePath = imagePath,
        ) ?: return
        onUserMessage(sessionId)
        startReply(sessionId, userMessage)
    }

    /** 用户点击停止：取消请求（包括自动重试等待），保留已输出内容并标记为已停止 */
    fun stop(sessionId: String) {
        jobs[sessionId]?.cancel()
    }

    fun isGenerating(sessionId: String): Boolean = _generating.value.containsKey(sessionId)

    /**
     * 主动消息：基于当前会话角色、长期记忆与最近历史生成一条新消息。
     *
     * - 不调用 MCP 工具、不写实况通知、不修改会话（由调用方校验会话版本后统一写入）；
     * - 触发提示只作为临时 user turn 进入请求，不保存到聊天记录；
     * - 模型只回复 `[PASS]` 时返回 [ProactiveReplyResult.Silent]；
     * - 单次超时 90 秒，最多重试 2 次。
     */
    suspend fun generateProactiveReply(sessionId: String): ProactiveReplyResult {
        val config = settingsRepository.config.value
        validateAiConfig(config)?.let { problem ->
            return ProactiveReplyResult.Failure(trAnywhere("无法发送：%1\$s", problem))
        }
        val session = repository.sessions.value.firstOrNull { it.id == sessionId }
            ?: return ProactiveReplyResult.Failure(trAnywhere("会话不存在"))
        val messages = repository.messagesBySession.value[sessionId].orEmpty()
        val now = clock()
        val lastUser = messages.lastOrNull { it.role == MessageRole.User }
        val triggerPrompt = buildProactiveTriggerPrompt(now, lastUser?.timestamp)
        val turns = try {
            buildProactiveTurns(sessionId, session.memory.coveredMessageId) +
                AiTurn(role = "user", content = triggerPrompt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return ProactiveReplyResult.Failure(trAnywhere("读取会话失败：%1\$s", t.message ?: t.javaClass.simpleName))
        }
        val systemPrompt = buildSystemPrompt(
            english = isEnglishNow(),
            session = session,
            profile = profileRepository.profile.value,
            nowMillis = now,
            includeCurrentTime = config.timeAwareness,
            mcpTools = emptyList(),
            sessionFirstMessage = firstUserMessageOf(messages),
            sessionMemory = session.memory,
        )
        var lastError = trAnywhere("生成失败")
        for (attempt in 0..PROACTIVE_MAX_RETRIES) {
            try {
                val content = withTimeout(PROACTIVE_TIMEOUT_MS) {
                    collectProactiveReply(config, systemPrompt, turns)
                }
                if (content.isBlank()) {
                    lastError = trAnywhere("模型返回了空内容")
                } else if (isProactivePassReply(content)) {
                    return ProactiveReplyResult.Silent
                } else {
                    return ProactiveReplyResult.Reply(content)
                }
            } catch (timeout: TimeoutCancellationException) {
                lastError = trAnywhere("请求超时")
            } catch (ce: CancellationException) {
                throw ce
            } catch (failure: GenerationFailure) {
                lastError = failure.error
                if (!failure.retryable) return ProactiveReplyResult.Failure(lastError)
            } catch (aiError: AiException) {
                lastError = aiError.message ?: trAnywhere("请求失败")
                if (!aiError.retryable) return ProactiveReplyResult.Failure(lastError)
            } catch (t: Throwable) {
                lastError = trAnywhere("生成失败：%1\$s", t.message ?: t.javaClass.simpleName)
            }
            if (attempt < PROACTIVE_MAX_RETRIES) delay(PROACTIVE_RETRY_DELAY_MS)
        }
        return ProactiveReplyResult.Failure(lastError)
    }

    private suspend fun collectProactiveReply(
        config: AiConfig,
        systemPrompt: String,
        turns: List<AiTurn>,
    ): String {
        val output = StringBuilder()
        var finishReason: String? = null
        aiService.streamChat(
            config = config,
            systemPrompt = systemPrompt,
            turns = turns,
            tools = emptyList(),
        ).collect { event ->
            when (event) {
                is AiStreamEvent.Text -> output.append(event.delta)
                is AiStreamEvent.ToolCalls ->
                    throw GenerationFailure(trAnywhere("主动消息不允许调用工具"), retryable = false)
                is AiStreamEvent.WebSearchStarted, is AiStreamEvent.WebSearchCompleted -> Unit
                is AiStreamEvent.Finished -> finishReason = event.reason
            }
        }
        ensureCompleteFinish(finishReason)
        return output.toString().trim()
    }

    private fun startReply(sessionId: String, userMessage: ChatMessage) {
        val config = settingsRepository.config.value
        val generation = ActiveGeneration(
            sessionId = sessionId,
            replyTo = userMessage.id,
            retryCount = 0,
            model = config.model,
            startedAt = clock(),
        )
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                runWithAutoRetry(sessionId, userMessage, config)
            } catch (ce: CancellationException) {
                withContext(NonCancellable) {
                    finalizeStopped(sessionId, userMessage.id)
                }
                throw ce
            } catch (t: Throwable) {
                val message = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                val keptPartial = finalizeFailure(
                    sessionId = sessionId,
                    replyTo = userMessage.id,
                    retryCount = 0,
                    modelLabel = config.model,
                    error = trAnywhere("生成失败：%1\$s", message),
                )
                notify(sessionId, if (keptPartial) trAnywhere("生成中断，已保留已生成内容") else trAnywhere("生成失败：%1\$s", message))
            }
        }
        // 先登记再启动：即使任务在 start 前被取消或同步结束，完成回调也能正确清理状态
        job.invokeOnCompletion {
            jobs.remove(sessionId, job)
            _generating.update { it - sessionId }
        }
        jobs[sessionId] = job
        _generating.update { it + (sessionId to generation) }
        job.start()
    }

    /**
     * 自动重试主循环：
     * - 校验配置 / 组装上下文（含图片时自动切换到视图模型）；
     * - 可重试错误（网络、超时、429、5xx 等）自动重试，最多 [MAX_REPLY_RETRIES] 次，期间通过 [notices] 推送提示；
     * - 每次重试前清理上一次的半成品回复，重试成功后提示恢复；不可重试错误（如 401）直接落失败气泡。
     */
    private suspend fun runWithAutoRetry(
        sessionId: String,
        userMessage: ChatMessage,
        config: AiConfig,
    ) {
        validateAiConfig(config)?.let { problem ->
            appendFailure(sessionId, userMessage.id, 0, config.model, trAnywhere("无法发送：%1\$s", problem))
            notify(sessionId, trAnywhere("无法发送：%1\$s", problem))
            return
        }

        val session = repository.sessions.value.firstOrNull { it.id == sessionId }
        // 系统提示词与原文上下文共用同一份记忆快照，避免后台刚好完成一次记忆更新时两边不一致
        val turns = buildTurns(sessionId, userMessage, session?.memory?.coveredMessageId) ?: return
        val hasImage = turns.any { it.imageDataUrl != null }
        val isImageTurn = userMessage.imagePath != null
        val model = if (hasImage) config.effectiveVisionModel.trim() else config.model.trim()
        if (hasImage && model.isBlank()) {
            val problem = trAnywhere("当前未配置视图模型，请在「设置 → 模型服务」中填写支持图片输入的模型")
            appendFailure(sessionId, userMessage.id, 0, config.model, problem)
            notify(sessionId, trAnywhere("未配置视图模型，无法识别图片"))
            return
        }
        val effectiveConfig = config.copy(model = model)
        _generating.update { map ->
            map[sessionId]?.let { map + (sessionId to it.copy(model = model)) } ?: map
        }
        // MCP 工具在发送前准备：连接失败只记录在设置页，不阻塞普通对话
        val toolBindings = try {
            val tools = mcpClientManager?.availableTools().orEmpty()
            McpToolCodec.buildBindings(tools)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            emptyList()
        }
        val sessionMessages = repository.messagesBySession.value[sessionId].orEmpty()
        val systemPrompt = buildSystemPrompt(
            english = isEnglishNow(),
            session = session,
            profile = profileRepository.profile.value,
            nowMillis = clock(),
            includeCurrentTime = config.timeAwareness,
            mcpTools = toolBindings,
            sessionFirstMessage = firstUserMessageOf(sessionMessages),
            sessionMemory = session?.memory,
        )

        var attempt = 0
        while (true) {
            if (repository.sessions.value.none { it.id == sessionId }) return
            try {
                executeGeneration(
                    sessionId = sessionId,
                    replyTo = userMessage.id,
                    retryCount = attempt,
                    config = effectiveConfig,
                    turns = turns,
                    segmented = config.segmentedReply,
                    systemPrompt = systemPrompt,
                    toolBindings = toolBindings,
                )
                // 回复已完整结束：后台增量压缩较早的会话内容为本会话长期记忆，不阻塞 UI，也不影响重试
                scheduleMemoryUpdate(sessionId, config)
                if (attempt > 0) {
                    notify(sessionId, if (isImageTurn) trAnywhere("视图模型重试成功") else trAnywhere("重试成功"))
                }
                return
            } catch (ce: CancellationException) {
                throw ce
            } catch (failure: GenerationFailure) {
                val canRetry = failure.retryable && attempt < MAX_REPLY_RETRIES
                if (canRetry) {
                    // 重试期间保留上一次已输出的气泡；
                    // 新一次尝试真正收到内容时再由 executeGeneration 替换旧内容。
                    val next = attempt + 1
                    _generating.update { map ->
                        map[sessionId]?.let { map + (sessionId to it.copy(retryCount = next, model = model)) } ?: map
                    }
                    val prefix = if (isImageTurn) trAnywhere("识图请求失败") else trAnywhere("请求失败")
                    notify(sessionId, trAnywhere("%1\$s，正在自动重试（%2\$d/%3\$d）…", prefix, next, MAX_REPLY_RETRIES))
                    delay(RETRY_DELAY_MS)
                    attempt = next
                } else {
                    val finalError = if (failure.retryable && attempt >= MAX_REPLY_RETRIES) {
                        trAnywhere("%1\$s（已自动重试 %2\$d 次）", failure.error, MAX_REPLY_RETRIES)
                    } else {
                        failure.error
                    }
                    val keptPartial = finalizeFailure(sessionId, userMessage.id, attempt, model, finalError)
                    notify(
                        sessionId,
                        when {
                            keptPartial -> trAnywhere("生成中断，已保留已生成内容")
                            failure.retryable && attempt >= MAX_REPLY_RETRIES ->
                                trAnywhere("已自动重试 %1\$d 次，仍然失败", MAX_REPLY_RETRIES)
                            else -> trAnywhere("请求失败：%1\$s", failure.error.take(36))
                        },
                    )
                    return
                }
            }
        }
    }

    /** 执行一次完整生成（含最多 5 轮 MCP 工具调用）；失败时抛出 [GenerationFailure] 由外层统一清理与决定是否重试 */
    private suspend fun executeGeneration(
        sessionId: String,
        replyTo: String,
        retryCount: Int,
        config: AiConfig,
        turns: List<AiTurn>,
        segmented: Boolean,
        systemPrompt: String,
        toolBindings: List<McpToolBinding>,
    ) {
        val modelLabel = config.model.trim()
        val segmenter = ReplySegmenter()
        val accumulated = StringBuilder()
        var activeId: String? = null
        var emittedAny = false
        var clearedPrevious = false
        val conversation = turns.toMutableList()
        val toolDefinitions = toolBindings.map { it.definition }
        val toolByExposedName = toolBindings.associateBy { it.exposedName }
        // 历史里已有的 tool_call id 也纳入去重，避免部分网关拒绝跨轮重复的 tool_call_id
        val usedCallIds = turns.flatMap { it.toolCalls }.map { it.id }.toMutableSet()
        var toolRound = 0

        suspend fun clearPreviousOnce() {
            if (!clearedPrevious && retryCount > 0) {
                clearAssistantReply(sessionId, replyTo)
                clearedPrevious = true
            }
        }

        suspend fun appendActive(
            content: String,
            status: MessageStatus = MessageStatus.STREAMING,
            toolCalls: List<ToolCallRecord> = emptyList(),
            webSearchUsed: Boolean = false,
            webSearchRunning: Boolean = false,
            webSearchFailed: Boolean = false,
            webSources: List<com.lumina.chat.data.model.WebSearchSource> = emptyList(),
        ): String? {
            clearPreviousOnce()
            val message = repository.appendMessage(
                sessionId = sessionId,
                role = MessageRole.Assistant,
                content = content,
                status = status,
                model = modelLabel,
                replyTo = replyTo,
                retryCount = retryCount,
                toolCalls = toolCalls,
                webSearchUsed = webSearchUsed,
                webSearchRunning = webSearchRunning,
                webSearchFailed = webSearchFailed,
                webSources = webSources,
            ) ?: return null
            return message.id
        }

        suspend fun ensureSessionAlive() {
            if (repository.sessions.value.none { it.id == sessionId }) {
                throw CancellationException(trAnywhere("会话已删除"))
            }
        }

        suspend fun handleSegmentedDelta(delta: String) {
            segmenter.append(delta)
            while (true) {
                ensureSessionAlive()
                val ready = segmenter.extractReady() ?: break
                if (activeId != null) {
                    repository.updateMessage(sessionId, activeId!!, persist = true) { msg ->
                        msg.copy(content = ready, status = MessageStatus.COMPLETED)
                    }
                } else {
                    appendActive(ready, MessageStatus.COMPLETED)
                }
                activeId = null
                emittedAny = true
                // 像微信一样逐条发送：上一条定稿后稍作停顿再出现下一条
                delay(SEGMENT_PAUSE_MS)
            }
            val pending = segmenter.pendingText()
            if (pending.isNotBlank()) {
                if (activeId == null) {
                    activeId = appendActive(pending)
                } else {
                    repository.updateMessage(sessionId, activeId!!, persist = false) { msg ->
                        msg.copy(content = pending)
                    }
                }
            }
        }

        suspend fun handleTextDelta(delta: String) {
            if (segmented) {
                handleSegmentedDelta(delta)
            } else {
                accumulated.append(delta)
                val content = accumulated.toString().trim()
                if (content.isNotEmpty()) {
                    if (activeId == null) {
                        activeId = appendActive(content)
                    } else {
                        repository.updateMessage(sessionId, activeId!!, persist = false) { msg ->
                            msg.copy(content = content)
                        }
                    }
                }
            }
        }

        // 联网搜索可能先于正文返回：先建一个带搜索状态的占位气泡，正文到达后原地填充
        suspend fun ensureWebSearchMessage(): String {
            activeId?.let { return it }
            val id = appendActive(
                content = "",
                webSearchUsed = true,
                webSearchRunning = true,
            ) ?: throw GenerationFailure(trAnywhere("无法保存联网搜索记录"), retryable = false)
            activeId = id
            return id
        }

        suspend fun handleWebSearchStarted() {
            val id = ensureWebSearchMessage()
            repository.updateMessage(sessionId, id, persist = true) { msg ->
                msg.copy(
                    webSearchUsed = true,
                    webSearchRunning = true,
                    webSearchFailed = false,
                )
            }
        }

        suspend fun handleWebSearchCompleted(sources: List<com.lumina.chat.data.model.WebSearchSource>, failed: Boolean) {
            val id = ensureWebSearchMessage()
            repository.updateMessage(sessionId, id, persist = true) { msg ->
                val merged = mergeWebSearchSources(msg.webSources, sources)
                msg.copy(
                    webSearchUsed = true,
                    webSearchRunning = false,
                    webSearchFailed = if (merged.isNotEmpty()) false else msg.webSearchFailed || failed,
                    webSources = merged,
                )
            }
        }

        try {
            var separatorPending = false
            while (true) {
                var pendingCalls: List<AiToolCall> = emptyList()
                var finishReason: String? = null
                val roundText = StringBuilder()
                aiService.streamChat(
                    config = config,
                    systemPrompt = systemPrompt,
                    turns = conversation.toList(),
                    tools = toolDefinitions,
                    webSearch = config.webSearchEnabled,
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Text -> {
                            if (event.delta.isNotEmpty()) {
                                if (separatorPending) {
                                    separatorPending = false
                                    handleTextDelta("\n\n")
                                }
                                roundText.append(event.delta)
                                handleTextDelta(event.delta)
                            }
                        }
                        is AiStreamEvent.WebSearchStarted -> handleWebSearchStarted()
                        is AiStreamEvent.WebSearchCompleted -> handleWebSearchCompleted(event.sources, event.failed)
                        is AiStreamEvent.ToolCalls -> pendingCalls = event.calls
                        is AiStreamEvent.Finished -> finishReason = event.reason
                    }
                }
                if (pendingCalls.isEmpty()) {
                    ensureCompleteFinish(finishReason)
                    break
                }
                if (toolRound >= MAX_TOOL_ROUNDS) {
                    throw GenerationFailure(
                        trAnywhere("工具调用轮数已达上限（%1\$d 轮），已停止", MAX_TOOL_ROUNDS),
                        retryable = false,
                    )
                }
                val calls = pendingCalls.mapIndexed { index, call ->
                    val baseId = call.id.takeIf { it.isNotBlank() }
                        ?: "mcp_call_${clock()}_${toolRound}_$index"
                    var uniqueId = baseId
                    var suffix = 1
                    while (!usedCallIds.add(uniqueId)) {
                        uniqueId = "${baseId}_${suffix++}"
                    }
                    call.copy(id = uniqueId)
                }
                conversation += AiTurn(
                    role = "assistant",
                    content = roundText.toString().trim(),
                    toolCalls = calls,
                )
                calls.forEach { call ->
                    ensureSessionAlive()
                    val binding = toolByExposedName[call.name]
                    val record = ToolCallRecord(
                        id = call.id,
                        requestedName = call.name,
                        serverName = binding?.tool?.serverName.orEmpty(),
                        toolName = binding?.tool?.name ?: call.name,
                        description = binding?.tool?.description.orEmpty(),
                        arguments = call.arguments,
                        status = ToolCallStatus.RUNNING,
                    )
                    // 工具卡片与 AI 回复放在同一条消息里实时更新：先显示「调用中」，拿到结果后原地刷新，
                    // 并随聊天记录持久化。
                    var messageId = activeId
                    if (messageId == null) {
                        messageId = appendActive("", toolCalls = listOf(record))
                        if (messageId == null) {
                            throw GenerationFailure(trAnywhere("无法保存工具调用记录"), retryable = false)
                        }
                        activeId = messageId
                    } else {
                        repository.updateMessage(sessionId, messageId, persist = true) { msg ->
                            msg.copy(toolCalls = msg.toolCalls + record)
                        }
                    }
                    val startedNs = System.nanoTime()
                    val result: McpToolCallResult = if (binding == null) {
                        McpToolCallResult(trAnywhere("未知工具：%1\$s", call.name), isError = true)
                    } else {
                        try {
                            mcpClientManager?.callTool(binding.tool, call.arguments)
                                ?: McpToolCallResult(trAnywhere("MCP 服务未初始化"), isError = true)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            McpToolCallResult(
                                trAnywhere("工具调用失败：%1\$s", t.message ?: t.javaClass.simpleName),
                                isError = true,
                            )
                        }
                    }
                    val durationMs = (System.nanoTime() - startedNs) / 1_000_000
                    val storedResult = truncateForStorage(
                        result.text.trim().ifBlank {
                            if (result.isError) trAnywhere("工具返回错误") else trAnywhere("（工具返回为空）")
                        },
                    )
                    val finishedRecord = record.copy(
                        result = storedResult,
                        status = if (result.isError) ToolCallStatus.ERROR else ToolCallStatus.SUCCESS,
                        durationMs = durationMs,
                    )
                    repository.updateMessage(sessionId, messageId, persist = true) { msg ->
                        msg.copy(
                            toolCalls = msg.toolCalls.map { existing ->
                                if (existing.id == record.id) finishedRecord else existing
                            },
                        )
                    }
                    conversation += AiTurn(
                        role = "tool",
                        content = toolResultForModel(result),
                        toolCallId = call.id,
                    )
                }
                // 工具执行完、模型继续输出正文前留一个段落间隔，避免「我先查一下…结果…」黏成一段
                separatorPending = true
                toolRound += 1
            }

            ensureSessionAlive()
            if (segmented) {
                val rest = segmenter.flush()
                if (rest != null) {
                    if (activeId != null) {
                        repository.updateMessage(sessionId, activeId!!, persist = true) { msg ->
                            msg.copy(content = rest, status = MessageStatus.COMPLETED)
                        }
                    } else {
                        appendActive(rest, MessageStatus.COMPLETED)
                    }
                    activeId = null
                    emittedAny = true
                } else if (activeId != null) {
                    repository.updateMessage(sessionId, activeId!!, persist = true) { msg ->
                        msg.copy(status = MessageStatus.COMPLETED)
                    }
                    activeId = null
                    emittedAny = true
                }
                if (!emittedAny) {
                    throw GenerationFailure(trAnywhere("模型返回了空内容"), retryable = true)
                }
            } else {
                if (activeId != null) {
                    repository.updateMessage(sessionId, activeId!!, persist = true) { msg ->
                        msg.copy(content = msg.content.trim(), status = MessageStatus.COMPLETED)
                    }
                } else {
                    throw GenerationFailure(trAnywhere("模型返回了空内容"), retryable = true)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (failure: GenerationFailure) {
            throw failure
        } catch (aiError: AiException) {
            throw GenerationFailure(aiError.message ?: trAnywhere("请求失败"), aiError.retryable)
        } catch (t: Throwable) {
            val message = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            throw GenerationFailure(trAnywhere("生成失败：%1\$s", message), retryable = true)
        }
    }

    /**
     * 回复完成后在后台增量更新本会话长期记忆：
     * - 只压缩「除最近保留轮次之外」的较早对话，最近内容仍以原始消息发送；
     * - 用当前模型做一次短请求，输出覆盖到 plan.coveredMessageId；
     * - 清理会话或记忆版本变化时放弃结果，失败静默保留旧记忆。
     */
    private fun scheduleMemoryUpdate(sessionId: String, config: AiConfig) {
        scope.launch {
            memoryUpdateMutex.withLock {
                val session = repository.sessions.value.firstOrNull { it.id == sessionId } ?: return@withLock
                val messages = repository.messagesBySession.value[sessionId].orEmpty()
                val plan = SessionMemoryEngine.planUpdate(session.memory, messages) ?: return@withLock
                val raw = try {
                    withTimeout(MEMORY_UPDATE_TIMEOUT_MS) {
                        val output = StringBuilder()
                        aiService.streamChat(
                            config = config,
                            systemPrompt = SessionMemoryEngine.MEMORY_SYSTEM_PROMPT,
                            turns = listOf(AiTurn(role = "user", content = SessionMemoryEngine.buildRequestPrompt(plan))),
                            tools = emptyList(),
                        ).collect { event ->
                            if (event is AiStreamEvent.Text) output.append(event.delta)
                        }
                        output.toString()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: TimeoutCancellationException) {
                    return@withLock
                } catch (_: Throwable) {
                    return@withLock
                }
                val draft = SessionMemoryEngine.parseDraft(raw) ?: return@withLock
                val latest = repository.sessions.value.firstOrNull { it.id == sessionId } ?: return@withLock
                // 整理期间会话被清空 / 删除，或已有更新版本的记忆：放弃本次结果，避免覆盖
                if (latest.memory != session.memory) return@withLock
                val latestMessages = repository.messagesBySession.value[sessionId].orEmpty()
                if (latestMessages.none { it.id == plan.coveredMessageId }) return@withLock
                repository.updateSessionMemory(
                    sessionId = sessionId,
                    memory = SessionMemory(
                        summary = draft.summary,
                        facts = draft.facts,
                        coveredMessageId = plan.coveredMessageId,
                        updatedAt = clock(),
                    ),
                )
            }
        }
    }

    /** 工具结果落盘展示用：保留足够排查的正文，避免超长结果把本地记录撑得过大 */
    private fun truncateForStorage(text: String): String =
        if (text.length <= MAX_TOOL_RESULT_STORAGE_CHARS) {
            text
        } else {
            text.take(MAX_TOOL_RESULT_STORAGE_CHARS) + trAnywhere("\n…（内容过长，已截断）")
        }

    /** 把仍在调用中的工具记录标记为中断，避免停止/失败后卡片一直转圈 */
    private fun settleRunningTools(sessionId: String, replyTo: String, reason: String) {
        val messages = repository.messagesBySession.value[sessionId].orEmpty()
        messages.filter {
            it.role == MessageRole.Assistant && it.replyTo == replyTo && it.toolCalls.any { call ->
                call.status == ToolCallStatus.RUNNING
            }
        }.forEach { message ->
            repository.updateMessage(sessionId, message.id, persist = true) { msg ->
                msg.copy(
                    toolCalls = msg.toolCalls.map { call ->
                        if (call.status == ToolCallStatus.RUNNING) {
                            call.copy(status = ToolCallStatus.ERROR, result = reason)
                        } else {
                            call
                        }
                    },
                )
            }
        }
    }

    /** 把 MCP 工具结果转成回传给模型的内容：明确错误标记并限制长度，避免撑爆上下文 */
    private fun toolResultForModel(result: McpToolCallResult): String {
        val body = result.text.trim().ifBlank { if (result.isError) trAnywhere("工具返回错误") else trAnywhere("（工具返回为空）") }
        val prefixed = if (result.isError) {
            val failurePrefix = trAnywhere("工具调用失败：")
            val errorText = trAnywhere("工具返回错误")
            val stripped = body.removePrefix(failurePrefix).removePrefix(errorText)
            if (stripped.isBlank() || stripped != body) body else trAnywhere("工具返回错误：%1\$s", body)
        } else {
            body
        }
        return if (prefixed.length <= MAX_TOOL_RESULT_CHARS) {
            prefixed
        } else {
            prefixed.take(MAX_TOOL_RESULT_CHARS) + trAnywhere("\n…（内容过长，已截断）")
        }
    }

    private fun clearAssistantReply(sessionId: String, replyTo: String) {
        repository.deleteMessages(sessionId) { message ->
            message.role == MessageRole.Assistant && message.replyTo == replyTo
        }
    }

    /**
     * 保存失败状态：若本次回复已有流式中的半截气泡，原地标记为 [MessageStatus.FAILED]，
     * 保留已输出内容并把错误挂在气泡内；若已有完整分段则在其后追加错误气泡。
     * 返回本次是否保留了已生成内容（用于 Snackbar 提示）。
     */
    private fun finalizeFailure(
        sessionId: String,
        replyTo: String,
        retryCount: Int,
        modelLabel: String,
        error: String,
    ): Boolean {
        settleRunningTools(sessionId, replyTo, trAnywhere("生成中断"))
        val assistants = repository.messagesBySession.value[sessionId].orEmpty().filter {
            it.role == MessageRole.Assistant && it.replyTo == replyTo
        }
        val keptPartial = assistants.any { it.content.isNotBlank() }
        val streaming = assistants.lastOrNull { it.status == MessageStatus.STREAMING }
        if (streaming != null) {
            repository.updateMessage(sessionId, streaming.id, persist = true) { msg ->
                msg.copy(
                    status = MessageStatus.FAILED,
                    error = error,
                    retryCount = retryCount,
                    model = modelLabel,
                    webSearchRunning = false,
                )
            }
            return keptPartial
        }
        appendFailure(sessionId, replyTo, retryCount, modelLabel, error)
        return keptPartial
    }

    private fun appendFailure(
        sessionId: String,
        replyTo: String,
        retryCount: Int,
        modelLabel: String,
        error: String,
    ) {
        repository.appendMessage(
            sessionId = sessionId,
            role = MessageRole.Assistant,
            content = "",
            status = MessageStatus.FAILED,
            error = error,
            model = modelLabel,
            replyTo = replyTo,
            retryCount = retryCount,
        )
    }

    /** 取消时保留已生成的分段 / 半截内容并标记为已停止 */
    private fun finalizeStopped(sessionId: String, replyTo: String) {
        settleRunningTools(sessionId, replyTo, trAnywhere("已停止"))
        val messages = repository.messagesBySession.value[sessionId].orEmpty()
        val assistantMessages = messages.filter {
            it.role == MessageRole.Assistant && it.replyTo == replyTo &&
                (it.status == MessageStatus.STREAMING || it.status == MessageStatus.COMPLETED)
        }
        val active = assistantMessages.lastOrNull { it.status == MessageStatus.STREAMING }
            ?: assistantMessages.lastOrNull()
            ?: return
        repository.updateMessage(sessionId, active.id, persist = true) { msg ->
            msg.copy(status = MessageStatus.STOPPED, webSearchRunning = false)
        }
    }

    /**
     * 流异常结束时的兜底：
     * - 有的网关在流里只返回 finish_reason 就断开，部分异常网关甚至什么都不给；
     * - 这里识别「工具调用不完整 / 长度截断 / 重复截断 / 内容过滤」，
     *   避免把半句话当成完整回复静默定格在聊天页。
     */
    private fun ensureCompleteFinish(reason: String?) {
        when (reason?.trim()?.lowercase()) {
            null, "", "stop", "end_turn" -> Unit
            "tool_calls", "tool_use" ->
                throw GenerationFailure(trAnywhere("模型调用了工具但调用信息不完整，正在重试"), retryable = true)
            "length", "max_tokens" ->
                throw GenerationFailure(trAnywhere("回复达到长度上限被截断，内容不完整"), retryable = true)
            "content_filter" ->
                throw GenerationFailure(trAnywhere("回复被服务商的内容安全策略截断"), retryable = false)
            "repetition_truncation" ->
                throw GenerationFailure(
                    trAnywhere("服务商检测到重复内容并截断了回复，请重试或开始新对话"),
                    retryable = false,
                )
            else -> Unit
        }
    }

    /** 取本会话最早的一条用户消息，写入系统提示词作为判断「第一句话」的可靠依据 */
    private fun firstUserMessageOf(messages: List<ChatMessage>): String? {
        val first = messages.firstOrNull {
            it.role == MessageRole.User && (it.content.isNotBlank() || it.imagePath != null)
        } ?: return null
        val text = first.content.trim().replace(WHITESPACE_REGEX, " ").take(FIRST_MESSAGE_PROMPT_CHARS)
        return when {
            text.isNotEmpty() && first.imagePath != null -> trAnywhere("%1\$s（并附有一张图片）", text)
            text.isNotEmpty() -> text
            else -> trAnywhere("（用户发送了一张图片）")
        }
    }

    /**
     * 取当前用户消息及其之前的有效历史：
     * - 先把连续的分段回复合并成一条完整 assistant 回合，避免模型模仿半句气泡；
     * - 再按最近完整用户回合裁剪上下文，保证当前用户消息始终保留；
     * - 历史 MCP 调用按标准 tool_calls / tool 消息还原。
     */
    private suspend fun buildTurns(
        sessionId: String,
        userMessage: ChatMessage,
        coveredMessageId: String?,
    ): List<AiTurn>? {
        val all = repository.messagesBySession.value[sessionId].orEmpty()
        val index = all.indexOfFirst { it.id == userMessage.id }
        if (index < 0) return null
        return buildTurnsFrom(all, index + 1, coveredMessageId)
    }

    /** 主动消息没有新的用户消息：把当前会话里已有的有效历史全部组装成 turns */
    private suspend fun buildProactiveTurns(
        sessionId: String,
        coveredMessageId: String?,
    ): List<AiTurn> {
        val all = repository.messagesBySession.value[sessionId].orEmpty()
        return buildTurnsFrom(all, all.size, coveredMessageId, includeToolTurns = false)
    }

    /**
     * 把 [all] 中区间 `[start, endExclusive)` 的原始消息整理成模型 turns：
     * - 跳过已被长期记忆覆盖的旧消息；
     * - 合并连续的分段 assistant 气泡，避免模型模仿半句；
     * - 保留历史 MCP 工具调用并裁剪最近回合。
     */
    private suspend fun buildTurnsFrom(
        all: List<ChatMessage>,
        endExclusive: Int,
        coveredMessageId: String?,
        includeToolTurns: Boolean = true,
    ): List<AiTurn> {
        val coveredIndex = coveredMessageId?.let { id -> all.indexOfFirst { it.id == id } } ?: -1
        val startIndex = if (coveredIndex >= 0) (coveredIndex + 1).coerceAtMost(endExclusive) else 0
        val history = all.subList(startIndex, endExclusive).filter { msg ->
            msg.role == MessageRole.User ||
                (msg.role == MessageRole.Assistant &&
                    (msg.content.isNotBlank() || msg.toolCalls.isNotEmpty()) &&
                    (msg.status == MessageStatus.COMPLETED || msg.status == MessageStatus.STOPPED))
        }
        val turns = mutableListOf<AiTurn>()
        for (msg in history) {
            if (msg.role == MessageRole.User) {
                val rawText = msg.content.trim()
                val imagePath = msg.imagePath
                if (rawText.isEmpty() && imagePath == null) continue
                // 照片按需读取并压缩成 data URL；历史图片同样随上下文发送，预算按 4000 字符估算
                val imageDataUrl = if (imagePath != null) {
                    ChatImageStore.readBase64DataUrl(imagePath)
                } else {
                    null
                }
                val textContent = rawText.ifEmpty {
                    when {
                        imageDataUrl != null -> trAnywhere("请看这张图片")
                        imagePath != null -> "[%1\$s]".let { trAnywhere("图片") }.let { "[$it]" }
                        else -> ""
                    }
                }
                if (textContent.isEmpty()) continue
                turns += AiTurn(role = "user", content = textContent, imageDataUrl = imageDataUrl)
            } else {
                val toolCalls = if (includeToolTurns) {
                    msg.toolCalls.filter {
                        it.status != ToolCallStatus.RUNNING && it.requestedName.isNotBlank()
                    }
                } else {
                    emptyList()
                }
                if (toolCalls.isNotEmpty()) {
                    turns += AiTurn(
                        role = "assistant",
                        content = "",
                        toolCalls = toolCalls.map { call ->
                            AiToolCall(
                                id = call.id,
                                name = call.requestedName,
                                arguments = call.arguments.ifBlank { "{}" },
                            )
                        },
                    )
                    toolCalls.forEach { call ->
                        val rawResult = call.result.orEmpty().trim().ifBlank {
                            if (call.status == ToolCallStatus.ERROR) trAnywhere("工具返回错误") else trAnywhere("（工具返回为空）")
                        }
                        val resultText = if (rawResult.length <= MAX_TOOL_HISTORY_RESULT_CHARS) {
                            rawResult
                        } else {
                            rawResult.take(MAX_TOOL_HISTORY_RESULT_CHARS) + trAnywhere("\n…（历史工具结果已截断）")
                        }
                        turns += AiTurn(role = "tool", content = resultText, toolCallId = call.id)
                    }
                }
                val rawText = msg.content.trim()
                if (rawText.isNotEmpty()) {
                    turns += AiTurn(role = "assistant", content = rawText)
                }
            }
        }
        val merged = ChatContextAssembler.mergeConsecutiveAssistantText(turns)
        return ChatContextAssembler.trimToRecentRounds(merged)
    }

    private fun buildProactiveTriggerPrompt(nowMillis: Long, lastUserAt: Long?): String {
        val zone = ZoneId.systemDefault()
        val english = isEnglishNow()
        val pattern = if (english) "MMM d, yyyy HH:mm EEEE" else "yyyy年M月d日 HH:mm EEEE"
        val locale = if (english) Locale.ENGLISH else Locale.CHINA
        val timeText = Instant.ofEpochMilli(nowMillis).atZone(zone)
            .format(DateTimeFormatter.ofPattern(pattern, locale))
        val since = if (lastUserAt == null) {
            trAnywhere("你们还没有聊过")
        } else {
            val minutes = ((nowMillis - lastUserAt).coerceAtLeast(0L) / 60_000L)
            when {
                minutes < 1 -> trAnywhere("刚刚")
                minutes < 60 -> trAnywhere("%1\$d 分钟前", minutes)
                minutes < 24 * 60 -> trAnywhere("%1\$d 小时前", minutes / 60)
                else -> trAnywhere("%1\$d 天前", minutes / (24 * 60))
            }
        }
        return buildString {
            if (english) {
                append("[Proactive message trigger]\n")
                append("Current time is ").append(timeText).append(".\n")
                append("Time since the user's last message: ").append(since).append(".\n")
                append("You are starting this conversation proactively; this is not a reply to the user. Considering your character, the current time, and this chat's long-term memory, naturally send one short proactive message in the app's language (English).\n")
                append("Rules:\n")
                append("- Do not repeat, summarize, or follow up on what was already said last turn;\n")
                append("- Do not mention the system, triggers, scheduling, prompts, or the “proactive messaging feature”;\n")
                append("- Do not pressure the user with blame, guilt-tripping, or coldness, and do not keep asking follow-up questions;\n")
                append("- If there is no good new topic, reply with only [PASS].")
            } else {
                append("【主动消息触发】\n")
                append("现在是 ").append(timeText).append("。\n")
                append("距离用户上次发言：").append(since).append("。\n")
                append("这是一次由你主动发起的对话，不是回复用户。请结合角色设定、当前时间和本会话长期记忆，自然发一条简短的主动消息。\n")
                append("要求：\n")
                append("- 不要复述、总结或追问上一轮已经说过的内容；\n")
                append("- 不要提及系统、触发、定时、提示词或“主动消息功能”；\n")
                append("- 不要用责怪、卖惨、冷落之类的话催用户回复，也不要连续追问；\n")
                append("- 如果没有合适的新话题，只回复 [PASS]。")
            }
        }
    }

    private companion object {
        const val SEGMENT_PAUSE_MS = 420L
        const val RETRY_DELAY_MS = 1_500L
        const val MAX_TOOL_ROUNDS = 5
        const val MAX_TOOL_RESULT_CHARS = 8_000
        const val MAX_TOOL_RESULT_STORAGE_CHARS = 4_000
        const val MAX_TOOL_HISTORY_RESULT_CHARS = 1_200
        const val FIRST_MESSAGE_PROMPT_CHARS = 200
        const val PROACTIVE_MAX_RETRIES = 2
        const val PROACTIVE_TIMEOUT_MS = 90_000L
        const val MEMORY_UPDATE_TIMEOUT_MS = 30_000L
        const val PROACTIVE_RETRY_DELAY_MS = 1_500L
        val WHITESPACE_REGEX = Regex("\\s+")
    }
}

/** 模型只返回 [PASS]（忽略大小写、引号、句号等包裹）时视为主动沉默 */
internal fun isProactivePassReply(text: String): Boolean {
    val normalized = text.trim()
        .trim('`', '"', '\'', '“', '”', '‘', '’', '。', '.', '!', '！', '~', '～')
        .trim()
        .uppercase(Locale.ROOT)
    return normalized == "[PASS]" || normalized == "【PASS】" || normalized == "PASS"
}