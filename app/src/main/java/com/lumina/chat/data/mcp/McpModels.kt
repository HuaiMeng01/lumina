package com.lumina.chat.data.mcp

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

/** 一个远程 MCP 服务器配置；[authHeader] 在内存中为明文，落盘前会整行加密 */
data class McpServerConfig(
    val id: String,
    val name: String,
    val url: String,
    val authHeader: String = "",
    val enabled: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/** 从 MCP 服务器获取的一个工具 */
data class McpTool(
    val serverId: String,
    val serverName: String,
    val name: String,
    val description: String,
    val inputSchemaJson: String,
)

/** MCP tools/call 的结果 */
data class McpToolCallResult(
    val text: String,
    val isError: Boolean = false,
)

/** 服务器连接状态（用于设置页展示与工具缓存） */
sealed interface McpConnectionState {
    data object Disconnected : McpConnectionState
    data object Connecting : McpConnectionState

    data class Connected(
        val protocolVersion: String,
        val serverName: String,
        val serverVersion: String,
        val tools: List<McpTool>,
        val latencyMs: Long,
        val checkedAt: Long,
    ) : McpConnectionState

    data class Failed(
        val message: String,
        val checkedAt: Long,
    ) : McpConnectionState
}

const val MAX_MCP_SERVER_NAME_LENGTH = 40
const val MAX_MCP_AUTH_HEADER_LENGTH = 2048

/**
 * 解析单行鉴权请求头：冒号前是请求头名，冒号后是值。
 * 留空返回 null（表示不需要鉴权）；格式不合法返回 null，由 [validateMcpAuthHeader] 给出原因。
 */
fun parseMcpAuthHeader(raw: String): Pair<String, String>? {
    val line = raw.trim()
    if (line.isEmpty()) return null
    val colon = line.indexOf(':')
    if (colon <= 0) return null
    val name = line.substring(0, colon).trim()
    val value = line.substring(colon + 1).trim()
    if (name.isEmpty() || value.isEmpty()) return null
    if (!HEADER_NAME_REGEX.matches(name)) return null
    if (value.any { it == '\r' || it == '\n' }) return null
    return name to value
}

private val HEADER_NAME_REGEX = Regex("^[A-Za-z0-9!#$%&'*+.^_`|~-]+$")

/** 校验鉴权行格式；空串合法（不需要鉴权），不合法时返回可展示的中文说明 */
fun validateMcpAuthHeader(raw: String): String? {
    val line = raw.trim()
    if (line.isEmpty()) return null
    if (line.length > MAX_MCP_AUTH_HEADER_LENGTH) return "鉴权请求头过长"
    if (line.contains('\n') || line.contains('\r')) return "鉴权只能填写一行"
    if (parseMcpAuthHeader(line) == null) {
        return "鉴权格式应为「请求头名: 值」，例如 Authorization: Bearer xxx；留空表示不需要鉴权"
    }
    return null
}

/** 校验服务器地址：仅接受 http:// 或 https://，允许局域网 IP 与带路径地址（常见 /mcp） */
fun validateMcpUrl(url: String): String? {
    val line = url.trim()
    if (line.isEmpty()) return "请填写服务器地址"
    if (!line.startsWith("http://", ignoreCase = true) && !line.startsWith("https://", ignoreCase = true)) {
        return "服务器地址需以 http:// 或 https:// 开头，例如 http://192.168.1.5:3000/mcp"
    }
    val parsed = line.toHttpUrlOrNull() ?: return "服务器地址格式不正确，请检查 IP、端口与路径"
    if (parsed.host.isBlank()) return "服务器地址缺少主机名或 IP"
    return null
}

/** 校验服务器完整输入；返回 null 表示可保存 */
fun validateMcpServerInput(name: String, url: String, authHeader: String): String? {
    val trimmedName = name.trim()
    if (trimmedName.isEmpty()) return "请填写服务器名称"
    if (trimmedName.length > MAX_MCP_SERVER_NAME_LENGTH) return "名称最多 $MAX_MCP_SERVER_NAME_LENGTH 个字"
    validateMcpUrl(url)?.let { return it }
    validateMcpAuthHeader(authHeader)?.let { return it }
    return null
}

/** 校验地址与鉴权（「连接诊断」不需要名称） */
fun validateMcpEndpoint(url: String, authHeader: String): String? =
    validateMcpUrl(url) ?: validateMcpAuthHeader(authHeader)

/**
 * 生成暴露给 OpenAI 兼容接口的函数名：只保留 [a-zA-Z0-9_-]、最长 64 字符，
 * 追加原名称的短哈希避免多服务器 / 截断后重名。
 */
fun exposedToolName(serverId: String, toolName: String): String {
    val raw = "mcp_${serverId}_$toolName"
    val sanitized = buildString {
        raw.forEachIndexed { index, ch ->
            val allowed = ch.isLetterOrDigit() && ch.code < 128 || ch == '_' || ch == '-'
            append(if (allowed) ch else '_')
        }
    }.trim('_').ifEmpty { "mcp_tool" }
    val hash = Integer.toHexString(raw.hashCode()).lowercase(Locale.ROOT).take(6)
    val maxBase = 64 - 1 - hash.length
    val base = sanitized.take(maxBase).trimEnd('_').ifEmpty { "mcp_tool" }
    return "${base}_$hash"
}