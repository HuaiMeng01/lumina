package com.lumina.chat.data

import com.lumina.chat.data.model.ChatMessage
import com.lumina.chat.data.model.MessageRole
import com.lumina.chat.data.model.MessageStatus
import com.lumina.chat.data.model.SessionMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMemoryEngineTest {

    private fun user(id: String, text: String) = ChatMessage(
        id = id,
        role = MessageRole.User,
        content = text,
        timestamp = 1L,
    )

    private fun assistant(
        id: String,
        text: String,
        status: MessageStatus = MessageStatus.COMPLETED,
    ) = ChatMessage(
        id = id,
        role = MessageRole.Assistant,
        content = text,
        timestamp = 2L,
        status = status,
    )

    /** 生成 n 个完整回合：u1 / a1 ... un / an */
    private fun conversation(n: Int): List<ChatMessage> = buildList {
        for (i in 1..n) {
            add(user("u$i", "第 $i 个问题"))
            add(assistant("a$i", "第 $i 个回答"))
        }
    }

    @Test
    fun skipsWhenConversationIsStillShort() {
        val plan = SessionMemoryEngine.planUpdate(SessionMemory(), conversation(8))
        // 8 个回合只有 16 条消息，全部落在最近保留窗口内
        assertNull(plan)
    }

    @Test
    fun plansOnlyEarlierTurnsAndCoversLastIncludedMessage() {
        val plan = SessionMemoryEngine.planUpdate(SessionMemory(), conversation(12))
        assertNotNull(plan)
        // 12 个回合共 24 轮，去掉最近保留的 16 轮，只压缩前 4 个回合
        assertEquals("a4", plan!!.coveredMessageId)
        assertTrue(plan.transcript.contains("第 1 个问题"))
        assertTrue(plan.transcript.contains("第 4 个回答"))
        assertFalse(plan.transcript.contains("第 5 个问题"))
        assertFalse(plan.transcript.contains("第 12 个问题"))
    }

    @Test
    fun waitsUntilEnoughNewContentAfterPreviousCoverage() {
        val full = conversation(20)
        val memory = SessionMemory(summary = "旧摘要", coveredMessageId = "a14")
        // a14 之后剩 12 轮，全部落在最近保留窗口内，不触发
        assertNull(SessionMemoryEngine.planUpdate(memory, full))

        // 再多 5 个回合：a14 之后共 22 轮，去掉最近 16 轮后有 6 轮，满足最少轮数
        val longer = conversation(25)
        val plan = SessionMemoryEngine.planUpdate(memory, longer)
        assertNotNull(plan)
        assertEquals("旧摘要", plan!!.existingSummary)
        // 只包含上次覆盖之后的较早对话，不重复 u1..a14，也不包含最近保留的 16 轮
        assertFalse(plan.transcript.contains("第 14 个回答"))
        assertTrue(plan.transcript.contains("第 15 个问题"))
        assertTrue(plan.transcript.contains("第 17 个回答"))
        assertFalse(plan.transcript.contains("第 18 个问题"))
        assertEquals("a17", plan.coveredMessageId)
    }

    @Test
    fun triggersByCharacterThresholdEvenWithFewTurns() {
        val messages = listOf(
            user("u1", "长".repeat(3000)),
            assistant("a1", "收到"),
            user("u2", "继续"),
            assistant("a2", "好的"),
            user("u3", "最后"),
            assistant("a3", "完成"),
        )
        // 最近保留 2 轮，候选为前 4 轮（u1..a2），字符数超过 2400
        val plan = SessionMemoryEngine.planUpdate(SessionMemory(), messages, recentKeepTurns = 2)
        assertNotNull(plan)
        assertEquals("a2", plan!!.coveredMessageId)
    }

    @Test
    fun mergesConsecutiveAssistantSegmentsAndSkipsFailedMessages() {
        val messages = listOf(
            user("u1", "你好"),
            assistant("a1", "第一段"),
            assistant("a2", "第二段"),
            assistant("a3", "半句失败", status = MessageStatus.FAILED),
            user("u2", "继续"),
            assistant("a4", "好的"),
            user("u3", "还有"),
            assistant("a5", "嗯"),
        )
        val plan = SessionMemoryEngine.planUpdate(
            memory = SessionMemory(),
            messages = messages,
            recentKeepTurns = 1,
            triggerMinTurns = 1,
            triggerMinChars = 1,
        )
        assertNotNull(plan)
        // 逻辑轮次：u1、合并后的 a1+a2、u2、a4、u3、a5；去掉最近 1 轮后覆盖到 u3
        assertEquals("u3", plan!!.coveredMessageId)
        assertTrue(plan.transcript.contains("助手：第一段\n\n第二段"))
        assertFalse(plan.transcript.contains("半句失败"))
        assertFalse(plan.transcript.contains("助手：嗯"))
    }

    @Test
    fun stopsAtTranscriptCharBudgetWithoutDroppingFirstTurn() {
        val messages = listOf(
            user("u1", "甲".repeat(200)),
            assistant("a1", "乙".repeat(200)),
            user("u2", "第三问"),
            assistant("a2", "第三答"),
            user("u3", "最近问"),
            assistant("a3", "最近答"),
        )
        val plan = SessionMemoryEngine.planUpdate(
            memory = SessionMemory(),
            messages = messages,
            recentKeepTurns = 2,
            triggerMinTurns = 1,
            triggerMinChars = 1,
            maxTranscriptChars = 120,
        )
        assertNotNull(plan)
        // 第一条消息已经超过预算，仍保留该回合，但不再纳入更多回合
        assertEquals("u1", plan!!.coveredMessageId)
        assertFalse(plan.transcript.contains("第三问"))
    }

    @Test
    fun parsesStructuredDraftWithBulletsAndDedupe() {
        val raw = """
            ```text
            【摘要】
            用户在开发 Lumina 安卓应用，正在优化会话记忆。
            【关键事实】
            - 项目路径是 D:/Projects/Lumina
            1. 偏好使用 Miuix 原生组件
            - 项目路径是 D:/Projects/Lumina
            - 无
            ```
        """.trimIndent()
        val draft = SessionMemoryEngine.parseDraft(raw)
        assertNotNull(draft)
        assertEquals("用户在开发 Lumina 安卓应用，正在优化会话记忆。", draft!!.summary)
        assertEquals(
            listOf("项目路径是 D:/Projects/Lumina", "偏好使用 Miuix 原生组件"),
            draft.facts,
        )
    }

    @Test
    fun parsesColonStyleMarkersAndCapsFacts() {
        val raw = "摘要：\n一段摘要\n关键事实：\n" + (1..20).joinToString("\n") { "$it. 事实$it" }
        val draft = SessionMemoryEngine.parseDraft(raw)
        assertNotNull(draft)
        assertEquals("一段摘要", draft!!.summary)
        assertEquals(SessionMemoryEngine.MAX_FACTS, draft.facts.size)
        assertEquals("事实1", draft.facts.first())
    }

    @Test
    fun rejectsDraftWithoutSummary() {
        assertNull(SessionMemoryEngine.parseDraft(""))
        assertNull(SessionMemoryEngine.parseDraft("【摘要】\n无\n【关键事实】\n- 某条"))
    }

    @Test
    fun buildsPromptFromSummaryAndFacts() {
        val prompt = SessionMemoryEngine.buildMemoryPrompt(
            SessionMemory(
                summary = "用户正在做会话记忆",
                facts = listOf("项目在 D:/Projects/Lumina"),
            ),
        )
        assertTrue(prompt.contains("【本会话长期记忆】"))
        assertTrue(prompt.contains("用户正在做会话记忆"))
        assertTrue(prompt.contains("- 项目在 D:/Projects/Lumina"))
        assertEquals("", SessionMemoryEngine.buildMemoryPrompt(SessionMemory()))
    }

    @Test
    fun requestPromptCarriesExistingMemoryAndTranscript() {
        val prompt = SessionMemoryEngine.buildRequestPrompt(
            MemoryUpdatePlan(
                existingSummary = "旧摘要",
                existingFacts = listOf("旧事实"),
                transcript = "用户：新内容",
                coveredMessageId = "m1",
            ),
        )
        assertTrue(prompt.contains("旧摘要"))
        assertTrue(prompt.contains("- 旧事实"))
        assertTrue(prompt.contains("用户：新内容"))
        assertTrue(prompt.contains("【摘要】"))
        assertTrue(prompt.contains("【关键事实】"))
    }
}