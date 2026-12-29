package com.lumina.chat.core.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.AppShortcuts
import java.util.Locale

/** 应用语言：跟随系统 / 简体中文 / English（Android 13+ per-app language） */
enum class AppLanguage(val tag: String?) {
    System(null),
    Chinese("zh-CN"),
    English("en"),
    ;

    val labelZh: String
        get() = when (this) {
            System -> "跟随系统"
            Chinese -> "简体中文"
            English -> "English"
        }

    val summaryZh: String
        get() = when (this) {
            System -> "使用系统语言设置"
            Chinese -> "始终使用简体中文"
            English -> "Always use English"
        }

    companion object {
        fun current(context: Context): AppLanguage {
            val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
            val tag = locales?.takeIf { !it.isEmpty }?.toLanguageTags().orEmpty()
            return when {
                tag.isBlank() -> System
                tag.startsWith("en", ignoreCase = true) -> English
                tag.startsWith("zh", ignoreCase = true) -> Chinese
                else -> System
            }
        }

        fun apply(context: Context, language: AppLanguage) {
            val manager = context.getSystemService(LocaleManager::class.java) ?: return
            val locales = language.tag?.let { LocaleList.forLanguageTags(it) } ?: LocaleList.getEmptyLocaleList()
            if (manager.applicationLocales != locales) {
                manager.applicationLocales = locales
            }
            val latestSessionId = runCatching {
                AppGraph.chatRepository.sessions.value.firstOrNull()?.id
            }.getOrNull()
            AppShortcuts.sync(context.applicationContext, latestSessionId)
        }
    }
}

fun appLocaleIsEnglish(locales: LocaleList?): Boolean {
    val locale: Locale = locales?.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
    return locale.language.equals("en", ignoreCase = true)
}