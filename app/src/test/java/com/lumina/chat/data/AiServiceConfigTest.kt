package com.lumina.chat.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiServiceConfigTest {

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
}