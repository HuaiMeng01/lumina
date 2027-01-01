package com.lumina.chat.data

import com.lumina.chat.core.i18n.trAnywhere
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import com.lumina.chat.core.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 支持的服务商：均走 OpenAI 兼容协议，自定义用于任意 OpenAI 兼容网关 */
enum class AiProvider(
    val labelZh: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    /** 关闭「沿用主模型」时填入的默认视图模型；空串表示该服务商默认没有可用的识图模型 */
    val defaultVisionModel: String = "",
) {
    DeepSeek(
        labelZh = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
    ),
    SiliconFlow(
        labelZh = "硅基流动",
        defaultBaseUrl = "https://api.siliconflow.cn/v1",
        defaultModel = "deepseek-ai/DeepSeek-V3",
        defaultVisionModel = "Qwen/Qwen2.5-VL-72B-Instruct",
    ),
    MiMo(
        labelZh = "小米 MiMo",
        defaultBaseUrl = "https://api.xiaomimimo.com/v1",
        defaultModel = "mimo-v2.6-flash",
        defaultVisionModel = "mimo-v2.6-flash",
    ),
    Custom(
        labelZh = "自定义（OpenAI 兼容）",
        defaultBaseUrl = "",
        defaultModel = "",
    ),
}

/** DeepSeek 官方联网搜索能力要求的主模型 */
const val DEEPSEEK_WEB_SEARCH_MODEL = "deepseek-flash"

/**
 * 是否指向 DeepSeek 官方接口：只有官方服务商 + 官方域名才支持服务端联网工具，
 * 自定义兼容网关没有该能力，下发 deepseek_web_search 可能直接返回 400。
 */
internal fun isDeepSeekOfficialBaseUrl(baseUrl: String): Boolean {
    val url = baseUrl.trim()
    if (!url.startsWith("https://", ignoreCase = true)) return false
    val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
    return host == "api.deepseek.com"
}

/**
 * 当前生效的 AI 接入配置（apiKey 仅在内存中为明文，磁盘上是 Keystore 密文）。
 *
 * [visionModel] 为视图模型（识图模型）：留空表示沿用主模型 [model]；发送照片或上下文含图片时
 * 自动切换到 [effectiveVisionModel]。
 */
data class AiConfig(
    val provider: AiProvider = AiProvider.DeepSeek,
    val baseUrl: String = AiProvider.DeepSeek.defaultBaseUrl,
    val apiKey: String = "",
    val model: String = AiProvider.DeepSeek.defaultModel,
    val visionModel: String = "",
    val segmentedReply: Boolean = true,
    /** 回车发送：开启后输入法回车直接发送，关闭时回车换行 */
    val sendOnEnter: Boolean = false,
    /** 时间感知：每次发送时把当前系统时间注入系统提示词 */
    val timeAwareness: Boolean = true,
    /** 联网搜索：仅 DeepSeek 官方接口 + deepseek-flash 时生效，按服务商独立保存 */
    val webSearchEnabled: Boolean = false,
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    /** 是否沿用主模型识图 */
    val reusesMainModelForVision: Boolean
        get() = visionModel.isBlank()

    /** 实际用于识图的模型：未单独配置时回退到主模型 */
    val effectiveVisionModel: String
        get() = visionModel.trim().ifEmpty { model.trim() }

    /** 联网搜索能力是否由当前服务商支持：仅 DeepSeek 官方接口 */
    val supportsWebSearch: Boolean
        get() = provider == AiProvider.DeepSeek && isDeepSeekOfficialBaseUrl(baseUrl)

    /** 当前主模型是否兼容 DeepSeek 联网搜索 */
    val isWebSearchModelCompatible: Boolean
        get() = model.trim().equals(DEEPSEEK_WEB_SEARCH_MODEL, ignoreCase = true)

    /** 联网搜索当前是否真正生效（开关开启 + 服务商支持 + 模型兼容） */
    val webSearchActive: Boolean
        get() = webSearchEnabled && supportsWebSearch && isWebSearchModelCompatible

    /** 顶栏副标题 / 设置入口展示名 */
    val displayName: String
        get() = when {
            model.isNotBlank() -> "${provider.labelZh} · $model"
            else -> provider.labelZh
        }
}

/**
 * AI 设置仓库：每个服务商独立保存地址、模型与密文 API Key，切换服务商时自动恢复各自配置。
 * 分段回复开关全局共享。全部走 SharedPreferences，不引 DataStore。
 */
class AiSettingsRepository(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cipher = SecretCipher()

    private val _config = MutableStateFlow(loadConfig(readSelectedProvider()))
    val config: StateFlow<AiConfig> = _config.asStateFlow()

    fun selectProvider(provider: AiProvider) {
        val current = _config.value
        if (current.provider == provider) return
        prefs.edit().putString(KEY_SELECTED_PROVIDER, provider.name).apply()
        _config.value = loadConfig(provider)
    }

    fun setBaseUrl(baseUrl: String) {
        val value = baseUrl.trim()
        prefs.edit().putString(providerKey(_config.value.provider, KEY_BASE_URL), value).apply()
        _config.value = _config.value.copy(baseUrl = value)
    }

    /** 保存 API Key；加密或落盘失败时返回 false，不覆盖旧值 */
    fun setApiKey(apiKey: String): Boolean {
        val value = apiKey.trim()
        val encrypted = try {
            cipher.encrypt(value)
        } catch (_: SecretCipherException) {
            return false
        }
        if (value.isNotEmpty() && encrypted.isEmpty()) return false
        val committed = prefs.edit()
            .putString(providerKey(_config.value.provider, KEY_API_KEY_ENC), encrypted)
            .commit()
        if (!committed) return false
        _config.value = _config.value.copy(apiKey = value)
        return true
    }

    fun setModel(model: String) {
        val value = model.trim()
        prefs.edit().putString(providerKey(_config.value.provider, KEY_MODEL), value).apply()
        _config.value = _config.value.copy(model = value)
    }

    /** 设置视图模型；传空串表示沿用主模型 */
    fun setVisionModel(model: String) {
        val value = model.trim()
        val editor = prefs.edit()
        if (value.isEmpty()) {
            editor.remove(providerKey(_config.value.provider, KEY_VISION_MODEL))
        } else {
            editor.putString(providerKey(_config.value.provider, KEY_VISION_MODEL), value)
        }
        editor.apply()
        _config.value = _config.value.copy(visionModel = value)
    }

    /** 切换是否沿用主模型识图；关闭时若尚未配置则填入该服务商默认视图模型 */
    fun setReuseMainModelForVision(reuse: Boolean) {
        if (reuse) {
            setVisionModel("")
        } else if (_config.value.visionModel.isBlank()) {
            setVisionModel(_config.value.provider.defaultVisionModel)
        }
    }

    fun setSegmentedReply(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEGMENTED_REPLY, enabled).apply()
        _config.value = _config.value.copy(segmentedReply = enabled)
    }

    /** 切换回车发送：开启后回车发送消息，关闭时回车换行 */
    fun setSendOnEnter(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEND_ON_ENTER, enabled).apply()
        _config.value = _config.value.copy(sendOnEnter = enabled)
    }

    /** 切换时间感知：开启后对话时把当前系统时间注入系统提示词 */
    fun setTimeAwareness(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TIME_AWARENESS, enabled).apply()
        _config.value = _config.value.copy(timeAwareness = enabled)
    }

    /** 切换联网搜索：两个设置页共用这一份状态，按服务商独立保存 */
    fun setWebSearchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(providerKey(_config.value.provider, KEY_WEB_SEARCH), enabled).apply()
        _config.value = _config.value.copy(webSearchEnabled = enabled)
    }

    /** 重置当前服务商的地址与模型为默认值，同时清除密文 API Key */
    fun resetCurrentProvider() {
        val provider = _config.value.provider
        prefs.edit()
            .remove(providerKey(provider, KEY_BASE_URL))
            .remove(providerKey(provider, KEY_MODEL))
            .remove(providerKey(provider, KEY_VISION_MODEL))
            .remove(providerKey(provider, KEY_API_KEY_ENC))
            .remove(providerKey(provider, KEY_WEB_SEARCH))
            .apply()
        _config.value = loadConfig(provider)
    }

    private fun readSelectedProvider(): AiProvider {
        val name = prefs.getString(KEY_SELECTED_PROVIDER, null)
        return AiProvider.entries.firstOrNull { it.name == name } ?: AiProvider.DeepSeek
    }

    private fun loadConfig(provider: AiProvider): AiConfig {
        val baseUrl = prefs.getString(providerKey(provider, KEY_BASE_URL), null)
            ?: provider.defaultBaseUrl
        val model = prefs.getString(providerKey(provider, KEY_MODEL), null)
            ?: provider.defaultModel
        val visionModel = prefs.getString(providerKey(provider, KEY_VISION_MODEL), null).orEmpty()
        val encrypted = prefs.getString(providerKey(provider, KEY_API_KEY_ENC), null).orEmpty()
        return AiConfig(
            provider = provider,
            baseUrl = baseUrl,
            apiKey = cipher.decrypt(encrypted),
            model = model,
            visionModel = visionModel,
            segmentedReply = prefs.getBoolean(KEY_SEGMENTED_REPLY, true),
            sendOnEnter = prefs.getBoolean(KEY_SEND_ON_ENTER, false),
            timeAwareness = prefs.getBoolean(KEY_TIME_AWARENESS, true),
            webSearchEnabled = prefs.getBoolean(providerKey(provider, KEY_WEB_SEARCH), false),
        )
    }

    private fun providerKey(provider: AiProvider, field: String): String = "${provider.name}.$field"

    companion object {
        private const val PREFS_NAME = "lumina_ai_settings"
        private const val KEY_SELECTED_PROVIDER = "selected_provider"
        private const val KEY_SEGMENTED_REPLY = "segmented_reply"
        private const val KEY_SEND_ON_ENTER = "send_on_enter"
        private const val KEY_TIME_AWARENESS = "time_awareness"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_MODEL = "model"
        private const val KEY_VISION_MODEL = "vision_model"
        private const val KEY_API_KEY_ENC = "api_key_enc"
        private const val KEY_WEB_SEARCH = "web_search"

        /** 仅用于界面展示的脱敏形式，不暴露完整 Key */
        fun maskedKey(apiKey: String): String {
            if (apiKey.isBlank()) return trAnywhere("未设置")
            val tail = if (apiKey.length >= 8) apiKey.takeLast(4) else ""
            return if (tail.isEmpty()) trAnywhere("已加密保存") else trAnywhere("已加密保存 ····%1\$s", tail)
        }
    }
}

val AiProvider.label: String
    @Composable get() = tr(labelZh)
