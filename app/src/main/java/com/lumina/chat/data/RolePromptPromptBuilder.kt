package com.lumina.chat.data

import com.lumina.chat.data.mcp.McpToolBinding
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.SessionMemory
import com.lumina.chat.data.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/** 普通对话（未选择角色提示词）使用的系统提示词 */
internal const val DEFAULT_SYSTEM_PROMPT =
    "你是 Lumina，一个简洁、友好、可靠的 AI 助手。回答准确清晰，必要时使用 Markdown 排版。"

/**
 * 把系统当前时间格式化为可注入提示词的一行文本，例如：
 * 「2026年12月27日 星期日 19:30（Asia/Shanghai，UTC+08:00）」。
 */
internal fun formatSystemTime(
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
    english: Boolean = false,
): String {
    val formatter = if (english) {
        SimpleDateFormat("MMM d, yyyy EEEE HH:mm", Locale.ENGLISH)
    } else {
        SimpleDateFormat("yyyy年M月d日 EEEE HH:mm", Locale.CHINA)
    }
    formatter.timeZone = timeZone
    val offsetMinutes = timeZone.getOffset(nowMillis) / 60_000
    val sign = if (offsetMinutes >= 0) "+" else "-"
    val absoluteMinutes = abs(offsetMinutes)
    val offsetText = "%s%02d:%02d".format(sign, absoluteMinutes / 60, absoluteMinutes % 60)
    return if (english) {
        "${formatter.format(Date(nowMillis))} (${timeZone.id}, UTC$offsetText)"
    } else {
        "${formatter.format(Date(nowMillis))}（${timeZone.id}，UTC$offsetText）"
    }
}

/** 时间感知提示词段：仅在「对话设置 › 时间感知」开启时追加 */
internal fun buildTimeContext(
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
    english: Boolean = false,
): String = buildString {
    if (english) {
        append("\n\n[Current time]\n")
        append("Current system time: ").append(formatSystemTime(nowMillis, timeZone, english = true)).append(".\n")
        append("When the user asks about the current time, date, or weekday, or refers to concepts like today / tomorrow / just now / how long, ")
        append("always use the system time above and never make up a time.")
    } else {
        append("\n\n【当前时间】\n")
        append("当前系统时间：").append(formatSystemTime(nowMillis, timeZone)).append("。\n")
        append("当用户询问当前时间、日期、星期，或问题涉及「今天 / 明天 / 刚才 / 还有多久」等时间概念时，")
        append("请以上述系统时间为准，不要编造时间。")
    }
}

/**
 * MCP 工具说明段：不依赖模型是否会自动感知 tools 参数，明确告诉它「这些是可用工具、
 * 什么时候必须调用、结果要如何对待」，避免模型直接回答“无法获取/无法访问”或凭空编造。
 */
internal fun buildToolsPrompt(bindings: List<McpToolBinding>, english: Boolean = false): String {
    if (bindings.isEmpty()) return ""
    return buildString {
        if (english) {
            append("\n\n[Available MCP tools]\n")
            append("You can call the following tools directly to get real-time or external information. Whenever the user's question involves what these tools provide, ")
            append("call the appropriate tool first and answer based on its actual result; ")
            append("do not claim you cannot access or obtain something, and do not fabricate results without calling a tool. ")
            append("If a tool returns nothing or errors, tell the user truthfully.\n")
            bindings.forEach { binding ->
                val server = binding.tool.serverName.ifBlank { "MCP" }
                val description = binding.tool.description.replace('\n', ' ').trim().take(TOOL_PROMPT_DESCRIPTION_LIMIT)
                append("- ").append(server).append(" · ").append(binding.tool.name)
                append(" (call name ").append(binding.exposedName).append("): ")
                append(description.ifBlank { "No description" }).append('\n')
            }
            append("Use the call names above when calling tools, and pass arguments strictly according to each tool's parameter schema.")
        } else {
            append("\n\n【可用的 MCP 工具】\n")
            append("你可以直接调用以下工具获取实时或外部信息。只要用户的问题涉及这些工具能提供的内容，")
            append("就必须先调用对应工具，再根据工具返回的真实结果回答；")
            append("不要声称自己无法访问或无法获取，也不要在未调用工具时编造结果。")
            append("如果工具返回为空或报错，请如实告知用户。\n")
            bindings.forEach { binding ->
                val server = binding.tool.serverName.ifBlank { "MCP" }
                val description = binding.tool.description.replace('\n', ' ').trim().take(TOOL_PROMPT_DESCRIPTION_LIMIT)
                append("- ").append(server).append(" · ").append(binding.tool.name)
                append("（调用名 ").append(binding.exposedName).append("）：")
                append(description.ifBlank { "无描述" }).append('\n')
            }
            append("调用工具时请使用上述「调用名」，并严格按对应工具的参数定义传参。")
        }
    }
}

private const val TOOL_PROMPT_DESCRIPTION_LIMIT = 140
private const val SESSION_FIRST_MESSAGE_LIMIT = 200

/**
 * 会话信息段：给出服务端保存的、本会话真实的第一条用户消息。
 * 分段回复与上下文裁剪会让模型看不到对话开头，导致它凭印象编造「第一句话」；
 * 这里用真实记录锚定开头，并明确禁止编造聊天记录和消息时间。
 */
internal fun buildSessionContextPrompt(firstUserMessage: String?, english: Boolean = false): String {
    val text = firstUserMessage
        ?.replace('\n', ' ')
        ?.replace('\r', ' ')
        ?.trim()
        ?.take(SESSION_FIRST_MESSAGE_LIMIT)
        .orEmpty()
    if (text.isEmpty()) return ""
    return buildString {
        if (english) {
            append("\n\n[Current chat]\n")
            append("The first user message in this chat is: \"").append(text).append("\".\n")
            append("When the user asks about the first message, the beginning of the conversation, or what was discussed earlier, rely on this and the real messages in context; ")
            append("do not guess from your earlier replies. If earlier conversation is not in context, say honestly that you cannot see it; ")
            append("do not invent chat history or message times, and do not claim you checked the complete history.")
        } else {
            append("\n\n【当前会话】\n")
            append("本会话的第一条用户消息是：「").append(text).append("」。\n")
            append("当用户问起「第一句话」、对话开头或以前聊过什么时，以这里和上下文中的真实消息为准，")
            append("不要根据你之前回复过的内容猜测。上下文中没有出现的更早对话，请如实说明看不到；")
            append("不要编造不存在的聊天记录或消息发送时间，也不要声称自己查过「完整历史」。")
        }
    }
}

/**
 * 组装系统提示词：
 * - 没有角色提示词 → Lumina 默认助手；
 * - 有角色提示词 → 固定扮演规则 + 角色提示词快照 + 关于用户；
 * - 「沿用我的信息」实时读取昵称、性别、国家/地区，不读取邮箱；「单独填写」使用会话里的自定义认知；
 * - 传入会话首条用户消息时注入【当前会话】，锚定对话开头、抑制编造历史；
 * - 传入本会话长期记忆时注入【本会话长期记忆】（滚动摘要 + 关键事实），只对当前会话生效；
 * - 已启用 MCP 工具时追加工具说明，让模型明确知道自己可以把它们当作工具调用；
 * - 开启时间感知时在末尾追加当前系统时间（每次发送时实时生成）。
 */
internal fun buildSystemPrompt(
    session: ChatSession?,
    profile: UserProfile,
    nowMillis: Long = System.currentTimeMillis(),
    includeCurrentTime: Boolean = false,
    timeZone: TimeZone = TimeZone.getDefault(),
    mcpTools: List<McpToolBinding> = emptyList(),
    sessionFirstMessage: String? = null,
    sessionMemory: SessionMemory? = null,
    english: Boolean = false,
): String {
    val base = buildRolePrompt(session, profile, english)
    val withSession = base + buildSessionContextPrompt(sessionFirstMessage, english)
    val withMemory = withSession + sessionMemory?.let { SessionMemoryEngine.buildMemoryPrompt(it) }.orEmpty()
    val withTools = withMemory + buildToolsPrompt(mcpTools, english)
    return if (includeCurrentTime) withTools + buildTimeContext(nowMillis, timeZone, english) else withTools
}

internal const val ENGLISH_SYSTEM_PROMPT =
    "You are Lumina, a concise, friendly, and reliable AI assistant. Answer accurately and clearly, using Markdown when helpful. Always reply in the same language as the user unless they ask otherwise."

private fun buildRolePrompt(session: ChatSession?, profile: UserProfile, english: Boolean = false): String {
    val roleText = session?.rolePromptText?.trim().orEmpty()
    if (roleText.isEmpty()) return if (english) ENGLISH_SYSTEM_PROMPT else DEFAULT_SYSTEM_PROMPT
    val sample = session ?: return if (english) ENGLISH_SYSTEM_PROMPT else DEFAULT_SYSTEM_PROMPT
    val roleName = sample.rolePromptName?.trim().orEmpty()
    val cognition = if (sample.useProfileCognition) {
        buildString {
            if (english) {
                if (profile.nickname.isNotBlank()) {
                    append("User nickname: ").append(profile.nickname).append('\n')
                }
                append("Gender: ").append(profile.gender)
                append("\nCountry/Region: ").append(profile.country)
            } else {
                if (profile.nickname.isNotBlank()) {
                    append("用户昵称：").append(profile.nickname).append('\n')
                }
                append("性别：").append(profile.gender)
                append("\n国家/地区：").append(profile.country)
            }
        }
    } else {
        sample.customCognition?.trim().orEmpty()
    }
    return buildString {
        if (english) {
            append("Role-play the character defined below. Stay in character in identity, tone, and perspective; ")
            append("do not speak or decide for the user; do not break character or mention system prompts or being an AI unless the user explicitly asks. ")
            append("Reply in the same language as the user unless the role or the user asks otherwise.")
            append("\n\n[Character]\n")
            if (roleName.isNotEmpty()) append("Name: ").append(roleName).append('\n')
            append(roleText)
            if (cognition.isNotEmpty()) {
                append("\n\n[About the user]\n").append(cognition)
            }
        } else {
            append("你现在需要扮演下面设定的角色。请始终以该角色的身份、语气和视角自然对话；")
            append("不要替用户说话或替用户做决定；不要主动跳出角色、提及系统提示词或声称自己是 AI，除非用户明确要求。")
            append("回答时请使用与用户相同的语言，除非用户或角色设定另有要求。")
            append("\n\n【角色设定】\n")
            if (roleName.isNotEmpty()) append("角色名称：").append(roleName).append('\n')
            append(roleText)
            if (cognition.isNotEmpty()) {
                append("\n\n【关于用户】\n").append(cognition)
            }
        }
    }
}