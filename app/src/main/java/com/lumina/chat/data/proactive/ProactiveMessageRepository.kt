package com.lumina.chat.data.proactive

import android.content.Context
import com.lumina.chat.data.model.MAX_PROACTIVE_LOGS
import com.lumina.chat.data.model.ProactiveFrequency
import com.lumina.chat.data.model.ProactiveLogEntry
import com.lumina.chat.data.model.ProactiveOutcome
import com.lumina.chat.data.model.ProactiveRuntime
import com.lumina.chat.data.model.ProactiveSessionState
import com.lumina.chat.data.model.ProactiveSettings
import com.lumina.chat.data.model.proactiveDateKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

/**
 * 主动消息设置与运行状态的本地存储（JSON 文件，原子写入）。
 *
 * 设置页修改、Worker 执行、日志记录都会经过同一把锁，避免后台任务和前台操作互相覆盖。
 * 所有写操作都同步落盘，Worker 结束前不依赖异步队列。
 */
class ProactiveMessageRepository(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val lock = Any()

    private val _settings = MutableStateFlow(ProactiveSettings())
    val settings: StateFlow<ProactiveSettings> = _settings.asStateFlow()

    private val _runtime = MutableStateFlow(ProactiveRuntime())
    val runtime: StateFlow<ProactiveRuntime> = _runtime.asStateFlow()

    init {
        load()
    }

    fun updateSettings(transform: (ProactiveSettings) -> ProactiveSettings): ProactiveSettings =
        synchronized(lock) {
            val updated = transform(_settings.value)
            if (updated != _settings.value) {
                _settings.value = updated
                persistNowLocked()
            }
            updated
        }

    fun updateRuntime(transform: (ProactiveRuntime) -> ProactiveRuntime): ProactiveRuntime =
        synchronized(lock) {
            val updated = transform(_runtime.value)
            if (updated != _runtime.value) {
                _runtime.value = updated
                persistNowLocked()
            }
            updated
        }

    fun setEnabledSession(sessionId: String, enabled: Boolean) = synchronized(lock) {
        val settings = _settings.value
        val updatedIds = if (enabled) {
            settings.enabledSessionIds + sessionId
        } else {
            settings.enabledSessionIds - sessionId
        }
        val runtime = _runtime.value
        val updatedStates = if (enabled) runtime.sessionStates else runtime.sessionStates - sessionId
        val settingsChanged = updatedIds != settings.enabledSessionIds
        val runtimeChanged = updatedStates != runtime.sessionStates
        if (settingsChanged) {
            _settings.value = settings.copy(enabledSessionIds = updatedIds)
        }
        if (runtimeChanged) {
            _runtime.value = runtime.copy(sessionStates = updatedStates)
        }
        if (settingsChanged || runtimeChanged) persistNowLocked()
        Unit
    }

    fun removeSession(sessionId: String) = synchronized(lock) {
        val settings = _settings.value
        val runtime = _runtime.value
        val updatedIds = settings.enabledSessionIds - sessionId
        val updatedStates = runtime.sessionStates - sessionId
        if (updatedIds != settings.enabledSessionIds) {
            _settings.value = settings.copy(enabledSessionIds = updatedIds)
        }
        if (updatedStates != runtime.sessionStates) {
            _runtime.value = runtime.copy(sessionStates = updatedStates)
        }
        if (updatedIds != settings.enabledSessionIds || updatedStates != runtime.sessionStates) {
            persistNowLocked()
        }
        Unit
    }

    /** 清理已经不存在的会话勾选与运行状态；返回是否仍有启用的有效会话 */
    fun pruneSessions(validSessionIds: Set<String>): Boolean = synchronized(lock) {
        val settings = _settings.value
        val runtime = _runtime.value
        val updatedIds = settings.enabledSessionIds.filterTo(linkedSetOf()) { it in validSessionIds }
        val updatedStates = runtime.sessionStates.filterKeys { it in validSessionIds }
        val settingsChanged = updatedIds != settings.enabledSessionIds
        val runtimeChanged = updatedStates != runtime.sessionStates
        if (settingsChanged) {
            _settings.value = settings.copy(enabledSessionIds = updatedIds)
        }
        if (runtimeChanged) {
            _runtime.value = runtime.copy(sessionStates = updatedStates)
        }
        if (settingsChanged || runtimeChanged) persistNowLocked()
        updatedIds.isNotEmpty()
    }

    /** 用户在该会话开口后，连续未回复计数清零 */
    fun resetUnanswered(sessionId: String) = synchronized(lock) {
        val runtime = _runtime.value
        val state = runtime.sessionStates[sessionId] ?: return@synchronized
        if (state.unansweredCount == 0) return@synchronized
        _runtime.value = runtime.copy(
            sessionStates = runtime.sessionStates + (sessionId to state.copy(unansweredCount = 0)),
        )
        persistNowLocked()
    }

    /** 记录一次成功写入会话的主动消息 */
    fun markSent(sessionId: String, timestamp: Long) = synchronized(lock) {
        val runtime = _runtime.value
        val date = proactiveDateKey(timestamp)
        val count = runtime.sentCountOn(date)
        val state = runtime.sessionStates[sessionId] ?: ProactiveSessionState()
        _runtime.value = runtime.copy(
            lastGlobalSentAt = timestamp,
            lastAttemptAt = timestamp,
            dailyDate = date,
            dailySentCount = count + 1,
            sessionStates = runtime.sessionStates + (
                sessionId to state.copy(
                    lastSentAt = timestamp,
                    unansweredCount = state.unansweredCount + 1,
                )
                ),
        )
        persistNowLocked()
    }

    fun markAttempt(timestamp: Long) = synchronized(lock) {
        val runtime = _runtime.value
        if (runtime.lastAttemptAt != timestamp) {
            _runtime.value = runtime.copy(lastAttemptAt = timestamp)
            persistNowLocked()
        }
    }

    fun markPassed(timestamp: Long) = synchronized(lock) {
        val runtime = _runtime.value
        _runtime.value = runtime.copy(lastAttemptAt = timestamp)
        persistNowLocked()
    }

    fun setNextTriggerAt(timestamp: Long) = synchronized(lock) {
        val runtime = _runtime.value
        if (runtime.nextTriggerAt != timestamp) {
            _runtime.value = runtime.copy(nextTriggerAt = timestamp)
            persistNowLocked()
        }
    }

    fun appendLog(entry: ProactiveLogEntry) = synchronized(lock) {
        val runtime = _runtime.value
        val logs = (listOf(entry) + runtime.logs).take(MAX_PROACTIVE_LOGS)
        _runtime.value = runtime.copy(logs = logs)
        persistNowLocked()
    }

    fun clearLogs() = synchronized(lock) {
        val runtime = _runtime.value
        if (runtime.logs.isNotEmpty()) {
            _runtime.value = runtime.copy(logs = emptyList())
            persistNowLocked()
        }
    }

    // ---------------- 持久化 ----------------

    private fun load() = synchronized(lock) {
        if (!file.exists()) return@synchronized
        runCatching {
            val root = JSONObject(file.readText())
            val settingsJson = root.optJSONObject("settings")
            val runtimeJson = root.optJSONObject("runtime")
            if (settingsJson != null) {
                _settings.value = settingsJson.toSettings()
            }
            if (runtimeJson != null) {
                _runtime.value = runtimeJson.toRuntime()
            }
        }
    }

    private fun persistNowLocked() {
        runCatching {
            val root = JSONObject()
            root.put("version", 1)
            root.put("settings", _settings.value.toJson())
            root.put("runtime", _runtime.value.toJson())
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "$FILE_NAME.tmp")
            temp.writeText(root.toString())
            val tempPath = temp.toPath()
            val targetPath = file.toPath()
            try {
                Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun ProactiveSettings.toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("frequency", frequency.name)
        put("enabledSessionIds", JSONArray(enabledSessionIds.toList()))
        put("quietEnabled", quietEnabled)
        put("quietStartMinute", quietStartMinute)
        put("quietEndMinute", quietEndMinute)
        put("notifyEnabled", notifyEnabled)
    }

    private fun JSONObject.toSettings(): ProactiveSettings {
        val ids = optJSONArray("enabledSessionIds")?.let { array ->
            linkedSetOf<String>().apply {
                for (index in 0 until array.length()) {
                    array.optString(index).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }.orEmpty()
        return ProactiveSettings(
            enabled = optBoolean("enabled", false),
            frequency = optString("frequency")
                .takeIf { it.isNotBlank() }
                ?.let { runCatching { ProactiveFrequency.valueOf(it) }.getOrNull() }
                ?: ProactiveFrequency.MEDIUM,
            enabledSessionIds = ids,
            quietEnabled = optBoolean("quietEnabled", true),
            quietStartMinute = optInt("quietStartMinute", 23 * 60).coerceIn(0, 24 * 60 - 1),
            quietEndMinute = optInt("quietEndMinute", 7 * 60).coerceIn(0, 24 * 60 - 1),
            notifyEnabled = optBoolean("notifyEnabled", true),
        )
    }

    private fun ProactiveRuntime.toJson(): JSONObject = JSONObject().apply {
        put("lastGlobalSentAt", lastGlobalSentAt)
        put("lastAttemptAt", lastAttemptAt)
        put("nextTriggerAt", nextTriggerAt)
        put("dailyDate", dailyDate)
        put("dailySentCount", dailySentCount)
        val statesJson = JSONObject()
        sessionStates.forEach { (sessionId, state) ->
            statesJson.put(
                sessionId,
                JSONObject()
                    .put("lastSentAt", state.lastSentAt)
                    .put("unansweredCount", state.unansweredCount),
            )
        }
        put("sessionStates", statesJson)
        val logsArray = JSONArray()
        logs.forEach { entry ->
            logsArray.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("timestamp", entry.timestamp)
                    .put("sessionId", entry.sessionId)
                    .put("sessionTitle", entry.sessionTitle)
                    .put("outcome", entry.outcome.name)
                    .put("detail", entry.detail),
            )
        }
        put("logs", logsArray)
    }

    private fun JSONObject.toRuntime(): ProactiveRuntime {
        val states = linkedMapOf<String, ProactiveSessionState>()
        optJSONObject("sessionStates")?.let { statesJson ->
            val keys = statesJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val stateJson = statesJson.optJSONObject(key) ?: continue
                states[key] = ProactiveSessionState(
                    lastSentAt = stateJson.optLong("lastSentAt", 0L),
                    unansweredCount = stateJson.optInt("unansweredCount", 0).coerceAtLeast(0),
                )
            }
        }
        val logs = mutableListOf<ProactiveLogEntry>()
        optJSONArray("logs")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val outcome = item.optString("outcome")
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { ProactiveOutcome.valueOf(it) }.getOrNull() }
                    ?: ProactiveOutcome.SKIPPED
                logs += ProactiveLogEntry(
                    id = item.optString("id").ifBlank { "log-$index" },
                    timestamp = item.optLong("timestamp", 0L),
                    sessionId = item.optString("sessionId"),
                    sessionTitle = item.optString("sessionTitle"),
                    outcome = outcome,
                    detail = item.optString("detail"),
                )
            }
        }
        return ProactiveRuntime(
            lastGlobalSentAt = optLong("lastGlobalSentAt", 0L),
            lastAttemptAt = optLong("lastAttemptAt", 0L),
            nextTriggerAt = optLong("nextTriggerAt", 0L),
            dailyDate = optString("dailyDate"),
            dailySentCount = optInt("dailySentCount", 0).coerceAtLeast(0),
            sessionStates = states,
            logs = logs.take(MAX_PROACTIVE_LOGS),
        )
    }

    companion object {
        private const val FILE_NAME = "proactive_message.json"
    }
}