package com.lumina.chat.data.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class McpModelsTest {

    @Test
    fun validateMcpUrl_acceptsLanAndLocalhostHttp() {
        assertNull(validateMcpUrl("http://127.0.0.1:26611/mcp"))
        assertNull(validateMcpUrl("http://192.168.1.5:3000/mcp"))
        assertNull(validateMcpUrl("https://example.com/mcp"))
    }

    @Test
    fun validateMcpUrl_rejectsMissingSchemeOrMalformed() {
        assertNotNull(validateMcpUrl(""))
        assertNotNull(validateMcpUrl("127.0.0.1:26611/mcp"))
        assertNotNull(validateMcpUrl("ftp://example.com/mcp"))
        assertNotNull(validateMcpUrl("http://"))
    }

    @Test
    fun validateMcpAuthHeader_acceptsBlankAndSingleHeaderLine() {
        assertNull(validateMcpAuthHeader(""))
        assertNull(validateMcpAuthHeader("Authorization: Bearer xxx"))
        assertNull(validateMcpAuthHeader("X-Api-Key:abc123"))
        assertEquals("Authorization" to "Bearer xxx", parseMcpAuthHeader(" Authorization : Bearer xxx "))
    }

    @Test
    fun validateMcpAuthHeader_rejectsMalformed() {
        assertNotNull(validateMcpAuthHeader("Bearer xxx"))
        assertNotNull(validateMcpAuthHeader("Authorization:"))
        assertNotNull(validateMcpAuthHeader("Bad Header: value"))
        assertNotNull(validateMcpAuthHeader("Authorization: a\nb"))
    }

    @Test
    fun exposedToolName_isSanitizedBoundedAndStable() {
        val a = exposedToolName("mcp-1234567890-0", "天气查询 / weather?v2")
        val b = exposedToolName("mcp-1234567890-0", "天气查询 / weather?v2")
        assertEquals(a, b)
        assertTrue(a.length <= 64)
        assertTrue(a.startsWith("mcp_"))
        assertTrue(a.matches(Regex("^[a-zA-Z0-9_-]+$")))
    }

    @Test
    fun exposedToolName_distinguishesServersAndTools() {
        assertNotEquals(exposedToolName("server-a", "search"), exposedToolName("server-b", "search"))
        assertNotEquals(exposedToolName("server-a", "search"), exposedToolName("server-a", "fetch"))
        assertTrue(exposedToolName("s", "x".repeat(200)).length <= 64)
    }

    @Test
    fun validateMcpServerInput_checksNameUrlAndAuth() {
        assertNull(validateMcpServerInput("本地 MCP", "http://10.0.0.2:8080/mcp", ""))
        assertNotNull(validateMcpServerInput("", "http://10.0.0.2:8080/mcp", ""))
        assertNotNull(validateMcpServerInput("x".repeat(41), "http://10.0.0.2:8080/mcp", ""))
        assertNotNull(validateMcpServerInput("本地 MCP", "10.0.0.2:8080/mcp", ""))
        assertNotNull(validateMcpServerInput("本地 MCP", "http://10.0.0.2:8080/mcp", "Bearer abc"))
    }

    @Test
    fun extractSseDataPayloads_handlesMultipleEventsAndComments() {
        val body = """
            : keep-alive
            event: message
            data: {"jsonrpc":"2.0","id":1,"result":{"ok":true}}

            data: {"jsonrpc":"2.0","method":"notifications/progress"}

            data: {"jsonrpc":"2.0","id":2,"result":{}}

            data: [DONE]
        """.trimIndent().replace("\n", "\r\n")
        val payloads = extractSseDataPayloads(body)
        assertEquals(3, payloads.size)
        assertTrue(payloads[0].contains("\"id\":1"))
        assertTrue(payloads[1].contains("notifications/progress"))
        assertTrue(payloads[2].contains("\"id\":2"))
    }

    @Test
    fun extractSseDataPayloads_handlesTrailingEventWithoutBlankLine() {
        val payloads = extractSseDataPayloads("data: {\"a\":1}")
        assertEquals(listOf("{\"a\":1}"), payloads)
    }
}