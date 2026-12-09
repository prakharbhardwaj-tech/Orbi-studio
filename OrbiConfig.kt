package com.orbi.pet

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

object OrbiConfig {
    const val PREFS_NAME = "orbi_prefs_v4"
    const val KEY_CONFIG_JSON = "config_json"
    const val KEY_LIVE_URL = "live_url"
    const val KEY_CACHE_BUST = "cache_bust"

    // OPTIONAL: Paste your Cloudflare (.pages.dev) URL here BEFORE building the APK
    // if you want everyone who installs ORBI.apk to get automatic cloud updates!
    // Leave blank ("") for 100% offline built-in mode.
    const val DEFAULT_LIVE_URL = ""

    const val OFFLINE_ASSET_URL = "file:///android_asset/orbi/index.html"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLiveUrl(context: Context): String {
        val saved = prefs(context).getString(KEY_LIVE_URL, null)
        return (saved ?: DEFAULT_LIVE_URL).trim()
    }

    fun setLiveUrl(context: Context, url: String) {
        prefs(context).edit()
            .putString(KEY_LIVE_URL, url.trim())
            .putLong(KEY_CACHE_BUST, System.currentTimeMillis())
            .apply()
    }

    fun getTargetUrl(context: Context): String {
        val live = getLiveUrl(context)
        return if (live.startsWith("http://") || live.startsWith("https://")) live else OFFLINE_ASSET_URL
    }

    fun getSettingsJson(context: Context): String {
        val saved = prefs(context).getString(KEY_CONFIG_JSON, null)
        if (!saved.isNullOrBlank()) return saved
        return defaultJson().toString()
    }

    fun getSettingsObj(context: Context): JSONObject {
        return try {
            JSONObject(getSettingsJson(context))
        } catch (_: Exception) {
            defaultJson()
        }
    }

    fun saveSettingsObj(context: Context, obj: JSONObject) {
        prefs(context).edit().putString(KEY_CONFIG_JSON, obj.toString()).apply()
    }

    fun defaultJson(): JSONObject = JSONObject().apply {
        put("petType", "orbi")
        put("gender", "neutral")
        put("vibe", "cute")
        put("skin", "natural")
        put("accessory", "auto")
        put("skyMode", "auto")
        put("sizeScale", 1.0)
        put("posY", 0.54)
        put("sleepHour", 23)
        put("wakeHour", 6)
        put("energy", "normal")
        put("showSkyline", true)
        put("sfxEnabled", true)
        put("sfxVolume", 0.75)
        put("musicMode", "off")
        put("musicVolume", 0.45)
    }
}
