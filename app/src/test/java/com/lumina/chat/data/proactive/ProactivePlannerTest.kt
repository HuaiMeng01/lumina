package com.lumina.chat.data.proactive

import com.lumina.chat.data.model.ProactiveFrequency
import com.lumina.chat.data.model.ProactiveSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random

class ProactivePlannerTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun randomDelay_staysInsideFrequencyRange() {
        val random = Random(42)
        val settings = ProactiveSettings(frequency = ProactiveFrequency.HIGH)
        repeat(200) {
            val delay = ProactivePlanner.randomDelayMinutes(settings, random)
            assertTrue(delay in 30L..90L)
        }
    }

    @Test
    fun quietHours_handleCrossMidnightWindow() {
        val settings = ProactiveSettings(
            quietEnabled = true,
            quietStartMinute = 23 * 60,
            quietEndMinute = 7 * 60,
        )
        assertTrue(ProactivePlanner.isInQuietHours(millis(2026, 12, 29, 23, 30), settings, zone))
        assertTrue(ProactivePlanner.isInQuietHours(millis(2026, 12, 30, 0, 10), settings, zone))
        assertTrue(ProactivePlanner.isInQuietHours(millis(2026, 12, 30, 6, 59), settings, zone))
        assertFalse(ProactivePlanner.isInQuietHours(millis(2026, 12, 30, 7, 0), settings, zone))
        assertFalse(ProactivePlanner.isInQuietHours(millis(2026, 12, 30, 14, 0), settings, zone))
    }

    @Test
    fun quietHours_disabledNeverBlocks() {
        val settings = ProactiveSettings(quietEnabled = false)
        assertFalse(ProactivePlanner.isInQuietHours(millis(2026, 12, 29, 23, 30), settings, zone))
    }

    @Test
    fun computeNextTriggerAt_skipsQuietWindowWithSmallJitter() {
        val settings = ProactiveSettings(
            quietEnabled = true,
            quietStartMinute = 23 * 60,
            quietEndMinute = 7 * 60,
        )
        val now = millis(2026, 12, 29, 22, 30)
        val next = ProactivePlanner.computeNextTriggerAt(
            nowMillis = now,
            delayMinutes = 60,
            settings = settings,
            random = Random(7),
            zone = zone,
        )
        val earliest = millis(2026, 12, 30, 7, 1)
        val latest = millis(2026, 12, 30, 7, 15)
        assertTrue(next in earliest..latest)
    }

    @Test
    fun nextDayActiveStart_usesQuietEndAndNextCalendarDay() {
        val settings = ProactiveSettings(
            quietEnabled = true,
            quietStartMinute = 22 * 60,
            quietEndMinute = 7 * 60 + 30,
        )
        val now = millis(2026, 12, 29, 10, 0)
        val next = ProactivePlanner.nextDayActiveStartAt(now, settings, Random(3), zone)
        val earliest = millis(2026, 12, 30, 7, 30)
        val latest = millis(2026, 12, 30, 7, 50)
        assertTrue(next in earliest..latest)
    }

    @Test
    fun minutesUntilQuietEnd_isAlwaysPositive() {
        val settings = ProactiveSettings(
            quietEnabled = true,
            quietStartMinute = 23 * 60,
            quietEndMinute = 7 * 60,
        )
        val remaining = ProactivePlanner.minutesUntilQuietEnd(
            nowMillis = millis(2026, 12, 29, 23, 30),
            settings = settings,
            random = Random(1),
            zone = zone,
        )
        assertEquals(true, remaining in 451L..465L)
    }
}