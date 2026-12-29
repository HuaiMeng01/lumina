package com.lumina.chat.data

import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageSearchTest {
    private fun message(
        id: String,
        content: String,
        role: MessageRole = MessageRole.User,
        timestamp: Long = 0L,
    ) = ChatMessage(id = id, role = role, content = content, timestamp = timestamp)

    @Test
    fun blankQueryReturnsEmpty() {
        val messages = listOf(message("1", "你好"))
        assertTrue(searchMessages(messages, "").isEmpty())
        assertTrue(searchMessages(messages, "   ").isEmpty())
    }

    @Test
    fun findsBothRolesIgnoringCaseAndReturnsNewestFirst() {
        val messages = listOf(
            message("1", "Hello Lumina", MessageRole.User, 100L),
            message("2", "无关内容", MessageRole.Assistant, 200L),
            message("3", "回答里也提到 hello", MessageRole.Assistant, 300L),
        )
        val results = searchMessages(messages, "HELLO")
        assertEquals(listOf("3", "1"), results.map { it.messageId })
        assertEquals(listOf(2, 0), results.map { it.messageIndex })
        assertEquals(listOf(MessageRole.Assistant, MessageRole.User), results.map { it.role })
    }

    @Test
    fun snippetCentersMatchAndHighlightsExactRange() {
        val content = "前面的内容".repeat(20) + "关键词在这里" + "后面的内容".repeat(20)
        val results = searchMessages(listOf(message("1", content)), "关键词")
        val result = results.single()
        assertTrue(result.snippet.startsWith("…"))
        assertTrue(result.snippet.endsWith("…"))
        assertEquals("关键词", result.snippet.substring(result.matchStart, result.matchEnd))
        assertTrue(result.matchStart > 0)
        assertTrue(result.snippet.length <= 86)
    }

    @Test
    fun collapsesWhitespaceAndNewlines() {
        val messages = listOf(message("1", "第一行\n\n   目标   内容\t结尾"))
        val result = searchMessages(messages, "目标 内容").single()
        assertEquals("目标 内容", result.snippet.substring(result.matchStart, result.matchEnd))
        assertTrue(!result.snippet.contains("\n"))
    }

    @Test
    fun skipsBlankMessagesAndHonorsMaxResults() {
        val messages = listOf(
            message("1", "   "),
            message("2", "match one"),
            message("3", "match two"),
            message("4", "match three"),
        )
        val results = searchMessages(messages, "match", maxResults = 2)
        assertEquals(listOf("4", "3"), results.map { it.messageId })
    }

    @Test
    fun noMatchReturnsEmpty() {
        val messages = listOf(message("1", "你好"), message("2", "再见"))
        assertTrue(searchMessages(messages, "不存在").isEmpty())
    }
}