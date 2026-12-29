package com.lumina.chat.feature.update

import com.lumina.chat.core.i18n.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.lumina.chat.BuildConfig
import com.lumina.chat.R
import com.lumina.chat.core.designsystem.component.GlassPage
import com.lumina.chat.core.designsystem.component.LuminaCard
import com.lumina.chat.core.designsystem.component.LuminaGlassFloatingButton
import com.lumina.chat.core.designsystem.feedback.LocalLuminaHaptics
import com.lumina.chat.core.designsystem.token.LuminaTokens
import com.lumina.chat.data.AppGraph
import com.lumina.chat.data.update.AppUpdateInfo
import com.lumina.chat.data.update.UpdateState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/**
 * 更新页：版本概览卡 + 最新更新日志 + 底部玻璃「检查更新」按钮。
 * 点击版本卡或「更新日志」后，内容区以卡片翻面动画切换到完整更新日志。
 */
@Composable
fun UpdateScreen(
    backdrop: LayerBackdrop,
    onBack: () -> Unit,
) {
    val manager = AppGraph.updateManager
    val state by manager.state.collectAsState()
    val releases by manager.releases.collectAsState()
    val loading by manager.releasesLoading.collectAsState()
    val homeListState = rememberLazyListState()
    val logListState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val localDensity = LocalDensity.current
    val haptics = LocalLuminaHaptics.current

    var showChangelog by rememberSaveable { mutableStateOf(false) }
    val rotation = remember { Animatable(0f) }
    var flipping by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val flipTo: (Boolean) -> Unit = { target ->
        if (target != showChangelog && !flipping) {
            flipping = true
            haptics.click()
            scope.launch {
                rotation.animateTo(
                    targetValue = 88f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                )
                showChangelog = target
                rotation.snapTo(-88f)
                rotation.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
                flipping = false
            }
        }
    }

    LaunchedEffect(Unit) {
        manager.refreshReleases()
    }

    BackHandler(enabled = showChangelog) {
        flipTo(false)
    }

    val busy = state is UpdateState.Checking || state is UpdateState.Downloading
    val buttonText = when (state) {
        UpdateState.Checking -> tr("正在检查")
        is UpdateState.Downloading -> tr("正在下载")
        is UpdateState.Ready -> tr("安装更新")
        else -> tr("检查更新")
    }
    val activeListState = if (showChangelog) logListState else homeListState
    val activeRelease = when (val current = state) {
        is UpdateState.Available -> current.info
        is UpdateState.Downloading -> current.info
        is UpdateState.Ready -> current.info
        else -> releases.firstOrNull()
    }

    GlassPage(
        title = if (showChangelog) tr("更新日志") else tr("更新"),
        subtitle = "",
        backdrop = backdrop,
        scrollBehavior = scrollBehavior,
        isContentScrolled = activeListState.canScrollBackward,
        reserveBottomNav = false,
        onBack = {
            if (showChangelog) flipTo(false) else onBack()
        },
        bottomBar = if (showChangelog) {
            null
        } else {
            {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    LuminaGlassFloatingButton(
                        text = buttonText,
                        onClick = manager::onManualCheckClicked,
                        backdrop = backdrop,
                        enabled = !busy,
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotation.value
                    cameraDistance = 16f * localDensity.density
                    transformOrigin = TransformOrigin.Center
                    alpha = (1f - abs(rotation.value) / 140f).coerceIn(0.55f, 1f)
                },
        ) {
            if (showChangelog) {
                UpdateLogContent(
                    padding = padding,
                    listState = logListState,
                    releases = releases,
                    loading = loading,
                    scrollBehavior = scrollBehavior,
                )
            } else {
                UpdateHomeContent(
                    padding = padding,
                    listState = homeListState,
                    state = state,
                    activeRelease = activeRelease,
                    loading = loading,
                    scrollBehavior = scrollBehavior,
                    onOpenChangelog = { flipTo(true) },
                )
            }
        }
    }
}

@Composable
private fun UpdateHomeContent(
    padding: PaddingValues,
    listState: LazyListState,
    state: UpdateState,
    activeRelease: AppUpdateInfo?,
    loading: Boolean,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior,
    onOpenChangelog: () -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = LuminaTokens.Spacing.page,
            end = LuminaTokens.Spacing.page,
            top = padding.calculateTopPadding() + LuminaTokens.Spacing.xs,
            bottom = padding.calculateBottomPadding() +
                LuminaTokens.Size.InputBar + LuminaTokens.Spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero") {
            UpdateHeroCard(
                state = state,
                release = activeRelease,
                loading = loading,
                onClick = onOpenChangelog,
            )
        }
        item(key = "changelog_preview") {
            if (activeRelease != null) {
                ReleaseCard(
                    release = activeRelease,
                    onClick = onOpenChangelog,
                )
            } else {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
                ) {
                    Text(
                        text = if (loading) tr("正在获取更新日志…") else tr("暂无更新日志"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateLogContent(
    padding: PaddingValues,
    listState: LazyListState,
    releases: List<AppUpdateInfo>,
    loading: Boolean,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = LuminaTokens.Spacing.page,
            end = LuminaTokens.Spacing.page,
            top = padding.calculateTopPadding() + LuminaTokens.Spacing.xs,
            bottom = padding.calculateBottomPadding() + LuminaTokens.Spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (releases.isEmpty()) {
            item(key = "empty") {
                LuminaCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
                ) {
                    Text(
                        text = if (loading) tr("正在获取更新日志…") else tr("暂无更新日志"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        } else {
            items(releases, key = { it.versionName }) { release ->
                ReleaseCard(release = release)
            }
        }
    }
}

@Composable
private fun UpdateHeroCard(
    state: UpdateState,
    release: AppUpdateInfo?,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val primary = colors.primary
    val displayVersion = release?.versionName ?: BuildConfig.VERSION_NAME.removeSuffix("-debug")
    val currentVersion = BuildConfig.VERSION_NAME.removeSuffix("-debug")
    val date = release?.let { formatReleaseDate(it.publishedAt) }.orEmpty()
    val count = release?.let { changelogCount(it.changelog) } ?: 0
    val meta = buildList {
        if (date.isNotBlank()) add(date)
        if (count > 0) add(tr("共 %1\$d 项", count))
    }.joinToString(" · ")
    val highlighted = state is UpdateState.Available ||
        state is UpdateState.Downloading ||
        state is UpdateState.Ready

    LuminaCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LuminaTokens.Radius.sheet,
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.20f),
                            colors.surfaceContainer,
                            primary.copy(alpha = 0.07f),
                        ),
                    ),
                ),
        ) {
            val gridColor = primary.copy(alpha = 0.07f)
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 26.dp.toPx()
                val stroke = 1.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), stroke)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), stroke)
                    y += step
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(LuminaTokens.Spacing.xl),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp)),
                    )
                    Spacer(Modifier.width(LuminaTokens.Spacing.md))
                    Column {
                        Text(
                            text = "Lumina",
                            style = MiuixTheme.textStyles.title3,
                            color = colors.onSurface,
                        )
                        Text(
                            text = "v$currentVersion",
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                Row {
                    Text(
                        text = "v",
                        style = MiuixTheme.textStyles.title4,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = displayVersion,
                        style = MiuixTheme.textStyles.headline1,
                        color = colors.onSurface,
                        modifier = Modifier.alignByBaseline(),
                    )
                }

                Spacer(Modifier.height(LuminaTokens.Spacing.sm))

                val metaText = when {
                    meta.isNotBlank() -> meta
                    loading -> tr("正在获取版本信息…")
                    else -> tr("检查更新以获取版本信息")
                }
                Text(
                    text = metaText,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary,
                )

                Spacer(Modifier.height(LuminaTokens.Spacing.xxl))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        text = statusLabel(state, loading),
                        highlighted = highlighted,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = tr("更新日志"),
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = MiuixIcons.ChevronForward,
                            contentDescription = null,
                            tint = colors.onSurfaceVariantSummary,
                            modifier = Modifier.size(LuminaTokens.Size.Chevron),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    highlighted: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (highlighted) colors.primary else colors.surfaceContainer)
            .border(
                width = 1.dp,
                color = if (highlighted) colors.primary else colors.primary.copy(alpha = 0.18f),
                shape = shape,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (highlighted) colors.onPrimary else colors.primary),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = if (highlighted) colors.onPrimary else colors.onSurface,
        )
    }
}

@Composable
private fun ReleaseCard(
    release: AppUpdateInfo,
    onClick: (() -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val date = formatReleaseDate(release.publishedAt)
    val lines = remember(release.changelog) { parseChangelog(release.changelog) }
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "v${release.versionName}",
                style = MiuixTheme.textStyles.title3,
                color = colors.onSurface,
            )
            if (date.isNotBlank()) {
                Text(
                    text = date,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.height(LuminaTokens.Spacing.md))
        if (lines.isEmpty()) {
            Text(
                text = tr("暂无更新说明"),
                style = MiuixTheme.textStyles.body2,
                color = colors.onSurfaceVariantSummary,
            )
        } else {
            lines.forEachIndexed { index, line ->
                if (index > 0) Spacer(Modifier.height(10.dp))
                if (line.bullet) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(colors.onSurfaceVariantSummary.copy(alpha = 0.7f)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = line.text,
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Text(
                        text = line.text,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }

    if (onClick != null) {
        LuminaCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
        ) {
            content()
        }
    } else {
        LuminaCard(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(LuminaTokens.Spacing.xl),
        ) {
            content()
        }
    }
}

@Composable
private fun statusLabel(state: UpdateState, loading: Boolean): String = when (state) {
    UpdateState.Idle -> when {
        loading -> tr("正在获取")
        BuildConfig.DEBUG -> tr("开发版本")
        else -> tr("已是最新")
    }
    UpdateState.Checking -> tr("正在检查")
    is UpdateState.Available -> tr("发现新版本")
    is UpdateState.Downloading -> if (state.progress >= 0f) {
        tr("下载中 %1\$d%%", (state.progress.coerceIn(0f, 1f) * 100).toInt())
    } else {
        tr("下载中")
    }
    is UpdateState.Ready -> tr("更新已下载")
    UpdateState.UpToDate -> if (BuildConfig.DEBUG) tr("开发版本") else tr("已是最新")
    is UpdateState.Failed -> tr("检查失败")
}

private data class ChangelogLine(
    val text: String,
    val bullet: Boolean,
)

private fun parseChangelog(text: String): List<ChangelogLine> {
    return text.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { raw ->
            val bullet = raw.startsWith("- ") || raw.startsWith("* ") || raw.startsWith("• ")
            ChangelogLine(
                text = if (bullet) raw.drop(2).trim() else raw,
                bullet = bullet,
            )
        }
}

private fun changelogCount(text: String): Int {
    val lines = parseChangelog(text)
    val bullets = lines.count { it.bullet }
    return if (bullets > 0) bullets else lines.size
}

private fun formatReleaseDate(raw: String): String {
    val date = raw.take(10)
    return if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(date)) date else ""
}
