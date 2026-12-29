package com.lumina.chat.data

import android.content.Context
import com.lumina.chat.data.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 个人资料仓库：内存状态 + SharedPreferences 持久化。
 * 框架阶段不引 DataStore，后续替换实现时 UI 不感知。
 */
class UserProfileRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(read())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    fun update(profile: UserProfile) {
        val currentEmail = _profile.value.email.takeIf { UserProfile.isValidEmail(it) }
        val safeEmail = profile.email.trim()
            .takeIf { UserProfile.isValidEmail(it) }
            ?: currentEmail
            ?: UserProfile.DEFAULT_EMAIL
        val normalized = profile.copy(
            nickname = profile.nickname.trim()
                .ifEmpty { UserProfile.DEFAULT_NICKNAME }
                .take(UserProfile.MAX_NICKNAME_LENGTH),
            avatarPreset = profile.avatarPreset.coerceIn(0, UserProfile.PRESET_COUNT - 1),
            email = safeEmail,
            gender = profile.gender.takeIf { it in UserProfile.GENDERS }
                ?: UserProfile.DEFAULT_GENDER,
            country = profile.country.takeIf { it in UserProfile.COUNTRIES }
                ?: UserProfile.DEFAULT_COUNTRY,
        )
        prefs.edit()
            .putString(KEY_NICKNAME, normalized.nickname)
            .putInt(KEY_AVATAR_PRESET, normalized.avatarPreset)
            .putString(KEY_AVATAR_PHOTO, normalized.avatarPhotoPath)
            .putString(KEY_EMAIL, normalized.email)
            .putString(KEY_GENDER, normalized.gender)
            .putString(KEY_COUNTRY, normalized.country)
            .apply()
        _profile.value = normalized
    }

    fun reset() {
        update(UserProfile())
    }

    private fun read(): UserProfile = UserProfile(
        nickname = prefs.getString(KEY_NICKNAME, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: UserProfile.DEFAULT_NICKNAME,
        avatarPreset = prefs.getInt(KEY_AVATAR_PRESET, 0)
            .coerceIn(0, UserProfile.PRESET_COUNT - 1),
        avatarPhotoPath = prefs.getString(KEY_AVATAR_PHOTO, null),
        email = prefs.getString(KEY_EMAIL, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: UserProfile.DEFAULT_EMAIL,
        gender = prefs.getString(KEY_GENDER, null)
            ?.takeIf { it in UserProfile.GENDERS }
            ?: UserProfile.DEFAULT_GENDER,
        country = prefs.getString(KEY_COUNTRY, null)
            ?.takeIf { it in UserProfile.COUNTRIES }
            ?: UserProfile.DEFAULT_COUNTRY,
    )

    private companion object {
        const val PREFS_NAME = "lumina_user_profile"
        const val KEY_NICKNAME = "nickname"
        const val KEY_AVATAR_PRESET = "avatar_preset"
        const val KEY_AVATAR_PHOTO = "avatar_photo"
        const val KEY_EMAIL = "email"
        const val KEY_GENDER = "gender"
        const val KEY_COUNTRY = "country"
    }
}