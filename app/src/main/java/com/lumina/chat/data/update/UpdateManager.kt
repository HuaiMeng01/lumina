package com.lumina.chat.data.update

import android.content.Context
import android.content.Intent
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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 应用内更新：从 Gitee Release 读取最新正式版，下载 APK 并交给系统安装。
 * 只在 Release 包启用；Debug 包与 Release 包 applicationId 不同，不能互相覆盖安装。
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

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _promptVisible = MutableStateFlow(false)
    val promptVisible: StateFlow<Boolean> = _promptVisible.asStateFlow()

    @Volatile
    private var autoCheckStarted = false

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

    /** 应用详情页的「检查更新」入口：根据当前状态决定重新检查或重新打开更新弹窗 */
    fun onManualCheckClicked() {
        when (_state.value) {
            is UpdateState.Available, is UpdateState.Ready -> showPrompt()
            is UpdateState.Checking, is UpdateState.Downloading -> Unit
            else -> checkManually()
        }
    }

    fun checkManually() {
        if (BuildConfig.DEBUG) {
            reportFailure("当前版本不支持应用内更新")
            return
        }
        val current = _state.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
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
                val archiveInfo = appContext.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)
                if (archiveInfo == null || archiveInfo.packageName != BuildConfig.APPLICATION_ID) {
                    apk.delete()
                    throw IOException("invalid apk")
                }
                _state.value = UpdateState.Ready(info, apk.absolutePath)
                _promptVisible.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = UpdateState.Failed("下载失败，请稍后重试")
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
            reportFailure("安装包已失效，请重新检查更新")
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
            reportFailure("无法打开安装程序，请稍后重试")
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

    private suspend fun fetchLatestRelease(): FetchResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(RELEASES_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "Lumina/${BuildConfig.VERSION_NAME}")
                .get()
                .build()
            apiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext FetchResult.Failure("检查失败，请稍后重试")
                }
                val body = response.body?.string().orEmpty()
                val releases = JSONArray(body)
                var bestRelease: JSONObject? = null
                var bestVersion = ""
                for (index in 0 until releases.length()) {
                    val release = releases.optJSONObject(index) ?: continue
                    if (release.optBoolean("prerelease", false)) continue
                    if (release.optBoolean("draft", false)) continue
                    val tag = release.optString("tag_name").trim()
                    val version = tag.removePrefix("v").removePrefix("V")
                        .ifBlank { release.optString("name").trim() }
                    if (version.isBlank()) continue
                    if (bestRelease == null || VersionCompare.compare(version, bestVersion) > 0) {
                        bestRelease = release
                        bestVersion = version
                    }
                }
                if (bestRelease == null || !VersionCompare.isNewer(bestVersion, BuildConfig.VERSION_NAME)) {
                    return@withContext FetchResult.UpToDate
                }
                val asset = findApkAsset(bestRelease.optJSONArray("assets"))
                    ?: return@withContext FetchResult.Failure("最新版本缺少安装包")
                val info = AppUpdateInfo(
                    versionName = bestVersion,
                    tagName = bestRelease.optString("tag_name").trim(),
                    changelog = bestRelease.optString("body").trim().ifBlank { "暂无更新说明" },
                    apkUrl = asset.downloadUrl,
                    apkSizeBytes = asset.sizeBytes,
                )
                FetchResult.Available(info)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            FetchResult.Failure("检查失败，请检查网络后重试")
        }
    }

    private suspend fun downloadApk(info: AppUpdateInfo): File = withContext(Dispatchers.IO) {
        val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        val safeVersion = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, "Lumina-$safeVersion.apk")
        val partial = File(dir, "Lumina-$safeVersion.apk.part")
        partial.delete()
        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", "Lumina/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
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
            val url = when {
                rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                rawUrl.startsWith("/") -> "https://gitee.com$rawUrl"
                else -> rawUrl
            }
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

    private companion object {
        const val RELEASES_URL =
            "https://gitee.com/api/v5/repos/huaimenga/lumina/releases?per_page=20"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
