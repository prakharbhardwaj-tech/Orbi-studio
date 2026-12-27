package com.orbi.pet

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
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

    fun getCurrentVersionCode(context: Context): Int {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(pInfo).toInt()
        } catch (_: Exception) {
            20
        }
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "5.0.0"
        } catch (_: Exception) {
            "5.0.0"
        }
    }

    fun consumeJustUpdatedFlag(context: Context): Boolean {
        val prefs = OrbiConfig.prefs(context)
        val current = getCurrentVersionCode(context)
        val previous = prefs.getInt(OrbiConfig.KEY_LAST_SEEN_VERSION_CODE, -1)
        prefs.edit().putInt(OrbiConfig.KEY_LAST_SEEN_VERSION_CODE, current).apply()
        return previous in 1 until current
    }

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
            // The JSON inside content='...' is full of double quotes, so read up to the
            // SAME quote that opened the attribute (group 1), not the first quote of any kind.
            val pattern = Pattern.compile(
                """<meta[^>]*name=["']orbi-release["'][^>]*content=(["'])(.*?)\1""",
                Pattern.CASE_INSENSITIVE or Pattern.DOTALL
            )
            val matcher = pattern.matcher(html)
            if (!matcher.find()) return null
            val rawJson = matcher.group(2) ?: return null
            val safeJson = rawJson.replace("\r\n", "\\n").replace("\n", "\\n")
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

    fun openExternalUpdateDownload(activity: Activity, apkUrl: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
