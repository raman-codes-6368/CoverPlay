package com.raman.CoverPlay.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.raman.CoverPlay.ui.theme.CoverPlayUiPrefs
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** The GitHub repository releases are published to. Change these if the repo moves. */
object UpdateConfig {
    const val OWNER = "raman-codes-6368"
    const val REPO = "CoverPlay"
    const val RELEASES_PAGE = "https://github.com/$OWNER/$REPO/releases/latest"
    const val LATEST_API = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L
}

data class UpdateInfo(
    val versionName: String,
    val tag: String,
    val title: String,
    val notes: String,
    val apkUrl: String?,
    val apkSize: Long,
    val pageUrl: String,
    val publishedAt: String?,
)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data class UpToDate(val installed: String) : UpdateResult
    data class Failed(val reason: String) : UpdateResult
}

object UpdateChecker {

    fun installedVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "0" }

    /** Splits "v3.1.5-beta2" into [3, 1, 5]. Anything that isn't a number is ignored. */
    private fun parts(v: String): List<Int> =
        v.trim().trimStart('v', 'V').substringBefore('-').substringBefore('+')
            .split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    fun isNewer(remote: String, local: String): Boolean {
        val r = parts(remote)
        val l = parts(local)
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Blocking network call wrapped for coroutines. Never throws. */
    suspend fun check(context: Context, ignoreSkipped: Boolean = true): UpdateResult = withContext(Dispatchers.IO) {
        val installed = installedVersion(context)
        try {
            val conn = (URL(UpdateConfig.LATEST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "CoverPlay-Updater/$installed")
            }
            try {
                when (val code = conn.responseCode) {
                    200 -> Unit
                    404 -> return@withContext UpdateResult.Failed("No release has been published yet")
                    403, 429 -> return@withContext UpdateResult.Failed("GitHub is rate-limiting requests. Try again in a few minutes")
                    else -> return@withContext UpdateResult.Failed("GitHub replied with HTTP $code")
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                if (json.optBoolean("draft") || json.optBoolean("prerelease")) {
                    return@withContext UpdateResult.UpToDate(installed)
                }
                val tag = json.optString("tag_name")
                if (tag.isBlank()) return@withContext UpdateResult.Failed("The latest release has no version tag")
                val remote = tag.trimStart('v', 'V')
                if (!isNewer(remote, installed)) return@withContext UpdateResult.UpToDate(installed)
                if (ignoreSkipped && CoverPlayUiPrefs.skippedUpdateVersion == remote) {
                    return@withContext UpdateResult.UpToDate(installed)
                }

                var apkUrl: String? = null
                var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
                        .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
                    val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
                    val pick = apks.firstOrNull { it.optString("name").contains(abi, ignoreCase = true) }
                        ?: apks.firstOrNull { it.optString("name").contains("universal", ignoreCase = true) }
                        ?: apks.firstOrNull { !it.optString("name").contains("debug", ignoreCase = true) }
                        ?: apks.firstOrNull()
                    if (pick != null) {
                        apkUrl = pick.optString("browser_download_url").ifBlank { null }
                        apkSize = pick.optLong("size", 0L)
                    }
                }
                UpdateResult.Available(
                    UpdateInfo(
                        versionName = remote,
                        tag = tag,
                        title = json.optString("name").ifBlank { "CoverPlay $remote" },
                        notes = json.optString("body").trim(),
                        apkUrl = apkUrl,
                        apkSize = apkSize,
                        pageUrl = json.optString("html_url").ifBlank { UpdateConfig.RELEASES_PAGE },
                        publishedAt = json.optString("published_at").ifBlank { null },
                    )
                )
            } finally {
                conn.disconnect()
            }
        } catch (e: java.net.UnknownHostException) {
            UpdateResult.Failed("No internet connection")
        } catch (e: java.net.SocketTimeoutException) {
            UpdateResult.Failed("The connection timed out")
        } catch (e: Exception) {
            UpdateResult.Failed(e.message ?: "Couldn't check for updates")
        }
    }

    /** Throttled launch-time check. Returns null when it isn't time yet, the user opted out, or nothing is new. */
    suspend fun autoCheck(context: Context): UpdateInfo? {
        if (!CoverPlayUiPrefs.autoUpdateCheck) return null
        val now = System.currentTimeMillis()
        if (now - CoverPlayUiPrefs.lastUpdateCheck < UpdateConfig.AUTO_CHECK_INTERVAL_MS) return null
        val result = check(context, ignoreSkipped = true)
        if (result !is UpdateResult.Failed) CoverPlayUiPrefs.lastUpdateCheck = now
        return (result as? UpdateResult.Available)?.info
    }
}

/** Download progress as reported by [UpdateInstaller.progress]. */
sealed interface DownloadState {
    data object Idle : DownloadState
    data class Running(val fraction: Float, val downloaded: Long, val total: Long) : DownloadState
    data class Done(val file: File) : DownloadState
    data class Error(val reason: String) : DownloadState
}

object UpdateInstaller {
    private fun targetFile(context: Context, version: String): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        return File(dir, "CoverPlay-$version.apk")
    }

    /** Starts the download through the system DownloadManager. Returns the download id. */
    fun start(context: Context, info: UpdateInfo): Long {
        val url = info.apkUrl ?: throw IllegalStateException("This release has no APK attached")
        val target = targetFile(context, info.versionName)
        if (target.exists()) target.delete()
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle("CoverPlay ${info.versionName}")
            .setDescription("Downloading update")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(target))
            .addRequestHeader("User-Agent", "CoverPlay-Updater")
        return dm.enqueue(req)
    }

    fun cancel(context: Context, id: Long) {
        runCatching { (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(id) }
    }

    fun progress(context: Context, id: Long, info: UpdateInfo): DownloadState {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return DownloadState.Error("The download was cancelled")
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).takeIf { it > 0 } ?: info.apkSize
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> DownloadState.Done(targetFile(context, info.versionName))
                DownloadManager.STATUS_FAILED -> DownloadState.Error("The download failed (code ${c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))})")
                else -> DownloadState.Running(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f, done, total)
            }
        }
        return DownloadState.Error("The download disappeared")
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Sends the user to the "Install unknown apps" screen for CoverPlay. */
    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** Opens the system package installer for a downloaded APK. */
    fun install(context: Context, file: File): Boolean {
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun openReleasePage(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
