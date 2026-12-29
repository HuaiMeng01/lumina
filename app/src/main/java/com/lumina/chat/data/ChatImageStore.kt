package com.lumina.chat.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 聊天照片本地存储：
 * - 从相册选择后降采样（最长边 1280）并压缩为 JPEG 保存到 filesDir/chat_images，避免聊天记录携带原始大图；
 * - 发送给模型时读取压缩后的文件转成 data:image/jpeg;base64 URL；
 * - 清空 / 删除会话时由仓库负责清理关联文件。
 */
object ChatImageStore {
    private const val DIR_NAME = "chat_images"
    private const val MAX_SIDE = 1280
    private const val JPEG_QUALITY = 85

    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val source = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@runCatching null

            val maxSide = maxOf(source.width, source.height)
            val bitmap = if (maxSide > MAX_SIDE) {
                val ratio = MAX_SIDE.toFloat() / maxSide
                Bitmap.createScaledBitmap(
                    source,
                    (source.width * ratio).toInt().coerceAtLeast(1),
                    (source.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                source
            }
            try {
                val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
                val file = File(dir, "chat_${UUID.randomUUID()}.jpg")
                file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                file.absolutePath
            } finally {
                if (bitmap !== source) bitmap.recycle()
                source.recycle()
            }
        }.getOrNull()
    }

    suspend fun readBase64DataUrl(path: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return@runCatching null
            "data:image/jpeg;base64," + Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun deleteFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}