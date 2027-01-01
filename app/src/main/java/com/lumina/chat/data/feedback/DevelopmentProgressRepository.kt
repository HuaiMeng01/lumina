package com.lumina.chat.data.feedback

import android.content.Context
import com.lumina.chat.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

enum class ProgressCategory(val label: String) {
    Feature("新功能"),
    Bug("Bug 修复"),
    Other("问题反馈"),
}

enum class ProgressStatus(val label: String, val step: Int) {
    Pending("待确认", 1),
    Accepted("已确认", 2),
    InProgress("开发中", 3),
    PendingRelease("待发版", 4),
    Released("已发布", 5),
    Rejected("已拒绝", 0),
}

data class DevelopmentProgressItem(
    val number: String,
    val title: String,
    val summary: String,
    val category: ProgressCategory,
    val status: ProgressStatus,
    val officialReply: String?,
    val htmlUrl: String,
    val dateText: String,
    val updatedAt: String,
    val commentCount: Int = 0,
)

data class CachedProgress(
    val savedAt: Long,
    val items: List<DevelopmentProgressItem>,
)

/**
 * 纯文本映射规则，集中在这里方便单测。
 * 约定：Issue 标签同时承担分类与进度状态，标签不存在时按内容与开关状态兜底。
 */
object GiteeProgressMapping {
    private val bugKeys = listOf("bug", "缺陷", "故障", "修复", "fix")
    private val featureKeys = listOf("功能", "建议", "需求", "feature", "enhancement", "suggestion")
    private val releasedKeys = listOf("已发布", "已完成", "已修复", "released", "done")
    private val pendingReleaseKeys = listOf("待发版", "待发布", "待更新", "ready")
    private val inProgressKeys = listOf("开发中", "进行中", "处理中", "in progress", "doing", "wip")
    private val acceptedKeys = listOf("已确认", "已采纳", "已收录", "accepted", "confirmed")

    fun classify(labels: List<String>, issueType: String, title: String): ProgressCategory {
        val meta = (labels + issueType).joinToString(" ").lowercase()
        val secondary = title.lowercase()
        return when {
            bugKeys.any { meta.contains(it) } -> ProgressCategory.Bug
            featureKeys.any { meta.contains(it) } -> ProgressCategory.Feature
            bugKeys.any { secondary.contains(it) } -> ProgressCategory.Bug
            featureKeys.any { secondary.contains(it) } -> ProgressCategory.Feature
            else -> ProgressCategory.Other
        }
    }

    /**
     * 状态优先看标签（官方会用它细化「已确认 / 待发版」等中间态），
     * 标签没有再读 Gitee 自带的 Issue 状态：open / progressing / closed / rejected。
     */
    fun resolveStatus(labels: List<String>, state: String): ProgressStatus {
        val text = labels.joinToString(" ").lowercase()
        return when {
            releasedKeys.any { text.contains(it) } -> ProgressStatus.Released
            pendingReleaseKeys.any { text.contains(it) } -> ProgressStatus.PendingRelease
            inProgressKeys.any { text.contains(it) } -> ProgressStatus.InProgress
            acceptedKeys.any { text.contains(it) } -> ProgressStatus.Accepted
            else -> when (state.trim().lowercase()) {
                "closed" -> ProgressStatus.Released
                "progressing" -> ProgressStatus.InProgress
                "rejected" -> ProgressStatus.Rejected
                else -> ProgressStatus.Pending
            }
        }
    }

    fun summarize(raw: String, maxLength: Int = 180): String {
        val cleaned = raw
            .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
            .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
            .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
            .replace(Regex("(?m)^\\s*[-*+]\\s+"), "")
            .replace(Regex("[`*_~>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length > maxLength) {
            cleaned.take(maxLength - 1).trimEnd() + "…"
        } else {
            cleaned
        }
    }

    fun formatDate(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            OffsetDateTime.parse(raw).format(DateTimeFormatter.ofPattern("MM-dd"))
        }.getOrElse {
            raw.take(10)
        }
    }
}

object GiteeIssueParser {
    private const val REPO_PATH = "huaimenga/lumina"
    private const val OWNER_LOGIN = "huaimenga"
    private const val MAX_REPLY_LENGTH = 260

    fun parseIssues(json: String): List<DevelopmentProgressItem> {
        val array = JSONArray(json)
        val items = buildList {
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
                val number = obj.optString("number").ifBlank { obj.optString("id") }
                val title = obj.optString("title").trim()
                if (number.isBlank() || title.isBlank()) continue
                val labels = parseLabels(obj.optJSONArray("labels"))
                val issueType = obj.optString("issue_type")
                val state = obj.optString("state")
                val createdAt = obj.optString("created_at")
                val updatedAt = obj.optString("updated_at").ifBlank { createdAt }
                add(
                    DevelopmentProgressItem(
                        number = number,
                        title = title,
                        summary = GiteeProgressMapping.summarize(obj.optString("body")),
                        category = GiteeProgressMapping.classify(labels, issueType, title),
                        status = GiteeProgressMapping.resolveStatus(
                            labels = labels,
                            state = state,
                        ),
                        officialReply = null,
                        htmlUrl = obj.optString("html_url").ifBlank {
                            "https://gitee.com/$REPO_PATH/issues/$number"
                        },
                        dateText = GiteeProgressMapping.formatDate(createdAt.ifBlank { updatedAt }),
                        updatedAt = updatedAt,
                        commentCount = obj.optInt("comments", 0),
                    ),
                )
            }
        }
        return items.sortedWith(
            compareByDescending<DevelopmentProgressItem> { it.updatedAt }
                .thenByDescending { it.number },
        )
    }

    fun parseLatestOwnerReply(commentsJson: String, ownerLogin: String = OWNER_LOGIN): String? {
        val array = JSONArray(commentsJson)
        var latest: String? = null
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val login = obj.optJSONObject("user")?.optString("login").orEmpty()
            if (!login.equals(ownerLogin, ignoreCase = true)) continue
            val reply = GiteeProgressMapping.summarize(obj.optString("body"), MAX_REPLY_LENGTH)
            if (reply.isNotEmpty()) latest = reply
        }
        return latest
    }

    fun encodeCache(savedAt: Long, items: List<DevelopmentProgressItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("number", item.number)
                    put("title", item.title)
                    put("summary", item.summary)
                    put("category", item.category.name)
                    put("status", item.status.name)
                    put("officialReply", item.officialReply ?: JSONObject.NULL)
                    put("htmlUrl", item.htmlUrl)
                    put("dateText", item.dateText)
                    put("updatedAt", item.updatedAt)
                    put("commentCount", item.commentCount)
                },
            )
        }
        return JSONObject()
            .put("savedAt", savedAt)
            .put("items", array)
            .toString()
    }

    fun decodeCache(raw: String?): CachedProgress? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val savedAt = root.optLong("savedAt", 0L)
            val array = root.optJSONArray("items") ?: return null
            val items = buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val number = obj.optString("number")
                    val title = obj.optString("title")
                    if (number.isBlank() || title.isBlank()) continue
                    add(
                        DevelopmentProgressItem(
                            number = number,
                            title = title,
                            summary = obj.optString("summary"),
                            category = enumValueOrDefault(obj.optString("category"), ProgressCategory.Other),
                            status = enumValueOrDefault(obj.optString("status"), ProgressStatus.Pending),
                            officialReply = if (obj.isNull("officialReply")) {
                                null
                            } else {
                                obj.optString("officialReply").takeIf { it.isNotBlank() }
                            },
                            htmlUrl = obj.optString("htmlUrl"),
                            dateText = obj.optString("dateText"),
                            updatedAt = obj.optString("updatedAt"),
                            commentCount = obj.optInt("commentCount", 0),
                        ),
                    )
                }
            }
            CachedProgress(savedAt = savedAt, items = items)
        }.getOrNull()
    }

    private fun parseLabels(labels: JSONArray?): List<String> {
        if (labels == null) return emptyList()
        return buildList {
            for (index in 0 until labels.length()) {
                when (val value = labels.opt(index)) {
                    is String -> if (value.isNotBlank()) add(value)
                    is JSONObject -> value.optString("name").takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)
}

/**
 * 开发进度：读取 Lumina 的 Gitee Issues 公共 API，本地缓存上次成功结果。
 * 只有用户进入开发进度页或手动刷新时才请求网络。
 */
class DevelopmentProgressRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _items = MutableStateFlow<List<DevelopmentProgressItem>>(emptyList())
    val items: StateFlow<List<DevelopmentProgressItem>> = _items.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow(false)
    val error: StateFlow<Boolean> = _error.asStateFlow()

    private var hasLoaded = false
    private var savedAt = 0L
    private var lastAttemptAt = 0L

    init {
        val cached = GiteeIssueParser.decodeCache(prefs.getString(KEY_CACHE, null))
        if (cached != null) {
            _items.value = cached.items
            savedAt = cached.savedAt
            hasLoaded = true
        }
    }

    fun refresh(force: Boolean = false) {
        if (_loading.value) return
        val now = System.currentTimeMillis()
        if (!force && hasLoaded && now - savedAt < CACHE_TTL_MS) return
        if (!force && _error.value && now - lastAttemptAt < RETRY_COOLDOWN_MS) return
        _loading.value = true
        _error.value = false
        lastAttemptAt = now
        scope.launch {
            try {
                val fetched = fetchIssues()
                _items.value = fetched
                savedAt = System.currentTimeMillis()
                hasLoaded = true
                prefs.edit()
                    .putString(KEY_CACHE, GiteeIssueParser.encodeCache(savedAt, fetched))
                    .apply()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _error.value = true
            } finally {
                _loading.value = false
            }
        }
    }

    private fun fetchIssues(): List<DevelopmentProgressItem> {
        val base = "https://gitee.com/api/v5/repos/$REPO_PATH"
        val issuesJson = get("$base/issues?state=all&per_page=30&sort=updated&direction=desc")
        val parsed = GiteeIssueParser.parseIssues(issuesJson)
        var commentRequests = 0
        return parsed.map { item ->
            if (item.commentCount > 0 && commentRequests < MAX_COMMENT_REQUESTS) {
                commentRequests++
                val reply = runCatching {
                    val commentsJson = get("$base/issues/${item.number}/comments?per_page=50")
                    GiteeIssueParser.parseLatestOwnerReply(commentsJson)
                }.getOrNull()
                item.copy(officialReply = reply)
            } else {
                item
            }
        }
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "Lumina/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return response.body?.string() ?: throw IOException("empty body")
        }
    }

    private companion object {
        const val REPO_PATH = "huaimenga/lumina"
        const val PREFS_NAME = "lumina_development_progress"
        const val KEY_CACHE = "cache_v1"
        const val CACHE_TTL_MS = 5 * 60 * 1000L
        const val RETRY_COOLDOWN_MS = 30 * 1000L
        const val MAX_COMMENT_REQUESTS = 8
    }
}
