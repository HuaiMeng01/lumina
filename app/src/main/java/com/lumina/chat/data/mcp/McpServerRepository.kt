package com.lumina.chat.data.mcp

import android.content.Context
import com.lumina.chat.data.SecretCipher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * MCP 服务器配置仓库：本地 JSON 文件持久化，鉴权请求头整行用 [SecretCipher] 加密后落盘。
 * 写入直接在当前线程完成（先写临时文件再替换），与角色提示词仓库保持一致。
 */
class McpServerRepository(
    context: Context,
    private val cipher: SecretCipher = SecretCipher(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private var idCounter = 0L

    private val _servers = MutableStateFlow(readFromDisk())
    val servers: StateFlow<List<McpServerConfig>> = _servers.asStateFlow()

    @Synchronized
    fun create(
        name: String,
        url: String,
        authHeader: String,
        enabled: Boolean,
    ): McpServerConfig {
        val now = clock()
        val item = McpServerConfig(
            id = "mcp-$now-${idCounter++}",
            name = name.trim().take(MAX_MCP_SERVER_NAME_LENGTH),
            url = url.trim(),
            authHeader = authHeader.trim(),
            enabled = enabled,
            createdAt = now,
            updatedAt = now,
        )
        _servers.value = (listOf(item) + _servers.value).sortedByDescending { it.createdAt }
        persist()
        return item
    }

    @Synchronized
    fun update(
        id: String,
        name: String,
        url: String,
        authHeader: String,
        enabled: Boolean,
    ) {
        val now = clock()
        _servers.value = _servers.value.map { item ->
            if (item.id != id) {
                item
            } else {
                item.copy(
                    name = name.trim().take(MAX_MCP_SERVER_NAME_LENGTH),
                    url = url.trim(),
                    authHeader = authHeader.trim(),
                    enabled = enabled,
                    updatedAt = now,
                )
            }
        }
        persist()
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean) {
        val now = clock()
        _servers.value = _servers.value.map { item ->
            if (item.id == id) item.copy(enabled = enabled, updatedAt = now) else item
        }
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        _servers.value = _servers.value.filterNot { it.id == id }
        persist()
    }

    fun find(id: String?): McpServerConfig? =
        id?.let { target -> _servers.value.firstOrNull { it.id == target } }

    private fun persist() {
        runCatching {
            val root = JSONObject()
            root.put("version", 1)
            val array = JSONArray()
            _servers.value.forEach { server ->
                array.put(
                    JSONObject().apply {
                        put("id", server.id)
                        put("name", server.name)
                        put("url", server.url)
                        put("authHeaderEnc", cipher.encrypt(server.authHeader))
                        put("enabled", server.enabled)
                        put("createdAt", server.createdAt)
                        put("updatedAt", server.updatedAt)
                    },
                )
            }
            root.put("servers", array)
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

    private fun readFromDisk(): List<McpServerConfig> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val array = root.optJSONArray("servers") ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    val encryptedAuth = obj.optString("authHeaderEnc")
                    add(
                        McpServerConfig(
                            id = id,
                            name = obj.optString("name").take(MAX_MCP_SERVER_NAME_LENGTH),
                            url = obj.optString("url"),
                            authHeader = if (encryptedAuth.isBlank()) "" else cipher.decrypt(encryptedAuth),
                            enabled = obj.optBoolean("enabled", true),
                            createdAt = obj.optLong("createdAt", 0L),
                            updatedAt = obj.optLong("updatedAt", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val FILE_NAME = "lumina_mcp_servers.json"
    }
}