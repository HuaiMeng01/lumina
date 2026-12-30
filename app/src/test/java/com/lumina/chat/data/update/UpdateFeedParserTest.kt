package com.lumina.chat.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateFeedParserTest {

    @Test
    fun parsesGiteeReleasePageHtmlAndSortsNewestFirst() {
        val html = """
            <div class='releases-timeline'>
            <div class='release-tag-item' data-tag='v1.1.4-02b' id='release-v1.1.4-02b'>
              <div class='release-body'>
                <div class='release-meta-row'>
                  <span class='release-time' data-commit-date='2026-12-30 22:06:46 +0800'>2026-12-30 21:47</span>
                </div>
                <div class='content'><div class='markdown-body'>
                  <textarea class='content' style='display:none;'>- 修复问题反馈&#x000A;- 支持 &lt;获取模型&gt; &amp; 更新日志</textarea>
                </div></div>
                <div class='footer'><div class='item'>
                  <a href="/huaimenga/lumina/releases/download/v1.1.4-02b/app-release.apk">app-release.apk</a>
                </div></div>
              </div>
            </div>
            <div class='release-tag-item' data-tag='v1.1.4' id='release-v1.1.4'>
              <div class='release-body'>
                <div class='release-meta-row'>
                  <span class='release-time' data-commit-date='2026-12-30 10:00:00 +0800'>2026-12-30 10:00</span>
                </div>
                <div class='content'><div class='markdown-body'>
                  <textarea class='content' style='display:none;'>旧版本说明</textarea>
                </div></div>
                <div class='footer'><div class='item'>
                  <a href="/huaimenga/lumina/releases/download/v1.1.4/app-release.apk">app-release.apk</a>
                </div></div>
              </div>
            </div>
            </div>
        """.trimIndent()

        val releases = parseReleasesHtml(html)

        assertEquals(2, releases.size)
        assertEquals("1.1.4-02b", releases[0].versionName)
        assertEquals("v1.1.4-02b", releases[0].tagName)
        assertEquals("- 修复问题反馈\n- 支持 <获取模型> & 更新日志", releases[0].changelog)
        assertEquals("2026-12-30", releases[0].publishedAt)
        assertEquals(
            "https://gitee.com/huaimenga/lumina/releases/download/v1.1.4-02b/app-release.apk",
            releases[0].apkUrl,
        )
        assertEquals("1.1.4", releases[1].versionName)
        assertEquals("旧版本说明", releases[1].changelog)
    }

    @Test
    fun returnsEmptyWhenHtmlHasNoReleaseItems() {
        assertTrue(parseReleasesHtml("").isEmpty())
        assertTrue(parseReleasesHtml("<html><body>维护中</body></html>").isEmpty())
    }

    @Test
    fun buildsStableFeedWithMergedBetaChangelogAndFiltersBeta() {
        val raw = listOf(
            release("1.3.2", "- 正式版修复"),
            release("1.3.1-02b", "- 测试版第二条"),
            release("1.3.1-01b", "- 测试版第一条"),
            release("1.3.1", "- 已发布说明"),
        )

        val stableOnly = buildDisplayReleases(raw, acceptBeta = false)
        assertEquals(listOf("1.3.2", "1.3.1"), stableOnly.map { it.versionName })
        assertEquals(
            "- 正式版修复\n- 测试版第一条\n- 测试版第二条",
            stableOnly.first().changelog,
        )
        assertEquals("- 已发布说明", stableOnly.last().changelog)

        val withBeta = buildDisplayReleases(raw, acceptBeta = true)
        assertEquals(listOf("1.3.2", "1.3.1-02b", "1.3.1-01b", "1.3.1"), withBeta.map { it.versionName })
        assertEquals("- 测试版第二条", withBeta[1].changelog)
    }

    @Test
    fun mergesOnlyBetasBasedOnPreviousPatchVersion() {
        val raw = listOf(
            release("1.4.0", "- 新版本"),
            release("1.3.2-01b", "- 给 1.3.3 的测试"),
            release("1.3.1-01b", "- 给 1.3.2 的测试"),
            release("1.3.1", "- 旧说明"),
        )

        val stableOnly = buildDisplayReleases(raw, acceptBeta = false)

        assertEquals(listOf("1.4.0", "1.3.1"), stableOnly.map { it.versionName })
        assertEquals("- 新版本", stableOnly.first().changelog)
        assertEquals("- 旧说明", stableOnly.last().changelog)
    }

    @Test
    fun mergeChangelogsDeduplicatesExactLines() {
        assertEquals(
            "- 修复 A\n- 修复 B",
            mergeChangelogs("- 修复 A", listOf("- 修复 A\n- 修复 B")),
        )
    }

    private fun release(version: String, changelog: String) = AppUpdateInfo(
        versionName = version,
        tagName = "v$version",
        changelog = changelog,
        apkUrl = "https://example.com/$version.apk",
        apkSizeBytes = null,
    )
}
