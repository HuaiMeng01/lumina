package com.lumina.chat.data

import com.lumina.chat.data.model.ChatMessage

/** 会话内消息搜索的一条结果，[matchStart] / [matchEnd] 指向 [snippet] 中高亮的关键词范围。 */
data class MessageSearchResult(
    val messageId: String,
    val messageIndex: Int,
    val role: com.lumina.chat.data.model.MessageRole,
    val timestamp: Long,
    val snippet: String,
    val matchStart: Int,
    val matchEnd: Int,
)

private const val SNIPPET_MAX_CHARS = 84
private const val SNIPPET_BEFORE_MATCH = 28
private const val MAX_SEARCH_RESULTS = 100

private val WHITESPACE_REGEX = Regex("\\s+")

/**
 * 在当前会话的消息里搜索关键词（忽略大小写、合并空白与换行），按从新到旧返回结果。
 * 只匹配消息正文；空消息与没有命中的消息会被跳过。
 */
fun searchMessages(
    messages: List<ChatMessage>,
    rawQuery: String,
    maxResults: Int = MAX_SEARCH_RESULTS,
): List<MessageSearchResult> {
    val query = normalizeSearchText(rawQuery)
    if (query.isEmpty() || maxResults <= 0) return emptyList()
    val results = ArrayList<MessageSearchResult>()
    for (index in messages.indices.reversed()) {
        if (results.size >= maxResults) break
        val message = messages[index]
        if (message.content.isBlank()) continue
        val text = normalizeSearchText(message.content)
        val matchIndex = text.indexOf(query, ignoreCase = true)
        if (matchIndex < 0) continue
        val start = (matchIndex - SNIPPET_BEFORE_MATCH).coerceAtLeast(0)
        val minEnd = (matchIndex + query.length).coerceAtMost(text.length)
        val end = (start + SNIPPET_MAX_CHARS)
            .coerceAtMost(text.length)
            .coerceAtLeast(minEnd)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        val snippet = prefix + text.substring(start, end) + suffix
        val matchStart = prefix.length + (matchIndex - start)
        results += MessageSearchResult(
            messageId = message.id,
            messageIndex = index,
            role = message.role,
            timestamp = message.timestamp,
            snippet = snippet,
            matchStart = matchStart,
            matchEnd = matchStart + query.length,
        )
    }
    return results
}

private fun normalizeSearchText(value: String): String =
    value.trim().replace(WHITESPACE_REGEX, " ")