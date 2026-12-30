package com.lumina.chat.data.model

import com.lumina.chat.core.i18n.AppText

/**
 * 用户个人资料（仅本地）：头像、昵称、邮箱、性别、国家或地区。
 * 头像优先使用本地相册图片（[avatarPhotoPath]，已复制到应用私有目录），
 * 没有照片时回退到 [avatarPreset] 指定的默认渐变头像。
 */
data class UserProfile(
    val nickname: String = DEFAULT_NICKNAME,
    val avatarPreset: Int = 0,
    val avatarPhotoPath: String? = null,
    val email: String = DEFAULT_EMAIL,
    val gender: String = DEFAULT_GENDER,
    val country: String = DEFAULT_COUNTRY,
) {
    companion object {
        // 全新安装不预填任何个人信息；空串由界面显示为「未设置」。
        const val DEFAULT_NICKNAME = ""
        const val DEFAULT_EMAIL = ""
        const val DEFAULT_GENDER = "保密"
        const val DEFAULT_COUNTRY = "中国"
        const val MAX_NICKNAME_LENGTH = 16
        const val MAX_EMAIL_LENGTH = 64
        const val PRESET_COUNT = 6

        val GENDERS = listOf("男", "女", "保密")
        val COUNTRIES = listOf(
            "中国", "中国香港", "中国澳门", "中国台湾",
            "新加坡", "马来西亚", "日本", "韩国", "美国", "英国", "其他",
        )

        private val EMAIL_REGEX = Regex(
            "^[A-Za-z0-9_%+-]+(?:\\.[A-Za-z0-9_%+-]+)*@" +
                "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
                "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*" +
                "\\.[A-Za-z]{2,}$",
        )

        /** 邮箱格式校验：允许前后空白，拒绝空值、超长与不完整域名。 */
        fun isValidEmail(email: String): Boolean {
            val trimmed = email.trim()
            return trimmed.isNotEmpty() &&
                trimmed.length <= MAX_EMAIL_LENGTH &&
                EMAIL_REGEX.matches(trimmed)
        }

        /** 返回「我的信息」邮箱输入的校验提示；格式正确时返回 null。 */
        fun emailError(email: String, english: Boolean = false): String? = when {
            email.trim().isEmpty() -> AppText.format(english, "请输入邮箱", emptyArray())
            !isValidEmail(email) -> AppText.format(english, "邮箱格式不正确", emptyArray())
            else -> null
        }
    }
}