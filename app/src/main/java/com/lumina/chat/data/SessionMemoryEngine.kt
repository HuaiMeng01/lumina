package com.lumina.chat.data

import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import com.lumina.chat.data.model.SessionMemory

/** 整理会话记忆时的一条逻辑对话（连续的助手分段气泡已合并） */
internal data class MemoryTurn(
    val id: String,
    val role: MessageRole,
    val content: String,
)

/** 一次记忆压缩所需的输入：已有记忆 + 本次要压缩的较早对话 */
internal data class MemoryUpdatePlan(
    val existingSummary: String,
    val existingFacts: List<String>,
    val transcript: String,
    val coveredMessageId: String,
)

/** 模型返回的更新后记忆 */
internal data class SessionMemoryDraft(
    val summary: String,
    val facts: List<String>,
)

/**
 * 单会话内长期记忆的纯 Kotlin 规则：
 * - 只压缩「当前会话」里较早的对话，最近若干轮仍以原始消息发送；
 * - 记忆更新是增量的：每次只把上次 coveredMessageId 之后、最近保留窗口之前的消息交给模型合并；
 * - 模型输出用固定的段落标记而不是 JSON，避免部分模型在 JSON 转义上出错。
 */
internal object SessionMemoryEngine {

    /** 最近保留的原始对话轮数（user 或合并后的 assistant 各算一轮，16 轮约等于最近 8 次问答）不进入摘要 */
    const val RECENT_KEEP_TURNS = 16

    /** 距离上次记忆更新至少新增这么多轮 / 字符才触发一次压缩，避免每轮都多发请求 */
    const val TRIGGER_MIN_NEW_TURNS = 6
    const val TRIGGER_MIN_NEW_CHARS = 2_400

    /** 单次请求最多读取的对话字符数与单条消息字符数 */
    const val MAX_TRANSCRIPT_CHARS = 12_000
    const val MAX_MESSAGE_CHARS = 2_000

    /** 落盘与注入提示词的记忆上限 */
    const val MAX_SUMMARY_CHARS = 1_200
    const val MAX_FACT_CHARS = 60
    const val MAX_FACTS = 12

    const val MEMORY_SYSTEM_PROMPT: String =
        "你是一个对话记忆整理器，负责维护单个会话的长期记忆。只输出要求的格式，不要输出任何额外解释或 Markdown 代码块。"

    /**
     * 判断当前会话是否该更新长期记忆，并生成增量压缩计划。
     * 返回 null 表示暂不需要更新（对话还短、或新增内容还不够多）。
     */
    fun planUpdate(
        memory: SessionMemory,
        messages: List<ChatMessage>,
        recentKeepTurns: Int = RECENT_KEEP_TURNS,
        triggerMinTurns: Int = TRIGGER_MIN_NEW_TURNS,
        triggerMinChars: Int = TRIGGER_MIN_NEW_CHARS,
        maxTranscriptChars: Int = MAX_TRANSCRIPT_CHARS,
    ): MemoryUpdatePlan? {
        val coveredIndex = memory.coveredMessageId
            ?.let { id -> messages.indexOfFirst { it.id == id } }
            ?: -1
        val source = if (coveredIndex >= 0) messages.drop(coveredIndex + 1) else messages
        val turns = toMemoryTurns(source)
        if (turns.size <= recentKeepTurns) return null
        val candidates = turns.dropLast(recentKeepTurns)
        val candidateChars = candidates.sumOf { it.content.length }
        if (candidates.size < triggerMinTurns && candidateChars < triggerMinChars) return null

        val included = mutableListOf<MemoryTurn>()
        val lines = mutableListOf<String>()
        var used = 0
        for (turn in candidates) {
            val label = if (turn.role == MessageRole.User) "用户" else "助手"
            val body = turn.content.trim().let { text ->
                if (text.length > MAX_MESSAGE_CHARS) text.take(MAX_MESSAGE_CHARS) + "…" else text
            }
            val line = "$label：$body"
            val cost = line.length + 2
            if (included.isNotEmpty() && used + cost > maxTranscriptChars) break
            included += turn
            lines += line
            used += cost
            if (used >= maxTranscriptChars) break
        }
        if (included.isEmpty()) return null

        return MemoryUpdatePlan(
            existingSummary = memory.summary.trim().take(MAX_SUMMARY_CHARS),
            existingFacts = memory.facts.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_FACTS),
            transcript = lines.joinToString("\n\n"),
            coveredMessageId = included.last().id,
        )
    }

    fun buildRequestPrompt(plan: MemoryUpdatePlan): String = buildString {
        append("【已有记忆】\n")
        if (plan.existingSummary.isBlank() && plan.existingFacts.isEmpty()) {
            append("（暂无，这是第一次整理）\n")
        } else {
            append("摘要：\n").append(plan.existingSummary.ifBlank { "（暂无）" }).append("\n")
            if (plan.existingFacts.isNotEmpty()) {
                append("关键事实：\n")
                plan.existingFacts.forEach { append("- ").append(it).append('\n') }
            }
        }
        append("\n【新增对话】\n").append(plan.transcript).append("\n\n")
        append("请把已有记忆与新增对话合并成更新后的长期记忆，严格按以下格式输出：\n")
        append("【摘要】\n")
        append("（不超过 600 字：保留用户背景与目标、正在做的事、关键偏好、明确决定、重要结论和未完成事项；按主题合并，不要逐句复述）\n")
        append("【关键事实】\n")
        append("- （0~10 条，每条不超过 40 字；只保留长期有效的事实、偏好、约定或项目要点；合并同类项、更新过时信息；忽略寒暄和一次性问题；不要记录密码、API Key、身份证号等敏感信息）")
    }

    /**
     * 解析模型输出；支持「【摘要】/【关键事实】」和「摘要：/关键事实：」两种标记。
     * 没有摘要时返回 null，调用方保留旧记忆。
     */
    fun parseDraft(raw: String): SessionMemoryDraft? {
        val text = raw.lines()
            .filterNot { it.trim().startsWith("```") }
            .joinToString("\n")
            .trim()
        if (text.isEmpty()) return null

        val summaryMarker = listOf("【摘要】", "摘要：", "摘要:").firstOrNull { text.contains(it) }
        val factsMarker = listOf("【关键事实】", "关键事实：", "关键事实:").firstOrNull { text.contains(it) }
        val summaryRaw: String
        val factsRaw: String
        if (summaryMarker != null) {
            val start = text.indexOf(summaryMarker) + summaryMarker.length
            val factsIndex = factsMarker?.let { text.indexOf(it) } ?: -1
            val end = if (factsIndex > start) factsIndex else text.length
            summaryRaw = text.substring(start, end)
            factsRaw = if (factsIndex >= 0) text.substring(factsIndex + factsMarker!!.length) else ""
        } else {
            // 模型没按格式输出时，把正文整体当作摘要，至少不丢记忆
            summaryRaw = text
            factsRaw = ""
        }
        val summary = summaryRaw.trim().take(MAX_SUMMARY_CHARS)
        if (summary.isEmpty() || summary == "无" || summary == "（无）" || summary == "暂无") return null

        val facts = LinkedHashSet<String>()
        for (line in factsRaw.lines()) {
            var item = line.trim()
            if (item.isEmpty()) continue
            item = item.replaceFirst(Regex("^[-*•·]\\s*"), "")
            item = item.replaceFirst(Regex("^\\d+[.、)）]\\s*"), "")
            item = item.replaceFirst(Regex("^（\\d+）\\s*"), "")
            item = item.trim()
            if (item.isEmpty() || item == "无" || item == "（无）" || item == "暂无") continue
            if (item.length > MAX_FACT_CHARS) item = item.take(MAX_FACT_CHARS)
            facts += item
            if (facts.size >= MAX_FACTS) break
        }
        return SessionMemoryDraft(summary, facts.toList())
    }

    /** 生成注入系统提示词的【本会话长期记忆】段 */
    fun buildMemoryPrompt(memory: SessionMemory): String {
        if (!memory.isNotEmpty) return ""
        val summary = memory.summary.trim().take(MAX_SUMMARY_CHARS)
        val facts = memory.facts.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_FACTS)
        if (summary.isEmpty() && facts.isEmpty()) return ""
        return buildString {
            append("\n\n【本会话长期记忆】\n")
            append("以下是本会话较早内容的压缩记忆，属于真实对话的一部分。回答时自然运用这些信息，")
            append("不要主动声称「根据记忆」，也不要编造记忆中没有的细节。\n")
            if (summary.isNotEmpty()) {
                append("摘要：\n").append(summary).append('\n')
            }
            if (facts.isNotEmpty()) {
                append("关键事实：\n")
                facts.forEach { append("- ").append(it).append('\n') }
            }
        }.trimEnd()
    }

    /** 把消息列表转成逻辑对话：跳过空消息 / 失败消息 / 仅工具消息，并合并连续的助手分段气泡 */
    private fun toMemoryTurns(messages: List<ChatMessage>): List<MemoryTurn> {
        val turns = mutableListOf<MemoryTurn>()
        for (msg in messages) {
            when (msg.role) {
                MessageRole.User -> {
                    val text = msg.content.trim().ifEmpty { if (msg.imagePath != null) "[图片]" else "" }
                    if (text.isNotEmpty()) {
                        turns += MemoryTurn(msg.id, MessageRole.User, text)
                    }
                }
                MessageRole.Assistant -> {
                    if (msg.status != MessageStatus.COMPLETED && msg.status != MessageStatus.STOPPED) continue
                    val text = msg.content.trim()
                    if (text.isEmpty()) continue
                    val last = turns.lastOrNull()
                    if (last != null && last.role == MessageRole.Assistant) {
                        turns[turns.lastIndex] = last.copy(
                            id = msg.id,
                            content = last.content + "\n\n" + text,
                        )
                    } else {
                        turns += MemoryTurn(msg.id, MessageRole.Assistant, text)
                    }
                }
            }
        }
        return turns
    }
}