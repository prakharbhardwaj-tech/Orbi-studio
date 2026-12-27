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
            21
        }
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "5.1.0"
        } catch (_: Exception) {
            "5.1.0"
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
        val currentName = getCurrentVersionName(context)
        Thread {
            var anyOnline = false

            // 1. Primary: existing Cloudflare endpoint (<meta name="orbi-release" ...>)
            val cloudInfo = fetchReleaseFromCloudflare()
            if (cloudInfo != null) {
                anyOnline = true
                if (cloudInfo.versionCode > currentCode && cloudInfo.apkUrl.startsWith("http")) {
                    mainHandler.post { onResult(true, cloudInfo, false) }
                    return@Thread
                }
            }

            // 2. Fallback: public GitHub Releases Latest API (zero manual Cloudflare edits for future updates!)
            val ghResult = fetchReleaseFromGitHub()
            if (ghResult.online) anyOnline = true
            val ghInfo = ghResult.info
            if (ghInfo != null && ghInfo.apkUrl.startsWith("http")) {
                val newer = ghInfo.versionCode > currentCode ||
                    (ghInfo.versionCode == 0 && isSemverNewer(ghInfo.versionName, currentName))
                mainHandler.post { onResult(newer, ghInfo, false) }
                return@Thread
            }

            if (cloudInfo != null) {
                mainHandler.post { onResult(false, cloudInfo, false) }
            } else {
                mainHandler.post { onResult(false, null, !anyOnline) }
            }
        }.start()
    }

    private data class GitHubCheckResult(val online: Boolean, val info: ReleaseInfo?)

    private fun fetchReleaseFromCloudflare(): ReleaseInfo? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("${OrbiConfig.LIVE_CLOUD_URL}?t=${System.currentTimeMillis()}")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode !in 200..299) return null
            val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parseReleaseFromHtml(html) ?: return null
            parsed.copy(apkUrl = normalizeDirectApkUrl(parsed.apkUrl))
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchReleaseFromGitHub(): GitHubCheckResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("${OrbiConfig.GITHUB_LATEST_RELEASE_API}?t=${System.currentTimeMillis()}")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ORBI-Android-Updater")
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode !in 200..299) return GitHubCheckResult(online = false, info = null)
            val bodyJson = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(bodyJson)
            val tag = obj.optString("tag_name", "").trim()
            val cleanVer = tag.removePrefix("v").removePrefix("V")
            val body = obj.optString("body", "").trim()
            val codeMatcher = Pattern.compile("""orbi-version-code\s*:\s*(\d+)""").matcher(body)
            val parsedCode = if (codeMatcher.find()) codeMatcher.group(1)?.toIntOrNull() ?: 0 else 0

            val assets = obj.optJSONArray("assets")
            var chosenUrl = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name", "")
                    val dl = a.optString("browser_download_url", "").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("http")) {
                        chosenUrl = dl
                        // Prefer versioned APK name (e.g. ORBI-v5.1.0.apk) over generic alias
                        if (cleanVer.isNotBlank() && name.contains(cleanVer)) break
                    }
                }
            }
            if (chosenUrl.isBlank()) return GitHubCheckResult(online = true, info = null)

            val cleanNotes = body
                .replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), "")
                .trim()
                .ifBlank { "Bug fixes and smooth performance improvements." }
            GitHubCheckResult(
                online = true,
                info = ReleaseInfo(
                    versionCode = parsedCode,
                    versionName = cleanVer.ifBlank { tag },
                    apkUrl = chosenUrl,
                    notes = cleanNotes
                )
            )
        } catch (_: Exception) {
            GitHubCheckResult(online = false, info = null)
        } finally {
            conn?.disconnect()
        }
    }

    private fun isSemverNewer(remote: String, local: String): Boolean {
        return try {
            val r = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val l = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(r.size, l.size)
            for (i in 0 until maxLen) {
                val rv = r.getOrElse(i) { 0 }
                val lv = l.getOrElse(i) { 0 }
                if (rv != lv) return rv > lv
            }
            false
        } catch (_: Exception) {
            false
        }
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
