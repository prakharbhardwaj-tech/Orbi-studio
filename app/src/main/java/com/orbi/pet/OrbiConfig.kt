package com.orbi.pet

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

object OrbiConfig {
    const val PREFS_NAME = "orbi_prefs_v4"
    const val KEY_CONFIG_JSON = "config_json"
    const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"

    const val LIVE_CLOUD_URL = "https://orbi-studio.prakharbhardwajboss.workers.dev"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSettingsJson(context: Context): String {
        val obj = getSettingsObj(context)
        return obj.toString()
    }

    fun getSettingsObj(context: Context): JSONObject {
        val saved = prefs(context).getString(KEY_CONFIG_JSON, null)
        val obj = if (!saved.isNullOrBlank()) {
            try {
                JSONObject(saved)
            } catch (_: Exception) {
                defaultJson()
            }
        } else {
            defaultJson()
        }

        if (obj.optString("petType", "orbi") == "owl") {
            obj.put("petType", "bird")
        }
        if (!obj.has("uiStyle")) obj.put("uiStyle", "hybrid")
        if (!obj.has("fxStyle")) obj.put("fxStyle", "mix")
        if (!obj.has("auraGlow")) obj.put("auraGlow", true)
        if (!obj.has("touchTrail")) obj.put("touchTrail", true)
        return obj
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
        put("musicMode", "off")
        put("musicVolume", 0.45)
        put("uiStyle", "hybrid")
        put("fxStyle", "mix")
        put("auraGlow", true)
        put("touchTrail", true)
    }
}
