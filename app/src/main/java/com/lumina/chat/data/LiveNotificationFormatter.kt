package com.lumina.chat.data

import com.lumina.chat.data.model.MAX_REPLY_RETRIES

/**
 * 实况通知文案格式化（纯函数，便于单测）。
 *
 * - 已有流式回复时，取末尾摘要（越新的内容越靠近结尾，通知中展示更有意义的进度）；
 * - 仍在等待首字时，用用户提问提示「正在思考」；
 * - 自动重试期间优先显示重试进度。
 */
internal fun liveNotificationPreview(
    reply: String,
    userPrompt: String,
    maxChars: Int = 64,
): String {
    val compact = reply.replace(Regex("\\s+"), " ").trim()
    if (compact.isNotEmpty()) {
        return if (compact.length <= maxChars) compact else "…" + compact.takeLast(maxChars)
    }
    val prompt = userPrompt.replace(Regex("\\s+"), " ").trim()
    return if (prompt.isNotEmpty()) {
        val clipped = prompt.take(24) + if (prompt.length > 24) "…" else ""
        "正在思考「$clipped」"
    } else {
        "正在思考…"
    }
}

/** 生成中通知的正文：重试状态优先，否则展示回复 / 思考摘要 */
internal fun liveGenerationText(
    reply: String,
    userPrompt: String,
    retryCount: Int,
): String = if (retryCount > 0) {
    "请求失败，正在自动重试（$retryCount/$MAX_REPLY_RETRIES）…"
} else {
    liveNotificationPreview(reply, userPrompt)
}

/** 状态栏实况胶囊短文字：建议不超过 7 个字符，保证系统胶囊能完整展示 */
internal fun liveGenerationChipText(retryCount: Int): String =
    if (retryCount > 0) "重试中" else "回复中"