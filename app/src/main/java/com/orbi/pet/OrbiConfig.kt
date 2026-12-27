package com.orbi.pet

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

object OrbiConfig {
    const val PREFS_NAME = "orbi_prefs_v4"
    const val KEY_CONFIG_JSON = "config_json"
    const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    const val KEY_WEATHER_CACHE_JSON = "weather_cache_json"

    const val LIVE_CLOUD_URL = "https://orbi-studio.prakharbhardwajboss.workers.dev"
    const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/prakharbhardwaj-tech/Orbi-studio/releases/latest"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSettingsJson(context: Context): String = getSettingsObj(context).toString()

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
        ensureDefaults(obj)
        return obj
    }

    private fun ensureDefaults(obj: JSONObject) {
        val defs = defaultJson()
        val keys = defs.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (!obj.has(k)) {
                obj.put(k, defs.get(k))
            }
        }
    }

    fun saveSettingsObj(context: Context, obj: JSONObject) {
        prefs(context).edit().putString(KEY_CONFIG_JSON, obj.toString()).apply()
    }

    fun updateSingleKey(context: Context, key: String, value: Any) {
        val obj = getSettingsObj(context)
        obj.put(key, value)
        saveSettingsObj(context, obj)
    }

    fun getCachedWeatherJson(context: Context): String? =
        prefs(context).getString(KEY_WEATHER_CACHE_JSON, null)

    fun saveCachedWeatherJson(context: Context, json: String) {
        prefs(context).edit().putString(KEY_WEATHER_CACHE_JSON, json).apply()
    }

    fun getPetCategory(petType: String): String = when (petType) {
        "bird", "owl", "parrot", "peacock", "eagle", "penguin" -> "birds"
        "clownfish", "goldfish", "jellyfish", "dolphin" -> "ocean"
        else -> "animals"
    }

    fun defaultJson(): JSONObject = JSONObject().apply {
        put("petCategory", "animals")
        put("petType", "orbi")
        put("worldTheme", "auto")        // auto | city | garden | beach | ocean | temple | classic_orb
        put("classicPreviewAudio", false) // Manual preview-only sound toggle for Orbi Classic (never auto-plays on home screen!)
        put("gender", "neutral")
        put("vibe", "cute")
        put("skin", "natural")
        put("accessory", "auto")
        put("skyMode", "auto")
        put("sizeScale", 1.0)
        put("posY", 0.56)
        put("sleepHour", 23)
        put("wakeHour", 6)
        put("energy", "normal")
        put("showSkyline", true)
        put("musicMode", "off")          // off | auto | rain | lofi | crickets | musicbox
        put("musicVolume", 0.45)
        put("uiStyle", "hybrid")         // hybrid | classic | modern
        put("fxStyle", "mix")            // mix | vector | classic
        put("auraGlow", true)
        put("touchTrail", true)
        put("orbiLimbs", true)           // Cute spring pop-out hands & feet for Orbi!
        put("fullBodyRoam", true)        // Full-body animals/birds roam & walk across screen!
        put("weatherOverride", "live")   // live | sunny | cloudy | rain | storm | snow | fog
        put("seasonOverride", "auto")    // auto | spring | summer | monsoon | winter
        put("autoSummerBeach", true)     // Switch backdrop toward Summer Beach when sunny & hot
        put("autoGardenRoutine", true)   // Visit lush Garden automatically during morning/evening walks
        put("weatherAudioNudge", true)   // Orbi slides aside & points to Rain/Audio toggle pill
        put("cityName", "New Delhi")
        put("cityLat", 28.6139)
        put("cityLon", 77.2090)
        // Daily autonomous life routines & friend meetups
        put("routineOverride", "auto")   // auto | chai_morning | exercise | garden_walk | lunch | play | chai_evening | stroll | relax | sleep
        put("enableMeetups", true)       // Friends occasionally visit for 3s greeting!
        put("ecoMode", "auto")           // auto | eco | balanced | smooth
        // Devotion Temple (Garbhagriha)
        put("templeDeity", "ganesh")
        put("templePhase", "auto")       // auto | darshan | morning | bhog | sandhya | night | shayan
        put("templeEffects", "ask")      // ask | on | off
        put("templeMorning", OrbiTempleScene.DEFAULT_MORNING)
        put("templeNoon", OrbiTempleScene.DEFAULT_NOON)
        put("templeEvening", OrbiTempleScene.DEFAULT_EVENING)
        put("templeShayan", OrbiTempleScene.DEFAULT_SHAYAN)
        put("templeAnswerKey", "")
        put("templeAnswerYes", false)
        put("templePhotoStamp", 0L)
    }
}
