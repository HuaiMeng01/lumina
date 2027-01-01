package com.lumina.chat.data.model

/** 消息角色。UI 只区分左右气泡。 */
enum class MessageRole {
    User,
    Assistant,
}

/** 消息状态：流式生成中 / 已完成 / 用户停止 / 失败可重试 */
enum class MessageStatus {
    STREAMING,
    COMPLETED,
    STOPPED,
    FAILED,
}

/** 一次 MCP 工具调用的状态 */
enum class ToolCallStatus {
    RUNNING,
    SUCCESS,
    ERROR,
}

/**
 * 一条随 AI 消息保存的 MCP 工具调用记录。
 *
 * 既用于聊天页展示（调用中 / 成功 / 失败、参数与返回内容），
 * 也用于后续对话重建 OpenAI 的 assistant tool_calls / tool 消息，让模型持续把 MCP 当作真正的工具。
 */
data class ToolCallRecord(
    /** 模型返回的 tool_call id，也是回传 role=tool 时对应的 tool_call_id */
    val id: String,
    /** 暴露给模型的函数名（mcp_...），重建历史工具调用时使用 */
    val requestedName: String,
    val serverName: String,
    val toolName: String,
    /** 工具原始描述，用于聊天页展示更易懂的标题 */
    val description: String = "",
    val arguments: String = "",
    val result: String? = null,
    val status: ToolCallStatus = ToolCallStatus.RUNNING,
    val durationMs: Long? = null,
) {
    /** 聊天页主标题：优先展示工具描述的首行，没有描述时退回工具名 */
    val displayTitle: String
        get() = description.lineSequence().firstOrNull()?.trim().orEmpty().ifBlank { toolName }

    val displaySubtitle: String
        get() = buildString {
            if (serverName.isNotBlank()) {
                append(serverName)
                append(" · ")
            }
            append(toolName)
        }
}

/** DeepSeek 联网搜索返回的一条来源，url 用于点击打开 */
data class WebSearchSource(
    val url: String,
    val title: String = "",
) {
    val displayTitle: String
        get() = title.trim().ifBlank { url }
}

/**
 * 一条消息。
 *
 * 分段回复时，AI 的一次回复会拆成多条 [Assistant] 消息：它们共享同一个 [replyTo]（触发它的用户消息 id）
 * 与 [retryCount]（已重试次数），在界面上呈现为连续的多条气泡。
 */
data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Long,
    val status: MessageStatus = MessageStatus.COMPLETED,
    val error: String? = null,
    val model: String? = null,
    val replyTo: String? = null,
    val retryCount: Int = 0,
    /** 用户消息附带照片的本地路径（应用私有目录）；AI 消息为空 */
    val imagePath: String? = null,
    /** 本条 AI 回复中调用过的 MCP 工具（按调用顺序）；用户消息为空 */
    val toolCalls: List<ToolCallRecord> = emptyList(),
    /** 本条 AI 回复是否使用过 DeepSeek 联网搜索 */
    val webSearchUsed: Boolean = false,
    /** 联网搜索是否正在进行中（仅流式阶段为 true） */
    val webSearchRunning: Boolean = false,
    /** 联网搜索是否失败且没有拿到来源 */
    val webSearchFailed: Boolean = false,
    /** 联网搜索的来源（按返回顺序去重） */
    val webSources: List<WebSearchSource> = emptyList(),
)

/**
 * 单会话内长期记忆：由较早的对话增量压缩而来，随会话保存在本地，不跨会话共享。
 *
 * @property summary 覆盖到 [coveredMessageId] 为止的滚动摘要
 * @property facts 从本会话提取的长期有效事实、偏好与约定（去重后的简短条目）
 * @property coveredMessageId 已纳入记忆的最后一条消息 id；之后的消息仍以原始上下文发送
 */
data class SessionMemory(
    val summary: String = "",
    val facts: List<String> = emptyList(),
    val coveredMessageId: String? = null,
    val updatedAt: Long = 0L,
) {
    val isNotEmpty: Boolean
        get() = summary.isNotBlank() || facts.isNotEmpty()
}

/** 一个会话（消息列表页的一项） */
data class ChatSession(
    val id: String,
    val title: String,
    val preview: String,
    val updatedAt: Long,
    val unread: Int = 0,
    /** 角色提示词快照：创建会话时保存，之后修改/删除提示词不影响旧会话 */
    val rolePromptId: String? = null,
    val rolePromptName: String? = null,
    val rolePromptText: String? = null,
    /** true 时每次请求实时读取「我的信息」里的昵称/性别/国家，不读取邮箱 */
    val useProfileCognition: Boolean = true,
    val customCognition: String? = null,
    /** 本会话内的长期记忆（滚动摘要 + 关键事实），不跨会话 */
    val memory: SessionMemory = SessionMemory(),
)

/**
 * 角色扮演提示词：在「设置 → 角色提示词」中管理，新建对话时可选。
 * [useProfileCognition] 为 true 时沿用「我的信息」的昵称、性别、国家/地区；否则使用 [customCognition]。
 */
data class RolePrompt(
    val id: String,
    val name: String,
    val prompt: String,
    val useProfileCognition: Boolean = true,
    val customCognition: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

const val MAX_ROLE_PROMPT_NAME_LENGTH = 20
const val MAX_ROLE_PROMPT_TEXT_LENGTH = 3000
const val MAX_ROLE_COGNITION_LENGTH = 1000

/** 新建会话的默认标题；收到首条用户消息后会自动改为消息摘要 */
const val DEFAULT_SESSION_TITLE = "新对话"

/** 单条 AI 回复允许的最大失败重试次数 */
const val MAX_REPLY_RETRIES = 5