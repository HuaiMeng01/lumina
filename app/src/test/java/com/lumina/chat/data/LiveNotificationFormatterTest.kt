package com.lumina.chat.data

import com.lumina.chat.data.model.MAX_REPLY_RETRIES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveNotificationFormatterTest {

    @Test
    fun previewUsesReplyTailWhenStreaming() {
        val reply = "第一段已经输出完成。\n第二段正在流式生成，内容会越来越长，这里是一段很长的回复用于验证尾部截断逻辑是否正确工作。"
        val preview = liveNotificationPreview(reply, "用户提问", maxChars = 20)
        assertTrue(preview.startsWith("…"))
        assertEquals("…的回复用于验证尾部截断逻辑是否正确工作。", preview)
        assertTrue(!preview.contains("\n"))
    }

    @Test
    fun previewFallsBackToPromptWhenWaitingForFirstToken() {
        val preview = liveNotificationPreview("", "帮我写一封请假邮件", maxChars = 64)
        assertEquals("正在思考「帮我写一封请假邮件」", preview)
    }

    @Test
    fun previewTruncatesLongPrompt() {
        val preview = liveNotificationPreview("", "一二三四五六七八九十一二三四五六七八九十一二三四五六七八九十", maxChars = 64)
        assertEquals("正在思考「一二三四五六七八九十一二三四五六七八九十一二三四…」", preview)
    }

    @Test
    fun emptyReplyAndPromptShowsGenericThinking() {
        assertEquals("正在思考…", liveNotificationPreview("   ", "  ", maxChars = 64))
    }

    @Test
    fun retryTextTakesPriorityOverReply() {
        val text = liveGenerationText("已经生成了一部分", "提问", retryCount = 2)
        assertEquals("请求失败，正在自动重试（2/$MAX_REPLY_RETRIES）…", text)
        assertEquals("重试中", liveGenerationChipText(2))
        assertEquals("回复中", liveGenerationChipText(0))
    }
}