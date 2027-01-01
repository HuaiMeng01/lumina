package com.lumina.chat.data

import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import com.lumina.chat.data.model.RolePrompt
import com.lumina.chat.data.model.SessionMemory
import com.lumina.chat.data.model.ToolCallRecord
import com.lumina.chat.data.model.WebSearchSource
import kotlinx.coroutines.flow.StateFlow

/**
 * 会话仓库接口。
 *
 * 当前实现为 [FileChatRepository]（JSON 文件本地持久化）；后续换 Room / 远端时
 * 只替换实现，UI 层与生成引擎不感知。
 */
interface ChatRepository {
    /** 会话列表，按最近更新时间倒序 */
    val sessions: StateFlow<List<ChatSession>>

    /** sessionId -> 该会话的全部消息（按时间正序） */
    val messagesBySession: StateFlow<Map<String, List<ChatMessage>>>

    /** 本地存储异常提示；界面提示后调用 [clearStorageError] 清除 */
    val storageError: StateFlow<String?>

    fun clearStorageError()

    /** 创建会话；[rolePrompt] 非空时把提示词快照写入会话，用于角色扮演 */
    fun createSession(title: String, rolePrompt: RolePrompt? = null): ChatSession

    fun renameSession(sessionId: String, title: String)

    fun deleteSession(sessionId: String)

    fun clearMessages(sessionId: String)

    /**
     * 追加一条消息，并同步更新会话的预览、时间、标题（首个用户消息）与排序。
     * 会话不存在时返回 null。
     */
    fun appendMessage(
        sessionId: String,
        role: MessageRole,
        content: String,
        status: MessageStatus = MessageStatus.COMPLETED,
        error: String? = null,
        model: String? = null,
        replyTo: String? = null,
        retryCount: Int = 0,
        imagePath: String? = null,
        toolCalls: List<ToolCallRecord> = emptyList(),
        webSearchUsed: Boolean = false,
        webSearchRunning: Boolean = false,
        webSearchFailed: Boolean = false,
        webSources: List<WebSearchSource> = emptyList(),
    ): ChatMessage?

    /**
     * 修改一条消息；[persist] 为 false 时（流式增量）只更新内存状态，不落盘。
     * 消息变为终态时同步刷新会话预览与更新时间。返回更新后的消息。
     */
    fun updateMessage(
        sessionId: String,
        messageId: String,
        persist: Boolean = true,
        transform: (ChatMessage) -> ChatMessage,
    ): ChatMessage?

    /** 删除满足条件的消息（重试时清理同一组 AI 分段） */
    fun deleteMessages(sessionId: String, predicate: (ChatMessage) -> Boolean)

    /**
     * 追加一条主动消息（可拆成多个分段）。仅当会话仍停留在 [expectedMessageCount] 条消息、
     * 最后一条消息 id 仍为 [expectedLastMessageId] 时才写入，避免覆盖生成期间用户的新消息。
     * 写入成功后同步落盘并累加未读数；返回是否写入成功。
     */
    fun appendProactiveMessages(
        sessionId: String,
        contents: List<String>,
        model: String?,
        expectedMessageCount: Int,
        expectedLastMessageId: String?,
    ): Boolean

    /** 打开会话后清除未读计数 */
    fun markSessionRead(sessionId: String)

    /** 保存本会话内的长期记忆（不改动会话排序与更新时间） */
    fun updateSessionMemory(sessionId: String, memory: SessionMemory)
}