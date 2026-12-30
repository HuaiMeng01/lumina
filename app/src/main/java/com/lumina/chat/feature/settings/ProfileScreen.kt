package com.lumina.chat.feature.settings

import com.lumina.chat.core.i18n.tr
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaAvatar
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.component.LuminaAvatarPickerDialog
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaEditDialog
import com.lumina.chat.core.designsystem.component.LuminaOptionDialog
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

private object ProfileDialog {
    const val NONE = ""
    const val AVATAR = "avatar"
    const val NICKNAME = "nickname"
    const val EMAIL = "email"
    const val GENDER = "gender"
    const val COUNTRY = "country"
}

/**
 * 我的信息（二级页）：沿用 HyperOS「我的信息」结构，分为基础资料与详细资料两组卡片。
 * 行控件与弹窗全部走 Miuix 原生组件（BasicComponent / TextField / RadioButton / GlassDialog），
 * 选项改动即时写入 [AppGraph.profileRepository]，无需额外保存按钮。
 */
@Composable
fun ProfileScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val repository = AppGraph.profileRepository
    val profile by repository.profile.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeDialog by rememberSaveable { mutableStateOf(ProfileDialog.NONE) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = saveAvatarToInternalStorage(context, uri)
                if (saved != null) {
                    repository.update(repository.profile.value.copy(avatarPhotoPath = saved))
                }
            }
        }
    }
    val launchPicker = {
        photoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val avatarItem = SettingsCatalog.item(SettingsCatalog.ID_PROFILE_AVATAR)
    val nicknameItem = SettingsCatalog.item(SettingsCatalog.ID_PROFILE_NICKNAME)
    val emailItem = SettingsCatalog.item(SettingsCatalog.ID_PROFILE_EMAIL)
    val genderItem = SettingsCatalog.item(SettingsCatalog.ID_PROFILE_GENDER)
    val countryItem = SettingsCatalog.item(SettingsCatalog.ID_PROFILE_COUNTRY)
    val scrollBehavior = MiuixScrollBehavior()
    val colors = MiuixTheme.colorScheme
    val haptics = LocalLuminaHaptics.current
    val english = com.lumina.chat.core.i18n.appLocaleIsEnglish(LocalConfiguration.current.locales)

    GlassPage(
        title = SettingsPage.Profile.title,
        subtitle = "",
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = false,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = LuminaTokens.Spacing.page,
                    end = LuminaTokens.Spacing.page,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.lg,
                ),
        ) {
            SmallTitle(
                text = tr("基础资料"),
                insideMargin = PaddingValues(start = 6.dp, top = 12.dp, bottom = 4.dp),
            )
            LuminaCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(vertical = 4.dp),
            ) {
                BasicComponent(
                    title = avatarItem.title,
                    onClick = {
                        haptics.click()
                        activeDialog = ProfileDialog.AVATAR
                    },
                    endActions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LuminaAvatar(
                                nickname = profile.nickname,
                                presetIndex = profile.avatarPreset,
                                photoPath = profile.avatarPhotoPath,
                                size = LuminaTokens.Size.AvatarSmall,
                            )
                            Spacer(Modifier.width(6.dp))
                            RowChevron()
                        }
                    },
                )
                BasicComponent(
                    title = nicknameItem.title,
                    onClick = {
                        haptics.click()
                        activeDialog = ProfileDialog.NICKNAME
                    },
                    endActions = {
                        RowValue(
                            text = profile.nickname.ifBlank { tr("未设置") },
                            showChevron = true,
                        )
                    },
                )
            }

            Spacer(Modifier.size(LuminaTokens.Spacing.sm))
            SmallTitle(
                text = tr("详细资料"),
                insideMargin = PaddingValues(start = 6.dp, top = 12.dp, bottom = 4.dp),
            )
            LuminaCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(vertical = 4.dp),
            ) {
                BasicComponent(
                    title = emailItem.title,
                    onClick = {
                        haptics.click()
                        activeDialog = ProfileDialog.EMAIL
                    },
                    endActions = {
                        RowValue(
                            text = profile.email.ifBlank { tr("未设置") },
                            showChevron = true,
                        )
                    },
                )
                BasicComponent(
                    title = genderItem.title,
                    onClick = {
                        haptics.click()
                        activeDialog = ProfileDialog.GENDER
                    },
                    endActions = {
                        RowValue(text = tr(profile.gender), showChevron = true)
                    },
                )
                BasicComponent(
                    title = countryItem.title,
                    onClick = {
                        haptics.click()
                        activeDialog = ProfileDialog.COUNTRY
                    },
                    endActions = {
                        RowValue(text = tr(profile.country), showChevron = false)
                    },
                )
            }
        }
    }

    // 以下弹窗保持常驻组合，由 show 控制显隐（关闭动画需要）。
    LuminaAvatarPickerDialog(
        show = activeDialog == ProfileDialog.AVATAR,
        onDismissRequest = { if (activeDialog == ProfileDialog.AVATAR) activeDialog = ProfileDialog.NONE },
        backdrop = backdrop,
        title = avatarItem.title,
        nickname = profile.nickname,
        presetIndex = profile.avatarPreset,
        photoPath = profile.avatarPhotoPath,
        onSelectPreset = { index ->
            repository.update(profile.copy(avatarPreset = index, avatarPhotoPath = null))
            activeDialog = ProfileDialog.NONE
        },
        onPickPhoto = {
            activeDialog = ProfileDialog.NONE
            launchPicker()
        },
        onReset = {
            repository.update(profile.copy(avatarPreset = 0, avatarPhotoPath = null))
            activeDialog = ProfileDialog.NONE
        },
    )
    LuminaEditDialog(
        show = activeDialog == ProfileDialog.NICKNAME,
        onDismissRequest = { if (activeDialog == ProfileDialog.NICKNAME) activeDialog = ProfileDialog.NONE },
        backdrop = backdrop,
        title = nicknameItem.title,
        label = tr("输入昵称"),
        initialValue = profile.nickname,
        onConfirm = { value ->
            repository.update(profile.copy(nickname = value.take(UserProfile.MAX_NICKNAME_LENGTH)))
        },
    )
    LuminaEditDialog(
        show = activeDialog == ProfileDialog.EMAIL,
        onDismissRequest = { if (activeDialog == ProfileDialog.EMAIL) activeDialog = ProfileDialog.NONE },
        backdrop = backdrop,
        title = emailItem.title,
        label = tr("输入邮箱"),
        initialValue = profile.email,
        validate = { UserProfile.emailError(it, english = english) },
        onConfirm = { value ->
            repository.update(profile.copy(email = value.trim()))
        },
    )
    LuminaOptionDialog(
        show = activeDialog == ProfileDialog.GENDER,
        onDismissRequest = { if (activeDialog == ProfileDialog.GENDER) activeDialog = ProfileDialog.NONE },
        backdrop = backdrop,
        title = genderItem.title,
        options = UserProfile.GENDERS.map { tr(it) },
        selectedIndex = UserProfile.GENDERS.indexOf(profile.gender),
        onSelect = { index ->
            repository.update(profile.copy(gender = UserProfile.GENDERS[index]))
        },
    )
    LuminaOptionDialog(
        show = activeDialog == ProfileDialog.COUNTRY,
        onDismissRequest = { if (activeDialog == ProfileDialog.COUNTRY) activeDialog = ProfileDialog.NONE },
        backdrop = backdrop,
        title = countryItem.title,
        options = UserProfile.COUNTRIES.map { tr(it) },
        selectedIndex = UserProfile.COUNTRIES.indexOf(profile.country),
        onSelect = { index ->
            repository.update(profile.copy(country = UserProfile.COUNTRIES[index]))
        },
    )
}

@Composable
private fun RowChevron() {
    Icon(
        imageVector = MiuixIcons.ChevronForward,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        modifier = Modifier.size(LuminaTokens.Size.Chevron),
    )
}

@Composable
private fun RowValue(
    text: String,
    showChevron: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            RowChevron()
        }
    }
}

/**
 * 把相册选中的图片压缩后复制到应用私有目录（files/avatars/），返回本地路径。
 * 这样做不依赖相册 Uri 的临时读取权限，重启后头像仍可显示。
 */
private suspend fun saveAvatarToInternalStorage(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 512) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val source = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@runCatching null

            val maxSide = maxOf(source.width, source.height)
            val bitmap = if (maxSide > 720) {
                val ratio = 720f / maxSide
                Bitmap.createScaledBitmap(
                    source,
                    (source.width * ratio).toInt().coerceAtLeast(1),
                    (source.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                source
            }

            val dir = File(context.filesDir, "avatars").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file.absolutePath
        }.getOrNull()
    }