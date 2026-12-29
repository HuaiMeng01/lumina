package com.lumina.chat.data

import android.content.Context
import com.lumina.chat.data.model.MAX_ROLE_COGNITION_LENGTH
import com.lumina.chat.data.model.MAX_ROLE_PROMPT_NAME_LENGTH
import com.lumina.chat.data.model.MAX_ROLE_PROMPT_TEXT_LENGTH
import com.lumina.chat.data.model.RolePrompt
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
 * 角色扮演提示词仓库：本地 JSON 文件持久化（与聊天记录分开保存）。
 * 数据量很小，写入直接在调用线程完成（先写临时文件再替换），避免退出页面时丢数据。
 */
class RolePromptRepository(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private var idCounter = 0L

    private val _prompts = MutableStateFlow(readFromDisk())
    val prompts: StateFlow<List<RolePrompt>> = _prompts.asStateFlow()

    @Synchronized
    fun create(
        name: String,
        prompt: String,
        useProfileCognition: Boolean,
        customCognition: String,
    ): RolePrompt {
        val now = clock()
        val item = RolePrompt(
            id = "rp-$now-${idCounter++}",
            name = name.trim().take(MAX_ROLE_PROMPT_NAME_LENGTH),
            prompt = prompt.trim().take(MAX_ROLE_PROMPT_TEXT_LENGTH),
            useProfileCognition = useProfileCognition,
            customCognition = customCognition.trim().take(MAX_ROLE_COGNITION_LENGTH),
            createdAt = now,
            updatedAt = now,
        )
        _prompts.value = (listOf(item) + _prompts.value).sortedByDescending { it.createdAt }
        persist()
        return item
    }

    @Synchronized
    fun update(
        id: String,
        name: String,
        prompt: String,
        useProfileCognition: Boolean,
        customCognition: String,
    ) {
        val now = clock()
        _prompts.value = _prompts.value.map { item ->
            if (item.id != id) {
                item
            } else {
                item.copy(
                    name = name.trim().take(MAX_ROLE_PROMPT_NAME_LENGTH),
                    prompt = prompt.trim().take(MAX_ROLE_PROMPT_TEXT_LENGTH),
                    useProfileCognition = useProfileCognition,
                    customCognition = customCognition.trim().take(MAX_ROLE_COGNITION_LENGTH),
                    updatedAt = now,
                )
            }
        }
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        _prompts.value = _prompts.value.filterNot { it.id == id }
        persist()
    }

    fun find(id: String?): RolePrompt? = id?.let { target -> _prompts.value.firstOrNull { it.id == target } }

    private fun persist() {
        runCatching {
            val root = JSONObject()
            root.put("version", 1)
            val array = JSONArray()
            _prompts.value.forEach { array.put(it.toJson()) }
            root.put("prompts", array)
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

    private fun readFromDisk(): List<RolePrompt> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText())
            val array = root.optJSONArray("prompts") ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(obj.toRolePrompt())
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    private fun RolePrompt.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("prompt", prompt)
        put("useProfileCognition", useProfileCognition)
        put("customCognition", customCognition)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }

    private fun JSONObject.toRolePrompt(): RolePrompt = RolePrompt(
        id = optString("id"),
        name = optString("name", ""),
        prompt = optString("prompt", ""),
        useProfileCognition = optBoolean("useProfileCognition", true),
        customCognition = optString("customCognition", ""),
        createdAt = optLong("createdAt", 0L),
        updatedAt = optLong("updatedAt", 0L),
    )

    private companion object {
        const val FILE_NAME = "lumina_role_prompts.json"
    }
}