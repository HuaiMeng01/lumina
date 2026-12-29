package com.lumina.chat.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * 设置搜索历史仓库：SharedPreferences 持久化 + StateFlow 暴露。
 * 首次启动写入一组示例搜索词，用户后续搜索会置顶并去重，最多保留 [MAX_HISTORY] 条。
 */
class SearchHistoryRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _history = MutableStateFlow(read())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    fun add(query: String) {
        val term = query.trim()
        if (term.isEmpty()) return
        val next = (listOf(term) + _history.value.filter { it != term }).take(MAX_HISTORY)
        write(next)
    }

    fun clear() {
        write(emptyList())
    }

    private fun read(): List<String> {
        if (!prefs.contains(KEY_HISTORY)) return DEFAULT_HISTORY
        val raw = prefs.getString(KEY_HISTORY, null) ?: return DEFAULT_HISTORY
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val term = array.optString(i).trim()
                    if (term.isNotEmpty()) add(term)
                }
            }.take(MAX_HISTORY)
        }.getOrDefault(emptyList())
    }

    private fun write(list: List<String>) {
        val array = JSONArray()
        list.forEach { array.put(it) }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
        _history.value = list
    }

    private companion object {
        const val PREFS_NAME = "lumina_search_history"
        const val KEY_HISTORY = "history"
        const val MAX_HISTORY = 12
        val DEFAULT_HISTORY = listOf("主题", "深色模式", "高级材质", "柔光玻璃", "版本", "头像")
    }
}