package com.lumina.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatContextAssemblerTest {

    @Test
    fun mergesConsecutiveAssistantSegmentsIntoOneTurn() {
        val turns = listOf(
            AiTurn("user", "你有哪些 mcp"),
            AiTurn("assistant", "第一句"),
            AiTurn("assistant", "第二句"),
            AiTurn("assistant", "第三句"),
            AiTurn("user", "刚才第一句话是什么"),
        )
        val merged = ChatContextAssembler.mergeConsecutiveAssistantText(turns)
        assertEquals(3, merged.size)
        assertEquals("第一句\n\n第二句\n\n第三句", merged[1].content)
    }

    @Test
    fun doesNotMergeAcrossToolCallsOrUserTurns() {
        val turns = listOf(
            AiTurn("user", "今天有课吗"),
            AiTurn(
                role = "assistant",
                content = "",
                toolCalls = listOf(AiToolCall("c1", "mcp_get_courses", "{}")),
            ),
            AiTurn("tool", "课程表", toolCallId = "c1"),
            AiTurn("assistant", "上午没课。"),
            AiTurn("assistant", "下午有制图课。"),
            AiTurn("user", "好的"),
            AiTurn("assistant", "不客气"),
        )
        val merged = ChatContextAssembler.mergeConsecutiveAssistantText(turns)
        assertEquals(6, merged.size)
        assertEquals("tool", merged[2].role)
        assertEquals("上午没课。\n\n下午有制图课。", merged[3].content)
        assertTrue(merged[1].toolCalls.isNotEmpty())
    }

    @Test
    fun keepsEverythingWhenWithinBudget() {
        val turns = listOf(
            AiTurn("user", "第一条"),
            AiTurn("assistant", "回复一"),
            AiTurn("user", "第二条"),
            AiTurn("assistant", "回复二"),
        )
        val trimmed = ChatContextAssembler.trimToRecentRounds(
            turns,
            maxMessages = 10,
            maxChars = 1000,
        )
        assertEquals(turns, trimmed)
    }

    @Test
    fun trimsWholeRoundsAndNeverSplitsToolCallPairing() {
        val turns = listOf(
            AiTurn("user", "第一问" + "啊".repeat(120)),
            AiTurn(
                role = "assistant",
                content = "",
                toolCalls = listOf(AiToolCall("old_call", "mcp_old", "{}")),
            ),
            AiTurn("tool", "旧结果", toolCallId = "old_call"),
            AiTurn("assistant", "旧回答"),
            AiTurn("user", "第二问"),
            AiTurn(
                role = "assistant",
                content = "",
                toolCalls = listOf(AiToolCall("new_call", "mcp_new", "{}")),
            ),
            AiTurn("tool", "新结果", toolCallId = "new_call"),
            AiTurn("assistant", "新回答"),
        )
        val trimmed = ChatContextAssembler.trimToRecentRounds(
            turns,
            maxMessages = 20,
            maxChars = 200,
        )
        assertEquals("第二问", trimmed.first().content)
        assertEquals(4, trimmed.size)
        assertTrue(trimmed[1].toolCalls.any { it.id == "new_call" })
        assertEquals("new_call", trimmed[2].toolCallId)
        assertFalse(trimmed.any { it.toolCallId == "old_call" })
    }

    @Test
    fun trimsByMessageCountToo() {
        val turns = (1..6).flatMap { i ->
            listOf(
                AiTurn("user", "问$i"),
                AiTurn("assistant", "答$i"),
            )
        }
        val trimmed = ChatContextAssembler.trimToRecentRounds(
            turns,
            maxMessages = 4,
            maxChars = 10_000,
        )
        assertEquals(4, trimmed.size)
        assertEquals("问5", trimmed.first().content)
        assertEquals("答6", trimmed.last().content)
    }

    @Test
    fun alwaysKeepsCurrentUserMessageEvenIfOverBudget() {
        val turns = listOf(
            AiTurn("user", "更早的问题"),
            AiTurn("assistant", "更早的回答"),
            AiTurn("user", "当前问题" + "长".repeat(500)),
        )
        val trimmed = ChatContextAssembler.trimToRecentRounds(
            turns,
            maxMessages = 10,
            maxChars = 100,
        )
        assertEquals(1, trimmed.size)
        assertTrue(trimmed[0].content.startsWith("当前问题"))
    }
}