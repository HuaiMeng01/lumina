package com.lumina.chat.data.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GiteeProgressMappingTest {
    @Test
    fun classifyPrefersExplicitLabels() {
        assertEquals(
            ProgressCategory.Feature,
            GiteeProgressMapping.classify(listOf("新功能"), issueType = "", title = "任意标题"),
        )
        assertEquals(
            ProgressCategory.Bug,
            GiteeProgressMapping.classify(listOf("bug"), issueType = "", title = "建议增加功能"),
        )
        assertEquals(
            ProgressCategory.Bug,
            GiteeProgressMapping.classify(emptyList(), issueType = "缺陷（Bug）", title = "闪退"),
        )
        assertEquals(
            ProgressCategory.Feature,
            GiteeProgressMapping.classify(emptyList(), issueType = "", title = "建议增加深色模式"),
        )
    }

    @Test
    fun classifyFallsBackToOther() {
        assertEquals(
            ProgressCategory.Other,
            GiteeProgressMapping.classify(emptyList(), issueType = "", title = "一些使用感受"),
        )
    }

    @Test
    fun resolveStatusFollowsLabelPriority() {
        assertEquals(ProgressStatus.Released, GiteeProgressMapping.resolveStatus(listOf("已发布"), state = "open"))
        assertEquals(ProgressStatus.PendingRelease, GiteeProgressMapping.resolveStatus(listOf("待发版"), state = "open"))
        assertEquals(ProgressStatus.InProgress, GiteeProgressMapping.resolveStatus(listOf("开发中"), state = "open"))
        assertEquals(ProgressStatus.Accepted, GiteeProgressMapping.resolveStatus(listOf("已确认"), state = "open"))
        // 标签优先于 Gitee 自带状态
        assertEquals(ProgressStatus.PendingRelease, GiteeProgressMapping.resolveStatus(listOf("待发版"), state = "closed"))
    }

    @Test
    fun resolveStatusReadsGiteeStateWhenNoLabels() {
        assertEquals(ProgressStatus.Pending, GiteeProgressMapping.resolveStatus(emptyList(), state = "open"))
        assertEquals(ProgressStatus.InProgress, GiteeProgressMapping.resolveStatus(emptyList(), state = "progressing"))
        assertEquals(ProgressStatus.Released, GiteeProgressMapping.resolveStatus(emptyList(), state = "closed"))
        assertEquals(ProgressStatus.Rejected, GiteeProgressMapping.resolveStatus(emptyList(), state = "rejected"))
        assertEquals(ProgressStatus.InProgress, GiteeProgressMapping.resolveStatus(emptyList(), state = "Progressing"))
        assertEquals(ProgressStatus.Pending, GiteeProgressMapping.resolveStatus(emptyList(), state = ""))
    }

    @Test
    fun summarizeStripsMarkdownAndTruncates() {
        val summary = GiteeProgressMapping.summarize(
            "### 问题描述\n\n- 点击 **设置** 后闪退\n- 详情见 [截图](https://example.com/a.png)",
        )
        assertFalse(summary.contains("###"))
        assertFalse(summary.contains("**"))
        assertTrue(summary.contains("点击 设置 后闪退"))
        assertTrue(summary.contains("详情见 截图"))
        assertTrue(GiteeProgressMapping.summarize("a".repeat(220)).endsWith("…"))
    }

    @Test
    fun formatDateUsesMonthAndDay() {
        assertEquals("12-30", GiteeProgressMapping.formatDate("2026-12-30T17:51:53+08:00"))
        assertEquals("", GiteeProgressMapping.formatDate(""))
    }
}
