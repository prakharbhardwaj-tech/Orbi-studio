package com.orbi.pet

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

object OrbiWeatherEngine {

    data class WeatherState(
        val condition: String,      // sunny | cloudy | rain | storm | snow | fog
        val tempC: Float,
        val isDay: Boolean,
        val windKmh: Float,
        val season: String,         // spring | summer | monsoon | winter
        val cityLabel: String,
        val updatedAtMs: Long,
        val isLiveFetch: Boolean
    )

    data class CityResult(
        val name: String,
        val region: String,
        val country: String,
        val lat: Double,
        val lon: Double
    ) {
        fun displayLabel(): String {
            val parts = listOf(name, region, country).filter { it.isNotBlank() }
            return parts.joinToString(", ")
        }
    }

    private const val REFRESH_INTERVAL_MS = 45L * 60L * 1000L // 45 mins to save battery & heat
    private val inFlight = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun loadCachedState(context: Context): WeatherState {
        val cfg = OrbiConfig.getSettingsObj(context)
        val cityFallback = cfg.optString("cityName", "New Delhi")
        val raw = OrbiConfig.getCachedWeatherJson(context)
        if (!raw.isNullOrBlank()) {
            try {
                val obj = JSONObject(raw)
                return WeatherState(
                    condition = obj.optString("condition", "sunny"),
                    tempC = obj.optDouble("tempC", 26.0).toFloat(),
                    isDay = obj.optBoolean("isDay", isLocalDaytime()),
                    windKmh = obj.optDouble("windKmh", 8.0).toFloat(),
                    season = obj.optString("season", resolveAutoSeason(26f, "sunny")),
                    cityLabel = obj.optString("cityLabel", cityFallback),
                    updatedAtMs = obj.optLong("updatedAtMs", 0L),
                    isLiveFetch = obj.optBoolean("isLiveFetch", false)
                )
            } catch (_: Exception) {
            }
        }
        val autoSeason = resolveAutoSeason(24f, "sunny")
        return WeatherState(
            condition = "sunny",
            tempC = 24f,
            isDay = isLocalDaytime(),
            windKmh = 6f,
            season = autoSeason,
            cityLabel = cityFallback,
            updatedAtMs = 0L,
            isLiveFetch = false
        )
    }

    fun isLocalDaytime(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return h in 6..18
    }

    fun resolveAutoSeason(tempC: Float, condition: String): String {
        val month = Calendar.getInstance().get(Calendar.MONTH) // 0=Jan .. 11=Dec
        return when {
            condition == "snow" || tempC <= 13f || month == 11 || month == 0 || month == 1 -> "winter"
            condition == "rain" || condition == "storm" || month in 6..8 -> "monsoon"
            month in 2..3 -> "spring"
            else -> "summer"
        }
    }

    fun mapWmoCodeToCondition(code: Int): String = when (code) {
        0, 1 -> "sunny"
        2, 3 -> "cloudy"
        45, 48 -> "fog"
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "rain"
        71, 73, 75, 77, 85, 86 -> "snow"
        95, 96, 99 -> "storm"
        else -> "cloudy"
    }

    fun recommendedMusicForWeather(condition: String, season: String, isNight: Boolean): String = when (condition) {
        "rain", "storm" -> "rain"
        "snow" -> "lofi"
        "fog" -> "lofi"
        else -> when {
            isNight -> "crickets"
            season == "spring" -> "musicbox"
            else -> "lofi"
        }
    }

    fun conditionLabel(condition: String): String = when (condition) {
        "sunny" -> "Clear / Sunny"
        "cloudy" -> "Cloudy"
        "rain" -> "Rain"
        "storm" -> "Thunderstorm"
        "snow" -> "Snowfall"
        "fog" -> "Fog / Mist"
        else -> "Clear"
    }

    fun conditionEmoji(condition: String): String = when (condition) {
        "sunny" -> "☀️"
        "cloudy" -> "☁️"
        "rain" -> "🌧️"
        "storm" -> "⛈️"
        "snow" -> "❄️"
        "fog" -> "🌫️"
        else -> "☀️"
    }

    fun seasonLabel(season: String): String = when (season) {
        "spring" -> "Spring 🌸"
        "summer" -> "Summer ☀️"
        "monsoon" -> "Monsoon 🌧️"
        "winter" -> "Winter ❄️"
        else -> "Auto"
    }

    fun maybeRefresh(
        context: Context,
        force: Boolean = false,
        onComplete: ((WeatherState?) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        val cached = loadCachedState(appCtx)
        val now = System.currentTimeMillis()
        if (!force && cached.isLiveFetch && (now - cached.updatedAtMs) < REFRESH_INTERVAL_MS) {
            onComplete?.invoke(cached)
            return
        }
        if (!inFlight.compareAndSet(false, true)) return

        val cfg = OrbiConfig.getSettingsObj(appCtx)
        val lat = cfg.optDouble("cityLat", 28.6139)
        val lon = cfg.optDouble("cityLon", 77.2090)
        val cityLabel = cfg.optString("cityName", "New Delhi")

        Thread {
            try {
                val urlStr =
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,weather_code,is_day,wind_speed_10m&timezone=auto"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    mainHandler.post { onComplete?.invoke(null) }
                    return@Thread
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val root = JSONObject(body)
                val current = root.getJSONObject("current")
                val temp = current.optDouble("temperature_2m", 25.0).toFloat()
                val wmo = current.optInt("weather_code", 0)
                val isDay = current.optInt("is_day", if (isLocalDaytime()) 1 else 0) == 1
                val wind = current.optDouble("wind_speed_10m", 6.0).toFloat()
                val cond = mapWmoCodeToCondition(wmo)
                val season = resolveAutoSeason(temp, cond)

                val state = WeatherState(
                    condition = cond,
                    tempC = temp,
                    isDay = isDay,
                    windKmh = wind,
                    season = season,
                    cityLabel = cityLabel,
                    updatedAtMs = System.currentTimeMillis(),
                    isLiveFetch = true
                )
                val cacheObj = JSONObject().apply {
                    put("condition", state.condition)
                    put("tempC", state.tempC.toDouble())
                    put("isDay", state.isDay)
                    put("windKmh", state.windKmh.toDouble())
                    put("season", state.season)
                    put("cityLabel", state.cityLabel)
                    put("updatedAtMs", state.updatedAtMs)
                    put("isLiveFetch", true)
                }
                OrbiConfig.saveCachedWeatherJson(appCtx, cacheObj.toString())
                mainHandler.post { onComplete?.invoke(state) }
            } catch (_: Exception) {
                mainHandler.post { onComplete?.invoke(null) }
            } finally {
                inFlight.set(false)
            }
        }.start()
    }

    fun searchCity(
        query: String,
        onResult: (List<CityResult>) -> Unit
    ) {
        val clean = query.trim()
        if (clean.length < 2) {
            onResult(emptyList())
            return
        }
        Thread {
            val results = mutableListOf<CityResult>()
            try {
                val enc = URLEncoder.encode(clean, "UTF-8")
                val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=6&language=en&format=json"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    requestMethod = "GET"
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val root = JSONObject(body)
                    val arr = root.optJSONArray("results")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            results.add(
                                CityResult(
                                    name = item.optString("name", clean),
                                    region = item.optString("admin1", ""),
                                    country = item.optString("country", ""),
                                    lat = item.optDouble("latitude", 0.0),
                                    lon = item.optDouble("longitude", 0.0)
                                )
                            )
                        }
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
            }
            mainHandler.post { onResult(results) }
        }.start()
    }
}
