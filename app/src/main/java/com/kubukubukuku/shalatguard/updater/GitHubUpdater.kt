package com.kubukubukuku.shalatguard.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kubukubukuku.shalatguard.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseNotes: String,
        val apkDownloadUrl: String,
        val apkFileName: String,
        val apkSizeBytes: Long,
    ) : UpdateCheckResult

    data class Error(val message: String) : UpdateCheckResult
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    FAILED,
}

object GitHubUpdater {

    private const val RELEASES_LATEST_URL =
        "https://api.github.com/repos/kubukubukuku-max/ShalatGuard-Android/releases/latest"

    fun normalizeVersion(rawVersion: String): String =
        rawVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .trim()

    fun isNewerVersion(latestRaw: String, currentRaw: String): Boolean {
        val latestParts = normalizeVersion(latestRaw)
            .split(".")
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val currentParts = normalizeVersion(currentRaw)
            .split(".")
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentClean = normalizeVersion(currentVersionName)
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASES_LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ShalatGuard-Android/$currentClean")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.Error(
                    "Belum ada rilis tersedia di repositori GitHub.",
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error(
                    "Gagal memeriksa pembaruan (HTTP $code).",
                )
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "")
            val latestClean = normalizeVersion(tagName)
            if (latestClean.isEmpty()) {
                return@withContext UpdateCheckResult.Error("Format versi rilis GitHub tidak valid.")
            }

            if (!isNewerVersion(latestClean, currentClean)) {
                return@withContext UpdateCheckResult.UpToDate(
                    currentVersion = currentClean,
                    latestVersion = latestClean,
                )
            }

            val assets = json.optJSONArray("assets")
            var apkUrl = ""
            var apkName = "ShalatGuard-v$latestClean.apk"
            var apkSize = 0L

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url", "")
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            if (apkUrl.isEmpty()) {
                return@withContext UpdateCheckResult.Error(
                    "Rilis v$latestClean ditemukan, namun file APK belum dilampirkan.",
                )
            }

            val notes = json.optString("body", "").trim()
            UpdateCheckResult.UpdateAvailable(
                currentVersion = currentClean,
                latestVersion = latestClean,
                releaseNotes = notes,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
            )
        } catch (t: Throwable) {
            UpdateCheckResult.Error(
                "Tidak dapat terhubung ke GitHub: ${t.localizedMessage ?: "periksa koneksi internet"}",
            )
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean stale cached APKs before downloading
        updatesDir.listFiles()?.forEach { oldFile ->
            if (oldFile.isFile) oldFile.delete()
        }

        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeName)

        var currentUrl = downloadUrl
        var connection: HttpURLConnection? = null
        try {
            var redirects = 0
            while (redirects < 5) {
                connection?.disconnect()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "ShalatGuard-Android")
                }
                val status = conn.responseCode
                if (status in listOf(
                        HttpURLConnection.HTTP_MOVED_TEMP,
                        HttpURLConnection.HTTP_MOVED_PERM,
                        HttpURLConnection.HTTP_SEE_OTHER,
                        307,
                        308,
                    )
                ) {
                    val nextLocation = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect URL missing")
                    conn.disconnect()
                    currentUrl = nextLocation
                    redirects++
                } else {
                    connection = conn
                    break
                }
            }

            val activeConn = connection
                ?: throw IllegalStateException("Terlalu banyak pengalihan URL unduhan.")

            if (activeConn.responseCode !in 200..299) {
                throw IllegalStateException("Gagal mengunduh APK (HTTP ${activeConn.responseCode}).")
            }

            val totalBytes = activeConn.contentLengthLong
            var downloadedBytes = 0L
            val buffer = ByteArray(8 * 1024)

            activeConn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            onProgress(percent)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(100)
            targetFile
        } finally {
            connection?.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File): InstallLaunchResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permissionIntent) }
            return InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse {
            InstallLaunchResult.FAILED
        }
    }
}
