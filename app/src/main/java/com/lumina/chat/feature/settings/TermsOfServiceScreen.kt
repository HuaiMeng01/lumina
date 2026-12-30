package com.lumina.chat.feature.settings

import androidx.compose.runtime.Composable
import com.lumina.chat.core.legal.LegalDocument
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/** 用户协议（应用详情 → 用户协议 / 新手引导协议查看）：说明 Lumina 的使用规范与责任边界。 */
@Composable
fun TermsOfServiceScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    LegalDocumentScreen(
        document = LegalDocument.Terms,
        backdrop = backdrop,
        onBack = onBack,
    )
}
