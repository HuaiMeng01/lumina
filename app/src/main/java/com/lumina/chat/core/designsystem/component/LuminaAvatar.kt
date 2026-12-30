package com.lumina.chat.core.designsystem.component

import com.lumina.chat.core.i18n.tr
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import java.io.File

/** 默认头像预设：渐变底色 + emoji，不依赖外部图片资源 */
data class LuminaAvatarPreset(
    val emoji: String,
    val start: Color,
    val end: Color,
)

/** 默认头像预设表（顺序即 [com.lumina.chat.data.model.UserProfile.avatarPreset] 的下标） */
val LuminaAvatarPresets: List<LuminaAvatarPreset> = listOf(
    LuminaAvatarPreset("🌙", Color(0xFF4C8DFF), Color(0xFF9CD4FF)),
    LuminaAvatarPreset("🦊", Color(0xFF8E6BFF), Color(0xFFC7B4FF)),
    LuminaAvatarPreset("🍀", Color(0xFF27B96B), Color(0xFF9FE8B4)),
    LuminaAvatarPreset("🌤", Color(0xFFFF9F0A), Color(0xFFFFD67A)),
    LuminaAvatarPreset("🌸", Color(0xFFFF5E8A), Color(0xFFFFAEC4)),
    LuminaAvatarPreset("🌊", Color(0xFF16A8D8), Color(0xFF8DE6F3)),
)

/**
 * 用户头像：优先显示本地相册照片（已压缩到应用私有目录），否则显示默认预设。
 * 尺寸、裁切与占位都在这里收口，设置首页与个人资料页共用同一个外观。
 */
@Composable
fun LuminaAvatar(
    nickname: String,
    presetIndex: Int,
    photoPath: String?,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val bitmap = remember(photoPath) {
        photoPath?.let { path ->
            File(path).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = if (nickname.isBlank()) tr("头像") else tr("%1\$s 的头像", nickname),
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    } else {
        val preset = LuminaAvatarPresets[presetIndex.coerceIn(LuminaAvatarPresets.indices)]
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(preset.start, preset.end))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = preset.emoji,
                fontSize = (size.value * 0.42f).sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}