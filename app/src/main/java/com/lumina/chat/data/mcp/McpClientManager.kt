package com.lumina.chat.data.mcp

import com.lumina.chat.core.i18n.trAnywhere
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * MCP 客户端管理：维护每个服务器的连接状态、会话与工具缓存；
 * 连接由设置页「保存并连接 / 连接诊断」或发送消息前的 [availableTools] 懒触发，失败不阻塞对话。
 */
class McpClientManager(
    private val repository: McpServerRepository,
    private val httpClient: McpHttpClient = McpHttpClient(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessions = ConcurrentHashMap<String, McpSession>()
    private val connectLocks = ConcurrentHashMap<String, Mutex>()

    private val _states = MutableStateFlow<Map<String, McpConnectionState>>(emptyMap())
    val states: StateFlow<Map<String, McpConnectionState>> = _states.asStateFlow()

    init {
        scope.launch {
            var previous = emptyMap<String, McpServerConfig>()
            repository.servers.collect { servers ->
                val current = servers.associateBy { it.id }
                // 删除的服务器清理状态；改地址 / 鉴权 / 名称 / 停用时让旧会话与工具缓存失效
                val removed = previous.keys - current.keys
                removed.forEach { id ->
                    sessions.remove(id)
                    connectLocks.remove(id)
                    _states.update { it - id }
                }
                current.forEach { (id, server) ->
                    val old = previous[id] ?: return@forEach
                    if (old == server) return@forEach
                    val session = sessions[id]
                    val sameEndpoint = session != null &&
                        session.config.url == server.url &&
                        session.config.authHeader == server.authHeader &&
                        session.config.name == server.name
                    if (!server.enabled || !sameEndpoint) {
                        sessions.remove(id)
                        _states.update { states ->
                            if (!server.enabled) {
                                states + (id to McpConnectionState.Disconnected)
                            } else {
                                val existing = states[id]
                                if (existing is McpConnectionState.Connecting) states else states - id
                            }
                        }
                    }
                }
                previous = current
            }
        }
    }

    fun stateFor(serverId: String): McpConnectionState =
        _states.value[serverId] ?: McpConnectionState.Disconnected

    /** 在管理器的独立作用域里连接（页面关闭后继续完成握手） */
    fun connectAsync(serverId: String) {
        scope.launch { connect(serverId) }
    }

    /** 连接指定服务器：initialize → tools/list；结果写入 [states] */
    suspend fun connect(serverId: String): McpConnectionState {
        val lock = connectLocks.getOrPut(serverId) { Mutex() }
        return lock.withLock {
            val config = repository.find(serverId)
                ?: return@withLock McpConnectionState.Failed(trAnywhere("服务器不存在"), clock())
            if (!config.enabled) {
                setState(serverId, McpConnectionState.Disconnected)
                return@withLock McpConnectionState.Disconnected
            }
            setState(serverId, McpConnectionState.Connecting)
            try {
                val snapshot = httpClient.initialize(config)
                sessions[serverId] = snapshot.session
                val connected = McpConnectionState.Connected(
                    protocolVersion = snapshot.protocolVersion,
                    serverName = snapshot.serverName,
                    serverVersion = snapshot.serverVersion,
                    tools = snapshot.tools,
                    latencyMs = snapshot.latencyMs,
                    checkedAt = clock(),
                )
                setState(serverId, connected)
                connected
            } catch (ce: CancellationException) {
                setState(serverId, McpConnectionState.Disconnected)
                throw ce
            } catch (t: Throwable) {
                sessions.remove(serverId)
                val failed = McpConnectionState.Failed(friendlyMessage(t), clock())
                setState(serverId, failed)
                failed
            }
        }
    }

    /** 用当前输入做连接诊断，不保存配置、不影响现有会话 */
    suspend fun testConnection(config: McpServerConfig): McpConnectionState {
        validateMcpEndpoint(config.url, config.authHeader)?.let {
            return McpConnectionState.Failed(it, clock())
        }
        return try {
            val snapshot = httpClient.initialize(config)
            McpConnectionState.Connected(
                protocolVersion = snapshot.protocolVersion,
                serverName = snapshot.serverName,
                serverVersion = snapshot.serverVersion,
                tools = snapshot.tools,
                latencyMs = snapshot.latencyMs,
                checkedAt = clock(),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            McpConnectionState.Failed(friendlyMessage(t), clock())
        }
    }

    fun disconnect(serverId: String) {
        sessions.remove(serverId)
        setState(serverId, McpConnectionState.Disconnected)
    }

    fun remove(serverId: String) {
        sessions.remove(serverId)
        _states.update { it - serverId }
    }

    /**
     * 取所有已启用服务器的工具（缓存 5 分钟）；未连接或缓存过期时自动连接，
     * 单个服务器失败只记录状态，不影响其他服务器与正常对话。
     */
    suspend fun availableTools(): List<McpTool> {
        val servers = repository.servers.value.filter { it.enabled }
        if (servers.isEmpty()) return emptyList()
        return coroutineScope {
            servers.map { server -> async { toolsFor(server.id) } }.awaitAll().flatten()
        }
    }

    private suspend fun toolsFor(serverId: String): List<McpTool> {
        val existing = stateFor(serverId)
        if (existing is McpConnectionState.Connected &&
            clock() - existing.checkedAt < TOOLS_TTL_MS
        ) {
            return existing.tools
        }
        return when (val result = connect(serverId)) {
            is McpConnectionState.Connected -> result.tools
            else -> emptyList()
        }
    }

    /** 调用 MCP 工具；会话过期时自动重新 initialize 一次，失败统一转为可回传给模型的错误文本 */
    suspend fun callTool(tool: McpTool, argumentsJson: String): McpToolCallResult {
        val config = repository.find(tool.serverId)
            ?: return McpToolCallResult(trAnywhere("工具所在服务器已被删除"), isError = true)
        if (!config.enabled) {
            return McpToolCallResult(trAnywhere("工具所在服务器未启用"), isError = true)
        }
        var session = sessions[tool.serverId]
        if (session == null) {
            val state = connect(tool.serverId)
            if (state !is McpConnectionState.Connected) {
                val reason = (state as? McpConnectionState.Failed)?.message ?: trAnywhere("未知错误")
                return McpToolCallResult(trAnywhere("无法连接 MCP 服务器：%1\$s", reason), isError = true)
            }
            session = sessions[tool.serverId]
        }
        val activeSession = session
            ?: return McpToolCallResult(trAnywhere("MCP 会话不可用，请重新连接"), isError = true)
        return try {
            httpClient.callTool(activeSession, tool.name, argumentsJson)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: McpException) {
            if (!e.sessionExpired) {
                return McpToolCallResult("工具调用失败：${e.message ?: trAnywhere("未知错误")}", isError = true)
            }
            sessions.remove(tool.serverId)
            val reconnected = connect(tool.serverId)
            val newSession = sessions[tool.serverId]
            if (reconnected !is McpConnectionState.Connected || newSession == null) {
                val reason = (reconnected as? McpConnectionState.Failed)?.message ?: trAnywhere("未知错误")
                return McpToolCallResult(trAnywhere("MCP 会话已失效，重新连接失败：%1\$s", reason), isError = true)
            }
            try {
                httpClient.callTool(newSession, tool.name, argumentsJson)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                McpToolCallResult(trAnywhere("工具调用失败：%1\$s", friendlyMessage(t)), isError = true)
            }
        } catch (t: Throwable) {
            McpToolCallResult(trAnywhere("工具调用失败：%1\$s", friendlyMessage(t)), isError = true)
        }
    }

    private fun setState(serverId: String, state: McpConnectionState) {
        _states.update { it + (serverId to state) }
    }

    private fun friendlyMessage(t: Throwable): String =
        t.message?.takeIf { it.isNotBlank() } ?: trAnywhere("连接失败：%1\$s", t.javaClass.simpleName)

    private companion object {
        const val TOOLS_TTL_MS = 5 * 60 * 1000L
    }
}