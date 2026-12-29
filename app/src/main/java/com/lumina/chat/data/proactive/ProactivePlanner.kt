package com.lumina.chat.data.proactive

import com.lumina.chat.data.model.ProactiveSettings
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/**
 * 主动消息的时间规划（纯计算，不依赖 Android，便于单测）。
 *
 * 约定：
 * - 随机间隔只从当前频率档位里取；
 * - 免打扰时段支持跨午夜，例如 23:00–07:00；
 * - 落在免打扰内会顺延到免打扰结束后再随机等 1–15 分钟；
 * - 每日上限用尽后顺延到次日活跃时段开始。
 */
object ProactivePlanner {
    private const val DEFAULT_DAY_START_MINUTE = 8 * 60
    private const val QUIET_END_JITTER_MINUTES = 15
    private const val NEXT_DAY_JITTER_MINUTES = 20

    fun randomDelayMinutes(
        settings: ProactiveSettings,
        random: Random = Random.Default,
    ): Long {
        val min = settings.frequency.minIntervalMinutes
        val max = settings.frequency.maxIntervalMinutes.coerceAtLeast(min)
        return random.nextInt(min, max + 1).toLong()
    }

    fun isInQuietHours(
        nowMillis: Long,
        settings: ProactiveSettings,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (!settings.quietEnabled) return false
        val start = normalizeMinute(settings.quietStartMinute)
        val end = normalizeMinute(settings.quietEndMinute)
        if (start == end) return false
        val minute = minuteOfDay(nowMillis, zone)
        return if (start > end) {
            minute >= start || minute < end
        } else {
            minute >= start && minute < end
        }
    }

    /** 计算 [nowMillis] 之后最近一次免打扰结束的时间点（调用方通常已确认当前处于免打扰） */
    fun nextQuietEndAt(
        nowMillis: Long,
        settings: ProactiveSettings,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val endMinute = normalizeMinute(settings.quietEndMinute)
        val endTime = LocalTime.of(endMinute / 60, endMinute % 60)
        val current = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var end = current.toLocalDate().atTime(endTime).atZone(zone)
        if (end.toInstant().toEpochMilli() <= nowMillis) {
            end = current.toLocalDate().plusDays(1).atTime(endTime).atZone(zone)
        }
        return end.toInstant().toEpochMilli()
    }

    fun minutesUntilQuietEnd(
        nowMillis: Long,
        settings: ProactiveSettings,
        random: Random = Random.Default,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val remaining = ceilMinutes(nextQuietEndAt(nowMillis, settings, zone) - nowMillis)
        return (remaining + random.nextInt(1, QUIET_END_JITTER_MINUTES + 1)).coerceAtLeast(1)
    }

    /** 次日允许发送的起点：开启免打扰时取免打扰结束时间，否则取默认 08:00 */
    fun nextDayActiveStartAt(
        nowMillis: Long,
        settings: ProactiveSettings,
        random: Random = Random.Default,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val startMinute = if (settings.quietEnabled) {
            normalizeMinute(settings.quietEndMinute)
        } else {
            DEFAULT_DAY_START_MINUTE
        }
        val startTime = LocalTime.of(startMinute / 60, startMinute % 60)
        val current = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val nextDayStart = current.toLocalDate().plusDays(1).atTime(startTime).atZone(zone)
            .toInstant().toEpochMilli()
        return nextDayStart + random.nextInt(0, NEXT_DAY_JITTER_MINUTES + 1) * 60_000L
    }

    fun minutesUntilNextDayStart(
        nowMillis: Long,
        settings: ProactiveSettings,
        random: Random = Random.Default,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val remaining = ceilMinutes(nextDayActiveStartAt(nowMillis, settings, random, zone) - nowMillis)
        return remaining.coerceAtLeast(1)
    }

    fun computeNextTriggerAt(
        nowMillis: Long,
        delayMinutes: Long,
        settings: ProactiveSettings,
        random: Random = Random.Default,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        var candidate = nowMillis + delayMinutes.coerceAtLeast(1) * 60_000L
        if (isInQuietHours(candidate, settings, zone)) {
            candidate = nextQuietEndAt(candidate, settings, zone) +
                random.nextInt(1, QUIET_END_JITTER_MINUTES + 1) * 60_000L
        }
        return candidate
    }

    private fun minuteOfDay(millis: Long, zone: ZoneId): Int {
        val time = Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
        return time.hour * 60 + time.minute
    }

    private fun normalizeMinute(minute: Int): Int {
        val day = 24 * 60
        return ((minute % day) + day) % day
    }

    private fun ceilMinutes(millis: Long): Long {
        if (millis <= 0L) return 0L
        return (millis + 59_999L) / 60_000L
    }
}