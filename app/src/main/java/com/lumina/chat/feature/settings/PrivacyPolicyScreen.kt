package com.lumina.chat.feature.settings

import androidx.compose.runtime.Composable
import com.lumina.chat.core.legal.LegalDocument
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/** 隐私政策（应用详情 → 隐私政策）：说明 Lumina 的本地存储、加密、联网与权限行为。 */
@Composable
fun PrivacyPolicyScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    LegalDocumentScreen(
        document = LegalDocument.Privacy,
        backdrop = backdrop,
        onBack = onBack,
    )
}
