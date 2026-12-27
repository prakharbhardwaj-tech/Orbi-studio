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

class OrbiRenderer(
    private val audioEngine: OrbiAudioEngine,
    private val isPreview: Boolean = false
) {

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

    private data class ClassicSkylineBlock(
        val h: Float,
        val win: IntArray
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

    private class SoftRing {
        var active = false
        var x = 0f
        var y = 0f
        var life = 0f
        var startRadius = 8f
        var maxRadius = 48f
        var color = 0x99FFFFFF.toInt()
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
    private val templeScene = OrbiTempleScene()
    private val classicScene = OrbiClassicScene()

    var templeImageDir: java.io.File?
        get() = templeScene.imageDir
        set(value) { templeScene.imageDir = value }

    var onTempleSoundAnswer: ((key: String, yes: Boolean) -> Unit)?
        get() = templeScene.onSoundAnswer
        set(value) { templeScene.onSoundAnswer = value }

    private val isTemple: Boolean
        get() = worldTheme == "temple"

    private val isClassicOrb: Boolean
        get() = worldTheme == "classic_orb"

    var onMusicPillActivated: ((newMode: String) -> Unit)? = null

    // Config state
    @Volatile private var petType = "orbi"
    @Volatile private var worldTheme = "auto"
    @Volatile private var classicPreviewAudio = false
    @Volatile private var gender = "neutral"
    @Volatile private var vibe = "cute"
    @Volatile private var skin = "natural"
    @Volatile private var accessory = "auto"
    @Volatile private var skyMode = "auto"
    @Volatile private var sizeScale = 1.0f
    @Volatile private var posY = 0.54f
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
    @Volatile private var autoGardenRoutine = true
    @Volatile private var weatherAudioNudge = true
    @Volatile private var routineOverride = "auto"
    @Volatile private var enableMeetups = true
    @Volatile private var ecoMode = "auto"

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

    // Daily routine tracking & subtle auto-fade badge
    private var activeActivity = OrbiRoutineEngine.Activity.GARDEN_WALK
    private var activityCheckTimer = 0f
    private var routineToast = ""
    private var routineToastTimer = 0f

    // Friendly visitor meetup state machine (0=none, 1=approaching, 2=greeting, 3=leaving)
    private var meetupState = 0
    private var meetupCooldown = 14f
    private var meetupTimer = 0f
    private var meetupPetType = "cat"
    private var meetupFromLeft = true
    private var meetupX = -0.15f
    private var meetupWalkPhase = 0f
    private var meetupEmote = "👋"
    private var meetupCount = 0

    // Motion state (calm, silky, zero-jitter!)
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
    private var blinkTimer = 2.5f
    private var isBlinking = false
    private var mood = "idle"
    private var moodTimer = 0f
    private var actionTimer = 3.5f
    private var spinTimer = 0f
    private var spinTotal = 0.65f
    private var wakeOverrideTimer = 0f
    private var previewSleepTimer = 0f
    private var pettingEnergy = 0f
    private var trailCooldown = 0f
    private var rubHeartCooldown = 0f
    private var lastActivityElapsedMs = 0L

    // Smooth wake-up body blend & gentle roaming state (prevents snapping/jumping!)
    private var bodyBlend = 1f
    private var roamX = 0.5f
    private var roamTargetX = 0.5f
    private var roamPauseTimer = 4.2f
    private var facing = 1f
    private var walkPhase = 0f
    private var walkSpeedNorm = 0f
    private var limbExtend = 0f
    private var smoothedHomeY = -1f

    // Ultra-calm idle breathing parallax (NO sudden tap whip!)
    private var parallaxX = 0f

    // Weather-Music Nudge Pill state
    private var nudgeRect = RectF()
    private var nudgeVisible = false
    private var nudgeTimer = 0f
    private var nudgeDismissedForKey = ""
    private var nudgeSuggestedMode = "rain"
    private var nudgeLabel = "🌧 Play Rain?"

    // Gentle thunderstorm flash (capped soft so never hurts eyes or flashes like a blast!)
    private var lightningTimer = 8.5f
    private var lightningFlash = 0f

    private var lastFrameNanos = 0L
    private var isVisible = true
    private var isPointerDown = false
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var lastTapMs = 0L

    private val rng = Random(SystemClock.elapsedRealtime())

    // Fixed zero-GC pools
    private val stars = Array(58) { i ->
        Star(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.68f,
            r = if (i % 9 == 0) 2.4f + rng.nextFloat() * 1.1f else 1.0f + rng.nextFloat() * 1.6f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            speed = 1.0f + rng.nextFloat() * 2.0f,
            isCross = (i % 9 == 0)
        )
    }

    private val bubbles = Array(13) {
        Bubble(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            r = 15f + rng.nextFloat() * 21f,
            speed = 0.022f + rng.nextFloat() * 0.026f,
            swayAmp = 0.010f + rng.nextFloat() * 0.014f,
            swayFreq = 0.55f + rng.nextFloat() * 0.7f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            alpha = 0.14f + rng.nextFloat() * 0.16f
        )
    }

    private val rainDrops = Array(36) {
        RainDrop(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            len = 18f + rng.nextFloat() * 22f,
            speed = 0.95f + rng.nextFloat() * 0.55f
        )
    }

    private val snowFlakes = Array(32) {
        SnowFlake(
            x = rng.nextFloat(),
            y = rng.nextFloat(),
            r = 2.4f + rng.nextFloat() * 3.8f,
            speed = 0.055f + rng.nextFloat() * 0.07f,
            swayAmp = 0.014f + rng.nextFloat() * 0.018f,
            phase = rng.nextFloat() * (2f * PI.toFloat())
        )
    }

    private val skyMotes = Array(20) {
        SkyMote(
            x = rng.nextFloat(),
            y = rng.nextFloat() * 0.80f,
            size = 3.2f + rng.nextFloat() * 5.2f,
            speedX = (rng.nextFloat() - 0.35f) * 0.028f,
            speedY = 0.012f + rng.nextFloat() * 0.020f,
            phase = rng.nextFloat() * (2f * PI.toFloat()),
            angle = rng.nextFloat() * 360f
        )
    }

    private val clouds = Array(5) { i ->
        Cloud(
            x = (i / 5f) + rng.nextFloat() * 0.14f,
            y = 0.10f + (i % 3) * 0.08f,
            scale = 0.78f + rng.nextFloat() * 0.45f,
            speed = 0.005f + rng.nextFloat() * 0.005f
        )
    }

    // Exact iconic v4.2.0 10-block skyline (zero bitmap cost!)
    private val classicSkyline = arrayOf(
        ClassicSkylineBlock(0.08f, intArrayOf(1, 0, 1)),
        ClassicSkylineBlock(0.14f, intArrayOf(1, 1, 0, 1)),
        ClassicSkylineBlock(0.11f, intArrayOf(0, 1, 1)),
        ClassicSkylineBlock(0.17f, intArrayOf(1, 1, 1, 0, 1)),
        ClassicSkylineBlock(0.09f, intArrayOf(0, 1, 0)),
        ClassicSkylineBlock(0.15f, intArrayOf(1, 0, 1, 1)),
        ClassicSkylineBlock(0.12f, intArrayOf(1, 1, 0)),
        ClassicSkylineBlock(0.16f, intArrayOf(0, 1, 1, 1, 0)),
        ClassicSkylineBlock(0.10f, intArrayOf(1, 0, 1)),
        ClassicSkylineBlock(0.13f, intArrayOf(1, 1, 0, 1))
    )

    private val particlePool = Array(48) { VectorParticle() }
    private val ringPool = Array(4) { SoftRing() }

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
    private var cachedSkyTopColor = 0xFF060918.toInt()
    private var cachedSkyShader: LinearGradient? = null
    private var cachedAuroraH = -1f
    private var cachedAuroraGrad1: LinearGradient? = null
    private var cachedAuroraGrad2: LinearGradient? = null
    private var cachedAuroraGrad3: LinearGradient? = null

    private val moonClassicHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x88FFF9D6.toInt(), 0x30FFE8A3, 0x00FFE8A3),
        floatArrayOf(0.24f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonModernHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x70DCEBFF, 0x26A8C5F0, 0x00A8C5F0),
        floatArrayOf(0.28f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonModernBodyShader = LinearGradient(
        -45f, -45f, 45f, 45f,
        intArrayOf(0xFFFFFEF5.toInt(), 0xFFE6ECF5.toInt(), 0xFFB0BDD1.toInt()),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP
    )
    private val moonHybridBodyShader = RadialGradient(
        -12f, -14f, 62f,
        intArrayOf(0xFFFFFDF0.toInt(), 0xFFF5F0DC.toInt(), 0xFFCFD6E4.toInt()),
        floatArrayOf(0.08f, 0.60f, 1f),
        Shader.TileMode.CLAMP
    )
    private val sunHaloShader = RadialGradient(
        0f, 0f, 100f,
        intArrayOf(0x90FFEC99.toInt(), 0x32FFD166, 0x00FFD166),
        floatArrayOf(0.22f, 0.62f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bubbleFillShader = RadialGradient(
        -28f, -32f, 120f,
        intArrayOf(0x52FFFFFF, 0x16E0F2FE, 0x26BAE6FD),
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
            posY = obj.optDouble("posY", 0.54).toFloat().coerceIn(0.30f, 0.78f)
            sleepHour = obj.optInt("sleepHour", 23).coerceIn(0, 23)
            wakeHour = obj.optInt("wakeHour", 6).coerceIn(0, 23)
            val prevEnergy = energy
            energy = obj.optString("energy", "normal")
            if (energy != prevEnergy) actionTimer = 0.25f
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
            autoGardenRoutine = obj.optBoolean("autoGardenRoutine", true)
            weatherAudioNudge = obj.optBoolean("weatherAudioNudge", true)
            val prevRoutine = routineOverride
            routineOverride = obj.optString("routineOverride", "auto")
            if (prevRoutine != routineOverride) {
                activityCheckTimer = 0f
                val act = OrbiRoutineEngine.resolve(routineOverride, sleepHour, wakeHour)
                activeActivity = act
                routineToast = act.badge
                routineToastTimer = 3.0f
                if (act == OrbiRoutineEngine.Activity.SLEEP) {
                    previewSleepTimer = 24f
                } else {
                    previewSleepTimer = 0f
                    wakeOverrideTimer = 60f
                }
            }
            enableMeetups = obj.optBoolean("enableMeetups", true)
            ecoMode = obj.optString("ecoMode", "auto")
            OrbiPerformanceProfile.setUserPreference(ecoMode)
            classicPreviewAudio = obj.optBoolean("classicPreviewAudio", false)

            templeScene.applyConfig(obj)
            classicScene.applyConfig(obj)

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
            "garden" -> "garden"
            "city" -> "city"
            else -> {
                when {
                    autoGardenRoutine && activeActivity.prefersGarden && weather != "storm" -> "garden"
                    autoSummerBeach && season == "summer" && (weather == "sunny" || weather == "cloudy") -> "beach"
                    else -> "city"
                }
            }
        }
    }

    private fun resolveSkyKey(worldKey: String): String {
        if (worldKey == "ocean") return "ocean"
        if (skyMode != "auto") return skyMode
        return when (activeActivity) {
            OrbiRoutineEngine.Activity.CHAI_MORNING -> "sunrise"
            OrbiRoutineEngine.Activity.CHAI_EVENING -> "sunset"
            OrbiRoutineEngine.Activity.SLEEP -> "night"
            else -> {
                val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                when {
                    h in 5..7 -> "sunrise"
                    h in 8..16 -> "day"
                    h in 17..19 -> "sunset"
                    else -> "night"
                }
            }
        }
    }

    private fun syncResolvedAudio() {
        // Strict Audio Rule for Orbi Classic:
        // Home-screen live wallpaper NEVER auto-plays audio. Only manual preview toggle works inside the app.
        if (isClassicOrb) {
            if (isPreview && classicPreviewAudio) {
                val mode = if (musicMode == "off" || musicMode == "auto") "lofi" else musicMode
                val vol = if (musicVolume > 0.05f) musicVolume else 0.35f
                audioEngine.syncAmbient(mode, vol, isVisible)
            } else {
                audioEngine.stopAmbient()
            }
            return
        }
        // Temple aarti bells/shankh only when the user has allowed it
        if (isTemple && templeScene.wantsAartiSound()) {
            val vol = if (musicVolume > 0.05f) musicVolume else 0.45f
            audioEngine.syncAmbient("aarti", vol, isVisible)
            return
        }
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
            templeScene.onShown()
            classicScene.onShown()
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
        if (orbiY <= 0f) orbiY = h * posY
        if (smoothedHomeY <= 0f) smoothedHomeY = h * posY
        cachedSkyH = -1f
        cachedAuroraH = -1f
    }

    fun releaseWorldCaches() {
        worldCache.release()
    }

    /**
     * Smooth & Cool Adaptive FPS via OrbiPerformanceProfile:
     * Keeps phones & tablets (Android 8–17+) super cool, responsive, and battery-friendly.
     */
    fun getTargetFrameIntervalMs(): Long {
        if (isClassicOrb) return classicScene.frameIntervalMs()
        if (isTemple) return templeScene.frameIntervalMs()
        val sleeping = isCurrentlySleeping() && spinTimer <= 0f && abs(orbiVy) < 1f
        val activeRecently = (SystemClock.elapsedRealtime() - lastActivityElapsedMs) < 3000L
        val active = isPointerDown || activeRecently || spinTimer > 0f || abs(orbiVy) > 5f ||
            nudgeVisible || meetupState != 0
        val w = resolveEffectiveWeather()
        val ambient = w == "rain" || w == "storm" || w == "snow" ||
            activeActivity == OrbiRoutineEngine.Activity.EXERCISE ||
            activeActivity == OrbiRoutineEngine.Activity.PLAY
        return OrbiPerformanceProfile.frameIntervalMs(
            active = active,
            sleeping = sleeping,
            subtleAmbient = ambient
        )
    }

    fun triggerFriendMeetup() {
        if (isClassicOrb) {
            classicScene.quickAction("munch")
            return
        }
        if (isTemple) {
            templeScene.quickAction("love")
            return
        }
        if (isCurrentlySleeping()) {
            previewSleepTimer = 0f
            wakeOverrideTimer = 24f
        }
        if (meetupState != 0) return
        meetupCount++
        meetupPetType = OrbiRoutineEngine.pickFriendFor(petType, rng.nextInt(100) + meetupCount)
        meetupFromLeft = rng.nextBoolean()
        meetupX = if (meetupFromLeft) -0.14f else 1.14f
        meetupState = 1
        meetupTimer = 0f
        meetupEmote = OrbiRoutineEngine.meetingEmoteFor(activeActivity, meetupCount)
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        routineToast = "👋 Friend Visit!"
        routineToastTimer = 2.6f
    }

    fun triggerDemoTrick() {
        if (isClassicOrb) {
            classicScene.quickAction("bounce")
            return
        }
        if (isTemple) {
            templeScene.quickAction("happy")
            templeScene.quickAction("flip")
            return
        }
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        previewSleepTimer = 0f
        spinTimer = spinTotal
        orbiVy = -300f
        squashX = 0.88f
        squashY = 1.14f
        limbExtend = 1f
        val moods = arrayOf("happy", "love", "wink", "silly")
        setMood(moods[rng.nextInt(moods.size)], 2.5f)
        emitCalmTapFx(orbiX, orbiY, isDouble = true, isLove = false)
    }

    fun triggerQuickMood(action: String) {
        if (isClassicOrb) {
            classicScene.quickAction(action)
            return
        }
        if (isTemple) {
            templeScene.quickAction(action)
            return
        }
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        when (action) {
            "friend" -> triggerFriendMeetup()
            "flip" -> triggerDemoTrick()
            "sleep" -> {
                if (previewSleepTimer > 0f) {
                    previewSleepTimer = 0f
                    wakeOverrideTimer = 30f
                    setMood("happy", 1.8f)
                    orbiVy = -110f
                    squashX = 1.07f
                    squashY = 0.94f
                } else {
                    previewSleepTimer = 24f
                    meetupState = 0
                    setMood("idle", 0.1f)
                    spawnEmojiBurst(orbiX + orbiR * 0.4f, orbiY - orbiR * 0.6f, "💤", 1)
                }
            }
            "love" -> {
                previewSleepTimer = 0f
                setMood("love", 2.6f)
                orbiVy = -170f
                squashX = 1.10f
                squashY = 0.90f
                limbExtend = 1f
                emitCalmTapFx(orbiX, orbiY, isDouble = false, isLove = true)
            }
            else -> {
                previewSleepTimer = 0f
                setMood("happy", 2.4f)
                orbiVy = -180f
                squashX = 1.11f
                squashY = 0.90f
                limbExtend = 1f
                emitCalmTapFx(orbiX, orbiY, isDouble = false, isLove = false)
            }
        }
    }

    fun onPointerDown(x: Float, y: Float) {
        if (isClassicOrb) {
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            classicScene.onPointerDown(x, y)
            return
        }
        if (isTemple) {
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            templeScene.onTap(x, y)
            if (templeScene.consumeAudioDirty()) syncResolvedAudio()
            return
        }
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        isPointerDown = true
        lastPointerX = x
        lastPointerY = y

        // 1. Check live Weather-Music Nudge Pill tap
        if (nudgeVisible && nudgeRect.contains(x, y)) {
            musicMode = nudgeSuggestedMode
            nudgeVisible = false
            nudgeDismissedForKey = resolveEffectiveWeather()
            setMood("happy", 2.4f)
            orbiVy = -150f
            limbExtend = 1f
            spawnSoftRing(nudgeRect.centerX(), nudgeRect.centerY(), 16f, 54f, 0x997DD3FC.toInt())
            spawnEmojiBurst(nudgeRect.centerX(), nudgeRect.centerY(), "🎵", 2)
            syncResolvedAudio()
            onMusicPillActivated?.invoke(musicMode)
            return
        }

        // 2. Check Interactive Popping Bubbles (gentle delicate pop — NO huge blast!)
        val W = max(1f, widthPx)
        val H = max(1f, heightPx)
        val tNow = (System.nanoTime() / 1_000_000_000.0).toFloat()
        for (b in bubbles) {
            if (b.popCooldown > 0f) continue
            val bx = (b.x + sin(tNow * b.swayFreq + b.phase) * b.swayAmp) * W
            val by = b.y * H
            if (hypot(x - bx, y - by) <= b.r * 1.48f) {
                b.popCooldown = 3.2f + rng.nextFloat() * 3.0f
                b.y = 1.10f
                b.x = rng.nextFloat()
                if (uiStyle != "classic") {
                    spawnSoftRing(bx, by, b.r * 0.7f, b.r * 1.95f, 0x77BAE6FD)
                }
                spawnBurst(bx, by, KIND_DOT, 0xB8E0F2FE.toInt(), 5)
                lookAtPoint(bx, by, 1.1f)
                setMood("happy", 1.2f)
                return
            }
        }

        // 3. Calm interaction with companion (ZERO screen shake / parallax whip!)
        lookAtPoint(x, y, 1.9f)
        targetTiltDeg = ((x - orbiX) / max(180f, widthPx * 0.5f)).coerceIn(-1f, 1f) * 4.5f

        if (previewSleepTimer > 0f || (isSleepSchedule() && wakeOverrideTimer <= 0f)) {
            // Peaceful gentle wake-up (NO jarring jump or blast!)
            previewSleepTimer = 0f
            wakeOverrideTimer = 18f
            setMood("surprised", 1.6f)
            orbiVy = -115f
            squashX = 1.07f
            squashY = 0.93f
            spawnEmojiBurst(orbiX + orbiR * 0.25f, orbiY - orbiR * 0.55f, "💤", 2)
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs < 320L) {
            // Smooth joyful v4.2.0 360° backflip!
            spinTimer = spinTotal
            orbiVy = -310f
            squashX = 0.88f
            squashY = 1.14f
            limbExtend = 1f
            setMood("happy", 2.5f)
            emitCalmTapFx(orbiX, orbiY, isDouble = true, isLove = false)
        } else {
            val moods = arrayOf("happy", "love", "surprised", "wink", "silly")
            val pick = moods[rng.nextInt(moods.size)]
            setMood(pick, 2.2f)
            orbiVy = -205f * getEnergyMultiplier()
            squashX = 1.13f
            squashY = 0.87f
            limbExtend = 1f
            emitCalmTapFx(x, y, isDouble = false, isLove = (pick == "love"))
        }
        lastTapMs = now
    }

    fun onPointerMove(x: Float, y: Float) {
        if (isClassicOrb) {
            lastActivityElapsedMs = SystemClock.elapsedRealtime()
            classicScene.onPointerMove(x, y)
            return
        }
        if (isTemple) return
        lastActivityElapsedMs = SystemClock.elapsedRealtime()
        lookAtPoint(x, y, 1.4f)
        if (!isPointerDown) return
        val dist = hypot(x - lastPointerX, y - lastPointerY)
        if (dist > 10f) {
            pettingEnergy += dist * 0.015f
            if (uiStyle != "classic" && touchTrail && trailCooldown <= 0f) {
                spawnTrailOrb(x, y, creatureRenderer.resolvePalette(petType, skin).light)
                trailCooldown = 0.045f
            }
            if (pettingEnergy > 1.25f) {
                pettingEnergy = 0f
                setMood("love", 2.0f)
                squashX = 1.05f
                squashY = 0.96f
                limbExtend = 1f
                if (fxStyle == "vector") {
                    spawnBurst(x, y - 14f, KIND_HEART, 0xFFFF5C8A.toInt(), 2)
                } else {
                    spawnEmojiBurst(x, y - 15f, "❤️", 2)
                }
            }
        }
        lastPointerX = x
        lastPointerY = y
    }

    fun onPointerUp() {
        if (isClassicOrb) {
            isPointerDown = false
            classicScene.onPointerUp()
            return
        }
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
        "hyper" -> 1.65f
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

    // Gentle, calm v4.2.0-inspired tap bursts — zero explosive rings or screen clutter!
    private fun emitCalmTapFx(x: Float, y: Float, isDouble: Boolean, isLove: Boolean) {
        val pal = creatureRenderer.resolvePalette(petType, skin)
        if (uiStyle == "classic" || fxStyle == "classic") {
            val em = when { isDouble -> "✨"; isLove -> "❤️"; else -> "⭐" }
            spawnEmojiBurst(x, y, em, if (isDouble) 7 else 4)
        } else if (fxStyle == "vector") {
            spawnSoftRing(x, y, 10f, if (isDouble) 72f else 48f, if (isLove) 0x88FF5C8A.toInt() else 0x80FFFFFF.toInt())
            spawnBurst(
                x, y,
                if (isLove) KIND_HEART else KIND_SPARKLE,
                if (isLove) 0xFFFF5C8A.toInt() else (if (isDouble) 0xFFFFF3A8.toInt() else pal.light),
                if (isDouble) 6 else 4
            )
        } else {
            // Hybrid Mix: very delicate tiny ring + calm emojis
            spawnSoftRing(x, y, 10f, if (isDouble) 62f else 40f, 0x55FFFFFF)
            val em = when { isDouble -> "✨"; isLove -> "❤️"; else -> "⭐" }
            spawnEmojiBurst(x, y, em, if (isDouble) 4 else 2)
            spawnBurst(x, y, KIND_SPARKLE, pal.light, if (isDouble) 4 else 2)
        }
    }

    private fun spawnSoftRing(x: Float, y: Float, startR: Float, maxR: Float, color: Int) {
        for (ring in ringPool) {
            if (!ring.active) {
                ring.active = true; ring.x = x; ring.y = y
                ring.life = 1f; ring.startRadius = startR; ring.maxRadius = maxR; ring.color = color
                return
            }
        }
        val ring = ringPool[0]
        ring.active = true; ring.x = x; ring.y = y
        ring.life = 1f; ring.startRadius = startR; ring.maxRadius = maxR; ring.color = color
    }

    private fun spawnBurst(x: Float, y: Float, kind: Int, color: Int, count: Int) {
        var spawned = 0
        for (p in particlePool) {
            if (!p.active) {
                val ang = if (kind == KIND_ZZZ) (-PI.toFloat() * 0.35f) + (rng.nextFloat() - 0.5f) * 0.3f
                else (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 2.4f
                val spd = when (kind) { KIND_ZZZ -> 42f + rng.nextFloat() * 18f; KIND_DOT -> 55f + rng.nextFloat() * 85f; else -> 65f + rng.nextFloat() * 90f }
                p.active = true
                p.x = x + (rng.nextFloat() - 0.5f) * 22f
                p.y = y + (rng.nextFloat() - 0.5f) * 16f
                p.vx = cos(ang) * spd
                p.vy = sin(ang) * spd - (if (kind == KIND_ZZZ) 20f else 28f)
                p.life = 1f
                p.decay = when (kind) { KIND_ZZZ -> 0.58f + rng.nextFloat() * 0.18f; KIND_DOT -> 1.45f + rng.nextFloat() * 0.45f; else -> 1.05f + rng.nextFloat() * 0.35f }
                p.size = when (kind) { KIND_HEART -> 11f + rng.nextFloat() * 6f; KIND_SPARKLE -> 9f + rng.nextFloat() * 7f; KIND_ZZZ -> 22f + rng.nextFloat() * 8f; else -> 3.8f + rng.nextFloat() * 3.5f }
                p.rot = rng.nextFloat() * 360f
                p.rotSpeed = (rng.nextFloat() - 0.5f) * 120f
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
                val ang = (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 2.2f
                val spd = 65f + rng.nextFloat() * 105f
                p.active = true
                p.x = x + (rng.nextFloat() - 0.5f) * 26f
                p.y = y + (rng.nextFloat() - 0.5f) * 16f
                p.vx = cos(ang) * spd; p.vy = sin(ang) * spd - 28f
                p.life = 1f; p.decay = 0.85f + rng.nextFloat() * 0.38f
                p.size = 22f + rng.nextFloat() * 12f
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
                p.x = x + (rng.nextFloat() - 0.5f) * 6f
                p.y = y + (rng.nextFloat() - 0.5f) * 6f
                p.vx = (rng.nextFloat() - 0.5f) * 18f; p.vy = -12f - rng.nextFloat() * 16f
                p.life = 0.85f; p.decay = 2.4f + rng.nextFloat() * 0.6f
                p.size = 7.5f + rng.nextFloat() * 4.5f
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

    private fun resetPaintStates() {
        fillPaint.shader = null
        fillPaint.alpha = 255
        strokePaint.shader = null
        strokePaint.alpha = 255
        textPaint.alpha = 255
    }

    fun renderFrame(canvas: Canvas, frameTimeNanos: Long) {
        val W = if (widthPx > 0f) widthPx else canvas.width.toFloat()
        val H = if (heightPx > 0f) heightPx else canvas.height.toFloat()
        if (W <= 0f || H <= 0f) return

        // Reset paints at start of EVERY frame — guarantees ZERO alpha leak / black flicker bug!
        resetPaintStates()

        if (lastFrameNanos == 0L) lastFrameNanos = frameTimeNanos
        val rawDt = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = frameTimeNanos
        // Clamp dt strictly <= 0.033f so waking from sleep or frame skip NEVER snaps physics!
        val dt = rawDt.coerceIn(0.001f, 0.033f)
        val t = (frameTimeNanos / 1_000_000_000.0).toFloat()

        if (isClassicOrb) {
            // Allow wider dt clamp (<= 0.08s) so calm sleep breathing stays real-time at ~10 FPS
            val classicDt = rawDt.coerceIn(0.001f, 0.08f)
            classicScene.render(canvas, W, H, t, classicDt)
            resetPaintStates()
            return
        }

        if (isTemple) {
            // Temple idles at low FPS, so it needs a wider dt clamp to keep real-time speed
            val templeDt = rawDt.coerceIn(0.001f, 0.12f)
            val templeWeather = resolveEffectiveWeather()
            if (templeWeather == "storm") {
                lightningTimer -= templeDt
                if (lightningTimer <= 0f) {
                    lightningFlash = 1f
                    lightningTimer = 9f + rng.nextFloat() * 8f
                }
            }
            if (lightningFlash > 0f) lightningFlash = max(0f, lightningFlash - templeDt * 3.0f)
            templeScene.render(canvas, W, H, t, templeDt, templeWeather, lightningFlash)
            if (templeScene.consumeAudioDirty()) syncResolvedAudio()
            resetPaintStates()
            return
        }

        if (wakeOverrideTimer > 0f) wakeOverrideTimer = max(0f, wakeOverrideTimer - dt)
        if (previewSleepTimer > 0f) previewSleepTimer = max(0f, previewSleepTimer - dt)
        if (rubHeartCooldown > 0f) rubHeartCooldown = max(0f, rubHeartCooldown - dt)
        if (trailCooldown > 0f) trailCooldown = max(0f, trailCooldown - dt)
        if (routineToastTimer > 0f) routineToastTimer = max(0f, routineToastTimer - dt)

        // Update autonomous daily routine every 15 seconds (zero overhead!)
        activityCheckTimer -= dt
        if (activityCheckTimer <= 0f) {
            activityCheckTimer = 15f
            val prev = activeActivity
            activeActivity = OrbiRoutineEngine.resolve(routineOverride, sleepHour, wakeHour)
            if (prev != activeActivity) {
                routineToast = activeActivity.badge
                routineToastTimer = 3.0f
                syncResolvedAudio()
            }
        }

        val weather = resolveEffectiveWeather()
        val season = resolveEffectiveSeason()
        val worldKey = resolveWorldKey(weather, season)
        val skyKey = resolveSkyKey(worldKey)
        val sleeping = isCurrentlySleeping() || (routineOverride == "sleep")
        val isClassic = (uiStyle == "classic")

        // Very gentle storm flash (capped soft at 0.22 alpha so zero "blast" strobe!)
        if (weather == "storm" && !sleeping) {
            lightningTimer -= dt
            if (lightningTimer <= 0f) {
                lightningFlash = 1f
                lightningTimer = 9f + rng.nextFloat() * 8f
            }
        }
        if (lightningFlash > 0f) lightningFlash = max(0f, lightningFlash - dt * 3.0f)

        updateWeatherAudioNudge(weather, sleeping, dt)

        // Rock-steady Classic background; ultra-calm slow idle breathing drift in Hybrid/Modern (ZERO tap shake!)
        parallaxX = if (isClassic) 0f else sin(t * 0.22f) * 0.26f

        val baseSpan = if (W > H) min(W * 0.34f, H * 0.44f) else min(W, H) * 0.50f
        val targetR = baseSpan * (if (sleeping) 0.40f else 0.49f) * sizeScale
        orbiR = damp(orbiR, targetR, 4.5f, dt)

        val groundY = if (worldKey == "beach") H * 0.84f else if (worldKey == "garden") H * 0.86f else if (worldKey == "ocean") H * posY else H * 0.90f
        val wantsRoam = !isClassic && fullBodyRoam && !sleeping && worldKey != "ocean"

        // Autonomous friend meetup state machine!
        if (!enableMeetups || sleeping || nudgeVisible) {
            if (sleeping) meetupState = 0
        } else if (meetupState == 0) {
            meetupCooldown -= dt
            if (meetupCooldown <= 0f && !OrbiPerformanceProfile.isEco()) {
                meetupCooldown = 22f + rng.nextFloat() * 18f
                triggerFriendMeetup()
            } else if (meetupCooldown <= 0f) {
                // In Eco mode, meetups happen slightly less often to stay super cool
                meetupCooldown = 38f + rng.nextFloat() * 20f
                triggerFriendMeetup()
            }
        } else {
            val stopX = if (meetupFromLeft) (roamX - 0.28f).coerceAtLeast(0.14f) else (roamX + 0.28f).coerceAtMost(0.86f)
            when (meetupState) {
                1 -> {
                    val spd = 0.22f
                    val dx = stopX - meetupX
                    if (abs(dx) <= spd * dt + 0.01f) {
                        meetupX = stopX
                        meetupState = 2
                        meetupTimer = 3.2f
                        setMood("happy", 3.0f)
                        limbExtend = 1f
                        if (fxStyle == "vector") {
                            spawnBurst(orbiX, orbiY - orbiR * 0.8f, KIND_SPARKLE, 0xFFFFE599.toInt(), 4)
                        } else {
                            spawnEmojiBurst(W * ((roamX + meetupX) * 0.5f), orbiY - orbiR * 0.9f, "✨", 2)
                        }
                    } else {
                        meetupX += (if (dx > 0f) 1f else -1f) * spd * dt
                        meetupWalkPhase += dt * 8.5f
                    }
                    targetLookX = if (meetupFromLeft) -0.85f else 0.85f
                    targetLookY = 0f
                    lookHoldTimer = 0.5f
                }
                2 -> {
                    meetupTimer -= dt
                    targetLookX = if (meetupFromLeft) -0.85f else 0.85f
                    targetLookY = 0f
                    lookHoldTimer = 0.5f
                    facing = if (meetupFromLeft) -1f else 1f
                    limbExtend = 1f
                    if (meetupTimer <= 0f) {
                        meetupState = 3
                    }
                }
                3 -> {
                    val exitX = if (meetupFromLeft) -0.18f else 1.18f
                    val dx = exitX - meetupX
                    val spd = 0.24f
                    if (abs(dx) <= spd * dt + 0.01f) {
                        meetupState = 0
                        meetupCooldown = 24f + rng.nextFloat() * 18f
                    } else {
                        meetupX += (if (dx > 0f) 1f else -1f) * spd * dt
                        meetupWalkPhase += dt * 8.5f
                    }
                }
            }
        }

        if (nudgeVisible) {
            roamTargetX = 0.34f
            facing = 1f
        } else if (meetupState == 1 || meetupState == 2) {
            roamTargetX = roamX.coerceIn(0.32f, 0.68f)
        } else if (wantsRoam) {
            roamPauseTimer -= dt * getEnergyMultiplier()
            if (roamPauseTimer <= 0f) {
                roamTargetX = if (activeActivity == OrbiRoutineEngine.Activity.CHAI_MORNING || activeActivity == OrbiRoutineEngine.Activity.CHAI_EVENING || activeActivity == OrbiRoutineEngine.Activity.LUNCH) {
                    0.42f + rng.nextFloat() * 0.16f
                } else {
                    0.26f + rng.nextFloat() * 0.48f
                }
                roamPauseTimer = if (activeActivity == OrbiRoutineEngine.Activity.PLAY) 2.5f + rng.nextFloat() * 2f else 4.6f + rng.nextFloat() * 4.0f
            }
        } else if (worldKey == "ocean" && !sleeping) {
            roamTargetX = 0.5f + sin(t * 0.38f) * 0.20f
            facing = if (cos(t * 0.38f) >= 0f) 1f else -1f
        } else {
            roamTargetX = 0.5f
        }

        val dxRoam = roamTargetX - roamX
        if (abs(dxRoam) > 0.008f && !sleeping && meetupState != 2) {
            val speedFactor = if (nudgeVisible) 0.14f else (if (worldKey == "ocean") 0.12f else (if (activeActivity == OrbiRoutineEngine.Activity.PLAY) 0.13f else 0.08f) * getEnergyMultiplier())
            val step = dxRoam.coerceIn(-1f, 1f) * dt * speedFactor
            if (abs(step) >= abs(dxRoam)) roamX = roamTargetX else roamX += step
            if (worldKey != "ocean") facing = if (dxRoam >= 0f) 1f else -1f
            walkSpeedNorm = damp(walkSpeedNorm, 1f, 5.5f, dt)
            walkPhase += dt * (if (worldKey == "ocean") 4.8f else 7.8f * getEnergyMultiplier())
        } else {
            walkSpeedNorm = damp(walkSpeedNorm, 0f, 5.5f, dt)
        }

        // Smooth bodyBlend prevents ANY snapping when waking up or switching Classic/Hybrid/Modern!
        val wantBody = !isClassic && petType != "orbi" && fullBodyRoam && !sleeping && worldKey != "ocean"
        bodyBlend = damp(bodyBlend, if (wantBody) 1f else 0f, 3.8f, dt)

        val wantLimbs = orbiLimbs && !sleeping &&
            (nudgeVisible || mood != "idle" || spinTimer > 0f || abs(orbiVy) > 15f || walkSpeedNorm > 0.2f || meetupState == 2 || activeActivity == OrbiRoutineEngine.Activity.EXERCISE)
        limbExtend = damp(limbExtend, if (wantLimbs) 1f else 0f, 5.5f, dt)

        // Smooth homeY interpolation — zero sudden drop when waking up!
        val targetHomeY = if (wantBody && !creatureRenderer.isBird(petType)) {
            groundY - orbiR * 1.12f
        } else {
            H * posY
        }
        smoothedHomeY = if (smoothedHomeY <= 0f) targetHomeY else damp(smoothedHomeY, targetHomeY, 3.8f, dt)

        val floatFreq = if (sleeping) 1.4f else 2.25f * getEnergyMultiplier()
        val floatAmp = if (sleeping) 4f else if (worldKey == "ocean") 12f else 8f
        val floatOffset = sin(t * floatFreq) * floatAmp + (if (walkSpeedNorm > 0.1f) abs(sin(walkPhase)) * -4.5f else 0f)

        orbiVy += 960f * dt
        orbiY += orbiVy * dt
        if (orbiY >= smoothedHomeY + floatOffset) {
            if (orbiVy > 140f) {
                squashX = 1.10f
                squashY = 0.90f
            }
            orbiY = smoothedHomeY + floatOffset
            orbiVy = 0f
        }
        orbiX = damp(orbiX, W * roamX, 4.5f, dt)
        squashX = damp(squashX, 1f, 8.5f, dt)
        squashY = damp(squashY, 1f, 8.5f, dt)
        tiltDeg = damp(tiltDeg, targetTiltDeg, 7f, dt)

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
        lookX = damp(lookX, targetLookX, 7f, dt)
        lookY = damp(lookY, targetLookY, 7f, dt)

        blinkTimer -= dt
        if (blinkTimer <= 0f) {
            isBlinking = !isBlinking
            blinkTimer = if (isBlinking) 0.13f else (2.2f + rng.nextFloat() * 3.0f)
        }

        actionTimer -= dt * getEnergyMultiplier()
        if (actionTimer <= 0f) {
            actionTimer = 3.4f + rng.nextFloat() * 3.4f
            if (sleeping) {
                spawnEmojiBurst(orbiX + orbiR * 0.4f, orbiY - orbiR * 0.6f, "💤", 1)
            } else if (meetupState == 0) {
                val roll = rng.nextFloat()
                when {
                    roll < 0.42f -> {
                        targetLookX = (rng.nextFloat() - 0.5f) * 1.4f
                        targetLookY = (rng.nextFloat() - 0.5f) * 0.9f
                        lookHoldTimer = 1.6f
                    }
                    roll < 0.78f -> {
                        val autoMoods = arrayOf("happy", "wink", "love", "silly", "wave")
                        setMood(autoMoods[rng.nextInt(autoMoods.size)], 1.9f)
                    }
                    else -> {
                        orbiVy = -170f
                        squashX = 0.92f; squashY = 1.09f
                    }
                }
            }
        }

        // =================== DRAW LAYERS (explicit opaque base + reset alpha!) ===================
        drawSkyGradientAndCelestial(canvas, W, H, t, dt, skyKey, worldKey, weather, season, isClassic)

        if (isClassic && worldKey == "city") {
            if (showSkyline) drawClassicV42Skyline(canvas, W, H, skyKey)
        } else if (showSkyline || worldKey != "city") {
            worldCache.ensureWorld(worldKey, skyKey, season, uiStyle, W.toInt(), H.toInt())
            val ov = worldCache.overscanPx
            val topY = H * worldCache.layerTopFrac
            drawCroppedParallaxLayer(canvas, worldCache.farBitmap, W, H, topY, ov, -parallaxX * ov * 0.25f)
            drawCroppedParallaxLayer(canvas, worldCache.midBitmap, W, H, topY, ov, -parallaxX * ov * 0.55f)
            drawCroppedParallaxLayer(canvas, worldCache.nearBitmap, W, H, topY, ov, -parallaxX * ov * 0.92f)
        }

        resetPaintStates()
        drawBubbles(canvas, W, H, t, dt, skyKey, isClassic)

        if (worldKey != "ocean") {
            resetPaintStates()
            drawWeatherEffects(canvas, W, H, t, dt, weather, season)
        }

        resetPaintStates()
        drawSoftRings(canvas, dt)

        // Draw visiting friend slightly behind active pet during meetup!
        if (meetupState != 0) {
            val vx = W * meetupX
            val vr = orbiR * 0.74f
            val vFacing = when (meetupState) {
                1 -> if (meetupFromLeft) 1f else -1f
                2 -> if (meetupFromLeft) 1f else -1f
                else -> if (meetupFromLeft) -1f else 1f
            }
            val vHop = if (meetupState == 2) -abs(sin(t * 7f)) * vr * 0.14f else -abs(sin(meetupWalkPhase)) * vr * 0.08f
            val vy = (if (creatureRenderer.isFish(meetupPetType) || creatureRenderer.isBird(meetupPetType)) smoothedHomeY - vr * 0.2f else groundY - vr * 1.12f) + vHop
            creatureRenderer.drawCreature(
                canvas,
                OrbiCreatureRenderer.DrawParams(
                    petType = meetupPetType,
                    gender = "neutral",
                    vibe = "cute",
                    skin = "natural",
                    uiStyle = uiStyle,
                    accessory = "none",
                    weather = weather,
                    season = season,
                    orbiLimbsEnabled = true,
                    fullBodyRoam = true,
                    auraGlow = false,
                    sleeping = false,
                    isBlinking = false,
                    mood = if (meetupState == 2) "wave" else "happy",
                    lookX = vFacing * 0.7f,
                    lookY = 0f,
                    cx = vx,
                    cy = vy,
                    radius = vr,
                    groundY = groundY,
                    squashX = 1f,
                    squashY = 1f,
                    tiltDeg = if (meetupState == 2) sin(t * 6f) * 5f else 0f,
                    spinAngleDeg = 0f,
                    walkPhase = meetupWalkPhase,
                    walkSpeedNorm = if (meetupState == 2) 0f else 1f,
                    facing = vFacing,
                    limbExtend = if (meetupState == 2) 1f else 0.5f,
                    pointingSide = 0,
                    bodyBlend = 1f,
                    lightningFlash = 0f,
                    timeSec = t,
                    routineKey = "idle",
                    isVisitor = true
                )
            )
            if (meetupState == 2) {
                val bubbleAlpha = min(1f, min(meetupTimer * 1.6f, (3.2f - meetupTimer) * 2.5f))
                val midX = (orbiX + vx) * 0.5f
                val midY = min(orbiY, vy) - orbiR * 1.12f + sin(t * 4f) * 5f
                creatureRenderer.drawMeetupBubble(canvas, midX, midY, meetupEmote, orbiR * 0.42f, bubbleAlpha)
            }
        }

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
                mood = if (meetupState == 2 && mood == "idle") "wave" else mood,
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
                bodyBlend = bodyBlend,
                lightningFlash = lightningFlash,
                timeSec = t,
                routineKey = activeActivity.key,
                isVisitor = false,
                propSide = if (meetupState != 0) (if (meetupFromLeft) 1 else -1) else 0
            )
        )

        resetPaintStates()
        if (routineToastTimer > 0f && routineToast.isNotEmpty()) {
            drawRoutineBadge(canvas, W, H)
        }

        if (nudgeVisible) {
            drawWeatherMusicPill(canvas, W, H, t)
        }

        if (lightningFlash > 0.04f) {
            fillPaint.color = Color.argb((lightningFlash * 42f).toInt(), 224, 242, 254)
            canvas.drawRect(0f, 0f, W, H, fillPaint)
            fillPaint.alpha = 255
        }

        resetPaintStates()
        drawParticles(canvas, dt)
        resetPaintStates()
    }

    private fun drawRoutineBadge(canvas: Canvas, W: Float, H: Float) {
        val alpha = min(1f, routineToastTimer * 1.4f)
        val cx = W * 0.5f
        val cy = H * 0.12f
        val sz = max(24f, min(W, H) * 0.036f)
        textPaint.textSize = sz
        val pw = max(sz * 6f, textPaint.measureText(routineToast) + sz * 1.6f)
        val ph = sz * 1.9f
        tempRect.set(cx - pw * 0.5f, cy - ph * 0.5f, cx + pw * 0.5f, cy + ph * 0.5f)
        fillPaint.color = Color.argb((alpha * 195f).toInt(), 11, 19, 43)
        canvas.drawRoundRect(tempRect, ph * 0.5f, ph * 0.5f, fillPaint)
        strokePaint.color = Color.argb((alpha * 185f).toInt(), 255, 212, 59)
        strokePaint.strokeWidth = 2f
        canvas.drawRoundRect(tempRect, ph * 0.5f, ph * 0.5f, strokePaint)
        textPaint.color = Color.argb((alpha * 255f).toInt(), 248, 250, 252)
        canvas.drawText(routineToast, cx, cy + sz * 0.34f, textPaint)
    }

    private fun drawCroppedParallaxLayer(
        canvas: Canvas,
        bmp: android.graphics.Bitmap?,
        W: Float,
        H: Float,
        topY: Float,
        overscan: Float,
        shiftX: Float
    ) {
        if (bmp == null || bmp.isRecycled) return
        dstRect.set(-overscan + shiftX, topY, W + overscan + shiftX, H)
        canvas.drawBitmap(bmp, null, dstRect, bitmapPaint)
    }

    private fun drawClassicV42Skyline(canvas: Canvas, W: Float, H: Float, skyKey: String) {
        val isDark = skyKey == "night" || skyKey == "aurora" || skyKey == "sunset"
        val baseH = H * 0.11f
        val bw = W / classicSkyline.size.toFloat()
        val bodyCol = if (isDark) 0xE00B1226.toInt() else 0x6218345C

        for (idx in classicSkyline.indices) {
            val b = classicSkyline[idx]
            val x = idx * bw
            val h = baseH * (0.65f + b.h * 4.2f)
            fillPaint.color = bodyCol
            canvas.drawRect(x - 1f, H - h, x + bw + 1f, H, fillPaint)

            if (isDark) {
                fillPaint.color = 0x6BFFE082
                for (wi in b.win.indices) {
                    if (b.win[wi] == 1) {
                        val wx = x + bw * 0.28f + (wi % 2) * (bw * 0.32f)
                        val wy = H - h + 18f + (wi / 2) * 20f
                        if (wy < H - 10f) {
                            canvas.drawRect(wx, wy, wx + 6f, wy + 9f, fillPaint)
                        }
                    }
                }
            }
        }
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
        season: String,
        isClassic: Boolean
    ) {
        val cacheKey = "$skyKey|$weather|$worldKey|$uiStyle"
        if (cachedSkyShader == null || cachedSkyKey != cacheKey || cachedSkyH != H) {
            val cols = when {
                worldKey == "ocean" -> intArrayOf(0xFF0077B6.toInt(), 0xFF023E8A.toInt(), 0xFF03045E.toInt())
                weather == "storm" -> intArrayOf(0xFF0B1120.toInt(), 0xFF1E293B.toInt(), 0xFF334155.toInt())
                weather == "rain" && skyKey == "day" -> intArrayOf(0xFF334155.toInt(), 0xFF475569.toInt(), 0xFF94A3B8.toInt())
                skyKey == "sunrise" -> intArrayOf(0xFFFF7E5F.toInt(), 0xFFFEB47B.toInt(), 0xFFFFE29F.toInt())
                skyKey == "sunset" -> intArrayOf(0xFF2C1654.toInt(), 0xFFB83B5E.toInt(), 0xFFF08A5D.toInt())
                skyKey == "night" -> if (uiStyle == "modern") {
                    intArrayOf(0xFF02040D.toInt(), 0xFF08122E.toInt(), 0xFF11234A.toInt())
                } else {
                    // Exact beloved v4.2.0 luminous midnight palette!
                    intArrayOf(0xFF060918.toInt(), 0xFF0F1B3D.toInt(), 0xFF1B2E59.toInt())
                }
                skyKey == "aurora" -> intArrayOf(0xFF050B14.toInt(), 0xFF0B2E3B.toInt(), 0xFF14535E.toInt())
                skyKey == "pastel" -> intArrayOf(0xFFF8BBD0.toInt(), 0xFFE1BEE7.toInt(), 0xFFBBDEFB.toInt())
                else -> intArrayOf(0xFF1E90FF.toInt(), 0xFF56CCF2.toInt(), 0xFFB2EBF2.toInt())
            }
            cachedSkyTopColor = cols[0]
            cachedSkyShader = LinearGradient(0f, 0f, 0f, H, cols, floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            cachedSkyKey = cacheKey
            cachedSkyH = H
        }

        // Solid opaque background wipe FIRST (impossible for sky to ever flash black!)
        canvas.drawColor(cachedSkyTopColor)
        fillPaint.alpha = 255
        fillPaint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, W, H, fillPaint)
        fillPaint.shader = null

        if (worldKey == "ocean") return

        when (skyKey) {
            "night" -> {
                if (weather != "storm" && weather != "rain") {
                    val starCap = OrbiPerformanceProfile.maxStarsToDraw().coerceAtMost(stars.size)
                    val eco = OrbiPerformanceProfile.isEco()
                    for (si in 0 until starCap) {
                        val s = stars[si]
                        val tw = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * s.speed + s.phase))
                        val sx = s.x * W
                        val sy = s.y * H
                        fillPaint.color = Color.WHITE
                        fillPaint.alpha = (tw * 240f).toInt().coerceIn(0, 255)
                        canvas.drawCircle(sx, sy, s.r, fillPaint)
                        if (s.isCross && !isClassic && !eco) {
                            strokePaint.color = Color.WHITE
                            strokePaint.alpha = (tw * 180f).toInt().coerceIn(0, 255)
                            strokePaint.strokeWidth = 1.5f
                            val arm = s.r * 2.6f
                            canvas.drawLine(sx - arm, sy, sx + arm, sy, strokePaint)
                            canvas.drawLine(sx, sy - arm, sx, sy + arm, strokePaint)
                        }
                    }
                    fillPaint.alpha = 255
                    strokePaint.alpha = 255

                    val cycle = (t * 0.13f) % 1f
                    if (cycle < 0.13f) {
                        val sp = cycle / 0.13f
                        val sx = W * (0.86f - sp * 0.56f)
                        val sy = H * (0.09f + sp * 0.20f)
                        strokePaint.color = 0xCCFFFFFF.toInt()
                        strokePaint.strokeWidth = 2.2f
                        canvas.drawLine(sx, sy, sx + 58f, sy - 22f, strokePaint)
                        fillPaint.color = Color.WHITE
                        canvas.drawCircle(sx, sy, 2.8f, fillPaint)
                    }
                }
                drawMoon(canvas, W * 0.80f, H * 0.16f, min(W, H) * 0.066f)
            }

            "aurora" -> {
                if (cachedAuroraH != H || cachedAuroraGrad1 == null) {
                    cachedAuroraH = H
                    cachedAuroraGrad1 = LinearGradient(0f, H * 0.08f, 0f, H * 0.50f, intArrayOf(0x002ED573, 0x4A2ED573, 0x1E2ED573, 0x002ED573), floatArrayOf(0f, 0.35f, 0.72f, 1f), Shader.TileMode.CLAMP)
                    cachedAuroraGrad2 = LinearGradient(0f, H * 0.11f, 0f, H * 0.54f, intArrayOf(0x007B61FF, 0x447B61FF, 0x1C38BDF8, 0x0038BDF8), floatArrayOf(0f, 0.40f, 0.75f, 1f), Shader.TileMode.CLAMP)
                    cachedAuroraGrad3 = LinearGradient(0f, H * 0.13f, 0f, H * 0.56f, intArrayOf(0x0038BDF8, 0x3D38BDF8, 0x142ED573, 0x0038BDF8), floatArrayOf(0f, 0.38f, 0.76f, 1f), Shader.TileMode.CLAMP)
                }
                fillPaint.alpha = 255
                for (i in 0..2) {
                    fillPaint.shader = when (i) { 0 -> cachedAuroraGrad1; 1 -> cachedAuroraGrad2; else -> cachedAuroraGrad3 }
                    tempPath.reset()
                    tempPath.moveTo(0f, H * (0.18f + i * 0.06f))
                    tempPath.cubicTo(W * 0.35f, H * (0.08f + sin(t * 0.6f + i) * 0.06f), W * 0.65f, H * (0.28f + cos(t * 0.5f + i) * 0.06f), W, H * (0.16f + i * 0.05f))
                    tempPath.lineTo(W, H * 0.54f)
                    tempPath.lineTo(0f, H * 0.54f)
                    tempPath.close()
                    canvas.drawPath(tempPath, fillPaint)
                }
                fillPaint.shader = null
            }

            else -> {
                if (weather != "storm" && weather != "rain") {
                    val sunY = if (skyKey == "sunrise" || skyKey == "sunset") H * 0.24f else H * 0.15f
                    val sunCol = if (skyKey == "pastel") 0xE2FFF5D2.toInt() else 0xEEFFEC99.toInt()
                    canvas.save()
                    canvas.translate(W * 0.80f, sunY)
                    val hs = (min(W, H) * 0.072f * 2.5f) / 100f
                    canvas.scale(hs, hs)
                    fillPaint.alpha = 255
                    fillPaint.shader = sunHaloShader
                    canvas.drawCircle(0f, 0f, 100f, fillPaint)
                    fillPaint.shader = null
                    canvas.restore()
                    fillPaint.color = sunCol
                    canvas.drawCircle(W * 0.80f, sunY, min(W, H) * 0.066f, fillPaint)
                }
                val cloudCol = if (weather == "rain" || weather == "storm" || weather == "cloudy") 0x88475569.toInt() else 0x58FFFFFF
                drawClouds(canvas, W, H, t, cloudCol)
            }
        }

        if (!isClassic && weather != "rain" && weather != "storm" && weather != "snow") {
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
                val pulse = 0.42f + 0.58f * (0.5f + 0.5f * sin(t * 2.0f + m.phase))
                fillPaint.color = Color.argb((pulse * (if (petal) 185 else 130)).toInt(), mR, mG, mB)
                val mx = m.x * W; val my = m.y * H
                if (petal) {
                    canvas.save()
                    canvas.translate(mx, my)
                    canvas.rotate(m.angle + t * 24f)
                    tempRect.set(-m.size * 1.1f, -m.size * 0.55f, m.size * 1.1f, m.size * 0.55f)
                    canvas.drawOval(tempRect, fillPaint)
                    canvas.restore()
                } else {
                    canvas.drawCircle(mx, my, m.size * 0.50f, fillPaint)
                }
            }
            fillPaint.alpha = 255
        }
    }

    private fun drawMoon(canvas: Canvas, mx: Float, my: Float, radius: Float) {
        canvas.save()
        canvas.translate(mx, my)
        val haloScale = (radius * (if (uiStyle == "classic") 3.0f else 2.8f)) / 100f
        canvas.scale(haloScale, haloScale)
        fillPaint.alpha = 255
        fillPaint.shader = if (uiStyle == "modern") moonModernHaloShader else moonClassicHaloShader
        canvas.drawCircle(0f, 0f, 100f, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        canvas.save()
        canvas.translate(mx, my)
        val bodyScale = radius / 45f
        canvas.scale(bodyScale, bodyScale)

        when (uiStyle) {
            "classic" -> {
                // Iconic v4.2.0 luminous warm cream moon!
                fillPaint.color = 0xFFFFF9D6.toInt()
                canvas.drawCircle(0f, 0f, 45f, fillPaint)
            }
            "modern" -> {
                // Sculpted cool silver cratered moon
                fillPaint.alpha = 255
                fillPaint.shader = moonModernBodyShader
                canvas.drawCircle(0f, 0f, 45f, fillPaint)
                fillPaint.shader = null
                val craters = arrayOf(
                    floatArrayOf(-14f, -12f, 9.5f), floatArrayOf(14f, -16f, 6.8f),
                    floatArrayOf(10f, 11f, 11.5f), floatArrayOf(-18f, 16f, 6.0f),
                    floatArrayOf(-2f, 2f, 5.2f)
                )
                for (c in craters) {
                    fillPaint.color = 0x2E7A8AA6
                    canvas.drawCircle(c[0], c[1], c[2], fillPaint)
                }
                strokePaint.color = 0x90FFFFFF.toInt()
                strokePaint.strokeWidth = 2f
                tempRect.set(-44.5f, -44.5f, 44.5f, 44.5f)
                canvas.drawArc(tempRect, -170f, 120f, false, strokePaint)
            }
            else -> {
                fillPaint.alpha = 255
                fillPaint.shader = moonHybridBodyShader
                canvas.drawCircle(0f, 0f, 45f, fillPaint)
                fillPaint.shader = null
                val craters = arrayOf(
                    floatArrayOf(-14f, -12f, 9f), floatArrayOf(14f, -16f, 6.5f),
                    floatArrayOf(10f, 11f, 11f), floatArrayOf(-18f, 16f, 5.5f)
                )
                for (c in craters) {
                    fillPaint.color = 0x1A8D8E9E
                    canvas.drawCircle(c[0], c[1], c[2], fillPaint)
                }
                strokePaint.color = 0x7AFFFFFF
                strokePaint.strokeWidth = 1.6f
                tempRect.set(-44.5f, -44.5f, 44.5f, 44.5f)
                canvas.drawArc(tempRect, -170f, 120f, false, strokePaint)
            }
        }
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
                val rainCap = OrbiPerformanceProfile.maxRainDropsToDraw().coerceAtMost(rainDrops.size)
                strokePaint.strokeWidth = 2.1f
                for (ri in 0 until rainCap) {
                    val d = rainDrops[ri]
                    d.y += d.speed * dt
                    d.x -= d.speed * 0.14f * dt
                    if (d.y > 0.95f) {
                        val splashX = d.x * W
                        strokePaint.color = 0x36E0F2FE
                        tempRect.set(splashX - 8f, H * 0.91f - 2.5f, splashX + 8f, H * 0.91f + 2.5f)
                        canvas.drawOval(tempRect, strokePaint)
                        d.y = -0.06f
                        d.x = rng.nextFloat() * 1.15f
                    }
                    strokePaint.color = 0x76CFE8FF
                    val rx = d.x * W; val ry = d.y * H
                    canvas.drawLine(rx, ry, rx - d.len * 0.20f, ry + d.len, strokePaint)
                }
                strokePaint.alpha = 255
            }
            weather == "snow" || (season == "winter" && weather == "cloudy") -> {
                val snowCap = OrbiPerformanceProfile.maxSnowFlakesToDraw().coerceAtMost(snowFlakes.size)
                fillPaint.color = 0xCCFFFFFF.toInt()
                for (si in 0 until snowCap) {
                    val s = snowFlakes[si]
                    s.y += s.speed * dt
                    if (s.y > 1.05f) { s.y = -0.05f; s.x = rng.nextFloat() }
                    val sx = (s.x + sin(t * 1.5f + s.phase) * s.swayAmp) * W
                    canvas.drawCircle(sx, s.y * H, s.r, fillPaint)
                }
                fillPaint.alpha = 255
            }
            weather == "fog" -> {
                fillPaint.color = 0x22E2E8F0
                canvas.drawRect(0f, H * 0.45f, W, H * 0.72f, fillPaint)
                fillPaint.color = 0x2ECBD5E1
                canvas.drawRect(0f, H * 0.65f, W, H, fillPaint)
                fillPaint.alpha = 255
            }
        }
    }

    private fun drawBubbles(canvas: Canvas, W: Float, H: Float, t: Float, dt: Float, skyKey: String, isClassic: Boolean) {
        val rimColor = if (skyKey == "night") 0x48CFE8FF else 0x5EFFFFFF
        val bCap = OrbiPerformanceProfile.maxBubblesToDraw().coerceAtMost(bubbles.size)
        for (bi in 0 until bCap) {
            val b = bubbles[bi]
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

            val invStroke = 3.0f / max(0.10f, s)
            strokePaint.color = rimColor
            strokePaint.strokeWidth = invStroke
            canvas.drawCircle(0f, 0f, 98f, strokePaint)

            if (!isClassic) {
                tempRect.set(-96f, -96f, 96f, 96f)
                strokePaint.color = 0x42F9A8D4
                canvas.drawArc(tempRect, 20f, 70f, false, strokePaint)
                strokePaint.color = 0x4267E8F9
                canvas.drawArc(tempRect, 200f, 60f, false, strokePaint)
            }

            fillPaint.color = 0xB8FFFFFF.toInt()
            canvas.drawCircle(-34f, -36f, 15f, fillPaint)
            fillPaint.color = 0x8CFFFFFF.toInt()
            canvas.drawCircle(-14f, -52f, 6f, fillPaint)
            canvas.restore()
        }
    }

    private fun drawWeatherMusicPill(canvas: Canvas, W: Float, H: Float, t: Float) {
        val pillW = min(W * 0.42f, 224f)
        val pillH = max(52f, min(H * 0.062f, 68f))
        val px = (orbiX + orbiR * 1.44f).coerceIn(W * 0.50f, W - pillW - 20f)
        val py = (orbiY - pillH * 0.5f + sin(t * 2.8f) * 3f).coerceIn(H * 0.14f, H * 0.78f)
        nudgeRect.set(px, py, px + pillW, py + pillH)

        fillPaint.color = 0xCC0F1B3D.toInt()
        canvas.drawRoundRect(nudgeRect, pillH * 0.5f, pillH * 0.5f, fillPaint)
        strokePaint.color = 0xAA38BDF8.toInt()
        strokePaint.strokeWidth = 2.2f
        canvas.drawRoundRect(nudgeRect, pillH * 0.5f, pillH * 0.5f, strokePaint)

        textPaint.color = 0xFFF8FAFC.toInt()
        textPaint.textSize = pillH * 0.36f
        canvas.drawText(nudgeLabel, nudgeRect.centerX(), nudgeRect.centerY() + pillH * 0.13f, textPaint)
    }

    private fun drawSoftRings(canvas: Canvas, dt: Float) {
        for (ring in ringPool) {
            if (!ring.active) continue
            ring.life -= dt * 2.7f
            if (ring.life <= 0f) { ring.active = false; continue }
            val prog = 1f - ring.life
            val eased = 1f - (1f - prog) * (1f - prog)
            val rad = ring.startRadius + eased * (ring.maxRadius - ring.startRadius)
            val alpha = (ring.life * Color.alpha(ring.color)).toInt().coerceIn(0, 255)
            strokePaint.color = Color.argb(alpha, Color.red(ring.color), Color.green(ring.color), Color.blue(ring.color))
            strokePaint.strokeWidth = 1.6f + ring.life * 2.4f
            canvas.drawCircle(ring.x, ring.y, rad, strokePaint)
        }
        strokePaint.alpha = 255
    }

    private fun drawParticles(canvas: Canvas, dt: Float) {
        for (p in particlePool) {
            if (!p.active) continue
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += (when (p.kind) { KIND_ZZZ -> -16f; KIND_TRAIL -> -6f; KIND_EMOJI -> 92f; else -> 120f }) * dt
            p.rot += p.rotSpeed * dt
            p.life -= p.decay * dt
            if (p.life <= 0f) { p.active = false; continue }
            val a = (p.life.coerceIn(0f, 1f) * 255f).toInt()
            val col = Color.argb(a, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            when (p.kind) {
                KIND_HEART -> {
                    canvas.save(); canvas.translate(p.x, p.y); fillPaint.color = col
                    val sz = p.size * (0.75f + p.life * 0.3f)
                    tempPath.reset(); tempPath.moveTo(0f, sz * 0.35f)
                    tempPath.cubicTo(-sz, -sz * 0.35f, -sz * 0.5f, -sz * 1.05f, 0f, -sz * 0.45f)
                    tempPath.cubicTo(sz * 0.5f, -sz * 1.05f, sz, -sz * 0.35f, 0f, sz * 0.35f)
                    tempPath.close(); canvas.drawPath(tempPath, fillPaint); canvas.restore()
                }
                KIND_SPARKLE -> {
                    canvas.save(); canvas.translate(p.x, p.y); canvas.rotate(p.rot); fillPaint.color = col
                    val sz = p.size * (0.65f + p.life * 0.45f); val inner = sz * 0.28f
                    tempPath.reset(); tempPath.moveTo(0f, -sz); tempPath.lineTo(inner, -inner); tempPath.lineTo(sz, 0f)
                    tempPath.lineTo(inner, inner); tempPath.lineTo(0f, sz); tempPath.lineTo(-inner, inner)
                    tempPath.lineTo(-sz, 0f); tempPath.lineTo(-inner, -inner); tempPath.close()
                    canvas.drawPath(tempPath, fillPaint); canvas.restore()
                }
                KIND_ZZZ -> { textPaint.color = col; textPaint.textSize = p.size; canvas.drawText("Z", p.x, p.y, textPaint) }
                KIND_EMOJI -> { textPaint.color = Color.argb(a, 255, 255, 255); textPaint.textSize = p.size * (0.85f + p.life * 0.2f); canvas.drawText(p.emoji, p.x, p.y, textPaint) }
                KIND_TRAIL -> {
                    fillPaint.color = Color.argb((a * 0.32f).toInt(), Color.red(p.color), Color.green(p.color), Color.blue(p.color))
                    canvas.drawCircle(p.x, p.y, p.size * 1.35f * p.life, fillPaint)
                    fillPaint.color = col
                    canvas.drawCircle(p.x, p.y, p.size * 0.58f * p.life, fillPaint)
                }
                else -> { fillPaint.color = col; canvas.drawCircle(p.x, p.y, p.size * p.life, fillPaint) }
            }
        }
        fillPaint.alpha = 255
        strokePaint.alpha = 255
        textPaint.alpha = 255
    }

    fun release() {
        templeScene.release()
        worldCache.release()
    }
}
