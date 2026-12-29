package com.lumina.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplySegmenterTest {

    @Test
    fun `blank line splits paragraph immediately`() {
        val segmenter = ReplySegmenter()
        segmenter.append("第一段。\n\n第二段")
        assertEquals("第一段。", segmenter.extractReady())
        assertNull(segmenter.extractReady())
        assertEquals("第二段", segmenter.flush())
    }

    @Test
    fun `short sentence waits until soft minimum reached`() {
        val segmenter = ReplySegmenter(softMinChars = 10, maxChars = 60)
        segmenter.append("你好。")
        assertNull(segmenter.extractReady())
        segmenter.append("今天天气不错，我们出去走走吧。")
        // 句末标点需要再看到下一个字符才切，避免把右引号甩到下一条
        assertNull(segmenter.extractReady())
        segmenter.append("后续")
        val segment = segmenter.extractReady()
        assertEquals("你好。今天天气不错，我们出去走走吧。", segment)
        assertEquals("后续", segmenter.flush())
    }

    @Test
    fun `long reply splits at sentence boundary after threshold`() {
        val segmenter = ReplySegmenter(softMinChars = 12, maxChars = 60)
        val first = "第一部分是一句足够长的测试句子。"
        val second = "第二部分是接下来的内容。"
        segmenter.append(first + second)
        assertEquals(first, segmenter.extractReady())
        assertEquals(second, segmenter.flush())
    }

    @Test
    fun `fenced code block stays in one segment`() {
        val segmenter = ReplySegmenter(softMinChars = 10, maxChars = 30)
        val code = "```python\nprint('hello world from a long fenced code block')\n```"
        segmenter.append("说明文字。\n\n" + code)
        assertEquals("说明文字。", segmenter.extractReady())
        assertNull(segmenter.extractReady())
        assertEquals(code, segmenter.flush())
        assertTrue(segmenter.pendingText().isEmpty())
    }

    @Test
    fun `pending text exposes unflushed content`() {
        val segmenter = ReplySegmenter()
        segmenter.append("  partial text")
        assertEquals("partial text", segmenter.pendingText())
        assertEquals("partial text", segmenter.flush())
        assertNull(segmenter.flush())
    }
}