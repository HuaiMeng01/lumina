package com.lumina.chat.data

/**
 * 组装发给模型的历史上下文时的纯 Kotlin 处理：
 * 1. 把「微信式分段回复」产生的连续 assistant 气泡合并成一条完整回复，
 *    避免模型把半句气泡当成独立回合模仿，也避免白白占用上下文条数；
 * 2. 按最近若干个完整用户回合裁剪上下文，不把工具调用与工具结果拆散，
 *    保证当前用户消息始终保留。
 */
internal object ChatContextAssembler {

    /** 合并后允许进入上下文的最大消息条数与字符预算（按中文 1 字≈1 token 估算，兼容 64k 上下文网关） */
    const val MAX_CONTEXT_MESSAGES = 80
    const val MAX_CONTEXT_CHARS = 40_000

    /** 历史图片按 data URL 传输，无法按真实 token 计数，用固定字符预算保守估算 */
    const val IMAGE_CHAR_BUDGET = 4_000

    /**
     * 合并连续且相邻的纯文本 assistant 回合。
     * 带 toolCalls 的 assistant 回合、工具结果回合、用户回合、带图回合都保持原样，
     * 不与前后文本合并，避免破坏 tool_calls / tool 的配对关系。
     */
    fun mergeConsecutiveAssistantText(turns: List<AiTurn>): List<AiTurn> {
        val merged = ArrayList<AiTurn>(turns.size)
        for (turn in turns) {
            val isPlainAssistant = turn.isPlainAssistantText()
            if (isPlainAssistant && turn.content.isBlank()) continue
            val last = merged.lastOrNull()
            if (isPlainAssistant && last != null && last.isPlainAssistantText()) {
                merged[merged.lastIndex] = last.copy(
                    content = last.content.trimEnd() + "\n\n" + turn.content.trimStart(),
                )
            } else {
                merged += turn
            }
        }
        return merged
    }

    private fun AiTurn.isPlainAssistantText(): Boolean =
        role == "assistant" && toolCalls.isEmpty() && toolCallId == null && imageDataUrl == null

    /**
     * 只保留能放进预算的、以用户消息开头的一段最近历史。
     * 若整段历史都放得下则原样返回；否则从最早的用户回合开始尝试，
     * 直到找到一个能完整容纳的最大后缀。当前用户回合无论如何都会保留。
     */
    fun trimToRecentRounds(
        turns: List<AiTurn>,
        maxMessages: Int = MAX_CONTEXT_MESSAGES,
        maxChars: Int = MAX_CONTEXT_CHARS,
    ): List<AiTurn> {
        if (turns.isEmpty()) return turns
        val stats = turns.map { turnChars(it) }
        if (turns.size <= maxMessages && stats.sum() <= maxChars) return turns

        val userStarts = turns.indices.filter { turns[it].role == "user" }
        if (userStarts.isEmpty()) {
            // 理论上不会出现（会话总是以用户消息开始）；兜底保留最后一条，避免发出空上下文
            return turns.takeLast(1)
        }
        for (start in userStarts) {
            val count = turns.size - start
            if (count > maxMessages) continue
            var chars = 0
            for (i in start until turns.size) chars += stats[i]
            if (chars <= maxChars) return turns.subList(start, turns.size).toList()
        }
        // 当前用户消息本身就超出预算：只保留当前用户回合（不裁掉用户输入）
        val currentStart = userStarts.last()
        return turns.subList(currentStart, turns.size).toList()
    }

    fun turnChars(turn: AiTurn): Int {
        var total = turn.content.length + 16 // 角色 / JSON 结构开销
        if (turn.imageDataUrl != null) total += IMAGE_CHAR_BUDGET
        if (turn.toolCallId != null) total += turn.toolCallId.length + 16
        for (call in turn.toolCalls) {
            total += call.id.length + call.name.length + call.arguments.length + 24
        }
        return total
    }
}