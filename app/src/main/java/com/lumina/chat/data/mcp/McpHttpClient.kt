package com.lumina.chat.data.mcp

import com.lumina.chat.core.i18n.trAnywhere
import com.lumina.chat.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException
import kotlin.coroutines.resume

/** MCP 客户端异常；message 为可直接展示给用户的中文说明 */
class McpException(
    message: String,
    /** true 表示当前 MCP 会话失效（通常是服务器重启或会话过期），可重新 initialize 一次 */
    val sessionExpired: Boolean = false,
) : IOException(message)

/** 一次 MCP 连接的结果（含会话与工具列表） */
data class McpConnectionSnapshot(
    val session: McpSession,
    val protocolVersion: String,
    val serverName: String,
    val serverVersion: String,
    val tools: List<McpTool>,
    val latencyMs: Long,
)

/** 一个 MCP 服务器会话；保存 Mcp-Session-Id 与协商后的协议版本 */
class McpSession internal constructor(val config: McpServerConfig) {
    @Volatile
    internal var sessionId: String? = null

    @Volatile
    internal var protocolVersion: String = McpHttpClient.PROTOCOL_VERSION
}

/**
 * Streamable HTTP MCP 客户端（2025-03-26 协议）：
 * POST JSON-RPC 2.0 到用户配置的地址，响应兼容 application/json 与 text/event-stream；
 * 保存 Mcp-Session-Id 并在后续请求中携带。安卓端不支持 stdio 子进程，因此第一版只实现该传输。
 */
class McpHttpClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build(),
) {
    private val nextId = AtomicLong(0)

    /** initialize → notifications/initialized → tools/list，返回可用会话与工具清单 */
    suspend fun initialize(config: McpServerConfig): McpConnectionSnapshot {
        validateMcpEndpoint(config.url, config.authHeader)?.let { throw McpException(it) }
        val startedAt = System.nanoTime()
        val session = McpSession(config)
        val params = JSONObject().apply {
            put("protocolVersion", PROTOCOL_VERSION)
            put("capabilities", JSONObject())
            put("clientInfo", JSONObject().put("name", "Lumina").put("version", BuildConfig.VERSION_NAME))
        }
        val result = request(session, "initialize", params)
        val negotiated = result.stringOrNull("protocolVersion")?.takeIf { it.isNotBlank() } ?: PROTOCOL_VERSION
        session.protocolVersion = negotiated
        notifyInitialized(session)
        val serverInfo = result.optJSONObject("serverInfo")
        val tools = listTools(session)
        val latencyMs = (System.nanoTime() - startedAt) / 1_000_000
        return McpConnectionSnapshot(
            session = session,
            protocolVersion = negotiated,
            serverName = serverInfo?.stringOrNull("name").orEmpty(),
            serverVersion = serverInfo?.stringOrNull("version").orEmpty(),
            tools = tools,
            latencyMs = latencyMs,
        )
    }

    /** tools/list（按 nextCursor 自动翻页） */
    suspend fun listTools(session: McpSession): List<McpTool> {
        val tools = mutableListOf<McpTool>()
        var cursor: String? = null
        var pages = 0
        do {
            val params = JSONObject().apply {
                if (cursor != null) put("cursor", cursor)
            }
            val result = request(session, "tools/list", params)
            val array = result.optJSONArray("tools") ?: JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.stringOrNull("name")?.trim().orEmpty()
                if (name.isEmpty()) continue
                val description = obj.stringOrNull("description").orEmpty().trim()
                val schema = obj.optJSONObject("inputSchema")?.toString() ?: "{}"
                tools += McpTool(
                    serverId = session.config.id,
                    serverName = session.config.name,
                    name = name,
                    description = description,
                    inputSchemaJson = schema,
                )
            }
            cursor = result.stringOrNull("nextCursor")?.takeIf { it.isNotBlank() }
            pages += 1
        } while (cursor != null && pages < MAX_PAGES)
        return tools
    }

    /** tools/call；参数 JSON 由调用方传入，返回文本汇总或 isError */
    suspend fun callTool(session: McpSession, toolName: String, argumentsJson: String): McpToolCallResult {
        val arguments = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }.getOrNull()
            ?: throw McpException(trAnywhere("工具参数不是有效的 JSON 对象"))
        val result = request(
            session = session,
            method = "tools/call",
            params = JSONObject().put("name", toolName).put("arguments", arguments),
        )
        val isError = result.optBoolean("isError", false)
        val lines = mutableListOf<String>()
        val content = result.optJSONArray("content")
        if (content != null) {
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                when (item.stringOrNull("type")) {
                    "text" -> item.stringOrNull("text")?.let { lines += it }
                    "image" -> lines += trAnywhere("[图片内容：%1\$s]", item.stringOrNull("mimeType") ?: "image")
                    "resource" -> {
                        val resource = item.optJSONObject("resource")
                        val text = resource?.stringOrNull("text")
                        if (text != null) {
                            lines += text
                        } else {
                            val uri = resource?.stringOrNull("uri").orEmpty()
                            lines += trAnywhere("[资源：%1\$s]", uri.ifBlank { trAnywhere("未知") })
                        }
                    }
                    else -> lines += item.toString()
                }
            }
        }
        if (lines.isEmpty()) {
            val structured = result.opt("structuredContent")
            if (structured != null && !result.isNull("structuredContent")) {
                lines += structured.toString()
            }
        }
        if (lines.isEmpty()) {
            result.stringOrNull("message")?.takeIf { it.isNotBlank() }?.let { lines += it }
        }
        val text = lines.joinToString("\n").trim().ifBlank {
            if (isError) trAnywhere("工具返回错误") else trAnywhere("（工具返回为空）")
        }
        return McpToolCallResult(text = text, isError = isError)
    }

    private suspend fun request(session: McpSession, method: String, params: JSONObject?): JSONObject {
        val id = nextId.incrementAndGet()
        val payload = buildJsonRpcPayload(id, method, params)
        val request = buildRequest(session, payload)
        val outcome = performPost(request, id, notification = false)
        if (outcome.code !in 200..299) throw mapHttpError(outcome.code, outcome.bodyPreview, session)
        outcome.sessionId?.takeIf { it.isNotBlank() }?.let { session.sessionId = it }
        val root = outcome.root
            ?: throw McpException(trAnywhere("服务器返回了无法解析的数据，请确认地址是 MCP 接口（常见为 /mcp）"))
        if (root.has("error") && !root.isNull("error")) {
            val error = root.optJSONObject("error")
            val message = error?.stringOrNull("message")?.takeIf { it.isNotBlank() } ?: trAnywhere("未知错误")
            val code = error?.opt("code")?.toString()
            throw McpException(if (code != null) trAnywhere("MCP 错误（%1\$s）：%2\$s", code, message) else trAnywhere("MCP 错误：%1\$s", message))
        }
        return root.optJSONObject("result") ?: JSONObject()
    }

    private suspend fun notifyInitialized(session: McpSession) {
        val payload = buildJsonRpcPayload(id = null, method = "notifications/initialized", params = null)
        val request = buildRequest(session, payload)
        val outcome = performPost(request, requestId = null, notification = true)
        if (outcome.code !in 200..299) throw mapHttpError(outcome.code, outcome.bodyPreview, session)
    }

    private fun buildJsonRpcPayload(id: Long?, method: String, params: JSONObject?): JSONObject =
        JSONObject().apply {
            put("jsonrpc", "2.0")
            if (id != null) put("id", id)
            put("method", method)
            if (params != null) put("params", params)
        }

    private fun buildRequest(session: McpSession, payload: JSONObject): Request {
        val url = session.config.url.trim().toHttpUrlOrNull()
            ?: throw McpException(trAnywhere("服务器地址格式不正确，请检查 IP、端口与路径"))
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/event-stream")
            .header("User-Agent", "Lumina-MCP/0.1 (Android)")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        session.sessionId?.takeIf { it.isNotBlank() }?.let { builder.header("Mcp-Session-Id", it) }
        if (payload.stringOrNull("method") != "initialize") {
            builder.header("MCP-Protocol-Version", session.protocolVersion)
        }
        parseMcpAuthHeader(session.config.authHeader)?.let { (name, value) ->
            builder.header(name, value)
        }
        return builder.build()
    }

    private suspend fun performPost(
        request: Request,
        requestId: Long?,
        notification: Boolean,
    ): PostOutcome = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { runCatching { call.cancel() } }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isActive) return
                continuation.resumeWith(Result.failure(mapTransportError(e)))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { resp ->
                        val code = resp.code
                        val sessionId = resp.header("Mcp-Session-Id")
                        val contentType = resp.header("Content-Type").orEmpty()
                        if (code !in 200..299) {
                            val body = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                            if (continuation.isActive) {
                                continuation.resume(PostOutcome(code, sessionId, null, body, contentType))
                            }
                            return
                        }
                        if (notification) {
                            runCatching { resp.body?.close() }
                            if (continuation.isActive) {
                                continuation.resume(PostOutcome(code, sessionId, null, "", contentType))
                            }
                            return
                        }
                        if (contentType.contains("text/event-stream", ignoreCase = true)) {
                            val source = resp.body?.source()
                            if (source == null) {
                                if (continuation.isActive) {
                                    continuation.resumeWith(Result.failure(McpException(trAnywhere("服务器返回了空响应"))))
                                }
                                return
                            }
                            val data = StringBuilder()
                            var firstMessage: JSONObject? = null
                            while (continuation.isActive) {
                                val rawLine = source.readUtf8Line() ?: break
                                val line = rawLine.trimEnd('\r')
                                if (line.isEmpty()) {
                                    if (data.isNotEmpty()) {
                                        val payload = data.toString().trim()
                                        data.clear()
                                        val parsed = parseSseJson(payload) ?: continue
                                        if (firstMessage == null) firstMessage = parsed
                                        if (matchesRequestId(parsed, requestId)) {
                                            if (continuation.isActive) {
                                                continuation.resume(PostOutcome(code, sessionId, parsed, "", contentType))
                                            }
                                            call.cancel()
                                            return
                                        }
                                    }
                                } else if (line.startsWith("data:")) {
                                    if (data.isNotEmpty()) data.append('\n')
                                    data.append(line.removePrefix("data:").trimStart())
                                }
                            }
                            if (continuation.isActive && data.isNotEmpty()) {
                                val parsed = parseSseJson(data.toString().trim())
                                if (parsed != null) {
                                    if (firstMessage == null) firstMessage = parsed
                                    if (matchesRequestId(parsed, requestId)) {
                                        continuation.resume(PostOutcome(code, sessionId, parsed, "", contentType))
                                        call.cancel()
                                        return
                                    }
                                }
                            }
                            if (continuation.isActive) {
                                continuation.resume(PostOutcome(code, sessionId, firstMessage, "", contentType))
                            }
                            return
                        }
                        val body = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                        val json = runCatching { JSONObject(body) }.getOrNull()
                        if (continuation.isActive) {
                            continuation.resume(PostOutcome(code, sessionId, json, body, contentType))
                        }
                    }
                } catch (e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(mapTransportError(e)))
                    }
                } catch (t: Throwable) {
                    if (continuation.isActive) {
                        continuation.resumeWith(
                            Result.failure(
                                if (t is McpException) t else McpException(trAnywhere("解析 MCP 响应失败：%1\$s", t.message ?: t.javaClass.simpleName)),
                            ),
                        )
                    }
                }
            }
        })
    }

    private fun parseSseJson(payload: String): JSONObject? {
        if (payload.isEmpty() || payload == "[DONE]") return null
        return runCatching { JSONObject(payload) }.getOrNull()
    }

    private fun matchesRequestId(message: JSONObject, requestId: Long?): Boolean {
        if (requestId == null) return false
        if (!message.has("id") || message.isNull("id")) return false
        return message.opt("id")?.toString() == requestId.toString()
    }

    private fun mapTransportError(error: IOException): McpException {
        if (error is McpException) return error
        return when (error) {
            is SocketTimeoutException -> McpException(trAnywhere("连接 MCP 服务器超时，请检查地址、端口与网络后重试"))
            is UnknownHostException -> McpException(trAnywhere("无法解析服务器地址，请检查 IP 或域名"))
            is ConnectException -> McpException(trAnywhere("无法连接 MCP 服务器，请检查 IP/端口是否可达、是否在同一局域网"))
            is SSLException -> McpException(trAnywhere("HTTPS 安全连接失败：证书或 TLS 配置不受信任"))
            else -> McpException(trAnywhere("连接 MCP 服务器失败：%1\$s", error.message?.take(120) ?: error.javaClass.simpleName))
        }
    }

    private fun mapHttpError(code: Int, body: String, session: McpSession): McpException {
        val detail = runCatching { JSONObject(body) }.getOrNull()
            ?.let { root ->
                root.optJSONObject("error")?.stringOrNull("message")
                    ?: root.stringOrNull("message")
            }
            ?.takeIf { it.isNotBlank() }
            ?.take(120)
        val suffix = detail?.let { "：$it" }.orEmpty()
        return when (code) {
            401, 403 -> McpException(trAnywhere("鉴权失败（HTTP %1\$d），请检查鉴权请求头是否正确", code))
            404 -> if (session.sessionId != null) {
                McpException(trAnywhere("MCP 会话已失效（HTTP 404），请重新连接"), sessionExpired = true)
            } else {
                McpException(trAnywhere("接口地址不存在（HTTP 404），请检查 URL 路径（常见为 /mcp）"))
            }
            405 -> McpException(trAnywhere("服务器不接受该请求方式（HTTP 405），请确认地址支持 Streamable HTTP"))
            400 -> McpException(trAnywhere("MCP 请求被拒绝（HTTP 400）%1\$s", suffix))
            in 500..599 -> McpException(trAnywhere("MCP 服务器内部错误（HTTP %1\$d）%2\$s", code, suffix))
            else -> McpException(trAnywhere("MCP 请求失败（HTTP %1\$d）%2\$s", code, suffix))
        }
    }

    private data class PostOutcome(
        val code: Int,
        val sessionId: String?,
        val root: JSONObject?,
        val bodyPreview: String,
        val contentType: String,
    )

    companion object {
        const val PROTOCOL_VERSION = "2025-03-26"
        private const val MAX_PAGES = 20
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

/** 从 SSE 文本中提取所有 data: 负载（不含 [DONE]）；独立纯函数便于单元测试 */
internal fun extractSseDataPayloads(body: String): List<String> {
    val payloads = mutableListOf<String>()
    val data = StringBuilder()
    fun flush() {
        if (data.isEmpty()) return
        val payload = data.toString().trim()
        data.clear()
        if (payload.isNotEmpty() && payload != "[DONE]") payloads += payload
    }
    body.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { line ->
        when {
            line.isEmpty() -> flush()
            line.startsWith("data:") -> {
                if (data.isNotEmpty()) data.append('\n')
                data.append(line.removePrefix("data:").trimStart())
            }
            line.startsWith(":") -> Unit // SSE 注释 / keep-alive
        }
    }
    flush()
    return payloads
}

/** 只接受真正的 JSON 字符串；Android org.json 对 JSON null 调用 optString 会得到 "null" */
internal fun JSONObject.stringOrNull(key: String): String? = opt(key) as? String