package com.orbi.pet

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Lightweight, zero-overhead thermal, battery, and Android 8–17+ capability manager.
 * Ensures smooth interaction with zero overheating, minimal wakeups, and zero lag
 * even on low-RAM Android 8.0 / 9.0 devices.
 */
object OrbiPerformanceProfile {

    enum class Tier { ECO, BALANCED, SMOOTH }

    @Volatile private var userPref = "auto"
    @Volatile private var isLowRam = false
    @Volatile private var isPreAndroid10 = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    @Volatile private var isPowerSave = false
    @Volatile private var isThermalWarm = false
    @Volatile private var isThermalSevere = false
    @Volatile private var isBatteryLow = false
    @Volatile private var isCharging = false
    @Volatile private var reduceMotion = false
    @Volatile private var lastRefreshMs = 0L

    fun setUserPreference(pref: String) {
        userPref = when (pref) {
            "eco", "balanced", "smooth" -> pref
            else -> "auto"
        }
    }

    fun refreshFromSystem(context: Context?, force: Boolean = false) {
        if (context == null) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && (now - lastRefreshMs) < 15_000L) return
        lastRefreshMs = now

        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            isLowRam = am?.isLowRamDevice == true
        } catch (_: Exception) {
        }

        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null) {
                isPowerSave = pm.isPowerSaveMode
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val thermal = pm.currentThermalStatus
                    isThermalWarm = thermal >= PowerManager.THERMAL_STATUS_MODERATE
                    isThermalSevere = thermal >= PowerManager.THERMAL_STATUS_SEVERE
                }
            }
        } catch (_: Exception) {
        }

        try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            if (bm != null) {
                val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                isCharging = bm.isCharging
                isBatteryLow = !isCharging && pct in 1..20
            }
        } catch (_: Exception) {
        }

        try {
            val animScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            reduceMotion = animScale <= 0.05f
        } catch (_: Exception) {
        }
    }

    fun updatePowerSaveFlag(powerSave: Boolean) {
        isPowerSave = powerSave
    }

    fun updateBatteryState(levelPct: Int, charging: Boolean) {
        isCharging = charging
        isBatteryLow = !charging && levelPct in 1..20
    }

    fun currentTier(): Tier {
        if (userPref == "eco") return Tier.ECO
        if (userPref == "smooth" && !isThermalSevere && !isPowerSave) return Tier.SMOOTH
        if (userPref == "balanced" && !isThermalSevere && !isPowerSave) return Tier.BALANCED

        return when {
            isThermalSevere || isPowerSave || isLowRam || isBatteryLow || isThermalWarm -> Tier.ECO
            isPreAndroid10 -> Tier.ECO
            isCharging && !reduceMotion -> Tier.BALANCED
            else -> Tier.BALANCED
        }
    }

    fun isEco(): Boolean = currentTier() == Tier.ECO

    fun isReducedMotion(): Boolean = reduceMotion

    fun maxWorldBitmapWidth(): Int = when (currentTier()) {
        Tier.ECO -> 640
        Tier.BALANCED -> 900
        Tier.SMOOTH -> 1080
    }

    fun maxParticlesToDraw(): Int = when (currentTier()) {
        Tier.ECO -> 16
        Tier.BALANCED -> 36
        Tier.SMOOTH -> 48
    }

    fun maxTemplePetalsToDraw(): Int = when (currentTier()) {
        Tier.ECO -> 24
        Tier.BALANCED -> 50
        Tier.SMOOTH -> 70
    }

    fun maxStarsToDraw(): Int = when (currentTier()) {
        Tier.ECO -> 24
        Tier.BALANCED -> 44
        Tier.SMOOTH -> 58
    }

    fun maxBubblesToDraw(): Int = when (currentTier()) {
        Tier.ECO -> 6
        Tier.BALANCED -> 10
        Tier.SMOOTH -> 13
    }

    fun maxRainDropsToDraw(): Int = when (currentTier()) {
        Tier.ECO -> 18
        Tier.BALANCED -> 30
        Tier.SMOOTH -> 36
    }

    fun maxSnowFlakesToDraw(): Int = when (currentTier()) {
        Tier.ECO -> 16
        Tier.BALANCED -> 26
        Tier.SMOOTH -> 32
    }

    /** Returns desired frame interval in ms (0 = native Choreographer VSync during interaction). */
    fun frameIntervalMs(active: Boolean, sleeping: Boolean, subtleAmbient: Boolean): Long {
        if (reduceMotion) {
            return if (active) 33L else 250L
        }
        return when (currentTier()) {
            Tier.ECO -> when {
                sleeping -> 160L   // ~6 FPS — practically 0% CPU
                active -> 33L      // crisp 30 FPS on touch/aarti
                subtleAmbient -> 55L // ~18 FPS
                else -> 66L        // ~15 FPS cool idle
            }
            Tier.BALANCED -> when {
                sleeping -> 100L   // ~10 FPS calm sleep
                active -> 16L      // silky ~60 FPS cap (prevents 120Hz battery drain!)
                subtleAmbient -> 33L // ~30 FPS
                else -> 38L        // ~26 FPS ultra-cool idle
            }
            Tier.SMOOTH -> when {
                sleeping -> 66L    // ~15 FPS
                active -> 0L       // full native VSync
                subtleAmbient -> 22L // ~45 FPS
                else -> 28L        // ~35 FPS
            }
        }
    }

    fun tierLabel(): String = when (currentTier()) {
        Tier.ECO -> if (isThermalSevere || isThermalWarm) "Eco (Cool Guard)" else "Eco Saver"
        Tier.BALANCED -> "Balanced Cool"
        Tier.SMOOTH -> "Smooth Max"
    }

    fun androidCompatSummary(): String {
        val sdk = Build.VERSION.SDK_INT
        val name = when {
            sdk >= 37 -> "Android 17+"
            sdk == 36 -> "Android 16"
            sdk == 35 -> "Android 15"
            sdk == 34 -> "Android 14"
            sdk == 33 -> "Android 13"
            sdk >= 31 -> "Android 12"
            sdk == 30 -> "Android 11"
            sdk == 29 -> "Android 10"
            sdk == 28 -> "Android 9"
            sdk >= 26 -> "Android 8"
            else -> "API $sdk"
        }
        return "$name • ${tierLabel()}"
    }
}
