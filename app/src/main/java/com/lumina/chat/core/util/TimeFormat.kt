package com.lumina.chat.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 会话列表里的相对时间：刚刚 / N 分钟前 / N 小时前 / M月d日 */
fun formatSessionTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - timestamp).coerceAtLeast(0)
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 12 * 3_600_000L -> "${diff / 3_600_000L} 小时前"
        else -> SimpleDateFormat("M月d日", Locale.getDefault()).format(Date(timestamp))
    }
}

/** 消息时间：HH:mm */
fun formatMessageTime(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

/** 搜索结果等跨天场景使用的时间：M月d日 HH:mm */
fun formatMessageDateTime(timestamp: Long): String =
    SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()).format(Date(timestamp))

/** 聊天页消息时间分组间隔：与上一条消息相隔不足 5 分钟时不重复显示时间（与微信等聊天应用习惯一致） */
const val MESSAGE_TIME_GROUP_INTERVAL_MS = 5 * 60 * 1000L

/**
 * 是否在消息上方显示时间标签。
 * - 第一条消息始终显示；
 * - 与上一条消息间隔达到 [intervalMs] 才显示，避免连续对话中每条消息都出现 17:03；
 * - 分段时间戳回退（异常数据）时兜底显示。
 */
fun shouldShowMessageTime(
    previousTimestamp: Long?,
    timestamp: Long,
    intervalMs: Long = MESSAGE_TIME_GROUP_INTERVAL_MS,
): Boolean {
    if (previousTimestamp == null) return true
    if (timestamp < previousTimestamp) return true
    return timestamp - previousTimestamp >= intervalMs
}