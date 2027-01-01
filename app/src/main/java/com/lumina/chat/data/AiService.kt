package com.lumina.chat.data

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.data.model.WebSearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** 暴露给 OpenAI 兼容接口的一个函数工具（由 MCP 工具转换而来） */
data class AiToolDefinition(
    val name: String,
    val description: String,
    val parametersJson: String,
)

/** 模型返回的一次工具调用 */
data class AiToolCall(
    val id: String,
    val name: String,
    val arguments: String,
)

/** 发给模型的一轮对话（system 提示词单独传）；[imageDataUrl] 非空时以 OpenAI 多模态 content 数组发送 */
data class AiTurn(
    val role: String,
    val content: String,
    val imageDataUrl: String? = null,
    /** 非空时该轮为 assistant 的 tool_calls 消息 */
    val toolCalls: List<AiToolCall> = emptyList(),
    /** 非空时该轮为 role=tool 的工具结果消息 */
    val toolCallId: String? = null,
)

/** 流式响应事件：文本增量、模型发起的工具调用、服务端联网搜索进度，或服务商给出的结束原因 */
sealed interface AiStreamEvent {
    data class Text(val delta: String) : AiStreamEvent
    data class ToolCalls(val calls: List<AiToolCall>) : AiStreamEvent
    data class WebSearchStarted(val queries: List<String> = emptyList()) : AiStreamEvent
    data class WebSearchCompleted(
        val sources: List<WebSearchSource> = emptyList(),
        val failed: Boolean = false,
    ) : AiStreamEvent
    data class Finished(val reason: String) : AiStreamEvent
}

/** 测试连接结果 */
sealed interface ConnectionTestResult {
    data class Success(val latencyMs: Long, val replyPreview: String) : ConnectionTestResult
    data class Failure(val message: String) : ConnectionTestResult
}

/** API 调用异常：message 已是可直接展示给用户的中文说明 */
class AiException(message: String, val retryable: Boolean = false) : IOException(message)

/** 地址与 Key 校验；获取模型列表只需这两项；返回 null 表示可用 */
fun validateAiEndpoint(config: AiConfig): String? {
    val baseUrl = config.baseUrl.trim()
    if (baseUrl.isBlank()) return trAnywhere("请先填写 API 地址")
    if (!baseUrl.startsWith("https://") && !baseUrl.startsWith("http://")) {
        return trAnywhere("API 地址需以 https:// 开头")
    }
    if (baseUrl.startsWith("http://") && !isLoopbackUrl(baseUrl)) {
        return trAnywhere("API 地址需使用 https://（本机地址除外）")
    }
    if (config.apiKey.isBlank()) return trAnywhere("请先填写 API Key")
    return null
}

/** 表单校验；返回 null 表示配置齐全 */
fun validateAiConfig(config: AiConfig): String? {
    validateAiEndpoint(config)?.let { return it }
    if (config.model.isBlank()) return trAnywhere("请先填写模型名称")
    return null
}

private fun isLoopbackUrl(url: String): Boolean {
    val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
    return host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "[::1]"
}

/**
 * 判断当前配置是否走小米 MiMo 接口：
 * 除了服务商下拉框选 MiMo，也兼容在「自定义」里填 MiMo 官方地址的情况，
 * 否则会漏掉关闭思维链（MiMo-V2.6 默认开启思考，且会占用输出长度）。
 */
internal fun isMiMoConfig(config: AiConfig): Boolean {
    val baseUrl = config.baseUrl.trim().lowercase()
    return config.provider == AiProvider.MiMo ||
        baseUrl.contains("xiaomimimo.com") ||
        baseUrl.contains("mimo.mi.com")
}

/**
 * 请求是否应声明 DeepSeek 服务端联网工具：仅当调用方明确开启、当前配置已开启联网搜索、
 * 服务商为 DeepSeek 官方接口且实际模型为 deepseek-flash 时才下发，避免兼容网关返回 400。
 */
internal fun resolveDeepSeekWebSearch(config: AiConfig, requested: Boolean): Boolean =
    requested && config.webSearchEnabled && config.supportsWebSearch && config.isWebSearchModelCompatible

/**
 * AI 回复网关。当前实现为 OpenAI 兼容协议（DeepSeek / 硅基流动 / 自定义）。
 */
interface AiService {
    /** 流式返回文本增量与工具调用事件；取消收集即取消 HTTP 请求 */
    fun streamChat(
        config: AiConfig,
        systemPrompt: String,
        turns: List<AiTurn>,
        tools: List<AiToolDefinition> = emptyList(),
        /** 是否按配置声明 DeepSeek 服务端联网工具（主动消息与记忆整理不启用） */
        webSearch: Boolean = false,
    ): Flow<AiStreamEvent>

    /** 用真实 chat/completions 请求验证地址、Key、模型是否可用 */
    suspend fun testConnection(config: AiConfig): ConnectionTestResult

    /** 拉取当前服务商可用的模型 ID 列表（GET /models），失败时抛出 AiException */
    suspend fun listModels(config: AiConfig): List<String>
}

/**
 * OpenAI 兼容流式服务：
 * POST {baseUrl}/chat/completions（stream=true），解析 SSE `data:` 行里的 choices[0].delta.content。
 * 支持 DeepSeek、硅基流动及任意兼容网关；不在日志中输出 API Key。
 */
class OpenAiCompatibleService : AiService {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val testClient: OkHttpClient = client.newBuilder()
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    override fun streamChat(
        config: AiConfig,
        systemPrompt: String,
        turns: List<AiTurn>,
        tools: List<AiToolDefinition>,
        webSearch: Boolean,
    ): Flow<AiStreamEvent> = channelFlow {
        val validation = validateAiConfig(config)
        if (validation != null) {
            close(AiException(validation, retryable = false))
            return@channelFlow
        }
        val request = try {
            buildChatRequest(
                config = config,
                systemPrompt = systemPrompt,
                turns = turns,
                stream = true,
                tools = tools,
                webSearch = webSearch,
            )
        } catch (e: Exception) {
            close(AiException(trAnywhere("请求参数异常：%1\$s", e.message ?: trAnywhere("未知错误")), retryable = false))
            return@channelFlow
        }
        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (isClosedForSend) return
                close(AiException(mapIoException(e), retryable = true))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    try {
                        if (!resp.isSuccessful) {
                            val body = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                            close(
                                AiException(
                                    mapHttpError(resp.code, body),
                                    retryable = !isQuotaOrBalanceError(body) && isRetryableHttpCode(resp.code),
                                ),
                            )
                            return
                        }
                        val source = resp.body?.source()
                        if (source == null) {
                            close(AiException(trAnywhere("服务返回了空响应"), retryable = true))
                            return
                        }
                        val toolCallBuilders = sortedMapOf<Int, ToolCallBuilder>()
                        var finishReason: String? = null
                        var sawDone = false
                        while (!isClosedForSend) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data.isEmpty()) continue
                            if (data == "[DONE]") {
                                sawDone = true
                                break
                            }
                            val root = runCatching { JSONObject(data) }.getOrNull() ?: continue
                            if (root.has("error")) {
                                val message = root.optJSONObject("error")?.stringOrNull("message").orEmpty()
                                val detail = message.ifBlank { trAnywhere("未知错误") }
                                val text = if (isQuotaOrBalanceError(detail)) {
                                    trAnywhere("账户余额或额度不足（%1\$s）", detail.take(160))
                                } else {
                                    trAnywhere("服务返回错误：%1\$s", detail)
                                }
                                close(AiException(text, retryable = false))
                                return
                            }
                            val choice = root.optJSONArray("choices")?.optJSONObject(0) ?: continue
                            choice.stringOrNull("finish_reason")?.takeIf { it.isNotBlank() }?.let { reason ->
                                finishReason = reason
                            }
                            // DeepSeek 联网搜索过程通过 choice.server_tool_event 与 delta 并列下发
                            parseServerToolEvent(choice)?.let { event -> trySend(event) }
                            val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message")
                            // 注意：Android 的 org.json 对 JSON null 调 optString 会得到字符串 "null"，
                            // MiMo 等兼容接口常在尾块返回 "content": null，必须只接受真正的字符串。
                            val content = delta?.stringOrNull("content")
                            if (!content.isNullOrEmpty()) {
                                trySend(AiStreamEvent.Text(content))
                            }
                            // 最后一块 delta 会带 annotations（引用）与 server_tool_calls（完整搜索来源）
                            parseDeltaWebSources(delta)?.let { event -> trySend(event) }
                            val toolCalls = delta?.optJSONArray("tool_calls")
                            if (toolCalls != null) {
                                for (i in 0 until toolCalls.length()) {
                                    val item = toolCalls.optJSONObject(i) ?: continue
                                    val index = item.optInt("index", i)
                                    val builder = toolCallBuilders.getOrPut(index) { ToolCallBuilder() }
                                    item.stringOrNull("id")?.takeIf { it.isNotBlank() }?.let { id ->
                                        if (builder.id.isBlank()) builder.id = id
                                    }
                                    val function = item.optJSONObject("function")
                                    function?.stringOrNull("name")?.let { builder.name.append(it) }
                                    function?.let { fn ->
                                        val args = fn.opt("arguments")
                                        when (args) {
                                            is String -> builder.arguments.append(args)
                                            is JSONObject, is JSONArray -> builder.arguments.append(args.toString())
                                        }
                                    }
                                }
                            }
                        }
                        if (!isClosedForSend) {
                            // 既没有 [DONE] 也没有 finish_reason 就 EOF：连接被中途掐断，不能把半句话当完整回复
                            if (!sawDone && finishReason.isNullOrBlank()) {
                                close(AiException(trAnywhere("连接提前中断，回复未完成"), retryable = true))
                                return
                            }
                            if (toolCallBuilders.isNotEmpty()) {
                                val calls = toolCallBuilders.entries.map { (index, builder) ->
                                    AiToolCall(
                                        id = builder.id.ifBlank { "mcp_call_${System.currentTimeMillis()}_$index" },
                                        name = builder.name.toString().trim(),
                                        arguments = builder.arguments.toString(),
                                    )
                                }.filter { it.name.isNotEmpty() }
                                if (calls.isNotEmpty()) {
                                    trySend(AiStreamEvent.ToolCalls(calls))
                                }
                            }
                            finishReason?.let { trySend(AiStreamEvent.Finished(it)) }
                            close()
                        }
                    } catch (e: IOException) {
                        // 流读取阶段的网络异常（连接被重置 / 超时 / 被中断）按统一中文文案提示，
                        // 交由 ChatEngine 保留已输出内容后决定是否重试。
                        if (!isClosedForSend) {
                            close(AiException(mapIoException(e), retryable = true))
                        }
                    } catch (t: Throwable) {
                        if (!isClosedForSend) {
                            close(AiException(trAnywhere("读取流式响应失败：%1\$s", t.message ?: t.javaClass.simpleName), retryable = true))
                        }
                    }
                }
            }
        })
        awaitClose { call.cancel() }
    // 分段回复在收集端有 420ms 停顿；用无限缓冲避免上游快速输出时 trySend 丢块。
    }.buffer(Channel.UNLIMITED)

    override suspend fun testConnection(config: AiConfig): ConnectionTestResult = withContext(Dispatchers.IO) {
        validateAiConfig(config)?.let { return@withContext ConnectionTestResult.Failure(it) }
        val startedAt = System.nanoTime()
        val request = try {
            buildChatRequest(
                config = config,
                systemPrompt = "",
                turns = listOf(AiTurn("user", trAnywhere("你好"))),
                stream = false,
                maxTokens = 1,
            )
        } catch (e: Exception) {
            return@withContext ConnectionTestResult.Failure(trAnywhere("请求参数异常：%1\$s", e.message ?: trAnywhere("未知错误")))
        }
        try {
            testClient.newCall(request).execute().use { response ->
                val body = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                if (!response.isSuccessful) {
                    return@withContext ConnectionTestResult.Failure(mapHttpError(response.code, body))
                }
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@withContext ConnectionTestResult.Failure(trAnywhere("响应格式异常：不是有效的 JSON"))
                if (json.has("error")) {
                    val message = json.optJSONObject("error")?.stringOrNull("message").orEmpty()
                    return@withContext ConnectionTestResult.Failure(trAnywhere("服务返回错误：%1\$s", message.ifBlank { trAnywhere("未知错误") }))
                }
                val choices = json.optJSONArray("choices")
                if (choices == null || choices.length() == 0) {
                    return@withContext ConnectionTestResult.Failure(trAnywhere("响应格式异常：未返回 choices"))
                }
                val preview = choices.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.stringOrNull("content")
                    .orEmpty()
                    .trim()
                    .replace('\n', ' ')
                    .take(24)
                val latency = (System.nanoTime() - startedAt) / 1_000_000
                ConnectionTestResult.Success(
                    latencyMs = latency,
                    replyPreview = preview.ifBlank { trAnywhere("模型已响应") },
                )
            }
        } catch (e: IOException) {
            ConnectionTestResult.Failure(mapIoException(e))
        } catch (e: Exception) {
            ConnectionTestResult.Failure(trAnywhere("连接失败：%1\$s", e.message ?: e.javaClass.simpleName))
        }
    }

    override suspend fun listModels(config: AiConfig): List<String> = withContext(Dispatchers.IO) {
        validateAiEndpoint(config)?.let { throw AiException(it, retryable = false) }
        val request = Request.Builder()
            .url(modelsUrl(config.baseUrl))
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Accept", "application/json")
            .header("User-Agent", "Lumina/0.1 (Android)")
            .get()
            .build()
        try {
            testClient.newCall(request).execute().use { response ->
                val body = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                if (!response.isSuccessful) {
                    throw AiException(mapHttpError(response.code, body), retryable = false)
                }
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: throw AiException(trAnywhere("响应格式异常：不是有效的 JSON"), retryable = false)
                if (json.has("error")) {
                    val message = json.optJSONObject("error")?.stringOrNull("message").orEmpty()
                    throw AiException(
                        trAnywhere("服务返回错误：%1\$s", message.ifBlank { trAnywhere("未知错误") }),
                        retryable = false,
                    )
                }
                val models = parseModelIds(json)
                if (models.isEmpty()) {
                    throw AiException(trAnywhere("服务商没有返回可用模型"), retryable = false)
                }
                models
            }
        } catch (e: AiException) {
            throw e
        } catch (e: IOException) {
            throw AiException(mapIoException(e), retryable = false)
        } catch (e: Exception) {
            throw AiException(trAnywhere("获取模型失败：%1\$s", e.message ?: e.javaClass.simpleName), retryable = false)
        }
    }

    internal fun buildChatRequest(
        config: AiConfig,
        systemPrompt: String,
        turns: List<AiTurn>,
        stream: Boolean,
        maxTokens: Int? = null,
        tools: List<AiToolDefinition> = emptyList(),
        webSearch: Boolean = false,
    ): Request {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        turns.forEach { turn ->
            when {
                turn.toolCalls.isNotEmpty() -> {
                    val calls = JSONArray()
                    turn.toolCalls.forEach { call ->
                        calls.put(
                            JSONObject()
                                .put("id", call.id)
                                .put("type", "function")
                                .put(
                                    "function",
                                    JSONObject()
                                        .put("name", call.name)
                                        .put("arguments", call.arguments.ifBlank { "{}" }),
                                ),
                        )
                    }
                    messages.put(
                        JSONObject()
                            .put("role", "assistant")
                            // 空内容用空字符串而不是 null：DeepSeek / 部分兼容网关对 assistant tool_calls 的 null content 校验更严格
                            .put("content", turn.content.ifBlank { "" })
                            .put("tool_calls", calls),
                    )
                }
                turn.toolCallId != null -> {
                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", turn.toolCallId)
                            .put("content", turn.content),
                    )
                }
                turn.imageDataUrl != null -> {
                    val parts = JSONArray()
                    if (turn.content.isNotBlank()) {
                        parts.put(JSONObject().put("type", "text").put("text", turn.content))
                    }
                    parts.put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", turn.imageDataUrl)),
                    )
                    messages.put(JSONObject().put("role", turn.role).put("content", parts))
                }
                else -> {
                    messages.put(JSONObject().put("role", turn.role).put("content", turn.content))
                }
            }
        }
        val includeWebSearch = resolveDeepSeekWebSearch(config, webSearch)
        val payload = JSONObject().apply {
            put("model", config.model.trim())
            put("messages", messages)
            put("stream", stream)
            if (tools.isNotEmpty() || includeWebSearch) {
                val array = JSONArray()
                tools.forEach { tool ->
                    val schema = runCatching { JSONObject(tool.parametersJson) }.getOrNull()
                        ?: JSONObject().put("type", "object").put("properties", JSONObject())
                    array.put(
                        JSONObject()
                            .put("type", "function")
                            .put(
                                "function",
                                JSONObject()
                                    .put("name", tool.name)
                                    .put("description", tool.description)
                                    .put("parameters", schema),
                            ),
                    )
                }
                if (includeWebSearch) {
                    // DeepSeek 服务端联网工具：只声明在 tools 中，不能把它写进 tool_choice（会 400）
                    array.put(JSONObject().put("type", "deepseek_web_search"))
                }
                put("tools", array)
                if (tools.isNotEmpty()) {
                    // 部分兼容网关在带上 tools 时不会默认自动选择函数，必须显式声明 auto
                    put("tool_choice", "auto")
                }
            }
            if (isMiMoConfig(config)) {
                // MiMo-V2.6 默认开启思维链，会先流式输出 reasoning_content，导致聊天气泡长时间空白；
                // 这里显式关闭，直接输出正文。MiMo 使用 max_completion_tokens 而非 max_tokens。
                put("thinking", JSONObject().put("type", "disabled"))
                if (maxTokens != null) put("max_completion_tokens", maxTokens)
            } else if (maxTokens != null) {
                put("max_tokens", maxTokens)
            }
        }
        val requestBuilder = Request.Builder()
            .url(chatCompletionsUrl(config.baseUrl))
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .header("Accept", if (stream) "text/event-stream" else "application/json")
            .header("User-Agent", "Lumina/0.1 (Android)")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        return requestBuilder.build()
    }

    private fun chatCompletionsUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    private fun isRetryableHttpCode(code: Int): Boolean = code == 408 || code == 409 || code == 429 || code in 500..599

private fun isQuotaOrBalanceError(body: String): Boolean {
        val lower = body.lowercase(java.util.Locale.ROOT)
        return listOf(
            "insufficient_quota",
            "insufficient balance",
            "insufficient_balance",
            "余额",
            "欠费",
            "额度不足",
            "资源不足",
            "quota exceeded",
            "exceeded your current quota",
        ).any { it in lower }
    }

    private fun mapHttpError(code: Int, body: String): String {
        val json = runCatching { JSONObject(body) }.getOrNull()
        val apiMessage = json?.optJSONObject("error")?.stringOrNull("message")?.takeIf { it.isNotBlank() }
            ?: json?.stringOrNull("message")?.takeIf { it.isNotBlank() }
        val quotaIssue = apiMessage?.let(::isQuotaOrBalanceError) == true || isQuotaOrBalanceError(body)
        val prefix = when {
            quotaIssue -> trAnywhere("账户余额或额度不足")
            code == 400 -> trAnywhere("请求参数有误")
            code == 401 -> trAnywhere("鉴权失败：API Key 无效或已过期")
            code == 402 -> trAnywhere("账户余额不足")
            code == 403 -> trAnywhere("无权访问该模型")
            code == 404 -> trAnywhere("接口地址或模型不存在")
            code == 408 -> trAnywhere("请求超时")
            code == 429 -> trAnywhere("请求过于频繁或额度不足")
            code in 500..599 -> trAnywhere("服务商暂时不可用")
            else -> trAnywhere("请求失败（HTTP %1\$d）", code)
        }
        val detail = apiMessage?.take(160)
        return if (detail.isNullOrBlank()) prefix else trAnywhere("%1\$s（%2\$s）", prefix, detail)
    }

    private fun mapIoException(e: IOException): String = when (e) {
        is SocketTimeoutException -> trAnywhere("请求超时，请检查网络或稍后重试")
        is UnknownHostException -> trAnywhere("无法连接服务器，请检查 API 地址或网络")
        is ConnectException -> trAnywhere("连接服务器失败，请检查网络")
        is SSLException -> trAnywhere("安全连接失败（TLS 证书或协议不匹配）")
        is java.io.EOFException -> trAnywhere("连接被中断，请检查网络后重试")
        else -> trAnywhere("网络连接中断，请检查网络后重试")
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

/** 合并联网搜索来源：按 url 去重并保持首次出现顺序，标题缺失时回退到 URL */
internal fun mergeWebSearchSources(
    existing: List<WebSearchSource>,
    incoming: List<WebSearchSource>,
): List<WebSearchSource> {
    val merged = LinkedHashMap<String, WebSearchSource>()
    (existing + incoming).forEach { source ->
        val url = source.url.trim()
        if (url.isEmpty()) return@forEach
        val title = source.title.trim().takeIf { it.isNotBlank() && it != url }.orEmpty()
        val current = merged[url]
        merged[url] = if (current == null) {
            WebSearchSource(url = url, title = title)
        } else {
            val currentTitle = current.title.trim().takeIf { it.isNotBlank() && it != url }.orEmpty()
            current.copy(title = currentTitle.ifBlank { title })
        }
    }
    return merged.values.toList()
}

/** 解析 DeepSeek Chat Completions 流中 choice.server_tool_event 的联网搜索调用 */
internal fun parseServerToolEvent(choice: JSONObject): AiStreamEvent? {
    val event = choice.optJSONObject("server_tool_event") ?: return null
    val type = event.stringOrNull("type").orEmpty()
    val call = event.optJSONObject("call") ?: return null
    if (!isDeepSeekWebSearchCall(call)) return null
    return when (type) {
        "call_started" -> AiStreamEvent.WebSearchStarted(queries = parseSearchQueries(call))
        "call_completed" -> {
            val sources = parseWebSourcesFromCall(call)
            val failed = call.optJSONObject("error") != null ||
                call.stringOrNull("status")?.equals("failed", ignoreCase = true) == true
            AiStreamEvent.WebSearchCompleted(sources = sources, failed = failed && sources.isEmpty())
        }
        else -> null
    }
}

/** 解析最后一块 delta 里的 references（annotations）与完整 server_tool_calls 来源 */
internal fun parseDeltaWebSources(delta: JSONObject?): AiStreamEvent? {
    if (delta == null) return null
    val collected = mutableListOf<WebSearchSource>()
    val annotations = delta.optJSONArray("annotations")
    if (annotations != null) {
        for (i in 0 until annotations.length()) {
            val item = annotations.optJSONObject(i) ?: continue
            val citation = item.optJSONObject("url_citation") ?: item.takeIf {
                it.stringOrNull("type") == "url_citation" || it.stringOrNull("url") != null
            } ?: continue
            val url = citation.stringOrNull("url")?.trim().orEmpty()
            if (!isHttpUrl(url)) continue
            val title = citation.stringOrNull("title").orEmpty()
            collected += WebSearchSource(url = url, title = title)
        }
    }
    val serverToolCalls = delta.optJSONArray("server_tool_calls")
    if (serverToolCalls != null) {
        for (i in 0 until serverToolCalls.length()) {
            val step = serverToolCalls.optJSONObject(i) ?: continue
            val calls = step.optJSONArray("calls") ?: continue
            for (j in 0 until calls.length()) {
                val call = calls.optJSONObject(j) ?: continue
                if (isDeepSeekWebSearchCall(call)) {
                    collected += parseWebSourcesFromCall(call)
                }
            }
        }
    }
    val sources = mergeWebSearchSources(emptyList(), collected)
    if (sources.isEmpty()) return null
    return AiStreamEvent.WebSearchCompleted(sources = sources, failed = false)
}

private fun isDeepSeekWebSearchCall(call: JSONObject): Boolean {
    val type = call.stringOrNull("type").orEmpty()
    val kind = call.stringOrNull("kind").orEmpty()
    return type == "deepseek_web_search" || type == "web_search" ||
        kind == "search" || kind == "deep_search"
}

private fun parseSearchQueries(call: JSONObject): List<String> {
    val queries = call.optJSONObject("action")?.optJSONArray("queries") ?: return emptyList()
    val result = mutableListOf<String>()
    for (i in 0 until queries.length()) {
        val query = (queries.opt(i) as? String)?.trim().orEmpty()
        if (query.isNotEmpty()) result += query
    }
    return result
}

private fun parseWebSourcesFromCall(call: JSONObject): List<WebSearchSource> {
    val collected = mutableListOf<WebSearchSource>()
    val sources = call.optJSONArray("sources")
    if (sources != null) {
        for (i in 0 until sources.length()) {
            sources.optJSONObject(i)?.let { source -> collected += source.toWebSearchSource() }
        }
    }
    call.optJSONObject("page")?.let { page -> collected += page.toWebSearchSource() }
    return mergeWebSearchSources(emptyList(), collected)
}

private fun JSONObject.toWebSearchSource(): WebSearchSource {
    val url = stringOrNull("url")?.trim().orEmpty()
    val title = stringOrNull("title").orEmpty().ifBlank { stringOrNull("site_name").orEmpty() }
    return WebSearchSource(url = url, title = title)
}

private fun isHttpUrl(url: String): Boolean =
    url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

/** 从 OpenAI 兼容 baseUrl 推导模型列表地址；兼容用户填了完整 /chat/completions 的情况 */
internal fun modelsUrl(baseUrl: String): String {
    val trimmed = baseUrl.trim().trimEnd('/')
    val root = if (trimmed.endsWith("/chat/completions")) {
        trimmed.removeSuffix("/chat/completions").trimEnd('/')
    } else {
        trimmed
    }
    return "$root/models"
}

/** 解析 GET /models 响应；不是有效 JSON 时返回 null，支持标准 data[] 以及部分网关的 models[] */
internal fun parseModelIds(body: String): List<String>? {
    val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
    return parseModelIds(root)
}

internal fun parseModelIds(root: JSONObject): List<String> {
    val array = root.optJSONArray("data") ?: root.optJSONArray("models") ?: return emptyList()
    val ids = linkedSetOf<String>()
    for (i in 0 until array.length()) {
        val item = array.opt(i)
        val id = when (item) {
            is JSONObject -> item.stringOrNull("id")?.takeIf { it.isNotBlank() }
                ?: item.stringOrNull("name")?.takeIf { it.isNotBlank() }
            is String -> item.takeIf { it.isNotBlank() }
            else -> null
        }
        if (!id.isNullOrBlank()) ids.add(id.trim())
    }
    return ids.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

/** 按 index 累加流式 tool_calls 的 id / name / arguments 片段 */
private class ToolCallBuilder {
    var id: String = ""
    val name = StringBuilder()
    val arguments = StringBuilder()
}

/** 只返回真正的 JSON 字符串；字段缺失或为 JSON null 时返回 null，避免 Android org.json 的 "null" 字符串陷阱 */
private fun JSONObject.stringOrNull(key: String): String? = (opt(key) as? String)