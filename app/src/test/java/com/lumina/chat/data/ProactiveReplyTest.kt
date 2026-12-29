package com.lumina.chat.data

import com.lumina.chat.data.proactive.splitProactiveContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProactiveReplyTest {

    @Test
    fun passReply_detectsCommonWrappers() {
        listOf("[PASS]", "【PASS】", "PASS", " pass。", "\"PASS\"", "`[pass]`").forEach { text ->
            assertTrue("应识别为沉默：$text", isProactivePassReply(text))
        }
        listOf("PASS 一下", "[PASS] 但我还是想聊聊", "今天过得怎么样", "").forEach { text ->
            assertFalse("不应识别为沉默：$text", isProactivePassReply(text))
        }
    }

    @Test
    fun splitProactiveContent_keepsSingleSegmentWhenDisabled() {
        val text = "  第一句话。第二句话。\n第三句话。 "
        val segments = splitProactiveContent(text, segmented = false)
        assertEquals(listOf("第一句话。第二句话。\n第三句话。"), segments)
    }

    @Test
    fun splitProactiveContent_dropsBlankInput() {
        assertTrue(splitProactiveContent("   \n ", segmented = true).isEmpty())
    }

    @Test
    fun splitProactiveContent_segmentedPreservesFullText() {
        val text = "今天降温了，出门记得加外套。\n晚上回来早点休息。"
        val segments = splitProactiveContent(text, segmented = true)
        assertTrue(segments.isNotEmpty())
        assertEquals(text, segments.joinToString(""))
    }
}