package com.lumina.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiServiceConfigTest {

    @Test
    fun sendOnEnterDefaultsToOff() {
        assertFalse(AiConfig().sendOnEnter)
        assertTrue(AiConfig(sendOnEnter = true).sendOnEnter)
    }

    @Test
    fun detectsMiMoByProviderOrOfficialBaseUrl() {
        val provider = AiConfig(
            provider = AiProvider.MiMo,
            baseUrl = AiProvider.MiMo.defaultBaseUrl,
            model = "mimo-v2.6-flash",
        )
        assertTrue(isMiMoConfig(provider))

        val customWithOfficialUrl = AiConfig(
            provider = AiProvider.Custom,
            baseUrl = "https://api.xiaomimimo.com/v1",
            model = "mimo-v2.6-flash",
        )
        assertTrue(isMiMoConfig(customWithOfficialUrl))
    }

    @Test
    fun deepSeekAndGenericCustomGatewaysAreNotTreatedAsMiMo() {
        val deepSeek = AiConfig()
        assertFalse(isMiMoConfig(deepSeek))

        val custom = AiConfig(
            provider = AiProvider.Custom,
            baseUrl = "https://example.com/v1",
            model = "my-model",
        )
        assertFalse(isMiMoConfig(custom))
    }

    @Test
    fun aiConfigRejectsRemoteHttpButAllowsLoopbackHttp() {
        val remoteHttp = AiConfig(
            provider = AiProvider.Custom,
            baseUrl = "http://192.168.1.5:8000/v1",
            model = "test",
            apiKey = "sk-test",
        )
        assertNotNull(validateAiConfig(remoteHttp))

        val localHttp = AiConfig(
            provider = AiProvider.Custom,
            baseUrl = "http://127.0.0.1:8000/v1",
            model = "test",
            apiKey = "sk-test",
        )
        assertNull(validateAiConfig(localHttp))

        val remoteHttps = remoteHttp.copy(baseUrl = "https://example.com/v1")
        assertNull(validateAiConfig(remoteHttps))
    }

    @Test
    fun validateAiEndpointDoesNotRequireModelName() {
        val config = AiConfig(
            provider = AiProvider.Custom,
            baseUrl = "https://example.com/v1",
            model = "",
            apiKey = "sk-test",
        )
        assertNull(validateAiEndpoint(config))
        assertNotNull(validateAiConfig(config))
    }

    @Test
    fun modelsUrlHandlesBaseUrlAndFullChatCompletionsUrl() {
        assertEquals("https://api.deepseek.com/v1/models", modelsUrl("https://api.deepseek.com/v1"))
        assertEquals("https://api.deepseek.com/v1/models", modelsUrl(" https://api.deepseek.com/v1/chat/completions/ "))
        assertEquals("http://127.0.0.1:8000/models", modelsUrl("http://127.0.0.1:8000/"))
    }

    @Test
    fun webSearchDefaultsToOff() {
        assertFalse(AiConfig().webSearchEnabled)
        assertFalse(AiConfig().webSearchActive)
    }

    @Test
    fun webSearchRequiresOfficialDeepSeekFlashAndEnabledToggle() {
        val enabled = AiConfig(
            provider = AiProvider.DeepSeek,
            baseUrl = "https://api.deepseek.com/v1",
            model = DEEPSEEK_WEB_SEARCH_MODEL,
            apiKey = "sk-test",
            webSearchEnabled = true,
        )
        assertTrue(enabled.supportsWebSearch)
        assertTrue(enabled.isWebSearchModelCompatible)
        assertTrue(enabled.webSearchActive)
        assertTrue(resolveDeepSeekWebSearch(enabled, requested = true))
        assertFalse(resolveDeepSeekWebSearch(enabled, requested = false))

        assertFalse(resolveDeepSeekWebSearch(enabled.copy(webSearchEnabled = false), requested = true))
        assertFalse(resolveDeepSeekWebSearch(enabled.copy(model = "deepseek-chat"), requested = true))
        assertFalse(resolveDeepSeekWebSearch(enabled.copy(provider = AiProvider.Custom), requested = true))
        assertFalse(resolveDeepSeekWebSearch(enabled.copy(baseUrl = "https://proxy.example.com/v1"), requested = true))
        assertFalse(resolveDeepSeekWebSearch(enabled.copy(baseUrl = "http://api.deepseek.com/v1"), requested = true))
    }

    @Test
    fun mergeWebSearchSourcesDeduplicatesByUrlAndFillsTitle() {
        val merged = mergeWebSearchSources(
            existing = listOf(
                com.lumina.chat.data.model.WebSearchSource(url = "https://a.example/1", title = ""),
                com.lumina.chat.data.model.WebSearchSource(url = "https://b.example/2", title = "B"),
            ),
            incoming = listOf(
                com.lumina.chat.data.model.WebSearchSource(url = "https://a.example/1", title = "A 标题"),
                com.lumina.chat.data.model.WebSearchSource(url = "https://b.example/2", title = "B2"),
                com.lumina.chat.data.model.WebSearchSource(url = "https://c.example/3", title = "C"),
            ),
        )
        assertEquals(
            listOf(
                com.lumina.chat.data.model.WebSearchSource(url = "https://a.example/1", title = "A 标题"),
                com.lumina.chat.data.model.WebSearchSource(url = "https://b.example/2", title = "B"),
                com.lumina.chat.data.model.WebSearchSource(url = "https://c.example/3", title = "C"),
            ),
            merged,
        )
    }
}