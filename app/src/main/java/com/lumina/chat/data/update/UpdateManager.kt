package com.lumina.chat.data.update

import com.lumina.chat.core.i18n.trAnywhere
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lumina.chat.BuildConfig
import com.lumina.chat.core.util.VersionCompare
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 应用内更新：从 Gitee Release 读取版本列表，下载 APK 并交给系统安装。
 * `-NNb` 后缀视为测试版（beta），默认不接收；在「应用详情」开启「接受测试版」后会参与更新检查。
 * 只在 Release 包启用检查与安装；Debug 包与 Release 包 applicationId 不同，不能互相覆盖安装。
 */
class UpdateManager(context: Context) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val apiClient = client.newBuilder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cachePrefs = appContext.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _promptVisible = MutableStateFlow(false)
    val promptVisible: StateFlow<Boolean> = _promptVisible.asStateFlow()

    /** 是否接收测试版（应用详情页开关，默认关闭） */
    private val _acceptBeta = MutableStateFlow(cachePrefs.getBoolean(KEY_ACCEPT_BETA, false))
    val acceptBeta: StateFlow<Boolean> = _acceptBeta.asStateFlow()

    /** 当前通道可见的版本列表（非测试版通道会过滤掉 beta；正式版日志已合并前置 beta） */
    private val _releases = MutableStateFlow<List<AppUpdateInfo>>(emptyList())
    val releases: StateFlow<List<AppUpdateInfo>> = _releases.asStateFlow()

    /** 原始版本列表（包含正式版与测试版），用于切换频道时重新计算，不做二次缓存 */
    private var rawReleases: List<AppUpdateInfo> = emptyList()

    private val _releasesLoading = MutableStateFlow(false)
    val releasesLoading: StateFlow<Boolean> = _releasesLoading.asStateFlow()

    @Volatile
    private var autoCheckStarted = false

    @Volatile
    private var releasesLoaded = false

    init {
        // 先展示上次成功获取的更新日志，避免接口临时失败时整页变成「暂无更新日志」
        val cached = loadCachedReleases()
        if (cached.isNotEmpty()) {
            rawReleases = cached
            _releases.value = buildDisplayReleases(cached, _acceptBeta.value)
        }
    }

    /** 切换是否接收测试版；立即按缓存重算列表，并静默刷新一次版本信息 */
    fun setAcceptBeta(enabled: Boolean) {
        if (_acceptBeta.value == enabled) return
        cachePrefs.edit().putBoolean(KEY_ACCEPT_BETA, enabled).apply()
        _acceptBeta.value = enabled
        if (rawReleases.isNotEmpty()) {
            _releases.value = buildDisplayReleases(rawReleases, enabled)
        }
        reconcileUpdateState()
        refreshReleases(force = true)
    }

    /** 频道变化后，已展示的测试版更新不再适用时撤回，避免关闭后仍提示测试版 */
    private fun reconcileUpdateState() {
        val current = _state.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        val visible = _releases.value
        val latest = visible.firstOrNull()
        val currentInfo = when (current) {
            is UpdateState.Available -> current.info
            is UpdateState.Ready -> current.info
            else -> null
        }
        if (currentInfo != null && visible.none { it.versionName == currentInfo.versionName }) {
            if (current is UpdateState.Ready) {
                runCatching { File(current.apkPath).delete() }
            }
            _state.value = if (latest != null && VersionCompare.isNewer(latest.versionName, BuildConfig.VERSION_NAME)) {
                UpdateState.Available(latest)
            } else {
                UpdateState.Idle
            }
            _promptVisible.value = false
            return
        }
        if (latest != null &&
            VersionCompare.isNewer(latest.versionName, BuildConfig.VERSION_NAME) &&
            (current is UpdateState.Idle || current is UpdateState.UpToDate)
        ) {
            _state.value = UpdateState.Available(latest)
        }
    }

    /** 打开应用时静默检查一次：只在新版本可用时弹窗，失败不打扰用户 */
    fun autoCheck() {
        if (BuildConfig.DEBUG || autoCheckStarted) return
        autoCheckStarted = true
        scope.launch {
            if (_state.value !is UpdateState.Idle) return@launch
            when (val result = fetchLatestRelease()) {
                is FetchResult.Available -> {
                    if (_state.value is UpdateState.Idle) {
                        _state.value = UpdateState.Available(result.info)
                        _promptVisible.value = true
                    }
                }
                else -> Unit
            }
        }
    }

    /** 更新页打开时拉取版本日志；已有缓存且不强制刷新时不重复请求 */
    fun refreshReleases(force: Boolean = false) {
        if (releasesLoaded && !force) return
        if (_releasesLoading.value) return
        _releasesLoading.value = true
        scope.launch {
            try {
                when (val result = fetchReleaseFeed()) {
                    is FeedResult.Success -> {
                        applyReleases(result.releases)
                        val newest = _releases.value.firstOrNull()
                        if (!BuildConfig.DEBUG &&
                            newest != null &&
                            VersionCompare.isNewer(newest.versionName, BuildConfig.VERSION_NAME) &&
                            (_state.value is UpdateState.Idle || _state.value is UpdateState.UpToDate)
                        ) {
                            _state.value = UpdateState.Available(newest)
                        }
                    }
                    is FeedResult.Failure -> Unit
                }
            } finally {
                _releasesLoading.value = false
            }
        }
    }

    /** 更新页的「检查更新」按钮：根据当前状态决定重新检查或重新打开更新弹窗 */
    fun onManualCheckClicked() {
        when (_state.value) {
            is UpdateState.Available, is UpdateState.Ready -> showPrompt()
            is UpdateState.Checking, is UpdateState.Downloading -> Unit
            else -> checkManually()
        }
    }

    fun checkManually() {
        if (BuildConfig.DEBUG) {
            reportFailure(trAnywhere("当前版本不支持应用内更新"))
            return
        }
        val current = _state.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        _promptVisible.value = false
        scope.launch {
            when (val result = fetchLatestRelease()) {
                is FetchResult.Available -> {
                    _state.value = UpdateState.Available(result.info)
                    _promptVisible.value = true
                }
                FetchResult.UpToDate -> {
                    _state.value = UpdateState.UpToDate
                    _promptVisible.value = true
                }
                is FetchResult.Failure -> {
                    _state.value = UpdateState.Failed(result.message)
                    _promptVisible.value = true
                }
            }
        }
    }

    fun showPrompt() {
        when (_state.value) {
            is UpdateState.Available, is UpdateState.Ready, UpdateState.UpToDate, is UpdateState.Failed ->
                _promptVisible.value = true
            else -> Unit
        }
    }

    fun dismissPrompt() {
        when (_state.value) {
            is UpdateState.Checking, is UpdateState.Downloading -> Unit
            else -> _promptVisible.value = false
        }
    }

    fun startDownload() {
        val info = (_state.value as? UpdateState.Available)?.info ?: return
        _state.value = UpdateState.Downloading(info, 0f)
        _promptVisible.value = true
        scope.launch {
            try {
                val apk = downloadApk(info)
                if (!isTrustedUpdateApk(apk)) {
                    apk.delete()
                    throw IOException("invalid apk")
                }
                _state.value = UpdateState.Ready(info, apk.absolutePath)
                _promptVisible.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = UpdateState.Failed(trAnywhere("下载失败，请稍后重试"))
                _promptVisible.value = true
            }
        }
    }

    fun hasInstallPermission(): Boolean = appContext.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${appContext.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun installCurrent(): Boolean {
        val ready = _state.value as? UpdateState.Ready ?: return false
        val apk = File(ready.apkPath)
        if (!apk.exists()) {
            reportFailure(trAnywhere("安装包已失效，请重新检查更新"))
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apk,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            reportFailure(trAnywhere("无法打开安装程序，请稍后重试"))
            false
        }
    }

    fun reportInstallError(message: String) {
        reportFailure(message)
    }

    private fun reportFailure(message: String) {
        _state.value = UpdateState.Failed(message)
        _promptVisible.value = true
    }

    /** 安装包必须包名一致，且签名证书与应用当前签名完全一致，防止被替换的安装包诱导覆盖安装 */
    private fun isTrustedUpdateApk(apk: File): Boolean {
        val pm = appContext.packageManager
        val archiveInfo = pm.getPackageArchiveInfo(apk.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: return false
        if (archiveInfo.packageName != BuildConfig.APPLICATION_ID) return false
        val currentSigners = runCatching {
            pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        }.getOrNull()
        val archiveSigners = archiveInfo.signingInfo?.apkContentsSigners
        val currentDigests = sha256Digests(currentSigners?.map { it.toByteArray() }.orEmpty())
        val archiveDigests = sha256Digests(archiveSigners?.map { it.toByteArray() }.orEmpty())
        return currentDigests.isNotEmpty() && currentDigests == archiveDigests
    }

    private fun applyReleases(raw: List<AppUpdateInfo>) {
        rawReleases = raw
        _releases.value = buildDisplayReleases(raw, _acceptBeta.value)
        releasesLoaded = true
        saveCachedReleases(raw)
    }

    private suspend fun fetchLatestRelease(): FetchResult {
        return when (val feed = fetchReleaseFeed()) {
            is FeedResult.Failure -> FetchResult.Failure(feed.message)
            is FeedResult.Success -> {
                applyReleases(feed.releases)
                val latest = _releases.value.firstOrNull()
                    ?: return FetchResult.Failure(trAnywhere("暂无可用的正式版本"))
                if (!VersionCompare.isNewer(latest.versionName, BuildConfig.VERSION_NAME)) {
                    FetchResult.UpToDate
                } else if (latest.apkUrl == null) {
                    FetchResult.Failure(trAnywhere("最新版本缺少安装包"))
                } else {
                    FetchResult.Available(latest)
                }
            }
        }
    }

    private suspend fun fetchReleaseFeed(): FeedResult = withContext(Dispatchers.IO) {
        val apiResult = runCatching { fetchReleasesFromApi() }
            .getOrElse { e ->
                if (e is CancellationException) throw e
                FeedResult.Failure(trAnywhere("检查失败，请检查网络后重试"))
            }
        if (apiResult is FeedResult.Success) return@withContext apiResult
        // Gitee 公开 API 对未鉴权请求按 IP 限流（60 次/小时），移动网络共享出口容易触发 403/429；
        // 此时改用发布页 HTML 解析更新日志作为兜底，不再让整个更新页空掉。
        val htmlResult = runCatching { fetchReleasesFromHtml() }
            .getOrElse { e ->
                if (e is CancellationException) throw e
                FeedResult.Failure(trAnywhere("检查失败，请检查网络后重试"))
            }
        when (htmlResult) {
            is FeedResult.Success -> htmlResult
            is FeedResult.Failure -> if (apiResult is FeedResult.Failure) apiResult else htmlResult
        }
    }

    private fun fetchReleasesFromApi(): FeedResult {
        val request = Request.Builder()
            .url(RELEASES_API_URL)
            .header("Accept", "application/json")
            .header("User-Agent", "Lumina/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        apiClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return FeedResult.Failure(trAnywhere("检查失败，请稍后重试"))
            }
            val body = response.body?.string().orEmpty()
            val array = JSONArray(body)
            val releases = buildList {
                for (index in 0 until array.length()) {
                    val release = array.optJSONObject(index) ?: continue
                    parseRelease(release)?.let(::add)
                }
            }
                .distinctBy { it.versionName }
                .sortedWith { a, b -> VersionCompare.compare(b.versionName, a.versionName) }
            return releases.asFeedResult()
        }
    }

    private fun fetchReleasesFromHtml(): FeedResult {
        val request = Request.Builder()
            .url(RELEASES_PAGE_URL)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("User-Agent", "Lumina/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        apiClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return FeedResult.Failure(trAnywhere("检查失败，请稍后重试"))
            }
            val html = response.body?.string().orEmpty()
            return parseReleasesHtml(html).asFeedResult()
        }
    }

    private fun List<AppUpdateInfo>.asFeedResult(): FeedResult = if (isEmpty()) {
        FeedResult.Failure(trAnywhere("暂无可用的版本信息"))
    } else {
        FeedResult.Success(this)
    }

    private fun loadCachedReleases(): List<AppUpdateInfo> {
        val raw = cachePrefs.getString(KEY_CACHED_RELEASES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val version = item.optString("versionName").trim()
                    if (version.isBlank()) continue
                    val apkUrl = item.optString("apkUrl").takeIf { it.isNotBlank() }
                    val apkSize = if (item.has("apkSizeBytes")) {
                        item.optLong("apkSizeBytes").takeIf { it > 0L }
                    } else {
                        null
                    }
                    add(
                        AppUpdateInfo(
                            versionName = version,
                            tagName = item.optString("tagName").trim().ifBlank { "v$version" },
                            changelog = item.optString("changelog"),
                            apkUrl = apkUrl,
                            apkSizeBytes = apkSize,
                            publishedAt = item.optString("publishedAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCachedReleases(releases: List<AppUpdateInfo>) {
        val array = JSONArray()
        releases.take(20).forEach { info ->
            array.put(
                JSONObject().apply {
                    put("versionName", info.versionName)
                    put("tagName", info.tagName)
                    put("changelog", info.changelog)
                    info.apkUrl?.let { put("apkUrl", it) }
                    info.apkSizeBytes?.let { put("apkSizeBytes", it) }
                    put("publishedAt", info.publishedAt)
                },
            )
        }
        cachePrefs.edit().putString(KEY_CACHED_RELEASES, array.toString()).apply()
    }

    private fun parseRelease(release: JSONObject): AppUpdateInfo? {
        if (release.optBoolean("draft", false)) return null
        val tag = release.optString("tag_name").trim()
        val version = tag.removePrefix("v").removePrefix("V")
            .ifBlank { release.optString("name").trim() }
        if (version.isBlank()) return null
        // 旧版按 Gitee prerelease 标记过滤；现在 `-NNb` 统一视为测试版，即使被标记为 prerelease 也保留
        if (release.optBoolean("prerelease", false) && !VersionCompare.isBetaVersion(version)) return null
        val asset = findApkAsset(release.optJSONArray("assets"))
        val publishedAt = release.optString("created_at").trim()
            .ifBlank { release.optString("released_at").trim() }
        return AppUpdateInfo(
            versionName = version,
            tagName = tag,
            changelog = release.optString("body").trim(),
            apkUrl = asset?.downloadUrl,
            apkSizeBytes = asset?.sizeBytes,
            publishedAt = publishedAt,
        )
    }

    private suspend fun downloadApk(info: AppUpdateInfo): File = withContext(Dispatchers.IO) {
        // 下载前再次校验地址：缓存里恢复的旧记录同样不可信任
        val url = resolveSecureApkUrl(info.apkUrl) ?: throw IOException("invalid apk url")
        val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        val safeVersion = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, "Lumina-$safeVersion.apk")
        val partial = File(dir, "Lumina-$safeVersion.apk.part")
        partial.delete()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Lumina/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.request.url.isHttps) throw IOException("insecure redirect")
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("empty body")
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: info.apkSizeBytes ?: -1L
                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastProgress = -1f
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            downloaded += count
                            if (totalBytes > 0) {
                                val progress = (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
                                if (progress - lastProgress >= 0.01f || progress >= 1f) {
                                    lastProgress = progress
                                    _state.value = UpdateState.Downloading(info, progress)
                                }
                            }
                        }
                    }
                }
            }
            if (partial.length() <= 0L) throw IOException("empty apk")
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            target
        } catch (e: Exception) {
            partial.delete()
            throw e
        }
    }

    private fun findApkAsset(assets: JSONArray?): ApkAsset? {
        if (assets == null) return null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val rawUrl = asset.optString("browser_download_url").trim()
            if (rawUrl.isBlank()) continue
            val url = resolveSecureApkUrl(rawUrl) ?: continue
            val size = asset.optLong("size").takeIf { it > 0L }
            return ApkAsset(downloadUrl = url, sizeBytes = size)
        }
        return null
    }

    private data class ApkAsset(val downloadUrl: String, val sizeBytes: Long?)

    private sealed interface FetchResult {
        data class Available(val info: AppUpdateInfo) : FetchResult
        data object UpToDate : FetchResult
        data class Failure(val message: String) : FetchResult
    }

    private sealed interface FeedResult {
        data class Success(val releases: List<AppUpdateInfo>) : FeedResult
        data class Failure(val message: String) : FeedResult
    }

    private companion object {
        const val RELEASES_API_URL =
            "https://gitee.com/api/v5/repos/huaimenga/lumina/releases?per_page=20"
        const val RELEASES_PAGE_URL = "https://gitee.com/huaimenga/lumina/releases"
        const val CACHE_PREFS_NAME = "lumina_update_cache"
        const val KEY_CACHED_RELEASES = "releases_json"
        const val KEY_ACCEPT_BETA = "accept_beta"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}

/**
 * 按「是否接受测试版」生成更新页展示列表：
 * - `1.3.1-01b`、`1.3.1-02b` 这类测试版是 `1.3.1` 之后、`1.3.2` 之前的测试版本；
 * - 正式版 `1.3.2` 的更新内容 = 正式版自身说明 + 它之前基于 `1.3.1` 的所有测试版说明（按顺序去重合并）；
 * - 未开启接受测试版时过滤掉所有测试版条目。
 */
internal fun buildDisplayReleases(raw: List<AppUpdateInfo>, acceptBeta: Boolean): List<AppUpdateInfo> {
    val sorted = raw
        .distinctBy { it.versionName }
        .sortedWith { a, b -> VersionCompare.compare(b.versionName, a.versionName) }
    if (sorted.isEmpty()) return emptyList()
    val betasByBase = sorted
        .filter { VersionCompare.isBetaVersion(it.versionName) }
        .mapNotNull { info -> VersionCompare.betaBaseVersion(info.versionName)?.let { base -> base to info } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, items) ->
            items.sortedWith { a, b -> VersionCompare.compare(a.versionName, b.versionName) }
        }
    val merged = sorted.map { info ->
        if (VersionCompare.isBetaVersion(info.versionName)) {
            info
        } else {
            val previousStable = VersionCompare.previousPatchVersion(info.versionName)
            val relatedBetas = previousStable?.let { betasByBase[it] }.orEmpty()
            if (relatedBetas.isEmpty()) {
                info
            } else {
                info.copy(
                    changelog = mergeChangelogs(info.changelog, relatedBetas.map { it.changelog }),
                )
            }
        }
    }
    return if (acceptBeta) merged else merged.filterNot { VersionCompare.isBetaVersion(it.versionName) }
}

/** 合并正式版与测试版更新说明，按行去重并保持正式版在前、测试版按编号先后排列 */
internal fun mergeChangelogs(stableChangelog: String, betaChangelogs: List<String>): String {
    val lines = linkedSetOf<String>()
    fun append(raw: String) {
        raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { lines.add(it) }
    }
    append(stableChangelog)
    betaChangelogs.forEach(::append)
    return lines.joinToString("\n")
}

private val TRUSTED_APK_HOSTS = setOf("gitee.com")

/**
 * 校验并规范化更新包下载地址：
 * - 只接受 HTTPS，拒绝 http://（含 //host 协议相对写法）；
 * - 主机必须是 Gitee 官方域名，拒绝任意第三方地址；
 * - 相对路径按发布页约定补全为 https://gitee.com/...。
 * 不合格返回 null。
 */
internal fun resolveSecureApkUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val candidate = when {
        trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("/") -> "https://gitee.com$trimmed"
        else -> return null
    }
    val parsed = candidate.toHttpUrlOrNull() ?: return null
    if (!parsed.isHttps) return null
    if (parsed.host.lowercase() !in TRUSTED_APK_HOSTS) return null
    return parsed.toString()
}

/** 计算签名证书的 SHA-256 摘要集合（小写十六进制），用于比对安装包签名是否与应用当前签名一致 */
internal fun sha256Digests(rawSignatures: List<ByteArray>): Set<String> {
    if (rawSignatures.isEmpty()) return emptySet()
    val digest = MessageDigest.getInstance("SHA-256")
    return rawSignatures.map { signature ->
        digest.reset()
        digest.digest(signature).joinToString("") { byte -> "%02x".format(byte) }
    }.toSet()
}

/**
 * 解析 Gitee 发布页 HTML 中的版本列表（API 限流时的兜底）。
 * 只依赖发布页的稳定结构：release-tag-item / textarea.content / releases/download 下的 APK 链接。
 */
internal fun parseReleasesHtml(html: String): List<AppUpdateInfo> {
    if (html.isBlank()) return emptyList()
    val itemMarker = Regex("<div[^>]*class=['\"][^'\"]*\\brelease-tag-item\\b[^'\"]*['\"][^>]*>")
    val starts = itemMarker.findAll(html).map { it.range.first }.toList()
    if (starts.isEmpty()) return emptyList()
    val releases = buildList {
        for (index in starts.indices) {
            val block = html.substring(starts[index], if (index + 1 < starts.size) starts[index + 1] else html.length)
            val rawTag = Regex("data-tag=['\"]([^'\"]+)['\"]").find(block)?.groupValues?.get(1)
                ?: Regex("/releases/tag/([^'\"?#]+)").find(block)?.groupValues?.get(1)
                ?: continue
            val tag = decodeHtmlEntities(rawTag).trim()
            val version = tag.removePrefix("v").removePrefix("V")
            if (version.isBlank()) continue
            val rawBody = Regex(
                "<textarea[^>]*class=['\"][^'\"]*\\bcontent\\b[^'\"]*['\"][^>]*>(.*?)</textarea>",
                setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
            ).find(block)?.groupValues?.get(1).orEmpty()
            val changelog = decodeHtmlEntities(rawBody).trim()
            val publishedAt = Regex(
                "<span[^>]*class=['\"][^'\"]*\\brelease-time\\b[^'\"]*['\"][^>]*>\\s*(\\d{4}-\\d{2}-\\d{2})",
            ).find(block)?.groupValues?.get(1)
                ?: Regex("data-commit-date=['\"](\\d{4}-\\d{2}-\\d{2})").find(block)?.groupValues?.get(1)
                ?: ""
            val rawHref = Regex(
                "href=['\"]([^'\"]*?/releases/download/[^'\"]*?\\.apk[^'\"]*)['\"]",
                RegexOption.IGNORE_CASE,
            ).find(block)?.groupValues?.get(1)
            val apkUrl = rawHref?.let { href ->
                val decoded = decodeHtmlEntities(href).trim()
                val candidate = when {
                    decoded.startsWith("http://") || decoded.startsWith("https://") -> decoded
                    decoded.startsWith("/") -> "https://gitee.com$decoded"
                    else -> "https://gitee.com/$decoded"
                }
                resolveSecureApkUrl(candidate)
            }
            add(
                AppUpdateInfo(
                    versionName = version,
                    tagName = tag,
                    changelog = changelog,
                    apkUrl = apkUrl,
                    apkSizeBytes = null,
                    publishedAt = publishedAt,
                ),
            )
        }
    }
    return releases
        .distinctBy { it.versionName }
        .sortedWith { a, b -> VersionCompare.compare(b.versionName, a.versionName) }
}

private fun decodeHtmlEntities(raw: String): String {
    if (raw.isEmpty()) return raw
    var result = Regex("&#x([0-9a-fA-F]+);").replace(raw) { match ->
        val code = match.groupValues[1].toIntOrNull(16)
        if (code == null) match.value else runCatching { String(Character.toChars(code)) }.getOrDefault(match.value)
    }
    result = Regex("&#(\\d+);").replace(result) { match ->
        val code = match.groupValues[1].toIntOrNull()
        if (code == null) match.value else runCatching { String(Character.toChars(code)) }.getOrDefault(match.value)
    }
    return result
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&apos;", "'", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
}
