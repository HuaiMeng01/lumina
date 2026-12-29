package com.lumina.chat.data

/**
 * 把流式 AI 输出切成多条“微信式”连续消息段。
 *
 * 规则：
 * 1. 空行（段落分隔）永远切段；
 * 2. 普通段落累计到 [softMinChars] 后，遇到句末标点 / 换行切段；
 * 3. 超过 [maxChars] 仍没有标点时，在最近的空白或标点处硬切；
 * 4. ``` / ~~~ 围栏代码块视为一个整体，不在代码块内部切段。
 *
 * 纯 Kotlin，可单测。
 */
class ReplySegmenter(
    private val softMinChars: Int = 44,
    private val maxChars: Int = 170,
) {
    private val buffer = StringBuilder()

    fun append(delta: String) {
        if (delta.isEmpty()) return
        buffer.append(delta.replace("\r\n", "\n").replace('\r', '\n'))
    }

    /** 当前尚未成段的内容（用于流式气泡实时显示） */
    fun pendingText(): String = buffer.toString().trim()

    /** 有可发送的完整段落则取出；需要继续等待更多内容时返回 null */
    fun extractReady(): String? {
        trimLeadingBlank()
        if (buffer.isEmpty()) return null

        val text = buffer
        val length = text.length
        var i = 0
        var atLineStart = true
        var inFence = false
        var fenceChar = '`'
        var seenFence = false

        while (i < length) {
            val c = text[i]

            if (atLineStart) {
                if (c == ' ' || c == '\t') {
                    i++
                    continue
                }
                if (c == '`' || c == '~') {
                    var j = i
                    while (j < length && text[j] == c) j++
                    val count = j - i
                    if (count >= 3) {
                        if (!inFence) {
                            inFence = true
                            fenceChar = c
                            seenFence = true
                        } else if (c == fenceChar) {
                            inFence = false
                        }
                        atLineStart = false
                        i = j
                        continue
                    }
                }
                atLineStart = false
            }

            if (inFence) {
                if (c == '\n') atLineStart = true
                i++
                continue
            }

            if (c == '\n') {
                // 空行：段落边界
                if (i + 1 < length && text[i + 1] == '\n') {
                    if (text.substring(0, i).isNotBlank()) return take(i)
                    i += 2
                    atLineStart = true
                    continue
                }
                // 单换行：累计够长才切
                if (visibleLength(text, i) >= softMinChars) {
                    return take(i)
                }
                atLineStart = true
                i++
                continue
            }

            // 句末标点：需要看到下一个字符，避免把右引号 / 右括号甩到下一条
            if (i + 1 < length && isSentenceEnd(text, i)) {
                var end = i + 1
                while (end < length && text[end] in TRAILING_MARKS) end++
                if (visibleLength(text, end) >= softMinChars) {
                    return take(end)
                }
                i = end
                continue
            }

            // 硬上限：没有标点的超长文本在最近的空白 / 标点处切；含代码块时不硬切
            if (!seenFence && i + 1 >= maxChars) {
                return take(findHardCut(text, i + 1))
            }

            i++
        }
        return null
    }

    /** 流结束时取出剩余内容 */
    fun flush(): String? {
        trimLeadingBlank()
        if (buffer.isEmpty()) return null
        val rest = buffer.toString().trim()
        buffer.setLength(0)
        return rest.ifEmpty { null }
    }

    fun clear() {
        buffer.setLength(0)
    }

    private fun trimLeadingBlank() {
        while (buffer.isNotEmpty() && buffer[0].isWhitespace()) {
            buffer.deleteCharAt(0)
        }
    }

    private fun take(endIndex: Int): String {
        val segment = buffer.substring(0, endIndex).trim()
        buffer.delete(0, endIndex)
        trimLeadingBlank()
        return segment
    }

    private fun visibleLength(text: CharSequence, endExclusive: Int): Int =
        text.substring(0, endExclusive).trim().length

    private fun isSentenceEnd(text: CharSequence, index: Int): Boolean {
        return when (val c = text[index]) {
            '。', '！', '？', '；', '!', '?', ';' -> true
            '.' -> {
                val next = text[index + 1]
                next.isWhitespace() || next in TRAILING_MARKS || next == '\n'
            }
            else -> c == '…' && index + 1 < text.length && text[index + 1] == '…'
        }
    }

    private fun findHardCut(text: CharSequence, upperBound: Int): Int {
        val end = upperBound.coerceAtMost(text.length)
        for (i in end - 1 downTo (softMinChars - 1).coerceAtLeast(1)) {
            val c = text[i]
            if (c.isWhitespace() || c in BREAK_CHARS) {
                val cut = i + 1
                if (cut < end || c.isWhitespace()) return adjustSurrogate(text, cut)
            }
        }
        return adjustSurrogate(text, end)
    }

    /** 不要把 emoji 等代理对从中间切开 */
    private fun adjustSurrogate(text: CharSequence, index: Int): Int {
        var cut = index.coerceIn(1, text.length)
        if (cut < text.length && Character.isLowSurrogate(text[cut]) && Character.isHighSurrogate(text[cut - 1])) {
            cut--
        }
        return cut.coerceAtLeast(1)
    }

    private companion object {
        const val TRAILING_MARKS = "”’」』）)》】]\"'"
        const val BREAK_CHARS = "，,、；;。！？!?：:"
    }
}