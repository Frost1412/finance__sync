package vn.qltc.sokysu

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.qltc.sokysu.ui.AppLang

data class UpdateInfo(
    val version: String,
    val tag: String,
    val notes: String,
    val apkUrl: String,
    val shaUrl: String?,
    val sizeBytes: Long,
    val pageUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val downloaded: Long, val total: Long) : UpdateState
    data class UpToDate(val version: String) : UpdateState
    data class Error(val info: UpdateInfo?, val message: String) : UpdateState
}

internal object AppUpdateParser {
    const val LATEST_RELEASE_URL = "https://api.github.com/repos/Frost1412/finance__sync/releases/latest"
    const val APK_ASSET = "so-ky-su.apk"
    const val SHA_ASSET = "so-ky-su.apk.sha256"

    fun normalizeVersion(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = normalizeVersion(remote).split('.').map { it.toIntOrNull() ?: return false }
        val cParts = normalizeVersion(current).split('.').map { it.toIntOrNull() ?: return false }
        if (rParts.isEmpty() || cParts.isEmpty()) return false
        val len = maxOf(rParts.size, cParts.size)
        for (i in 0 until len) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun parseSha256(text: String): String? =
        text.trim().split(Regex("\\s+")).firstOrNull()?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }

    fun parseReleaseJson(json: String): UpdateInfo? = runCatching {
        val obj = JSONObject(json)
        if (obj.optBoolean("draft") || obj.optBoolean("prerelease")) return null
        val tag = obj.optString("tag_name").trim()
        val version = normalizeVersion(tag)
        if (version.isEmpty()) return null
        val assets = obj.optJSONArray("assets") ?: return null
        var apkUrl = ""
        var shaUrl: String? = null
        var sizeBytes = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (!url.startsWith("https://")) continue
            when (name) {
                APK_ASSET -> {
                    apkUrl = url
                    sizeBytes = asset.optLong("size", 0L)
                }
                SHA_ASSET -> shaUrl = url
            }
        }
        if (apkUrl.isEmpty()) return null
        val body = obj.optString("body").trim()
        val pageUrl = obj.optString("html_url").trim()
        UpdateInfo(version = version, tag = tag, notes = body, apkUrl = apkUrl, shaUrl = shaUrl, sizeBytes = sizeBytes, pageUrl = pageUrl)
    }.getOrNull()
}

class AppUpdater(private val context: Context) {
    private val prefs = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state = _state.asStateFlow()

    fun currentVersion(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")

    fun dismiss() {
        _state.value = UpdateState.Idle
    }

    fun skip(version: String) {
        prefs.edit().putString(SKIPPED_KEY, AppUpdateParser.normalizeVersion(version)).apply()
        _state.value = UpdateState.Idle
    }

    suspend fun check(manual: Boolean = false) {
        val cur = _state.value
        if (cur is UpdateState.Checking || cur is UpdateState.Downloading) return
        if (manual) _state.value = UpdateState.Checking
        val current = currentVersion()
        val result = withContext(Dispatchers.IO) { fetchLatest() }
        if (result == null) {
            if (manual) _state.value = UpdateState.Error(null, "network")
            return
        }
        if (!AppUpdateParser.isNewerVersion(result.version, current)) {
            if (manual) _state.value = UpdateState.UpToDate(current)
            return
        }
        val skipped = prefs.getString(SKIPPED_KEY, null)
        if (!manual && skipped == result.version) return
        _state.value = UpdateState.Available(result)
    }

    suspend fun downloadAndInstall(info: UpdateInfo) {
        if (_state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Downloading(info, 0L, info.sizeBytes)
        try {
            val apkFile = withContext(Dispatchers.IO) { downloadVerifiedApk(info) }
            launchInstaller(apkFile)
            _state.value = UpdateState.Available(info)
        } catch (error: CancellationException) {
            throw error
        } catch (error: SecurityException) {
            _state.value = UpdateState.Error(info, "sha")
        } catch (_: Exception) {
            _state.value = UpdateState.Error(info, "download")
        }
    }

    fun needsInstallPermission(): Boolean =
        Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < 26) return
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun fetchLatest(): UpdateInfo? = runCatching {
        val conn = (URL(AppUpdateParser.LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "SoKySu-Android")
        }
        try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            AppUpdateParser.parseReleaseJson(body)
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun downloadText(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "SoKySu-Android")
        }
        return try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadVerifiedApk(info: UpdateInfo): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "so-ky-su-${info.version}.apk")
        val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "SoKySu-Android")
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: info.sizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    var lastEmit = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || downloaded == total) {
                            lastEmit = now
                            _state.value = UpdateState.Downloading(info, downloaded, total)
                        }
                    }
                }
            }
            if (!info.shaUrl.isNullOrBlank()) {
                val expected = AppUpdateParser.parseSha256(downloadText(info.shaUrl))
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (expected == null || expected != actual) {
                    file.delete()
                    throw SecurityException("SHA-256 mismatch")
                }
            }
            return file
        } catch (error: Exception) {
            file.delete()
            throw error
        } finally {
            conn.disconnect()
        }
    }

    private fun launchInstaller(apkFile: File) {
        if (needsInstallPermission()) {
            openInstallPermissionSettings()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private companion object {
        const val SKIPPED_KEY = "skipped_update_version"
    }
}
