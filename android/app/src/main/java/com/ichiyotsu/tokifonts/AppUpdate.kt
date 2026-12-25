package com.ichiyotsu.tokifonts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * 应用内更新（本轮按 TokiMusic 的机制重写，替代旧的 UpdateOffer/VersionNames 一套）：
 * - 检查：读 GitHub releases 列表，找最新一条可更新的 release，比对版本号；
 *   有新版只弹提醒（底部弹窗，见 UpdateDialog 的 UpdatePrompt），不自动下载；
 * - 确认后：先确认「安装未知应用」权限，再流式下载（真实字节进度），
 *   下完调起系统安装器。
 * TokiFonts 与 TokiMusic 的两处分轨适配（机制差异的最小改动，不另发明）：
 * 1. 不能用 TokiMusic 的 /releases/latest——本仓库 Main / Pro 双轨发版，
 *    latest 可能是 Pro 的包；这里扫 releases 列表，只认 Main 轨 tag（v*，
 *    跳过 pro-v*）且非 draft / 非 prerelease 的第一条。
 * 2. FileProvider authority 用本 App 既有的 `.files`（TokiMusic 是 `.fileprovider`）；
 *    另外保留旧机制的 sha256 校验：release 资产带 digest 时下载后比对，
 *    不一致按下载失败处理（TokiMusic 没有这一步，这是本 App 原有的安全口径）。
 */

data class LatestRelease(
    /** 不带 v 前缀的版本号（如 0.1.11）。 */
    val version: String,
    /** Release 正文（弹窗里全文呈现，限高滚动，不截断）。 */
    val notes: String,
    /** TokiFonts-{version}.apk 的下载地址；找不到对应附件时为 null。 */
    val apkUrl: String?,
    /** APK 附件的字节数（GitHub assets 的 size 字段）；拿不到时为 null。 */
    val apkSizeBytes: Long? = null,
    /** APK 附件的 sha256（assets 的 digest 字段）；拿不到时为空串，下载后不校验。 */
    val sha256: String = "",
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: LatestRelease) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    /** 网络失败或服务端返回非 200（由调用方提示「检查失败，请稍后重试」）。 */
    data object Failed : UpdateCheckResult
}

/** Semver 比较（忽略前导 v 与 -beta/-bN 等后缀；缺段按 0 计）。
 * 返回 >0 表示 latest 比 current 新，0 表示相同，<0 表示更旧。照 TokiMusic 同名函数。 */
fun compareVersions(current: String, latest: String): Int {
    fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").substringBefore("-").split(".")
            .map { it.toIntOrNull() ?: 0 }
    val a = parts(current)
    val b = parts(latest)
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = (b.getOrElse(i) { 0 }) - (a.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return 0
}

/**
 * 测试版本判定（照 TokiMusic，纯函数）：x.x.x-betax / x.x.x-alphax 视为测试版；
 * 无后缀的正式版为 false。测试版仍走正常更新通道，只是弹窗文案改「发现测试版本」。
 */
private val numberedTestVersion = Regex("Test\\.([1-9][0-9]*)")
internal fun testVersionNumber(version: String): Int? =
    numberedTestVersion.matchEntire(version)?.groupValues?.get(1)?.toIntOrNull()

fun isTestVersion(version: String): Boolean {
    if (testVersionNumber(version) != null) return true
    val suffix = version.trim().removePrefix("v").substringAfter('-', "")
    return suffix.startsWith("beta") || suffix.startsWith("alpha")
}

/**
 * 从一条 release 的 JSON 解析版本、说明与 APK 下载地址（纯函数，可单测）。
 * 资产优先精确名 `TokiFonts-{version}.apk`，其次任意 .apk；版本号以 tag 为准
 * （本仓库的发布流程里 tag 与资产名同源，旧机制按资产名抠版本的做法随重写去掉）。
 */
fun parseLatestRelease(json: JSONObject): LatestRelease? {
    if (!json.has("tag_name")) return null
    val version = json.optString("tag_name").removePrefix("v")
    if (version.isBlank()) return null
    val notes = json.optString("body", "")
    var apkUrl: String? = null
    var anyApkUrl: String? = null
    var apkSizeBytes: Long? = null
    var sha256 = ""
    val assets = json.optJSONArray("assets") ?: return LatestRelease(version, notes, null)
    for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        val name = asset.optString("name")
        val url = asset.optString("browser_download_url")
        if (url.isEmpty()) continue
        if (name.endsWith(".apk")) {
            if (anyApkUrl == null) anyApkUrl = url
            if (name == "TokiFonts-$version.apk") {
                apkUrl = url
                apkSizeBytes = asset.optLong("size", -1).takeIf { it >= 0 }
                sha256 = asset.optString("digest").substringAfter("sha256:", "").lowercase()
            }
        }
    }
    return LatestRelease(version, notes, apkUrl ?: anyApkUrl, apkSizeBytes, sha256)
}

/**
 * Independent Test lane: explicitly published Test prereleases only, with exactly the
 * versioned TokiFontsTest asset. Never use a stable, Pro or fallback APK.
 */
internal fun parseTestRelease(json: JSONObject): LatestRelease? {
    if (json.optBoolean("draft") || !json.optBoolean("prerelease")) return null
    val tag = json.optString("tag_name")
    if (!tag.startsWith("preview-")) return null
    val version = tag.removePrefix("preview-")
    if (testVersionNumber(version) == null) return null
    val assets = json.optJSONArray("assets") ?: return null
    val found = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
        .filter { it.optString("name") == "TokiFonts$version.apk" }
        .singleOrNull() ?: return null
    val url = found.optString("browser_download_url")
    if (!url.startsWith("https://github.com/ichiyotsu/TokiFonts/releases/download/$tag/")) return null
    val sha = found.optString("digest").removePrefix("sha256:").lowercase()
    if (!sha.matches(Regex("[0-9a-f]{64}"))) return null
    return LatestRelease(version, json.optString("body", ""), url, found.optLong("size", -1).takeIf { it > 0L }, sha)
}

internal fun selectReleaseForVersion(currentVersion: String, releases: JSONArray): LatestRelease? {
    if (testVersionNumber(currentVersion) != null) {
        return (0 until releases.length()).asSequence().mapNotNull { releases.optJSONObject(it) }
            .mapNotNull(::parseTestRelease).maxByOrNull { testVersionNumber(it.version) ?: 0 }
    }
    for (i in 0 until releases.length()) {
        val json = releases.optJSONObject(i) ?: continue
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) continue
        if (!AppUpdate.isMainTrackTag(json.optString("tag_name"))) continue
        return parseLatestRelease(json)
    }
    return null
}

internal fun isVersionUpdate(current: String, latest: String): Boolean {
    val currentTest = testVersionNumber(current)
    val latestTest = testVersionNumber(latest)
    return if (currentTest != null || latestTest != null) {
        currentTest != null && latestTest != null && latestTest > currentTest
    } else compareVersions(current, latest) > 0
}

object AppUpdate {
    private const val RELEASES_URL = "https://api.github.com/repos/ichiyotsu/TokiFonts/releases?per_page=100"
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /**
     * Main 轨认哪条 release：只认 tag 以 `v` 开头的（Main 轨）；
     * 以 `pro-v` 开头的 Pro 轨 release 一律跳过（两路分轨，见 MEMORY）。
     * 纯函数，方便单测。
     */
    fun isMainTrackTag(tagName: String): Boolean =
        tagName.startsWith("v") && !tagName.startsWith("pro-v")

    /** 查一次最新版：扫 releases 列表取第一条 Main 轨正式 release 再比对版本。 */
    suspend fun check(currentVersion: String, apiUrl: String = RELEASES_URL): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url(apiUrl)
                    .header("User-Agent", "TokiFonts-Android")
                    .header("Accept", "application/vnd.github+json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext UpdateCheckResult.Failed
                    val releases = JSONArray(resp.body?.string() ?: return@withContext UpdateCheckResult.Failed)
                    val latest = selectReleaseForVersion(currentVersion, releases) ?: return@withContext UpdateCheckResult.Failed
                    if (isVersionUpdate(currentVersion, latest.version)) {
                        UpdateCheckResult.UpdateAvailable(latest)
                    } else {
                        UpdateCheckResult.UpToDate
                    }
                }
            } catch (_: Exception) {
                UpdateCheckResult.Failed
            }
        }
}

/** 更新包下载 + 安装（照 TokiMusic 的 UpdateInstaller）：下载到 cacheDir/updates/，
 * FileProvider 授临时读权限后调起系统安装器。 */
object UpdateInstaller {
    // Must match res/xml/file_paths.xml. The previous singular "update" directory
    // was outside the FileProvider root, so URI creation failed after downloading.
    internal const val CACHE_DIRECTORY = "updates"

    internal fun cachedApkFile(context: Context, version: String): File {
        val test = testVersionNumber(version) != null
        require(test || version.matches(Regex("[0-9]+(\\.[0-9]+)+(-[A-Za-z0-9.]+)?"))) { "Invalid update version" }
        val name = if (test) "TokiFonts$version.apk" else "TokiFonts-$version.apk"
        return File(File(context.cacheDir, CACHE_DIRECTORY), name)
    }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** 本应用是否已被允许安装未知应用（Android 8 以下恒为 true）。 */
    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    /** 跳到本应用的「允许安装未知应用」系统设置页。 */
    fun openUnknownSourcesSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** 流式下载 APK；onProgress(已下载字节, 总字节，总字节未知时为 -1)。
     * [sha256] 非空时下载后校验，不一致删包并返回 null。失败返回 null
     * （调用方提示「下载失败，请稍后重试」）。 */
    suspend fun downloadApk(
        context: Context,
        url: String,
        version: String,
        sha256: String = "",
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): File? = withContext(Dispatchers.IO) {
        var partial: File? = null
        try {
            val req = Request.Builder().url(url).header("User-Agent", "TokiFonts-Android").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body ?: return@withContext null
                val file = cachedApkFile(context, version)
                val dir = checkNotNull(file.parentFile)
                check(dir.isDirectory || dir.mkdirs()) { "Cannot create update cache" }
                val staging = File(dir, "${file.name}.part")
                partial = staging
                val total = body.contentLength()
                val digest = if (sha256.isNotBlank()) MessageDigest.getInstance("SHA-256") else null
                var done = 0L
                body.byteStream().use { input ->
                    staging.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            digest?.update(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                    }
                }
                if (done <= 0L || (total >= 0L && done != total)) return@withContext null
                if (digest != null) {
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actual != sha256) {
                        return@withContext null
                    }
                }
                if (file.exists() && !file.delete()) return@withContext null
                if (!staging.renameTo(file)) return@withContext null
                file
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            partial?.delete()
        }
    }

    /** Build the system installer intent with FileProvider temporary read access. */
    internal fun installerIntent(context: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /** Return false rather than crashing or losing the downloaded package. */
    fun installApk(context: Context, apk: File): Boolean {
        if (!apk.isFile || apk.length() <= 0L || !canInstallPackages(context)) return false
        return try {
            context.startActivity(installerIntent(context, apk))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
