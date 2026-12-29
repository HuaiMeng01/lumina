package com.lumina.chat.data.mcp

import com.lumina.chat.data.AiToolDefinition
import org.json.JSONObject

/** 一个 MCP 工具在 OpenAI tools 数组里的暴露名、定义与原工具映射 */
data class McpToolBinding(
    val exposedName: String,
    val definition: AiToolDefinition,
    val tool: McpTool,
)

object McpToolCodec {
    fun buildBindings(tools: List<McpTool>): List<McpToolBinding> {
        val used = mutableSetOf<String>()
        return tools.map { tool ->
            var exposed = exposedToolName(tool.serverId, tool.name)
            var suffix = 1
            while (!used.add(exposed)) {
                val tail = "_$suffix"
                exposed = exposed.take((64 - tail.length).coerceAtLeast(1)) + tail
                suffix += 1
            }
            val description = buildString {
                append("[${tool.serverName.ifBlank { "MCP" }}] ")
                append(tool.description.ifBlank { tool.name })
            }.trim().take(MAX_DESCRIPTION_LENGTH)
            val schema = normalizeSchema(tool.inputSchemaJson)
            McpToolBinding(
                exposedName = exposed,
                definition = AiToolDefinition(
                    name = exposed,
                    description = description,
                    parametersJson = schema.toString(),
                ),
                tool = tool,
            )
        }
    }

    private fun normalizeSchema(raw: String): JSONObject {
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
            ?: return JSONObject().put("type", "object").put("properties", JSONObject())
        // OpenAI 兼容接口只接受 JSON Schema 子集：去掉元数据字段，避免部分网关因 $schema 直接拒绝请求
        parsed.remove("\$schema")
        parsed.remove("\$id")
        parsed.remove("title")
        if (!parsed.has("type")) parsed.put("type", "object")
        if (!parsed.has("properties")) parsed.put("properties", JSONObject())
        return parsed
    }

    private const val MAX_DESCRIPTION_LENGTH = 1024
}