package com.orbi.pet

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern

object OrbiUpdater {

    data class ReleaseInfo(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val notes: String
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var isDownloading = false

    fun getCurrentVersionCode(context: Context): Int {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (_: Exception) {
            8
        }
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "4.2.1"
        } catch (_: Exception) {
            "4.2.1"
        }
    }

    /**
     * Checks if the app was just updated to a newer versionCode since last launch.
     * Returns true ONLY when the OS package versionCode genuinely increased.
     */
    fun consumeJustUpdatedFlag(context: Context): Boolean {
        val prefs = OrbiConfig.prefs(context)
        val current = getCurrentVersionCode(context)
        val previous = prefs.getInt(OrbiConfig.KEY_LAST_SEEN_VERSION_CODE, -1)
        prefs.edit().putInt(OrbiConfig.KEY_LAST_SEEN_VERSION_CODE, current).apply()
        return previous in 1 until current
    }

    /**
     * Checks Cloudflare Worker endpoint for newer APK release metadata.
     * Never throws or blocks if the user is offline.
     */
    fun checkForUpdate(
        context: Context,
        onResult: (updateAvailable: Boolean, info: ReleaseInfo?, isOffline: Boolean) -> Unit
    ) {
        val currentCode = getCurrentVersionCode(context)
        Thread {
            try {
                val url = URL("${OrbiConfig.LIVE_CLOUD_URL}?t=${System.currentTimeMillis()}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    requestMethod = "GET"
                    setRequestProperty("Cache-Control", "no-cache")
                }

                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    mainHandler.post { onResult(false, null, true) }
                    return@Thread
                }

                val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val info = parseReleaseFromHtml(html)
                if (info == null) {
                    mainHandler.post { onResult(false, null, false) }
                    return@Thread
                }

                val normalizedUrl = normalizeDirectApkUrl(info.apkUrl)
                val cleanInfo = info.copy(apkUrl = normalizedUrl)
                val hasNewerApk = cleanInfo.versionCode > currentCode && cleanInfo.apkUrl.startsWith("http")

                mainHandler.post {
                    onResult(hasNewerApk, cleanInfo, false)
                }
            } catch (_: Exception) {
                mainHandler.post {
                    onResult(false, null, true)
                }
            }
        }.start()
    }

    private fun parseReleaseFromHtml(html: String): ReleaseInfo? {
        return try {
            val pattern = Pattern.compile(
                """<meta[^>]*name=["']orbi-release["'][^>]*content=['"]([^'"]+)['"][^>]*>""",
                Pattern.CASE_INSENSITIVE
            )
            val matcher = pattern.matcher(html)
            if (!matcher.find()) return null
            val rawJson = matcher.group(1) ?: return null
            // Sanitize accidental literal newlines inside JSON string before parsing
            val safeJson = rawJson.replace("
", "\n").replace("
", "\n")
            val obj = JSONObject(safeJson)
            ReleaseInfo(
                versionCode = obj.optInt("versionCode", 0),
                versionName = obj.optString("versionName", ""),
                apkUrl = obj.optString("apkUrl", "").trim(),
                notes = obj.optString("notes", "Bug fixes and smooth performance improvements.")
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts standard Google Drive share URLs into direct binary APK download links
     */
    fun normalizeDirectApkUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.contains("drive.google.com/file/d/")) {
            val parts = trimmed.substringAfter("drive.google.com/file/d/").split("/")
            val fileId = parts.firstOrNull()?.takeIf { it.isNotBlank() }
            if (fileId != null) {
                return "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
            }
        }
        return trimmed
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivity(intent)
        }
    }

    fun downloadAndInstallApk(
        activity: Activity,
        apkUrl: String,
        onProgress: (percent: Int, statusText: String) -> Unit,
        onInstallerLaunched: () -> Unit,
        onError: (message: String) -> Unit
    ) {
        if (isDownloading) return
        if (!canInstallPackages(activity)) {
            onError("PERMISSION_REQUIRED")
            return
        }

        isDownloading = true
        onProgress(0, "Connecting to update server...")

        Thread {
            try {
                val updatesDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { it.delete() }
                val targetApk = File(updatesDir, "ORBI-latest.apk")

                var currentUrl = apkUrl
                var redirects = 0
                var conn: HttpURLConnection

                while (true) {
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 25000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "ORBI-Updater/4.2.1")
                    }
                    val status = conn.responseCode
                    if (status in 301..308 && redirects < 6) {
                        val next = conn.getHeaderField("Location")
                        conn.disconnect()
                        if (next.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                        currentUrl = next
                        redirects++
                    } else {
                        break
                    }
                }

                if (conn.responseCode !in 200..299) {
                    val code = conn.responseCode
                    conn.disconnect()
                    throw IllegalStateException("Server returned HTTP $code")
                }

                val contentType = (conn.contentType ?: "").lowercase()
                if (contentType.contains("text/html")) {
                    conn.disconnect()
                    throw IllegalStateException("Link returned a webpage instead of APK file. Check Drive share access.")
                }

                val totalBytes = conn.contentLengthLong
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(targetApk).use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var lastPercent = -1

                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                            downloaded += count

                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPercent) {
                                    lastPercent = pct
                                    val mbDone = String.format("%.1f", downloaded / (1024.0 * 1024.0))
                                    val mbTotal = String.format("%.1f", totalBytes / (1024.0 * 1024.0))
                                    mainHandler.post {
                                        onProgress(pct, "Downloading $pct% ($mbDone / $mbTotal MB)")
                                    }
                                }
                            } else {
                                val mbDone = String.format("%.1f", downloaded / (1024.0 * 1024.0))
                                mainHandler.post {
                                    onProgress(55, "Downloading $mbDone MB...")
                                }
                            }
                        }
                        output.flush()
                    }
                }
                conn.disconnect()

                // Verify APK magic header (PK zip signature) and minimum size
                val headerBytes = ByteArray(2)
                targetApk.inputStream().use { it.read(headerBytes) }
                val isValidZipApk = headerBytes[0] == 0x50.toByte() && headerBytes[1] == 0x4B.toByte()
                if (!targetApk.exists() || targetApk.length() < 200_000L || !isValidZipApk) {
                    targetApk.delete()
                    throw IllegalStateException("Downloaded file is not a valid APK package")
                }

                isDownloading = false
                mainHandler.post {
                    onProgress(100, "Opening Android Installer...")
                    onInstallerLaunched()
                    launchSystemInstaller(activity, targetApk)
                }
            } catch (e: Exception) {
                isDownloading = false
                mainHandler.post {
                    onError(e.message ?: "Update download failed")
                }
            }
        }.start()
    }

    private fun launchSystemInstaller(activity: Activity, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(installIntent)
    }
}
