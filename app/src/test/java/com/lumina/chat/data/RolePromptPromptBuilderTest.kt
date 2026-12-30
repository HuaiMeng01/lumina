package com.lumina.chat.data

import com.lumina.chat.data.mcp.McpTool
import com.lumina.chat.data.mcp.McpToolBinding
import com.lumina.chat.data.model.ChatSession
import com.lumina.chat.data.model.SessionMemory
import com.lumina.chat.data.model.UserProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class RolePromptPromptBuilderTest {

    private val profile = UserProfile(
        nickname = "阿澈",
        email = "secret@example.com",
        gender = "男",
        country = "中国",
    )

    private fun session(
        roleText: String? = "你是外冷内热的同桌，说话简短。",
        useProfile: Boolean = true,
        custom: String? = null,
    ) = ChatSession(
        id = "s1",
        title = "新对话",
        preview = "还没有消息",
        updatedAt = 0L,
        rolePromptId = roleText?.let { "rp1" },
        rolePromptName = roleText?.let { "同桌" },
        rolePromptText = roleText,
        useProfileCognition = useProfile,
        customCognition = custom,
    )

    @Test
    fun normalSessionUsesDefaultAssistantPrompt() {
        val prompt = buildSystemPrompt(session(roleText = null), profile)
        assertTrue(prompt.contains("Lumina"))
        assertFalse(prompt.contains("角色设定"))
    }

    @Test
    fun profileCognitionUsesProfileFieldsButNotEmail() {
        val prompt = buildSystemPrompt(session(), profile)
        assertTrue(prompt.contains("角色名称：同桌"))
        assertTrue(prompt.contains("你是外冷内热的同桌"))
        assertTrue(prompt.contains("用户昵称：阿澈"))
        assertTrue(prompt.contains("性别：男"))
        assertTrue(prompt.contains("国家/地区：中国"))
        assertFalse(prompt.contains("secret@example.com"))
    }

    @Test
    fun profileCognitionReflectsUpdatedProfileLive() {
        val updated = profile.copy(nickname = "小林", gender = "女", country = "日本")
        val prompt = buildSystemPrompt(session(), updated)
        assertTrue(prompt.contains("用户昵称：小林"))
        assertTrue(prompt.contains("性别：女"))
        assertTrue(prompt.contains("国家/地区：日本"))
        assertFalse(prompt.contains("阿澈"))
    }

    @Test
    fun customCognitionOverridesProfile() {
        val prompt = buildSystemPrompt(
            session(useProfile = false, custom = "我叫阿澈，是你的邻居。"),
            profile,
        )
        assertTrue(prompt.contains("我叫阿澈，是你的邻居。"))
        assertFalse(prompt.contains("用户昵称：阿澈"))
        assertFalse(prompt.contains("国家/地区"))
    }

    @Test
    fun blankNicknameIsOmittedFromProfileCognition() {
        val prompt = buildSystemPrompt(session(), profile.copy(nickname = ""))
        assertFalse(prompt.contains("用户昵称："))
        assertTrue(prompt.contains("性别：男"))
        assertTrue(prompt.contains("国家/地区：中国"))
    }

    @Test
    fun freshInstallProfileHasNoPrefilledPersonalInfo() {
        val fresh = UserProfile()
        assertTrue(fresh.nickname.isEmpty())
        assertTrue(fresh.email.isEmpty())
    }

    @Test
    fun blankPromptFallsBackToDefault() {
        val prompt = buildSystemPrompt(session(roleText = "   "), profile)
        assertTrue(prompt.contains("Lumina"))
    }

    @Test
    fun timeAwarenessIsOffByDefaultForBuilder() {
        val prompt = buildSystemPrompt(session(roleText = null), profile)
        assertFalse(prompt.contains("【当前时间】"))
    }

    @Test
    fun timeAwarenessInjectsCurrentSystemTimeIntoDefaultPrompt() {
        val shanghai = TimeZone.getTimeZone("Asia/Shanghai")
        val nowMillis = java.time.ZonedDateTime.parse("2026-12-27T19:30:00+08:00")
            .toInstant().toEpochMilli()
        val prompt = buildSystemPrompt(
            session = session(roleText = null),
            profile = profile,
            nowMillis = nowMillis,
            includeCurrentTime = true,
            timeZone = shanghai,
        )
        assertTrue(prompt.contains("【当前时间】"))
        assertTrue(prompt.contains("2026年12月27日 星期日 19:30"))
        assertTrue(prompt.contains("UTC+08:00"))
        assertTrue(prompt.contains("不要编造时间"))
    }

    @Test
    fun mcpToolsPromptInjectsCallableNamesAndToolUseRule() {
        val binding = McpToolBinding(
            exposedName = "mcp_test_get_courses_abc",
            definition = AiToolDefinition(
                name = "mcp_test_get_courses_abc",
                description = "[课表] 获取指定日期的课程安排",
                parametersJson = "{}",
            ),
            tool = McpTool(
                serverId = "test",
                serverName = "课表",
                name = "get_courses_on_date",
                description = "获取指定日期的课程安排。",
                inputSchemaJson = "{}",
            ),
        )
        val prompt = buildSystemPrompt(
            session = session(roleText = null),
            profile = profile,
            mcpTools = listOf(binding),
        )
        assertTrue(prompt.contains("【可用的 MCP 工具】"))
        assertTrue(prompt.contains("mcp_test_get_courses_abc"))
        assertTrue(prompt.contains("课表 · get_courses_on_date"))
        assertTrue(prompt.contains("必须先调用对应工具"))
    }

    @Test
    fun noMcpToolsDoesNotAddToolSection() {
        val prompt = buildSystemPrompt(session(roleText = null), profile)
        assertFalse(prompt.contains("【可用的 MCP 工具】"))
    }

    @Test
    fun sessionFirstMessageAnchorsOpeningAndForbidsFabricatingHistory() {
        val prompt = buildSystemPrompt(
            session = session(roleText = null),
            profile = profile,
            sessionFirstMessage = "你有哪些mcp",
        )
        assertTrue(prompt.contains("【当前会话】"))
        assertTrue(prompt.contains("本会话的第一条用户消息是：「你有哪些mcp」"))
        assertTrue(prompt.contains("不要根据你之前回复过的内容猜测"))
        assertTrue(prompt.contains("不要编造不存在的聊天记录或消息发送时间"))
    }

    @Test
    fun noSessionFirstMessageDoesNotAddSessionSection() {
        val prompt = buildSystemPrompt(session(roleText = null), profile)
        assertFalse(prompt.contains("【当前会话】"))
    }

    @Test
    fun sessionMemoryIsInjectedWhenPresentAndOmittedWhenEmpty() {
        val memory = SessionMemory(
            summary = "用户在开发 Lumina，刚完成 MCP 工具闭环。",
            facts = listOf("项目目录是 D:/Projects/Lumina"),
            coveredMessageId = "m1",
        )
        val withMemory = buildSystemPrompt(
            session = session(roleText = null),
            profile = profile,
            sessionMemory = memory,
        )
        assertTrue(withMemory.contains("【本会话长期记忆】"))
        assertTrue(withMemory.contains("用户在开发 Lumina，刚完成 MCP 工具闭环。"))
        assertTrue(withMemory.contains("- 项目目录是 D:/Projects/Lumina"))
        assertFalse(withMemory.contains("m1"))

        val withoutMemory = buildSystemPrompt(
            session = session(roleText = null),
            profile = profile,
            sessionMemory = SessionMemory(),
        )
        assertFalse(withoutMemory.contains("【本会话长期记忆】"))
    }

    @Test
    fun timeAwarenessAlsoAppliesToRolePrompt() {
        val prompt = buildSystemPrompt(
            session = session(),
            profile = profile,
            nowMillis = 0L,
            includeCurrentTime = true,
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        assertTrue(prompt.contains("角色名称：同桌"))
        assertTrue(prompt.contains("【当前时间】"))
        assertTrue(prompt.contains("UTC+00:00"))
    }
}