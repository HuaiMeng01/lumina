package com.lumina.chat.feature.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import com.lumina.chat.core.designsystem.component.LuminaIconTile
import com.lumina.chat.core.designsystem.component.LuminaListRow
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.core.i18n.tr
import java.net.URLEncoder
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Create
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val QQ_GROUP_URL =
    """https://qun.qq.com/universal-share/share?ac=1&authKey=X6H%2FI7txi%2BUcFRk0%2Fu45gdkBciv3EbkwRoPtakzqyiPHmBF9IHRHOtR0oJQAqGCU&busi_data=eyJncm91cENvZGUiOiI5NzgzNzg4MDgiLCJ0b2tlbiI6IjJoRlJQRjhtdjNxcmREeDlYU3RGMEliRk50UnA0NDJNZFQzTm1QTFlJUFRFZ2pQZkRqRzZobS8reEZPMm9ST2YiLCJ1aW4iOiI3NDI2NjM3MzkifQ%3D%3D&data=zndX4dy2wR8hhPC2qxNdn-ckJgiiuhEZHKD8QLzoGydOBciaM2mkyHtEDdAdWrfmy8eaovIJBK3QhnSdOdOD0Q&svctype=4&tempid=h5_group_info"""
private const val GITHUB_ISSUES_URL = "https://github.com/HuaiMeng01/lumina/issues"
private const val GITHUB_NEW_ISSUE_URL = "https://github.com/HuaiMeng01/lumina/issues/new"
private const val GITEE_ISSUES_URL = "https://gitee.com/huaimenga/lumina/issues"
private const val MAX_FEEDBACK_LENGTH = 800

private enum class FeedbackType(
    val label: String,
    val defaultIssueTitle: String,
    val placeholder: String,
) {
    Bug("Bug 反馈", "Lumina Bug 反馈", "请描述遇到的问题和复现步骤"),
    Feature("功能建议", "Lumina 功能建议", "请描述希望增加的功能"),
}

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
            item(key = "contact_card") {
                FeedbackSectionCard(title = tr("联系我们")) {
                    LuminaListRow(
                        title = tr("加入交流群"),
                        subtitle = tr("加入 QQ 群与其他用户交流"),
                        leading = {
                            LuminaIconTile(
                                icon = MiuixIcons.Messages,
                                tint = LuminaTokens.Tint.Blue,
                            )
                        },
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            openUrl(uriHandler, QQ_GROUP_URL)
                        },
                    )
                }
            }

            item(key = "feedback_card") {
                FeedbackSectionCard(title = tr("反馈与建议")) {
                    LuminaListRow(
                        title = tr("前往 GitHub 反馈"),
                        subtitle = tr("在 GitHub Issues 提交反馈和建议"),
                        leading = {
                            LuminaIconTile(
                                icon = MiuixIcons.Link,
                                tint = LuminaTokens.Tint.Gray,
                            )
                        },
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
                        leading = {
                            LuminaIconTile(
                                icon = MiuixIcons.Link,
                                tint = LuminaTokens.Tint.Red,
                            )
                        },
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            openUrl(uriHandler, GITEE_ISSUES_URL)
                        },
                    )
                    Spacer(Modifier.height(2.dp))
                    LuminaListRow(
                        title = tr("应用内反馈"),
                        subtitle = tr("在应用内填写并提交到 GitHub"),
                        leading = {
                            LuminaIconTile(
                                icon = MiuixIcons.Create,
                                tint = LuminaTokens.Tint.Orange,
                            )
                        },
                        showChevron = true,
                        onClick = {
                            haptics.click()
                            showComposer = true
                        },
                    )
                    Spacer(Modifier.height(LuminaTokens.Spacing.sm))
                    Text(
                        text = tr("应用内反馈会附带当前版本与设备信息，方便定位问题。"),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = LuminaTokens.Spacing.xs),
                    )
                }
            }

            item(key = "progress_card") {
                FeedbackSectionCard(title = tr("开发进度")) {
                    LuminaListRow(
                        title = tr("查看开发进度"),
                        subtitle = tr("了解新功能与问题修复进展"),
                        leading = {
                            LuminaIconTile(
                                icon = MiuixIcons.Update,
                                tint = LuminaTokens.Tint.Green,
                            )
                        },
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
private fun FeedbackSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    LuminaCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(
            horizontal = LuminaTokens.Spacing.card,
            vertical = LuminaTokens.Spacing.md,
        ),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title4,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.padding(
                horizontal = LuminaTokens.Spacing.xs,
                vertical = LuminaTokens.Spacing.xs,
            ),
        )
        content()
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
    var feedbackTypeName by rememberSaveable { mutableStateOf(FeedbackType.Bug.name) }
    val feedbackType = FeedbackType.entries.firstOrNull { it.name == feedbackTypeName } ?: FeedbackType.Bug
    val feedbackTypeLabel = tr(feedbackType.label)
    val feedbackDefaultTitle = tr(feedbackType.defaultIssueTitle)
    val feedbackPlaceholder = tr(feedbackType.placeholder)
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
            item(key = "composer_type") {
                val colors = MiuixTheme.colorScheme
                TabRowWithContour(
                    tabs = FeedbackType.entries.map { tr(it.label) },
                    selectedTabIndex = FeedbackType.entries.indexOf(feedbackType),
                    onTabSelected = { index ->
                        val next = FeedbackType.entries.getOrNull(index) ?: return@TabRowWithContour
                        if (next != feedbackType) {
                            haptics.click()
                            feedbackTypeName = next.name
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = TabRowDefaults.tabRowColors(
                        backgroundColor = colors.surfaceVariant,
                        contentColor = colors.onSurfaceVariantSummary,
                        selectedBackgroundColor = colors.surface,
                        selectedContentColor = colors.onSurface,
                    ),
                )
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
                            label = feedbackPlaceholder,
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
                                    typeLabel = feedbackTypeLabel,
                                    defaultTitle = feedbackDefaultTitle,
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

private fun buildFeedbackIssueUrl(
    title: String,
    content: String,
    typeLabel: String,
    defaultTitle: String,
): String {
    val issueTitle = if (title.isBlank()) defaultTitle else "[$typeLabel] $title"
    val body = buildString {
        append("反馈类型：")
        append(typeLabel)
        append("\n\n")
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
