package com.orbi.pet

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class OrbiRenderer(private val audioEngine: OrbiAudioEngine) {

    private data class Star(
        val x: Float,
        val y: Float,
        val r: Float,
        val phase: Float,
        val speed: Float,
        val isCross: Boolean
    )

    private class Bubble(
        var x: Float,
        var y: Float,
        var r: Float,
        val speed: Float,
        val swayAmp: Float,
        val swayFreq: Float,
        val phase: Float,
        val alpha: Float,
        var popCooldown: Float = 0f
    )

    private class RainDrop(
        var x: Float,
        var y: Float,
        val len: Float,
        val speed: Float
    )

    private class SnowFlake(
        var x: Float,
        var y: Float,
        val r: Float,
        val speed: Float,
        val swayAmp: Float,
        val phase: Float
    )

    private class SkyMote(
        var x: Float,
        var y: Float,
        val size: Float,
        val speedX: Float,
        val speedY: Float,
        val phase: Float,
        val angle: Float
    )

    private data class Cloud(
        val x: Float,
        val y: Float,
        val scale: Float,
        val speed: Float
    )

    private class VectorParticle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var life = 0f
        var decay = 1f
        var size = 14f
        var rot = 0f
        var rotSpeed = 0f
        var color = Color.WHITE
        var kind = KIND_SPARKLE
        var emoji = "✨"
    }

    private class TouchRipple {
        var active = false
        var x = 0f
        var y = 0f
        var life = 0f
        var maxRadius = 120f
        var color = 0xFFFFD43B.toInt()
        var isDouble = false
    }

    companion object {
        private const val KIND_SPARKLE = 0
        private const val KIND_HEART = 1
        private const val KIND_DOT = 2
        private const val KIND_ZZZ = 3
        private const val KIND_EMOJI = 4
        private const val KIND_TRAIL = 5
    }

    private val worldCache = OrbiWorldCache()
    private val creatureRenderer = OrbiCreatureRenderer()

    // Callback fired when user taps the live Weather-Music Nudge Pill directly on wallpaper/preview
    var onMusicPillActivated: ((newMode: String) -> Unit)? = null

    // Config state
    @Volatile private var petType = "orbi"
    @Volatile private var worldTheme = "auto"
    @Volatile private var gender = "neutral"
    @Volatile private var vibe = "cute"
    @Volatile private var skin = "natural"
    @Volatile private var accessory = "auto"
    @Volatile private var skyMode = "auto"
    @Volatile private var sizeScale = 1.0f
    @Volatile private var posY = 0.56f
    @Volatile private var sleepHour = 23
    @Volatile private var wakeHour = 6
    @Volatile private var energy = "normal"
    @Volatile private var showSkyline = true
    @Volatile private var musicMode = "off"
    @Volatile private var musicVolume = 0.45f
    @Volatile private var uiStyle = "hybrid"
    @Volatile private var fxStyle = "mix"
    @Volatile private var auraGlow = true
    @Volatile private var touchTrail = true
    @Volatile private var orbiLimbs = true
    @Volatile private var fullBodyRoam = true
    @Volatile private var weatherOverride = "live"
    @Volatile private var seasonOverride = "auto"
    @Volatile private var autoSummerBeach = true
    @Volatile private var weatherAudioNudge = true

    // Live cached weather state
    @Volatile private var liveWeather = OrbiWeatherEngine.WeatherState(
        condition = "sunny",
        tempC = 25f,
        isDay = true,
        windKmh = 6f,
        season = OrbiWeatherEngine.resolveAutoSeason(25f, "sunny"),
        cityLabel = "New Delhi",
        updatedAtMs = 0L,
        isLiveFetch = false
    )

    // Motion & parallax state
    private var widthPx = 0f
    private var heightPx = 0f
    private var orbiX = 0f
    private var orbiY = 0f
    private var orbiVy = 0f
    private var orbiR = 110f
    private var squashX = 1f
    private var squashY = 1f
    private var tiltDeg = 0f
    private var targetTiltDeg = 0f
    private var lookX = 0f
    private var lookY = 0f
    private var targetLookX = 0f
    private var targetLookY = 0f
    private var lookHoldTimer = 0f
    private var blinkTimer = 2.4f
    private var isBlinking = false
    private var mood = "idle"
    private var moodTimer = 0f
    private var actionTimer = 3.2f
    private var spinTimer = 0f
    private var spinTotal = 0.68f
    private var wakeOverrideTimer = 0f
    private var previewSleepTimer = 0f
    private var pettingEnergy = 0f
    private var trailCooldown = 0f
    private var rubHeartCooldown = 0f
    private var lastActivityElapsedMs = 0L

    // Roaming full-body state
    private var roamX = 0.5f          // normalized 0.22..0.78
    private var roamTargetX = 0.5f
    private var roamPauseTimer = 2.8f
    private var facing = 1f
    private var walkPhase = 0f
    private var walkSpeedNorm = 0f
    private var limbExtend = 0.25f

    // Parallax horizontal camera offset (-1..+1)
    private var parallaxX = 0f
    private var targetParallaxX = 0f

    // Weather-Music Nudge Pill state (character slides aside & points at it!)
    private var nudgeRect = RectF()
    private var nudgeVisible = false
    private var nudgeTimer = 0f
    private var nudgeDismissedForKey = ""
    private var nudgeSuggestedMode = "rain"
    private var nudgeLabel = "🌧 Play Rain?"

    // Storm lightning flash state
    private var lightningTimer = 6.5f
    private var lightningFlash = 0f

    private var lastFrameNanos = 0L
    private var isVisible = true
    private var isPointerDown = false
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var lastTapMs = 0L

    private val rng = Random(SystemClock.elapsedRealtime())

    // Fixed zero-GC pools
    private val stars = Array(64) { i ->
        Star(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.62f,
            r = if (i % 7 == 0) 2.6f + rng.nextFloat() * 1.4f else 1.1f + rng.nextFloat() * 1.7f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            speed = 1.1f + rng.nextFloat() * 2.4f,
            isCross = (i % 7 == 0)
        )
    }

    private val bubbles = Array(15) {
        Bubble(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            r = 16f + rng.nextFloat() * 24f,
            speed = 0.025f + rng.nextFloat() * 0.032f,
            swayAmp = 0.012f + rng.nextFloat() * 0.018f,
            swayFreq = 0.6f + rng.nextFloat() * 0.8f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            alpha = 0.16f + rng.nextFloat() * 0.18f
        )
    }

    private val rainDrops = Array(42) {
        RainDrop(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            len = 20f + rng.nextFloat() * 26f,
            speed = 1.05f + rng.nextFloat() * 0.65f
        )
    }

    private val snowFlakes = Array(38) {
        SnowFlake(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            r = 2.6f + rng.nextFloat() * 4.4f,
            speed = 0.06f + rng.nextFloat() * 0.08f,
            swayAmp = 0.016f + rng.nextFloat() * 0.022f,
            phase = rng.nextFloat() * (2f * PI.toFloat())
        )
    }

    private val skyMotes = Array(24) {
        SkyMote(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.82f,
            size = 3.5f + rng.nextFloat() * 6.0f,
            speedX = (rng.nextFloat() - 0.35f) * 0.035f,
            speedY = 0.015f + rng.nextFloat() * 0.024f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            angle = rng.nextFloat() * 360f
        )
    }

    private val clouds = Array(5) { i ->
        Cloud(
            x = (i / 5f) + rng.nextFloat() * 0.14f,
            y = 0.10f + (i % 3) * 0.08f,
            scale = 0.80f + rng.nextFloat() * 0.50f,
            speed = 0.006f + rng.nextFloat() * 0.006f
        )
    }

    private val particlePool = Array(64) { VectorParticle() }
    private val ripplePool = Array(6) { TouchRipple() }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val tempPath = Path()
    private val tempRect = RectF()
    private val dstRect = RectF()

    private var cachedSkyKey = ""
    private var cachedSkyH = -1f
    private var cachedSkyShader: LinearGradient? = null
    private var cachedAuroraH = -1f
    private var cachedAuroraGrad1: LinearGradient? = null
    private var cachedAuroraGrad2: LinearGradient? = null
    private var cachedAuroraGrad3: LinearGradient? = null

    private val moonHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x70E8F1FF, 0x26A8C5F0, 0x00A8C5F0),
        floatArrayOf(0.28f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonClassicHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x88FFF9D6.toInt(), 0x33FFE8A3, 0x00FFE8A3),
        floatArrayOf(0.24f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonHybridBodyShader = RadialGradient(
        -12f, -14f, 62f,
        intArrayOf(0xFFFFFDF0.toInt(), 0xFFF7F2DF.toInt(), 0xFFCFD6E4.toInt()),
        floatArrayOf(0.08f, 0.60f, 1f),
        Shader.TileMode.CLAMP
    )
    private val sunHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x90FFEC99.toInt(), 0x36FFD166, 0x00FFD166),
        floatArrayOf(0.22f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bubbleFillShader = RadialGradient(
        -28f, -32f, 120f,
        intArrayOf(0x5AFFFFFF, 0x1AE0F2FE, 0x2EBAE6FD),
        floatArrayOf(0f, 0.68f, 1f),
        Shader.TileMode.CLAMP
    )

    fun applyConfigJson(rawJson: String) {
        try {
            val obj = JSONObject(rawJson)
            petType = obj.optString("petType", "orbi")
            worldTheme = obj.optString("worldTheme", "auto")
            gender = obj.optString("gender", "neutral")
            vibe = obj.optString("vibe", "cute")
            skin = obj.optString("skin", "natural")
            accessory = obj.optString("accessory", "auto")
            skyMode = obj.optString("skyMode", "auto")
            sizeScale = obj.optDouble("sizeScale", 1.0).toFloat().coerceIn(0.65f, 1.45f)
            posY = obj.optDouble("posY", 0.56).toFloat().coerceIn(0.30f, 0.78f)
            sleepHour = obj.optInt("sleepHour", 23).coerceIn(0, 23)
            wakeHour = obj.optInt("wakeHour", 6).coerceIn(0, 23)
            val prevEnergy = energy
            energy = obj.optString("energy", "normal")
            if (energy != prevEnergy) actionTimer = 0.2f
            showSkyline = obj.optBoolean("showSkyline", true)
            musicMode = obj.optString("musicMode", "off")
            musicVolume = obj.optDouble("musicVolume", 0.45).toFloat()
            uiStyle = obj.optString("uiStyle", "hybrid")
            fxStyle = obj.optString("fxStyle", "mix")
            auraGlow = obj.optBoolean("auraGlow", true)
            touchTrail = obj.optBoolean("touchTrail", true)
            orbiLimbs = obj.optBoolean("orbiLimbs", true)
            fullBodyRoam = obj.optBoolean("fullBodyRoam", true)
            val prevWeatherOv = weatherOverride
            weatherOverride = obj.optString("weatherOverride", "live")
            if (prevWeatherOv != weatherOverride) {
                nudgeDismissedForKey = ""
                nudgeTimer = 0f
            }
            seasonOverride = obj.optString("seasonOverride", "auto")
            autoSummerBeach = obj.optBoolean("autoSummerBeach", true)
            weatherAudioNudge = obj.optBoolean("weatherAudioNudge", true)

            syncResolvedAudio()
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
        } catch (_: Exception) {
        }
    }

    fun applyWeatherState(state: OrbiWeatherEngine.WeatherState) {
        val prevCond = liveWeather.condition
        liveWeather = state
        if (prevCond != state.condition) {
            nudgeDismissedForKey = ""
            nudgeTimer = 0f
        }
        syncResolvedAudio()
    }

    private fun resolveEffectiveWeather(): String =
        if (weatherOverride == "live") liveWeather.condition else weatherOverride

    private fun resolveEffectiveSeason(): String =
        if (seasonOverride == "auto") liveWeather.season else seasonOverride

    private fun resolveWorldKey(weather: String, season: String): String {
        if (creatureRenderer.isFish(petType)) return "ocean"
        return when (worldTheme) {
            "ocean" -> "ocean"
            "beach" -> "beach"
            "city" -> "city"
            else -> {
                if (autoSummerBeach && season == "summer" && (weather == "sunny" || weather == "cloudy")) {
                    "beach"
                } else {
                    "city"
                }
            }
        }
    }

    private fun resolveSkyKey(worldKey: String): String {
        if (worldKey == "ocean") return "ocean"
        if (skyMode != "auto") return skyMode
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            h in 5..7 -> "sunrise"
            h in 8..16 -> "day"
            h in 17..19 -> "sunset"
            else -> "night"
        }
    }

    private fun syncResolvedAudio() {
        val targetMode = if (musicMode == "auto") {
            val w = resolveEffectiveWeather()
            val s = resolveEffectiveSeason()
            val sky = resolveSkyKey(resolveWorldKey(w, s))
            OrbiWeatherEngine.recommendedMusicForWeather(w, s, sky == "night")
        } else {
            musicMode
        }
        audioEngine.syncAmbient(targetMode, musicVolume, isVisible)
    }

    fun setVisible(visible: Boolean) {
        isVisible = visible
        isPointerDown = false
        if (visible) {
            lastFrameNanos = System.nanoTime()
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            syncResolvedAudio()
        } else {
            audioEngine.stopAmbient()
        }
    }

    fun onSurfaceSizeChanged(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        widthPx = w
        heightPx = h
        if (orbiX <= 0f) orbiX = w * 0.5f
        orbiY = h * posY
        cachedSkyH = -1f
        cachedAuroraH = -1f
    }

    /**
     * Thermal-Aware Adaptive FPS target:
     * - Returns 0L (full native VSync 60-120Hz+) during interaction, spin, jumps, or storms.
     * - Returns 33L (~30 FPS) when calm idle to keep battery cool & launcher zero-lag.
     * - Returns 50L (~20 FPS) when sleeping.
     */
    fun getTargetFrameIntervalMs(): Long {
        if (isCurrentlySleeping() && spinTimer <= 0f && abs(orbiVy) < 1f) {
            return 50L
        }
        val activeRecently = (SystemClock.elapsedRealtime() - lastActivityElapsedMs) < 3500L
        if (isPointerDown || activeRecently || spinTimer > 0f || abs(orbiVy) > 5f ||
            lightningFlash > 0.05f || nudgeVisible || walkSpeedNorm > 0.25f) {
            return 0L
        }
        val w = resolveEffectiveWeather()
        if (w == "rain" || w == "storm") return 16L // crisp ~60 FPS rain without overheating
        return 33L
    }

    fun triggerDemoTrick() {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        previewSleepTimer = 0f
        spinTimer = spinTotal
        orbiVy = -380f
        squashX = 0.80f
        squashY = 1.24f
        limbExtend = 1f
        val moods = arrayOf("happy", "love", "wink", "silly")
        setMood(moods[rng.nextInt(moods.size)], 2.6f)
        val pal = creatureRenderer.resolvePalette(petType, skin)
        emitTapFx(orbiX, orbiY, pal.light, isDouble = true, isLove = false)
    }

    fun triggerQuickMood(action: String) {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        val pal = creatureRenderer.resolvePalette(petType, skin)
        when (action) {
            "flip" -> triggerDemoTrick()
            "sleep" -> {
                if (previewSleepTimer > 0f) {
                    previewSleepTimer = 0f
                    setMood("surprised", 1.8f)
                    orbiVy = -220f
                    squashX = 1.18f
                    squashY = 0.84f
                    spawnRipple(orbiX, orbiY, pal.light, false)
                } else {
                    previewSleepTimer = 14f
                    setMood("idle", 0.1f)
                    spawnBurst(orbiX + orbiR * 0.4f, orbiY - orbiR * 0.6f, KIND_ZZZ, 0xFFE0E7FF.toInt(), 2)
                }
            }
            "love" -> {
                previewSleepTimer = 0f
                setMood("love", 2.8f)
                orbiVy = -245f
                squashX = 1.16f
                squashY = 0.86f
                limbExtend = 1f
                emitTapFx(orbiX, orbiY, 0xFFFF5C8A.toInt(), isDouble = false, isLove = true)
            }
            else -> {
                previewSleepTimer = 0f
                setMood("happy", 2.6f)
                orbiVy = -270f
                squashX = 1.18f
                squashY = 0.82f
                limbExtend = 1f
                emitTapFx(orbiX, orbiY, pal.light, isDouble = false, isLove = false)
            }
        }
    }

    fun onPointerDown(x: Float, y: Float) {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        isPointerDown = true
        lastPointerX = x
        lastPointerY = y

        // 1. Check live Weather-Music Nudge Pill tap FIRST!
        if (nudgeVisible && nudgeRect.contains(x, y)) {
            musicMode = nudgeSuggestedMode
            nudgeVisible = false
            nudgeDismissedForKey = resolveEffectiveWeather()
            setMood("happy", 2.6f)
            orbiVy = -230f
            limbExtend = 1f
            spawnRipple(nudgeRect.centerX(), nudgeRect.centerY(), 0xFF38BDF8.toInt(), true)
            spawnBurst(nudgeRect.centerX(), nudgeRect.centerY(), KIND_SPARKLE, 0xFFBAE6FD.toInt(), 8)
            syncResolvedAudio()
            onMusicPillActivated?.invoke(musicMode)
            return
        }

        // 2. Check Interactive Popping Bubbles!
        val W = max(1f, widthPx)
        val H = max(1f, heightPx)
        val tNow = (System.nanoTime() / 1_000_000_000.0).toFloat()
        for (b in bubbles) {
            if (b.popCooldown > 0f) continue
            val bx = (b.x + sin(tNow * b.swayFreq + b.phase) * b.swayAmp) * W
            val by = b.y * H
            if (hypot(x - bx, y - by) <= b.r * 1.48f) {
                b.popCooldown = 3.2f + rng.nextFloat() * 3.0f
                b.y = 1.12f
                b.x = rng.nextFloat()
                spawnRipple(bx, by, 0xFFA5F3FC.toInt(), false)
                spawnBurst(bx, by, KIND_DOT, 0xFFE0F2FE.toInt(), 10)
                spawnBurst(bx, by, KIND_SPARKLE, 0xFFFFFFFF.toInt(), 4)
                lookAtPoint(bx, by, 1.2f)
                setMood("happy", 1.2f)
                return
            }
        }

        // 3. Otherwise interact with companion directly!
        lookAtPoint(x, y, 2.2f)
        targetTiltDeg = ((x - orbiX) / max(150f, widthPx * 0.5f)).coerceIn(-1f, 1f) * 9f
        targetParallaxX = ((x / W) - 0.5f) * 2f

        val pal = creatureRenderer.resolvePalette(petType, skin)
        if (previewSleepTimer > 0f || (isSleepSchedule() && wakeOverrideTimer <= 0f)) {
            previewSleepTimer = 0f
            wakeOverrideTimer = 18f
            setMood("surprised", 1.9f)
            orbiVy = -240f
            squashX = 1.20f
            squashY = 0.80f
            spawnRipple(x, y, 0xFFA5B4FC.toInt(), false)
            spawnEmojiBurst(orbiX, orbiY - orbiR * 0.55f, "💤", 2)
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs < 330L) {
            spinTimer = spinTotal
            orbiVy = -410f
            squashX = 0.80f
            squashY = 1.24f
            limbExtend = 1f
            setMood("happy", 2.7f)
            emitTapFx(x, y, 0xFFFFD43B.toInt(), isDouble = true, isLove = false)
        } else {
            val moods = arrayOf("happy", "love", "surprised", "wink", "silly")
            val pick = moods[rng.nextInt(moods.size)]
            setMood(pick, 2.3f)
            orbiVy = -265f * getEnergyMultiplier()
            squashX = 1.22f
            squashY = 0.78f
            limbExtend = 1f
            val rColor = if (pick == "love") 0xFFFF5C8A.toInt() else pal.light
            emitTapFx(x, y, rColor, isDouble = false, isLove = (pick == "love"))
        }
        lastTapMs = now
    }

    fun onPointerMove(x: Float, y: Float) {
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        lookAtPoint(x, y, 1.5f)
        if (widthPx > 0f) {
            targetParallaxX = ((x / widthPx) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
        }
        if (!isPointerDown) return
        val dist = hypot(x - lastPointerX, y - lastPointerY)
        if (dist > 8f) {
            pettingEnergy += dist * 0.018f
            targetTiltDeg = ((x - orbiX) / max(150f, widthPx * 0.5f)).coerceIn(-1f, 1f) * 8f
            if (touchTrail && trailCooldown <= 0f) {
                spawnTrailOrb(x, y, creatureRenderer.resolvePalette(petType, skin).light)
                trailCooldown = 0.025f
            }
            if (rubHeartCooldown <= 0f) {
                spawnBurst(x, y - 6f, KIND_DOT, 0xFFFFC2D4.toInt(), 1)
                rubHeartCooldown = 0.08f
            }
            if (pettingEnergy > 1.15f) {
                pettingEnergy = 0f
                setMood("love", 2.1f)
                squashX = 1.07f
                squashY = 0.94f
                limbExtend = 1f
                when (fxStyle) {
                    "classic" -> spawnEmojiBurst(x, y - 16f, "❤️", 3)
                    "mix" -> {
                        spawnBurst(x, y - 16f, KIND_HEART, 0xFFFF4D79.toInt(), 2)
                        spawnEmojiBurst(x, y - 16f, "❤️", 1)
                    }
                    else -> spawnBurst(x, y - 16f, KIND_HEART, 0xFFFF4D79.toInt(), 3)
                }
            }
        }
        lastPointerX = x
        lastPointerY = y
    }

    fun onPointerUp() {
        isPointerDown = false
        targetTiltDeg = 0f
    }

    private fun damp(a: Float, b: Float, lambda: Float, dt: Float): Float =
        a + (b - a) * (1f - exp(-lambda * dt))

    private fun isSleepSchedule(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (sleepHour == wakeHour) return false
        return if (sleepHour > wakeHour) h >= sleepHour || h < wakeHour else h in sleepHour until wakeHour
    }

    private fun isCurrentlySleeping(): Boolean =
        previewSleepTimer > 0f || (isSleepSchedule() && wakeOverrideTimer <= 0f)

    private fun getEnergyMultiplier(): Float = when (energy) {
        "chill" -> 0.55f
        "hyper" -> 1.85f
        else -> 1.0f
    }

    private fun setMood(newMood: String, duration: Float) {
        mood = newMood
        moodTimer = duration
    }

    private fun lookAtPoint(px: Float, py: Float, hold: Float) {
        val dx = (px - orbiX) / max(120f, widthPx * 0.45f)
        val dy = (py - orbiY) / max(120f, heightPx * 0.45f)
        targetLookX = dx.coerceIn(-1f, 1f)
        targetLookY = dy.coerceIn(-1f, 1f)
        lookHoldTimer = hold
    }

    private fun emitTapFx(x: Float, y: Float, color: Int, isDouble: Boolean, isLove: Boolean) {
        val pal = creatureRenderer.resolvePalette(petType, skin)
        when (fxStyle) {
            "classic" -> {
                val em = when { isDouble -> "✨"; isLove -> "❤️"; else -> "⭐" }
                spawnEmojiBurst(x, y, em, if (isDouble) 9 else 6)
            }
            "vector" -> {
                spawnRipple(x, y, color, isDouble)
                spawnBurst(
                    x, y,
                    if (isLove) KIND_HEART else KIND_SPARKLE,
                    if (isLove) 0xFFFF4D79.toInt() else (if (isDouble) 0xFFFFF3A8.toInt() else 0xFFFFE57F.toInt()),
                    if (isDouble) 12 else 7
                )
                spawnBurst(x, y, KIND_DOT, if (isDouble) pal.main else 0xFFFFFFFF.toInt(), if (isDouble) 6 else 4)
            }
            else -> {
                spawnRipple(x, y, color, isDouble)
                spawnBurst(
                    x, y,
                    if (isLove) KIND_HEART else KIND_SPARKLE,
                    if (isLove) 0xFFFF4D79.toInt() else (if (isDouble) 0xFFFFF3A8.toInt() else 0xFFFFE57F.toInt()),
                    if (isDouble) 8 else 5
                )
                spawnBurst(x, y, KIND_DOT, if (isDouble) pal.main else 0xFFFFFFFF.toInt(), 4)
                val em = when { isDouble -> "✨"; isLove -> "❤️"; else -> "⭐" }
                spawnEmojiBurst(x, y, em, if (isDouble) 4 else 2)
            }
        }
    }

    private fun spawnRipple(x: Float, y: Float, color: Int, isDouble: Boolean) {
        for (rip in ripplePool) {
            if (!rip.active) {
                rip.active = true; rip.x = x; rip.y = y; rip.life = 1f
                rip.maxRadius = if (isDouble) min(widthPx, heightPx) * 0.34f else min(widthPx, heightPx) * 0.22f
                rip.color = color; rip.isDouble = isDouble
                return
            }
        }
        val rip = ripplePool[0]
        rip.active = true; rip.x = x; rip.y = y; rip.life = 1f
        rip.maxRadius = if (isDouble) min(widthPx, heightPx) * 0.34f else min(widthPx, heightPx) * 0.22f
        rip.color = color; rip.isDouble = isDouble
    }

    private fun spawnBurst(x: Float, y: Float, kind: Int, color: Int, count: Int) {
        var spawned = 0
        for (p in particlePool) {
            if (!p.active) {
                val ang = if (kind == KIND_ZZZ) (-PI.toFloat() * 0.35f) + (rng.nextFloat() - 0.5f) * 0.35f
                else (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 2.8f
                val spd = when (kind) { KIND_ZZZ -> 48f + rng.nextFloat() * 22f; KIND_DOT -> 110f + rng.nextFloat() * 190f; else -> 95f + rng.nextFloat() * 175f }
                p.active = true
                p.x = x + (rng.nextFloat() - 0.5f) * 26f
                p.y = y + (rng.nextFloat() - 0.5f) * 20f
                p.vx = cos(ang) * spd
                p.vy = sin(ang) * spd - (if (kind == KIND_ZZZ) 25f else 45f)
                p.life = 1f
                p.decay = when (kind) { KIND_ZZZ -> 0.55f + rng.nextFloat() * 0.2f; KIND_DOT -> 1.15f + rng.nextFloat() * 0.55f; else -> 0.85f + rng.nextFloat() * 0.45f }
                p.size = when (kind) { KIND_HEART -> 13f + rng.nextFloat() * 9f; KIND_SPARKLE -> 10f + rng.nextFloat() * 10f; KIND_ZZZ -> 22f + rng.nextFloat() * 10f; else -> 4.5f + rng.nextFloat() * 4.5f }
                p.rot = rng.nextFloat() * 360f
                p.rotSpeed = (rng.nextFloat() - 0.5f) * 180f
                p.color = color; p.kind = kind
                spawned++
                if (spawned >= count) return
            }
        }
    }

    private fun spawnEmojiBurst(x: Float, y: Float, symbol: String, count: Int) {
        var spawned = 0
        for (p in particlePool) {
            if (!p.active) {
                val ang = (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 2.5f
                val spd = 85f + rng.nextFloat() * 145f
                p.active = true
                p.x = x + (rng.nextFloat() - 0.5f) * 32f
                p.y = y + (rng.nextFloat() - 0.5f) * 20f
                p.vx = cos(ang) * spd; p.vy = sin(ang) * spd - 40f
                p.life = 1f; p.decay = 0.80f + rng.nextFloat() * 0.42f
                p.size = 28f + rng.nextFloat() * 16f
                p.rot = 0f; p.rotSpeed = 0f
                p.color = Color.WHITE; p.kind = KIND_EMOJI; p.emoji = symbol
                spawned++
                if (spawned >= count) return
            }
        }
    }

    private fun spawnTrailOrb(x: Float, y: Float, color: Int) {
        for (p in particlePool) {
            if (!p.active) {
                p.active = true
                p.x = x + (rng.nextFloat() - 0.5f) * 8f
                p.y = y + (rng.nextFloat() - 0.5f) * 8f
                p.vx = (rng.nextFloat() - 0.5f) * 28f; p.vy = -18f - rng.nextFloat() * 24f
                p.life = 0.9f; p.decay = 2.0f + rng.nextFloat() * 0.6f
                p.size = 10f + rng.nextFloat() * 6f
                p.rot = 0f; p.rotSpeed = 0f
                p.color = color; p.kind = KIND_TRAIL
                return
            }
        }
    }

    private fun updateWeatherAudioNudge(weather: String, sleeping: Boolean, dt: Float) {
        val shouldSuggest = weatherAudioNudge && !sleeping && musicMode == "off" &&
            (weather == "rain" || weather == "storm" || weather == "snow")
        if (shouldSuggest && nudgeDismissedForKey != weather) {
            nudgeSuggestedMode = if (weather == "snow") "lofi" else "rain"
            nudgeLabel = when (weather) {
                "rain", "storm" -> "🌧 Play Rain?"
                else -> "❄️ Lo-Fi?"
            }
            nudgeVisible = true
            nudgeTimer += dt
            if (nudgeTimer > 22f) {
                nudgeVisible = false
                nudgeDismissedForKey = weather
            }
        } else {
            nudgeVisible = false
        }
    }

    fun renderFrame(canvas: Canvas, frameTimeNanos: Long) {
        val W = if (widthPx > 0f) widthPx else canvas.width.toFloat()
        val H = if (heightPx > 0f) heightPx else canvas.height.toFloat()
        if (W <= 0f || H <= 0f) return

        if (lastFrameNanos == 0L) lastFrameNanos = frameTimeNanos
        val rawDt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameTimeNanos
        val dt = rawDt.coerceIn(0.001f, 0.055f)
        val t = (frameTimeNanos / 1_000_000_000.0).toFloat()

        if (wakeOverrideTimer > 0f) wakeOverrideTimer = max(0f, wakeOverrideTimer - dt)
        if (previewSleepTimer > 0f) previewSleepTimer = max(0f, previewSleepTimer - dt)
        if (rubHeartCooldown > 0f) rubHeartCooldown = max(0f, rubHeartCooldown - dt)
        if (trailCooldown > 0f) trailCooldown = max(0f, trailCooldown - dt)

        val weather = resolveEffectiveWeather()
        val season = resolveEffectiveSeason()
        val worldKey = resolveWorldKey(weather, season)
        val skyKey = resolveSkyKey(worldKey)
        val sleeping = isCurrentlySleeping()

        // Smooth thunderstorm lightning flash
        if (weather == "storm" && !sleeping) {
            lightningTimer -= dt
            if (lightningTimer <= 0f) {
                lightningFlash = 1f
                lightningTimer = 6.5f + rng.nextFloat() * 7.5f
                orbiVy = -140f
            }
        }
        if (lightningFlash > 0f) lightningFlash = max(0f, lightningFlash - dt * 2.4f)

        // Update weather-audio side-nudge pill
        updateWeatherAudioNudge(weather, sleeping, dt)

        // Smooth gentle idle parallax drift when user isn't dragging
        if (!isPointerDown) {
            targetParallaxX = sin(t * 0.25f) * 0.28f
        }
        parallaxX = damp(parallaxX, targetParallaxX, 3.8f, dt)

        // Companion size & ground position
        val baseSpan = if (W > H) min(W * 0.30f, H * 0.42f) else min(W, H) * 0.46f
        val targetR = baseSpan * (if (sleeping) 0.40f else 0.48f) * sizeScale
        orbiR = damp(orbiR, targetR, 6f, dt)

        // Full-body roaming across screen width (slides left cleanly if Weather Music Pill is visible!)
        val groundY = if (worldKey == "beach") H * 0.84f else if (worldKey == "ocean") H * posY else H * 0.90f
        if (nudgeVisible) {
            roamTargetX = 0.32f
            facing = 1f
        } else if (fullBodyRoam && !sleeping && worldKey != "ocean") {
            roamPauseTimer -= dt * getEnergyMultiplier()
            if (roamPauseTimer <= 0f) {
                roamTargetX = 0.26f + rng.nextFloat() * 0.48f
                roamPauseTimer = 3.6f + rng.nextFloat() * 3.8f
            }
        } else if (worldKey == "ocean" && !sleeping) {
            roamTargetX = 0.5f + sin(t * 0.42f) * 0.22f
            facing = if (cos(t * 0.42f) >= 0f) 1f else -1f
        } else {
            roamTargetX = 0.5f
        }

        val dxRoam = roamTargetX - roamX
        if (abs(dxRoam) > 0.01f && !sleeping) {
            val step = dxRoam.coerceIn(-1f, 1f) * dt * (if (worldKey == "ocean") 0.14f else 0.10f * getEnergyMultiplier())
            if (abs(step) >= abs(dxRoam)) roamX = roamTargetX else roamX += step
            if (worldKey != "ocean") facing = if (dxRoam >= 0f) 1f else -1f
            walkSpeedNorm = damp(walkSpeedNorm, 1f, 7f, dt)
            walkPhase += dt * (if (worldKey == "ocean") 5.5f else 9.5f * getEnergyMultiplier())
        } else {
            walkSpeedNorm = damp(walkSpeedNorm, 0f, 6f, dt)
        }

        // Cute pop-out limbs extend smoothly for ORBI during hops, nudges, moods, or walking!
        val wantLimbs = orbiLimbs && !sleeping &&
            (nudgeVisible || mood != "idle" || spinTimer > 0f || abs(orbiVy) > 15f || walkSpeedNorm > 0.2f)
        limbExtend = damp(limbExtend, if (wantLimbs) 1f else 0.0f, 7f, dt)

        val homeX = W * roamX
        val homeY = if (fullBodyRoam && !sleeping && worldKey != "ocean" && petType != "orbi" && !creatureRenderer.isBird(petType)) {
            groundY - orbiR * 1.12f
        } else {
            H * posY
        }
        val floatFreq = if (sleeping) 1.4f else 2.25f * getEnergyMultiplier()
        val floatAmp = if (sleeping) 4f else if (worldKey == "ocean") 14f else 8f
        val floatOffset = sin(t * floatFreq) * floatAmp + (if (walkSpeedNorm > 0.1f) abs(sin(walkPhase)) * -6f else 0f)

        orbiVy += 1080f * dt
        orbiY += orbiVy * dt
        if (orbiY >= homeY + floatOffset) {
            if (orbiVy > 130f) {
                squashX = 1.18f; squashY = 0.84f
                if (orbiVy > 320f) spawnRipple(orbiX, homeY + orbiR * 0.92f, 0x99FFFFFF.toInt(), false)
            }
            orbiY = homeY + floatOffset
            orbiVy = 0f
        }
        orbiX = damp(orbiX, homeX, 5.5f, dt)
        squashX = damp(squashX, 1f, 9f, dt)
        squashY = damp(squashY, 1f, 9f, dt)
        tiltDeg = damp(tiltDeg, targetTiltDeg, 8f, dt)

        if (spinTimer > 0f) spinTimer = max(0f, spinTimer - dt)
        val spinAngleDeg = if (spinTimer > 0f) {
            val rawP = 1f - (spinTimer / spinTotal)
            val eased = if (rawP < 0.5f) 2f * rawP * rawP else 1f - (-2f * rawP + 2f).let { it * it } / 2f
            eased * 360f
        } else 0f

        if (moodTimer > 0f) {
            moodTimer -= dt
            if (moodTimer <= 0f) mood = "idle"
        }
        if (lookHoldTimer > 0f) lookHoldTimer -= dt
        else {
            targetLookX = damp(targetLookX, if (nudgeVisible) 0.9f else 0f, 2.5f, dt)
            targetLookY = damp(targetLookY, 0f, 2.5f, dt)
        }
        lookX = damp(lookX, targetLookX, 7.5f, dt)
        lookY = damp(lookY, targetLookY, 7.5f, dt)

        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            isBlinking = !isBlinking
            blinkTimer = if (isBlinking) 0.13f else (2.2f + rng.nextFloat() * 3.0f)
        }

        actionTimer -= dt * getEnergyMultiplier()
        if (actionTimer <= 0f) {
            actionTimer = 3.2f + rng.nextFloat() * 3.5f
            if (sleeping) {
                spawnBurst(orbiX + orbiR * 0.4f, orbiY - orbiR * 0.65f, KIND_ZZZ, 0xFFE0E7FF.toInt(), 1)
            } else {
                val roll = rng.nextFloat()
                when {
                    roll < 0.45f -> {
                        targetLookX = (rng.nextFloat() - 0.5f) * 1.5f
                        targetLookY = (rng.nextFloat() - 0.5f) * 1.0f
                        lookHoldTimer = 1.6f
                    }
                    roll < 0.78f -> {
                        val autoMoods = arrayOf("happy", "wink", "love", "silly")
                        setMood(autoMoods[rng.nextInt(autoMoods.size)], 1.9f)
                    }
                    else -> {
                        orbiVy = -205f
                        squashX = 0.89f; squashY = 1.13f
                    }
                }
            }
        }

        // =================== DRAW LAYERS ===================
        drawSkyGradientAndCelestial(canvas, W, H, t, dt, skyKey, worldKey, weather, season)

        // Pre-rendered 3-Layer 3D Parallax Scenery (City / Summer Beach / Ocean Reef)
        if (showSkyline || worldKey != "city") {
            worldCache.ensureWorld(worldKey, skyKey, season, W.toInt(), H.toInt())
            val ov = worldCache.overscanPx
            drawParallaxLayer(canvas, worldCache.farBitmap, W, H, ov, -parallaxX * ov * 0.28f)
            drawParallaxLayer(canvas, worldCache.midBitmap, W, H, ov, -parallaxX * ov * 0.58f)
            drawParallaxLayer(canvas, worldCache.nearBitmap, W, H, ov, -parallaxX * ov * 0.95f)
        }

        // Interactive Popping Bubbles (Animals, Birds, Beach, Ocean!)
        drawBubbles(canvas, W, H, t, dt, skyKey)

        // Ambient Weather Particles behind/around companion
        if (worldKey != "ocean") {
            drawWeatherEffects(canvas, W, H, t, dt, weather, season)
        }

        drawRipples(canvas, dt)

        // Draw 3D Companion
        creatureRenderer.drawCreature(
            canvas,
            OrbiCreatureRenderer.DrawParams(
                petType = petType,
                gender = gender,
                vibe = vibe,
                skin = skin,
                uiStyle = uiStyle,
                accessory = accessory,
                weather = weather,
                season = season,
                orbiLimbsEnabled = orbiLimbs,
                fullBodyRoam = fullBodyRoam,
                auraGlow = auraGlow,
                sleeping = sleeping,
                isBlinking = isBlinking,
                mood = mood,
                lookX = lookX,
                lookY = lookY,
                cx = orbiX,
                cy = orbiY,
                radius = orbiR,
                groundY = groundY,
                squashX = squashX,
                squashY = squashY,
                tiltDeg = tiltDeg,
                spinAngleDeg = spinAngleDeg,
                walkPhase = walkPhase,
                walkSpeedNorm = walkSpeedNorm,
                facing = facing,
                limbExtend = limbExtend,
                pointingSide = if (nudgeVisible) 1 else 0,
                lightningFlash = lightningFlash,
                timeSec = t
            )
        )

        // Draw Floating Weather-Music Toggle Pill when companion points to it!
        if (nudgeVisible) {
            drawWeatherMusicPill(canvas, W, H, t)
        }

        // Subtle lightning sky flash
        if (lightningFlash > 0.02f) {
            fillPaint.color = Color.argb((lightningFlash * 105f).toInt(), 224, 242, 254)
            canvas.drawRect(0f, 0f, W, H, fillPaint)
        }

        drawParticles(canvas, dt)
    }

    private fun drawParallaxLayer(canvas: Canvas, bmp: android.graphics.Bitmap?, W: Float, H: Float, overscan: Float, shiftX: Float) {
        if (bmp == null || bmp.isRecycled) return
        dstRect.set(-overscan + shiftX, 0f, W + overscan + shiftX, H)
        canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
    }

    private fun drawSkyGradientAndCelestial(
        canvas: Canvas,
        W: Float,
        H: Float,
        t: Float,
        dt: Float,
        skyKey: String,
        worldKey: String,
        weather: String,
        season: String
    ) {
        val cacheKey = "$skyKey|$weather"
        if (cachedSkyShader == null || cachedSkyKey != cacheKey || cachedSkyH != H) {
            val cols = when {
                worldKey == "ocean" -> intArrayOf(0xFF0077B6.toInt(), 0xFF023E8A.toInt(), 0xFF03045E.toInt())
                weather == "storm" -> intArrayOf(0xFF0B1120.toInt(), 0xFF1E293B.toInt(), 0xFF334155.toInt())
                weather == "rain" && skyKey == "day" -> intArrayOf(0xFF334155.toInt(), 0xFF475569.toInt(), 0xFF94A3B8.toInt())
                skyKey == "sunrise" -> intArrayOf(0xFFFF7B54.toInt(), 0xFFFFB26B.toInt(), 0xFFFFE5A5.toInt())
                skyKey == "sunset" -> intArrayOf(0xFF2B124C.toInt(), 0xFFB83B5E.toInt(), 0xFFF08A5D.toInt())
                skyKey == "night" -> intArrayOf(0xFF040714.toInt(), 0xFF0B1633.toInt(), 0xFF162850.toInt())
                skyKey == "aurora" -> intArrayOf(0xFF040D14.toInt(), 0xFF0A2E38.toInt(), 0xFF12525E.toInt())
                skyKey == "pastel" -> intArrayOf(0xFFFAD0E4.toInt(), 0xFFE5CCFF.toInt(), 0xFFC8E4FF.toInt())
                else -> intArrayOf(0xFF1A8FE3.toInt(), 0xFF56CCF2.toInt(), 0xFFBEF2FA.toInt())
            }
            cachedSkyShader = LinearGradient(0f, 0f, 0f, H, cols, floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP)
            cachedSkyKey = cacheKey
            cachedSkyH = H
        }

        fillPaint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, W, H, fillPaint)
        fillPaint.shader = null

        if (worldKey == "ocean") return

        when (skyKey) {
            "night" -> {
                // STARS STRICTLY IN NIGHT MODE ONLY
                if (weather != "storm" && weather != "rain") {
                    for (s in stars) {
                        val tw = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * s.speed + s.phase))
                        val sx = s.x * W
                        val sy = s.y * H
                        fillPaint.color = Color.WHITE
                        fillPaint.alpha = (tw * 245f).toInt().coerceIn(0, 255)
                        canvas.drawCircle(sx, sy, s.r, fillPaint)
                        if (s.isCross) {
                            strokePaint.color = Color.WHITE
                            strokePaint.alpha = (tw * 185f).toInt().coerceIn(0, 255)
                            strokePaint.strokeWidth = 1.6f
                            val arm = s.r * 2.8f
                            canvas.drawLine(sx - arm, sy, sx + arm, sy, strokePaint)
                            canvas.drawLine(sx, sy - arm, sx, sy + arm, strokePaint)
                        }
                    }
                    fillPaint.alpha = 255
                    strokePaint.alpha = 255

                    val cycle = (t * 0.12f) % 1f
                    if (cycle < 0.12f) {
                        val sp = cycle / 0.12f
                        val sx = W * (0.86f - sp * 0.56f)
                        val sy = H * (0.08f + sp * 0.20f)
                        strokePaint.color = 0xCCFFFFFF.toInt()
                        strokePaint.strokeWidth = 2.6f
                        canvas.drawLine(sx, sy, sx + 68f, sy - 26f, strokePaint)
                        fillPaint.color = Color.WHITE
                        canvas.drawCircle(sx, sy, 3.2f, fillPaint)
                    }
                }
                drawMoon(canvas, W * 0.78f, H * 0.165f, min(W, H) * 0.068f)
            }

            "aurora" -> {
                if (cachedAuroraH != H || cachedAuroraGrad1 == null) {
                    cachedAuroraH = H
                    cachedAuroraGrad1 = LinearGradient(0f, H * 0.06f, 0f, H * 0.52f, intArrayOf(0x0034D399, 0x5534D399, 0x2234D399, 0x0034D399), floatArrayOf(0f, 0.35f, 0.72f, 1f), Shader.TileMode.CLAMP)
                    cachedAuroraGrad2 = LinearGradient(0f, H * 0.10f, 0f, H * 0.56f, intArrayOf(0x0038BDF8, 0x4E38BDF8, 0x1E2DD4BF, 0x0038BDF8), floatArrayOf(0f, 0.40f, 0.75f, 1f), Shader.TileMode.CLAMP)
                    cachedAuroraGrad3 = LinearGradient(0f, H * 0.12f, 0f, H * 0.58f, intArrayOf(0x00818CF8, 0x45818CF8, 0x18A855F7, 0x00818CF8), floatArrayOf(0f, 0.38f, 0.76f, 1f), Shader.TileMode.CLAMP)
                }
                for (i in 0..2) {
                    fillPaint.shader = when (i) { 0 -> cachedAuroraGrad1; 1 -> cachedAuroraGrad2; else -> cachedAuroraGrad3 }
                    tempPath.reset()
                    tempPath.moveTo(0f, H * (0.18f + i * 0.055f))
                    tempPath.cubicTo(W * 0.34f, H * (0.06f + sin(t * 0.65f + i * 1.1f) * 0.055f), W * 0.68f, H * (0.30f + cos(t * 0.52f + i * 1.1f) * 0.055f), W, H * (0.16f + i * 0.050f))
                    tempPath.lineTo(W, H * 0.56f)
                    tempPath.lineTo(0f, H * 0.56f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                }
                fillPaint.shader = null
            }

            else -> {
                if (weather != "storm" && weather != "rain") {
                    val sunY = if (skyKey == "sunrise" || skyKey == "sunset") H * 0.25f else H * 0.15f
                    val sunCol = if (skyKey == "sunset") 0xFFFFC178.toInt() else 0xF5FFF0A5.toInt()
                    canvas.save()
                    canvas.translate(W * 0.78f, sunY)
                    val hs = (min(W, H) * 0.072f * 2.5f) / 100f
                    canvas.scale(hs, hs)
                    fillPaint.shader = sunHaloShader
                    canvas.drawCircle(0f, 0f, 100f, fillPaint)
                    fillPaint.shader = null
                    canvas.restore()
                    fillPaint.color = sunCol
                    canvas.drawCircle(W * 0.78f, sunY, min(W, H) * 0.066f, fillPaint)
                }
                val cloudCol = if (weather == "rain" || weather == "storm" || weather == "cloudy") 0x99475569.toInt() else 0x66FFFFFF
                drawClouds(canvas, W, H, t, cloudCol)
            }
        }

        // Season sky motes (spring petals, summer golden glow motes)
        if (weather != "rain" && weather != "storm" && weather != "snow") {
            val petal = (season == "spring" || skyKey == "pastel")
            val mCol = when {
                petal -> 0xFFFF99C8.toInt()
                skyKey == "aurora" -> 0xFF99F6E4.toInt()
                season == "summer" -> 0xFFFFE599.toInt()
                else -> 0xFFFFFFFF.toInt()
            }
            val mR = Color.red(mCol); val mG = Color.green(mCol); val mB = Color.blue(mCol)
            for (m in skyMotes) {
                m.x += (m.speedX + sin(t * 0.8f + m.phase) * 0.008f) * dt
                m.y += (if (season == "summer") -m.speedY else m.speedY) * dt
                if (m.y < -0.05f) m.y = 1.05f
                if (m.y > 1.05f) m.y = -0.05f
                if (m.x < -0.05f) m.x = 1.05f
                if (m.x > 1.05f) m.x = -0.05f
                val pulse = 0.42f + 0.58f * (0.5f + 0.5f * sin(t * 2.1f + m.phase))
                fillPaint.color = Color.argb((pulse * (if (petal) 195 else 145)).toInt(), mR, mG, mB)
                val mx = m.x * W; val my = m.y * H
                if (petal) {
                    canvas.save()
                    canvas.translate(mx, my)
                    canvas.rotate(m.angle + t * 28f)
                    tempRect.set(-m.size * 1.1f, -m.size * 0.55f, m.size * 1.1f, m.size * 0.55f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                } else {
                    canvas.drawCircle(mx, my, m.size * 0.52f, fillPaint)
                }
            }
        }
    }

    private fun drawMoon(canvas: Canvas, mx: Float, my: Float, radius: Float) {
        canvas.save()
        canvas.translate(mx, my)
        val haloScale = (radius * 2.85f) / 100f
        canvas.scale(haloScale, haloScale)
        fillPaint.shader = if (uiStyle == "modern") moonHaloShader else moonClassicHaloShader
        canvas.drawCircle(0f, 0f, 100f, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        canvas.save()
        canvas.translate(mx, my)
        val bodyScale = radius / 45f
        canvas.scale(bodyScale, bodyScale)
        fillPaint.shader = moonHybridBodyShader
        canvas.drawCircle(0f, 0f, 45f, fillPaint)
        fillPaint.shader = null
        if (uiStyle != "classic") {
            val craters = arrayOf(
                floatArrayOf(-14f, -12f, 9f), floatArrayOf(14f, -16f, 6.5f),
                floatArrayOf(10f, 11f, 11f), floatArrayOf(-18f, 16f, 5.5f)
            )
            for (c in craters) {
                fillPaint.color = 0x1E8D8E9E
                canvas.drawCircle(c[0], c[1], c[2], fillPaint)
            }
        }
        strokePaint.color = 0x80FFFFFF.toInt()
        strokePaint.strokeWidth = 1.8f
        tempRect.set(-44.5f, -44.5f, 44.5f, 44.5f)
        canvas.drawArc(tempRect, -170f, 120f, false, strokePaint)
        canvas.restore()
    }

    private fun drawClouds(canvas: Canvas, W: Float, H: Float, t: Float, cloudColor: Int) {
        fillPaint.color = cloudColor
        for (c in clouds) {
            val cx = (((c.x + t * c.speed) % 1.35f) - 0.17f) * W
            val cy = c.y * H
            val r = min(W, H) * 0.052f * c.scale
            canvas.drawCircle(cx, cy, r, fillPaint)
            canvas.drawCircle(cx + r * 0.9f, cy - r * 0.22f, r * 0.85f, fillPaint)
            canvas.drawCircle(cx + r * 1.78f, cy + r * 0.05f, r * 0.72f, fillPaint)
            canvas.drawCircle(cx - r * 0.78f, cy + r * 0.10f, r * 0.68f, fillPaint)
        }
    }

    private fun drawWeatherEffects(
        canvas: Canvas,
        W: Float,
        H: Float,
        t: Float,
        dt: Float,
        weather: String,
        season: String
    ) {
        when {
            weather == "rain" || weather == "storm" -> {
                strokePaint.color = 0x88CFE8FF.toInt()
                strokePaint.strokeWidth = 2.4f
                for (d in rainDrops) {
                    d.y += d.speed * dt
                    d.x -= d.speed * 0.16f * dt
                    if (d.y > 0.96f) {
                        val splashX = d.x * W
                        strokePaint.color = 0x44E0F2FE
                        tempRect.set(splashX - 10f, H * 0.91f - 3f, splashX + 10f, H * 0.91f + 3f)
                        canvas.drawOval(tempRect, strokePaint)
                        strokePaint.color = 0x88CFE8FF.toInt()
                        d.y = -0.06f
                        d.x = rng.nextFloat() * 1.15f
                    }
                    val rx = d.x * W; val ry = d.y * H
                    canvas.drawLine(rx, ry, rx - d.len * 0.22f, ry + d.len, strokePaint)
                }
            }
            weather == "snow" || (season == "winter" && weather == "cloudy") -> {
                fillPaint.color = 0xDDFFFFFF.toInt()
                for (s in snowFlakes) {
                    s.y += s.speed * dt
                    if (s.y > 1.05f) { s.y = -0.05f; s.x = rng.nextFloat() }
                    val sx = (s.x + sin(t * 1.6f + s.phase) * s.swayAmp) * W
                    canvas.drawCircle(sx, s.y * H, s.r, fillPaint)
                }
            }
            weather == "fog" -> {
                fillPaint.color = 0x2AE2E8F0
                canvas.drawRect(0f, H * 0.45f, W, H * 0.72f, fillPaint)
                fillPaint.color = 0x38CBD5E1
                canvas.drawRect(0f, H * 0.65f, W, H, fillPaint)
            }
        }
    }

    private fun drawBubbles(canvas: Canvas, W: Float, H: Float, t: Float, dt: Float, skyKey: String) {
        val rimColor = if (skyKey == "night") 0x52CFE8FF else 0x68FFFFFF
        for (b in bubbles) {
            if (b.popCooldown > 0f) {
                b.popCooldown -= dt
                continue
            }
            b.y -= b.speed * dt
            if (b.y < -0.10f) {
                b.y = 1.08f
                b.x = rng.nextFloat()
            }
            val bx = (b.x + sin(t * b.swayFreq + b.phase) * b.swayAmp) * W
            val by = b.y * H

            canvas.save()
            canvas.translate(bx, by)
            val s = b.r / 100f
            canvas.scale(s, s)
            fillPaint.shader = bubbleFillShader
            fillPaint.alpha = (b.alpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(0f, 0f, 100f, fillPaint)
            fillPaint.shader = null
            fillPaint.alpha = 255

            val invStroke = 3.2f / max(0.10f, s)
            strokePaint.color = rimColor
            strokePaint.strokeWidth = invStroke
            canvas.drawCircle(0f, 0f, 98f, strokePaint)

            tempRect.set(-96f, -96f, 96f, 96f)
            strokePaint.color = 0x4CF9A8D4
            canvas.drawArc(tempRect, 20f, 75f, false, strokePaint)
            strokePaint.color = 0x4C67E8F9
            canvas.drawArc(tempRect, 200f, 65f, false, strokePaint)

            fillPaint.color = 0xCCFFFFFF.toInt()
            canvas.drawCircle(-34f, -36f, 16f, fillPaint)
            fillPaint.color = 0xAAFFFFFF.toInt()
            canvas.drawCircle(-14f, -52f, 6.5f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawWeatherMusicPill(canvas: Canvas, W: Float, H: Float, t: Float) {
        val pillW = min(W * 0.44f, 240f)
        val pillH = max(56f, min(H * 0.068f, 74f))
        val px = (orbiX + orbiR * 1.48f).coerceIn(W * 0.50f, W - pillW - 20f)
        val py = (orbiY - pillH * 0.5f + sin(t * 3.2f) * 4f).coerceIn(H * 0.14f, H * 0.78f)
        nudgeRect.set(px, py, px + pillW, py + pillH)

        fillPaint.color = 0xD40F1C3F.toInt()
        canvas.drawRoundRect(nudgeRect, pillH * 0.5f, pillH * 0.5f, fillPaint)
        strokePaint.color = 0xCC38BDF8.toInt()
        strokePaint.strokeWidth = 3f
        canvas.drawRoundRect(nudgeRect, pillH * 0.5f, pillH * 0.5f, strokePaint)

        textPaint.color = 0xFFF8FAFC.toInt()
        textPaint.textSize = pillH * 0.36f
        canvas.drawText(nudgeLabel, nudgeRect.centerX(), nudgeRect.centerY() + pillH * 0.13f, textPaint)
    }

    private fun drawRipples(canvas: Canvas, dt: Float) {
        for (rip in ripplePool) {
            if (!rip.active) continue
            rip.life -= dt * (if (rip.isDouble) 1.55f else 1.85f)
            if (rip.life <= 0f) { rip.active = false; continue }
            val prog = 1f - rip.life
            val eased = 1f - (1f - prog) * (1f - prog)
            val rad = 16f + eased * rip.maxRadius
            val alpha = (rip.life * rip.life * 210f).toInt().coerceIn(0, 255)
            strokePaint.color = Color.argb(alpha, Color.red(rip.color), Color.green(rip.color), Color.blue(rip.color))
            strokePaint.strokeWidth = 2.5f + rip.life * 5.5f
            canvas.drawCircle(rip.x, rip.y, rad, strokePaint)
            if (rip.isDouble && eased > 0.14f) {
                strokePaint.color = Color.argb((alpha * 0.65f).toInt(), 255, 255, 255)
                strokePaint.strokeWidth = 2f + rip.life * 3f
                canvas.drawCircle(rip.x, rip.y, (eased - 0.14f) * rip.maxRadius * 0.85f, strokePaint)
            }
        }
    }

    private fun drawParticles(canvas: Canvas, dt: Float) {
        for (p in particlePool) {
            if (!p.active) continue
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += (when (p.kind) { KIND_ZZZ -> -18f; KIND_TRAIL -> -8f; KIND_EMOJI -> 125f; else -> 180f }) * dt
            p.rot += p.rotSpeed * dt
            p.life -= p.decay * dt
            if (p.life <= 0f) { p.active = false; continue }
            val a = (p.life.coerceIn(0f, 1f) * 255f).toInt()
            val col = Color.argb(a, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            when (p.kind) {
                KIND_HEART -> {
                    canvas.save(); canvas.translate(p.x, p.y); fillPaint.color = col
                    val sz = p.size * (0.75f + p.life * 0.35f)
                    tempPath.reset(); tempPath.moveTo(0f, sz * 0.35f)
                    tempPath.cubicTo(-sz, -sz * 0.35f, -sz * 0.5f, -sz * 1.05f, 0f, -sz * 0.45f)
                    tempPath.cubicTo(sz * 0.5f, -sz * 1.05f, sz, -sz * 0.35f, 0f, sz * 0.35f)
                    tempPath.close(); canvas.drawPath(tempPath, fillPaint); canvas.restore()
                }
                KIND_SPARKLE -> {
                    canvas.save(); canvas.translate(p.x, p.y); canvas.rotate(p.rot); fillPaint.color = col
                    val sz = p.size * (0.65f + p.life * 0.5f); val inner = sz * 0.28f
                    tempPath.reset(); tempPath.moveTo(0f, -sz); tempPath.lineTo(inner, -inner); tempPath.lineTo(sz, 0f)
                    tempPath.lineTo(inner, inner); tempPath.lineTo(0f, sz); tempPath.lineTo(-inner, inner)
                    tempPath.lineTo(-sz, 0f); tempPath.lineTo(-inner, -inner); tempPath.close()
                    canvas.drawPath(tempPath, fillPaint); canvas.restore()
                }
                KIND_ZZZ -> { textPaint.color = col; textPaint.textSize = p.size; canvas.drawText("Z", p.x, p.y, textPaint) }
                KIND_EMOJI -> { textPaint.color = Color.argb(a, 255, 255, 255); textPaint.textSize = p.size * (0.85f + p.life * 0.25f); canvas.drawText(p.emoji, p.x, p.y, textPaint) }
                KIND_TRAIL -> {
                    fillPaint.color = Color.argb((a * 0.42f).toInt(), Color.red(p.color), Color.green(p.color), Color.blue(p.color))
                    canvas.drawCircle(p.x, p.y, p.size * 1.45f * p.life, fillPaint)
                    fillPaint.color = col
                    canvas.drawCircle(p.x, p.y, p.size * 0.65f * p.life, fillPaint)
                }
                else -> { fillPaint.color = col; canvas.drawCircle(p.x, p.y, p.size * p.life, fillPaint) }
            }
        }
    }

    fun release() {
        worldCache.release()
    }
}
