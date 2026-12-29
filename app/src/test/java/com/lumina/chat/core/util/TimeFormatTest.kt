package com.lumina.chat.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeFormatTest {

    private val base = 1_798_452_000_000L // 任意基准时间

    @Test
    fun firstMessageAlwaysShowsTime() {
        assertTrue(shouldShowMessageTime(null, base))
    }

    @Test
    fun messagesWithinFiveMinutesShareOneTimeLabel() {
        // 同一分钟内的用户消息、AI 回复、分段回复、截图追问等都不重复显示时间
        assertFalse(shouldShowMessageTime(base, base + 30_000L))
        assertFalse(shouldShowMessageTime(base, base + 2 * 60_000L))
        assertFalse(shouldShowMessageTime(base, base + 4 * 60_000L + 59_000L))
    }

    @Test
    fun showsTimeAgainAtFiveMinuteBoundary() {
        assertTrue(shouldShowMessageTime(base, base + MESSAGE_TIME_GROUP_INTERVAL_MS))
        assertTrue(shouldShowMessageTime(base, base + 12 * 60_000L))
    }

    @Test
    fun customIntervalIsRespected() {
        assertFalse(shouldShowMessageTime(base, base + 59_000L, intervalMs = 60_000L))
        assertTrue(shouldShowMessageTime(base, base + 60_000L, intervalMs = 60_000L))
    }

    @Test
    fun outOfOrderTimestampFallsBackToShowingTime() {
        assertTrue(shouldShowMessageTime(base + 60_000L, base))
    }
}