package com.lumina.chat.data

import com.lumina.chat.core.i18n.trAnywhere
import android.content.Context
import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.DEFAULT_SESSION_TITLE
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import com.lumina.chat.data.model.RolePrompt
import com.lumina.chat.data.model.SessionMemory
import com.lumina.chat.data.model.ToolCallRecord
import com.lumina.chat.data.model.ToolCallStatus
import com.lumina.chat.data.model.WebSearchSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors

/**
 * 本地文件仓库：会话与消息以 JSON 保存在应用私有目录，进程重启不丢失。
 *
 * - 流式增量（[MessageStatus.STREAMING]）只更新内存，分段完成 / 失败 / 停止时才落盘；
 * - 写入在单线程后台串行执行，先写临时文件再替换，避免写到一半损坏数据；
 * - 首次启动为空会话列表（不预置示例对话）；旧版本残留的种子会话会在读取时一并清理。
 */
class FileChatRepository(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) : ChatRepository {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val persistScope = CoroutineScope(
        SupervisorJob() + Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "lumina-chat-store").apply { isDaemon = true }
        }.asCoroutineDispatcher(),
    )

    private var idCounter = 0L

    private val _sessions: MutableStateFlow<List<ChatSession>>
    private val _messages: MutableStateFlow<Map<String, List<ChatMessage>>>
    private val _storageError = MutableStateFlow<String?>(null)

    override val sessions: StateFlow<List<ChatSession>>
    override val messagesBySession: StateFlow<Map<String, List<ChatMessage>>>
    override val storageError: StateFlow<String?> = _storageError.asStateFlow()

    override fun clearStorageError() {
        _storageError.value = null
    }

    init {
        val loaded = loadFromDisk()
        val initialSessions: List<ChatSession>
        val initialMessages: Map<String, List<ChatMessage>>
        var needsPersist = false
        when (loaded) {
            is LoadResult.Loaded -> {
                initialSessions = loaded.store.sessions
                initialMessages = loaded.store.messages
                needsPersist = loaded.store.droppedLegacySeed
            }

            LoadResult.Missing -> {
                initialSessions = emptyList()
                initialMessages = emptyMap()
            }

            is LoadResult.Corrupt -> {
                // 解析失败时保留损坏文件供恢复，绝不用空数据静默覆盖
                val backedUp = backupCorruptFile()
                initialSessions = emptyList()
                initialMessages = emptyMap()
                _storageError.value = if (backedUp) {
                    trAnywhere("聊天记录读取失败，原文件已备份")
                } else {
                    trAnywhere("聊天记录读取失败，原文件暂时无法备份")
                }
                needsPersist = backedUp
            }
        }
        _sessions = MutableStateFlow(initialSessions)
        _messages = MutableStateFlow(initialMessages)
        sessions = _sessions.asStateFlow()
        messagesBySession = _messages.asStateFlow()
        if (needsPersist) persistAsync()
    }

    private fun backupCorruptFile(): Boolean = runCatching {
        val backup = File(file.parentFile, "$FILE_NAME.corrupt-${clock()}")
        if (!file.renameTo(backup)) {
            file.copyTo(backup, overwrite = true)
            check(file.delete()) { "损坏文件删除失败" }
        }
        File(file.parentFile, "$FILE_NAME.tmp").delete()
        backup.exists()
    }.getOrDefault(false)

    @Synchronized
    private fun nextId(prefix: String): String = "$prefix-${clock()}-${idCounter++}"

    @Synchronized
    override fun createSession(title: String, rolePrompt: RolePrompt?): ChatSession {
        val session = ChatSession(
            id = nextId("s"),
            title = title.trim().ifEmpty { DEFAULT_SESSION_TITLE },
            preview = "还没有消息",
            updatedAt = clock(),
            rolePromptId = rolePrompt?.id,
            rolePromptName = rolePrompt?.name?.takeIf { it.isNotBlank() },
            rolePromptText = rolePrompt?.prompt?.takeIf { it.isNotBlank() },
            useProfileCognition = rolePrompt?.useProfileCognition ?: true,
            customCognition = rolePrompt?.customCognition?.takeIf { it.isNotBlank() },
        )
        _sessions.update { listOf(session) + it }
        _messages.update { it + (session.id to emptyList()) }
        persistAsync()
        return session
    }

    @Synchronized
    override fun renameSession(sessionId: String, title: String) {
        val normalized = title.trim().take(MAX_TITLE_LENGTH)
        if (normalized.isEmpty()) return
        _sessions.update { list ->
            list.map { if (it.id == sessionId) it.copy(title = normalized) else it }
        }
        persistAsync()
    }

    @Synchronized
    override fun deleteSession(sessionId: String) {
        _messages.value[sessionId].orEmpty().forEach { ChatImageStore.deleteFile(it.imagePath) }
        _sessions.update { list -> list.filterNot { it.id == sessionId } }
        _messages.update { it - sessionId }
        persistAsync()
    }

    @Synchronized
    override fun clearMessages(sessionId: String) {
        _messages.value[sessionId].orEmpty().forEach { ChatImageStore.deleteFile(it.imagePath) }
        _messages.update { it + (sessionId to emptyList()) }
        _sessions.update { list ->
            list.map { session ->
                if (session.id == sessionId) {
                    session.copy(
                        preview = "还没有消息",
                        updatedAt = clock(),
                        unread = 0,
                        memory = SessionMemory(),
                    )
                } else {
                    session
                }
            }.sortedByDescending { it.updatedAt }
        }
        persistAsync()
    }

    @Synchronized
    override fun appendMessage(
        sessionId: String,
        role: MessageRole,
        content: String,
        status: MessageStatus,
        error: String?,
        model: String?,
        replyTo: String?,
        retryCount: Int,
        imagePath: String?,
        toolCalls: List<ToolCallRecord>,
        webSearchUsed: Boolean,
        webSearchRunning: Boolean,
        webSearchFailed: Boolean,
        webSources: List<WebSearchSource>,
    ): ChatMessage? {
        val allowEmpty = (role == MessageRole.Assistant &&
            (status == MessageStatus.FAILED || toolCalls.isNotEmpty() || webSearchUsed || webSearchRunning)) ||
            (role == MessageRole.User && imagePath != null)
        if (content.isBlank() && !allowEmpty) return null
        if (_sessions.value.none { it.id == sessionId }) return null
        val message = ChatMessage(
            id = nextId("m"),
            role = role,
            content = content.trim(),
            timestamp = clock(),
            status = status,
            error = error,
            model = model,
            replyTo = replyTo,
            retryCount = retryCount,
            imagePath = imagePath,
            toolCalls = toolCalls,
            webSearchUsed = webSearchUsed,
            webSearchRunning = webSearchRunning,
            webSearchFailed = webSearchFailed,
            webSources = webSources,
        )
        _messages.update { map ->
            map + (sessionId to (map[sessionId].orEmpty() + message))
        }
        updateSessionMeta(sessionId, message, forcePreview = true)
        persistAsync()
        return message
    }

    @Synchronized
    override fun updateMessage(
        sessionId: String,
        messageId: String,
        persist: Boolean,
        transform: (ChatMessage) -> ChatMessage,
    ): ChatMessage? {
        var updated: ChatMessage? = null
        _messages.update { map ->
            val list = map[sessionId] ?: return@update map
            val newList = list.map { message ->
                if (message.id == messageId) {
                    transform(message).also { updated = it }
                } else {
                    message
                }
            }
            map + (sessionId to newList)
        }
        val result = updated ?: return null
        if (result.status != MessageStatus.STREAMING) {
            updateSessionMeta(sessionId, result, forcePreview = true)
        }
        if (persist) persistAsync()
        return result
    }

    @Synchronized
    override fun deleteMessages(sessionId: String, predicate: (ChatMessage) -> Boolean) {
        _messages.update { map ->
            val list = map[sessionId] ?: return@update map
            map + (sessionId to list.filterNot(predicate))
        }
        val last = _messages.value[sessionId]?.lastOrNull()
        _sessions.update { list ->
            list.map { session ->
                if (session.id != sessionId) {
                    session
                } else if (last == null) {
                    session.copy(preview = "还没有消息", updatedAt = clock(), memory = SessionMemory())
                } else {
                    session.copy(
                        preview = previewOf(last),
                        updatedAt = last.timestamp,
                    )
                }
            }.sortedByDescending { it.updatedAt }
        }
        persistAsync()
    }

    @Synchronized
    override fun updateSessionMemory(sessionId: String, memory: SessionMemory) {
        if (_sessions.value.none { it.id == sessionId }) return
        _sessions.update { list ->
            list.map { session ->
                if (session.id == sessionId) session.copy(memory = memory) else session
            }
        }
        persistAsync()
    }

    @Synchronized
    override fun appendProactiveMessages(
        sessionId: String,
        contents: List<String>,
        model: String?,
        expectedMessageCount: Int,
        expectedLastMessageId: String?,
    ): Boolean {
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return false
        val current = _messages.value[sessionId].orEmpty()
        if (current.size != expectedMessageCount || current.lastOrNull()?.id != expectedLastMessageId) {
            return false
        }
        val clean = contents.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return false
        val baseTime = clock()
        val newMessages = clean.mapIndexed { index, content ->
            ChatMessage(
                id = nextId("m"),
                role = MessageRole.Assistant,
                content = content,
                timestamp = baseTime + index,
                status = MessageStatus.COMPLETED,
                model = model,
            )
        }
        _messages.update { map ->
            map + (sessionId to (map[sessionId].orEmpty() + newMessages))
        }
        val last = newMessages.last()
        updateSessionMeta(sessionId, last, forcePreview = true)
        // updateSessionMeta 会把 unread 置 0，这里单独为后台主动消息累加未读
        _sessions.update { list ->
            list.map { item ->
                if (item.id == sessionId) item.copy(unread = session.unread + 1) else item
            }.sortedByDescending { it.updatedAt }
        }
        // Worker 可能在返回后立刻被系统回收，主动消息必须同步落盘
        persistNow()
        return true
    }

    @Synchronized
    override fun markSessionRead(sessionId: String) {
        val target = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        if (target.unread == 0) return
        _sessions.update { list ->
            list.map { session ->
                if (session.id == sessionId) session.copy(unread = 0) else session
            }
        }
        persistAsync()
    }

    private fun updateSessionMeta(sessionId: String, message: ChatMessage, forcePreview: Boolean) {
        _sessions.update { list ->
            list.map { session ->
                if (session.id != sessionId) {
                    session
                } else {
                    session.copy(
                        title = if (session.title == DEFAULT_SESSION_TITLE && message.role == MessageRole.User) {
                            message.content.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }?.take(MAX_TITLE_LENGTH)
                                ?: if (message.imagePath != null) trAnywhere("图片") else session.title
                        } else {
                            session.title
                        },
                        preview = if (forcePreview || message.status != MessageStatus.STREAMING) {
                            previewOf(message)
                        } else {
                            session.preview
                        },
                        updatedAt = message.timestamp,
                        unread = 0,
                    )
                }
            }.sortedByDescending { it.updatedAt }
        }
    }

    private fun previewOf(message: ChatMessage): String {
        if (message.imagePath != null && message.content.isBlank()) return "[图片]"
        val source = message.content.ifBlank {
            message.error.orEmpty().ifBlank {
                if (message.toolCalls.isNotEmpty()) trAnywhere("调用了 %1\$d 个工具", message.toolCalls.size) else ""
            }
        }
        return source.replace('\n', ' ').trim().take(48).ifEmpty { "还没有消息" }
    }

    // ---------------- 持久化 ----------------

    private fun persistAsync() {
        persistScope.launch { persistNow() }
    }

    @Synchronized
    private fun persistNow() {
        try {
            val root = JSONObject()
            root.put("version", 1)
            val sessionsArray = JSONArray()
            _sessions.value.forEach { sessionsArray.put(it.toJson()) }
            root.put("sessions", sessionsArray)
            val messagesObject = JSONObject()
            _messages.value.forEach { (sessionId, messages) ->
                val array = JSONArray()
                messages.forEach { array.put(it.toJson()) }
                messagesObject.put(sessionId, array)
            }
            root.put("messages", messagesObject)

            val json = root.toString()
            val temp = File(file.parentFile, "$FILE_NAME.tmp")
            temp.writeText(json)
            val tempPath = temp.toPath()
            val targetPath = file.toPath()
            try {
                Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (_: Throwable) {
            _storageError.value = trAnywhere("保存失败，请检查存储空间")
        }
    }

    private sealed interface LoadResult {
        data class Loaded(val store: LoadedStore) : LoadResult
        data object Missing : LoadResult
        data class Corrupt(val error: Throwable) : LoadResult
    }

    private data class LoadedStore(
        val sessions: List<ChatSession>,
        val messages: Map<String, List<ChatMessage>>,
        val droppedLegacySeed: Boolean,
    )

    private fun loadFromDisk(): LoadResult {
        if (!file.exists()) return LoadResult.Missing
        return try {
            val root = JSONObject(file.readText())
            val sessionsArray = root.optJSONArray("sessions")
                ?: throw IllegalStateException("缺少 sessions")
            val rawSessions = buildList {
                for (i in 0 until sessionsArray.length()) {
                    val obj = sessionsArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    add(obj.toSession(id))
                }
            }
            val legacySessions = rawSessions.filter { it.id in LEGACY_SEED_IDS }
            val sessions = rawSessions
                .filterNot { it.id in LEGACY_SEED_IDS }
                .sortedByDescending { it.updatedAt }
            val messagesObject = root.optJSONObject("messages") ?: JSONObject()
            val messages = buildMap {
                sessions.forEach { session ->
                    val array = messagesObject.optJSONArray(session.id) ?: JSONArray()
                    val list = buildList {
                        for (i in 0 until array.length()) {
                            val obj = array.optJSONObject(i) ?: continue
                            val id = obj.optString("id").trim()
                            if (id.isEmpty()) continue
                            add(obj.toMessage(id))
                        }
                    }.map { message ->
                        // 上次进程被杀时仍在流式中的消息：有内容则标记为已停止，否则标记为失败可重试
                        if (message.status == MessageStatus.STREAMING) {
                            if (message.content.isNotBlank()) {
                                message.copy(status = MessageStatus.STOPPED)
                            } else {
                                message.copy(status = MessageStatus.FAILED, error = trAnywhere("上次生成被中断，请重试"))
                            }
                        } else {
                            message
                        }
                    }
                    put(session.id, list)
                }
            }
            LoadResult.Loaded(
                LoadedStore(
                    sessions = sessions,
                    messages = messages,
                    droppedLegacySeed = legacySessions.isNotEmpty(),
                ),
            )
        } catch (t: Throwable) {
            LoadResult.Corrupt(t)
        }
    }

    private fun ChatSession.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("preview", preview)
        put("updatedAt", updatedAt)
        put("unread", unread)
        rolePromptId?.let { put("rolePromptId", it) }
        rolePromptName?.let { put("rolePromptName", it) }
        rolePromptText?.let { put("rolePromptText", it) }
        put("useProfileCognition", useProfileCognition)
        customCognition?.let { put("customCognition", it) }
        if (memory.isNotEmpty || memory.coveredMessageId != null) {
            put(
                "memory",
                JSONObject().apply {
                    put("summary", memory.summary)
                    put("facts", JSONArray().apply { memory.facts.forEach { put(it) } })
                    memory.coveredMessageId?.let { put("coveredMessageId", it) }
                    put("updatedAt", memory.updatedAt)
                },
            )
        }
    }

    private fun JSONObject.toMemory(): SessionMemory {
        val summary = optString("summary", "")
        val facts = buildList {
            val array = optJSONArray("facts") ?: return@buildList
            for (i in 0 until array.length()) {
                val text = array.optString(i, "").trim()
                if (text.isNotEmpty()) add(text)
            }
        }
        return SessionMemory(
            summary = summary,
            facts = facts,
            coveredMessageId = nullableString("coveredMessageId"),
            updatedAt = optLong("updatedAt", 0L),
        )
    }

    private fun JSONObject.toSession(id: String): ChatSession = ChatSession(
        id = id,
        title = optString("title", DEFAULT_SESSION_TITLE),
        preview = optString("preview", "还没有消息"),
        updatedAt = optLong("updatedAt", 0L),
        unread = optInt("unread", 0),
        rolePromptId = nullableString("rolePromptId"),
        rolePromptName = nullableString("rolePromptName"),
        rolePromptText = nullableString("rolePromptText"),
        useProfileCognition = optBoolean("useProfileCognition", true),
        customCognition = nullableString("customCognition"),
        memory = optJSONObject("memory")?.toMemory() ?: SessionMemory(),
    )

    private fun JSONObject.nullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null

    private fun ChatMessage.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role.name)
        put("content", content)
        put("timestamp", timestamp)
        put("status", status.name)
        error?.let { put("error", it) }
        model?.let { put("model", it) }
        replyTo?.let { put("replyTo", it) }
        put("retryCount", retryCount)
        imagePath?.let { put("imagePath", it) }
        if (toolCalls.isNotEmpty()) {
            val array = JSONArray()
            toolCalls.forEach { call ->
                array.put(
                    JSONObject().apply {
                        put("id", call.id)
                        put("requestedName", call.requestedName)
                        put("serverName", call.serverName)
                        put("toolName", call.toolName)
                        put("description", call.description)
                        put("arguments", call.arguments)
                        call.result?.let { put("result", it) }
                        put("status", call.status.name)
                        call.durationMs?.let { put("durationMs", it) }
                    },
                )
            }
            put("toolCalls", array)
        }
        if (webSearchUsed) put("webSearchUsed", true)
        if (webSearchRunning) put("webSearchRunning", true)
        if (webSearchFailed) put("webSearchFailed", true)
        if (webSources.isNotEmpty()) {
            val array = JSONArray()
            webSources.forEach { source ->
                array.put(
                    JSONObject().apply {
                        put("url", source.url)
                        if (source.title.isNotBlank()) put("title", source.title)
                    },
                )
            }
            put("webSources", array)
        }
    }

    private fun JSONObject.toMessage(id: String): ChatMessage {
        val role = runCatching { MessageRole.valueOf(optString("role", "User")) }
            .getOrDefault(MessageRole.User)
        val status = runCatching { MessageStatus.valueOf(optString("status", "COMPLETED")) }
            .getOrDefault(MessageStatus.COMPLETED)
        val toolCalls = buildList {
            val array = optJSONArray("toolCalls") ?: return@buildList
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val callStatus = runCatching {
                    ToolCallStatus.valueOf(obj.optString("status", ToolCallStatus.ERROR.name))
                }.getOrDefault(ToolCallStatus.ERROR)
                add(
                    ToolCallRecord(
                        id = obj.optString("id"),
                        requestedName = obj.optString("requestedName"),
                        serverName = obj.optString("serverName"),
                        toolName = obj.optString("toolName"),
                        description = obj.optString("description"),
                        arguments = obj.optString("arguments"),
                        result = obj.nullableString("result"),
                        status = callStatus,
                        durationMs = if (obj.has("durationMs") && !obj.isNull("durationMs")) {
                            obj.optLong("durationMs")
                        } else {
                            null
                        },
                    ),
                )
            }
        }
        val webSources = buildList {
            val array = optJSONArray("webSources") ?: return@buildList
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (url.isNotEmpty()) {
                    add(WebSearchSource(url = url, title = obj.optString("title", "")))
                }
            }
        }
        return ChatMessage(
            id = id,
            role = role,
            content = optString("content", ""),
            timestamp = optLong("timestamp", 0L),
            status = status,
            error = if (has("error") && !isNull("error")) getString("error") else null,
            model = if (has("model") && !isNull("model")) getString("model") else null,
            replyTo = if (has("replyTo") && !isNull("replyTo")) getString("replyTo") else null,
            retryCount = optInt("retryCount", 0),
            imagePath = if (has("imagePath") && !isNull("imagePath")) getString("imagePath") else null,
            toolCalls = toolCalls,
            webSearchUsed = optBoolean("webSearchUsed", false),
            webSearchRunning = optBoolean("webSearchRunning", false),
            webSearchFailed = optBoolean("webSearchFailed", false),
            webSources = webSources,
        )
    }

    // ---------------- 旧版种子会话清理 ----------------

    private companion object {
        const val FILE_NAME = "lumina_chat_store.json"
        const val MAX_TITLE_LENGTH = 30

        /** 旧版本预置的三个示例会话；升级后从本地存储中移除，避免出现在会话列表。 */
        val LEGACY_SEED_IDS = setOf("seed-lumina", "seed-design", "seed-travel")
    }
}