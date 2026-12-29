package com.lumina.chat.data.model

import androidx.compose.runtime.Composable
import com.lumina.chat.core.i18n.tr

import java.time.LocalDate
import java.time.ZoneId

/** 主动消息发送频率：随机间隔范围与每日上限绑定成一档，保持设置页简洁 */
enum class ProactiveFrequency(
    val labelZh: String,
    val minIntervalMinutes: Int,
    val maxIntervalMinutes: Int,
    val dailyLimit: Int,
) {
    LOW("低频", 120, 240, 2),
    MEDIUM("适中", 60, 150, 3),
    HIGH("活跃", 30, 90, 4),
    ;

    val summaryZh: String
        get() = when (this) {
            LOW -> "约每 2–4 小时随机发送，每天最多 2 条"
            MEDIUM -> "约每 1–2.5 小时随机发送，每天最多 3 条"
            HIGH -> "约每 30–90 分钟随机发送，每天最多 4 条"
        }
}

/** 免打扰时段预设（面向用户的常用档位，文案直接展示时间范围） */
data class QuietPreset(
    val label: String,
    val enabled: Boolean,
    val startMinute: Int,
    val endMinute: Int,
)

val ProactiveQuietPresets: List<QuietPreset> = listOf(
    QuietPreset("不开启", enabled = false, startMinute = 23 * 60, endMinute = 7 * 60),
    QuietPreset("23:00–07:00", enabled = true, startMinute = 23 * 60, endMinute = 7 * 60),
    QuietPreset("22:00–07:00", enabled = true, startMinute = 22 * 60, endMinute = 7 * 60),
    QuietPreset("00:00–08:00", enabled = true, startMinute = 0, endMinute = 8 * 60),
)

/**
 * 主动消息用户设置。
 *
 * [enabledSessionIds] 只保存用户手动勾选的会话；会话被删除后会在排程与执行前自动清理。
 */
data class ProactiveSettings(
    val enabled: Boolean = false,
    val frequency: ProactiveFrequency = ProactiveFrequency.MEDIUM,
    val enabledSessionIds: Set<String> = emptySet(),
    val quietEnabled: Boolean = true,
    val quietStartMinute: Int = 23 * 60,
    val quietEndMinute: Int = 7 * 60,
    val notifyEnabled: Boolean = true,
) {
    val selectedQuietPresetIndex: Int
        get() = ProactiveQuietPresets.indexOfFirst { preset ->
            preset.enabled == quietEnabled &&
                (!enabled || (preset.startMinute == quietStartMinute && preset.endMinute == quietEndMinute))
        }.let { if (it >= 0) it else 1 }

    val quietLabel: String
        get() = if (!quietEnabled) "不开启" else "${formatMinute(quietStartMinute)}–${formatMinute(quietEndMinute)}"

    companion object {
        fun formatMinute(minuteOfDay: Int): String {
            val normalized = ((minuteOfDay % (24 * 60)) + 24 * 60) % (24 * 60)
            return String.format(java.util.Locale.US, "%02d:%02d", normalized / 60, normalized % 60)
        }
    }
}

/** 单个会话的主动消息状态 */
data class ProactiveSessionState(
    val lastSentAt: Long = 0L,
    val unansweredCount: Int = 0,
)

/** 主动消息运行状态（与用户设置一起原子持久化，供 Worker / UI 读取） */
data class ProactiveRuntime(
    val lastGlobalSentAt: Long = 0L,
    val lastAttemptAt: Long = 0L,
    val nextTriggerAt: Long = 0L,
    val dailyDate: String = "",
    val dailySentCount: Int = 0,
    val sessionStates: Map<String, ProactiveSessionState> = emptyMap(),
    val logs: List<ProactiveLogEntry> = emptyList(),
) {
    fun sentCountOn(date: String): Int = if (dailyDate == date) dailySentCount else 0
}

enum class ProactiveOutcome(val labelZh: String) {
    SENT("已发送"),
    PASSED("未发送"),
    SKIPPED("已跳过"),
    FAILED("失败"),
}

/** 最近一次主动消息执行记录；UI 只展示简短结果与原因 */
data class ProactiveLogEntry(
    val id: String,
    val timestamp: Long,
    val sessionId: String,
    val sessionTitle: String,
    val outcome: ProactiveOutcome,
    val detail: String = "",
)

/** 某次主动消息生成的结果：正常回复 / 模型选择沉默 / 失败 */
sealed interface ProactiveReplyResult {
    data class Reply(val content: String) : ProactiveReplyResult
    data object Silent : ProactiveReplyResult
    data class Failure(val message: String) : ProactiveReplyResult
}

/** 本地自然日 key，用于每日上限与跨天重置 */
fun proactiveDateKey(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    LocalDate.ofInstant(java.time.Instant.ofEpochMilli(timestamp), zone).toString()

/** 某个会话最近一次主动消息是否已经超过未回复上限 */
fun ProactiveRuntime.isSessionPaused(sessionId: String, maxUnanswered: Int = MAX_UNANSWERED_PROACTIVE): Boolean =
    (sessionStates[sessionId]?.unansweredCount ?: 0) >= maxUnanswered

const val MAX_UNANSWERED_PROACTIVE = 2
const val MAX_PROACTIVE_LOGS = 20

val ProactiveFrequency.label: String
    @Composable get() = tr(labelZh)

val ProactiveFrequency.summary: String
    @Composable get() = tr(summaryZh)

val ProactiveOutcome.label: String
    @Composable get() = tr(labelZh)
