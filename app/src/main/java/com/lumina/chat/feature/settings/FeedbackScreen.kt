package com.lumina.chat.feature.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.dp
import com.lumina.chat.BuildConfig
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import java.net.URLEncoder
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val QQ_GROUP_URL =
    """https://qun.qq.com/universal-share/share?ac=1&authKey=X6H%2FI7txi%2BUcFRk0%2Fu45gdkBciv3EbkwRoPtakzqyiPHmBF9IHRHOtR0oJQAqGCU&busi_data=eyJncm91cENvZGUiOiI5NzgzNzg4MDgiLCJ0b2tlbiI6IjJoRlJQRjhtdjNxcmREeDlYU3RGMEliRk50UnA0NDJNZFQzTm1QTFlJUFRFZ2pQZkRqRzZobS8reEZPMm9ST2YiLCJ1aW4iOiI3NDI2NjM3MzkifQ%3D%3D&data=zndX4dy2wR8hhPC2qxNdn-ckJgiiuhEZHKD8QLzoGydOBciaM2mkyHtEDdAdWrfmy8eaovIJBK3QhnSdOdOD0Q&svctype=4&tempid=h5_group_info"""
private const val GITHUB_ISSUES_URL = "https://github.com/HuaiMeng01/lumina/issues"
private const val GITHUB_NEW_ISSUE_URL = "https://github.com/HuaiMeng01/lumina/issues/new"
private const val GITEE_ISSUES_URL = "https://gitee.com/huaimenga/lumina/issues"
private const val MAX_FEEDBACK_LENGTH = 800

@Composable
fun FeedbackScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    var showComposer by rememberSaveable { mutableStateOf(false) }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    if (showProgress) {
        BackHandler { showProgress = false }
        DevelopmentProgressScreen(
            backdrop = backdrop,
            onBack = { showProgress = false },
        )
        return
    }
    if (showComposer) {
        BackHandler { showComposer = false }
        InAppFeedbackScreen(
            backdrop = backdrop,
            onBack = { showComposer = false },
        )
        return
    }

    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val uriHandler = LocalUriHandler.current
    val haptics = LocalLuminaHaptics.current

    GlassPage(
        title = SettingsPage.Feedback.title,
        subtitle = SettingsPage.Feedback.subtitle,
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = LuminaTokens.Spacing.page,
                end = LuminaTokens.Spacing.page,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "contact_title") {
                SmallTitle(text = tr("联系我们"))
            }
            item(key = "contact_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaListRow(
                        title = tr("加入交流群"),
                        subtitle = tr("加入 QQ 群与其他用户交流"),
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            openUrl(uriHandler, QQ_GROUP_URL)
                        },
                    )
                }
            }

            item(key = "feedback_title") {
                SmallTitle(text = tr("反馈与建议"))
            }
            item(key = "feedback_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaListRow(
                        title = tr("前往 GitHub 反馈"),
                        subtitle = tr("在 GitHub Issues 提交反馈和建议"),
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            openUrl(uriHandler, GITHUB_ISSUES_URL)
                        },
                    )
                    Spacer(Modifier.height(2.dp))
                    LuminaListRow(
                        title = tr("前往 Gitee 反馈"),
                        subtitle = tr("在 Gitee Issues 提交反馈和建议"),
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            openUrl(uriHandler, GITEE_ISSUES_URL)
                        },
                    )
                    Spacer(Modifier.height(2.dp))
                    LuminaListRow(
                        title = tr("应用内反馈"),
                        subtitle = tr("在应用内填写反馈内容并提交到 GitHub"),
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            showComposer = true
                        },
                    )
                }
            }

            item(key = "feedback_note") {
                Text(
                    text = tr("应用内反馈会附带当前版本与设备信息，方便定位问题。"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            item(key = "progress_title") {
                SmallTitle(text = tr("开发进度"))
            }
            item(key = "progress_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = LuminaTokens.Spacing.card, vertical = 4.dp),
                ) {
                    LuminaListRow(
                        title = tr("查看开发进度"),
                        subtitle = tr("了解新功能与问题修复进展"),
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            showProgress = true
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InAppFeedbackScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val titleState = rememberTextFieldState()
    val contentState = rememberTextFieldState()
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val uriHandler = LocalUriHandler.current
    val haptics = LocalLuminaHaptics.current
    var attempted by rememberSaveable { mutableStateOf(false) }
    val content = contentState.text.toString()
    val contentError = attempted && content.isBlank()

    GlassPage(
        title = tr("应用内反馈"),
        subtitle = tr("填写反馈内容并提交到 GitHub"),
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = listState.canScrollBackward,
        expandable = false,
        reserveBottomNav = false,
        onBack = onBack,
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .imePadding(),
            contentPadding = PaddingValues(
                start = LuminaTokens.Spacing.page,
                end = LuminaTokens.Spacing.page,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "composer_title") {
                SmallTitle(text = tr("反馈内容"))
            }
            item(key = "composer_card") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.card),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TextField(
                            state = titleState,
                            modifier = Modifier.fillMaxWidth(),
                            label = tr("标题（可选）"),
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.lg))
                        TextField(
                            state = contentState,
                            modifier = Modifier.fillMaxWidth(),
                            label = tr("描述你遇到的问题或建议"),
                            useLabelAsPlaceholder = true,
                            textStyle = MiuixTheme.textStyles.body1,
                            lineLimits = TextFieldLineLimits.MultiLine(
                                minHeightInLines = 6,
                                maxHeightInLines = 12,
                            ),
                        )
                        Spacer(Modifier.height(LuminaTokens.Spacing.xs))
                        Text(
                            text = if (contentError) {
                                tr("请填写反馈内容")
                            } else {
                                tr("%1\$d/%2\$d", content.length, MAX_FEEDBACK_LENGTH)
                            },
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (contentError) {
                                LuminaTokens.Tint.Red
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            item(key = "composer_submit") {
                Button(
                    onClick = {
                        attempted = true
                        val body = content.trim().take(MAX_FEEDBACK_LENGTH)
                        if (body.isNotEmpty()) {
                            haptics.click()
                            openUrl(
                                uriHandler,
                                buildFeedbackIssueUrl(
                                    title = titleState.text.toString().trim(),
                                    content = body,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = tr("提交到 GitHub"),
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }

            item(key = "composer_note") {
                Text(
                    text = tr("提交后会打开 GitHub Issues，登录 GitHub 账号即可发布。"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private fun openUrl(uriHandler: UriHandler, url: String) {
    runCatching { uriHandler.openUri(url) }
}

private fun buildFeedbackIssueUrl(title: String, content: String): String {
    val issueTitle = title.ifBlank { "Lumina 应用内反馈" }
    val body = buildString {
        append(content)
        append("\n\n---\n")
        append("App version: ${BuildConfig.VERSION_NAME}\n")
        append("Device: ${Build.MODEL}\n")
        append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }
    return GITHUB_NEW_ISSUE_URL +
        "?title=" + URLEncoder.encode(issueTitle, "UTF-8") +
        "&body=" + URLEncoder.encode(body, "UTF-8")
}
